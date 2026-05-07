package com.websmithing.gpstracker.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.websmithing.gpstracker.R
import com.websmithing.gpstracker.GpsTrackerActivity
import com.websmithing.gpstracker.data.repository.LocationRepository
import com.websmithing.gpstracker.data.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.sqrt

@AndroidEntryPoint
class TrackingService : Service(), SensorEventListener {

    @Inject lateinit var fusedLocationProviderClient: FusedLocationProviderClient
    @Inject lateinit var locationRepository: LocationRepository
    @Inject lateinit var settingsRepository: SettingsRepository

    private var locationCallback: LocationCallback? = null
    private var backgroundExecutor: ExecutorService? = null
    private var wakeLock: PowerManager.WakeLock? = null
    
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var linearAccelerometer: Sensor? = null
    private var currentGForce = 0f
    private var currentGX = 0f
    private var currentGY = 0f
    private var isAccelerometerRegistered = false
    private var lastMovementTime = SystemClock.elapsedRealtime()

    private val toneGenerator = ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 100)

    companion object {
        const val ACTION_START_SERVICE = "ACTION_START_SERVICE"
        const val ACTION_STOP_SERVICE = "ACTION_STOP_SERVICE"
        private const val NOTIFICATION_CHANNEL_ID = "tracking_channel"
        private const val NOTIFICATION_CHANNEL_NAME = "GPS Tracking"
        private const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        createWakeLock()
        backgroundExecutor = Executors.newSingleThreadExecutor()
        
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        linearAccelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

        observeSettings()
    }

    private fun observeSettings() {
        MainScope().launch {
            locationRepository.isPerformanceMode.collect { isPerf ->
                if (locationCallback != null) startLocationUpdates() 
                if (isPerf) registerAccelerometer() // Re-register with faster delay
            }
        }
        MainScope().launch {
            settingsRepository.getTrackingInterval().collect {
                if (locationCallback != null) startLocationUpdates()
            }
        }
        MainScope().launch {
            locationRepository.performanceState.collect { state ->
                val audioEnabled = runBlocking { settingsRepository.getPerformanceAudio().first() }
                if (audioEnabled) {
                    when (state) {
                        "READY" -> toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 200)
                        "RUNNING" -> toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 300)
                        "FINISHED" -> toneGenerator.startTone(ToneGenerator.TONE_CDMA_HIGH_L, 500)
                    }
                }
            }
        }
    }
    
    private fun createWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "GpsTracker::LocationTrackingWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SERVICE -> {
                startForeground(NOTIFICATION_ID, createNotification())
                startLocationUpdates()
                registerAccelerometer()
            }
            ACTION_STOP_SERVICE -> {
                stopLocationUpdates()
                unregisterAccelerometer()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                runBlocking {
                    if (settingsRepository.getCurrentTrackingState()) {
                        startForeground(NOTIFICATION_ID, createNotification())
                        startLocationUpdates()
                        registerAccelerometer()
                    } else {
                        stopSelf()
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun registerAccelerometer() {
        if (isAccelerometerRegistered) {
            sensorManager.unregisterListener(this)
            isAccelerometerRegistered = false
        }
        
        val delay = if (locationRepository.isPerformanceMode.value) {
            SensorManager.SENSOR_DELAY_FASTEST
        } else {
            SensorManager.SENSOR_DELAY_UI
        }

        accelerometer?.let {
            sensorManager.registerListener(this, it, delay)
            isAccelerometerRegistered = true
        }
        linearAccelerometer?.let {
            sensorManager.registerListener(this, it, delay)
        }
    }

    private fun unregisterAccelerometer() {
        if (isAccelerometerRegistered) {
            sensorManager.unregisterListener(this)
            isAccelerometerRegistered = false
        }
    }
    
    override fun onSensorChanged(event: SensorEvent?) {
        when (event?.sensor?.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val acceleration = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
                currentGForce = acceleration / SensorManager.GRAVITY_EARTH
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                
                // Driver Perspective Alignment:
                // We assume common dashboard mount (phone upright or slightly tilted)
                // Lateral (X): Right is positive.
                // Longitudinal (Y/Z blend): Forward is positive.
                // Linear Acceleration subtracts gravity, so resting is 0,0,0.
                
                currentGX = x / SensorManager.GRAVITY_EARTH
                // Use a simple blend of Y and Z for longitudinal to handle different tilt angles
                val longitudinalRaw = if (abs(y) > abs(z)) y else -z
                currentGY = longitudinalRaw / SensorManager.GRAVITY_EARTH

                backgroundExecutor?.submit {
                    runBlocking { 
                        locationRepository.updateLiveGForce(currentGX, currentGY, currentGForce)
                        val repo = locationRepository
                        if (repo is com.websmithing.gpstracker.data.repository.LocationRepositoryImpl) {
                            repo.updateLinearAcceleration(x, y, z)
                        }
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val restartServiceIntent = Intent(applicationContext, TrackingService::class.java).apply {
            action = ACTION_START_SERVICE
        }
        val pIntent = PendingIntent.getService(
            applicationContext, 1, restartServiceIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 5000, pIntent)
    }

    override fun onDestroy() {
        super.onDestroy()
        backgroundExecutor?.shutdown()
        stopLocationUpdates()
        unregisterAccelerometer()
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        wakeLock?.let { if (!it.isHeld) it.acquire(TimeUnit.HOURS.toMillis(10)) }
        locationCallback?.let { fusedLocationProviderClient.removeLocationUpdates(it) }

        try {
            val isPerfMode = locationRepository.isPerformanceMode.value
            val intervalSeconds = if (isPerfMode) {
                0 // As fast as possible
            } else {
                runBlocking { settingsRepository.getCurrentTrackingInterval() }
            }
            val intervalMillis = intervalSeconds.toLong() * 1000L
            
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMillis)
                .setMinUpdateIntervalMillis(if (isPerfMode) 0 else intervalMillis / 2)
                .setMaxUpdateDelayMillis(if (isPerfMode) 0 else intervalMillis)
                .build()
            
            locationCallback = object : LocationCallback() {
                override fun onLocationResult(locationResult: LocationResult) {
                    locationResult.lastLocation?.let { handleNewLocation(it) }
                }
            }

            fusedLocationProviderClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: Exception) {
            Timber.e(e, "Error starting location updates")
            stopSelf()
        }
    }

    private fun handleNewLocation(currentLocation: Location) {
        if (currentLocation.speed > 1.0f) {
            lastMovementTime = SystemClock.elapsedRealtime()
            registerAccelerometer()
        } else if (SystemClock.elapsedRealtime() - lastMovementTime > 30000) {
            unregisterAccelerometer()
        }

        backgroundExecutor?.submit {
            try {
                runBlocking { locationRepository.saveLocationWithGForce(currentLocation, currentGX, currentGY, currentGForce) }
            } catch (e: Exception) {
                Timber.e(e, "Failed to save location")
            }
        }
    }

    private fun stopLocationUpdates() {
        wakeLock?.let { if (it.isHeld) it.release() }
        locationCallback?.let {
            fusedLocationProviderClient.removeLocationUpdates(it)
            locationCallback = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val mainIntent = Intent(this, GpsTrackerActivity::class.java)
        val pIntent = PendingIntent.getActivity(this, 0, mainIntent, PendingIntent.FLAG_IMMUTABLE)

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("ThrottleLog")
            .setContentText("Tracking trip telemetry locally...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(pIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
