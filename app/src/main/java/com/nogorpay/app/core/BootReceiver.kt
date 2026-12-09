package com.nogorpay.app.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** After a restart or an app update, brings back the background schedule and the inbox watcher. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        if (SecureStore(app).load() == null) return
        DeliveryWorker.schedule(app)
        WatchService.ensureRunning(app)
    }
}
