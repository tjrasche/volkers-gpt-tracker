package cloud.raschethalhofer.volkersgpstracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.trackerDataStore by preferencesDataStore(name = "tracker_prefs")

class TrackerRepository private constructor(appContext: Context) {

    private val dataStore = appContext.trackerDataStore
    val dao: GpsPointDao = AppDatabase.get(appContext).gpsPointDao()

    val intervalMs: Flow<Long> = dataStore.data.map { it[KEY_INTERVAL_MS] ?: DEFAULT_INTERVAL_MS }
    val isTracking: Flow<Boolean> = dataStore.data.map { it[KEY_IS_TRACKING] ?: false }
    val lastStartMs: Flow<Long?> = dataStore.data.map { it[KEY_LAST_START_MS] }

    suspend fun setIntervalMs(value: Long) {
        dataStore.edit { it[KEY_INTERVAL_MS] = value }
    }

    suspend fun setTracking(value: Boolean) {
        dataStore.edit { it[KEY_IS_TRACKING] = value }
    }

    suspend fun setLastStartMs(value: Long) {
        dataStore.edit { it[KEY_LAST_START_MS] = value }
    }

    companion object {
        const val DEFAULT_INTERVAL_MS: Long = 60_000L
        private val KEY_INTERVAL_MS = longPreferencesKey("interval_ms")
        private val KEY_IS_TRACKING = booleanPreferencesKey("is_tracking")
        private val KEY_LAST_START_MS = longPreferencesKey("last_start_ms")

        @Volatile private var instance: TrackerRepository? = null

        fun get(context: Context): TrackerRepository =
            instance ?: synchronized(this) {
                instance ?: TrackerRepository(context.applicationContext).also { instance = it }
            }
    }
}
