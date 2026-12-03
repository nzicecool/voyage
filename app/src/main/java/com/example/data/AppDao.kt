package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // --- Trips ---
    @Query("SELECT * FROM trips ORDER BY id DESC")
    fun getAllTrips(): Flow<List<Trip>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: Trip): Long

    @Update
    suspend fun updateTrip(trip: Trip)

    @Query("UPDATE trips SET isArchived = :isArchived, archivedAt = :archivedAt WHERE id = :id")
    suspend fun setTripArchived(id: Int, isArchived: Boolean, archivedAt: Long)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteTripOnly(id: Int)

    @Query("DELETE FROM travel_items WHERE tripId = :tripId")
    suspend fun deleteTravelItemsByTrip(tripId: Int)

    @Query("DELETE FROM expense_items WHERE tripId = :tripId")
    suspend fun deleteExpensesByTrip(tripId: Int)

    @Transaction
    suspend fun deleteTripAndAllRelatedData(tripId: Int) {
        deleteTripOnly(tripId)
        deleteTravelItemsByTrip(tripId)
        deleteExpensesByTrip(tripId)
    }

    // --- Travel Items DAO ---
    @Query("SELECT * FROM travel_items WHERE tripId = :tripId ORDER BY timestamp ASC")
    fun getTravelItemsByTrip(tripId: Int): Flow<List<TravelItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTravelItem(item: TravelItem)

    @Update
    suspend fun updateTravelItem(item: TravelItem)

    @Query("UPDATE travel_items SET type = :type WHERE id = :id")
    suspend fun updateTravelItemType(id: Int, type: String)

    @Query("UPDATE travel_items SET status = :status WHERE id = :id")
    suspend fun updateTravelItemStatus(id: Int, status: String)

    @Query("UPDATE travel_items SET documentPath = :documentPath, documentMimeType = :documentMimeType, documentName = :documentName WHERE id = :id")
    suspend fun updateTravelItemDocument(id: Int, documentPath: String, documentMimeType: String, documentName: String)

    @Query("DELETE FROM travel_items WHERE id = :id")
    suspend fun deleteTravelItemById(id: Int)

    // --- Expense Items DAO ---
    @Query("SELECT * FROM expense_items WHERE tripId = :tripId ORDER BY timestamp DESC")
    fun getExpensesByTrip(tripId: Int): Flow<List<ExpenseItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(item: ExpenseItem)

    @Query("UPDATE expense_items SET receiptPath = :receiptPath, receiptMimeType = :receiptMimeType, receiptName = :receiptName WHERE id = :id")
    suspend fun updateExpenseReceipt(id: Int, receiptPath: String, receiptMimeType: String, receiptName: String)

    @Query("DELETE FROM expense_items WHERE id = :id")
    suspend fun deleteExpenseById(id: Int)
}
