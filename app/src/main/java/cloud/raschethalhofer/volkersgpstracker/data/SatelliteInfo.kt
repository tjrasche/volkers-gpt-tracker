package cloud.raschethalhofer.volkersgpstracker.data

data class SatelliteInfo(
    val constellation: Constellation,
    val svid: Int,
    val cn0DbHz: Float,
    val elevationDeg: Float,
    val azimuthDeg: Float,
    val usedInFix: Boolean,
    val hasEphemeris: Boolean,
    val hasAlmanac: Boolean,
    val carrierFreqHz: Float?,
) {
    val band: String
        get() = carrierFreqHz?.let { freqHz ->
            val mhz = freqHz / 1_000_000f
            when {
                mhz in 1570f..1580f -> "L1"
                mhz in 1220f..1235f -> "L2"
                mhz in 1170f..1185f -> "L5"
                mhz in 1199f..1215f -> "G2"
                else -> "%.0f MHz".format(mhz)
            }
        } ?: "—"
}

data class GnssSnapshot(
    val satellites: List<SatelliteInfo>,
    val timestampMs: Long,
) {
    val visibleCount: Int get() = satellites.size
    val usedCount: Int get() = satellites.count { it.usedInFix }
    val bestCn0: Float? get() = satellites.maxOfOrNull { it.cn0DbHz }.takeIf { satellites.isNotEmpty() }
    val meanCn0: Float? get() = if (satellites.isEmpty()) null else satellites.map { it.cn0DbHz }.average().toFloat()

    companion object {
        val Empty = GnssSnapshot(emptyList(), 0L)
    }
}
