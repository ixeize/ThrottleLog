package com.websmithing.gpstracker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.websmithing.gpstracker.R
import com.websmithing.gpstracker.data.local.AchievementEntity
import com.websmithing.gpstracker.util.TripImageExporter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DecimalFormat

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private val viewModel: TrackingViewModel by activityViewModels()

    private lateinit var tvTotalDistance: TextView
    private lateinit var tvAllTimeMaxSpeed: TextView
    private lateinit var tvTripCount: TextView
    private lateinit var tvTotalDistLabel: TextView
    private lateinit var tvMaxSpeedLabel: TextView
    private lateinit var btnSettings: MaterialButton
    private lateinit var rvAchievements: RecyclerView
    private lateinit var toggleAchievementView: MaterialButtonToggleGroup

    private lateinit var progressOil: LinearProgressIndicator
    private lateinit var progressTires: LinearProgressIndicator
    private lateinit var tvOilLabel: TextView
    private lateinit var tvTireLabel: TextView
    private lateinit var btnResetOil: MaterialButton
    private lateinit var btnResetTires: MaterialButton
    private lateinit var sliderDrivingStyle: com.google.android.material.slider.Slider
    
    private lateinit var weeklyWrappedEntry: View

    private val speedFormatter = DecimalFormat("0.0")
    private val distanceFormatter = DecimalFormat("0.0")

    private var showOnlyUnlocked = true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_profile, container, false)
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
            title = getString(R.string.nav_profile)
        }
    }

    private fun bindViews(view: View) {
        tvTotalDistance = view.findViewById(R.id.tvTotalDistance)
        tvAllTimeMaxSpeed = view.findViewById(R.id.tvAllTimeMaxSpeed)
        tvTripCount = view.findViewById(R.id.tvTripCount)
        tvTotalDistLabel = view.findViewById(R.id.tvTotalDistLabel)
        tvMaxSpeedLabel = view.findViewById(R.id.tvMaxSpeedLabel)
        btnSettings = view.findViewById(R.id.btnSettings)
        rvAchievements = view.findViewById(R.id.rvAchievements)
        toggleAchievementView = view.findViewById(R.id.toggleAchievementView)

        progressOil = view.findViewById(R.id.progressOil)
        progressTires = view.findViewById(R.id.progressTires)
        tvOilLabel = view.findViewById(R.id.tvOilLabel)
        tvTireLabel = view.findViewById(R.id.tvTireLabel)
        btnResetOil = view.findViewById(R.id.btnResetOil)
        btnResetTires = view.findViewById(R.id.btnResetTires)
        sliderDrivingStyle = view.findViewById(R.id.sliderDrivingStyle)
        
        weeklyWrappedEntry = view.findViewById(R.id.weeklyWrappedEntry)

        rvAchievements.layoutManager = androidx.recyclerview.widget.GridLayoutManager(requireContext(), 2)
    }

    private fun setupListeners() {
        btnSettings.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.nav_host_fragment, SettingsFragment())
                .addToBackStack(null)
                .commit()
        }

        toggleAchievementView.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                showOnlyUnlocked = checkedId == R.id.btnUnlockedOnly
                refreshAchievementList()
            }
        }

        btnResetOil.setOnClickListener { viewModel.resetOilChange() }
        btnResetTires.setOnClickListener { viewModel.resetTireRotation() }
        
        weeklyWrappedEntry.setOnClickListener { showWeeklyWrappedDialog() }
    }

    private fun showWeeklyWrappedDialog() {
        viewLifecycleOwner.lifecycleScope.launch {
            val stats = viewModel.weeklyStats.first()
            if (stats == null) {
                Snackbar.make(requireView(), R.string.snackbar_weekly_recap_empty, Snackbar.LENGTH_SHORT).show()
                return@launch
            }

            val system = viewModel.unitSystem.first()
            val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_weekly_wrapped, null)
            
            val tvTrips = dialogView.findViewById<TextView>(R.id.tvWrappedTrips)
            val tvFastest = dialogView.findViewById<TextView>(R.id.tvWrappedFastest)
            val tvAvg = dialogView.findViewById<TextView>(R.id.tvWrappedAvg)
            val tvRoad = dialogView.findViewById<TextView>(R.id.tvWrappedRoad)
            val btnShare = dialogView.findViewById<MaterialButton>(R.id.btnShareWrapped)
            val btnClose = dialogView.findViewById<MaterialButton>(R.id.btnCloseWrapped)

            val isMetric = system == "metric"
            val unit = if (isMetric) getString(R.string.speed_unit_kmh) else getString(R.string.speed_unit_mph)
            val maxSpeed = if (isMetric) stats.maxSpeed * 3.6f else stats.maxSpeed * 2.23694f
            val avgSpeed = if (isMetric) stats.avgSpeed * 3.6f else stats.avgSpeed * 2.23694f

            tvTrips.text = getString(R.string.weekly_trips_format, stats.tripCount)
            tvFastest.text = getString(R.string.badge_format, speedFormatter.format(maxSpeed), unit)
            tvAvg.text = getString(R.string.badge_format, speedFormatter.format(avgSpeed), unit)
            tvRoad.text = stats.topRoad?.uppercase() ?: getString(R.string.weekly_local_roads)

            val dialog = AlertDialog.Builder(requireContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                .setView(dialogView)
                .create()

            btnShare.setOnClickListener { shareWeeklyWrapped() }
            btnClose.setOnClickListener { dialog.dismiss() }
            
            dialog.show()
        }
    }

    private fun shareWeeklyWrapped() {
        viewLifecycleOwner.lifecycleScope.launch {
            val stats = viewModel.weeklyStats.first() ?: return@launch
            val system = viewModel.unitSystem.first()
            val exporter = TripImageExporter(requireContext())
            val bitmap = exporter.createWeeklyWrapped(stats, system)
            
            saveBitmapToCache(bitmap, "weekly_wrapped.png")?.let { uri ->
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(android.content.Intent.createChooser(intent, getString(R.string.share_weekly_wrapped)))
            }
        }
    }

    private suspend fun saveBitmapToCache(bitmap: android.graphics.Bitmap, fileName: String): android.net.Uri? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val cachePath = java.io.File(requireContext().cacheDir, "images")
            cachePath.mkdirs()
            val stream = java.io.FileOutputStream("$cachePath/$fileName")
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
            stream.close()
            
            androidx.core.content.FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().applicationContext.packageName}.fileprovider",
                java.io.File(cachePath, fileName)
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun refreshAchievementList() {
        viewLifecycleOwner.lifecycleScope.launch {
            combine(
                viewModel.achievements,
                viewModel.totalDistanceAllTime,
                viewModel.maxSpeedAllTime
            ) { unlocked, totalDist, maxSpeed ->
                val allPossible = viewModel.getAllPossibleAchievements()
                val listToDisplay = if (showOnlyUnlocked) {
                    unlocked
                } else {
                    allPossible.map { possible ->
                        unlocked.find { it.id == possible.id } ?: possible.copy(unlockedAt = null)
                    }
                }
                
                val stats = mapOf(
                    "totalDistance" to totalDist,
                    "maxSpeed" to maxSpeed
                )
                
                listToDisplay to stats
            }.collect { (list, stats) ->
                rvAchievements.adapter = AchievementAdapter(list, stats)
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.unitSystem.collect { system ->
                        val isMetric = system == "metric"
                        tvTotalDistLabel.setText(if (isMetric) R.string.label_total_dist_km else R.string.label_total_dist_mi)
                        tvMaxSpeedLabel.setText(if (isMetric) R.string.label_max_speed_kmh else R.string.label_max_speed_mph)
                    }
                }

                launch {
                    combine(viewModel.totalDistanceAllTime, viewModel.unitSystem) { dist, system ->
                        dist to system
                    }.collect { (meters, system) ->
                        val converted = if (system == "metric") meters / 1000f else meters * 0.000621371f
                        tvTotalDistance.text = distanceFormatter.format(converted)
                    }
                }

                launch {
                    combine(viewModel.maxSpeedAllTime, viewModel.unitSystem) { speed, system ->
                        speed to system
                    }.collect { (speedMs, system) ->
                        val converted = if (system == "metric") speedMs * 3.6f else speedMs * 2.23694f
                        tvAllTimeMaxSpeed.text = speedFormatter.format(converted)
                    }
                }

                launch {
                    viewModel.tripCount.collect { count ->
                        tvTripCount.text = count.toString()
                    }
                }

                launch {
                    viewModel.drivingScore.collect { score ->
                        sliderDrivingStyle.value = score.toFloat()
                    }
                }

                launch {
                    viewModel.achievements.collect { refreshAchievementList() }
                }

                launch {
                    combine(
                        viewModel.totalDistanceAllTime,
                        viewModel.oilChangeInterval,
                        viewModel.lastOilChangeMileage
                    ) { total, interval, last ->
                        Triple(total * 0.000621371f, interval, last)
                    }.collect { (totalMiles, interval, lastMileage) ->
                        val diff = totalMiles - lastMileage
                        val remaining = (interval - diff).coerceAtLeast(0f)
                        val percent = ((remaining / interval) * 100).toInt().coerceIn(0, 100)
                        progressOil.progress = percent
                        tvOilLabel.text = getString(R.string.label_oil_life_format, percent, remaining.toInt())
                    }
                }

                launch {
                    combine(
                        viewModel.totalDistanceAllTime,
                        viewModel.tireRotationInterval,
                        viewModel.lastTireRotationMileage
                    ) { total, interval, last ->
                        Triple(total * 0.000621371f, interval, last)
                    }.collect { (totalMiles, interval, lastMileage) ->
                        val diff = totalMiles - lastMileage
                        val remaining = (interval - diff).coerceAtLeast(0f)
                        val percent = ((remaining / interval) * 100).toInt().coerceIn(0, 100)
                        progressTires.progress = percent
                        tvTireLabel.text = getString(R.string.label_tires_format, percent, remaining.toInt())
                    }
                }
            }
        }
    }

    class AchievementAdapter(
        private val achievements: List<AchievementEntity>,
        private val currentStats: Map<String, Float> // Added for progress calculation
    ) : RecyclerView.Adapter<AchievementAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(R.id.tvBadgeTitle)
            val icon: android.widget.ImageView = view.findViewById(R.id.ivBadge)
            val progress: LinearProgressIndicator = view.findViewById(R.id.badgeProgress)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_achievement, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = achievements[position]
            val isUnlocked = item.unlockedAt != null
            
            holder.title.text = item.title
            holder.title.alpha = if (isUnlocked) 1.0f else 0.5f
            holder.icon.alpha = if (isUnlocked) 1.0f else 0.3f
            
            if (isUnlocked) {
                holder.progress.visibility = View.GONE
            } else {
                val p = calculateProgress(item.id, currentStats)
                if (p > 0f) {
                    holder.progress.visibility = View.VISIBLE
                    holder.progress.progress = (p * 100).toInt()
                } else {
                    holder.progress.visibility = View.GONE
                }
            }
        }

        private fun calculateProgress(id: String, stats: Map<String, Float>): Float {
            val totalDist = stats["totalDistance"] ?: 0f
            val maxSpeed = stats["maxSpeed"] ?: 0f
            val maxElev = stats["maxElevation"] ?: 0f
            
            return when(id) {
                "road_warrior" -> (totalDist / 16093.4f).coerceIn(0f, 1f) // 10 miles
                "centurion" -> (totalDist / 160934f).coerceIn(0f, 1f) // 100 miles
                "mountain_goat" -> (maxElev / 500f).coerceIn(0f, 1f)
                "speed_demon" -> (maxSpeed / 29.05f).coerceIn(0f, 1f) // 65 mph
                "triple_digits" -> (maxSpeed / 44.7f).coerceIn(0f, 1f) // 100 mph
                "high_altitude" -> (maxElev / 1000f).coerceIn(0f, 1f)
                else -> 0f
            }
        }

        override fun getItemCount() = achievements.size
    }
}
