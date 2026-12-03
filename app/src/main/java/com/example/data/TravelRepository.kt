package com.example.data

import kotlinx.coroutines.flow.Flow

class TravelRepository(private val appDao: AppDao) {
    
    // --- Trips ---
    val allTrips: Flow<List<Trip>> = appDao.getAllTrips()

    suspend fun insertTrip(trip: Trip): Long {
        return appDao.insertTrip(trip)
    }

    suspend fun updateTrip(trip: Trip) {
        appDao.updateTrip(trip)
    }

    suspend fun setTripArchived(tripId: Int, archived: Boolean, archivedAt: Long) {
        appDao.setTripArchived(tripId, archived, archivedAt)
    }

    suspend fun deleteTrip(tripId: Int) {
        appDao.deleteTripAndAllRelatedData(tripId)
    }

    // --- Travel Items ---
    fun getTravelItemsByTrip(tripId: Int): Flow<List<TravelItem>> {
        return appDao.getTravelItemsByTrip(tripId)
    }

    suspend fun insertTravelItem(item: TravelItem) {
        appDao.insertTravelItem(item)
    }

    suspend fun updateTravelItem(item: TravelItem) {
        appDao.updateTravelItem(item)
    }

    suspend fun updateTravelItemType(id: Int, type: String) {
        appDao.updateTravelItemType(id, type)
    }

    suspend fun updateTravelItemStatus(id: Int, status: String) {
        appDao.updateTravelItemStatus(id, status)
    }

    suspend fun updateTravelItemDocument(id: Int, documentPath: String, documentMimeType: String, documentName: String) {
        appDao.updateTravelItemDocument(id, documentPath, documentMimeType, documentName)
    }

    suspend fun deleteTravelItem(id: Int) {
        appDao.deleteTravelItemById(id)
    }

    // --- Expenses ---
    fun getExpensesByTrip(tripId: Int): Flow<List<ExpenseItem>> {
        return appDao.getExpensesByTrip(tripId)
    }

    suspend fun insertExpense(item: ExpenseItem) {
        appDao.insertExpense(item)
    }

    suspend fun updateExpenseReceipt(id: Int, receiptPath: String, receiptMimeType: String, receiptName: String) {
        appDao.updateExpenseReceipt(id, receiptPath, receiptMimeType, receiptName)
    }

    suspend fun deleteExpense(id: Int) {
        appDao.deleteExpenseById(id)
    }
}
