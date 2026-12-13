package com.nogorpay.app.core

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

sealed interface PinResult {
    data object Ok : PinResult

    /** Wrong PIN. [left] tries remain before a waiting period starts. */
    data class Wrong(val left: Int) : PinResult

    /** Too many wrong tries: nothing is accepted for [ms] more milliseconds. */
    data class Wait(val ms: Long) : PinResult

    /** No PIN stored, or the Keystore key that protects it is gone. Only the phone's own lock can reset it. */
    data object Unreadable : PinResult
}

/**
 * The app PIN. Only a salted PBKDF2 hash is kept, and that hash is itself encrypted with a Keystore key,
 * so a copy of the app's files is not enough to try PINs offline. Wrong tries are counted on disk, so
 * closing or killing the app does not reset them, and each batch of misses lengthens the wait.
 */
class PinStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pin", Context.MODE_PRIVATE)
    private val vault = Vault(ALIAS)

    fun has(): Boolean = prefs.contains(KEY)

    fun length(): Int = prefs.getInt(LEN, 6).coerceIn(MIN_LEN, MAX_LEN)

    fun set(pin: String) {
        require(pin.length in MIN_LEN..MAX_LEN && pin.all { it in '0'..'9' })
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val token = vault.seal(encode(salt) + "." + encode(derive(pin, salt)))
        synchronized(LOCK) {
            prefs.edit()
                .putString(KEY, token).putInt(LEN, pin.length)
                .putInt(FAILS, 0).putLong(WAIT_FROM, 0L).putLong(WAIT_LEN, 0L)
                .commit()
        }
    }

    /** Milliseconds left of a waiting period, 0 when PINs are accepted. A clock moved backwards does not shorten it. */
    fun remaining(): Long {
        val length = prefs.getLong(WAIT_LEN, 0L)
        if (length <= 0L) return 0L
        val passed = System.currentTimeMillis() - prefs.getLong(WAIT_FROM, 0L)
        if (passed < 0L) return length
        return (length - passed).coerceAtLeast(0L)
    }

    /** Slow on purpose (key stretching). Call it off the main thread. */
    fun verify(pin: String): PinResult = synchronized(LOCK) { verifyLocked(pin) }

    private fun verifyLocked(pin: String): PinResult {
        val wait = remaining()
        if (wait > 0L) return PinResult.Wait(wait)

        val token = prefs.getString(KEY, null) ?: return PinResult.Unreadable
        val stored = runCatching { vault.open(token) }.getOrNull() ?: return PinResult.Unreadable
        val parts = stored.split(".")
        if (parts.size != 2) return PinResult.Unreadable
        val salt = runCatching { decode(parts[0]) }.getOrNull() ?: return PinResult.Unreadable
        val expected = runCatching { decode(parts[1]) }.getOrNull() ?: return PinResult.Unreadable

        if (MessageDigest.isEqual(expected, derive(pin, salt))) {
            prefs.edit().putInt(FAILS, 0).putLong(WAIT_FROM, 0L).putLong(WAIT_LEN, 0L).commit()
            return PinResult.Ok
        }
        val fails = prefs.getInt(FAILS, 0) + 1
        val delay = delayFor(fails)
        val edit = prefs.edit().putInt(FAILS, fails)
        if (delay > 0L) edit.putLong(WAIT_FROM, System.currentTimeMillis()).putLong(WAIT_LEN, delay)
        edit.commit()
        return if (delay > 0L) PinResult.Wait(delay) else PinResult.Wrong(FREE_TRIES - fails)
    }

    fun clear() {
        synchronized(LOCK) { prefs.edit().clear().commit() }
        vault.delete()
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)

    companion object {
        const val MIN_LEN = 4
        const val MAX_LEN = 8
        private const val FREE_TRIES = 5
        private const val ITERATIONS = 120_000
        private const val KEY = "hash"
        private const val LEN = "len"
        private const val FAILS = "fails"
        private const val WAIT_FROM = "wait_from"
        private const val WAIT_LEN = "wait_len"
        private const val ALIAS = "nogorpay.pin"
        private val LOCK = Any()

        /** 5 wrong tries are free, then 30 s, 1 min, 5 min, 15 min, and 1 hour for every miss after that. */
        fun delayFor(fails: Int): Long = when {
            fails < FREE_TRIES -> 0L
            fails == 5 -> 30_000L
            fails == 6 -> 60_000L
            fails == 7 -> 300_000L
            fails == 8 -> 900_000L
            else -> 3_600_000L
        }

        /** 0000, 1111, 1234, 4321 and the like: the first things anyone tries. */
        fun isWeak(pin: String): Boolean {
            if (pin.length < 2) return true
            if (pin.all { it == pin[0] }) return true
            val steps = pin.zipWithNext { a, b -> b - a }
            return steps.all { it == 1 } || steps.all { it == -1 }
        }
    }
}
