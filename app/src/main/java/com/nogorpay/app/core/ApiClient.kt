package com.nogorpay.app.core

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class ApiResponse(val code: Int, val body: JSONObject) {
    /** Server error code such as CLOCK_SKEW or DEVICE_REVOKED, or "" when there is none. */
    val error: String get() = body.optString("error", "")
}

/** HTTPS only. Every request is signed; the device secret is never sent. Redirects are refused. */
object ApiClient {
    private const val MAX_RESPONSE_BYTES = 64 * 1024

    @Throws(IOException::class)
    fun post(pairing: Pairing, path: String, payload: JSONObject): ApiResponse {
        val body = payload.toString()
        val timestamp = System.currentTimeMillis().toString()
        return send(
            pairing.baseUrl, path, body,
            mapOf(
                "X-Device-Id" to pairing.deviceId,
                "X-Timestamp" to timestamp,
                "X-Signature" to Protocol.sign(pairing.secret, timestamp, path, body),
            ),
        )
    }

    /** No signature, because the phone has no secret yet. Used only to trade a pairing code for one. */
    @Throws(IOException::class)
    fun postUnsigned(baseUrl: String, path: String, payload: JSONObject): ApiResponse =
        send(baseUrl, path, payload.toString(), emptyMap())

    @Throws(IOException::class)
    private fun send(baseUrl: String, path: String, body: String, headers: Map<String, String>): ApiResponse {
        val url = URL(baseUrl + path)
        if (url.protocol != "https") throw IOException("HTTPS required")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code < 400) connection.inputStream else connection.errorStream
            val text = readLimited(stream)
            return ApiResponse(code, runCatching { JSONObject(text) }.getOrDefault(JSONObject()))
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(stream: InputStream?): String {
        if (stream == null) return ""
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_RESPONSE_BYTES) throw IOException("Response too large")
                out.write(buffer, 0, read)
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        }
    }
}
