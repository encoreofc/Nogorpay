package com.nogorpay.app.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Delivery { PENDING, VERIFIED, NO_MATCH, DUPLICATE, REJECTED }

data class Message(
    val id: Long,
    val gateway: String,
    val sender: String,
    val body: String,
    val smsTime: Long,
    val state: Delivery,
)

/** Durable queue, so a payment SMS survives no network, process death and reboot. */
class Outbox private constructor(context: Context) : SQLiteOpenHelper(context, "outbox.db", null, 1) {
    private val changes = MutableStateFlow(0)
    val version = changes.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE messages (
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 gateway TEXT NOT NULL, sender TEXT NOT NULL, body TEXT NOT NULL,
                 sms_time INTEGER NOT NULL, state TEXT NOT NULL,
                 UNIQUE (sender, body))"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(gateway: String, sender: String, body: String, smsTime: Long) {
        val values = ContentValues().apply {
            put("gateway", gateway)
            put("sender", sender)
            put("body", body)
            put("sms_time", smsTime)
            put("state", Delivery.PENDING.name)
        }
        writableDatabase.insertWithOnConflict("messages", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        changes.value++
    }

    fun pending(): List<Message> = query("state = 'PENDING'", "id ASC", "20")

    fun recent(): List<Message> = query(null, "id DESC", "50")

    fun mark(id: Long, state: Delivery) {
        writableDatabase.update("messages", ContentValues().apply { put("state", state.name) }, "id = ?", arrayOf("$id"))
        // Keep only the latest 200 finished messages.
        writableDatabase.execSQL(
            "DELETE FROM messages WHERE state != 'PENDING' AND id NOT IN (SELECT id FROM messages ORDER BY id DESC LIMIT 200)"
        )
        changes.value++
    }

    fun clear() {
        writableDatabase.delete("messages", null, null)
        changes.value++
    }

    private fun query(where: String?, order: String, limit: String): List<Message> =
        readableDatabase.query(
            "messages", arrayOf("id", "gateway", "sender", "body", "sms_time", "state"),
            where, null, null, null, order, limit
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        Message(
                            cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                            cursor.getString(3), cursor.getLong(4), Delivery.valueOf(cursor.getString(5))
                        )
                    )
                }
            }
        }

    companion object {
        @Volatile private var instance: Outbox? = null

        fun get(context: Context): Outbox = instance ?: synchronized(this) {
            instance ?: Outbox(context.applicationContext).also { instance = it }
        }
    }
}
