package com.websmithing.gpstracker.data.repository

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val sharedPreferences: SharedPreferences
) : SettingsRepository {

    override suspend fun setTrackingState(isTracking: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit { putBoolean(KEY_CURRENTLY_TRACKING, isTracking) }
        }
    }

    override fun isTracking(): Flow<Boolean> = preferenceFlow(KEY_CURRENTLY_TRACKING, defaultValue = false)

    override suspend fun getCurrentTrackingState(): Boolean {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getBoolean(KEY_CURRENTLY_TRACKING, false)
        }
    }

    override suspend fun saveTrackingInterval(intervalSeconds: Int) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putString(KEY_INTERVAL_SECONDS, intervalSeconds.toString()).apply()
        }
    }

    override fun getTrackingInterval(): Flow<Int> = flow {
        emit(getCurrentTrackingInterval())
    }

    override suspend fun getCurrentTrackingInterval(): Int {
        return withContext(Dispatchers.IO) {
            val stringValue = sharedPreferences.getString(KEY_INTERVAL_SECONDS, "60")
            stringValue?.toIntOrNull() ?: 60
        }
    }

    override fun getUnitSystem(): Flow<String> = preferenceFlow(KEY_UNIT_SYSTEM, "imperial")

    override suspend fun getCurrentUnitSystem(): String {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getString(KEY_UNIT_SYSTEM, "imperial") ?: "imperial"
        }
    }

    override suspend fun saveUnitSystem(system: String) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putString(KEY_UNIT_SYSTEM, system).apply()
        }
    }

    override fun getGpsAccuracyThreshold(): Flow<Int> = preferenceFlow(KEY_GPS_ACCURACY_THRESHOLD, 50)
    override suspend fun setGpsAccuracyThreshold(meters: Int) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putInt(KEY_GPS_ACCURACY_THRESHOLD, meters).apply() }
    }

    override fun getMinMovingSpeed(): Flow<Float> = preferenceFlow(KEY_MIN_MOVING_SPEED, 0.5f)
    override suspend fun setMinMovingSpeed(speedMs: Float) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putFloat(KEY_MIN_MOVING_SPEED, speedMs).apply() }
    }

    override fun getAutoStopInactivity(): Flow<Int> = preferenceFlow(KEY_AUTO_STOP_INACTIVITY, 0)
    override suspend fun setAutoStopInactivity(minutes: Int) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putInt(KEY_AUTO_STOP_INACTIVITY, minutes).apply() }
    }

    override fun getOilChangeInterval(): Flow<Int> = preferenceFlow(KEY_OIL_CHANGE_INTERVAL, 5000)
    override suspend fun setOilChangeInterval(miles: Int) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putInt(KEY_OIL_CHANGE_INTERVAL, miles).apply() }
    }

    override fun getTireRotationInterval(): Flow<Int> = preferenceFlow(KEY_TIRE_ROTATION_INTERVAL, 7500)
    override suspend fun setTireRotationInterval(miles: Int) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putInt(KEY_TIRE_ROTATION_INTERVAL, miles).apply() }
    }

    override fun getLastOilChangeMileage(): Flow<Float> = preferenceFlow(KEY_LAST_OIL_CHANGE_MILEAGE, 0f)
    override suspend fun setLastOilChangeMileage(miles: Float) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putFloat(KEY_LAST_OIL_CHANGE_MILEAGE, miles).apply() }
    }

    override fun getLastTireRotationMileage(): Flow<Float> = preferenceFlow(KEY_LAST_TIRE_ROTATION_MILEAGE, 0f)
    override suspend fun setLastTireRotationMileage(miles: Float) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putFloat(KEY_LAST_TIRE_ROTATION_MILEAGE, miles).apply() }
    }

    override suspend fun saveCurrentTripState(tripId: Long?, speedSum: Float, pointCount: Int, totalDistance: Float, maxSpeed: Float, startTime: Long) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit {
                if (tripId != null) putLong(KEY_CURRENT_TRIP_ID, tripId) else remove(KEY_CURRENT_TRIP_ID)
                putFloat(KEY_SPEED_SUM, speedSum)
                putInt(KEY_POINT_COUNT, pointCount)
                putFloat(KEY_TOTAL_DISTANCE, totalDistance)
                putFloat(KEY_MAX_SPEED, maxSpeed)
                putLong(KEY_START_TIME, startTime)
            }
        }
    }

    override suspend fun getCurrentTripId(): Long? {
        return withContext(Dispatchers.IO) {
            if (sharedPreferences.contains(KEY_CURRENT_TRIP_ID)) {
                sharedPreferences.getLong(KEY_CURRENT_TRIP_ID, -1L)
            } else {
                null
            }
        }
    }

    override suspend fun getSpeedSum(): Float {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getFloat(KEY_SPEED_SUM, 0f)
        }
    }

    override suspend fun getPointCount(): Int {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getInt(KEY_POINT_COUNT, 0)
        }
    }

    override suspend fun getMaxSpeed(): Float {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getFloat(KEY_MAX_SPEED, 0f)
        }
    }

    override suspend fun getStartTime(): Long {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getLong(KEY_START_TIME, 0L)
        }
    }

    override suspend fun clearCurrentTripState() {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().apply {
                remove(KEY_CURRENT_TRIP_ID)
                putFloat(KEY_SPEED_SUM, 0f)
                putInt(KEY_POINT_COUNT, 0)
                putFloat(KEY_TOTAL_DISTANCE, 0f)
                putFloat(KEY_MAX_SPEED, 0f)
                putLong(KEY_START_TIME, 0L)
                apply()
            }
        }
    }

    // Advanced & Customization Settings
    private fun <T> preferenceFlow(key: String, defaultValue: T): Flow<T> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, changedKey ->
            if (key == changedKey) {
                @Suppress("UNCHECKED_CAST")
                val value = when (defaultValue) {
                    is Boolean -> prefs.getBoolean(key, defaultValue) as T
                    is String -> prefs.getString(key, defaultValue) as T
                    is Int -> prefs.getInt(key, defaultValue) as T
                    is Float -> prefs.getFloat(key, defaultValue) as T
                    is Long -> prefs.getLong(key, defaultValue) as T
                    null -> prefs.getString(key, null) as T
                    else -> throw IllegalArgumentException("Unsupported type")
                }
                trySend(value)
            }
        }
        
        @Suppress("UNCHECKED_CAST")
        val initialValue = when (defaultValue) {
            is Boolean -> sharedPreferences.getBoolean(key, defaultValue) as T
            is String -> (sharedPreferences.getString(key, defaultValue) ?: defaultValue) as T
            is Int -> sharedPreferences.getInt(key, defaultValue) as T
            is Float -> sharedPreferences.getFloat(key, defaultValue) as T
            is Long -> sharedPreferences.getLong(key, defaultValue) as T
            null -> sharedPreferences.getString(key, null) as T
            else -> throw IllegalArgumentException("Unsupported type")
        }
        trySend(initialValue)
        
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    override fun getSpeedSmoothing(): Flow<Boolean> = preferenceFlow(KEY_SPEED_SMOOTHING, false)

    override suspend fun setSpeedSmoothing(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putBoolean(KEY_SPEED_SMOOTHING, enabled).apply()
        }
    }

    override fun getPerformanceAudio(): Flow<Boolean> = preferenceFlow(KEY_PERFORMANCE_AUDIO, true)

    override suspend fun setPerformanceAudio(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putBoolean(KEY_PERFORMANCE_AUDIO, enabled).apply()
        }
    }

    override fun getOledDarkMode(): Flow<String> = preferenceFlow(KEY_OLED_DARK_MODE, "system")

    override suspend fun setOledDarkMode(mode: String) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putString(KEY_OLED_DARK_MODE, mode).apply()
        }
    }

    override fun getShowGForce(): Flow<Boolean> = preferenceFlow(KEY_SHOW_G_FORCE, true)

    override suspend fun setShowGForce(show: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putBoolean(KEY_SHOW_G_FORCE, show).apply()
        }
    }

    override fun getShowAvgSpeed(): Flow<Boolean> = preferenceFlow(KEY_SHOW_AVG_SPEED, true)

    override suspend fun setShowAvgSpeed(show: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putBoolean(KEY_SHOW_AVG_SPEED, show).apply()
        }
    }

    override fun getShowElevation(): Flow<Boolean> = preferenceFlow(KEY_SHOW_ELEVATION, true)

    override suspend fun setShowElevation(show: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putBoolean(KEY_SHOW_ELEVATION, show).apply()
        }
    }

    override fun getCaffinate(): Flow<Boolean> = preferenceFlow(KEY_CAFFINATE, false)

    override suspend fun setCaffinate(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().putBoolean(KEY_CAFFINATE, enabled).apply()
        }
    }

    override fun getBluetoothAutoStart(): Flow<Boolean> = preferenceFlow(KEY_BLUETOOTH_AUTO_START, false)
    override suspend fun setBluetoothAutoStart(enabled: Boolean) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putBoolean(KEY_BLUETOOTH_AUTO_START, enabled).apply() }
    }

    override fun getBluetoothAutoStartDevice(): Flow<String?> = preferenceFlow(KEY_BLUETOOTH_AUTO_START_DEVICE, "")
    override suspend fun setBluetoothAutoStartDevice(address: String?) {
        withContext(Dispatchers.IO) { sharedPreferences.edit().putString(KEY_BLUETOOTH_AUTO_START_DEVICE, address ?: "").apply() }
    }

    override fun getGForceOffsets(): Flow<Triple<Float, Float, Float>> = flow {
        val x = sharedPreferences.getFloat(KEY_G_OFFSET_X, 0f)
        val y = sharedPreferences.getFloat(KEY_G_OFFSET_Y, 0f)
        val z = sharedPreferences.getFloat(KEY_G_OFFSET_Z, 0f)
        emit(Triple(x, y, z))
    }

    override suspend fun saveGForceOffsets(x: Float, y: Float, z: Float) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().apply {
                putFloat(KEY_G_OFFSET_X, x)
                putFloat(KEY_G_OFFSET_Y, y)
                putFloat(KEY_G_OFFSET_Z, z)
                apply()
            }
        }
    }

    override suspend fun resetLocationStateForNewSession() {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().apply {
                putFloat(KEY_TOTAL_DISTANCE, 0f)
                putBoolean(KEY_FIRST_TIME_GETTING_POSITION, true)
                apply()
            }
        }
    }

    override suspend fun saveDistanceAndPositionFlags(totalDistance: Float, firstTime: Boolean) {
        withContext(Dispatchers.IO) {
            sharedPreferences.edit().apply {
                putFloat(KEY_TOTAL_DISTANCE, totalDistance)
                putBoolean(KEY_FIRST_TIME_GETTING_POSITION, firstTime)
                apply()
            }
        }
    }

    override suspend fun getTotalDistance(): Float {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getFloat(KEY_TOTAL_DISTANCE, 0f)
        }
    }

    override suspend fun isFirstTimeGettingPosition(): Boolean {
        return withContext(Dispatchers.IO) {
            sharedPreferences.getBoolean(KEY_FIRST_TIME_GETTING_POSITION, true)
        }
    }

    companion object {
        private const val KEY_CURRENTLY_TRACKING = "currentlyTracking"
        private const val KEY_UNIT_SYSTEM = "unit_system"
        private const val KEY_INTERVAL_SECONDS = "intervalInSeconds"
        private const val KEY_TOTAL_DISTANCE = "totalDistanceInMeters"
        private const val KEY_FIRST_TIME_GETTING_POSITION = "firstTimeGettingPosition"
        private const val KEY_CURRENT_TRIP_ID = "currentTripId"
        private const val KEY_SPEED_SUM = "speedSum"
        private const val KEY_POINT_COUNT = "pointCount"
        private const val KEY_MAX_SPEED = "maxSpeed"
        private const val KEY_START_TIME = "startTime"
        
        private const val KEY_SPEED_SMOOTHING = "speed_smoothing"
        private const val KEY_PERFORMANCE_AUDIO = "performance_audio"
        private const val KEY_OLED_DARK_MODE = "oled_dark_mode"
        private const val KEY_SHOW_G_FORCE = "show_g_force"
        private const val KEY_SHOW_AVG_SPEED = "show_avg_speed"
        private const val KEY_SHOW_ELEVATION = "show_elevation"
        private const val KEY_CAFFINATE = "caffinate"
        private const val KEY_G_OFFSET_X = "g_offset_x"
        private const val KEY_G_OFFSET_Y = "g_offset_y"
        private const val KEY_G_OFFSET_Z = "g_offset_z"
        
        private const val KEY_GPS_ACCURACY_THRESHOLD = "gps_accuracy_threshold"
        private const val KEY_MIN_MOVING_SPEED = "min_moving_speed"
        private const val KEY_AUTO_STOP_INACTIVITY = "auto_stop_inactivity"
        
        private const val KEY_OIL_CHANGE_INTERVAL = "oil_change_interval"
        private const val KEY_TIRE_ROTATION_INTERVAL = "tire_rotation_interval"
        private const val KEY_LAST_OIL_CHANGE_MILEAGE = "last_oil_change_mileage"
        private const val KEY_LAST_TIRE_ROTATION_MILEAGE = "last_tire_rotation_mileage"
        
        private const val KEY_BLUETOOTH_AUTO_START = "bluetooth_auto_start"
        private const val KEY_BLUETOOTH_AUTO_START_DEVICE = "bluetooth_auto_start_device"
    }
}
