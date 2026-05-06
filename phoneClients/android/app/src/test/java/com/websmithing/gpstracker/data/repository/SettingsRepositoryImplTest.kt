package com.websmithing.gpstracker.data.repository

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.*

@ExperimentalCoroutinesApi
class SettingsRepositoryImplTest {

    @Mock private lateinit var sharedPreferences: SharedPreferences
    @Mock private lateinit var editor: SharedPreferences.Editor
    private lateinit var repository: SettingsRepositoryImpl

    private val testDispatcher = StandardTestDispatcher()

    // Constants from SettingsRepositoryImpl
    private val KEY_CURRENTLY_TRACKING = "currentlyTracking"
    private val KEY_UNIT_SYSTEM = "unit_system"
    private val KEY_INTERVAL_SECONDS = "intervalInSeconds"
    private val KEY_TOTAL_DISTANCE = "totalDistanceInMeters"
    private val KEY_FIRST_TIME_GETTING_POSITION = "firstTimeGettingPosition"

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        MockitoAnnotations.openMocks(this)
        whenever(sharedPreferences.edit()).thenReturn(editor)
        whenever(editor.putBoolean(any(), any())).thenReturn(editor)
        whenever(editor.putString(any(), any())).thenReturn(editor)
        whenever(editor.putInt(any(), any())).thenReturn(editor)
        whenever(editor.putFloat(any(), any())).thenReturn(editor)
        whenever(editor.putLong(any(), any())).thenReturn(editor)
        whenever(editor.remove(any())).thenReturn(editor)
        whenever(editor.apply()).then {}

        repository = SettingsRepositoryImpl(sharedPreferences)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `getCurrentTrackingState returns correct value from prefs`() = runTest(testDispatcher) {
        whenever(sharedPreferences.getBoolean(eq(KEY_CURRENTLY_TRACKING), eq(false))).thenReturn(true)
        assertTrue(repository.getCurrentTrackingState())

        whenever(sharedPreferences.getBoolean(eq(KEY_CURRENTLY_TRACKING), eq(false))).thenReturn(false)
        assertFalse(repository.getCurrentTrackingState())
    }

    @Test
    fun `setTrackingState saves correct value to prefs`() = runTest(testDispatcher) {
        repository.setTrackingState(true)
        verify(editor).putBoolean(eq(KEY_CURRENTLY_TRACKING), eq(true))
        verify(editor).apply()
    }

    @Test
    fun `getCurrentTrackingInterval returns correct value from prefs`() = runTest(testDispatcher) {
        whenever(sharedPreferences.getString(eq(KEY_INTERVAL_SECONDS), eq("60"))).thenReturn("30")
        assertEquals(30, repository.getCurrentTrackingInterval())
    }

    @Test
    fun `saveTrackingInterval saves correct value to prefs`() = runTest(testDispatcher) {
        repository.saveTrackingInterval(15)
        verify(editor).putString(eq(KEY_INTERVAL_SECONDS), eq("15"))
        verify(editor).apply()
    }

    @Test
    fun `getCurrentUnitSystem returns correct value from prefs`() = runTest(testDispatcher) {
        whenever(sharedPreferences.getString(eq(KEY_UNIT_SYSTEM), eq("imperial"))).thenReturn("metric")
        assertEquals("metric", repository.getCurrentUnitSystem())
    }

    @Test
    fun `saveUnitSystem saves correct value to prefs`() = runTest(testDispatcher) {
        repository.saveUnitSystem("metric")
        verify(editor).putString(eq(KEY_UNIT_SYSTEM), eq("metric"))
        verify(editor).apply()
    }

    @Test
    fun `getTotalDistance returns correct value from prefs`() = runTest(testDispatcher) {
        whenever(sharedPreferences.getFloat(eq(KEY_TOTAL_DISTANCE), eq(0.0f))).thenReturn(123.4f)
        assertEquals(123.4f, repository.getTotalDistance(), 0.001f)
    }

    @Test
    fun `saveDistanceAndPositionFlags saves correct values to prefs`() = runTest(testDispatcher) {
        repository.saveDistanceAndPositionFlags(567.8f, false)
        verify(editor).putFloat(eq(KEY_TOTAL_DISTANCE), eq(567.8f))
        verify(editor).putBoolean(eq(KEY_FIRST_TIME_GETTING_POSITION), eq(false))
        verify(editor).apply()
    }
}
