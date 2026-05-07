package com.websmithing.gpstracker.data.repository

import android.location.Location
import com.websmithing.gpstracker.data.local.TripEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class GForceData(val x: Float, val y: Float, val total: Float)

data class WeeklyStats(
    val tripCount: Int,
    val maxSpeed: Float,
    val avgSpeed: Float,
    val topRoad: String?
)

interface LocationRepository {
    val latestLocation: StateFlow<Location?>
    val liveSpeed: StateFlow<Float>
    val totalDistance: StateFlow<Float>
    val maxSpeed: StateFlow<Float>
    val avgSpeed: StateFlow<Float>
    
    val liveGForce: StateFlow<GForceData>
    val currentSpeedLimit: StateFlow<Float?>

    val allTrips: Flow<List<TripEntity>>
    val totalDistanceAllTime: Flow<Float>
    val maxSpeedAllTime: Flow<Float>
    val tripCount: Flow<Int>
    val drivingScore: Flow<Int> // 0 (Smooth) to 100 (Aggressive)
    val weeklyStats: Flow<WeeklyStats?>

    // Performance Section
    val isPerformanceMode: StateFlow<Boolean>
    val performanceType: StateFlow<String> // "0-60", "1/4 MILE", "LAP"
    val performanceState: StateFlow<String>
    val performanceTime: StateFlow<Float>
    val lastLapTime: StateFlow<Float>
    val lapCount: StateFlow<Int>
    val performanceResults: Flow<List<com.websmithing.gpstracker.data.local.PerformanceRecord>>

    fun setPerformanceMode(enabled: Boolean)
    fun setPerformanceType(type: String)
    fun resetPerformanceTimer()
    fun setLapStartPoint()

    suspend fun startNewTrip(): Long
    suspend fun stopCurrentTrip()
    suspend fun saveLocation(location: Location)
    suspend fun saveLocationWithGForce(location: Location, gX: Float, gY: Float, gTotal: Float)
    suspend fun updateLiveGForce(x: Float, y: Float, total: Float)
    suspend fun resetLocationState()
    suspend fun getTripPoints(tripId: Long): List<com.websmithing.gpstracker.data.local.TripPointEntity>
    fun getAchievements(): Flow<List<com.websmithing.gpstracker.data.local.AchievementEntity>>
    fun getAllPossibleAchievements(): List<com.websmithing.gpstracker.data.local.AchievementEntity>
    suspend fun clearAllData()
    suspend fun deleteTrip(tripId: Long)
}
