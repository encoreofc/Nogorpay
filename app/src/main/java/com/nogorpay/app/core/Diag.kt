package com.nogorpay.app.core

import android.content.Context

/**
 * Small counters that show whether SMS really reach the app.
 * Holds timestamps and counts only: no SMS text, no numbers, no amounts, no secrets.
 */
object Diag {
    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences("diag", Context.MODE_PRIVATE)

    private fun now() = System.currentTimeMillis()

    /** Last time Android handed ANY new SMS to this app live (the normal broadcast path). */
    fun liveSeen(context: Context) = sp(context).edit().putLong("live_at", now()).apply()
    fun liveAt(context: Context): Long = sp(context).getLong("live_at", 0L)

    /** Inbox position: everything newer than this is looked at on the next check. */
    fun cursor(context: Context): Long = sp(context).getLong("cursor", 0L)
    fun setCursor(context: Context, value: Long) = sp(context).edit().putLong("cursor", value).apply()

    fun checkedAt(context: Context): Long = sp(context).getLong("checked_at", 0L)
    fun syncError(context: Context): String? = sp(context).getString("sync_error", null)

    fun setChecked(context: Context) =
        sp(context).edit().putLong("checked_at", now()).remove("sync_error").apply()

    fun setSyncError(context: Context, code: String) =
        sp(context).edit().putString("sync_error", code).putLong("checked_at", now()).apply()

    /** Heartbeat of the always-on watcher, and the last time something asked it to start. */
    fun beat(context: Context): Long = sp(context).getLong("beat", 0L)
    fun setBeat(context: Context) = sp(context).edit().putLong("beat", now()).apply()
    fun watchRequested(context: Context): Long = sp(context).getLong("watch_req", 0L)
    fun setWatchRequested(context: Context) = sp(context).edit().putLong("watch_req", now()).apply()

    /** Payment SMS that were found in the inbox but never arrived through the live path. */
    fun missedCount(context: Context): Int = sp(context).getInt("missed_count", 0)
    fun missedAt(context: Context): Long = sp(context).getLong("missed_at", 0L)

    fun addMissed(context: Context, count: Int) {
        val p = sp(context)
        p.edit().putInt("missed_count", p.getInt("missed_count", 0) + count).putLong("missed_at", now()).apply()
    }

    fun ackMissed(context: Context) = sp(context).edit().putInt("missed_count", 0).apply()

    /** Throttle for the "needs attention" notification. */
    fun alertKey(context: Context): String = sp(context).getString("alert_key", "").orEmpty()
    fun alertAt(context: Context): Long = sp(context).getLong("alert_at", 0L)
    fun setAlert(context: Context, key: String, at: Long) =
        sp(context).edit().putString("alert_key", key).putLong("alert_at", at).apply()

    fun clear(context: Context) = sp(context).edit().clear().apply()
}
