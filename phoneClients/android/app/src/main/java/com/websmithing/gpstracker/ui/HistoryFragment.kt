package com.websmithing.gpstracker.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.websmithing.gpstracker.R
import com.websmithing.gpstracker.data.local.TripEntity
import com.websmithing.gpstracker.util.TripImageExporter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*

@AndroidEntryPoint
class HistoryFragment : Fragment() {

    private val viewModel: TrackingViewModel by activityViewModels()
    private lateinit var rvTrips: RecyclerView
    private lateinit var emptyState: View
    private lateinit var adapter: TripAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_history, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        adapter = TripAdapter({ trip -> exportTrip(trip) }, { trip, sharedView -> openTripDetail(trip, sharedView) }, "imperial")
        rvTrips = view.findViewById(R.id.rvTrips)
        emptyState = view.findViewById(R.id.emptyState)
        rvTrips.layoutManager = LinearLayoutManager(requireContext())
        rvTrips.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.unitSystem.collect { system ->
                        adapter.setUnitSystem(system)
                    }
                }
                launch {
                    viewModel.allTrips.collect { trips ->
                        adapter.submitList(trips)
                        emptyState.visibility = if (trips.isEmpty()) View.VISIBLE else View.GONE
                        rvTrips.visibility = if (trips.isEmpty()) View.GONE else View.VISIBLE
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.apply {
            show()
            title = getString(R.string.nav_history)
        }
    }

    private fun openTripDetail(trip: TripEntity, sharedView: View) {
        val detailFragment = TripDetailFragment.newInstance(trip.id)
        
        parentFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out, android.R.anim.fade_in, android.R.anim.fade_out)
            .addSharedElement(sharedView, "trip_detail_${trip.id}")
            .replace(R.id.nav_host_fragment, detailFragment)
            .addToBackStack(null)
            .commit()
    }

    private fun exportTrip(trip: TripEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val points = viewModel.getTripPoints(trip.id)
            if (points.isEmpty()) return@launch

            val system = viewModel.unitSystem.first()
            val exporter = TripImageExporter(requireContext())
            val bitmap = exporter.createTripSummary(trip, points, system)
            
            saveBitmapToCache(bitmap, "trip_${trip.id}.png")?.let { uri ->
                shareImage(uri)
            }
        }
    }

    private suspend fun saveBitmapToCache(bitmap: Bitmap, fileName: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val cachePath = File(requireContext().cacheDir, "images")
            cachePath.mkdirs()
            val stream = FileOutputStream("$cachePath/$fileName")
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.close()
            
            FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().applicationContext.packageName}.fileprovider",
                File(cachePath, fileName)
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun shareImage(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_trip_summary)))
    }

    class TripAdapter(
        private val onShareClick: (TripEntity) -> Unit,
        private val onItemClick: (TripEntity, View) -> Unit,
        private var unitSystem: String
    ) : ListAdapter<TripEntity, TripAdapter.TripViewHolder>(TripDiffCallback()) {
        
        private val dateFormatter = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())
        private val distanceFormatter = DecimalFormat("0.00")
        private val speedFormatter = DecimalFormat("0.0")

        fun setUnitSystem(system: String) {
            unitSystem = system
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TripViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_trip, parent, false)
            return TripViewHolder(view)
        }

        override fun onBindViewHolder(holder: TripViewHolder, position: Int) {
            val trip = getItem(position)
            val context = holder.itemView.context
            
            holder.itemView.transitionName = "trip_detail_${trip.id}"
            
            val title = trip.name ?: dateFormatter.format(Date(trip.startTime))
            holder.tvDate.text = title
            
            val isMetric = unitSystem == "metric"
            
            val dist = if (isMetric) trip.totalDistance / 1000f else trip.totalDistance * 0.000621371f
            holder.tvDistance.text = context.getString(
                if (isMetric) R.string.history_distance_format_km else R.string.history_distance_format,
                distanceFormatter.format(dist)
            )
            
            val speed = if (isMetric) trip.maxSpeed * 3.6f else trip.maxSpeed * 2.23694f
            holder.tvMaxSpeed.text = context.getString(
                if (isMetric) R.string.history_max_speed_format_kmh else R.string.history_max_speed_format,
                speedFormatter.format(speed)
            )

            holder.tvElevation.text = context.getString(R.string.history_elevation_format, trip.maxElevation.toInt())
            
            val hours = trip.durationMillis / 3600000
            val minutes = (trip.durationMillis % 3600000) / 60000
            val seconds = (trip.durationMillis % 60000) / 1000
            val durationStr = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
            holder.tvDuration.text = context.getString(R.string.history_duration_label, durationStr)

            holder.btnExport.setOnClickListener { onShareClick(trip) }
            holder.itemView.setOnClickListener { onItemClick(trip, holder.itemView) }

            // Weather Binding
            if (trip.weatherTemp != null) {
                holder.tvWeatherContainer.visibility = View.VISIBLE
                val temp = if (unitSystem == "metric") trip.weatherTemp else (trip.weatherTemp * 9/5) + 32
                holder.tvWeatherTemp.text = String.format(Locale.getDefault(), "%.0f°", temp)
                holder.tvWeatherIcon.text = when(trip.weatherCondition) {
                    "Clear" -> "☀️"
                    "Partly Cloudy" -> "⛅"
                    "Cloudy" -> "☁️"
                    "Rain" -> "🌧️"
                    "Drizzle" -> "🌦️"
                    "Fog" -> "🌫️"
                    "Snow" -> "❄️"
                    else -> "🌡️"
                }
            } else {
                holder.tvWeatherContainer.visibility = View.GONE
            }
        }

        class TripViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvDate: TextView = view.findViewById(R.id.tvTripDate)
            val tvDistance: TextView = view.findViewById(R.id.tvTripDistance)
            val tvMaxSpeed: TextView = view.findViewById(R.id.tvTripMaxSpeed)
            val tvElevation: TextView = view.findViewById(R.id.tvTripElevation)
            val tvDuration: TextView = view.findViewById(R.id.tvTripDuration)
            val btnExport: ImageButton = view.findViewById(R.id.btnExport)
            val tvWeatherContainer: View = view.findViewById(R.id.weatherContainer)
            val tvWeatherIcon: TextView = view.findViewById(R.id.tvWeatherIcon)
            val tvWeatherTemp: TextView = view.findViewById(R.id.tvWeatherTemp)
        }

        class TripDiffCallback : DiffUtil.ItemCallback<TripEntity>() {
            override fun areItemsTheSame(oldItem: TripEntity, newItem: TripEntity): Boolean = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: TripEntity, newItem: TripEntity): Boolean = oldItem == newItem
        }
    }
}
