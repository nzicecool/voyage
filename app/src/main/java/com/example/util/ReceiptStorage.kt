package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.ExpenseItem
import com.example.data.TravelItem
import com.example.data.Trip
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ReceiptAttachment(
    val path: String,
    val mimeType: String,
    val name: String
)

object ReceiptStorage {
    private const val RECEIPTS_DIR = "receipts"
    const val DOCUMENTS_DIR = "documents"
    private const val CLAIMS_DIR = "claims"

    fun saveBytes(
        context: Context,
        bytes: ByteArray,
        mimeType: String,
        originalName: String = "Receipt",
        subDir: String = RECEIPTS_DIR
    ): ReceiptAttachment? {
        if (bytes.isEmpty()) return null
        return try {
            val dir = File(context.filesDir, subDir)
            if (!dir.exists()) dir.mkdirs()

            val normalizedMime = mimeType.lowercase(Locale.ROOT).ifBlank { "image/jpeg" }
            val ext = when {
                normalizedMime.contains("pdf") -> "pdf"
                normalizedMime.contains("png") -> "png"
                normalizedMime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val prefix = if (subDir == DOCUMENTS_DIR) "doc" else "receipt"
            val fileName = "${prefix}_${UUID.randomUUID()}.$ext"
            val destFile = File(dir, fileName)
            destFile.writeBytes(bytes)

            val displayName = originalName.ifBlank { "$prefix.$ext" }
            ReceiptAttachment(
                path = destFile.absolutePath,
                mimeType = normalizedMime,
                name = displayName
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveFromUri(
        context: Context,
        uri: Uri,
        fallbackName: String = "Receipt",
        subDir: String = RECEIPTS_DIR
    ): ReceiptAttachment? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (bytes.isEmpty()) return null
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val displayName = resolveDisplayName(context, uri) ?: fallbackName
            saveBytes(context, bytes, mimeType, displayName, subDir)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx != -1) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    fun decodeSampledBitmap(path: String, maxDimensionPx: Int = 1024): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0) return null

            var sampleSize = 1
            while (width / sampleSize > maxDimensionPx || height / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, opts)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun openReceiptFile(context: Context, path: String, mimeType: String) {
        val file = File(path)
        if (!file.exists()) {
            Toast.makeText(context, "Receipt file not found.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val resolvedMime = mimeType.ifBlank {
                if (file.extension.equals("pdf", true)) "application/pdf" else "image/*"
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open Receipt"))
        } catch (e: Exception) {
            Toast.makeText(context, "No app available to open this receipt.", Toast.LENGTH_SHORT).show()
        }
    }

    fun buildBusinessClaimReport(
        trip: Trip,
        expenses: List<ExpenseItem>,
        homeCurrency: String,
        convertToHome: (Double, String) -> Double
    ): String {
        val businessExpenses = expenses.filter { it.isWorkRelated }
        val personalExpenses = expenses.filter { !it.isWorkRelated }
        val reportDate = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date())
        val codeText = trip.companyCode.ifBlank { "Not specified" }
        val statusText = if (trip.isCompleted) "COMPLETED" else "IN PROGRESS"

        val sb = StringBuilder()
        sb.appendLine("BUSINESS TRAVEL EXPENSE CLAIM SUMMARY")
        sb.appendLine("======================================")
        sb.appendLine("Trip: ${trip.name}")
        if (trip.description.isNotBlank()) {
            sb.appendLine("Description: ${trip.description}")
        }
        sb.appendLine("Trip Type: ${trip.tripType}")
        sb.appendLine("Company Code / Ref: $codeText")
        sb.appendLine("Trip Status: $statusText")
        sb.appendLine("Generated: $reportDate")
        sb.appendLine()

        val byCurrency = businessExpenses.groupBy { it.currency.uppercase(Locale.ROOT) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        sb.appendLine("CLAIMABLE BUSINESS TOTALS")
        sb.appendLine("-------------------------")
        if (businessExpenses.isEmpty()) {
            sb.appendLine("No business expenses recorded.")
        } else {
            byCurrency.forEach { (curr, total) ->
                sb.appendLine("• $curr ${"%,.2f".format(total)}")
            }
            if (homeCurrency.isNotBlank()) {
                val totalHome = businessExpenses.sumOf { convertToHome(it.amount, it.currency) }
                sb.appendLine("• Estimated Total ($homeCurrency): $homeCurrency ${"%,.2f".format(totalHome)}")
            }
        }
        val missingReceipts = businessExpenses.count { it.receiptPath.isBlank() }
        sb.appendLine("Receipts Verified: ${businessExpenses.size - missingReceipts} / ${businessExpenses.size}")
        if (personalExpenses.isNotEmpty() && homeCurrency.isNotBlank()) {
            val personalHome = personalExpenses.sumOf { convertToHome(it.amount, it.currency) }
            sb.appendLine("Personal (Non-Claimable): $homeCurrency ${"%,.2f".format(personalHome)} (${personalExpenses.size} items)")
        } else if (personalExpenses.isNotEmpty()) {
            sb.appendLine("Personal (Non-Claimable): ${personalExpenses.size} items excluded")
        }
        sb.appendLine()

        sb.appendLine("ITEMIZED CLAIMABLE EXPENSES (${businessExpenses.size})")
        sb.appendLine("------------------------------------")
        businessExpenses.forEachIndexed { index, item ->
            val homePart = if (homeCurrency.isNotBlank() && !item.currency.equals(homeCurrency, true)) {
                " (≈ $homeCurrency ${"%,.2f".format(convertToHome(item.amount, item.currency))})"
            } else {
                ""
            }
            val receiptStatus = if (item.receiptPath.isNotBlank()) {
                "Attached (${item.receiptName.ifBlank { File(item.receiptPath).name }})"
            } else {
                "MISSING RECEIPT"
            }
            sb.appendLine("${index + 1}. ${item.merchant} — ${item.currency} ${"%,.2f".format(item.amount)}$homePart")
            sb.appendLine("   Date: ${item.dateTimeStr}")
            sb.appendLine("   Items: ${item.itemsSummary.ifBlank { "Business expense" }}")
            sb.appendLine("   Receipt: $receiptStatus")
        }
        return sb.toString().trim()
    }

    fun shareClaimBundle(
        context: Context,
        trip: Trip,
        expenses: List<ExpenseItem>,
        homeCurrency: String,
        convertToHome: (Double, String) -> Double
    ) {
        val reportText = buildBusinessClaimReport(trip, expenses, homeCurrency, convertToHome)
        try {
            val dir = File(context.filesDir, CLAIMS_DIR)
            if (!dir.exists()) dir.mkdirs()
            val safeTripName = trip.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "trip" }
            val reportFile = File(dir, "claim_${safeTripName}_${trip.id}.txt")
            reportFile.writeText(reportText)

            val uris = ArrayList<Uri>()
            uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", reportFile))

            expenses.filter { it.isWorkRelated && it.receiptPath.isNotBlank() }.forEach { item ->
                val receiptFile = File(item.receiptPath)
                if (receiptFile.exists()) {
                    uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", receiptFile))
                }
            }

            val subjectCode = if (trip.companyCode.isNotBlank()) " [${trip.companyCode}]" else ""
            val shareIntent = if (uris.size > 1) {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_SUBJECT, "Expense Claim: ${trip.name}$subjectCode")
                    putExtra(Intent.EXTRA_TEXT, reportText)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Expense Claim: ${trip.name}$subjectCode")
                    putExtra(Intent.EXTRA_TEXT, reportText)
                }
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export Expense Claim"))
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to export claim: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun buildTripArchiveReport(
        trip: Trip,
        travelItems: List<TravelItem>,
        expenses: List<ExpenseItem>,
        homeCurrency: String,
        convertToHome: (Double, String) -> Double
    ): String {
        val sb = StringBuilder()
        val archivedDate = if (trip.archivedAt > 0L) {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(trip.archivedAt))
        } else {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date())
        }
        sb.appendLine("COMPLETE TRIP ARCHIVE DOSSIER")
        sb.appendLine("==============================")
        sb.appendLine("Trip: ${trip.name}")
        if (trip.description.isNotBlank()) {
            sb.appendLine("Description: ${trip.description}")
        }
        sb.appendLine("Trip Type: ${trip.tripType}")
        if (trip.tripType.equals("Business", true) && trip.companyCode.isNotBlank()) {
            sb.appendLine("Company Code / Ref: ${trip.companyCode}")
        }
        sb.appendLine("Archived On: $archivedDate")
        sb.appendLine()

        sb.appendLine("ITINERARIES & STAYS (${travelItems.size})")
        sb.appendLine("------------------------------------")
        if (travelItems.isEmpty()) {
            sb.appendLine("No travel plans or bookings recorded.")
        } else {
            travelItems.forEachIndexed { idx, item ->
                sb.appendLine("${idx + 1}. [${item.type.uppercase(Locale.ROOT)}] ${item.title} (${item.status})")
                if (item.type.equals("hotel", true)) {
                    if (item.startDateTime.isNotBlank()) sb.appendLine("   Check-in: ${item.startDateTime}")
                    if (item.endDateTime.isNotBlank()) sb.appendLine("   Check-out: ${item.endDateTime}")
                    if (item.startDateTime.isBlank() && item.dateTimeStr.isNotBlank()) {
                        sb.appendLine("   Dates: ${item.dateTimeStr}")
                    }
                } else {
                    val primaryTime = item.startDateTime.ifBlank { item.dateTimeStr }
                    if (primaryTime.isNotBlank()) sb.appendLine("   Date / Departure: $primaryTime")
                    if (item.endDateTime.isNotBlank()) sb.appendLine("   Arrival: ${item.endDateTime}")
                }
                if (item.location.isNotBlank()) sb.appendLine("   Location: ${item.location}")
                if (item.details.isNotBlank()) sb.appendLine("   Details: ${item.details}")
                if (item.documentPath.isNotBlank()) {
                    sb.appendLine("   Document: ${item.documentName.ifBlank { File(item.documentPath).name }}")
                }
            }
        }
        sb.appendLine()

        val effectiveHome = homeCurrency.ifBlank { CurrencyConverter.defaultDeviceCurrency() }
        val totalHome = expenses.sumOf { convertToHome(it.amount, it.currency) }
        sb.appendLine("EXPENSES (${expenses.size}) — Total: $effectiveHome ${"%,.2f".format(Locale.US, totalHome)}")
        sb.appendLine("------------------------------------")
        if (expenses.isEmpty()) {
            sb.appendLine("No expenses recorded.")
        } else {
            expenses.forEachIndexed { idx, exp ->
                val curr = CurrencyConverter.normalizeCurrencyCode(exp.currency).ifBlank { effectiveHome }
                val convPart = if (curr != effectiveHome && CurrencyConverter.canConvert(curr, effectiveHome)) {
                    " (≈ $effectiveHome ${"%,.2f".format(Locale.US, convertToHome(exp.amount, curr))})"
                } else ""
                val kind = if (exp.isWorkRelated) "Work/Business" else "Personal"
                sb.appendLine("${idx + 1}. ${exp.merchant} — $curr ${"%,.2f".format(Locale.US, exp.amount)}$convPart [$kind]")
                sb.appendLine("   Date: ${exp.dateTimeStr}")
                if (exp.itemsSummary.isNotBlank()) sb.appendLine("   Reason: ${exp.itemsSummary}")
                if (exp.receiptPath.isNotBlank()) {
                    sb.appendLine("   Receipt: ${exp.receiptName.ifBlank { File(exp.receiptPath).name }}")
                }
            }
        }
        return sb.toString().trim()
    }

    fun shareTripArchiveBundle(
        context: Context,
        trip: Trip,
        travelItems: List<TravelItem>,
        expenses: List<ExpenseItem>,
        homeCurrency: String,
        convertToHome: (Double, String) -> Double
    ) {
        val archiveText = buildTripArchiveReport(trip, travelItems, expenses, homeCurrency, convertToHome)
        try {
            val dir = File(context.filesDir, CLAIMS_DIR)
            if (!dir.exists()) dir.mkdirs()
            val safeTripName = trip.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "trip" }
            val archiveFile = File(dir, "archive_${safeTripName}_${trip.id}.txt")
            archiveFile.writeText(archiveText)

            val uris = ArrayList<Uri>()
            uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archiveFile))

            travelItems.filter { it.documentPath.isNotBlank() }.forEach { item ->
                val f = File(item.documentPath)
                if (f.exists()) uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
            }
            expenses.filter { it.receiptPath.isNotBlank() }.forEach { exp ->
                val f = File(exp.receiptPath)
                if (f.exists()) uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
            }

            val shareIntent = if (uris.size > 1) {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_SUBJECT, "Trip Archive: ${trip.name}")
                    putExtra(Intent.EXTRA_TEXT, archiveText)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Trip Archive: ${trip.name}")
                    putExtra(Intent.EXTRA_TEXT, archiveText)
                }
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export Complete Trip Archive"))
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to export trip archive: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }
}
