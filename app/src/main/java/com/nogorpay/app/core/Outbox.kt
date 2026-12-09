package com.nogorpay.app.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * PENDING: not yet sent. VERIFIED: an order was verified with this payment.
 * AWAITING: the server has the SMS and waits for the customer to type its TrxID on the pay page.
 * NO_MATCH: nobody typed that TrxID in time, so no order took this payment (worth a look).
 * DUPLICATE: the server already had it. REJECTED: the server refused it.
 * Names are stored in the database as text, so they must not be renamed.
 */
enum class Delivery {
    PENDING, VERIFIED, AWAITING, NO_MATCH, DUPLICATE, REJECTED;

    companion object {
        fun parse(name: String?): Delivery = entries.firstOrNull { it.name == name } ?: REJECTED
    }
}

/** A delivered payment SMS whose order is not verified yet. */
data class Awaiting(
    val id: Long,
    val gateway: String,
    val trxId: String?,
    val amount: String?,
    /** When the server accepted the SMS. */
    val since: Long,
)

/** What the UI sees. The raw SMS text is never part of it. */
data class Message(
    val id: Long,
    val gateway: String,
    val amount: String?,
    val trxId: String?,
    val party: String?,
    val smsTime: Long,
    val state: Delivery,
    val attempts: Int,
    val updated: Long,
)

/** What the delivery worker sends. Exists only while a message is waiting. */
data class Outgoing(
    val id: Long,
    val gateway: String,
    val sender: String,
    val body: String,
    val smsTime: Long,
    val amount: String?,
)

/**
 * Durable queue, so a payment SMS survives no network, process death and reboot.
 * While waiting, the SMS text is encrypted. After the server answers, the text is erased
 * and only amount, transaction ID and a masked sender are kept for the activity list.
 */
class Outbox private constructor(private val db: AppDb) {
    val version: StateFlow<Long> get() = db.changes

    /** Returns false if this exact message is already queued. */
    fun add(gateway: String, sender: String, body: String, smsTime: Long, parsed: ParsedSms): Boolean {
        val values = ContentValues().apply {
            put("gateway", gateway)
            put("sender", sender)
            put("dedupe", db.digest(sender, body))
            put("body", db.seal(body))
            put("amount", parsed.amount)
            put("trx_id", parsed.trxId)
            put("party", parsed.party?.let { SmsParser.mask(it) })
            put("sms_time", smsTime)
            put("state", Delivery.PENDING.name)
            put("attempts", 0)
            put("updated", System.currentTimeMillis())
        }
        val row = db.writableDatabase.insertWithOnConflict("messages", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        if (row != -1L) db.changes.update { it + 1 }
        return row != -1L
    }

    /** Oldest waiting messages, decrypted. A message that can no longer be decrypted is closed as rejected. */
    fun nextBatch(limit: Int): List<Outgoing> {
        val out = ArrayList<Outgoing>()
        val broken = ArrayList<Long>()
        db.readableDatabase.query(
            "messages", arrayOf("id", "gateway", "sender", "body", "sms_time", "amount"),
            "state = ?", arrayOf(Delivery.PENDING.name), null, null, "id ASC", limit.toString()
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val body = db.unseal(c.getString(3))
                if (body == null) {
                    broken.add(id)
                } else {
                    out.add(Outgoing(id, c.getString(1), c.getString(2), body, c.getLong(4), c.getString(5)))
                }
            }
        }
        broken.forEach { finish(it, Delivery.REJECTED) }
        return out
    }

    fun bump(id: Long) {
        db.writableDatabase.execSQL("UPDATE messages SET attempts = attempts + 1 WHERE id = ?", arrayOf<Any>(id))
        db.changes.update { it + 1 }
    }

    /** Records the server's answer and erases the SMS text. */
    fun finish(id: Long, state: Delivery) {
        val values = ContentValues().apply {
            put("state", state.name)
            put("body", "")
            put("updated", System.currentTimeMillis())
        }
        db.writableDatabase.update("messages", values, "id = ?", arrayOf(id.toString()))
        // Keep only the latest 500 finished messages. Waiting ones are never pruned.
        db.writableDatabase.execSQL(
            "DELETE FROM messages WHERE state != 'PENDING' AND id NOT IN " +
                "(SELECT id FROM messages WHERE state != 'PENDING' ORDER BY id DESC LIMIT 500)"
        )
        db.changes.update { it + 1 }
    }

    /**
     * Moves a message out of AWAITING, once. Returns false if something else already did,
     * so the caller can tell whether it should announce the result.
     */
    fun settleAwaiting(id: Long, state: Delivery): Boolean {
        val values = ContentValues().apply {
            put("state", state.name)
            put("updated", System.currentTimeMillis())
        }
        val changed = db.writableDatabase.update(
            "messages", values, "id = ? AND state = ?", arrayOf(id.toString(), Delivery.AWAITING.name)
        ) == 1
        if (changed) db.changes.update { it + 1 }
        return changed
    }

    /** Oldest first. These are asked about on the server until the customer verifies them or the time runs out. */
    fun awaiting(limit: Int): List<Awaiting> =
        db.readableDatabase.query(
            "messages", arrayOf("id", "gateway", "trx_id", "amount", "updated"),
            "state = ?", arrayOf(Delivery.AWAITING.name), null, null, "id ASC", limit.toString()
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Awaiting(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4)))
                }
            }
        }

    fun awaitingCount(): Int =
        db.readableDatabase.rawQuery("SELECT COUNT(*) FROM messages WHERE state = 'AWAITING'", null)
            .use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun recent(limit: Int): List<Message> =
        db.readableDatabase.query(
            "messages",
            arrayOf("id", "gateway", "amount", "trx_id", "party", "sms_time", "state", "attempts", "updated"),
            null, null, null, null, "id DESC", limit.toString()
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Message(
                            id = c.getLong(0),
                            gateway = c.getString(1),
                            amount = c.getString(2),
                            trxId = c.getString(3),
                            party = c.getString(4),
                            smsTime = c.getLong(5),
                            state = Delivery.parse(c.getString(6)),
                            attempts = c.getInt(7),
                            updated = c.getLong(8),
                        )
                    )
                }
            }
        }

    /** What became of this exact message, or null if it never entered the queue. Matches on a hash, not on text. */
    fun stateOf(sender: String, body: String): Delivery? =
        db.readableDatabase.query(
            "messages", arrayOf("state"), "dedupe = ?", arrayOf(db.digest(sender, body)), null, null, null, "1"
        ).use { c ->
            if (c.moveToFirst()) Delivery.parse(c.getString(0)) else null
        }

    fun pendingCount(): Int =
        db.readableDatabase.rawQuery("SELECT COUNT(*) FROM messages WHERE state = 'PENDING'", null)
            .use { if (it.moveToFirst()) it.getInt(0) else 0 }

    /** When the oldest still-waiting message was queued, or null if nothing is waiting. */
    fun oldestPendingSince(): Long? =
        db.readableDatabase.rawQuery("SELECT MIN(updated) FROM messages WHERE state = 'PENDING'", null)
            .use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }

    /** Clears the activity history. Messages that have not been delivered yet are kept. */
    fun clearFinished() {
        db.writableDatabase.delete("messages", "state != ?", arrayOf(Delivery.PENDING.name))
        db.changes.update { it + 1 }
    }

    /** Used when disconnecting: nothing may stay behind. */
    fun clearAll() {
        db.writableDatabase.delete("messages", null, null)
        db.changes.update { it + 1 }
    }

    companion object {
        fun get(context: Context): Outbox = Outbox(AppDb.get(context))
    }
}
