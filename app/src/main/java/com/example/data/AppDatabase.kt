package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Trip::class, TravelItem::class, ExpenseItem::class], version = 5, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN tripType TEXT NOT NULL DEFAULT 'Personal'")
                db.execSQL("ALTER TABLE trips ADD COLUMN companyCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE trips ADD COLUMN isCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE expense_items ADD COLUMN receiptPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expense_items ADD COLUMN receiptMimeType TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expense_items ADD COLUMN receiptName TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE travel_items ADD COLUMN documentPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE travel_items ADD COLUMN documentMimeType TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE travel_items ADD COLUMN documentName TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN archivedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE travel_items ADD COLUMN startDateTime TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE travel_items ADD COLUMN endDateTime TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "travel_support_db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
