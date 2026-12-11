package com.fridgepet.app.domain

object CurrencyFormatter {
    fun normalizedCode(currencyCode: String): String =
        currencyCode.trim().uppercase().ifBlank { "AED" }

    fun format(amount: Double, currencyCode: String, decimals: Int = 2): String {
        val code = normalizedCode(currencyCode)
        val safeAmount = if (amount.isFinite()) amount else 0.0
        val pattern = "%.${decimals.coerceIn(0, 2)}f"
        return "$code ${pattern.format(safeAmount)}"
    }
}
