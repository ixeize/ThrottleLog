package com.websmithing.gpstracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TripEntity::class, TripPointEntity::class, AchievementEntity::class, PerformanceRecord::class],
    version = 7,
    exportSchema = true
)
abstract class TripDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao

    companion object {
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE trips ADD COLUMN weatherTemp REAL")
                database.execSQL("ALTER TABLE trips ADD COLUMN weatherCondition TEXT")
            }
        }
    }
}
