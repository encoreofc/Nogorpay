package com.nogorpay.app.core

import android.content.Context
import com.nogorpay.app.R

enum class Problem {
    SMS_PERMISSION, INBOX_PERMISSION, BATTERY, AUTO_TIME, REFUSED,
    WATCHER_STOPPED, LIVE_BLOCKED, INBOX_ERROR, QUEUE_STUCK,
}

/** Everything the Overview screen needs to say whether the phone is really able to catch payments. */
data class Snapshot(
    val problems: List<Problem>,
    val liveAt: Long,
    val checkedAt: Long,
    val missed: Int,
)

/** Decides when payment detection is, or may be, broken. Used by the screen and by the background alert. */
object Health {
    private const val QUEUE_STALE_MS = 10 * 60 * 1000L
    private const val WATCH_STALE_MS = 3 * 60 * 1000L
    private const val MISSED_WINDOW_MS = 24 * 60 * 60 * 1000L
    private const val ALERT_REPEAT_MS = 6 * 60 * 60 * 1000L

    fun snapshot(context: Context): Snapshot {
        val app = context.applicationContext
        return Snapshot(problems(app), Diag.liveAt(app), Diag.checkedAt(app), Diag.missedCount(app))
    }

    fun problems(context: Context): List<Problem> {
        val app = context.applicationContext
        val store = SecureStore(app)
        if (store.load() == null) return emptyList()
        val now = System.currentTimeMillis()
        val out = ArrayList<Problem>()

        if (store.authFailure() != null) out.add(Problem.REFUSED)
        if (!Permissions.sms(app)) out.add(Problem.SMS_PERMISSION)
        if (!Permissions.inbox(app)) out.add(Problem.INBOX_PERMISSION)
        if (!Permissions.battery(app)) out.add(Problem.BATTERY)
        if (!Permissions.autoTime(app)) out.add(Problem.AUTO_TIME)

        if (Permissions.inbox(app) && Prefs.get(app).state.value.watchInbox) {
            val last = maxOf(Diag.beat(app), Diag.watchRequested(app))
            if (now - last > WATCH_STALE_MS) out.add(Problem.WATCHER_STOPPED)
        }
        if (Diag.missedCount(app) > 0 && now - Diag.missedAt(app) < MISSED_WINDOW_MS) out.add(Problem.LIVE_BLOCKED)
        if (Diag.syncError(app) != null && Permissions.inbox(app)) out.add(Problem.INBOX_ERROR)

        val oldest = Outbox.get(app).oldestPendingSince()
        if (oldest != null && now - oldest > QUEUE_STALE_MS) out.add(Problem.QUEUE_STUCK)
        return out
    }

    fun shortText(context: Context, problem: Problem): String = context.getString(
        when (problem) {
            Problem.SMS_PERMISSION -> R.string.prob_sms
            Problem.INBOX_PERMISSION -> R.string.prob_inbox
            Problem.BATTERY -> R.string.prob_battery
            Problem.AUTO_TIME -> R.string.prob_time
            Problem.REFUSED -> R.string.prob_refused
            Problem.WATCHER_STOPPED -> R.string.prob_watcher
            Problem.LIVE_BLOCKED -> R.string.prob_live
            Problem.INBOX_ERROR -> R.string.prob_inbox_error
            Problem.QUEUE_STUCK -> R.string.prob_queue
        }
    )

    /**
     * Tells the person, with a notification, that payments may be missed. Runs from the background check.
     * Says it once per set of problems, then again every few hours while they last.
     */
    fun alertIfNeeded(context: Context) {
        val app = context.applicationContext
        val list = problems(app)
        if (list.isEmpty()) {
            Diag.setAlert(app, "", 0L)
            return
        }
        val key = list.joinToString(",") { it.name }
        val now = System.currentTimeMillis()
        if (key == Diag.alertKey(app) && now - Diag.alertAt(app) < ALERT_REPEAT_MS) return
        Diag.setAlert(app, key, now)
        val first = shortText(app, list.first())
        val text = if (list.size > 1) app.getString(R.string.alert_more, first, list.size - 1) else first
        Notifier.alert(app, text)
    }
}
