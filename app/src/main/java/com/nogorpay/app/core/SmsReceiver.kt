package com.nogorpay.app.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (SecureStore(context).load() == null) return

        // Long messages arrive in parts: join them per sender.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        var queued = false
        parts.groupBy { it.originatingAddress.orEmpty() }.forEach { (sender, messages) ->
            val gateway = Protocol.gatewayFor(sender) ?: return@forEach
            val body = messages.joinToString("") { it.messageBody.orEmpty() }
            if (!Protocol.looksLikeIncomingPayment(gateway, body)) return@forEach
            Outbox.get(context).add(gateway, sender, body, messages.first().timestampMillis)
            queued = true
        }
        if (queued) DeliveryWorker.sendNow(context)
    }
}
