package com.nogorpay.app.core

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class ParsedSms(val amount: String?, val trxId: String?, val party: String?)

/**
 * Best-effort summary of a payment SMS, used only for the on-device activity list.
 * The server does its own authoritative parsing; nothing here decides whether a payment is valid.
 */
object SmsParser {
    private val amountPattern = Regex("""Tk\.?\s?([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
    private val trxPattern =
        Regex("""(?i)\b(?:trx\s?id|txn\s?id|transaction\s?id)\s*[:#]?\s*([A-Za-z0-9]{6,20})\b""")
    private val partyPattern =
        Regex("""(?i)\b(?:from|sender)\s*:?\s*(?:a/c\s*:?\s*)?(\+?8801[0-9]{9}|01[0-9]{9})""")

    fun parse(body: String): ParsedSms {
        val amount = amountPattern.find(body)?.groupValues?.get(1)
            ?.replace(",", "")
            ?.takeIf { it.toBigDecimalOrNull() != null }
        val trx = trxPattern.find(body)?.groupValues?.get(1)
        val party = partyPattern.find(body)?.groupValues?.get(1)?.removePrefix("+88")
        return ParsedSms(amount, trx, party)
    }

    /** 01712345678 becomes 017******78. The full number is never stored on the phone. */
    fun mask(number: String): String {
        val digits = number.removePrefix("+88")
        if (digits.length < 7) return "*".repeat(digits.length)
        return digits.take(3) + "*".repeat(digits.length - 5) + digits.takeLast(2)
    }
}

object Money {
    fun format(value: BigDecimal): String =
        DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US)).format(value)

    /** For amounts stored as plain strings such as "1250.50". */
    fun display(raw: String?): String = raw?.toBigDecimalOrNull()?.let { format(it) } ?: "-"
}
