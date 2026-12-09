package com.nogorpay.app.core

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ApiResponse(val code: Int, val body: JSONObject)

/** HTTPS only. Every request is signed; the device secret is never sent. */
object ApiClient {
    @Throws(IOException::class)
    fun post(pairing: Pairing, path: String, payload: JSONObject): ApiResponse {
        val body = payload.toString()
        val timestamp = System.currentTimeMillis().toString()
        val connection = URL(pairing.baseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-Device-Id", pairing.deviceId)
            connection.setRequestProperty("X-Timestamp", timestamp)
            connection.setRequestProperty("X-Signature", Protocol.sign(pairing.secret, timestamp, path, body))
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code < 400) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return ApiResponse(code, runCatching { JSONObject(text) }.getOrDefault(JSONObject()))
        } finally {
            connection.disconnect()
        }
    }
}
