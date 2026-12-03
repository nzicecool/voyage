package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String = "",
    val tripType: String = "Personal", // "Personal" or "Business"
    val companyCode: String = "", // Company assigned code or reference for Business trips
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val archivedAt: Long = 0L
)

@Entity(tableName = "travel_items")
data class TravelItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val tripId: Int = 0,
    val type: String, // "flight", "train", "bus", "taxi", "hotel", "itinerary", "plan"
    val title: String, // e.g., "Flight SQ12 to Tokyo"
    val dateTimeStr: String, // Readable actual itinerary/check-in summary
    val timestamp: Long, // Epoch timestamp of actual itinerary/check-in for sorting
    val location: String, // Location or destination
    val details: String, // Formatted extracted details (e.g. Booking ID, Airline, Room info)
    val status: String = "Upcoming", // "Upcoming", "Completed"
    val documentPath: String = "", // Internal storage path to kept reference document
    val documentMimeType: String = "", // MIME type of kept reference document
    val documentName: String = "", // Original display name of kept reference document
    val startDateTime: String = "", // Actual departure / pickup / hotel check-in date & time
    val endDateTime: String = "" // Actual arrival / dropoff / hotel check-out date & time
)

@Entity(tableName = "expense_items")
data class ExpenseItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val tripId: Int = 0,
    val merchant: String, // Vendor / Store name
    val amount: Double, // Extracted amount
    val currency: String, // Currency code, e.g. "USD", "EUR", "JPY"
    val isWorkRelated: Boolean, // True for work/business related, False for personal
    val dateTimeStr: String, // Date of purchase
    val timestamp: Long, // Chronological sorting
    val itemsSummary: String, // Brief summary of what was purchased
    val rawText: String, // Original scanned text for offline reference
    val receiptPath: String = "", // Internal storage path to attached receipt image/PDF
    val receiptMimeType: String = "", // MIME type of attached receipt
    val receiptName: String = "" // Display filename of attached receipt
)
