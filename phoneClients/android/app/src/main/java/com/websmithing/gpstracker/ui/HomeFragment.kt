package com.websmithing.gpstracker.ui

import android.Manifest
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.asFlow
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.websmithing.gpstracker.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import kotlin.math.roundToInt

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private lateinit var tvSpeed: TextView
    private lateinit var tvSpeedUnit: TextView
    private lateinit var tvMaxSpeed: TextView
    private lateinit var tvAvgSpeed: TextView
    private lateinit var tvDistance: TextView
    private lateinit var tvAccuracy: TextView
    private lateinit var tvHeaderElevation: TextView
    private lateinit var tvSpeedLimit: TextView
    
    private lateinit var tvCurrentMaxSpeedLabel: TextView
    private lateinit var tvCurrentAvgSpeedLabel: TextView
    private lateinit var tvCurrentDistLabel: TextView

    private lateinit var trackingButton: MaterialButton
    private lateinit var pulseView: View
    private lateinit var gPuck: View

    private lateinit var gLevelContainer: View
    private lateinit var tvGForceLabel: View
    private lateinit var avgSpeedCard: View
    private lateinit var tvAltitudeLabel: View
    private lateinit var btnHudToggle: View
    private lateinit var homeRoot: View
    
    private lateinit var cardBatteryWarning: View
    private lateinit var btnFixBattery: View

    private val viewModel: TrackingViewModel by activityViewModels()

    private var smoothedGX = 0f
    private var smoothedGY = 0f
    private val alpha = 0.15f // Low-pass filter coefficient

    private var currentSpeedDisplay = 0
    private var speedAnimator: android.animation.ValueAnimator? = null

    private val distanceFormatter = DecimalFormat("0.00")
    private val speedFormatter = DecimalFormat("0.0")

    private val requestBackgroundPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                viewModel.startTracking()
            } else {
                Toast.makeText(requireContext(), R.string.toast_background_location_denied, Toast.LENGTH_LONG).show()
                viewModel.startTracking()
            }
        }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
            if (fineLocationGranted) {
                checkAndRequestBackgroundLocation()
            } else {
                Toast.makeText(requireContext(), R.string.toast_location_permission_required, Toast.LENGTH_SHORT).show()
            }
        }

    private fun checkAndRequestBackgroundLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasBackgroundLocation = androidx.core.content.ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            if (!hasBackgroundLocation) {
                com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.dialog_background_tracking_title)
                    .setMessage(R.string.dialog_background_tracking_msg)
                    .setPositiveButton(R.string.permission_button_settings) { _, _ ->
                        requestBackgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                    .setNegativeButton(R.string.permission_button_deny) { _, _ ->
                        viewModel.startTracking()
                    }
                    .show()
            } else {
                viewModel.startTracking()
            }
        } else {
            viewModel.startTracking()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindViews(view)
        setupListeners()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.title = getString(R.string.nav_current_trip)
        checkBatteryOptimization()
    }

    private fun checkBatteryOptimization() {
        val powerManager = requireContext().getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
        val isIgnoring = powerManager.isIgnoringBatteryOptimizations(requireContext().packageName)
        cardBatteryWarning.visibility = if (isIgnoring) View.GONE else View.VISIBLE
    }

    private fun bindViews(view: View) {
        tvSpeed = view.findViewById(R.id.tvSpeed)
        tvSpeedUnit = view.findViewById(R.id.tvSpeedUnit)
        tvMaxSpeed = view.findViewById(R.id.tvMaxSpeed)
        tvAvgSpeed = view.findViewById(R.id.tvAvgSpeed)
        tvDistance = view.findViewById(R.id.tvDistance)
        tvAccuracy = view.findViewById(R.id.tvAccuracy)
        tvHeaderElevation = view.findViewById(R.id.tvHeaderElevation)
        tvSpeedLimit = view.findViewById(R.id.tvSpeedLimit)
        
        tvCurrentMaxSpeedLabel = view.findViewById(R.id.tvCurrentMaxSpeedLabel)
        tvCurrentAvgSpeedLabel = view.findViewById(R.id.tvCurrentAvgSpeedLabel)
        tvCurrentDistLabel = view.findViewById(R.id.tvCurrentDistLabel)
        
        trackingButton = view.findViewById(R.id.trackingButton)
        pulseView = view.findViewById(R.id.pulseView)
        gPuck = view.findViewById(R.id.gPuck)

        gLevelContainer = view.findViewById(R.id.gLevelContainer)
        tvGForceLabel = view.findViewById(R.id.tvGForceLabel)
        avgSpeedCard = view.findViewById(R.id.avgSpeedCard)
        tvAltitudeLabel = view.findViewById(R.id.tvAltitudeLabel)
        btnHudToggle = view.findViewById(R.id.btnHudToggle)
        homeRoot = view.findViewById(R.id.homeRoot)
        
        cardBatteryWarning = view.findViewById(R.id.cardBatteryWarning)
        btnFixBattery = view.findViewById(R.id.btnFixBattery)
    }

    private fun setupListeners() {
        btnHudToggle.setOnClickListener {
            performHapticFeedback()
            viewModel.toggleHudMode()
        }
        btnFixBattery.setOnClickListener {
            val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = android.net.Uri.parse("package:${requireContext().packageName}")
            }
            startActivity(intent)
        }
        trackingButton.setOnClickListener {
            performHapticFeedback()
            if (viewModel.isTracking.value == true) {
                viewModel.stopTracking()
            } else {
                Toast.makeText(requireContext(), R.string.toast_trip_started, Toast.LENGTH_SHORT).show()
                val permissions = mutableListOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                requestPermissionLauncher.launch(permissions.toTypedArray())
            }
        }
    }

    private fun observeViewModel() {
        viewModel.isTracking.observe(viewLifecycleOwner) { isTracking ->
            val tracking = isTracking ?: false
            trackingButton.setText(if (tracking) R.string.btn_stop_trip else R.string.btn_start_trip)
            trackingButton.backgroundTintList = ColorStateList.valueOf(
                if (tracking) requireContext().getColor(R.color.colorStop) else requireContext().getColor(R.color.colorStart)
            )
            
            if (tracking) {
                pulseView.visibility = View.VISIBLE
                val anim = AnimationUtils.loadAnimation(requireContext(), R.anim.pulse)
                pulseView.startAnimation(anim)
            } else {
                pulseView.clearAnimation()
                pulseView.visibility = View.GONE
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.showGForce.collect { show ->
                        val visibility = if (show) View.VISIBLE else View.GONE
                        gLevelContainer.visibility = visibility
                        tvGForceLabel.visibility = visibility
                    }
                }

                launch {
                    viewModel.showAvgSpeed.collect { show ->
                        avgSpeedCard.visibility = if (show) View.VISIBLE else View.GONE
                    }
                }

                launch {
                    viewModel.showElevation.collect { show ->
                        val visibility = if (show) View.VISIBLE else View.GONE
                        tvAltitudeLabel.visibility = visibility
                        tvHeaderElevation.visibility = visibility
                    }
                }

                launch {
                    viewModel.unitSystem.collect { system ->
                        updateLabels(system)
                    }
                }

                launch {
                    viewModel.oledDarkMode.collect { mode ->
                        val isOled = mode == "oled"
                        view?.setBackgroundColor(if (isOled) android.graphics.Color.BLACK else requireContext().getColor(R.color.surface))
                    }
                }

                launch {
                    viewModel.isHudMode.collect { isHud ->
                        applyHudMode(isHud)
                    }
                }

                launch {
                    combine(viewModel.isHudMode, viewModel.isTracking.asFlow(), viewModel.caffinate) { hud, tracking, caffinate ->
                        Triple(hud, tracking, caffinate)
                    }.collect { (hud, tracking, caffinate) ->
                        val shouldKeepScreenOn = hud || (tracking == true && caffinate)
                        if (shouldKeepScreenOn) {
                            requireActivity().window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            requireActivity().window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                }

                launch {
                    combine(viewModel.liveSpeed, viewModel.unitSystem) { speed, system ->
                        speed to system
                    }.collect { (speedMs, system) ->
                        val convertedSpeed = if (system == "metric") (speedMs * 3.6f).roundToInt() else (speedMs * 2.23694f).roundToInt()
                        animateSpeed(convertedSpeed)
                    }
                }

                launch {
                    combine(viewModel.currentSpeedLimit, viewModel.unitSystem) { limitMs, system ->
                        limitMs to system
                    }.collect { (limitMs, system) ->
                        if (limitMs != null) {
                            val convertedLimit = if (system == "metric") (limitMs * 3.6f).roundToInt() else (limitMs * 2.23694f).roundToInt()
                            tvSpeedLimit.text = getString(R.string.label_speed_limit_format, convertedLimit.toString())
                        } else {
                            tvSpeedLimit.text = getString(R.string.label_speed_limit_format, "--")
                        }
                    }
                }

                launch {
                    viewModel.latestLocation.collect { location ->
                        if (location?.hasAltitude() == true) {
                            tvHeaderElevation.text = getString(R.string.elevation_format, location.altitude.roundToInt())
                        }
                        tvAccuracy.text = getString(R.string.dashboard_accuracy_format, (location?.accuracy ?: 0f).roundToInt())
                    }
                }

                launch {
                    viewModel.liveGForce.collect { data ->
                        // Smooth the transitions using a low-pass filter
                        smoothedGX = smoothedGX + alpha * (data.x - smoothedGX)
                        smoothedGY = smoothedGY + alpha * (data.y - smoothedGY)
                        
                        val scale = 25f 
                        gPuck.animate()
                            .translationX(smoothedGX * scale)   // Right turn = Positive X = Move Right
                            .translationY(-smoothedGY * scale)  // Forward accel = Positive Y = Move Up
                            .setDuration(100)
                            .start()
                    }
                }

                launch {
                    combine(viewModel.maxSpeed, viewModel.unitSystem) { speed, system ->
                        speed to system
                    }.collect { (speedMs, system) ->
                        val converted = if (system == "metric") speedMs * 3.6f else speedMs * 2.23694f
                        tvMaxSpeed.text = speedFormatter.format(converted)
                    }
                }

                launch {
                    combine(viewModel.avgSpeed, viewModel.unitSystem) { speed, system ->
                        speed to system
                    }.collect { (speedMs, system) ->
                        val converted = if (system == "metric") speedMs * 3.6f else speedMs * 2.23694f
                        tvAvgSpeed.text = speedFormatter.format(converted)
                    }
                }

                launch {
                    combine(viewModel.totalDistance, viewModel.unitSystem) { meters, system ->
                        meters to system
                    }.collect { (meters, system) ->
                        val converted = if (system == "metric") meters / 1000f else meters * 0.000621371f
                        tvDistance.text = distanceFormatter.format(converted)
                    }
                }
            }
        }
    }

    private fun updateLabels(system: String) {
        val isMetric = system == "metric"
        tvSpeedUnit.setText(if (isMetric) R.string.speed_unit_kmh else R.string.speed_unit_mph)
        
        tvCurrentMaxSpeedLabel.setText(if (isMetric) R.string.label_max_speed_kmh else R.string.label_max_speed_mph)
        tvCurrentAvgSpeedLabel.setText(if (isMetric) R.string.avg_speed_label else R.string.avg_speed_label)
        tvCurrentDistLabel.setText(if (isMetric) R.string.distance_label_km else R.string.distance_label_miles)
    }

    private fun animateSpeed(targetSpeed: Int) {
        if (targetSpeed == currentSpeedDisplay) return
        
        speedAnimator?.cancel()
        speedAnimator = android.animation.ValueAnimator.ofInt(currentSpeedDisplay, targetSpeed).apply {
            duration = 300
            addUpdateListener { animator ->
                val value = animator.animatedValue as Int
                tvSpeed.text = value.toString()
                currentSpeedDisplay = value
            }
            start()
        }
    }

    private fun applyHudMode(isHud: Boolean) {
        homeRoot.scaleX = if (isHud) -1f else 1f
        
        val visibility = if (isHud) View.GONE else View.VISIBLE
        view?.findViewById<View>(R.id.topBar)?.visibility = visibility
        view?.findViewById<View>(R.id.statsContainer)?.visibility = visibility
        trackingButton.visibility = visibility
        
        if (isHud) {
            view?.setBackgroundColor(android.graphics.Color.BLACK)
        } else {
            viewLifecycleOwner.lifecycleScope.launch {
                val mode = viewModel.oledDarkMode.first()
                view?.setBackgroundColor(if (mode == "oled") android.graphics.Color.BLACK else requireContext().getColor(R.color.surface))
            }
        }
    }

    private fun performHapticFeedback() {
        view?.performHapticFeedback(
            android.view.HapticFeedbackConstants.VIRTUAL_KEY,
            android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
        )
    }

    private fun performHeavyHapticFeedback() {
        view?.performHapticFeedback(
            android.view.HapticFeedbackConstants.LONG_PRESS,
            android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
        )
    }
}
