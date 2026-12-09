package com.nogorpay.app.core

import android.content.ContentValues
import android.content.Context
import kotlinx.coroutines.flow.update

data class AuditEntry(val id: Long, val time: Long, val kind: String, val detail: String)

/**
 * Local record of security-relevant events: pairing, lock changes, refused devices, delivery problems.
 * It never contains SMS text, amounts, numbers or secrets. Newest 200 entries are kept.
 */
class Audit private constructor(private val db: AppDb) {

    fun log(kind: String, detail: String) {
        runCatching {
            val values = ContentValues().apply {
                put("ts", System.currentTimeMillis())
                put("kind", kind)
                put("detail", detail.take(200))
            }
            db.writableDatabase.insert("audit", null, values)
            db.writableDatabase.execSQL(
                "DELETE FROM audit WHERE id NOT IN (SELECT id FROM audit ORDER BY id DESC LIMIT 200)"
            )
            db.changes.update { it + 1 }
        }
    }

    fun recent(limit: Int): List<AuditEntry> =
        db.readableDatabase.query(
            "audit", arrayOf("id", "ts", "kind", "detail"), null, null, null, null, "id DESC", limit.toString()
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(AuditEntry(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3)))
            }
        }

    companion object {
        fun get(context: Context): Audit = Audit(AppDb.get(context))
    }
}
