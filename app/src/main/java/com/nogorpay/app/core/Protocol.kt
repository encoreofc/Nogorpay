package com.nogorpay.app.core

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Pure logic shared with the Worker: sender allow-list and request signing. */
object Protocol {
    /** Exact SMS sender IDs. A normal phone number can never match. */
    fun gatewayFor(sender: String): String? = when (sender.trim().lowercase()) {
        "bkash" -> "bkash"
        "nagad" -> "nagad"
        "16216" -> "rocket"
        else -> null
    }

    fun gatewayName(gateway: String): String = when (gateway) {
        "bkash" -> "bKash"
        "nagad" -> "Nagad"
        "rocket" -> "Rocket"
        else -> gateway
    }

    /** Only incoming-money messages leave the phone. OTPs and others stay. */
    fun looksLikeIncomingPayment(gateway: String, body: String): Boolean {
        val text = body.trim()
        return when (gateway) {
            "bkash" -> text.startsWith("You have received")
            "nagad" -> text.startsWith("Money Received")
            "rocket" -> text.startsWith("Tk") && text.contains("received from")
            else -> false
        }
    }

    fun sign(secret: String, timestamp: String, path: String, body: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal("$timestamp.$path.$body".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
