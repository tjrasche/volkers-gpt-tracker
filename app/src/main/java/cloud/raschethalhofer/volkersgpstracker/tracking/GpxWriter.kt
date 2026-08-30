package cloud.raschethalhofer.volkersgpstracker.tracking

import cloud.raschethalhofer.volkersgpstracker.data.GpsPoint
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.time.Instant
import java.time.format.DateTimeFormatter

object GpxWriter {

    private const val NS_GPX = "http://www.topografix.com/GPX/1/1"
    private const val NS_GPXTPX = "http://www.garmin.com/xmlschemas/TrackPointExtension/v1"

    fun writeGpx(out: OutputStream, points: List<GpsPoint>, trackName: String) {
        OutputStreamWriter(out, Charsets.UTF_8).use { w ->
            w.write("""<?xml version="1.0" encoding="UTF-8"?>""")
            w.write("\n")
            w.write(
                """<gpx version="1.1" creator="Volkers GPS Tracker" xmlns="$NS_GPX" xmlns:gpxtpx="$NS_GPXTPX">"""
            )
            w.write("\n  <trk>\n    <name>")
            w.write(escape(trackName))
            w.write("</name>\n    <trkseg>\n")
            for (p in points) writeTrackpoint(w, p)
            w.write("    </trkseg>\n  </trk>\n</gpx>\n")
        }
    }

    private fun writeTrackpoint(w: OutputStreamWriter, p: GpsPoint) {
        w.write("      <trkpt lat=\"")
        w.write(formatCoord(p.latitude))
        w.write("\" lon=\"")
        w.write(formatCoord(p.longitude))
        w.write("\">\n")
        if (p.altitude != null) {
            w.write("        <ele>")
            w.write(formatNumber(p.altitude))
            w.write("</ele>\n")
        }
        w.write("        <time>")
        w.write(DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(p.timestampMs)))
        w.write("</time>\n")
        if (p.accuracyMeters != null) {
            w.write("        <hdop>")
            w.write(formatNumber(p.accuracyMeters.toDouble()))
            w.write("</hdop>\n")
        }
        if (p.speedMps != null || p.bearingDeg != null) {
            w.write("        <extensions>\n          <gpxtpx:TrackPointExtension>\n")
            if (p.speedMps != null) {
                w.write("            <gpxtpx:speed>")
                w.write(formatNumber(p.speedMps.toDouble()))
                w.write("</gpxtpx:speed>\n")
            }
            if (p.bearingDeg != null) {
                w.write("            <gpxtpx:course>")
                w.write(formatNumber(p.bearingDeg.toDouble()))
                w.write("</gpxtpx:course>\n")
            }
            w.write("          </gpxtpx:TrackPointExtension>\n        </extensions>\n")
        }
        w.write("      </trkpt>\n")
    }

    private fun formatCoord(v: Double): String = "%.7f".format(java.util.Locale.US, v)

    private fun formatNumber(v: Double): String = "%.3f".format(java.util.Locale.US, v)

    private fun escape(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
