package com.aura.kidtrack.feature.tracking

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aura.kidtrack.domain.model.Freshness

private val TrustBlue = Color(0xFF1769AA)
private val Amber = Color(0xFFB7791F)
private val SafeGreen = Color(0xFF2E7D4F)
private val Muted = Color(0xFF6B7280)

/** Shared UI around the platform map — identical on Android and iOS. */
@Composable
fun ParentTrackingScreen(state: ParentTrackingState, modifier: Modifier = Modifier) {
    var follow by remember { mutableStateOf(true) }
    Box(modifier.fillMaxSize()) {
        val live = state as? ParentTrackingState.Live
        TripMap(
            model = TripMapModel(
                vehicle = live?.location?.point,
                headingDeg = live?.location?.headingDeg,
                freshness = live?.freshness,
                stops = listOfNotNull(live?.childStop),
                followVehicle = follow,
            ),
            onUserGesture = { follow = false },
            modifier = Modifier.fillMaxSize(),
        )
        if (!follow && live != null) {
            SmallFloatingActionButton(
                onClick = { follow = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
            ) { Text("Center") }
        }
        Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(16.dp)) { StatusText(state) }
        }
    }
}

@Composable
private fun StatusText(state: ParentTrackingState) {
    when (state) {
        ParentTrackingState.Loading -> Text("Loading trip…")
        ParentTrackingState.NoActiveTrip -> Text("No trip right now. You'll get an alert when the bus starts.")
        ParentTrackingState.WaitingForBus -> Text("Trip started. Waiting for the bus location…")
        is ParentTrackingState.Live -> {
            val (label, color) = when (state.freshness) {
                Freshness.LIVE -> "Live" to SafeGreen
                Freshness.DELAYED -> "Updated ${state.ageSeconds}s ago" to Amber
                Freshness.STALE -> "Location not updating" to Amber
                Freshness.OFFLINE -> "Driver's phone is offline" to Muted
            }
            Text(label, color = color, style = MaterialTheme.typography.labelLarge)
            Text(
                state.etaMinutes?.let { "Arrives at ${state.childStop?.name ?: "your stop"} in about $it min" }
                    ?: "Arrival time unavailable",
                style = MaterialTheme.typography.titleMedium,
                color = TrustBlue,
            )
        }
    }
}
