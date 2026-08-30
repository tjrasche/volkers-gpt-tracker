package cloud.raschethalhofer.volkersgpstracker.tracking

import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import cloud.raschethalhofer.volkersgpstracker.data.Constellation
import cloud.raschethalhofer.volkersgpstracker.data.GnssSnapshot
import cloud.raschethalhofer.volkersgpstracker.data.SatelliteInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

object GnssStatusObserver {

    @SuppressLint("MissingPermission")
    fun observe(context: Context): Flow<GnssSnapshot> = callbackFlow {
        val lm = context.getSystemService<LocationManager>()
        if (lm == null) {
            trySend(GnssSnapshot.Empty)
            close()
            return@callbackFlow
        }

        val gnssCallback = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                trySend(status.toSnapshot())
            }

            override fun onStopped() {
                trySend(GnssSnapshot.Empty)
            }
        }

        val locationListener = LocationListener { _: Location -> /* wake the chip only */ }

        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locationListener)
            lm.registerGnssStatusCallback(ContextCompat.getMainExecutor(context), gnssCallback)
        } catch (_: SecurityException) {
            trySend(GnssSnapshot.Empty)
        } catch (_: IllegalArgumentException) {
            trySend(GnssSnapshot.Empty)
        }

        awaitClose {
            try {
                lm.unregisterGnssStatusCallback(gnssCallback)
            } catch (_: Exception) { /* ignore */ }
            try {
                lm.removeUpdates(locationListener)
            } catch (_: Exception) { /* ignore */ }
        }
    }

    private fun GnssStatus.toSnapshot(): GnssSnapshot {
        val list = ArrayList<SatelliteInfo>(satelliteCount)
        for (i in 0 until satelliteCount) {
            list += SatelliteInfo(
                constellation = Constellation.fromGnss(getConstellationType(i)),
                svid = getSvid(i),
                cn0DbHz = getCn0DbHz(i),
                elevationDeg = getElevationDegrees(i),
                azimuthDeg = getAzimuthDegrees(i),
                usedInFix = usedInFix(i),
                hasEphemeris = hasEphemerisData(i),
                hasAlmanac = hasAlmanacData(i),
                carrierFreqHz = if (hasCarrierFrequencyHz(i)) getCarrierFrequencyHz(i) else null,
            )
        }
        return GnssSnapshot(list, System.currentTimeMillis())
    }
}
