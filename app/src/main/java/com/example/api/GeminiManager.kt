package com.example.api

import android.util.Log
import com.example.data.ExpenseItem
import com.example.data.TravelItem
import com.example.util.CurrencyConverter
import com.example.util.TravelDateUtils
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val badge: String,
    val subtitle: String
) {
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        badge = "Recommended",
        subtitle = "Fast & balanced"
    ),
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        badge = "Ultra Fast",
        subtitle = "Instant parsing"
    ),
    GEMINI_4_ARGON(
        modelId = "gemini-4-argon",
        displayName = "Gemini 4 Argon",
        badge = "Deep Reasoning",
        subtitle = "Complex receipts"
    )
}

sealed class DocumentResult {
    data class Travel(val item: TravelItem) : DocumentResult()
    data class Expense(val item: ExpenseItem) : DocumentResult()
    data class Error(val message: String) : DocumentResult()
}

data class ExpenseReceiptDetails(
    val provider: String,
    val amount: Double,
    val currency: String,
    val recommendedDescription: String,
    val isWorkRelated: Boolean,
    val dateTimeStr: String,
    val timestamp: Long
)

sealed class ExpenseReceiptScanResult {
    data class Success(val details: ExpenseReceiptDetails) : ExpenseReceiptScanResult()
    data class Error(val message: String) : ExpenseReceiptScanResult()
}

private class AppCheckVerificationException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

object GeminiManager {
    private const val TAG = "GeminiManager"
    private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // Stay safely below 20MB inline limit

    private val documentSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "documentType" to Schema.enumeration(
                    values = listOf("travel", "expense"),
                    description = "Classify as 'travel' for flights, trains, buses, taxis/airport transfers, hotels, or trip bookings/tickets/booking references. Classify as 'expense' ONLY for standalone purchase receipts, restaurant bills, retail invoices, or already-paid point-of-sale fare receipts without a booking itinerary."
                ),
                "type" to Schema.enumeration(
                    values = listOf("flight", "train", "bus", "taxi", "hotel", "itinerary"),
                    description = "REQUIRED for travel items. Use 'flight' for flight itineraries, e-tickets, airline bookings, or boarding passes. Use 'train' for train/rail tickets, rail passes, or railway bookings. Use 'bus' for bus/coach tickets or intercity/express bus bookings. Use 'taxi' for pre-booked taxis, cabs, airport transfers, chauffeur, or ride-hailing booking references. Use 'hotel' for hotel/resort/lodging reservations. Use 'itinerary' ONLY for other trip plans (tours, events, ferries, car rentals)."
                ),
                "title" to Schema.string(description = "Short descriptive title, e.g. 'Flight NH11 JFK to NRT', 'Shinkansen Tokyo to Kyoto', 'FlixBus Berlin to Munich', or 'Hotel Gracery Shinjuku'"),
                "dateTimeStr" to Schema.string(description = "Readable actual travel/check-in date and time from the document, e.g. 'Jun 28, 2026, 11:30 AM' (NOT today's upload date)"),
                "startDateTime" to Schema.string(description = "Actual departure/pickup date & time for flights/trains/buses/taxis, or actual Check-in date & time for hotels (e.g. 'Jun 29, 2026, 3:00 PM')"),
                "endDateTime" to Schema.string(description = "Actual arrival/dropoff date & time for flights/trains/buses/taxis, or actual Check-out date & time for hotels (e.g. 'Jul 05, 2026, 11:00 AM')"),
                "timestamp" to Schema.integer(description = "Epoch timestamp in milliseconds of the actual departure or check-in date/time"),
                "location" to Schema.string(description = "Destination city/station/airport/hotel address or route, e.g. 'Tokyo (NRT)', 'Paris Gare du Nord -> London', or '1-19-1 Kabukicho, Shinjuku, Tokyo'"),
                "details" to Schema.string(description = "Comprehensive multi-line summary of all extracted details: booking reference/PNR/confirmation ID, carrier/operator, flight/train/bus/vehicle numbers, stations/terminals, actual departure/arrival dates & times, coach/car/seat/vehicle/driver info, and for hotels: check-in/check-out dates & times, address, room type, guests, and total rate."),
                "merchant" to Schema.string(description = "Merchant, vendor, or provider name when documentType is expense"),
                "amount" to Schema.double(description = "Total monetary amount paid (final grand total)"),
                "currency" to Schema.string(description = "3-letter ISO 4217 currency code, e.g. USD, LKR, JPY, EUR, GBP"),
                "isWorkRelated" to Schema.boolean(description = "True if work-related (travel fare, business meal, lodging, taxi, co-working), otherwise false"),
                "itemsSummary" to Schema.string(description = "Concise 2-6 word recommended reason or purpose for the expense (e.g. 'Client lunch meeting', 'Airport taxi transfer', 'Hotel stay', 'Coffee & snacks'). Do NOT list itemized line items.")
            ),
            optionalProperties = listOf(
                "startDateTime",
                "endDateTime",
                "merchant",
                "amount",
                "currency",
                "isWorkRelated",
                "itemsSummary"
            )
        )
    }

    private val expenseReceiptSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "provider" to Schema.string(description = "Merchant, vendor, or service provider name shown on the receipt, e.g. 'Uber', 'Starbucks', 'PickMe', 'Grand Hyatt'"),
                "amount" to Schema.double(description = "Final grand total monetary amount paid (including taxes/service charge/tip). Do not sum or list individual line items."),
                "currency" to Schema.string(description = "3-letter ISO 4217 currency code (e.g. USD, LKR, EUR, GBP, JPY, INR, SGD). If only a symbol like Rs, $, €, £, ¥ appears, infer the exact ISO code from merchant address/country/phone on the receipt."),
                "recommendedDescription" to Schema.string(description = "A concise, natural 2-6 word recommended reason or description for the expense (e.g. 'Airport taxi transfer', 'Client dinner meeting', 'Hotel accommodation', 'Coffee & refreshments', 'Travel essentials'). Do NOT provide itemized billing or list individual line items."),
                "isWorkRelated" to Schema.boolean(description = "True if likely business/work-related (taxi/transit, flights, lodging, client/work meal, office supplies, telecom), otherwise false"),
                "dateTimeStr" to Schema.string(description = "Readable date/time from the receipt if shown, e.g. 'Nov 27, 2026, 2:15 PM', or empty string if absent"),
                "timestamp" to Schema.integer(description = "Epoch timestamp in milliseconds for the receipt date if readable, otherwise 0")
            ),
            optionalProperties = listOf("dateTimeStr", "timestamp")
        )
    }

    private fun structuredConfigFor(level: ThinkingLevel, schema: Schema) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun thinkingLevelFor(option: AiModelOption): ThinkingLevel = when (option) {
        AiModelOption.GEMINI_3_5_FLASH_LITE -> ThinkingLevel.MINIMAL
        AiModelOption.GEMINI_3_8_FLASH, AiModelOption.GEMINI_4_ARGON -> ThinkingLevel.LOW
    }

    private val flashModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_3_8_FLASH.modelId,
            generationConfig = structuredConfigFor(ThinkingLevel.LOW, documentSchema)
        )
    }

    private val flashLiteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_3_5_FLASH_LITE.modelId,
            generationConfig = structuredConfigFor(ThinkingLevel.MINIMAL, documentSchema)
        )
    }

    private val argonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_4_ARGON.modelId,
            generationConfig = structuredConfigFor(ThinkingLevel.LOW, documentSchema)
        )
    }

    private val expenseFlashModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_3_8_FLASH.modelId,
            generationConfig = structuredConfigFor(ThinkingLevel.LOW, expenseReceiptSchema)
        )
    }

    private val expenseFlashLiteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_3_5_FLASH_LITE.modelId,
            generationConfig = structuredConfigFor(ThinkingLevel.MINIMAL, expenseReceiptSchema)
        )
    }

    private val expenseArgonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_4_ARGON.modelId,
            generationConfig = structuredConfigFor(ThinkingLevel.LOW, expenseReceiptSchema)
        )
    }

    private fun getModel(option: AiModelOption): GenerativeModel = when (option) {
        AiModelOption.GEMINI_3_8_FLASH -> flashModel
        AiModelOption.GEMINI_3_5_FLASH_LITE -> flashLiteModel
        AiModelOption.GEMINI_4_ARGON -> argonModel
    }

    private fun getExpenseReceiptModel(option: AiModelOption): GenerativeModel = when (option) {
        AiModelOption.GEMINI_3_8_FLASH -> expenseFlashModel
        AiModelOption.GEMINI_3_5_FLASH_LITE -> expenseFlashLiteModel
        AiModelOption.GEMINI_4_ARGON -> expenseArgonModel
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    private suspend fun ensureAppCheckToken(forceRefresh: Boolean = false) {
        try {
            val token = FirebaseAppCheck.getInstance()
                .getAppCheckToken(forceRefresh)
                .awaitResult()
            if (token.token.isBlank()) {
                throw AppCheckVerificationException(
                    "App Check returned an empty token (${AppCheckDiagnostics.summary()})."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!forceRefresh) {
                Log.w(TAG, "Initial App Check token check failed, forcing refresh", e)
                try {
                    val refreshed = FirebaseAppCheck.getInstance()
                        .getAppCheckToken(true)
                        .awaitResult()
                    if (refreshed.token.isNotBlank()) return
                } catch (refreshEx: CancellationException) {
                    throw refreshEx
                } catch (refreshEx: Exception) {
                    val detail = refreshEx.localizedMessage ?: refreshEx.javaClass.simpleName
                    throw AppCheckVerificationException(
                        "App Check attestation failed: $detail (${AppCheckDiagnostics.summary()})",
                        refreshEx
                    )
                }
            }
            val detail = e.localizedMessage ?: e.javaClass.simpleName
            throw AppCheckVerificationException(
                "App Check attestation failed: $detail (${AppCheckDiagnostics.summary()})",
                e
            )
        }
    }

    private suspend fun generateWithAppCheckRetry(
        block: suspend () -> GenerateContentResponse
    ): GenerateContentResponse {
        ensureAppCheckToken(forceRefresh = false)
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            if (msg.contains("App Check", ignoreCase = true) || msg.contains("403")) {
                Log.w(TAG, "Gemini call failed with App Check/403; forcing App Check token refresh and retrying once", e)
                ensureAppCheckToken(forceRefresh = true)
                block()
            } else {
                throw e
            }
        }
    }

    suspend fun analyzeDocument(
        inputText: String,
        modelOption: AiModelOption = AiModelOption.GEMINI_3_8_FLASH
    ): DocumentResult = withContext(Dispatchers.IO) {
        val prompt = """
            You are Voyage AI, an expert travel organizer and expense auditor.
            Analyze the following travel text or receipt details and extract structured data according to the JSON schema.

            Classification rules:
            1. Flight itineraries, airline confirmations, e-tickets, and boarding passes MUST have documentType = "travel" and type = "flight" (even if titled "itinerary" or "receipt" and even if a fare total is shown).
            2. Train/rail tickets, rail passes, Shinkansen/Eurostar/Amtrak/metro bookings MUST have documentType = "travel" and type = "train".
            3. Bus/coach tickets, FlixBus/Greyhound/express bus bookings MUST have documentType = "travel" and type = "bus".
            4. Taxi, cab, airport transfer, private chauffeur, or ride-hailing booking confirmations/references MUST have documentType = "travel" and type = "taxi".
            5. Hotel, resort, or lodging bookings MUST have documentType = "travel" and type = "hotel".
            6. Other trip reservations (tours, events, ferries, car rentals) MUST have documentType = "travel" and type = "itinerary".
            7. Standalone point-of-sale purchase receipts, restaurant bills, completed paid taxi fare receipts (without a booking itinerary), and retail invoices MUST have documentType = "expense".

            For travel items, populate type, title, dateTimeStr (actual travel/check-in date & time from the document), startDateTime (actual departure, pickup, or hotel check-in date & time), endDateTime (actual arrival, dropoff, or hotel check-out date & time), timestamp (epoch ms of startDateTime), location, and a thorough details field with all booking refs/PNRs/confirmation numbers, carrier/operator, flight/train/bus/vehicle numbers, stations/terminals, pickup/dropoff, actual departure/arrival times, seats/coach, and for hotels: check-in/check-out dates & times, room type, and address.
            For expense items, populate merchant (provider/vendor), amount (final grand total), currency (3-letter ISO code inferred from symbol/address if needed), isWorkRelated, dateTimeStr, timestamp (epoch milliseconds), and itemsSummary as a concise recommended reason/description for the expense (2-6 words, e.g. "Airport taxi transfer", "Client dinner", "Coffee & snacks" — no itemized line-item billing).

            Text to analyze:
            $inputText
        """.trimIndent()

        try {
            val response = generateWithAppCheckRetry {
                getModel(modelOption).generateContent(prompt)
            }
            parseStructuredResponse(response.text, "Pasted text")
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppCheckVerificationException) {
            Log.e(TAG, e.message ?: "App Check verification failed", e)
            DocumentResult.Error(e.message ?: "App Check verification failed.")
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI text analysis failed for ${modelOption.modelId}", e)
            val baseMsg = e.localizedMessage ?: "Failed to analyze text with ${modelOption.displayName}"
            val enriched = if (baseMsg.contains("App Check", ignoreCase = true)) {
                "$baseMsg (${AppCheckDiagnostics.summary()})"
            } else {
                baseMsg
            }
            DocumentResult.Error(enriched)
        }
    }

    suspend fun analyzeDocumentBytes(
        bytes: ByteArray,
        mimeType: String,
        modelOption: AiModelOption = AiModelOption.GEMINI_3_8_FLASH
    ): DocumentResult = withContext(Dispatchers.IO) {
        if (bytes.size > MAX_INLINE_BYTES) {
            return@withContext DocumentResult.Error("File exceeds the 18 MB limit. Please upload a smaller image or PDF.")
        }

        val normalizedMimeType = when {
            mimeType.startsWith("image/") -> mimeType
            mimeType == "application/pdf" -> mimeType
            else -> "image/jpeg"
        }

        val prompt = """
            You are Voyage AI, an expert travel organizer and expense auditor.
            Analyze the attached document or image and extract structured data according to the JSON schema.

            Classification rules:
            1. Flight itineraries, airline confirmations, e-tickets, and boarding passes MUST have documentType = "travel" and type = "flight" (even if titled "itinerary" or "receipt" and even if a fare total is shown).
            2. Train/rail tickets, rail passes, Shinkansen/Eurostar/Amtrak/metro bookings MUST have documentType = "travel" and type = "train".
            3. Bus/coach tickets, FlixBus/Greyhound/express bus bookings MUST have documentType = "travel" and type = "bus".
            4. Taxi, cab, airport transfer, private chauffeur, or ride-hailing booking confirmations/references MUST have documentType = "travel" and type = "taxi".
            5. Hotel, resort, or lodging bookings MUST have documentType = "travel" and type = "hotel".
            6. Other trip reservations (tours, events, ferries, car rentals) MUST have documentType = "travel" and type = "itinerary".
            7. Standalone point-of-sale purchase receipts, restaurant bills, completed paid taxi fare receipts (without a booking itinerary), and retail invoices MUST have documentType = "expense".

            For travel items, populate type, title, dateTimeStr (actual travel/check-in date & time from the document), startDateTime (actual departure, pickup, or hotel check-in date & time), endDateTime (actual arrival, dropoff, or hotel check-out date & time), timestamp (epoch ms of startDateTime), location, and a thorough details field with all booking refs/PNRs/confirmation numbers, carrier/operator, flight/train/bus/vehicle numbers, stations/terminals, pickup/dropoff, actual departure/arrival times, seats/coach, and for hotels: check-in/check-out dates & times, room type, and address.
            For expense items, populate merchant (provider/vendor), amount (final grand total), currency (3-letter ISO code inferred from symbol/address if needed), isWorkRelated, dateTimeStr, timestamp (epoch milliseconds), and itemsSummary as a concise recommended reason/description for the expense (2-6 words, e.g. "Airport taxi transfer", "Client dinner", "Coffee & snacks" — no itemized line-item billing).
        """.trimIndent()

        try {
            val response = generateWithAppCheckRetry {
                getModel(modelOption).generateContent(
                    content {
                        inlineData(bytes, normalizedMimeType)
                        text(prompt)
                    }
                )
            }
            parseStructuredResponse(response.text, "Uploaded document ($normalizedMimeType)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppCheckVerificationException) {
            Log.e(TAG, e.message ?: "App Check verification failed", e)
            DocumentResult.Error(e.message ?: "App Check verification failed.")
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI multimodal analysis failed for ${modelOption.modelId}", e)
            val baseMsg = e.localizedMessage ?: "Failed to analyze document with ${modelOption.displayName}"
            val enriched = if (baseMsg.contains("App Check", ignoreCase = true)) {
                "$baseMsg (${AppCheckDiagnostics.summary()})"
            } else {
                baseMsg
            }
            DocumentResult.Error(enriched)
        }
    }

    suspend fun analyzeExpenseReceiptBytes(
        bytes: ByteArray,
        mimeType: String,
        modelOption: AiModelOption = AiModelOption.GEMINI_3_8_FLASH
    ): ExpenseReceiptScanResult = withContext(Dispatchers.IO) {
        if (bytes.size > MAX_INLINE_BYTES) {
            return@withContext ExpenseReceiptScanResult.Error("File exceeds the 18 MB limit. Please upload a smaller image or PDF.")
        }

        val normalizedMimeType = when {
            mimeType.startsWith("image/") -> mimeType
            mimeType == "application/pdf" -> mimeType
            else -> "image/jpeg"
        }

        val prompt = """
            You are Voyage AI, an expert travel expense assistant.
            Extract key expense details from the attached receipt, bill, or invoice according to the JSON schema.

            Instructions:
            1. provider: Extract the merchant, vendor, restaurant, hotel, airline, or transport provider name.
            2. amount: Extract the final grand total amount paid (including taxes/service charge/tip). Do NOT break down individual line items.
            3. currency: Return the 3-letter ISO 4217 currency code (e.g. USD, LKR, EUR, GBP, JPY, INR, SGD, MYR, THB, IDR). If only a symbol like Rs., $, €, £, or ¥ is printed, infer the exact ISO currency code from the merchant address, phone prefix, or country on the receipt.
            4. recommendedDescription: Suggest a short, natural 2-6 word reason or purpose for the expense (e.g., "Client lunch meeting", "Airport taxi transfer", "Hotel accommodation", "Coffee & snacks", "Team dinner", "SIM card & mobile data"). Do NOT do itemized billing or list individual purchased items.
            5. isWorkRelated: True if it appears work/business travel related (transport, taxi, flights, hotels, client meals, office/work supplies), else false.
            6. dateTimeStr & timestamp: Extract the receipt date/time if visible, otherwise empty string and 0.
        """.trimIndent()

        try {
            ensureAppCheckToken(forceRefresh = false)
            val jsonText = try {
                streamExpenseReceiptJson(getExpenseReceiptModel(modelOption), bytes, normalizedMimeType, prompt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage.orEmpty()
                if (msg.contains("App Check", ignoreCase = true) || msg.contains("403")) {
                    Log.w(TAG, "Expense receipt scan failed with App Check/403; refreshing token and retrying once", e)
                    ensureAppCheckToken(forceRefresh = true)
                    streamExpenseReceiptJson(getExpenseReceiptModel(modelOption), bytes, normalizedMimeType, prompt)
                } else {
                    throw e
                }
            }

            if (jsonText.isBlank()) {
                return@withContext ExpenseReceiptScanResult.Error("Model returned an empty response.")
            }

            val resultJson = JSONObject(jsonText)
            val provider = resultJson.optSafeString("provider", "Scanned Provider")
            val amount = resultJson.optDouble("amount", 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it }
            val rawCurrency = resultJson.optSafeString("currency", CurrencyConverter.defaultDeviceCurrency())
            val currency = CurrencyConverter.normalizeCurrencyCode(rawCurrency).ifBlank {
                CurrencyConverter.defaultDeviceCurrency()
            }
            val description = resultJson.optSafeString("recommendedDescription", "Travel expense")
            val isWork = resultJson.optBoolean("isWorkRelated", false)
            val dateTimeStr = resultJson.optSafeString("dateTimeStr")
            val parsedTs = resultJson.optLong("timestamp", 0L)

            ExpenseReceiptScanResult.Success(
                ExpenseReceiptDetails(
                    provider = provider,
                    amount = amount,
                    currency = currency,
                    recommendedDescription = description,
                    isWorkRelated = isWork,
                    dateTimeStr = dateTimeStr,
                    timestamp = if (parsedTs > 0L) parsedTs else System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppCheckVerificationException) {
            Log.e(TAG, e.message ?: "App Check verification failed", e)
            ExpenseReceiptScanResult.Error(e.message ?: "App Check verification failed.")
        } catch (e: Exception) {
            Log.e(TAG, "Expense receipt scan failed for ${modelOption.modelId}", e)
            val baseMsg = e.localizedMessage ?: "Failed to scan receipt with ${modelOption.displayName}"
            val enriched = if (baseMsg.contains("App Check", ignoreCase = true)) {
                "$baseMsg (${AppCheckDiagnostics.summary()})"
            } else {
                baseMsg
            }
            ExpenseReceiptScanResult.Error(enriched)
        }
    }

    private suspend fun streamExpenseReceiptJson(
        model: GenerativeModel,
        bytes: ByteArray,
        mimeType: String,
        prompt: String
    ): String {
        val buffer = StringBuilder()
        val requestContent = content {
            inlineData(bytes, mimeType)
            text(prompt)
        }
        model.generateContentStream(requestContent).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        return buffer.toString().trim()
    }

    private fun JSONObject.optSafeString(key: String, default: String = ""): String {
        if (!has(key) || isNull(key)) return default
        return optString(key, default).takeIf { it.isNotBlank() && it != "null" } ?: default
    }

    private fun normalizeTravelType(
        rawType: String,
        title: String,
        details: String,
        location: String
    ): String {
        val cleaned = rawType.trim().lowercase()
        when {
            cleaned == "flight" || cleaned == "flights" || cleaned.contains("flight") || cleaned.contains("boarding") || cleaned.contains("airline") -> return "flight"
            cleaned == "train" || cleaned == "trains" || cleaned.contains("train") || cleaned.contains("rail") -> return "train"
            cleaned == "bus" || cleaned == "buses" || cleaned.contains("bus") || cleaned.contains("coach") -> return "bus"
            cleaned == "taxi" || cleaned == "taxis" || cleaned.contains("taxi") || cleaned.contains("cab") || cleaned.contains("transfer") -> return "taxi"
            cleaned == "hotel" || cleaned == "hotels" || cleaned.contains("hotel") || cleaned.contains("lodging") -> return "hotel"
        }

        val combined = "$title\n$details\n$location".lowercase()
        val hasTaxiSignal = combined.contains("taxi") ||
            combined.contains("cab ") ||
            combined.contains("uber") ||
            combined.contains("lyft") ||
            combined.contains("grab") ||
            combined.contains("chauffeur") ||
            combined.contains("airport transfer") ||
            combined.contains("private transfer")

        val hasBusSignal = combined.contains("flixbus") ||
            combined.contains("greyhound") ||
            combined.contains("megabus") ||
            combined.contains("shuttle bus") ||
            combined.contains("express bus") ||
            combined.contains("coach service") ||
            Regex("""\bbus\b""").containsMatchIn(combined)

        val hasTrainSignal = combined.contains("shinkansen") ||
            combined.contains("eurostar") ||
            combined.contains("amtrak") ||
            combined.contains("tgv") ||
            combined.contains("railway") ||
            combined.contains("rail pass") ||
            combined.contains("train no") ||
            combined.contains("platform ") ||
            Regex("""\btrain\b""").containsMatchIn(combined)

        val hasHotelSignal = combined.contains("hotel") ||
            combined.contains("check-in") ||
            combined.contains("check-out") ||
            combined.contains("room type") ||
            combined.contains("resort") ||
            combined.contains("airbnb")

        val hasFlightSignal = combined.contains("flight") ||
            combined.contains("boarding pass") ||
            combined.contains("airlines") ||
            combined.contains("airways") ||
            combined.contains("pnr") ||
            combined.contains("terminal") ||
            combined.contains("airport") ||
            Regex("""\b[A-Z]{3}\s*(?:->|→|-|to)\s*[A-Z]{3}\b""").containsMatchIn("$title $location $details")

        return when {
            hasTaxiSignal -> "taxi"
            hasBusSignal -> "bus"
            hasTrainSignal -> "train"
            hasFlightSignal -> "flight"
            hasHotelSignal -> "hotel"
            else -> "itinerary"
        }
    }

    private fun parseStructuredResponse(rawText: String?, rawSourceText: String): DocumentResult {
        val jsonText = rawText?.trim().orEmpty()
        if (jsonText.isEmpty()) {
            return DocumentResult.Error("Model returned an empty response.")
        }

        return try {
            val resultJson = JSONObject(jsonText)
            when (val docType = resultJson.optSafeString("documentType").lowercase()) {
                "travel" -> {
                    val title = resultJson.optSafeString("title", "Scanned Travel Item")
                    val location = resultJson.optSafeString("location")
                    val details = resultJson.optSafeString("details")
                    val rawType = resultJson.optSafeString("type", "itinerary")
                    val normalizedType = normalizeTravelType(rawType, title, details, location)

                    val rawStart = resultJson.optSafeString("startDateTime")
                    val rawEnd = resultJson.optSafeString("endDateTime")
                    val rawDateTime = resultJson.optSafeString("dateTimeStr")

                    val formattedStart = TravelDateUtils.formatReadableDateTime(rawStart).ifBlank {
                        TravelDateUtils.formatReadableDateTime(rawDateTime)
                    }
                    val formattedEnd = TravelDateUtils.formatReadableDateTime(rawEnd)

                    val resolvedEpoch = TravelDateUtils.parseDateTimeToEpochMillis(rawStart)
                        ?: TravelDateUtils.parseDateTimeToEpochMillis(rawDateTime)
                        ?: resultJson.optLong("timestamp", 0L).takeIf { it > 1_000_000_000_000L }
                        ?: System.currentTimeMillis()

                    val displayDateTime = when {
                        formattedStart.isNotBlank() -> formattedStart
                        rawDateTime.isNotBlank() -> TravelDateUtils.formatReadableDateTime(rawDateTime)
                        else -> TravelDateUtils.formatEpochShort(resolvedEpoch)
                    }

                    val travelItem = TravelItem(
                        type = normalizedType,
                        title = title,
                        dateTimeStr = displayDateTime,
                        timestamp = resolvedEpoch,
                        location = location,
                        details = details,
                        startDateTime = formattedStart,
                        endDateTime = formattedEnd
                    )
                    DocumentResult.Travel(travelItem)
                }
                "expense" -> {
                    val parsedTs = resultJson.optLong("timestamp", 0L)
                    val normalizedCurr = CurrencyConverter.normalizeCurrencyCode(
                        resultJson.optSafeString("currency", CurrencyConverter.defaultDeviceCurrency())
                    ).ifBlank { CurrencyConverter.defaultDeviceCurrency() }
                    val expenseItem = ExpenseItem(
                        merchant = resultJson.optSafeString("merchant", "Scanned Merchant"),
                        amount = resultJson.optDouble("amount", 0.0),
                        currency = normalizedCurr,
                        isWorkRelated = resultJson.optBoolean("isWorkRelated", false),
                        dateTimeStr = resultJson.optSafeString("dateTimeStr"),
                        timestamp = if (parsedTs > 0L) parsedTs else System.currentTimeMillis(),
                        itemsSummary = resultJson.optSafeString("itemsSummary", "Travel expense"),
                        rawText = rawSourceText
                    )
                    DocumentResult.Expense(expenseItem)
                }
                else -> {
                    Log.e(TAG, "Unknown docType: $docType. Payload: $jsonText")
                    DocumentResult.Error("Could not auto-categorize document.")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse structured JSON: $jsonText", e)
            DocumentResult.Error("Failed to parse structured AI output: ${e.localizedMessage}")
        }
    }
}
