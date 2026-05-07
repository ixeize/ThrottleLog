package com.websmithing.gpstracker.service

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.websmithing.gpstracker.data.repository.LocationRepository
import com.websmithing.gpstracker.data.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class BluetoothStartReceiver : BroadcastReceiver() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var locationRepository: LocationRepository

    override fun onReceive(context: Context, intent: Intent) {
        val device = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return

        val address = device.address

        CoroutineScope(Dispatchers.IO).launch {
            val isAutoStartEnabled = settingsRepository.getBluetoothAutoStart().first()
            val targetAddress = settingsRepository.getBluetoothAutoStartDevice().first()

            if (!isAutoStartEnabled || address != targetAddress) return@launch

            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    Timber.d("Bluetooth Auto-Start: Connected to $address. Starting tracking.")
                    settingsRepository.setTrackingState(true)
                    locationRepository.startNewTrip()
                    
                    val serviceIntent = Intent(context, TrackingService::class.java).apply {
                        action = TrackingService.ACTION_START_SERVICE
                    }
                    context.startForegroundService(serviceIntent)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    Timber.d("Bluetooth Auto-Start: Disconnected from $address. Stopping tracking.")
                    settingsRepository.setTrackingState(false)
                    locationRepository.stopCurrentTrip()
                    
                    val serviceIntent = Intent(context, TrackingService::class.java).apply {
                        action = TrackingService.ACTION_STOP_SERVICE
                    }
                    context.stopService(serviceIntent)
                }
            }
        }
    }
}
