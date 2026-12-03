package com.example.util

import java.util.Currency
import java.util.Locale

object CurrencyConverter {
    val popularCurrencies = listOf(
        "USD", "EUR", "GBP", "JPY", "LKR", "INR",
        "SGD", "AUD", "CAD", "MYR", "THB", "IDR"
    )

    // Baseline mid-market conversion rates relative to 1.0 USD
    private val ratesPerUsd = mapOf(
        "USD" to 1.0,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "JPY" to 154.0,
        "CAD" to 1.38,
        "AUD" to 1.52,
        "NZD" to 1.66,
        "CHF" to 0.88,
        "SGD" to 1.34,
        "MYR" to 4.42,
        "THB" to 34.50,
        "IDR" to 15850.0,
        "VND" to 25350.0,
        "PHP" to 58.20,
        "CNY" to 7.22,
        "RMB" to 7.22,
        "HKD" to 7.78,
        "TWD" to 32.30,
        "KRW" to 1390.0,
        "MOP" to 8.02,
        "LKR" to 293.0,
        "INR" to 84.40,
        "PKR" to 278.0,
        "BDT" to 119.50,
        "NPR" to 135.0,
        "MVR" to 15.40,
        "AED" to 3.67,
        "SAR" to 3.75,
        "QAR" to 3.64,
        "OMR" to 0.385,
        "KWD" to 0.307,
        "BHD" to 0.376,
        "JOD" to 0.709,
        "ILS" to 3.72,
        "SEK" to 10.70,
        "NOK" to 10.90,
        "DKK" to 6.86,
        "PLN" to 4.05,
        "CZK" to 23.60,
        "HUF" to 378.0,
        "RON" to 4.58,
        "TRY" to 34.40,
        "ISK" to 138.0,
        "ZAR" to 17.90,
        "EGP" to 49.30,
        "MAD" to 9.95,
        "KES" to 129.0,
        "NGN" to 1650.0,
        "MXN" to 20.10,
        "BRL" to 5.75,
        "ARS" to 995.0,
        "CLP" to 965.0,
        "COP" to 4380.0,
        "PEN" to 3.77
    )

    fun defaultDeviceCurrency(): String {
        return try {
            val code = Currency.getInstance(Locale.getDefault())?.currencyCode.orEmpty().uppercase(Locale.ROOT)
            if (code.length == 3 && ratesPerUsd.containsKey(code)) code else "USD"
        } catch (_: Exception) {
            "USD"
        }
    }

    fun normalizeCurrencyCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val upper = trimmed.uppercase(Locale.ROOT)

        return when (upper) {
            "$", "US$", "USD$", "U.S.$" -> "USD"
            "€" -> "EUR"
            "£" -> "GBP"
            "¥", "JP¥", "円" -> "JPY"
            "₹" -> "INR"
            "RM" -> "MYR"
            "RP" -> "IDR"
            "฿" -> "THB"
            "₩" -> "KRW"
            "₱" -> "PHP"
            "₫" -> "VND"
            "S$", "SG$" -> "SGD"
            "A$", "AU$" -> "AUD"
            "C$", "CA$" -> "CAD"
            "HK$" -> "HKD"
            "NZ$" -> "NZD"
            "NT$" -> "TWD"
            "SLRS", "SLR", "LKR RS" -> "LKR"
            "RS", "RS.", "RE", "RE." -> {
                val device = defaultDeviceCurrency()
                if (device in setOf("LKR", "PKR", "NPR", "MVR")) device else "INR"
            }
            "RMB" -> "CNY"
            else -> {
                val lettersOnly = upper.filter { it in 'A'..'Z' }
                if (lettersOnly.length == 3) lettersOnly else upper
            }
        }
    }

    fun isSupported(currencyCode: String): Boolean {
        val code = normalizeCurrencyCode(currencyCode)
        return ratesPerUsd.containsKey(code)
    }

    fun canConvert(fromCurrency: String, toCurrency: String): Boolean {
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(toCurrency)
        if (from.isEmpty() || to.isEmpty()) return false
        if (from == to) return true
        return ratesPerUsd.containsKey(from) && ratesPerUsd.containsKey(to)
    }

    fun convert(amount: Double, fromCurrency: String, toCurrency: String): Double {
        val from = normalizeCurrencyCode(fromCurrency)
        val to = normalizeCurrencyCode(toCurrency)
        if (to.isEmpty() || from.isEmpty() || from == to) return amount

        val rateFromInUsd = ratesPerUsd[from] ?: return amount
        val rateToInUsd = ratesPerUsd[to] ?: return amount
        val amountInUsd = amount / rateFromInUsd
        return amountInUsd * rateToInUsd
    }

    fun format(amount: Double, currencyCode: String): String {
        val code = normalizeCurrencyCode(currencyCode).ifBlank { "USD" }
        return "$code ${"%,.2f".format(Locale.US, amount)}"
    }
}
