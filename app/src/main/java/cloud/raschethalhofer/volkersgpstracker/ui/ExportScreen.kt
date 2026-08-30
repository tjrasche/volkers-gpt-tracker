package cloud.raschethalhofer.volkersgpstracker.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cloud.raschethalhofer.volkersgpstracker.R
import cloud.raschethalhofer.volkersgpstracker.data.TrackerRepository
import cloud.raschethalhofer.volkersgpstracker.tracking.GpxWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { TrackerRepository.get(context) }

    val now = remember { LocalDateTime.now() }
    var from by remember { mutableStateOf(now.minusDays(1)) }
    var to by remember { mutableStateOf(now) }

    val lastStartMs by repo.lastStartMs.collectAsStateWithLifecycle(initialValue = null)

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/gpx+xml"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fromMs = from.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val toMs = to.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scope.launch {
            try {
                val points = withContext(Dispatchers.IO) { repo.dao.range(fromMs, toMs) }
                if (points.isEmpty()) {
                    Toast.makeText(context, context.getString(R.string.export_empty), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        GpxWriter.writeGpx(out, points, "VolkersGPSTracker ${fileSlug(from)}-${fileSlug(to)}")
                    } ?: throw IllegalStateException("openOutputStream returned null")
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.export_success, points.size),
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    context.getString(R.string.export_failed, e.message ?: e.javaClass.simpleName),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.export_title), style = MaterialTheme.typography.headlineSmall)

        DateTimeRow(
            label = stringResource(R.string.export_from),
            value = from,
            onChange = { from = it },
        )
        DateTimeRow(
            label = stringResource(R.string.export_to),
            value = to,
            onChange = { to = it },
        )

        OutlinedButton(
            onClick = {
                val ms = lastStartMs ?: return@OutlinedButton
                from = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())
                to = LocalDateTime.now()
            },
            enabled = lastStartMs != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.export_since_last_start)) }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                val suggested = "track_${fileSlug(from)}_${fileSlug(to)}.gpx"
                launcher.launch(suggested)
            },
            enabled = from.isBefore(to),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) { Text(stringResource(R.string.export_button)) }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.export_back)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimeRow(
    label: String,
    value: LocalDateTime,
    onChange: (LocalDateTime) -> Unit,
) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }

    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showDate = true }, modifier = Modifier.weight(1f)) {
                Text(value.format(DATE_FMT))
            }
            OutlinedButton(onClick = { showTime = true }, modifier = Modifier.weight(1f)) {
                Text(value.format(TIME_FMT))
            }
        }
    }

    if (showDate) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = value.toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = dateState.selectedDateMillis
                    if (millis != null) {
                        val newDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onChange(value.with(newDate))
                    }
                    showDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = dateState) }
    }

    if (showTime) {
        val timeState = rememberTimePickerState(
            initialHour = value.hour,
            initialMinute = value.minute,
            is24Hour = true,
        )
        Dialog(onDismissRequest = { showTime = false }) {
            androidx.compose.material3.Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(16.dp)) {
                    TimePicker(state = timeState)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.cancel)) }
                        TextButton(onClick = {
                            onChange(value.withHour(timeState.hour).withMinute(timeState.minute))
                            showTime = false
                        }) { Text(stringResource(R.string.ok)) }
                    }
                }
            }
        }
    }

}

private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val SLUG_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

private fun fileSlug(d: LocalDateTime): String = d.format(SLUG_FMT)
