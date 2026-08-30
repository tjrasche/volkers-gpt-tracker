package cloud.raschethalhofer.volkersgpstracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsPointDao {
    @Insert
    suspend fun insert(point: GpsPoint): Long

    @Query("SELECT * FROM gps_point WHERE timestampMs BETWEEN :fromMs AND :toMs ORDER BY timestampMs ASC")
    suspend fun range(fromMs: Long, toMs: Long): List<GpsPoint>

    @Query("SELECT COUNT(*) FROM gps_point")
    fun countFlow(): Flow<Int>

    @Query("SELECT MIN(timestampMs) FROM gps_point")
    suspend fun earliestTimestamp(): Long?

    @Query("SELECT MAX(timestampMs) FROM gps_point")
    suspend fun latestTimestamp(): Long?
}
