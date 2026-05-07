package com.websmithing.gpstracker.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.websmithing.gpstracker.data.local.AchievementEntity
import com.websmithing.gpstracker.data.local.PerformanceRecord
import com.websmithing.gpstracker.data.local.TripDao
import com.websmithing.gpstracker.data.local.TripEntity
import com.websmithing.gpstracker.data.local.TripPointEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

@Singleton
class LocationRepositoryImpl @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val tripDao: TripDao,
    private val settingsRepository: SettingsRepository
) : LocationRepository {

    private val _latestLocation = MutableStateFlow<Location?>(null)
    override val latestLocation: StateFlow<Location?> = _latestLocation.asStateFlow()

    private val _liveSpeed = MutableStateFlow(0f)
    override val liveSpeed: StateFlow<Float> = _liveSpeed.asStateFlow()

    private val _totalDistance = MutableStateFlow(0f)
    override val totalDistance: StateFlow<Float> = _totalDistance.asStateFlow()

    private val _maxSpeed = MutableStateFlow(0f)
    override val maxSpeed: StateFlow<Float> = _maxSpeed.asStateFlow()

    private val _avgSpeed = MutableStateFlow(0f)
    override val avgSpeed: StateFlow<Float> = _avgSpeed.asStateFlow()
    
    private val _liveGForce = MutableStateFlow(GForceData(0f, 0f, 1f))
    override val liveGForce: StateFlow<GForceData> = _liveGForce.asStateFlow()

    private val _currentSpeedLimit = MutableStateFlow<Float?>(null)
    override val currentSpeedLimit: StateFlow<Float?> = _currentSpeedLimit.asStateFlow()

    private val _isPerformanceMode = MutableStateFlow(false)
    override val isPerformanceMode: StateFlow<Boolean> = _isPerformanceMode.asStateFlow()

    private val _performanceType = MutableStateFlow("0-60")
    override val performanceType: StateFlow<String> = _performanceType.asStateFlow()

    private val _performanceState = MutableStateFlow("IDLE")
    override val performanceState: StateFlow<String> = _performanceState.asStateFlow()

    private val _performanceTime = MutableStateFlow(0f)
    override val performanceTime: StateFlow<Float> = _performanceTime.asStateFlow()

    private val _lastLapTime = MutableStateFlow(0f)
    override val lastLapTime: StateFlow<Float> = _lastLapTime.asStateFlow()

    private val _lapCount = MutableStateFlow(0)
    override val lapCount: StateFlow<Int> = _lapCount.asStateFlow()

    override val performanceResults: Flow<List<PerformanceRecord>> = tripDao.getAllPerformanceRecords()

    private var perfStartTime: Long = 0
    private var perfStartDist: Float = 0f
    private var is0To60Done = false
    private var is14MileDone = false

    private var lapStartLocation: Location? = null
    private var isNearLapStart = false

    private val _maxElevation = MutableStateFlow(Double.MIN_VALUE)
    private val _minElevation = MutableStateFlow(Double.MAX_VALUE)
    private var _turnCount = 0
    private var _startTime: Long = 0
    private var _maxGForce = 0f
    private var _harshEvents = 0

    private var currentTripId: Long? = null
    private var pointCount = 0
    private var speedSum = 0f
    
    private var lastAccelTime: Long = 0
    private val speedQueue = LinkedList<Float>()
    private var isSmoothingEnabled = false
    private var accuracyThreshold = 50
    private var minMovingSpeed = 0.5f

    init {
        // Restore state in case of process death
        MainScope().launch {
            settingsRepository.getSpeedSmoothing().collect { isSmoothingEnabled = it }
        }
        MainScope().launch {
            settingsRepository.getGpsAccuracyThreshold().collect { accuracyThreshold = it }
        }
        MainScope().launch {
            settingsRepository.getMinMovingSpeed().collect { minMovingSpeed = it }
        }
        MainScope().launch {
            currentTripId = settingsRepository.getCurrentTripId()
            if (currentTripId != null) {
                _totalDistance.value = settingsRepository.getTotalDistance()
                _maxSpeed.value = settingsRepository.getMaxSpeed()
                _startTime = settingsRepository.getStartTime()
                speedSum = settingsRepository.getSpeedSum()
                pointCount = settingsRepository.getPointCount()
                if (pointCount > 0) {
                    _avgSpeed.value = speedSum / pointCount
                }
                Timber.d("Restored trip state: ID=$currentTripId, Dist=${_totalDistance.value}, MaxSpeed=${_maxSpeed.value}")
            }
        }
    }

    override val allTrips: Flow<List<TripEntity>> = tripDao.getAllTrips()
    override val totalDistanceAllTime: Flow<Float> = tripDao.getTotalDistance().map { it ?: 0f }
    override val maxSpeedAllTime: Flow<Float> = tripDao.getMaxSpeedAllTime().map { it ?: 0f }
    override val tripCount: Flow<Int> = tripDao.getTripCount()

    override val drivingScore: Flow<Int> = combine(
        tripDao.getTotalDistance().map { it ?: 0f },
        tripDao.getTotalHarshEvents().map { it ?: 0 },
        tripDao.getAverageMaxGForce().map { it ?: 1.0f }
    ) { distanceMeters, harshEvents, avgGForce ->
        if (distanceMeters < 1000) return@combine 50 // Not enough data
        
        val km = distanceMeters / 1000f
        val eventsPer10km = (harshEvents / km) * 10
        
        // Base score starts at 30 (Very Smooth)
        // Add points for aggressive indicators
        val gForceContribution = ((avgGForce - 0.8f).coerceAtLeast(0f) * 40f)
        val eventContribution = (eventsPer10km * 5f).coerceAtMost(40f)
        
        (30 + gForceContribution + eventContribution).toInt().coerceIn(0, 100)
    }

    override val weeklyStats: Flow<WeeklyStats?> = flow {
        val weekAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L)
        tripDao.getTripsSince(weekAgo).collect { trips ->
            if (trips.isEmpty()) {
                emit(null)
            } else {
                val maxSpeed = trips.maxOf { it.maxSpeed }
                val avgSpeed = trips.map { it.avgSpeed }.average().toFloat()
                
                // Logic to find top road
                val roadCounts = trips.filter { it.name != null }.groupingBy { it.name!! }.eachCount()
                val topRoad = roadCounts.maxByOrNull { it.value }?.key
                
                emit(WeeklyStats(trips.size, maxSpeed, avgSpeed, topRoad))
            }
        }
    }

    override suspend fun startNewTrip(): Long = withContext(Dispatchers.IO) {
        resetLocationState()
        _startTime = System.currentTimeMillis()
        
        // Initial location for weather
        val lastLoc = _latestLocation.value
        var weatherTemp: Float? = null
        var weatherCondition: String? = null
        
        if (lastLoc != null) {
            try {
                val weather = fetchWeather(lastLoc.latitude, lastLoc.longitude)
                weatherTemp = weather.first
                weatherCondition = weather.second
            } catch (e: Exception) {
                Timber.e(e, "Weather fetch failed")
            }
        }

        val trip = TripEntity(
            startTime = _startTime,
            weatherTemp = weatherTemp,
            weatherCondition = weatherCondition
        )
        val id = tripDao.insertTrip(trip)
        currentTripId = id
        
        // First Drive Achievement
        unlockAchievement("first_flight", "First Flight", "Started your very first trip!", "milestone")

        settingsRepository.saveCurrentTripState(id, 0f, 0, 0f, 0f, _startTime)
        Timber.d("Started new trip locally with ID: $id")
        id
    }

    override suspend fun stopCurrentTrip() {
        withContext(Dispatchers.IO) {
            currentTripId?.let { id ->
                val trip = tripDao.getTripById(id)
                if (trip != null) {
                    val now = System.currentTimeMillis()
                    val tripName = generateTripName(id)
                    
                    val updatedTrip = trip.copy(
                        endTime = now,
                        totalDistance = _totalDistance.value,
                        maxSpeed = _maxSpeed.value,
                        avgSpeed = _avgSpeed.value,
                        maxElevation = if (_maxElevation.value == Double.MIN_VALUE) 0.0 else _maxElevation.value,
                        minElevation = if (_minElevation.value == Double.MAX_VALUE) 0.0 else _minElevation.value,
                        turnCount = _turnCount,
                        durationMillis = now - _startTime,
                        maxGForce = _maxGForce,
                        harshEvents = _harshEvents,
                        name = tripName
                    )
                    tripDao.updateTrip(updatedTrip)
                    checkAchievements(updatedTrip)
                }
            }
            currentTripId = null
            settingsRepository.clearCurrentTripState()
        }
    }

    private suspend fun checkAchievements(trip: TripEntity) {
        if (trip.totalDistance > 16093.4f) { // 10 miles
            unlockAchievement("road_warrior", "Road Warrior", "Completed a 10+ mile trip", "distance")
        }
        if (trip.totalDistance > 160934f) { // 100 miles
            unlockAchievement("centurion", "Centurion", "Completed a 100+ mile trip", "distance")
        }
        if (trip.maxElevation > 500) {
            unlockAchievement("mountain_goat", "Mountain Goat", "Reached 500m elevation", "elevation")
        }
        if (trip.maxSpeed > 29.05f) { // 65 mph
            unlockAchievement("speed_demon", "Speed Demon", "Hit 65+ mph", "speed")
        }
        if (trip.maxSpeed > 44.7f) { // 100 mph
            unlockAchievement("triple_digits", "Triple Digits", "Reached 100+ mph!", "speed")
        }
        if (trip.durationMillis > 10800000) { // 3 hours
            unlockAchievement("long_haul", "Long Haul", "Drove for 3+ hours straight", "time")
        }
        if (trip.turnCount > 50) {
            unlockAchievement("curvy_conqueror", "Curvy Conductor", "50+ turns in one trip", "handling")
        }
        if (trip.harshEvents == 0 && trip.totalDistance > 8046.7f) { // 5 miles
            unlockAchievement("smooth_operator", "Smooth Operator", "5+ miles with zero harsh events", "handling")
        }
        if (trip.maxGForce > 1.5f) {
            unlockAchievement("gforce_junkie", "G-Force Junkie", "Hit 1.5G peak force", "handling")
        }
        if (trip.maxElevation > 1000) {
            unlockAchievement("high_altitude", "High Altitude", "Reached 1000m elevation", "elevation")
        }
        
        val calendar = Calendar.getInstance().apply { timeInMillis = trip.startTime }
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        if (hour >= 22 || hour <= 4) {
            unlockAchievement("night_owl", "Night Owl", "Completed a late night trip", "time")
        }
    }

    private suspend fun unlockAchievement(id: String, title: String, desc: String, category: String) {
        val existing = tripDao.getAchievementById(id)
        if (existing == null) {
            tripDao.insertAchievement(AchievementEntity(id, title, desc, category, System.currentTimeMillis()))
        }
    }

    private suspend fun generateTripName(tripId: Long): String = withContext(Dispatchers.IO) {
        val fallbackName = "Trip on " + SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date())
        try {
            val points = tripDao.getPointsForTripSync(tripId)
            if (points.isEmpty()) return@withContext fallbackName
            val startPoint = points.first()
            val endPoint = points.last()
            val geocoder = Geocoder(appContext, Locale.getDefault())
            
            // Implement 5-second timeout using withTimeoutOrNull
            val result = withTimeoutOrNull(5000) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val startDeferred = CompletableDeferred<List<Address>?>()
                    val endDeferred = CompletableDeferred<List<Address>?>()
                    
                    geocoder.getFromLocation(startPoint.latitude, startPoint.longitude, 1) { addrs: List<Address> ->
                        startDeferred.complete(addrs)
                    }
                    geocoder.getFromLocation(endPoint.latitude, endPoint.longitude, 1) { addrs: List<Address> ->
                        endDeferred.complete(addrs)
                    }
                    
                    val s = startDeferred.await()
                    val e = endDeferred.await()
                    s to e
                } else {
                    @Suppress("DEPRECATION")
                    val s = geocoder.getFromLocation(startPoint.latitude, startPoint.longitude, 1)
                    @Suppress("DEPRECATION")
                    val e = geocoder.getFromLocation(endPoint.latitude, endPoint.longitude, 1)
                    s to e
                }
            }
            
            if (result == null) return@withContext fallbackName
            
            val (sAddrs, eAddrs) = result
            val startName = sAddrs?.firstOrNull()?.locality ?: sAddrs?.firstOrNull()?.subLocality ?: "Start"
            val endName = eAddrs?.firstOrNull()?.locality ?: eAddrs?.firstOrNull()?.subLocality ?: "End"
            if (startName == endName) "Trip in $startName" else "$startName to $endName"
        } catch (e: Exception) { 
            Timber.e(e, "Error generating trip name")
            fallbackName
        }
    }

    override suspend fun saveLocation(location: Location) {
        saveLocationWithGForce(location, 0f, 0f, 0f)
    }

    override suspend fun saveLocationWithGForce(location: Location, gX: Float, gY: Float, gTotal: Float) {
        if (location.accuracy > accuracyThreshold) {
            Timber.d("Ignoring low accuracy location: ${location.accuracy}m")
            return
        }

        withContext(Dispatchers.IO) {
            val previousLocation = _latestLocation.value
            var isTurn = false
            var isHarsh = false
            
            if (gTotal > _maxGForce) _maxGForce = gTotal
            if (gTotal > 2.0f) {
                isHarsh = true
                _harshEvents++
            }

            if (previousLocation != null) {
                val distanceIncrement = location.distanceTo(previousLocation)
                _totalDistance.update { it + distanceIncrement }
                if (location.speed > 1.0f && previousLocation.speed > 1.0f) {
                    val bearingDiff = abs(location.bearing - previousLocation.bearing)
                    val normalizedDiff = if (bearingDiff > 180) 360 - bearingDiff else bearingDiff
                    if (normalizedDiff > 45.0f) {
                        isTurn = true
                        _turnCount++
                    }
                }
            }

            val currentSpeed = location.speed
            if (currentSpeed > _maxSpeed.value) _maxSpeed.value = currentSpeed
            
            // GPS update resets our speed - effectively the "Correction" step in sensor fusion
            _liveSpeed.value = currentSpeed
            
            // Speed Smoothing logic (only when not in performance mode)
            if (isSmoothingEnabled && !_isPerformanceMode.value) {
                speedQueue.add(currentSpeed)
                if (speedQueue.size > 5) speedQueue.removeFirst()
                _liveSpeed.value = speedQueue.average().toFloat()
            }
            
            // Refined Average Speed Logic: ignore speeds below setting
            if (currentSpeed > minMovingSpeed) {
                pointCount++
                speedSum += currentSpeed
                _avgSpeed.value = speedSum / pointCount
            }

            if (location.hasAltitude()) {
                if (location.altitude > _maxElevation.value) _maxElevation.value = location.altitude
                if (location.altitude < _minElevation.value) _minElevation.value = location.altitude
            }

            _latestLocation.value = location

            // Speed Limit Intelligence
            updateSpeedLimit(location)

            // Performance Mode Logic
            if (_isPerformanceMode.value) {
                handlePerformanceTracking(location)
            }

            currentTripId?.let { tripId ->
                val point = TripPointEntity(
                    tripId = tripId,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    speed = currentSpeed,
                    elevation = location.altitude,
                    bearing = location.bearing,
                    accuracy = location.accuracy,
                    gForce = gTotal,
                    gX = gX,
                    gY = gY,
                    timestamp = location.time,
                    isTurn = isTurn,
                    isHarshEvent = isHarsh
                )
                tripDao.insertPoint(point)
                
                // Persist running stats for process death resilience
                settingsRepository.saveCurrentTripState(tripId, speedSum, pointCount, _totalDistance.value, _maxSpeed.value, _startTime)
            }
        }
    }
    
    /**
     * Fuses Linear Acceleration (IMU) with GPS speed for high-frequency updates.
     * This provides "Dead Reckoning" between GPS points, essential for accurate performance timers.
     */
    fun updateLinearAcceleration(x: Float, y: Float, z: Float) {
        val now = System.nanoTime()
        if (lastAccelTime != 0L && _isPerformanceMode.value && _performanceState.value == "RUNNING") {
            val dt = (now - lastAccelTime) / 1_000_000_000f // seconds
            
            // Calculate magnitude of linear acceleration
            val magnitude = sqrt(x * x + y * y + z * z)
            
            // Simple threshold to filter out noise/vibration
            if (magnitude > 0.15f) {
                // Integrate acceleration to get velocity change (deltaV)
                // In a performance test (0-60/Drag), we assume the net acceleration is forward.
                val deltaV = magnitude * dt
                _liveSpeed.update { it + deltaV }
            }
        }
        lastAccelTime = now
    }
    
    override suspend fun updateLiveGForce(x: Float, y: Float, total: Float) {
        _liveGForce.value = GForceData(x, y, total)
    }

    override suspend fun getTripPoints(tripId: Long): List<TripPointEntity> {
        return tripDao.getPointsForTripSync(tripId)
    }

    override fun getAchievements(): Flow<List<AchievementEntity>> {
        return tripDao.getAchievements()
    }

    override fun getAllPossibleAchievements(): List<AchievementEntity> {
        return listOf(
            AchievementEntity("first_flight", "First Flight", "Started your very first trip!", "milestone"),
            AchievementEntity("road_warrior", "Road Warrior", "Completed a 10+ mile trip", "distance"),
            AchievementEntity("centurion", "Centurion", "Completed a 100+ mile trip", "distance"),
            AchievementEntity("mountain_goat", "Mountain Goat", "Reached 500m elevation", "elevation"),
            AchievementEntity("high_altitude", "High Altitude", "Reached 1000m elevation", "elevation"),
            AchievementEntity("speed_demon", "Speed Demon", "Hit 65+ mph", "speed"),
            AchievementEntity("triple_digits", "Triple Digits", "Reached 100+ mph!", "speed"),
            AchievementEntity("long_haul", "Long Haul", "Drove for 3+ hours straight", "time"),
            AchievementEntity("night_owl", "Night Owl", "Completed a late night trip", "time"),
            AchievementEntity("curvy_conqueror", "Curvy Conductor", "50+ turns in one trip", "handling"),
            AchievementEntity("smooth_operator", "Smooth Operator", "5+ miles with zero harsh events", "handling"),
            AchievementEntity("gforce_junkie", "G-Force Junkie", "Hit 1.5G peak force", "handling"),
            AchievementEntity("rocket_ship", "Rocket Ship", "Sub-6 second 0-60 MPH run!", "performance"),
            AchievementEntity("drag_king", "Drag King", "Sub-15 second 1/4 mile run!", "performance")
        )
    }

    override fun setPerformanceMode(enabled: Boolean) {
        _isPerformanceMode.value = enabled
        if (!enabled) {
            _performanceState.value = "IDLE"
            lapStartLocation = null
        }
    }

    override fun setPerformanceType(type: String) {
        _performanceType.value = type
        resetPerformanceTimer()
    }

    override fun resetPerformanceTimer() {
        _performanceState.value = "IDLE"
        _performanceTime.value = 0f
        _lastLapTime.value = 0f
        _lapCount.value = 0
        lapStartLocation = null
    }

    override fun setLapStartPoint() {
        lapStartLocation = _latestLocation.value
        if (lapStartLocation != null) {
            _performanceState.value = "RUNNING"
            perfStartTime = System.currentTimeMillis()
            _lapCount.value = 0
            _performanceTime.value = 0f
        }
    }

    override suspend fun clearAllData() {
        withContext(Dispatchers.IO) {
            tripDao.deleteAllPoints()
            tripDao.deleteAllTrips()
        }
    }

    override suspend fun deleteTrip(tripId: Long) {
        withContext(Dispatchers.IO) {
            tripDao.deleteTripAndPoints(tripId)
        }
    }

    override suspend fun resetLocationState() {
        _latestLocation.value = null
        _totalDistance.value = 0f
        _maxSpeed.value = 0f
        _avgSpeed.value = 0f
        _maxElevation.value = Double.MIN_VALUE
        _minElevation.value = Double.MAX_VALUE
        _maxGForce = 0f
        _harshEvents = 0
        _turnCount = 0
        _startTime = 0
        pointCount = 0
        speedSum = 0f
    }

    private suspend fun handlePerformanceTracking(location: Location) {
        val type = _performanceType.value
        if (type == "LAP") {
            handleLapTracking(location)
            return
        }

        val speed = location.speed
        val currentState = _performanceState.value

        if (currentState == "IDLE" || currentState == "FINISHED") {
            if (speed < 0.1f) {
                _performanceState.value = "READY"
                _performanceTime.value = 0f
                is0To60Done = false
                is14MileDone = false
            }
        } else if (currentState == "READY") {
            if (speed > 0.1f) {
                _performanceState.value = "RUNNING"
                perfStartTime = System.currentTimeMillis()
                perfStartDist = _totalDistance.value
            }
        } else if (currentState == "RUNNING") {
            val elapsed = (System.currentTimeMillis() - perfStartTime) / 1000f
            _performanceTime.value = elapsed

            // 0-60 MPH is approx 26.8224 m/s
            if (!is0To60Done && speed >= 26.8224f) {
                is0To60Done = true
                savePerformanceRecord("0-60 MPH", elapsed)
            }

            // 1/4 Mile is approx 402.336 meters
            val distCovered = _totalDistance.value - perfStartDist
            if (!is14MileDone && distCovered >= 402.336f) {
                is14MileDone = true
                savePerformanceRecord("1/4 MILE", elapsed)
                _performanceState.value = "FINISHED"
            }
        }
    }

    private suspend fun handleLapTracking(location: Location) {
        val start = lapStartLocation ?: return
        val distance = location.distanceTo(start)
        val elapsed = (System.currentTimeMillis() - perfStartTime) / 1000f
        _performanceTime.value = elapsed

        // Threshold for being "near" start/finish line is 25 meters
        if (distance < 25f) {
            if (!isNearLapStart && elapsed > 10f) { // Must have been running for at least 10s to count a lap
                isNearLapStart = true
                _lapCount.value++
                _lastLapTime.value = elapsed
                savePerformanceRecord("LAP ${_lapCount.value}", elapsed)
                
                // Restart timer for next lap
                perfStartTime = System.currentTimeMillis()
            }
        } else {
            isNearLapStart = false
        }
    }

    private suspend fun savePerformanceRecord(type: String, value: Float) {
        val record = PerformanceRecord(
            type = type,
            value = value,
            timestamp = System.currentTimeMillis(),
            tripId = currentTripId
        )
        tripDao.insertPerformanceRecord(record)

        // Achievements for performance
        if (type == "0-60 MPH" && value < 6.0f) {
            unlockAchievement("rocket_ship", "Rocket Ship", "Sub-6 second 0-60 MPH run!", "performance")
        }
        if (type == "1/4 MILE" && value < 15.0f) {
            unlockAchievement("drag_king", "Drag King", "Sub-15 second 1/4 mile run!", "performance")
        }
    }

    private var lastSpeedLimitFetchTime = 0L
    private fun updateSpeedLimit(location: Location) {
        val now = System.currentTimeMillis()
        if (now - lastSpeedLimitFetchTime < 30000) return // Throttle 30s
        lastSpeedLimitFetchTime = now

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val limit = fetchSpeedLimitFromOverpass(location.latitude, location.longitude)
                _currentSpeedLimit.value = limit
            } catch (e: Exception) {
                Timber.e(e, "Failed to fetch speed limit")
            }
        }
    }

    private fun fetchSpeedLimitFromOverpass(lat: Double, lon: Double): Float? {
        val radius = 100.0
        val query = "[out:json];way(around:$radius,$lat,$lon)[maxspeed];out tags;"
        val url = java.net.URL("https://overpass-api.de/api/interpreter?data=" + java.net.URLEncoder.encode(query, "UTF-8"))
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("User-Agent", "ThrottleLogAndroid/1.0")
        connection.connectTimeout = 5000
        connection.readTimeout = 5000

        try {
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val json = org.json.JSONObject(response)
            val elements = json.getJSONArray("elements")
            if (elements.length() > 0) {
                val tags = elements.getJSONObject(0).getJSONObject("tags")
                val rawValue = tags.optString("maxspeed", "").lowercase()
                
                if (rawValue.isEmpty()) return null
                
                val numericValue = rawValue.filter { it.isDigit() }.toFloatOrNull() ?: return null
                
                return when {
                    rawValue.contains("mph") -> numericValue * 0.44704f // Convert MPH to m/s
                    rawValue.contains("km/h") || rawValue.contains("kph") -> numericValue * 0.27778f // Convert KM/H to m/s
                    else -> numericValue * 0.27778f // Default to KM/H per OSM standard for numeric-only tags
                }
            }
        } finally {
            connection.disconnect()
        }
        return null
    }

    private fun fetchWeather(lat: Double, lon: Double): Pair<Float?, String?> {
        val url = java.net.URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true")
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.setRequestProperty("User-Agent", "TripStatsAndroid/1.0")
        try {
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val json = org.json.JSONObject(response)
            val current = json.getJSONObject("current_weather")
            val temp = current.getDouble("temperature").toFloat()
            val code = current.getInt("weathercode")
            val condition = when(code) {
                0 -> "Clear"
                1, 2, 3 -> "Partly Cloudy"
                45, 48 -> "Fog"
                51, 53, 55 -> "Drizzle"
                61, 63, 65 -> "Rain"
                71, 73, 75 -> "Snow"
                else -> "Cloudy"
            }
            return temp to condition
        } catch (e: Exception) {
            Timber.e(e, "Weather API error")
        } finally {
            connection.disconnect()
        }
        return null to null
    }
}
