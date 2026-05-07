package com.websmithing.gpstracker.util

import com.websmithing.gpstracker.data.local.TripEntity
import com.websmithing.gpstracker.data.local.TripPointEntity
import java.text.SimpleDateFormat
import java.util.*

object DataExporter {

    private val isoDateFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun generateGPX(trip: TripEntity, points: List<TripPointEntity>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"ThrottleLog\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        sb.append("  <metadata>\n")
        sb.append("    <name>${trip.name ?: "Trip"}</name>\n")
        sb.append("    <time>${isoDateFormatter.format(Date(trip.startTime))}</time>\n")
        sb.append("  </metadata>\n")
        sb.append("  <trk>\n")
        sb.append("    <trkseg>\n")
        
        points.forEach { pt ->
            sb.append("      <trkpt lat=\"${pt.latitude}\" lon=\"${pt.longitude}\">\n")
            sb.append("        <ele>${pt.elevation}</ele>\n")
            sb.append("        <time>${isoDateFormatter.format(Date(pt.timestamp))}</time>\n")
            sb.append("        <extensions>\n")
            sb.append("          <speed>${pt.speed}</speed>\n")
            sb.append("          <gforce>${pt.gForce}</gforce>\n")
            sb.append("        </extensions>\n")
            sb.append("      </trkpt>\n")
        }
        
        sb.append("    </trkseg>\n")
        sb.append("  </trk>\n")
        sb.append("</gpx>")
        return sb.toString()
    }

    fun generateCSV(points: List<TripPointEntity>): String {
        val sb = StringBuilder()
        sb.append("Timestamp,Latitude,Longitude,Speed(m/s),G-Force,Elevation(m),Accuracy(m),IsTurn,IsHarsh\n")
        
        points.forEach { pt ->
            sb.append("${pt.timestamp},")
            sb.append("${pt.latitude},")
            sb.append("${pt.longitude},")
            sb.append("${pt.speed},")
            sb.append("${pt.gForce},")
            sb.append("${pt.elevation},")
            sb.append("${pt.accuracy},")
            sb.append("${pt.isTurn},")
            sb.append("${pt.isHarshEvent}\n")
        }
        return sb.toString()
    }
}
