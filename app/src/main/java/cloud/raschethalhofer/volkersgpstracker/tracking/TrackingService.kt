package cloud.raschethalhofer.volkersgpstracker.tracking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import cloud.raschethalhofer.volkersgpstracker.MainActivity
import cloud.raschethalhofer.volkersgpstracker.R
import cloud.raschethalhofer.volkersgpstracker.data.GpsPoint
import cloud.raschethalhofer.volkersgpstracker.data.TrackerRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch

class TrackingService : LifecycleService() {

    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var repository: TrackerRepository
    private var callback: LocationCallback? = null
    private var currentIntervalMs: Long = TrackerRepository.DEFAULT_INTERVAL_MS

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        repository = TrackerRepository.get(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> {
                val intervalMs = intent.getLongExtra(EXTRA_INTERVAL_MS, TrackerRepository.DEFAULT_INTERVAL_MS)
                startTracking(intervalMs)
            }
            ACTION_STOP -> stopTracking()
        }
        return START_STICKY
    }

    private fun startTracking(intervalMs: Long) {
        currentIntervalMs = intervalMs
        startForeground(
            NOTIFICATION_ID,
            buildNotification(intervalMs),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
        )

        callback?.let { fusedClient.removeLocationUpdates(it) }
        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) persist(loc)
            }
        }
        callback = cb

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs)
            .setWaitForAccurateLocation(false)
            .build()
        try {
            fusedClient.requestLocationUpdates(request, cb, Looper.getMainLooper())
            lifecycleScope.launch {
                repository.setLastStartMs(System.currentTimeMillis())
                repository.setTracking(true)
            }
        } catch (e: SecurityException) {
            stopTracking()
        }
    }

    private fun persist(loc: Location) {
        val point = GpsPoint(
            timestampMs = if (loc.time > 0) loc.time else System.currentTimeMillis(),
            latitude = loc.latitude,
            longitude = loc.longitude,
            altitude = if (loc.hasAltitude()) loc.altitude else null,
            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
            speedMps = if (loc.hasSpeed()) loc.speed else null,
            bearingDeg = if (loc.hasBearing()) loc.bearing else null,
        )
        lifecycleScope.launch { repository.dao.insert(point) }
    }

    private fun stopTracking() {
        callback?.let { fusedClient.removeLocationUpdates(it) }
        callback = null
        lifecycleScope.launch { repository.setTracking(false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        callback?.let { fusedClient.removeLocationUpdates(it) }
        callback = null
        super.onDestroy()
    }

    private fun buildNotification(intervalMs: Long): Notification {
        val mgr = getSystemService(NotificationManager::class.java)
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.tracking_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = getString(R.string.tracking_channel_desc) },
            )
        }
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TrackingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.tracking_notif_title))
            .setContentText(getString(R.string.tracking_notif_text, formatInterval(intervalMs)))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_media_pause, getString(R.string.stop), stopIntent)
            .build()
    }

    private fun formatInterval(ms: Long): String {
        val totalSec = ms / 1000
        return when {
            totalSec % 3600 == 0L -> "${totalSec / 3600} h"
            totalSec % 60 == 0L -> "${totalSec / 60} min"
            else -> "$totalSec s"
        }
    }

    companion object {
        private const val CHANNEL_ID = "gps_tracking"
        private const val NOTIFICATION_ID = 4242
        const val ACTION_START = "cloud.raschethalhofer.volkersgpstracker.START"
        const val ACTION_STOP = "cloud.raschethalhofer.volkersgpstracker.STOP"
        const val EXTRA_INTERVAL_MS = "interval_ms"

        fun start(context: Context, intervalMs: Long) {
            val intent = Intent(context, TrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_INTERVAL_MS, intervalMs)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TrackingService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
