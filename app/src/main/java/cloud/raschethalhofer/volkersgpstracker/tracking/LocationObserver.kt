package cloud.raschethalhofer.volkersgpstracker.tracking

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

object LocationObserver {

    @SuppressLint("MissingPermission")
    fun observe(context: Context): Flow<Location?> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            client.lastLocation.addOnSuccessListener { loc -> if (loc != null) trySend(loc) }
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            trySend(null)
        }

        awaitClose {
            try {
                client.removeLocationUpdates(callback)
            } catch (_: Exception) { /* ignore */ }
        }
    }
}
