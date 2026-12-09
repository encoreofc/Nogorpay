package com.nogorpay.app.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Sees every new SMS, keeps only incoming-payment messages from a known wallet sender ID,
 * and puts them in the encrypted queue. Everything else is ignored and never stored.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext
        // Proof that Android delivers live SMS to this app at all. Stores a time only.
        Diag.liveSeen(app)
        val store = SecureStore(app)
        if (store.load() == null || store.authFailure() != null) return

        // Long messages arrive in parts: join them per sender.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val grouped = parts.groupBy { it.originatingAddress.orEmpty() }

        // Encrypting and writing take a moment: do it off the main thread, but tell Android we are not done yet.
        val pending = goAsync()
        Thread {
            try {
                var queued = false
                grouped.forEach { (sender, messages) ->
                    val gateway = Protocol.gatewayFor(sender) ?: return@forEach
                    val body = messages.joinToString("") { it.messageBody.orEmpty() }
                    if (!Protocol.looksLikeIncomingPayment(gateway, body)) return@forEach
                    val time = messages.first().timestampMillis
                    if (Outbox.get(app).add(gateway, sender, body, time, SmsParser.parse(body))) queued = true
                }
                if (queued) DeliveryWorker.sendNow(app)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
