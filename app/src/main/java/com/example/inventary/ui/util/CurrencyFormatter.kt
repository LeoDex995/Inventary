package com.example.inventary.ui.util

import androidx.compose.runtime.compositionLocalOf
import com.example.inventary.data.entity.Moneda
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Currency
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

/**
 * Detecta la moneda regional por defecto del dispositivo.
 * Si coincide con alguna moneda admitida en la base de datos, la retorna.
 * En caso contrario, retorna "USD" (estándar global, eliminando el default rígido PEN).
 */
fun detectDefaultCurrencyCode(monedas: List<Moneda>): String {
    return try {
        val deviceCode = Currency.getInstance(Locale.getDefault())?.currencyCode
        if (deviceCode != null && monedas.any { it.codigo_iso.equals(deviceCode, ignoreCase = true) }) {
            deviceCode
        } else {
            "USD"
        }
    } catch (_: Exception) {
        "USD"
    }
}
