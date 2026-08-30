package cloud.raschethalhofer.volkersgpstracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "gps_point",
    indices = [Index("timestampMs")],
)
data class GpsPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val accuracyMeters: Float?,
    val speedMps: Float?,
    val bearingDeg: Float?,
)
