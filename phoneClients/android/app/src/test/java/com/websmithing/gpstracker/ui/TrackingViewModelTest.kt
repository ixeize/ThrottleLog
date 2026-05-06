package com.websmithing.gpstracker.ui

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.Observer
import com.websmithing.gpstracker.data.repository.LocationRepository
import com.websmithing.gpstracker.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.*

@ExperimentalCoroutinesApi
class TrackingViewModelTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var locationRepository: LocationRepository
    private lateinit var context: Context
    private lateinit var viewModel: TrackingViewModel
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var isTrackingObserver: Observer<Boolean>

    @Before
    fun setup() = runTest {
        Dispatchers.setMain(testDispatcher)
        settingsRepository = mock()
        locationRepository = mock()
        context = mock()
        isTrackingObserver = mock()

        // Mock repository flows
        whenever(settingsRepository.getUnitSystem()).thenReturn(flowOf("imperial"))
        whenever(locationRepository.latestLocation).thenReturn(MutableStateFlow(null))
        whenever(locationRepository.liveSpeed).thenReturn(MutableStateFlow(0f))
        whenever(locationRepository.totalDistance).thenReturn(MutableStateFlow(0f))
        whenever(locationRepository.maxSpeed).thenReturn(MutableStateFlow(0f))
        whenever(locationRepository.avgSpeed).thenReturn(MutableStateFlow(0f))
        whenever(locationRepository.liveGForce).thenReturn(MutableStateFlow(com.websmithing.gpstracker.data.repository.GForceData(0f, 0f, 1f)))
        whenever(locationRepository.currentSpeedLimit).thenReturn(MutableStateFlow(null))
        whenever(locationRepository.allTrips).thenReturn(flowOf(emptyList()))
        whenever(locationRepository.totalDistanceAllTime).thenReturn(flowOf(0f))
        whenever(locationRepository.maxSpeedAllTime).thenReturn(flowOf(0f))
        whenever(locationRepository.tripCount).thenReturn(flowOf(0))
        whenever(locationRepository.drivingScore).thenReturn(flowOf(50))
        whenever(locationRepository.weeklyStats).thenReturn(flowOf(null))
        whenever(locationRepository.performanceState).thenReturn(MutableStateFlow("IDLE"))
        whenever(locationRepository.performanceTime).thenReturn(MutableStateFlow(0f))
        whenever(locationRepository.performanceResults).thenReturn(flowOf(emptyList()))
        whenever(locationRepository.performanceType).thenReturn(MutableStateFlow("0-60"))
        whenever(locationRepository.lastLapTime).thenReturn(MutableStateFlow(0f))
        whenever(locationRepository.lapCount).thenReturn(MutableStateFlow(0))
        whenever(locationRepository.getAchievements()).thenReturn(flowOf(emptyList()))

        whenever(settingsRepository.getSpeedSmoothing()).thenReturn(flowOf(false))
        whenever(settingsRepository.getPerformanceAudio()).thenReturn(flowOf(true))
        whenever(settingsRepository.getOledDarkMode()).thenReturn(flowOf("system"))
        whenever(settingsRepository.getShowGForce()).thenReturn(flowOf(true))
        whenever(settingsRepository.getShowAvgSpeed()).thenReturn(flowOf(true))
        whenever(settingsRepository.getShowElevation()).thenReturn(flowOf(true))
        whenever(settingsRepository.getCaffinate()).thenReturn(flowOf(false))
        whenever(settingsRepository.getTrackingInterval()).thenReturn(flowOf(60))
        whenever(settingsRepository.getGpsAccuracyThreshold()).thenReturn(flowOf(50))
        whenever(settingsRepository.getMinMovingSpeed()).thenReturn(flowOf(0.5f))
        whenever(settingsRepository.getAutoStopInactivity()).thenReturn(flowOf(0))
        whenever(settingsRepository.getOilChangeInterval()).thenReturn(flowOf(5000))
        whenever(settingsRepository.getTireRotationInterval()).thenReturn(flowOf(7500))
        whenever(settingsRepository.getLastOilChangeMileage()).thenReturn(flowOf(0f))
        whenever(settingsRepository.getLastTireRotationMileage()).thenReturn(flowOf(0f))

        whenever(settingsRepository.getCurrentTrackingState()).thenReturn(false)

        viewModel = spy(TrackingViewModel(context, settingsRepository, locationRepository))
        doNothing().whenever(viewModel).startTrackingService()
        doNothing().whenever(viewModel).stopTrackingService()
        
        viewModel.isTracking.observeForever(isTrackingObserver)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        viewModel.isTracking.removeObserver(isTrackingObserver)
    }

    @Test
    fun `startTracking updates state and calls repository`() = runTest(testDispatcher) {
        // Act
        viewModel.startTracking()
        advanceUntilIdle()

        // Assert
        verify(settingsRepository).setTrackingState(eq(true))
        verify(locationRepository).startNewTrip()
        verify(viewModel).startTrackingService()
    }

    @Test
    fun `stopTracking updates state and calls repository`() = runTest(testDispatcher) {
        // Arrange
        whenever(settingsRepository.getCurrentTrackingState()).thenReturn(true)
        viewModel = spy(TrackingViewModel(context, settingsRepository, locationRepository))
        doNothing().whenever(viewModel).startTrackingService()
        doNothing().whenever(viewModel).stopTrackingService()
        viewModel.isTracking.observeForever(isTrackingObserver)
        advanceUntilIdle()

        // Act
        viewModel.stopTracking()
        advanceUntilIdle()

        // Assert
        verify(settingsRepository).setTrackingState(eq(false))
        verify(locationRepository).stopCurrentTrip()
        verify(viewModel).stopTrackingService()
    }
}
