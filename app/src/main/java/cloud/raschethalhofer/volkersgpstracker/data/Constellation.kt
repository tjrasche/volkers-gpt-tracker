package cloud.raschethalhofer.volkersgpstracker.data

import android.location.GnssStatus
import androidx.compose.ui.graphics.Color

enum class Constellation(
    val displayName: String,
    val country: String,
    val color: Color,
) {
    GPS("GPS", "USA", Color(0xFF4A90E2)),
    GLONASS("GLONASS", "Russia", Color(0xFFE94B3C)),
    GALILEO("Galileo", "EU", Color(0xFFF5A623)),
    BEIDOU("BeiDou", "China", Color(0xFF7ED321)),
    QZSS("QZSS", "Japan", Color(0xFFBD10E0)),
    IRNSS("IRNSS", "India", Color(0xFF50E3C2)),
    SBAS("SBAS", "—", Color(0xFF9013FE)),
    UNKNOWN("Unknown", "—", Color(0xFF9E9E9E));

    companion object {
        fun fromGnss(constellationType: Int): Constellation = when (constellationType) {
            GnssStatus.CONSTELLATION_GPS -> GPS
            GnssStatus.CONSTELLATION_GLONASS -> GLONASS
            GnssStatus.CONSTELLATION_GALILEO -> GALILEO
            GnssStatus.CONSTELLATION_BEIDOU -> BEIDOU
            GnssStatus.CONSTELLATION_QZSS -> QZSS
            GnssStatus.CONSTELLATION_IRNSS -> IRNSS
            GnssStatus.CONSTELLATION_SBAS -> SBAS
            else -> UNKNOWN
        }
    }
}
