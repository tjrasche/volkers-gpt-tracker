package cloud.raschethalhofer.volkersgpstracker.ui

import android.Manifest
import android.location.Location
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cloud.raschethalhofer.volkersgpstracker.R
import cloud.raschethalhofer.volkersgpstracker.data.TrackerRepository
import cloud.raschethalhofer.volkersgpstracker.tracking.LocationObserver
import cloud.raschethalhofer.volkersgpstracker.tracking.TrackingService
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class IntervalUnit { SECONDS, MINUTES, HOURS }

private fun IntervalUnit.toMillis(value: Long): Long = when (this) {
    IntervalUnit.SECONDS -> value * 1000
    IntervalUnit.MINUTES -> value * 60_000
    IntervalUnit.HOURS -> value * 3_600_000
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
@Composable
fun TrackerScreen(onExportClicked: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { TrackerRepository.get(context) }
    val scope = rememberCoroutineScope()

    val isTracking by repo.isTracking.collectAsStateWithLifecycle(initialValue = false)
    val pointCount by repo.dao.countFlow().collectAsStateWithLifecycle(initialValue = 0)
    val storedIntervalMs by repo.intervalMs.collectAsStateWithLifecycle(initialValue = TrackerRepository.DEFAULT_INTERVAL_MS)

    val presets = remember {
        listOf(
            R.string.interval_preset_1m to 60_000L,
            R.string.interval_preset_5m to 300_000L,
            R.string.interval_preset_15m to 900_000L,
        )
    }

    var customValue by remember { mutableStateOf("") }
    var customUnit by remember { mutableStateOf(IntervalUnit.MINUTES) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    val selectedPresetMs: Long? = presets.firstOrNull { it.second == storedIntervalMs }?.second
    val customMs: Long? = customValue.toLongOrNull()?.takeIf { it > 0 }?.let { customUnit.toMillis(it) }
    val effectiveIntervalMs: Long? = when {
        customMs != null -> customMs
        selectedPresetMs != null -> selectedPresetMs
        else -> storedIntervalMs.takeIf { it > 0 }
    }

    val permissions = rememberPermissionState()

    val locationFlow = remember(context) { LocationObserver.observe(context) }
    val liveLocation: Location? = if (permissions.fineLocation) {
        locationFlow.collectAsStateWithLifecycle(initialValue = null).value
    } else null

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* lifecycle ON_RESUME observer refreshes state */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isTracking) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = if (isTracking) stringResource(R.string.status_tracking, pointCount)
                    else stringResource(R.string.status_stopped),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        CurrentPositionCard(
            location = liveLocation,
            hasPermission = permissions.fineLocation,
        )

        Text(stringResource(R.string.interval_label), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (labelRes, ms) ->
                FilterChip(
                    selected = customValue.isEmpty() && storedIntervalMs == ms,
                    onClick = {
                        customValue = ""
                        scope.launch { repo.setIntervalMs(ms) }
                    },
                    label = { Text(stringResource(labelRes)) },
                    enabled = !isTracking,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = customValue,
                onValueChange = { input -> customValue = input.filter { it.isDigit() }.take(6) },
                label = { Text(stringResource(R.string.interval_custom_label)) },
                singleLine = true,
                enabled = !isTracking,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            ExposedDropdownMenuBox(
                expanded = unitMenuExpanded,
                onExpandedChange = { if (!isTracking) unitMenuExpanded = it },
                modifier = Modifier.weight(1f),
            ) {
                OutlinedTextField(
                    value = unitLabel(customUnit),
                    onValueChange = {},
                    readOnly = true,
                    enabled = !isTracking,
                    label = { Text(stringResource(R.string.unit_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitMenuExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = unitMenuExpanded,
                    onDismissRequest = { unitMenuExpanded = false },
                ) {
                    IntervalUnit.values().forEach { unit ->
                        DropdownMenuItem(
                            text = { Text(unitLabel(unit)) },
                            onClick = {
                                customUnit = unit
                                unitMenuExpanded = false
                            },
                        )
                    }
                }
            }
        }

        PermissionBanner(
            permissions = permissions,
            onRequestForeground = {
                val toAsk = buildList {
                    if (!permissions.fineLocation) add(Manifest.permission.ACCESS_FINE_LOCATION)
                    if (!permissions.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (toAsk.isNotEmpty()) permissionLauncher.launch(toAsk.toTypedArray())
            },
            onOpenAppSettings = { openAppSettings(context) },
        )

        Spacer(Modifier.height(8.dp))

        val canStart = !isTracking &&
            permissions.fineLocation &&
            permissions.backgroundLocation &&
            permissions.notifications &&
            effectiveIntervalMs != null

        Button(
            onClick = {
                if (isTracking) {
                    scope.launch { repo.setTracking(false) }
                    TrackingService.stop(context)
                } else {
                    val ms = effectiveIntervalMs ?: return@Button
                    scope.launch { repo.setIntervalMs(ms) }
                    TrackingService.start(context, ms)
                }
            },
            enabled = isTracking || canStart,
            colors = if (isTracking) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else ButtonDefaults.buttonColors(),
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
        ) {
            Text(
                text = if (isTracking) stringResource(R.string.stop) else stringResource(R.string.start),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = onExportClicked) {
                Text(stringResource(R.string.export_gpx))
            }
        }
    }
}

@Composable
private fun unitLabel(unit: IntervalUnit): String = when (unit) {
    IntervalUnit.SECONDS -> stringResource(R.string.unit_seconds)
    IntervalUnit.MINUTES -> stringResource(R.string.unit_minutes)
    IntervalUnit.HOURS -> stringResource(R.string.unit_hours)
}

@Composable
private fun PermissionBanner(
    permissions: PermissionState,
    onRequestForeground: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val needsForeground = !permissions.fineLocation ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.notifications)
    val needsBackground = permissions.fineLocation && !permissions.backgroundLocation

    if (needsForeground) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = if (!permissions.fineLocation) stringResource(R.string.permission_fine_required)
                    else stringResource(R.string.permission_notifications_required),
                )
                Spacer(Modifier.size(8.dp))
                Button(onClick = onRequestForeground) {
                    Text(
                        text = if (!permissions.fineLocation) stringResource(R.string.permission_fine_grant)
                        else stringResource(R.string.permission_notifications_grant),
                    )
                }
            }
        }
    } else if (needsBackground) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.permission_background_required))
                Spacer(Modifier.size(8.dp))
                Button(onClick = onOpenAppSettings) {
                    Text(stringResource(R.string.permission_background_grant))
                }
            }
        }
    }
}

@Composable
private fun CurrentPositionCard(location: Location?, hasPermission: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.position_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                LiveIndicator(active = location != null && hasPermission)
            }

            when {
                !hasPermission -> Text(
                    text = stringResource(R.string.position_no_permission),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                location == null -> Text(
                    text = stringResource(R.string.position_waiting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> PositionGrid(location)
            }
        }
    }
}

@Composable
private fun PositionGrid(loc: Location) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PositionTile(
            label = stringResource(R.string.position_latitude),
            value = formatLatitude(loc.latitude),
            modifier = Modifier.weight(1f),
        )
        PositionTile(
            label = stringResource(R.string.position_longitude),
            value = formatLongitude(loc.longitude),
            modifier = Modifier.weight(1f),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PositionTile(
            label = stringResource(R.string.position_altitude),
            value = if (loc.hasAltitude()) "%.1f m".format(loc.altitude) else "—",
            modifier = Modifier.weight(1f),
        )
        PositionTile(
            label = stringResource(R.string.position_accuracy),
            value = if (loc.hasAccuracy()) "± %.0f m".format(loc.accuracy) else "—",
            modifier = Modifier.weight(1f),
            valueColor = accuracyColor(if (loc.hasAccuracy()) loc.accuracy else null),
        )
    }
}

@Composable
private fun PositionTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LiveIndicator(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "live-pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "live-pulse-alpha",
    )
    val staticAlpha by animateFloatAsState(if (active) 1f else 0.3f, label = "live-alpha")
    val dotColor = if (active) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline
    val labelColor = if (active) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (active) pulseAlpha else staticAlpha)),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.position_live),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = labelColor.copy(alpha = if (active) 1f else staticAlpha),
        )
    }
}

private fun formatLatitude(lat: Double): String =
    "%.6f° %s".format(abs(lat), if (lat >= 0) "N" else "S")

private fun formatLongitude(lon: Double): String =
    "%.6f° %s".format(abs(lon), if (lon >= 0) "E" else "W")

private fun accuracyColor(accuracy: Float?): Color? = when {
    accuracy == null -> null
    accuracy <= 8f -> Color(0xFF2E7D32)
    accuracy <= 20f -> Color(0xFFF9A825)
    else -> Color(0xFFC62828)
}

