package com.nogorpay.app.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import java.security.MessageDigest

/**
 * One database for the delivery queue and the security log.
 *
 * v1: plain messages(sender, body, ...), raw SMS kept forever.
 * v2: pending bodies are encrypted, finished bodies are erased, only a parsed summary remains.
 */
internal class AppDb private constructor(context: Context) :
    SQLiteOpenHelper(context, "outbox.db", null, VERSION) {

    /** Bumped on every write so the UI can refresh. */
    val changes = MutableStateFlow(0L)

    private val vault = Vault("nogorpay.outbox")

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createMessages(db)
        createAudit(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) migrateFromV1(db)
    }

    private fun createMessages(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE messages (
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 gateway TEXT NOT NULL,
                 sender TEXT NOT NULL,
                 dedupe TEXT NOT NULL UNIQUE,
                 body TEXT NOT NULL,
                 amount TEXT,
                 trx_id TEXT,
                 party TEXT,
                 sms_time INTEGER NOT NULL,
                 state TEXT NOT NULL,
                 attempts INTEGER NOT NULL DEFAULT 0,
                 updated INTEGER NOT NULL)"""
        )
        db.execSQL("CREATE INDEX idx_messages_state ON messages(state, id)")
    }

    private fun createAudit(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS audit (
                 id INTEGER PRIMARY KEY AUTOINCREMENT,
                 ts INTEGER NOT NULL,
                 kind TEXT NOT NULL,
                 detail TEXT NOT NULL)"""
        )
    }

    private fun migrateFromV1(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE messages RENAME TO messages_v1")
        createMessages(db)
        createAudit(db)
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT gateway, sender, body, sms_time, state FROM messages_v1 ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                val gateway = c.getString(0)
                val sender = c.getString(1)
                val body = c.getString(2)
                val state = c.getString(4)
                val parsed = SmsParser.parse(body)
                val values = ContentValues().apply {
                    put("gateway", gateway)
                    put("sender", sender)
                    put("dedupe", digest(sender, body))
                    put("body", if (state == "PENDING") seal(body) else "")
                    put("amount", parsed.amount)
                    put("trx_id", parsed.trxId)
                    put("party", parsed.party?.let { SmsParser.mask(it) })
                    put("sms_time", c.getLong(3))
                    put("state", state)
                    put("attempts", 0)
                    put("updated", now)
                }
                db.insertWithOnConflict("messages", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
        db.execSQL("DROP TABLE messages_v1")
    }

    /** Encrypts the SMS text. If the Keystore fails, the payment is kept (marked "p1.") rather than dropped. */
    fun seal(body: String): String = try {
        "s1." + vault.seal(body)
    } catch (e: Exception) {
        "p1." + body
    }

    fun unseal(stored: String): String? = when {
        stored.startsWith("s1.") -> runCatching { vault.open(stored.removePrefix("s1.")) }.getOrNull()
        stored.startsWith("p1.") -> stored.removePrefix("p1.")
        else -> null
    }

    fun digest(sender: String, body: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$sender\n$body".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    companion object {
        private const val VERSION = 2
        @Volatile private var instance: AppDb? = null

        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: AppDb(context.applicationContext).also { instance = it }
        }
    }
}
