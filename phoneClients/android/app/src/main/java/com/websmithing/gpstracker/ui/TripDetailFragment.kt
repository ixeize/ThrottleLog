package com.websmithing.gpstracker.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.checkbox.MaterialCheckBox
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.websmithing.gpstracker.R
import com.websmithing.gpstracker.data.local.TripEntity
import com.websmithing.gpstracker.data.local.TripPointEntity
import com.websmithing.gpstracker.util.ExportOptions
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
class TripDetailFragment : Fragment() {

    private val viewModel: TrackingViewModel by activityViewModels()
    
    private lateinit var ivTripPath: ImageView
    private lateinit var mapContainer: View
    private lateinit var toggleGroup: MaterialButtonToggleGroup
    private lateinit var speedChart: LineChart
    
    private lateinit var tvTitle: TextView
    private lateinit var tvDate: TextView
    private lateinit var tvDistance: TextView
    private lateinit var tvDuration: TextView
    private lateinit var tvMaxSpeed: TextView
    private lateinit var tvTurns: TextView
    private lateinit var tvGForce: TextView
    private lateinit var tvHarsh: TextView
    private lateinit var btnExport: MaterialButton
    private lateinit var btnDelete: MaterialButton

    private lateinit var btnExportGPX: MaterialButton
    private lateinit var btnExportCSV: MaterialButton

    private lateinit var cardScrubSnapshot: View
    private lateinit var tvScrubSpeed: TextView
    private lateinit var tvScrubG: TextView
    private lateinit var tvScrubAlt: TextView

    private lateinit var trip: TripEntity
    private lateinit var points: List<TripPointEntity>
    private var googleMap: GoogleMap? = null
    
    private val distanceFormatter = DecimalFormat("0.00")
    private val speedFormatter = DecimalFormat("0.0")
    private val dateFormatter = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())

    companion object {
        private const val ARG_TRIP_ID = "trip_id"
        fun newInstance(tripId: Long) = TripDetailFragment().apply {
            arguments = Bundle().apply { putLong(ARG_TRIP_ID, tripId) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedElementEnterTransition = android.transition.TransitionInflater.from(context)
            .inflateTransition(android.R.transition.move)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_trip_detail, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindViews(view)
        
        val tripId = arguments?.getLong(ARG_TRIP_ID) ?: return
        view.transitionName = "trip_detail_$tripId"
        
        val mapFragment = childFragmentManager.findFragmentById(R.id.mapContainer) as? SupportMapFragment
        mapFragment?.getMapAsync { map ->
            googleMap = map
            map.uiSettings.isZoomControlsEnabled = true
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val trips = viewModel.allTrips.first()
            trip = trips.find { it.id == tripId } ?: return@launch
            val system = viewModel.unitSystem.first()
            points = viewModel.getTripPoints(trip.id)
            
            displayTrip(trip, points, system)
            setupChart(points, system)
            setupMap(points)
        }
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as? androidx.appcompat.app.AppCompatActivity)?.supportActionBar?.title = getString(R.string.nav_trip_detail)
    }

    private fun bindViews(view: View) {
        ivTripPath = view.findViewById(R.id.ivTripPath)
        mapContainer = view.findViewById(R.id.mapContainer)
        toggleGroup = view.findViewById(R.id.toggleGroup)
        speedChart = view.findViewById(R.id.speedChart)
        
        tvTitle = view.findViewById(R.id.tvDetailTitle)
        tvDate = view.findViewById(R.id.tvDetailDate)
        tvDistance = view.findViewById(R.id.tvDetailDistance)
        tvDuration = view.findViewById(R.id.tvDetailDuration)
        tvMaxSpeed = view.findViewById(R.id.tvDetailMaxSpeed)
        tvTurns = view.findViewById(R.id.tvDetailTurns)
        tvGForce = view.findViewById(R.id.tvDetailGForce)
        tvHarsh = view.findViewById(R.id.tvDetailHarsh)
        btnExport = view.findViewById(R.id.btnDetailExport)
        btnDelete = view.findViewById(R.id.btnDeleteTrip)
        
        btnExportGPX = view.findViewById(R.id.btnExportGPX)
        btnExportCSV = view.findViewById(R.id.btnExportCSV)
        
        cardScrubSnapshot = view.findViewById(R.id.cardScrubSnapshot)
        tvScrubSpeed = view.findViewById(R.id.tvScrubSpeed)
        tvScrubG = view.findViewById(R.id.tvScrubG)
        tvScrubAlt = view.findViewById(R.id.tvScrubAlt)
        
        btnExport.setOnClickListener { showAdvancedExportUI() }
        btnDelete.setOnClickListener { showDeleteConfirmation() }
        
        btnExportGPX.setOnClickListener { exportData("gpx") }
        btnExportCSV.setOnClickListener { exportData("csv") }
        
        toggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                when (checkedId) {
                    R.id.btnShowPath -> {
                        ivTripPath.visibility = View.VISIBLE
                        mapContainer.visibility = View.GONE
                    }
                    R.id.btnShowMap -> {
                        ivTripPath.visibility = View.GONE
                        mapContainer.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun setupChart(points: List<TripPointEntity>, unitSystem: String) {
        if (points.isEmpty()) return
        
        val entries = points.mapIndexed { index, pt ->
            val speed = if (unitSystem == "metric") pt.speed * 3.6f else pt.speed * 2.23694f
            Entry(index.toFloat(), speed)
        }

        val dataSet = LineDataSet(entries, "Speed").apply {
            color = Color.parseColor("#B4EB00")
            setDrawCircles(false)
            setDrawValues(false)
            lineWidth = 2f
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawFilled(true)
            fillColor = Color.parseColor("#B4EB00")
            fillAlpha = 40
        }

        speedChart.apply {
            data = LineData(dataSet)
            description.isEnabled = false
            legend.isEnabled = false
            xAxis.isEnabled = false
            axisRight.isEnabled = false
            axisLeft.textColor = Color.LTGRAY
            axisLeft.gridColor = Color.parseColor("#1C1C1E")
            setTouchEnabled(true)

            setOnChartValueSelectedListener(object : com.github.mikephil.charting.listener.OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry?, h: com.github.mikephil.charting.highlight.Highlight?) {
                    e?.let { entry ->
                        val index = entry.x.toInt()
                        if (index in points.indices) {
                            showScrubPoint(points[index], unitSystem)
                        }
                    }
                }
                override fun onNothingSelected() {
                    cardScrubSnapshot.visibility = View.GONE
                }
            })

            animateX(800)
            invalidate()
        }
    }

    private fun showScrubPoint(point: TripPointEntity, unitSystem: String) {
        cardScrubSnapshot.visibility = View.VISIBLE

        val isMetric = unitSystem == "metric"
        val speed = if (isMetric) point.speed * 3.6f else point.speed * 2.23694f
        tvScrubSpeed.text = "${speedFormatter.format(speed)} ${if (isMetric) "KM/H" else "MPH"}"
        tvScrubG.text = getString(R.string.gforce_format, point.gForce)
        tvScrubAlt.text = getString(R.string.elevation_format, point.elevation.toInt())

        googleMap?.let { map ->
            val ll = LatLng(point.latitude, point.longitude)
            map.animateCamera(CameraUpdateFactory.newLatLng(ll))
        }
    }

    private fun exportData(format: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val content = if (format == "gpx") {
                com.websmithing.gpstracker.util.DataExporter.generateGPX(trip, points)
            } else {
                com.websmithing.gpstracker.util.DataExporter.generateCSV(points)
            }

            val fileName = "trip_${trip.id}.${format}"
            saveTextFileToCache(content, fileName)?.let { uri ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = if (format == "gpx") "application/gpx+xml" else "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(intent, "Export Trip Data"))
            }
        }
    }

    private suspend fun saveTextFileToCache(content: String, fileName: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val cachePath = File(requireContext().cacheDir, "exports")
            cachePath.mkdirs()
            val file = File(cachePath, fileName)
            file.writeText(content)
            FileProvider.getUriForFile(requireContext(), "${requireContext().applicationContext.packageName}.fileprovider", file)
        } catch (e: Exception) { null }
    }

    private fun setupMap(points: List<TripPointEntity>) {
        if (points.isEmpty()) return
        val map = googleMap ?: return
        
        val pathOptions = PolylineOptions().apply {
            color(Color.parseColor("#B4EB00"))
            width(12f)
        }
        
        val boundsBuilder = LatLngBounds.Builder()
        points.forEach { pt ->
            val ll = LatLng(pt.latitude, pt.longitude)
            pathOptions.add(ll)
            boundsBuilder.include(ll)
        }
        
        map.clear()
        map.addPolyline(pathOptions)
        
        try {
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 120))
        } catch (e: Exception) {}
    }

    private fun displayTrip(trip: TripEntity, points: List<TripPointEntity>, unitSystem: String) {
        tvTitle.text = trip.name ?: "Unnamed Trip"
        tvDate.text = dateFormatter.format(Date(trip.startTime))
        
        val isMetric = unitSystem == "metric"
        val dist = if (isMetric) trip.totalDistance / 1000f else trip.totalDistance * 0.000621371f
        tvDistance.text = getString(if (isMetric) R.string.history_distance_format_km else R.string.history_distance_format, distanceFormatter.format(dist))
        
        val speed = if (isMetric) trip.maxSpeed * 3.6f else trip.maxSpeed * 2.23694f
        tvMaxSpeed.text = getString(if (isMetric) R.string.history_max_speed_format_kmh else R.string.history_max_speed_format, speedFormatter.format(speed))
        
        tvTurns.text = trip.turnCount.toString()
        tvGForce.text = getString(R.string.gforce_format, trip.maxGForce)
        tvHarsh.text = trip.harshEvents.toString()
        
        val hours = trip.durationMillis / 3600000
        val minutes = (trip.durationMillis % 3600000) / 60000
        val seconds = (trip.durationMillis % 60000) / 1000
        tvDuration.text = String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
        
        if (points.isNotEmpty()) {
            val exporter = TripImageExporter(requireContext())
            val previewBitmap = exporter.createPathPreview(points, 800, 600)
            ivTripPath.setImageBitmap(previewBitmap)
        }
    }

    private fun showAdvancedExportUI() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_export_preview, null)
        val ivPreview = dialogView.findViewById<ImageView>(R.id.ivExportPreview)
        
        val cbDist = dialogView.findViewById<MaterialCheckBox>(R.id.cbDistance)
        val cbSpeed = dialogView.findViewById<MaterialCheckBox>(R.id.cbMaxSpeed)
        val cbAvgSpeed = dialogView.findViewById<MaterialCheckBox>(R.id.cbAvgSpeed)
        val cbDur = dialogView.findViewById<MaterialCheckBox>(R.id.cbDuration)
        val cbGf = dialogView.findViewById<MaterialCheckBox>(R.id.cbGForce)
        val cbTrn = dialogView.findViewById<MaterialCheckBox>(R.id.cbTurns)
        val cbHsh = dialogView.findViewById<MaterialCheckBox>(R.id.cbHarsh)
        val cbElv = dialogView.findViewById<MaterialCheckBox>(R.id.cbElevation)
        val cbAcc = dialogView.findViewById<MaterialCheckBox>(R.id.cbAccuracy)
        
        val btnShare = dialogView.findViewById<MaterialButton>(R.id.btnFinalShare)
        val btnCancel = dialogView.findViewById<MaterialButton>(R.id.btnCancelExport)
        
        val exporter = TripImageExporter(requireContext())
        var currentOptions = ExportOptions()
        var currentBitmap: Bitmap? = null

        fun updatePreview() {
            viewLifecycleOwner.lifecycleScope.launch {
                val system = viewModel.unitSystem.first()
                currentBitmap = exporter.createTripSummary(trip, points, system, currentOptions)
                ivPreview.setImageBitmap(currentBitmap)
            }
        }

        val checkListener = View.OnClickListener {
            currentOptions = ExportOptions(
                includeDistance = cbDist.isChecked,
                includeMaxSpeed = cbSpeed.isChecked,
                includeAvgSpeed = cbAvgSpeed.isChecked,
                includeDuration = cbDur.isChecked,
                includeGForce = cbGf.isChecked,
                includeTurns = cbTrn.isChecked,
                includeHarshEvents = cbHsh.isChecked,
                includeElevation = cbElv.isChecked,
                includeAccuracy = cbAcc.isChecked,
            )
            updatePreview()
        }

        listOf(cbDist, cbSpeed, cbAvgSpeed, cbDur, cbGf, cbTrn, cbHsh, cbElv, cbAcc).forEach { 
            it.setOnClickListener(checkListener) 
        }

        val dialog = AlertDialog.Builder(requireContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            .setView(dialogView)
            .create()

        btnShare.setOnClickListener {
            currentBitmap?.let { 
                viewLifecycleOwner.lifecycleScope.launch {
                    saveBitmapToCache(it, "trip_${trip.id}_final.png")?.let { uri ->
                        shareImage(uri)
                        dialog.dismiss()
                    }
                }
            }
        }
        
        btnCancel.setOnClickListener { dialog.dismiss() }

        dialog.show()
        updatePreview()
    }

    private suspend fun saveBitmapToCache(bitmap: Bitmap, fileName: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val cachePath = File(requireContext().cacheDir, "images")
            cachePath.mkdirs()
            val stream = FileOutputStream("$cachePath/$fileName")
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.close()
            FileProvider.getUriForFile(requireContext(), "${requireContext().applicationContext.packageName}.fileprovider", File(cachePath, fileName))
        } catch (e: Exception) { null }
    }

    private fun shareImage(uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_trip_summary)))
    }

    private fun showDeleteConfirmation() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_trip_confirm_title)
            .setMessage(R.string.delete_trip_confirm_msg)
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                viewModel.deleteTrip(trip.id)
                requireActivity().onBackPressedDispatcher.onBackPressed()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
}
