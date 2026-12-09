package com.nogorpay.app.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Pairing(val baseUrl: String, val deviceId: String, val secret: String)

/** Pairing data encrypted with an AES key that never leaves the Android Keystore. */
class SecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("secure", Context.MODE_PRIVATE)

    fun load(): Pairing? = runCatching {
        val parts = prefs.getString(KEY, null)!!.split(":")
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, decode(parts[0])))
        parse(String(cipher.doFinal(decode(parts[1])), Charsets.UTF_8))
    }.getOrNull()

    fun save(pairing: Pairing) {
        val plain = JSONObject()
            .put("u", pairing.baseUrl).put("d", pairing.deviceId).put("s", pairing.secret)
            .toString().toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        prefs.edit().putString(KEY, encode(cipher.iv) + ":" + encode(cipher.doFinal(plain))).apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    companion object {
        private const val KEY = "pairing"
        private const val ALIAS = "nogorpay.pairing"
        private const val TRANSFORM = "AES/GCM/NoPadding"

        fun parseCode(code: String): Pairing? = runCatching {
            val clean = code.filterNot { it.isWhitespace() }
            require(clean.startsWith("NP1."))
            parse(String(Base64.decode(clean.removePrefix("NP1."), Base64.URL_SAFE), Charsets.UTF_8))
        }.getOrNull()

        private fun parse(json: String): Pairing {
            val o = JSONObject(json)
            val pairing = Pairing(o.getString("u"), o.getString("d"), o.getString("s"))
            require(pairing.baseUrl.startsWith("https://"))
            return pairing
        }
    }
}
