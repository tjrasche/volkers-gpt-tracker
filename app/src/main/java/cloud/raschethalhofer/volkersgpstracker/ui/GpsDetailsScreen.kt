package cloud.raschethalhofer.volkersgpstracker.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cloud.raschethalhofer.volkersgpstracker.R
import cloud.raschethalhofer.volkersgpstracker.data.Constellation
import cloud.raschethalhofer.volkersgpstracker.data.GnssSnapshot
import cloud.raschethalhofer.volkersgpstracker.data.SatelliteInfo
import cloud.raschethalhofer.volkersgpstracker.tracking.GnssStatusObserver
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val FILTERABLE_CONSTELLATIONS = listOf(
    Constellation.GPS,
    Constellation.GLONASS,
    Constellation.GALILEO,
    Constellation.BEIDOU,
    Constellation.QZSS,
    Constellation.IRNSS,
    Constellation.SBAS,
)

@Composable
fun GpsDetailsScreen() {
    val context = LocalContext.current
    val permissions = rememberPermissionState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* lifecycle ON_RESUME observer refreshes state */ }

    if (!permissions.fineLocation) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.permission_fine_required))
                    Button(onClick = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                    }) {
                        Text(stringResource(R.string.permission_fine_grant))
                    }
                }
            }
        }
        return
    }

    val snapshotFlow = remember(context) { GnssStatusObserver.observe(context) }
    val rawSnapshot by snapshotFlow.collectAsStateWithLifecycle(initialValue = GnssSnapshot.Empty)

    val excludedConstellations = remember { mutableStateMapOf<Constellation, Boolean>() }
    val snapshot = remember(rawSnapshot, excludedConstellations.toMap()) {
        rawSnapshot.copy(
            satellites = rawSnapshot.satellites.filter { excludedConstellations[it.constellation] != true },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { StatsHeader(snapshot) }
        item {
            ConstellationFilterChips(
                excluded = excludedConstellations,
                onToggle = { c ->
                    excludedConstellations[c] = excludedConstellations[c] != true
                },
            )
        }
        item { SkyViewCard(snapshot) }

        if (snapshot.satellites.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.gps_details_searching),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            val grouped = snapshot.satellites
                .groupBy { it.constellation }
                .toSortedMap(compareBy { it.ordinal })
            for ((constellation, sats) in grouped) {
                item {
                    ConstellationHeader(
                        constellation = constellation,
                        sats = sats,
                    )
                }
                items(sats.sortedByDescending { it.cn0DbHz }, key = { it.constellation.name + "-" + it.svid }) { sat ->
                    SatelliteRow(sat)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConstellationFilterChips(
    excluded: Map<Constellation, Boolean>,
    onToggle: (Constellation) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.gps_details_filter),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FILTERABLE_CONSTELLATIONS.forEach { c ->
                    val isSelected = excluded[c] != true
                    FilterChip(
                        selected = isSelected,
                        onClick = { onToggle(c) },
                        label = { Text(c.displayName) },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(c.color),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.color.copy(alpha = 0.18f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsHeader(snapshot: GnssSnapshot) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.gps_details_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatBlock(stringResource(R.string.gps_details_visible), snapshot.visibleCount.toString())
                StatBlock(stringResource(R.string.gps_details_in_fix), snapshot.usedCount.toString())
                StatBlock(
                    label = stringResource(R.string.gps_details_best),
                    value = snapshot.bestCn0?.let { "%.0f".format(it) } ?: "—",
                    unit = stringResource(R.string.gps_details_cn0_unit),
                )
                StatBlock(
                    label = stringResource(R.string.gps_details_mean),
                    value = snapshot.meanCn0?.let { "%.0f".format(it) } ?: "—",
                    unit = stringResource(R.string.gps_details_cn0_unit),
                )
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String, unit: String? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            if (unit != null) {
                Spacer(Modifier.width(2.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(bottom = 4.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SkyViewCard(snapshot: GnssSnapshot) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
    val fixRingColor = MaterialTheme.colorScheme.onPrimaryContainer
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        color = labelColor,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
    val n = stringResource(R.string.gps_details_sky_compass_n)
    val e = stringResource(R.string.gps_details_sky_compass_e)
    val s = stringResource(R.string.gps_details_sky_compass_s)
    val w = stringResource(R.string.gps_details_sky_compass_w)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.gps_details_sky_view), style = MaterialTheme.typography.titleSmall)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = min(size.width, size.height) / 2f * 0.92f

                // Filled disc.
                drawCircle(color = ringColor, radius = radius, center = center)

                // Concentric elevation rings: 0° / 30° / 60°.
                for (frac in listOf(1f, 2f / 3f, 1f / 3f)) {
                    drawCircle(
                        color = gridColor,
                        radius = radius * frac,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                // Crosshair.
                drawLine(
                    color = gridColor,
                    start = Offset(center.x, center.y - radius),
                    end = Offset(center.x, center.y + radius),
                    strokeWidth = 0.5.dp.toPx(),
                )
                drawLine(
                    color = gridColor,
                    start = Offset(center.x - radius, center.y),
                    end = Offset(center.x + radius, center.y),
                    strokeWidth = 0.5.dp.toPx(),
                )

                // Compass labels.
                fun drawLabel(text: String, pos: Offset) {
                    val laid = measurer.measure(text, labelStyle)
                    drawText(
                        textLayoutResult = laid,
                        topLeft = Offset(
                            pos.x - laid.size.width / 2f,
                            pos.y - laid.size.height / 2f,
                        ),
                    )
                }
                val labelInset = 10.dp.toPx()
                drawLabel(n, Offset(center.x, center.y - radius - labelInset))
                drawLabel(s, Offset(center.x, center.y + radius + labelInset))
                drawLabel(e, Offset(center.x + radius + labelInset, center.y))
                drawLabel(w, Offset(center.x - radius - labelInset, center.y))

                // Satellites.
                for (sat in snapshot.satellites) {
                    val elev = sat.elevationDeg.coerceIn(0f, 90f)
                    val r = radius * (1f - elev / 90f)
                    val theta = Math.toRadians((sat.azimuthDeg - 90f).toDouble())
                    val pos = Offset(
                        center.x + (r * cos(theta)).toFloat(),
                        center.y + (r * sin(theta)).toFloat(),
                    )
                    val signalT = ((sat.cn0DbHz - 15f) / 30f).coerceIn(0f, 1f)
                    val dotR = (3.dp.toPx()) + signalT * (5.dp.toPx())
                    val baseColor = sat.constellation.color
                    val color = if (sat.usedInFix) baseColor else baseColor.copy(alpha = 0.35f)
                    drawCircle(color = color, radius = dotR, center = pos)
                    if (sat.usedInFix) {
                        drawCircle(
                            color = fixRingColor,
                            radius = dotR + 1.5.dp.toPx(),
                            center = pos,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConstellationHeader(constellation: Constellation, sats: List<SatelliteInfo>) {
    val inFix = sats.count { it.usedInFix }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(constellation.color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(constellation.color),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(constellation.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(constellation.country, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = stringResource(R.string.gps_details_count_in_fix, inFix, sats.size),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun SatelliteRow(sat: SatelliteInfo) {
    var expanded by remember(sat.constellation, sat.svid) { mutableStateOf(false) }
    val signalT = ((sat.cn0DbHz - 15f) / 30f).coerceIn(0f, 1f)
    val signalColor = when {
        signalT > 0.66f -> Color(0xFF2E7D32)
        signalT > 0.33f -> Color(0xFFF9A825)
        else -> Color(0xFFC62828)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { expanded = !expanded }
            .padding(vertical = 4.dp, horizontal = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(sat.constellation.color),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = sat.svid.toString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("%.0f".format(sat.cn0DbHz), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.gps_details_cn0_unit), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (sat.usedInFix) Pill(stringResource(R.string.gps_details_pill_fix), MaterialTheme.colorScheme.primary)
                    if (sat.hasEphemeris) Pill(stringResource(R.string.gps_details_pill_eph), MaterialTheme.colorScheme.tertiary)
                    if (sat.band != "—") Pill(sat.band, MaterialTheme.colorScheme.secondary)
                }
                Spacer(Modifier.size(4.dp))
                LinearProgressIndicator(
                    progress = { signalT },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                    color = signalColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = ProgressIndicatorDefaults.LinearStrokeCap,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.gps_details_elev, sat.elevationDeg.toInt()), style = MaterialTheme.typography.labelSmall)
                Text(stringResource(R.string.gps_details_az, sat.azimuthDeg.toInt()), style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "▾",
                modifier = Modifier.rotate(if (expanded) 180f else 0f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        AnimatedVisibility(visible = expanded) {
            SatelliteDetails(sat)
        }
    }
}

@Composable
private fun SatelliteDetails(sat: SatelliteInfo) {
    val yes = stringResource(R.string.gps_details_yes)
    val no = stringResource(R.string.gps_details_no)
    val dash = stringResource(R.string.gps_details_dash)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 44.dp, top = 10.dp, end = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        DetailRow(
            stringResource(R.string.gps_details_detail_constellation),
            "${sat.constellation.displayName} (${sat.constellation.country})",
        )
        DetailRow(stringResource(R.string.gps_details_detail_svid), sat.svid.toString())
        DetailRow(
            stringResource(R.string.gps_details_detail_cn0),
            "%.1f %s".format(sat.cn0DbHz, stringResource(R.string.gps_details_cn0_unit)),
        )
        DetailRow(
            stringResource(R.string.gps_details_detail_elevation),
            "%.0f°".format(sat.elevationDeg),
        )
        DetailRow(
            stringResource(R.string.gps_details_detail_azimuth),
            "%.0f°".format(sat.azimuthDeg),
        )
        DetailRow(stringResource(R.string.gps_details_detail_used_in_fix), if (sat.usedInFix) yes else no)
        DetailRow(stringResource(R.string.gps_details_detail_ephemeris), if (sat.hasEphemeris) yes else no)
        DetailRow(stringResource(R.string.gps_details_detail_almanac), if (sat.hasAlmanac) yes else no)
        DetailRow(
            stringResource(R.string.gps_details_detail_frequency),
            sat.carrierFreqHz?.let { hz ->
                "%.3f MHz (%s)".format(hz / 1_000_000f, sat.band)
            } ?: dash,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}
