package cloud.raschethalhofer.volkersgpstracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import cloud.raschethalhofer.volkersgpstracker.ui.ExportScreen
import cloud.raschethalhofer.volkersgpstracker.ui.GpsDetailsScreen
import cloud.raschethalhofer.volkersgpstracker.ui.TrackerScreen
import cloud.raschethalhofer.volkersgpstracker.ui.theme.VolkersGPSTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VolkersGPSTrackerTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { innerPadding ->
                    AppNavHost(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

private enum class Route { Tracker, GpsDetails, Export }

@Composable
private fun AppNavHost(modifier: Modifier = Modifier) {
    var route by rememberSaveable { mutableStateOf(Route.Tracker) }
    Box(modifier) {
        when (route) {
            Route.Tracker, Route.GpsDetails -> TabsHost(
                current = route,
                onTabSelected = { route = it },
                onExportClicked = { route = Route.Export },
            )
            Route.Export -> ExportScreen(onBack = { route = Route.Tracker })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabsHost(
    current: Route,
    onTabSelected: (Route) -> Unit,
    onExportClicked: () -> Unit,
) {
    val tabs = listOf(Route.Tracker, Route.GpsDetails)
    val selectedIndex = tabs.indexOf(current).coerceAtLeast(0)
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedIndex) {
            Tab(
                selected = current == Route.Tracker,
                onClick = { onTabSelected(Route.Tracker) },
                text = { Text(stringResource(R.string.tab_tracker)) },
            )
            Tab(
                selected = current == Route.GpsDetails,
                onClick = { onTabSelected(Route.GpsDetails) },
                text = { Text(stringResource(R.string.tab_gps_details)) },
            )
        }
        when (current) {
            Route.Tracker -> TrackerScreen(onExportClicked = onExportClicked)
            Route.GpsDetails -> GpsDetailsScreen()
            else -> {}
        }
    }
}
