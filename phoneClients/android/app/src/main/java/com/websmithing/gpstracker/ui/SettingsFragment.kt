package com.websmithing.gpstracker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.websmithing.gpstracker.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SettingsFragment : Fragment() {

    private val viewModel: TrackingViewModel by activityViewModels()

    private lateinit var switchSmoothing: MaterialSwitch
    private lateinit var switchAudio: MaterialSwitch
    private lateinit var toggleUnits: MaterialButtonToggleGroup
    private lateinit var btnImperial: Button
    private lateinit var btnMetric: Button
    
    private lateinit var switchShowGForce: MaterialSwitch
    private lateinit var switchShowAvgSpeed: MaterialSwitch
    private lateinit var switchShowElevation: MaterialSwitch
    private lateinit var switchOled: MaterialSwitch
    private lateinit var switchCaffinate: MaterialSwitch
    private lateinit var btnClearData: MaterialButton

    private lateinit var toggleInterval: MaterialButtonToggleGroup
    private lateinit var sliderAccuracy: Slider
    private lateinit var tvAccuracyLabel: TextView
    private lateinit var sliderMinSpeed: Slider
    private lateinit var tvMinSpeedLabel: TextView
    private lateinit var sliderAutoStop: Slider
    private lateinit var tvAutoStopLabel: TextView

    private lateinit var sliderOilInterval: Slider
    private lateinit var tvOilIntervalLabel: TextView
    private lateinit var sliderTireInterval: Slider
    private lateinit var tvTireIntervalLabel: TextView

    private lateinit var switchBtAutoStart: MaterialSwitch
    private lateinit var llBtDevicePicker: View
    private lateinit var tvBtDeviceLabel: TextView
    private lateinit var btnPickBtDevice: MaterialButton

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindViews(view)
        setupListeners()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.apply {
            show()
            title = getString(R.string.nav_settings)
        }
    }

    private fun bindViews(view: View) {
        switchSmoothing = view.findViewById(R.id.switchSmoothing)
        switchAudio = view.findViewById(R.id.switchAudio)
        toggleUnits = view.findViewById(R.id.toggleUnits)
        btnImperial = view.findViewById(R.id.btnImperial)
        btnMetric = view.findViewById(R.id.btnMetric)
        
        switchShowGForce = view.findViewById(R.id.switchShowGForce)
        switchShowAvgSpeed = view.findViewById(R.id.switchShowAvgSpeed)
        switchShowElevation = view.findViewById(R.id.switchShowElevation)
        switchOled = view.findViewById(R.id.switchOled)
        switchCaffinate = view.findViewById(R.id.switchCaffinate)
        btnClearData = view.findViewById(R.id.btnClearData)

        toggleInterval = view.findViewById(R.id.toggleInterval)
        sliderAccuracy = view.findViewById(R.id.sliderAccuracy)
        tvAccuracyLabel = view.findViewById(R.id.tvAccuracyLabel)
        sliderMinSpeed = view.findViewById(R.id.sliderMinSpeed)
        tvMinSpeedLabel = view.findViewById(R.id.tvMinSpeedLabel)
        sliderAutoStop = view.findViewById(R.id.sliderAutoStop)
        tvAutoStopLabel = view.findViewById(R.id.tvAutoStopLabel)

        sliderOilInterval = view.findViewById(R.id.sliderOilInterval)
        tvOilIntervalLabel = view.findViewById(R.id.tvOilIntervalLabel)
        sliderTireInterval = view.findViewById(R.id.sliderTireInterval)
        tvTireIntervalLabel = view.findViewById(R.id.tvTireIntervalLabel)

        switchBtAutoStart = view.findViewById(R.id.switchBtAutoStart)
        llBtDevicePicker = view.findViewById(R.id.llBtDevicePicker)
        tvBtDeviceLabel = view.findViewById(R.id.tvBtDeviceLabel)
        btnPickBtDevice = view.findViewById(R.id.btnPickBtDevice)
    }

    private fun setupListeners() {
        switchSmoothing.setOnCheckedChangeListener { _, isChecked -> viewModel.setSpeedSmoothing(isChecked) }
        switchAudio.setOnCheckedChangeListener { _, isChecked -> viewModel.setPerformanceAudio(isChecked) }

        toggleUnits.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) viewModel.setUnits(if (checkedId == R.id.btnMetric) "metric" else "imperial")
        }

        switchShowGForce.setOnCheckedChangeListener { _, isChecked -> viewModel.setShowGForce(isChecked) }
        switchShowAvgSpeed.setOnCheckedChangeListener { _, isChecked -> viewModel.setShowAvgSpeed(isChecked) }
        switchShowElevation.setOnCheckedChangeListener { _, isChecked -> viewModel.setShowElevation(show = isChecked) }
        switchOled.setOnCheckedChangeListener { _, isChecked -> viewModel.setOledDarkMode(isChecked) }
        switchCaffinate.setOnCheckedChangeListener { _, isChecked -> viewModel.setCaffinate(isChecked) }

        btnClearData.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.clear_all_data_title)
                .setMessage(R.string.clear_all_data_msg)
                .setPositiveButton(R.string.btn_delete) { _, _ -> viewModel.clearAllTrips() }
                .setNegativeButton(R.string.btn_cancel, null)
                .show()
        }

        toggleInterval.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val interval = when(checkedId) {
                    R.id.btnInterval1s -> 1
                    R.id.btnInterval5s -> 5
                    R.id.btnInterval30s -> 30
                    R.id.btnInterval60s -> 60
                    else -> 60
                }
                viewModel.setTrackingInterval(interval)
            }
        }

        sliderAccuracy.addOnChangeListener { _, value, _ ->
            viewModel.setGpsAccuracyThreshold(value.toInt())
            tvAccuracyLabel.text = getString(R.string.label_gps_accuracy, value.toInt())
        }

        sliderMinSpeed.addOnChangeListener { _, value, _ ->
            viewModel.setMinMovingSpeed(value)
            tvMinSpeedLabel.text = getString(R.string.label_min_moving_speed, value)
        }

        sliderAutoStop.addOnChangeListener { _, value, _ ->
            viewModel.setAutoStopInactivity(value.toInt())
            tvAutoStopLabel.text = if (value == 0f) getString(R.string.label_auto_stop_never) else getString(R.string.label_auto_stop_format, value.toInt())
        }

        sliderOilInterval.addOnChangeListener { _, value, _ ->
            viewModel.setOilChangeInterval(value.toInt())
            tvOilIntervalLabel.text = getString(R.string.label_oil_change_format, value.toInt())
        }

        sliderTireInterval.addOnChangeListener { _, value, _ ->
            viewModel.setTireRotationInterval(value.toInt())
            tvTireIntervalLabel.text = getString(R.string.label_tire_rotation_format, value.toInt())
        }

        switchBtAutoStart.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setBluetoothAutoStart(isChecked)
            llBtDevicePicker.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
        btnPickBtDevice.setOnClickListener { showBtDevicePicker() }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.speedSmoothing.collect { switchSmoothing.isChecked = it } }
                launch { viewModel.performanceAudio.collect { switchAudio.isChecked = it } }
                launch { viewModel.unitSystem.collect { toggleUnits.check(if (it == "metric") R.id.btnMetric else R.id.btnImperial) } }
                launch { viewModel.showGForce.collect { switchShowGForce.isChecked = it } }
                launch { viewModel.showAvgSpeed.collect { switchShowAvgSpeed.isChecked = it } }
                launch { viewModel.showElevation.collect { switchShowElevation.isChecked = it } }
                launch { viewModel.oledDarkMode.collect { switchOled.isChecked = it == "oled" } }
                launch { viewModel.caffinate.collect { switchCaffinate.isChecked = it } }
                
                launch {
                    viewModel.trackingInterval.collect { interval ->
                        toggleInterval.check(when(interval) {
                            1 -> R.id.btnInterval1s
                            5 -> R.id.btnInterval5s
                            30 -> R.id.btnInterval30s
                            else -> R.id.btnInterval60s
                        })
                    }
                }
                launch {
                    viewModel.gpsAccuracyThreshold.collect {
                        sliderAccuracy.value = it.toFloat()
                        tvAccuracyLabel.text = getString(R.string.label_gps_accuracy, it)
                    }
                }
                launch {
                    viewModel.minMovingSpeed.collect {
                        sliderMinSpeed.value = it
                        tvMinSpeedLabel.text = getString(R.string.label_min_moving_speed, it)
                    }
                }
                launch {
                    viewModel.autoStopInactivity.collect {
                        sliderAutoStop.value = it.toFloat()
                        tvAutoStopLabel.text = if (it == 0) getString(R.string.label_auto_stop_never) else getString(R.string.label_auto_stop_format, it)
                    }
                }
                launch {
                    viewModel.oilChangeInterval.collect {
                        sliderOilInterval.value = it.toFloat()
                        tvOilIntervalLabel.text = getString(R.string.label_oil_change_format, it)
                    }
                }
                launch {
                    viewModel.tireRotationInterval.collect {
                        sliderTireInterval.value = it.toFloat()
                        tvTireIntervalLabel.text = getString(R.string.label_tire_rotation_format, it)
                    }
                }
                launch {
                    viewModel.bluetoothAutoStart.collect {
                        switchBtAutoStart.isChecked = it
                        llBtDevicePicker.visibility = if (it) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.bluetoothAutoStartDevice.collect { address ->
                        val displayAddress = if (address.isNullOrEmpty()) "None" else address
                        tvBtDeviceLabel.text = "Auto-Start Device: $displayAddress"
                    }
                }
            }
        }
    }

    private fun showBtDevicePicker() {
        val bluetoothManager = requireContext().getSystemService(android.content.Context.BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager
        val adapter = bluetoothManager.adapter
        
        if (adapter == null) {
            android.widget.Toast.makeText(requireContext(), "Bluetooth not supported", android.widget.Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val pairedDevices = adapter.bondedDevices.toList()
            if (pairedDevices.isEmpty()) {
                android.widget.Toast.makeText(requireContext(), "No paired devices found", android.widget.Toast.LENGTH_SHORT).show()
                return
            }

            val deviceNames = pairedDevices.map { it.name ?: "Unknown" }.toTypedArray()
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Select Bluetooth Device")
                .setItems(deviceNames) { _, which ->
                    val selectedDevice = pairedDevices[which]
                    viewModel.setBluetoothAutoStartDevice(selectedDevice.address)
                }
                .setNegativeButton("Cancel", null)
                .show()
        } catch (e: SecurityException) {
            android.widget.Toast.makeText(requireContext(), "Bluetooth permission required", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}
