package com.nogorpay.app.core

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.nogorpay.app.MainActivity
import com.nogorpay.app.R

/** Payment alerts. On the lock screen only a generic line is shown; the amount appears once the phone is unlocked. */
object Notifier {
    private const val CHANNEL = "payments"

    @SuppressLint("MissingPermission")
    fun paymentVerified(context: Context, id: Long, gateway: String, amount: String?) {
        val prefs = Prefs.get(context).state.value
        if (!prefs.notifyPayments || !Permissions.notifications(context)) return

        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.channel_payments))
                .build()
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val generic = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notif_private))
            .build()
        val text = if (prefs.maskAmounts) {
            context.getString(R.string.notif_private)
        } else {
            context.getString(R.string.notif_text, formatAmount(amount, false), Protocol.gatewayName(gateway))
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(generic)
            .build()
        manager.notify(id.toInt(), notification)
    }
}
