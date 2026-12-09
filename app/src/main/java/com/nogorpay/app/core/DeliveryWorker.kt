package com.nogorpay.app.core

import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class DeliveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        lock.withLock {
            // Pick up anything the live SMS broadcast missed, send it, then say so if something looks broken.
            runCatching { Inbox.sync(applicationContext) }
            val result = drain()
            // Ask the server about payments it has stored and that no customer has claimed yet. Ask again soon if any remain.
            val again = runCatching { Resolver.run(applicationContext) }.getOrDefault(false)
            if (again) checkLater(applicationContext)
            runCatching { WatchService.ensureRunning(applicationContext) }
            runCatching { Health.alertIfNeeded(applicationContext) }
            result
        }
    }

    private fun drain(): Result {
        val store = SecureStore(applicationContext)
        val pairing = store.load() ?: return Result.success()
        // The server refused this device: retrying only adds failed attempts. Messages wait until it is paired again.
        if (store.authFailure() != null) return Result.success()

        val outbox = Outbox.get(applicationContext)
        val audit = Audit.get(applicationContext)
        try {
            while (true) {
                val batch = outbox.nextBatch(20)
                if (batch.isEmpty()) return Result.success()
                for (message in batch) {
                    val payload = JSONObject()
                        .put("gateway", message.gateway)
                        .put("sms_sender", message.sender)
                        .put("raw_sms", message.body)
                        .put("sms_time", message.smsTime)
                    val response = ApiClient.post(pairing, "/api/v1/sms/ingest", payload)
                    when {
                        response.code == 200 -> {
                            val state = outcome(response.body)
                            outbox.finish(message.id, state)
                            if (state == Delivery.VERIFIED) {
                                Notifier.paymentVerified(applicationContext, message.id, message.gateway, message.amount)
                            }
                        }
                        response.code == 400 || response.code == 413 -> {
                            outbox.finish(message.id, Delivery.REJECTED)
                            audit.log("delivery_rejected", response.error.ifEmpty { "HTTP ${response.code}" })
                        }
                        isAuthFailure(response.error) -> {
                            store.markAuthFailure(response.error)
                            audit.log("device_refused", response.error)
                            return Result.success()
                        }
                        // Clock, rate limit or server trouble: keep the message and try again later.
                        else -> {
                            outbox.bump(message.id)
                            return Result.retry()
                        }
                    }
                }
            }
        } catch (e: IOException) {
            return Result.retry()
        }
    }

    /**
     * "matched" happens only when the customer had already typed this TrxID. Otherwise the server keeps
     * the SMS (NO_SESSION) and verifies the order later, the moment the customer types the TrxID.
     */
    private fun outcome(body: JSONObject): Delivery = when {
        body.optBoolean("matched") -> Delivery.VERIFIED
        body.optString("reason") == "DUPLICATE" -> Delivery.DUPLICATE
        body.optString("reason") == "NO_SESSION" -> Delivery.AWAITING
        else -> Delivery.REJECTED
    }

    companion object {
        private val lock = Mutex()
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun sendNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<DeliveryWorker>()
                .setConstraints(online)
                .apply {
                    // Below Android 12, expedited work would require a notification.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    }
                }
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            // APPEND_OR_REPLACE: a message arriving during a run still gets its own pass.
            WorkManager.getInstance(context).enqueueUniqueWork("deliver", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** Looks at the server again in a short while, for payments still waiting for the customer's TrxID. */
        fun checkLater(context: Context) {
            val request = OneTimeWorkRequestBuilder<DeliveryWorker>()
                .setConstraints(online)
                .setInitialDelay(20, TimeUnit.SECONDS)
                .build()
            // Called from a run of this same work, so it must queue behind it instead of replacing it.
            WorkManager.getInstance(context).enqueueUniqueWork("claims", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** Safety net for anything left behind. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DeliveryWorker>(15, TimeUnit.MINUTES).setConstraints(online).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("sweep", ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancelAll(context: Context) {
            val manager = WorkManager.getInstance(context)
            manager.cancelUniqueWork("deliver")
            manager.cancelUniqueWork("claims")
            manager.cancelUniqueWork("sweep")
        }
    }
}
