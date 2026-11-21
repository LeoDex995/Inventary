package com.example.inventary.ui.util

import androidx.compose.runtime.compositionLocalOf
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class CurrencyInfo(
    val codigoIso: String = "PEN",
    val simbolo: String = "S/",
    val decimales: Int = 2
)

val LocalCurrency = compositionLocalOf { CurrencyInfo() }

class AppCurrencyFormatter(val currency: CurrencyInfo) {
    fun format(amount: Double): String = formatMoney(amount, currency)
    fun format(amount: Double?): String = if (amount != null) formatMoney(amount, currency) else ""
    fun format(amount: Long): String = formatMoney(amount.toDouble(), currency)
    fun format(amount: Int): String = formatMoney(amount.toDouble(), currency)
}

fun formatMoney(amount: Double, currency: CurrencyInfo = CurrencyInfo()): String {
    val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
    val pattern = if (currency.decimales > 0) {
        "#,##0." + "0".repeat(currency.decimales)
    } else {
        "#,##0"
    }
    val formatter = DecimalFormat(pattern, symbols)
    return "${currency.simbolo} ${formatter.format(amount)}"
}
