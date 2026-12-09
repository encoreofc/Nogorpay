package com.nogorpay.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Finds out what became of payment SMS the server has already accepted.
 *
 * The server never matches a payment by amount. It stores the SMS, and the order is verified when the
 * customer types that SMS's TrxID on the pay page. That can happen after the phone got its answer, so the
 * phone asks again for a few minutes. It sends only the wallet and the TrxID, never the SMS text.
 */
object Resolver {
    /** The customer has 2 minutes plus a short grace and a few minutes for a slow SMS. After this the payment is "not claimed". */
    const val AWAIT_MS = 10 * 60 * 1000L
    private const val BATCH = 50
    private val lock = Any()

    /** Returns true if something is still waiting and the server answered, so it is worth asking again soon. */
    fun run(context: Context): Boolean = synchronized(lock) { doRun(context.applicationContext) }

    private fun doRun(app: Context): Boolean {
        val outbox = Outbox.get(app)
        // Cheap local check first: this runs every 30 seconds while the watcher is on.
        if (outbox.awaitingCount() == 0) return false
        val store = SecureStore(app)
        val pairing = store.load() ?: return false
        if (store.authFailure() != null) return false

        val waiting = outbox.awaiting(BATCH)
        val asked = waiting.filter { it.trxId != null }
        var answered = asked.isEmpty()

        if (asked.isNotEmpty()) {
            val items = JSONArray()
            asked.forEach { items.put(JSONObject().put("gateway", it.gateway).put("trx_id", it.trxId)) }
            try {
                val response = ApiClient.post(pairing, "/api/v1/device/status", JSONObject().put("items", items))
                when {
                    response.code == 200 -> {
                        answered = true
                        val verified = verifiedKeys(response.body.optJSONArray("results"))
                        asked.filter { key(it.gateway, it.trxId) in verified }.forEach { item ->
                            if (outbox.settleAwaiting(item.id, Delivery.VERIFIED)) {
                                Notifier.paymentVerified(app, item.id, item.gateway, item.amount)
                            }
                        }
                    }
                    isAuthFailure(response.error) -> {
                        store.markAuthFailure(response.error)
                        Audit.get(app).log("device_refused", response.error)
                        return false
                    }
                    // A server without this endpoint (older Worker) cannot say; the time limit below still applies.
                    response.code == 404 -> answered = true
                    // Anything else (rate limit, server trouble, clock): try again later, change nothing.
                }
            } catch (e: IOException) {
                // Offline: keep everything as it is. Nothing is given up while the phone cannot ask.
            }
        }

        if (answered) {
            // Still unverified after the time limit, or never had a TrxID to ask about: no order took it.
            val now = System.currentTimeMillis()
            outbox.awaiting(BATCH)
                .filter { now - it.since > AWAIT_MS }
                .forEach { outbox.settleAwaiting(it.id, Delivery.NO_MATCH) }
        }
        return answered && outbox.awaitingCount() > 0
    }

    private fun key(gateway: String, trxId: String?) = "$gateway:${trxId.orEmpty().trim().uppercase()}"

    private fun verifiedKeys(results: JSONArray?): Set<String> {
        val out = HashSet<String>()
        if (results == null) return out
        for (i in 0 until results.length()) {
            val row = results.optJSONObject(i) ?: continue
            if (row.optString("status") == "verified") {
                out.add(key(row.optString("gateway"), row.optString("trx_id")))
            }
        }
        return out
    }
}
