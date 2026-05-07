package com.websmithing.gpstracker.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Insert
    suspend fun insertTrip(trip: TripEntity): Long

    @Update
    suspend fun updateTrip(trip: TripEntity)

    @Query("SELECT * FROM trips ORDER BY startTime DESC")
    fun getAllTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :tripId")
    suspend fun getTripById(tripId: Long): TripEntity?

    @Insert
    suspend fun insertPoint(point: TripPointEntity)

    @Query("SELECT * FROM trip_points WHERE tripId = :tripId ORDER BY timestamp ASC")
    fun getPointsForTrip(tripId: Long): Flow<List<TripPointEntity>>

    @Query("SELECT * FROM trip_points WHERE tripId = :tripId ORDER BY timestamp ASC")
    suspend fun getPointsForTripSync(tripId: Long): List<TripPointEntity>

    @Query("SELECT SUM(totalDistance) FROM trips")
    fun getTotalDistance(): Flow<Float?>

    @Query("SELECT MAX(maxSpeed) FROM trips")
    fun getMaxSpeedAllTime(): Flow<Float?>

    @Query("SELECT COUNT(*) FROM trips")
    fun getTripCount(): Flow<Int>

    @Query("SELECT SUM(harshEvents) FROM trips")
    fun getTotalHarshEvents(): Flow<Int?>

    @Query("SELECT AVG(maxGForce) FROM trips")
    fun getAverageMaxGForce(): Flow<Float?>

    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()

    @Query("DELETE FROM trip_points")
    suspend fun deleteAllPoints()

    @Query("DELETE FROM trips WHERE id = :tripId")
    suspend fun deleteTrip(tripId: Long)

    @Query("DELETE FROM trip_points WHERE tripId = :tripId")
    suspend fun deletePointsForTrip(tripId: Long)

    @Transaction
    suspend fun deleteTripAndPoints(tripId: Long) {
        deletePointsForTrip(tripId)
        deleteTrip(tripId)
    }

    // Achievement Queries
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievement(achievement: AchievementEntity)

    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC")
    fun getAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE id = :id")
    suspend fun getAchievementById(id: String): AchievementEntity?

    @Query("SELECT * FROM trips WHERE startTime >= :since")
    fun getTripsSince(since: Long): Flow<List<TripEntity>>

    // Performance Records
    @Insert
    suspend fun insertPerformanceRecord(record: PerformanceRecord)

    @Query("SELECT * FROM performance_records ORDER BY timestamp DESC")
    fun getAllPerformanceRecords(): Flow<List<PerformanceRecord>>
}
