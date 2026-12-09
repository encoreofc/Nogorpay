package com.nogorpay.app.core

import android.content.Context
import android.provider.Telephony

/** One wallet message found in the phone's SMS inbox. The raw text is never kept. */
data class InboxItem(
    val gateway: String,
    val amount: String?,
    val trxId: String?,
    val party: String?,
    val time: Long,
    /** True for "money received" messages: the only kind that is ever sent to the server. */
    val incoming: Boolean,
    /** What happened to it, or null if it never entered the send queue. */
    val state: Delivery?,
)

data class SyncResult(val queued: Int, val missed: Int, val error: String?)

/**
 * Reads the phone's SMS inbox directly. This is the safety net for the live SMS broadcast:
 * if Android never tells the app about a message, the app still finds it here and queues it.
 * Only messages from known wallet sender IDs that look like incoming payments are queued.
 */
object Inbox {
    private const val FIRST_LOOKBACK_MS = 10 * 60 * 1000L
    private const val OVERLAP_MS = 5_000L
    private const val MISSED_AFTER_MS = 45_000L
    private const val MAX_SCAN_ROWS = 3000
    private val lock = Any()

    /** Newest wallet messages in the inbox, for the Inbox screen. Read-only. */
    fun scan(context: Context, limit: Int): List<InboxItem> {
        val app = context.applicationContext
        if (!Permissions.inbox(app)) return emptyList()
        val outbox = Outbox.get(app)
        val items = ArrayList<InboxItem>()
        try {
            val cursor = app.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
                null, null, Telephony.Sms.DATE + " DESC",
            ) ?: return emptyList()
            cursor.use { c ->
                var rows = 0
                while (c.moveToNext() && items.size < limit && rows < MAX_SCAN_ROWS) {
                    rows++
                    val sender = c.getString(0).orEmpty()
                    val gateway = Protocol.gatewayFor(sender) ?: continue
                    val body = c.getString(1).orEmpty()
                    val time = c.getLong(2)
                    val parsed = SmsParser.parse(body)
                    val incoming = Protocol.looksLikeIncomingPayment(gateway, body)
                    items.add(
                        InboxItem(
                            gateway = gateway,
                            amount = parsed.amount,
                            trxId = parsed.trxId,
                            party = parsed.party?.let { SmsParser.mask(it) },
                            time = time,
                            incoming = incoming,
                            state = if (incoming) outbox.stateOf(sender, body) else null,
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Permission revoked or provider unavailable: the screen simply shows what it has.
        }
        return items
    }

    /** Queues payment messages that arrived since the last check. Safe to call from anywhere, any number of times. */
    fun sync(context: Context): SyncResult = synchronized(lock) { doSync(context.applicationContext) }

    private fun doSync(app: Context): SyncResult {
        val store = SecureStore(app)
        if (store.load() == null || store.authFailure() != null) return SyncResult(0, 0, null)
        if (!Permissions.inbox(app)) return SyncResult(0, 0, null)

        val now = System.currentTimeMillis()
        var cursor = Diag.cursor(app)
        if (cursor == 0L) cursor = now - FIRST_LOOKBACK_MS
        val outbox = Outbox.get(app)
        var queued = 0
        var missed = 0
        var newest = cursor

        try {
            val result = app.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
                Telephony.Sms.DATE + " >= ?",
                arrayOf((cursor - OVERLAP_MS).toString()),
                Telephony.Sms.DATE + " ASC",
            ) ?: return fail(app, "INBOX_UNAVAILABLE")
            result.use { c ->
                while (c.moveToNext()) {
                    val date = c.getLong(2)
                    if (date > newest) newest = date
                    val sender = c.getString(0).orEmpty()
                    val gateway = Protocol.gatewayFor(sender) ?: continue
                    val body = c.getString(1).orEmpty()
                    if (!Protocol.looksLikeIncomingPayment(gateway, body)) continue
                    if (outbox.add(gateway, sender, body, date, SmsParser.parse(body))) {
                        queued++
                        // Not queued by the live path, and old enough that the live path had its chance.
                        if (date > cursor && now - date > MISSED_AFTER_MS) missed++
                    }
                }
            }
        } catch (e: SecurityException) {
            return fail(app, "INBOX_DENIED")
        } catch (e: Exception) {
            return fail(app, "INBOX_ERROR")
        }

        Diag.setCursor(app, newest)
        Diag.setChecked(app)
        if (missed > 0) {
            Diag.addMissed(app, missed)
            Audit.get(app).log("sms_missed_live", "$missed recovered from inbox")
        }
        if (queued > 0) DeliveryWorker.sendNow(app)
        if (missed > 0) Health.alertIfNeeded(app)
        return SyncResult(queued, missed, null)
    }

    private fun fail(app: Context, code: String): SyncResult {
        if (Diag.syncError(app) != code) Audit.get(app).log("inbox_error", code)
        Diag.setSyncError(app, code)
        return SyncResult(0, 0, code)
    }
}
