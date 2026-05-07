package com.websmithing.gpstracker.ui

import android.content.Context
import android.content.Intent
import android.location.Location
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.websmithing.gpstracker.data.local.TripEntity
import com.websmithing.gpstracker.data.repository.GForceData
import com.websmithing.gpstracker.data.repository.LocationRepository
import com.websmithing.gpstracker.data.repository.SettingsRepository
import com.websmithing.gpstracker.service.TrackingService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
open class TrackingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {

    private val _isTracking = MutableLiveData<Boolean>()
    val isTracking: LiveData<Boolean> = _isTracking

    val latestLocation: StateFlow<Location?> = locationRepository.latestLocation
    val liveSpeed: StateFlow<Float> = locationRepository.liveSpeed
    val totalDistance: StateFlow<Float> = locationRepository.totalDistance
    val maxSpeed: StateFlow<Float> = locationRepository.maxSpeed
    val avgSpeed: StateFlow<Float> = locationRepository.avgSpeed
    val liveGForce: StateFlow<GForceData> = locationRepository.liveGForce
    val currentSpeedLimit: StateFlow<Float?> = locationRepository.currentSpeedLimit

    val allTrips: Flow<List<TripEntity>> = locationRepository.allTrips
    val totalDistanceAllTime: Flow<Float> = locationRepository.totalDistanceAllTime
    val maxSpeedAllTime: Flow<Float> = locationRepository.maxSpeedAllTime
    val tripCount: Flow<Int> = locationRepository.tripCount
    val drivingScore: Flow<Int> = locationRepository.drivingScore
    val weeklyStats: Flow<com.websmithing.gpstracker.data.repository.WeeklyStats?> = locationRepository.weeklyStats
    
    val performanceState: StateFlow<String> = locationRepository.performanceState
    val performanceTime: StateFlow<Float> = locationRepository.performanceTime
    val performanceResults: Flow<List<com.websmithing.gpstracker.data.local.PerformanceRecord>> = locationRepository.performanceResults
    val performanceType: StateFlow<String> = locationRepository.performanceType
    val lastLapTime: StateFlow<Float> = locationRepository.lastLapTime
    val lapCount: StateFlow<Int> = locationRepository.lapCount

    val unitSystem: Flow<String> = settingsRepository.getUnitSystem()
    val achievements: Flow<List<com.websmithing.gpstracker.data.local.AchievementEntity>> = locationRepository.getAchievements()

    val speedSmoothing: Flow<Boolean> = settingsRepository.getSpeedSmoothing()
    val performanceAudio: Flow<Boolean> = settingsRepository.getPerformanceAudio()
    val oledDarkMode: Flow<String> = settingsRepository.getOledDarkMode()
    val showGForce: Flow<Boolean> = settingsRepository.getShowGForce()
    val showAvgSpeed: Flow<Boolean> = settingsRepository.getShowAvgSpeed()
    val showElevation: Flow<Boolean> = settingsRepository.getShowElevation()
    val caffinate: Flow<Boolean> = settingsRepository.getCaffinate()

    val trackingInterval: Flow<Int> = settingsRepository.getTrackingInterval()
    val gpsAccuracyThreshold: Flow<Int> = settingsRepository.getGpsAccuracyThreshold()
    val minMovingSpeed: Flow<Float> = settingsRepository.getMinMovingSpeed()
    val autoStopInactivity: Flow<Int> = settingsRepository.getAutoStopInactivity()

    val oilChangeInterval: Flow<Int> = settingsRepository.getOilChangeInterval()
    val tireRotationInterval: Flow<Int> = settingsRepository.getTireRotationInterval()
    val lastOilChangeMileage: Flow<Float> = settingsRepository.getLastOilChangeMileage()
    val lastTireRotationMileage: Flow<Float> = settingsRepository.getLastTireRotationMileage()

    val bluetoothAutoStart: Flow<Boolean> = settingsRepository.getBluetoothAutoStart()
    val bluetoothAutoStartDevice: Flow<String?> = settingsRepository.getBluetoothAutoStartDevice()

    private val _isHudMode = MutableStateFlow(false)
    val isHudMode: StateFlow<Boolean> = _isHudMode.asStateFlow()

    init {
        viewModelScope.launch {
            _isTracking.value = settingsRepository.getCurrentTrackingState()
        }
    }

    fun setUnitSystem(system: String) {
        viewModelScope.launch {
            settingsRepository.saveUnitSystem(system)
        }
    }

    fun setSpeedSmoothing(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSpeedSmoothing(enabled) }
    }

    fun setPerformanceAudio(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPerformanceAudio(enabled) }
    }

    fun setOledDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOledDarkMode(if (enabled) "oled" else "system") }
    }

    fun setShowGForce(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowGForce(show) }
    }

    fun setShowAvgSpeed(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowAvgSpeed(show) }
    }

    fun setShowElevation(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowElevation(show) }
    }

    fun setCaffinate(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCaffinate(enabled) }
    }

    fun setTrackingInterval(seconds: Int) {
        viewModelScope.launch { settingsRepository.saveTrackingInterval(seconds) }
    }

    fun setGpsAccuracyThreshold(meters: Int) {
        viewModelScope.launch { settingsRepository.setGpsAccuracyThreshold(meters) }
    }

    fun setMinMovingSpeed(speedMs: Float) {
        viewModelScope.launch { settingsRepository.setMinMovingSpeed(speedMs) }
    }

    fun setAutoStopInactivity(minutes: Int) {
        viewModelScope.launch { settingsRepository.setAutoStopInactivity(minutes) }
    }

    fun setOilChangeInterval(miles: Int) {
        viewModelScope.launch { settingsRepository.setOilChangeInterval(miles) }
    }

    fun setTireRotationInterval(miles: Int) {
        viewModelScope.launch { settingsRepository.setTireRotationInterval(miles) }
    }

    fun setBluetoothAutoStart(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBluetoothAutoStart(enabled) }
    }

    fun setBluetoothAutoStartDevice(address: String?) {
        viewModelScope.launch { settingsRepository.setBluetoothAutoStartDevice(address) }
    }

    fun resetOilChange() {
        viewModelScope.launch {
            val currentTotal = locationRepository.totalDistanceAllTime.first()
            val miles = currentTotal * 0.000621371f
            settingsRepository.setLastOilChangeMileage(miles)
        }
    }

    fun resetTireRotation() {
        viewModelScope.launch {
            val currentTotal = locationRepository.totalDistanceAllTime.first()
            val miles = currentTotal * 0.000621371f
            settingsRepository.setLastTireRotationMileage(miles)
        }
    }

    fun setUnits(system: String) {
        viewModelScope.launch {
            settingsRepository.saveUnitSystem(system)
        }
    }

    fun startTracking() {
        if (_isTracking.value == true) return
        
        viewModelScope.launch {
            _isTracking.value = true
            settingsRepository.setTrackingState(isTracking = true)
            locationRepository.startNewTrip()
            startTrackingService()
        }
    }

    internal open fun startTrackingService() {
        Intent(context, TrackingService::class.java).also { intent ->
            intent.action = TrackingService.ACTION_START_SERVICE
            context.startForegroundService(intent)
        }
    }

    fun stopTracking() {
        if (_isTracking.value != true) return

        viewModelScope.launch {
            _isTracking.value = false
            settingsRepository.setTrackingState(false)
            locationRepository.stopCurrentTrip()
            stopTrackingService()
        }
    }

    internal open fun stopTrackingService() {
        Intent(context, TrackingService::class.java).also { intent ->
            intent.action = TrackingService.ACTION_STOP_SERVICE
            context.stopService(intent)
        }
    }

    suspend fun getTripPoints(tripId: Long) = locationRepository.getTripPoints(tripId)

    fun clearAllTrips() {
        viewModelScope.launch {
            locationRepository.clearAllData()
        }
    }

    fun deleteTrip(tripId: Long) {
        viewModelScope.launch {
            locationRepository.deleteTrip(tripId)
        }
    }

    fun setPerformanceMode(enabled: Boolean) {
        locationRepository.setPerformanceMode(enabled)
    }

    fun setPerformanceType(type: String) {
        locationRepository.setPerformanceType(type)
    }

    fun setLapStartPoint() {
        locationRepository.setLapStartPoint()
    }

    fun resetPerformanceTimer() {
        locationRepository.resetPerformanceTimer()
    }

    fun getAllPossibleAchievements() = locationRepository.getAllPossibleAchievements()

    fun toggleHudMode() {
        _isHudMode.value = !_isHudMode.value
    }
}
