package com.nogorpay.app.core

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.net.URI

data class Pairing(val baseUrl: String, val deviceId: String, val secret: String) {
    val host: String get() = baseUrl.removePrefix("https://")

    /** Never print the secret, even by accident in a log. */
    override fun toString(): String = "Pairing($baseUrl, $deviceId, ***)"
}

/** Pairing data, encrypted with a Keystore key. Also holds the non-secret "server refused this device" flag. */
class SecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("secure", Context.MODE_PRIVATE)
    private val vault = Vault(ALIAS)

    fun load(): Pairing? = runCatching {
        parsePairing(vault.open(prefs.getString(KEY, null)!!))
    }.getOrNull()

    fun save(pairing: Pairing) {
        val plain = JSONObject()
            .put("u", pairing.baseUrl).put("d", pairing.deviceId).put("s", pairing.secret)
            .toString()
        prefs.edit().putString(KEY, vault.seal(plain)).remove(AUTH_FAILURE).commit()
    }

    fun clear() {
        prefs.edit().clear().commit()
        vault.delete()
    }

    /** Set when the server says this device is revoked or not authorised. Cleared by a successful check. */
    fun authFailure(): String? = prefs.getString(AUTH_FAILURE, null)
    fun markAuthFailure(code: String) = prefs.edit().putString(AUTH_FAILURE, code).apply()
    fun clearAuthFailure() = prefs.edit().remove(AUTH_FAILURE).apply()

    fun hardwareBacked(): Boolean = vault.hardwareBacked()

    companion object {
        private const val KEY = "pairing"
        private const val AUTH_FAILURE = "auth_failure"
        private const val ALIAS = "nogorpay.pairing"
    }
}

private val DEVICE_ID = Regex("^[A-Za-z0-9_-]{8,128}$")

/**
 * Strict on purpose: the pairing decides where payment SMS are sent.
 * HTTPS only, a real hostname, no credentials, no path, no query.
 */
private fun parsePairing(json: String): Pairing {
    val o = JSONObject(json)
    return checkedPairing(o.getString("u"), o.getString("d"), o.getString("s"))
}

/** Every pairing, whether pasted as a full code or handed back by the server, goes through this one check. */
internal fun checkedPairing(baseUrl: String, id: String, secret: String): Pairing {
    val uri = URI(baseUrl)
    val host = uri.host
    require(uri.scheme == "https") { "HTTPS required" }
    require(!host.isNullOrEmpty() && host.contains('.')) { "Invalid host" }
    require(uri.userInfo == null && uri.query == null && uri.fragment == null) { "Invalid address" }
    require(uri.path.isNullOrEmpty() || uri.path == "/") { "Invalid address" }
    require(uri.port == -1 || uri.port == 443) { "Invalid port" }
    require(DEVICE_ID.matches(id)) { "Invalid device" }
    require(secret.length in 32..256 && secret.none { it.isWhitespace() }) { "Invalid secret" }
    return Pairing("https://" + host.lowercase(), id, secret)
}

object PairingCode {
    /** Accepts "NP1." + base64 (URL-safe or standard, padded or not). Returns null if anything is off. */
    fun parse(code: String): Pairing? = runCatching {
        val clean = code.filterNot { it.isWhitespace() }
        require(clean.startsWith("NP1."))
        val b64 = clean.removePrefix("NP1.").replace('-', '+').replace('_', '/')
        val padded = b64 + "=".repeat((4 - b64.length % 4) % 4)
        parsePairing(String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8))
    }.getOrNull()
}
