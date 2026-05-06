package com.websmithing.gpstracker.data.repository

import android.content.Context
import android.location.Location
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.websmithing.gpstracker.data.local.TripDao
import com.websmithing.gpstracker.data.local.TripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.*

@ExperimentalCoroutinesApi
class LocationRepositoryImplTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var tripDao: TripDao
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var context: Context

    private lateinit var repository: LocationRepositoryImpl
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = runTest(testDispatcher) {
        Dispatchers.setMain(testDispatcher)
        tripDao = mock()
        settingsRepository = mock()
        context = mock()

        // Mock settings repository flows
        whenever(settingsRepository.getSpeedSmoothing()).thenReturn(flowOf(false))
        whenever(settingsRepository.getGpsAccuracyThreshold()).thenReturn(flowOf(50))
        whenever(settingsRepository.getMinMovingSpeed()).thenReturn(flowOf(0.5f))
        whenever(settingsRepository.getCurrentTripId()).thenReturn(null)

        repository = LocationRepositoryImpl(
            appContext = context,
            tripDao = tripDao,
            settingsRepository = settingsRepository
        )
    }

    @org.junit.After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createMockLocation(lat: Double, lon: Double, speed: Float = 10f): Location {
        val location: Location = mock()
        whenever(location.latitude).thenReturn(lat)
        whenever(location.longitude).thenReturn(lon)
        whenever(location.speed).thenReturn(speed)
        whenever(location.accuracy).thenReturn(5f)
        whenever(location.time).thenReturn(System.currentTimeMillis())
        whenever(location.hasAltitude()).thenReturn(false)
        return location
    }

    @Test
    fun `startNewTrip inserts trip and saves state`() = runTest {
        // Arrange
        val tripId = 1L
        whenever(tripDao.insertTrip(any())).thenReturn(tripId)

        // Act
        val resultId = repository.startNewTrip()

        // Assert
        assertEquals(tripId, resultId)
        verify(tripDao).insertTrip(any())
        verify(settingsRepository).saveCurrentTripState(eq(tripId), any(), any(), any(), any(), any())
    }

    @Test
    fun `stopCurrentTrip updates trip and clears state`() = runTest {
        // Arrange
        val tripId = 1L
        val mockTrip = TripEntity(id = tripId, startTime = System.currentTimeMillis())
        
        // Use reflection or a way to set currentTripId if needed, 
        // but here we can just start a trip first
        whenever(tripDao.insertTrip(any())).thenReturn(tripId)
        repository.startNewTrip()
        
        whenever(tripDao.getTripById(tripId)).thenReturn(mockTrip)

        // Act
        repository.stopCurrentTrip()

        // Assert
        verify(tripDao).updateTrip(any())
        verify(settingsRepository).clearCurrentTripState()
    }

    @Test
    fun `saveLocationWithGForce updates live speed and distance`() = runTest {
        // Arrange
        val loc1 = createMockLocation(40.0, -70.0, speed = 5f)
        val loc2 = createMockLocation(40.01, -70.01, speed = 8f)
        whenever(loc2.distanceTo(loc1)).thenReturn(1000f)

        // Act
        repository.saveLocationWithGForce(loc1, 1.0f)
        repository.saveLocationWithGForce(loc2, 1.2f)

        // Assert
        assertEquals(8f, repository.liveSpeed.value)
        assertEquals(1000f, repository.totalDistance.value)
        assertEquals(8f, repository.maxSpeed.value)
    }
}
