package com.example.parkingmap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parkingmap.model.ParkingZone
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ClemsonCenter = LatLng(34.6798, -82.8354)

@Composable
fun ParkingMapRoute(viewModel: ParkingMapViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ParkingMapScreen(
        state = state,
        onSelectCategory = viewModel::setCategory,
        onRefresh = viewModel::refreshNow,
    )
}

@Composable
fun ParkingMapScreen(
    state: ParkingMapUiState,
    onSelectCategory: (String?) -> Unit,
    onRefresh: () -> Unit,
) {
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(ClemsonCenter, 14.4f)
    }
    var hasCenteredToData by remember { mutableStateOf(false) }

    LaunchedEffect(state.zones.size) {
        if (!hasCenteredToData && state.zones.isNotEmpty()) {
            hasCenteredToData = true
            cameraState.animate(CameraUpdateFactory.newLatLngZoom(ClemsonCenter, 14.4f), 500)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false),
        ) {
            state.zones.forEach { zone ->
                Marker(
                    state = MarkerState(position = LatLng(zone.lat, zone.lng)),
                    title = zone.marker_name ?: zone.zone_name,
                    snippet = "${zone.category} • Vacant ${zone.vacant}/${zone.total}",
                    icon = BitmapDescriptorFactory.defaultMarker(zone.statusHue()),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .safeDrawingPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                tonalElevation = 4.dp,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Clemson Parking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (state.isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.padding(start = 8.dp), strokeWidth = 2.dp)
                        }
                    }
                    Text(
                        text = buildMetaLine(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.errorMessage != null) {
                        Text(state.errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        label = "All",
                        selected = state.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                    )
                }
                items(state.allCategories) { category ->
                    FilterChip(
                        label = category,
                        selected = state.selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                    )
                }
            }
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        FloatingActionButton(
            onClick = {
                onRefresh()
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Text("Refresh")
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        colors = if (selected) {
            AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            AssistChipDefaults.assistChipColors()
        },
    )
}

private fun buildMetaLine(state: ParkingMapUiState): String {
    val updated = state.lastUpdatedEpochMs?.let { formatTime(it) } ?: "--"
    val visible = state.zones.size
    return "Visible lots: $visible  •  Updated: $updated"
}

private fun formatTime(epochMs: Long): String {
    return SimpleDateFormat("h:mm:ss a", Locale.US).format(Date(epochMs))
}

private fun ParkingZone.statusHue(): Float = when (status) {
    "full" -> BitmapDescriptorFactory.HUE_RED
    "low" -> BitmapDescriptorFactory.HUE_ORANGE
    else -> BitmapDescriptorFactory.HUE_GREEN
}
