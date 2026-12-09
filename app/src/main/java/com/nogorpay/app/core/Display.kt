package com.nogorpay.app.core

/** Every gateway the app supports settles in taka. One place to change if that ever grows. */
const val CURRENCY = "\u09F3"

/** "৳ 1,250.50", or "৳ ••••" when amounts are hidden. */
fun formatAmount(raw: String?, masked: Boolean): String = when {
    raw == null -> "\u2014"
    masked -> "$CURRENCY \u2022\u2022\u2022\u2022"
    else -> "$CURRENCY ${Money.display(raw)}"
}
