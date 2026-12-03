package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TravelDateUtils {
    private val parsePatternsWithTime = listOf(
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "MMM d, yyyy, h:mm a",
        "MMM d, yyyy h:mm a",
        "MMMM d, yyyy, h:mm a",
        "MMMM d, yyyy h:mm a",
        "MMM d, yyyy, HH:mm",
        "MMM d, yyyy HH:mm",
        "d MMM yyyy, HH:mm",
        "d MMM yyyy HH:mm",
        "d MMM yyyy, h:mm a",
        "d MMM yyyy h:mm a",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy h:mm a",
        "MM/dd/yyyy h:mm a",
        "yyyy/MM/dd HH:mm"
    )

    private val parsePatternsDateOnly = listOf(
        "yyyy-MM-dd",
        "MMM d, yyyy",
        "MMMM d, yyyy",
        "d MMM yyyy",
        "d MMMM yyyy",
        "dd/MM/yyyy",
        "MM/dd/yyyy",
        "yyyy/MM/dd"
    )

    private val displayWithTimeFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.US)

    private val displayDateOnlyFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM d, yyyy", Locale.US)

    private fun cleanCandidate(raw: String): String {
        var s = raw.trim()
        val prefixes = listOf(
            "check-in:", "check in:", "checkin:",
            "check-out:", "check out:", "checkout:",
            "departure:", "depart:", "pickup:", "date:", "on "
        )
        var changed = true
        while (changed) {
            changed = false
            val lower = s.lowercase(Locale.ROOT)
            for (p in prefixes) {
                if (lower.startsWith(p)) {
                    s = s.substring(p.length).trim()
                    changed = true
                }
            }
        }
        // If range like "Jun 29, 2026 -> Jul 05, 2026", parse the start date
        for (sep in listOf("->", "→", " to ", " - ")) {
            if (s.contains(sep)) {
                val left = s.substringBefore(sep).trim()
                if (left.length >= 6) {
                    s = left
                    break
                }
            }
        }
        // Strip trailing timezone codes like "JST", "UTC", "GMT", "+09:00" if attached
        s = s.replace(Regex("""\s*\([A-Z]{2,5}\)\s*$"""), "").trim()
        s = s.replace(Regex("""\s+(UTC|GMT|JST|SGT|IST|EST|PST|CET|BST)$""", RegexOption.IGNORE_CASE), "").trim()
        return s
    }

    fun parseDateTimeToEpochMillis(raw: String): Long? {
        if (raw.isBlank()) return null
        val candidate = cleanCandidate(raw)
        if (candidate.isBlank()) return null

        for (pattern in parsePatternsWithTime) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(candidate)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }

        for (pattern in parsePatternsDateOnly) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(candidate)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }

        return null
    }

    fun formatReadableDateTime(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""

        val candidate = cleanCandidate(cleaned)
        for (pattern in parsePatternsWithTime) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(candidate)
                if (date != null) {
                    return displayWithTimeFormat.format(date)
                }
            } catch (_: Exception) {
            }
        }
        for (pattern in parsePatternsDateOnly) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(candidate)
                if (date != null) {
                    return displayDateOnlyFormat.format(date)
                }
            } catch (_: Exception) {
            }
        }
        return cleaned
    }

    fun formatEpochShort(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMillis))
    }
}
