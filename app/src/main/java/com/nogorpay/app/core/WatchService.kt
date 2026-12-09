package com.nogorpay.app.core

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.provider.Telephony
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Keeps the app alive and watches the SMS inbox. A phone that stops the live SMS broadcast
 * (battery managers, auto-start rules) still lets a foreground service run, so new payment
 * messages are picked up within seconds. Shows one quiet notification while it runs.
 */
class WatchService : Service() {
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var observer: ContentObserver? = null

    private val check = Runnable { work() }

    private val tick = object : Runnable {
        override fun run() {
            work()
            handler?.postDelayed(this, TICK_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val worker = HandlerThread("nogorpay-watch").also { it.start() }
        thread = worker
        val h = Handler(worker.looper)
        handler = h
        val obs = object : ContentObserver(h) {
            override fun onChange(selfChange: Boolean) {
                // The provider can announce a row before it is complete: wait a moment, and merge bursts.
                h.removeCallbacks(check)
                h.postDelayed(check, 800)
            }
        }
        observer = obs
        try {
            contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, obs)
        } catch (e: Exception) {
            // Without the observer the timer below still checks every 30 seconds.
        }
        h.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ok = try {
            val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, Notifier.watching(this), type)
            true
        } catch (e: Exception) {
            Audit.get(applicationContext).log("watcher_failed", e.javaClass.simpleName)
            false
        }
        if (!ok) {
            stopSelf()
            return START_NOT_STICKY
        }
        Diag.setBeat(applicationContext)
        handler?.post(check)
        return START_STICKY
    }

    override fun onDestroy() {
        handler?.removeCallbacksAndMessages(null)
        observer?.let { runCatching { contentResolver.unregisterContentObserver(it) } }
        thread?.quitSafely()
        super.onDestroy()
    }

    private fun work() {
        val app = applicationContext
        Diag.setBeat(app)
        runCatching { Inbox.sync(app) }
        // Does nothing unless a delivered payment is still waiting for its customer.
        runCatching { Resolver.run(app) }
    }

    companion object {
        private const val TICK_MS = 30_000L
        private const val NOTIFICATION_ID = 7001

        /** Starts the watcher if this phone is paired and allowed to read the inbox. Safe to call at any time. */
        fun ensureRunning(context: Context) {
            val app = context.applicationContext
            if (!Prefs.get(app).state.value.watchInbox) return
            if (!Permissions.inbox(app) || SecureStore(app).load() == null) return
            Diag.setWatchRequested(app)
            try {
                ContextCompat.startForegroundService(app, Intent(app, WatchService::class.java))
            } catch (e: Exception) {
                // Android may refuse a start from the background. The screen and the alert report it if it stays stopped.
            }
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            runCatching { app.stopService(Intent(app, WatchService::class.java)) }
        }
    }
}
