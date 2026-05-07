package com.websmithing.gpstracker.data.repository

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {

    suspend fun setTrackingState(isTracking: Boolean)
    fun isTracking(): Flow<Boolean>
    suspend fun getCurrentTrackingState(): Boolean

    suspend fun saveTrackingInterval(intervalSeconds: Int)
    fun getTrackingInterval(): Flow<Int>
    suspend fun getCurrentTrackingInterval(): Int

    fun getUnitSystem(): Flow<String>
    suspend fun getCurrentUnitSystem(): String
    suspend fun saveUnitSystem(system: String)

    fun getGpsAccuracyThreshold(): Flow<Int>
    suspend fun setGpsAccuracyThreshold(meters: Int)

    fun getMinMovingSpeed(): Flow<Float>
    suspend fun setMinMovingSpeed(speedMs: Float)

    fun getAutoStopInactivity(): Flow<Int>
    suspend fun setAutoStopInactivity(minutes: Int)

    // Maintenance
    fun getOilChangeInterval(): Flow<Int>
    suspend fun setOilChangeInterval(miles: Int)
    fun getTireRotationInterval(): Flow<Int>
    suspend fun setTireRotationInterval(miles: Int)
    fun getLastOilChangeMileage(): Flow<Float>
    suspend fun setLastOilChangeMileage(miles: Float)
    fun getLastTireRotationMileage(): Flow<Float>
    suspend fun setLastTireRotationMileage(miles: Float)

    suspend fun saveCurrentTripState(tripId: Long?, speedSum: Float, pointCount: Int, totalDistance: Float, maxSpeed: Float, startTime: Long)
    suspend fun getCurrentTripId(): Long?
    suspend fun getSpeedSum(): Float
    suspend fun getPointCount(): Int
    suspend fun getTotalDistance(): Float
    suspend fun getMaxSpeed(): Float
    suspend fun getStartTime(): Long
    suspend fun clearCurrentTripState()

    // Advanced & Customization Settings
    fun getSpeedSmoothing(): Flow<Boolean>
    suspend fun setSpeedSmoothing(enabled: Boolean)

    fun getPerformanceAudio(): Flow<Boolean>
    suspend fun setPerformanceAudio(enabled: Boolean)

    fun getOledDarkMode(): Flow<String>
    suspend fun setOledDarkMode(mode: String)

    fun getShowGForce(): Flow<Boolean>
    suspend fun setShowGForce(show: Boolean)

    fun getShowAvgSpeed(): Flow<Boolean>
    suspend fun setShowAvgSpeed(show: Boolean)

    fun getShowElevation(): Flow<Boolean>
    suspend fun setShowElevation(show: Boolean)

    fun getCaffinate(): Flow<Boolean>
    suspend fun setCaffinate(enabled: Boolean)

    fun getBluetoothAutoStart(): Flow<Boolean>
    suspend fun setBluetoothAutoStart(enabled: Boolean)
    fun getBluetoothAutoStartDevice(): Flow<String?>
    suspend fun setBluetoothAutoStartDevice(address: String?)

    fun getGForceOffsets(): Flow<Triple<Float, Float, Float>>
    suspend fun saveGForceOffsets(x: Float, y: Float, z: Float)

    suspend fun resetLocationStateForNewSession()
    suspend fun saveDistanceAndPositionFlags(totalDistance: Float, firstTime: Boolean)
    suspend fun isFirstTimeGettingPosition(): Boolean
}
