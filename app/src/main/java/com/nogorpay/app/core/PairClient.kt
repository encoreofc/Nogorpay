package com.nogorpay.app.core

import android.os.Build
import org.json.JSONObject
import java.net.URI
import java.util.Locale

/** What the person types in the Server field: "host", "https://host" or "https://host/". Only HTTPS is accepted. */
object ServerAddress {
    /** Returns "https://host" in lower case, or null when the text cannot be a plain HTTPS server address. */
    fun normalize(input: String): String? = runCatching {
        var text = input.filterNot { it.isWhitespace() }
        require(text.isNotEmpty())
        if (!text.contains("://")) text = "https://$text"
        val uri = URI(text)
        val host = uri.host ?: error("no host")
        require(uri.scheme.equals("https", ignoreCase = true))
        require(host.contains('.') && host.length <= 253)
        require(uri.userInfo == null && uri.query == null && uri.fragment == null)
        require(uri.path.isNullOrEmpty() || uri.path == "/")
        require(uri.port == -1 || uri.port == 443)
        "https://" + host.lowercase(Locale.ROOT)
    }.getOrNull()
}

/** The short one-time code shown in the console. Letters and digits only; dashes and spaces are ignored. */
object PairCode {
    private val SHAPE = Regex("^[A-Z0-9]{6,32}$")

    fun normalize(input: String): String? {
        val text = input.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        return text.takeIf { SHAPE.matches(it) }
    }
}

sealed interface PairResult {
    data class Done(val pairing: Pairing) : PairResult
    data class Failed(val code: String) : PairResult
}

/**
 * Trades a short one-time code for this phone's credentials, over HTTPS, with the server the person typed.
 * The secret is created by the server and comes back in the response; it is never typed, pasted or shown.
 *
 * POST {server}/api/v1/device/pair   {"code": "...", "name": "Samsung SM-A155F"}
 * 200 -> {"deviceId": "...", "secret": "..."}
 * 401/403/404 with {"error": "INVALID_CODE"}, 410/401 with {"error": "CODE_EXPIRED"}, 429 -> TOO_MANY_ATTEMPTS
 */
object PairClient {
    private const val PATH = "/api/v1/device/pair"

    fun request(baseUrl: String, code: String): PairResult {
        val payload = JSONObject().put("code", code).put("name", deviceName())
        val response = try {
            ApiClient.postUnsigned(baseUrl, PATH, payload)
        } catch (e: Exception) {
            return PairResult.Failed("OFFLINE")
        }
        if (response.code != 200) return PairResult.Failed(failure(response))
        val id = response.body.optString("deviceId", response.body.optString("device_id", ""))
        val secret = response.body.optString("secret", "")
        return try {
            PairResult.Done(checkedPairing(baseUrl, id, secret))
        } catch (e: Exception) {
            PairResult.Failed("BAD_RESPONSE")
        }
    }

    private fun failure(response: ApiResponse): String {
        val error = response.error
        return when {
            error == "INVALID_CODE" || error == "CODE_EXPIRED" || error == "TOO_MANY_ATTEMPTS" -> error
            response.code == 404 || response.code == 405 -> "PAIR_UNSUPPORTED"
            response.code == 429 -> "TOO_MANY_ATTEMPTS"
            error.isNotEmpty() -> error
            else -> "HTTP_${response.code}"
        }
    }

    private fun deviceName(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(48)
}
