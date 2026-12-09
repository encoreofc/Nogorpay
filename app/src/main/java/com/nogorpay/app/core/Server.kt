package com.nogorpay.app.core

import android.content.Context
import org.json.JSONObject

object Server {
    /** One signed ping. Returns null when the server accepts this device, otherwise an error code. */
    fun ping(pairing: Pairing): String? = try {
        val response = ApiClient.post(pairing, "/api/v1/device/ping", JSONObject())
        if (response.code == 200) null else response.error.ifEmpty { "HTTP_${response.code}" }
    } catch (e: Exception) {
        "OFFLINE"
    }

    /** Ping plus bookkeeping: remembers a refusal so delivery stops, and clears it once the server accepts again. */
    fun check(context: Context, pairing: Pairing): String? {
        val code = ping(pairing)
        val store = SecureStore(context)
        when {
            code == null -> store.clearAuthFailure()
            isAuthFailure(code) -> {
                if (store.authFailure() != code) Audit.get(context).log("device_refused", code)
                store.markAuthFailure(code)
            }
        }
        return code
    }
}
