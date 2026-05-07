package com.websmithing.gpstracker.util

import android.content.Context
import android.graphics.*
import com.websmithing.gpstracker.R
import com.websmithing.gpstracker.data.local.TripEntity
import com.websmithing.gpstracker.data.local.TripPointEntity
import com.websmithing.gpstracker.data.repository.WeeklyStats
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*

data class ExportOptions(
    val includeDistance: Boolean = true,
    val includeMaxSpeed: Boolean = true,
    val includeAvgSpeed: Boolean = true,
    val includeDuration: Boolean = true,
    val includeTurns: Boolean = true,
    val includeGForce: Boolean = true,
    val includeHarshEvents: Boolean = true,
    val includeElevation: Boolean = true,
    val includeAccuracy: Boolean = true
)

class TripImageExporter(private val context: Context) {

    private val distanceFormatter = DecimalFormat("0.00")
    private val speedFormatter = DecimalFormat("0.1")
    private val gForceFormatter = DecimalFormat("0.00")
    private val dateFormatter = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault())

    private val COLOR_LIME = Color.parseColor("#B4EB00")
    private val COLOR_CYAN = Color.parseColor("#00E5FF")
    private val COLOR_GREY = Color.parseColor("#C7C7CC")
    private val COLOR_RED = Color.parseColor("#FF5252")

    fun createPathPreview(points: List<TripPointEntity>, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)
        if (points.isNotEmpty()) {
            drawEnhancedPath(canvas, points, 0, 0, width, height, paddingFactor = 0.1f)
        }
        return bitmap
    }

    fun createHeatmapPreview(points: List<TripPointEntity>, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)
        if (points.isNotEmpty()) {
            drawHeatmapPath(canvas, points, 0, 0, width, height, paddingFactor = 0.1f)
        }
        return bitmap
    }

    fun createTripSummary(
        trip: TripEntity, 
        points: List<TripPointEntity>, 
        unitSystem: String = "imperial",
        options: ExportOptions = ExportOptions()
    ): Bitmap {
        val width = 1080
        val height = 1800 // Increased height for more stats
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(Color.BLACK)

        // Title Area
        val titlePaint = Paint().apply {
            color = COLOR_LIME
            textSize = 60f
            isFakeBoldText = true
            isAntiAlias = true
            letterSpacing = 0.05f
        }
        canvas.drawText(context.getString(R.string.export_trip_telemetry), 60f, 120f, titlePaint)

        val datePaint = Paint().apply {
            color = COLOR_GREY
            textSize = 40f
            isAntiAlias = true
        }
        canvas.drawText(dateFormatter.format(Date(trip.startTime)), 60f, 180f, datePaint)

        // Draw Path Section
        if (points.isNotEmpty()) {
            drawEnhancedPath(canvas, points, 60, 250, width - 120, height - 1000, paddingFactor = 0.05f)
        }

        // Stats Footer Section
        drawSelectiveStats(canvas, trip, points, 60, height - 700, unitSystem, options)

        return bitmap
    }

    private fun drawEnhancedPath(
        canvas: Canvas, 
        points: List<TripPointEntity>, 
        x: Int, 
        y: Int, 
        w: Int, 
        h: Int,
        paddingFactor: Float = 0f
    ) {
        if (points.isEmpty()) return
        
        val lats = points.map { it.latitude }
        val lons = points.map { it.longitude }
        val minLat = lats.min(); val maxLat = lats.max()
        val minLon = lons.min(); val maxLon = lons.max()

        val latRange = (maxLat - minLat).coerceAtLeast(0.00001)
        val lonRange = (maxLon - minLon).coerceAtLeast(0.00001)
        
        val padW = w * paddingFactor
        val padH = h * paddingFactor
        val innerW = w - (padW * 2)
        val innerH = h - (padH * 2)

        val scale = minOf(innerW / lonRange, innerH / latRange).toFloat()
        
        val actualW = (lonRange * scale).toFloat()
        val actualH = (latRange * scale).toFloat()
        val offsetX = x + padW + (innerW - actualW) / 2
        val offsetY = y + padH + (innerH - actualH) / 2

        val paint = Paint().apply {
            color = COLOR_LIME
            strokeWidth = 12f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
            setShadowLayer(15f, 0f, 0f, COLOR_LIME)
        }

        val path = Path()
        points.forEachIndexed { index, pt ->
            val px = offsetX + (pt.longitude - minLon).toFloat() * scale
            val py = offsetY + actualH - (pt.latitude - minLat).toFloat() * scale
            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        canvas.drawPath(path, paint)
        paint.clearShadowLayer()
        
        // Draw feature markers
        val turnPaint = Paint().apply { color = COLOR_CYAN; style = Paint.Style.FILL; isAntiAlias = true }
        val harshPaint = Paint().apply { color = COLOR_RED; style = Paint.Style.FILL; isAntiAlias = true }
        
        points.forEach { pt ->
            val px = offsetX + (pt.longitude - minLon).toFloat() * scale
            val py = offsetY + actualH - (pt.latitude - minLat).toFloat() * scale
            if (pt.isHarshEvent) {
                canvas.drawCircle(px, py, 16f, harshPaint)
            } else if (pt.isTurn) {
                canvas.drawCircle(px, py, 10f, turnPaint)
            }
        }

        // Start/End Markers
        val markerPaint = Paint().apply { style = Paint.Style.FILL; isAntiAlias = true }
        val start = points.first()
        val end = points.last()
        
        markerPaint.color = COLOR_CYAN
        canvas.drawCircle(offsetX + (start.longitude - minLon).toFloat() * scale, 
                          offsetY + actualH - (start.latitude - minLat).toFloat() * scale, 22f, markerPaint)
        
        markerPaint.style = Paint.Style.FILL
        markerPaint.color = COLOR_LIME
        canvas.drawCircle(offsetX + (end.longitude - minLon).toFloat() * scale, 
                          offsetY + actualH - (end.latitude - minLat).toFloat() * scale, 26f, markerPaint)
    }

    private fun drawHeatmapPath(
        canvas: Canvas,
        points: List<TripPointEntity>,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        paddingFactor: Float = 0f
    ) {
        if (points.size < 2) return

        val lats = points.map { it.latitude }
        val lons = points.map { it.longitude }
        val minLat = lats.min(); val maxLat = lats.max()
        val minLon = lons.min(); val maxLon = lons.max()

        val latRange = (maxLat - minLat).coerceAtLeast(0.00001)
        val lonRange = (maxLon - minLon).coerceAtLeast(0.00001)
        
        val padW = w * paddingFactor
        val padH = h * paddingFactor
        val innerW = w - (padW * 2)
        val innerH = h - (padH * 2)

        val scale = minOf(innerW / lonRange, innerH / latRange).toFloat()
        
        val actualW = (lonRange * scale).toFloat()
        val actualH = (latRange * scale).toFloat()
        val offsetX = x + padW + (innerW - actualW) / 2
        val offsetY = y + padH + (innerH - actualH) / 2

        val maxSpeed = points.maxOf { it.speed }.coerceAtLeast(1f)

        val paint = Paint().apply {
            strokeWidth = 14f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }

        for (i in 0 until points.size - 1) {
            val p1 = points[i]
            val p2 = points[i + 1]
            val avgSpeed = (p1.speed + p2.speed) / 2f
            val ratio = avgSpeed / maxSpeed
            paint.color = interpolateColor(ratio)

            val x1 = offsetX + (p1.longitude - minLon).toFloat() * scale
            val y1 = offsetY + actualH - (p1.latitude - minLat).toFloat() * scale
            val x2 = offsetX + (p2.longitude - minLon).toFloat() * scale
            val y2 = offsetY + actualH - (p2.latitude - minLat).toFloat() * scale
            
            canvas.drawLine(x1, y1, x2, y2, paint)
        }
    }

    private fun interpolateColor(ratio: Float): Int {
        val colors = intArrayOf(Color.BLUE, Color.CYAN, Color.GREEN, Color.YELLOW, Color.RED)
        val idx = (ratio * (colors.size - 1)).toInt().coerceIn(0, colors.size - 2)
        val localRatio = (ratio * (colors.size - 1)) - idx
        
        val start = colors[idx]
        val end = colors[idx + 1]
        
        return Color.rgb(
            (Color.red(start) + (Color.red(end) - Color.red(start)) * localRatio).toInt(),
            (Color.green(start) + (Color.green(end) - Color.green(start)) * localRatio).toInt(),
            (Color.blue(start) + (Color.blue(end) - Color.blue(start)) * localRatio).toInt()
        )
    }

    private fun drawSelectiveStats(
        canvas: Canvas, 
        trip: TripEntity, 
        points: List<TripPointEntity>,
        x: Int, 
        y: Int, 
        unitSystem: String, 
        options: ExportOptions
    ) {
        val labelPaint = Paint().apply { color = COLOR_GREY; textSize = 34f; isAntiAlias = true; isFakeBoldText = true }
        val valPaint = Paint().apply { color = Color.WHITE; textSize = 54f; isFakeBoldText = true; isAntiAlias = true }
        val cyanPaint = Paint().apply { color = COLOR_CYAN; textSize = 54f; isFakeBoldText = true; isAntiAlias = true }

        val isMetric = unitSystem == "metric"
        val statsToDraw = mutableListOf<Pair<String, String>>()
        
        if (options.includeDistance) {
            val dist = if (isMetric) trip.totalDistance / 1000f else trip.totalDistance * 0.000621371f
            statsToDraw.add(context.getString(R.string.label_distance) to "${distanceFormatter.format(dist)} ${if (isMetric) "km" else "mi"}")
        }
        if (options.includeMaxSpeed) {
            val speed = if (isMetric) trip.maxSpeed * 3.6f else trip.maxSpeed * 2.23694f
            statsToDraw.add(context.getString(R.string.label_max_speed) to "${speedFormatter.format(speed)} ${if (isMetric) "km/h" else "mph"}")
        }
        if (options.includeAvgSpeed) {
            val speed = if (isMetric) trip.avgSpeed * 3.6f else trip.avgSpeed * 2.23694f
            statsToDraw.add(context.getString(R.string.avg_speed_label) to "${speedFormatter.format(speed)} ${if (isMetric) "km/h" else "mph"}")
        }
        if (options.includeDuration) {
            val hours = trip.durationMillis / 3600000; val mins = (trip.durationMillis % 3600000) / 60000; val secs = (trip.durationMillis % 60000) / 1000
            statsToDraw.add(context.getString(R.string.label_duration) to String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, mins, secs))
        }
        if (options.includeGForce) {
            statsToDraw.add(context.getString(R.string.label_max_gforce) to "${gForceFormatter.format(trip.maxGForce)} G")
        }
        if (options.includeTurns) {
            statsToDraw.add(context.getString(R.string.label_total_turns) to "${trip.turnCount}")
        }
        if (options.includeHarshEvents) {
            statsToDraw.add(context.getString(R.string.label_harsh_events) to "${trip.harshEvents}")
        }
        if (options.includeElevation) {
            statsToDraw.add(context.getString(R.string.label_peak_alt) to "${trip.maxElevation.toInt()} m")
        }
        if (options.includeAccuracy) {
            val avgAcc = if (points.isNotEmpty()) points.map { it.accuracy }.average() else 0.0
            statsToDraw.add(context.getString(R.string.label_avg_accuracy) to "${avgAcc.toInt()} m")
        }

        statsToDraw.forEachIndexed { index, pair ->
            val col = index % 3
            val row = index / 3
            val px = x + (col * 350)
            val py = y + (row * 160)
            
            canvas.drawText(pair.first, px.toFloat(), py.toFloat(), labelPaint)
            val paint = if (pair.first == context.getString(R.string.label_distance) || pair.first == context.getString(R.string.label_max_gforce) || pair.first == context.getString(R.string.avg_speed_label)) cyanPaint else valPaint
            canvas.drawText(pair.second, px.toFloat(), (py + 70).toFloat(), paint)
        }
    }

    fun createWeeklyWrapped(stats: WeeklyStats, unitSystem: String): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        
        canvas.drawColor(Color.BLACK)
        
        val limePaint = Paint().apply { color = COLOR_LIME; textSize = 80f; isFakeBoldText = true; isAntiAlias = true }
        val whitePaint = Paint().apply { color = Color.WHITE; textSize = 60f; isAntiAlias = true }
        val cyanPaint = Paint().apply { color = COLOR_CYAN; textSize = 120f; isFakeBoldText = true; isAntiAlias = true }
        val greyPaint = Paint().apply { color = COLOR_GREY; textSize = 40f; isAntiAlias = true }
        
        canvas.drawText(context.getString(R.string.export_weekly), 100f, 200f, greyPaint)
        canvas.drawText(context.getString(R.string.export_wrapped), 100f, 300f, limePaint)
        
        val isMetric = unitSystem == "metric"
        
        // Trips
        canvas.drawText(context.getString(R.string.export_you_went_on), 100f, 500f, whitePaint)
        canvas.drawText(context.getString(R.string.weekly_trips_format, stats.tripCount), 100f, 650f, cyanPaint)
        
        // Fast Speed
        val maxSpeed = if (isMetric) stats.maxSpeed * 3.6f else stats.maxSpeed * 2.23694f
        canvas.drawText(context.getString(R.string.export_your_fastest_was), 100f, 850f, whitePaint)
        canvas.drawText("${speedFormatter.format(maxSpeed)} ${if (isMetric) "KM/H" else "MPH"}", 100f, 1000f, cyanPaint)
        
        // Avg Speed
        val avgSpeed = if (isMetric) stats.avgSpeed * 3.6f else stats.avgSpeed * 2.23694f
        canvas.drawText(context.getString(R.string.export_averaging), 100f, 1200f, whitePaint)
        canvas.drawText("${speedFormatter.format(avgSpeed)} ${if (isMetric) "KM/H" else "MPH"}", 100f, 1350f, cyanPaint)
        
        // Top Road
        if (stats.topRoad != null) {
            canvas.drawText(context.getString(R.string.export_your_favorite_road), 100f, 1550f, whitePaint)
            canvas.drawText(stats.topRoad.uppercase(), 100f, 1700f, limePaint.apply { textSize = 50f })
        }
        
        return bitmap
    }
}
