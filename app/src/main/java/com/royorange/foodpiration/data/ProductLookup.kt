package com.royorange.foodpiration.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

data class ProductLookupResult(val name: String?)

interface ProductLookupService {
    suspend fun lookup(barcode: String): ProductLookupResult
}

class OpenFoodFactsProductLookupService(
    private val appVersion: String,
) : ProductLookupService {
    override suspend fun lookup(barcode: String): ProductLookupResult = withContext(Dispatchers.IO) {
        val url = URL(
            "https://world.openfoodfacts.org/api/v3/product/$barcode" +
                "?fields=product_name_zh,product_name&cc=cn&lc=zh",
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Foodpiration/$appVersion (Android)")
        }
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext ProductLookupResult(null)
            }
            check(connection.responseCode in 200..299) {
                "Open Food Facts returned HTTP ${connection.responseCode}"
            }
            ProductLookupResult(parseProductName(connection.inputStream.bufferedReader().use { it.readText() }))
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MS = 2_500

        internal fun parseProductName(json: String): String? {
            val product = JSONObject(json).optJSONObject("product")
            return product?.optString("product_name_zh")?.trim()?.takeIf(String::isNotEmpty)
                ?: product?.optString("product_name")?.trim()?.takeIf(String::isNotEmpty)
        }
    }
}

internal class BarcodeDeliveryGate {
    private val delivered = AtomicBoolean(false)
    fun tryDeliver(): Boolean = delivered.compareAndSet(false, true)
}

object BarcodeNormalizer {
    private val allowedLengths = setOf(8, 12, 13)

    fun normalize(raw: String): String? {
        val digits = raw.trim()
        if (digits.length !in allowedLengths || !digits.all(Char::isDigit) || !hasValidCheckDigit(digits)) {
            return null
        }
        return if (digits.length == 12) "0$digits" else digits
    }

    fun hasValidCheckDigit(digits: String): Boolean {
        if (digits.length !in allowedLengths || !digits.all(Char::isDigit)) return false
        val expected = digits.last().digitToInt()
        val body = digits.dropLast(1)
        val sum = body.reversed().mapIndexed { index, char ->
            char.digitToInt() * if (index % 2 == 0) 3 else 1
        }.sum()
        return (10 - sum % 10) % 10 == expected
    }
}
