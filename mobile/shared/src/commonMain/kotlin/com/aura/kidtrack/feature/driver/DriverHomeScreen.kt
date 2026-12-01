package com.aura.kidtrack.feature.driver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aura.kidtrack.core.theme.DelayAmber
import com.aura.kidtrack.core.theme.SafeGreen
import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.model.AuthSession
import com.aura.kidtrack.domain.repository.AttendanceType
import com.aura.kidtrack.domain.repository.DriverRepository
import com.aura.kidtrack.domain.repository.RouteStudent
import com.aura.kidtrack.feature.tracking.DriverTripController
import com.aura.kidtrack.feature.tracking.PublishStatus
import com.aura.kidtrack.platform.rememberTripPermissionRequester
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun DriverHomeScreen(session: AuthSession, onSignOut: () -> Unit) {
    val repo = koinInject<DriverRepository>()
    val trips = koinInject<DriverTripController>()
    val schoolId = session.schoolId ?: return
    val scope = rememberCoroutineScope()
    val askPermission = rememberTripPermissionRequester()

    val assignment by remember(session.uid) { repo.assignment(session.uid) }.collectAsState(null)
    val trip by remember(session.uid) { repo.activeTrip(schoolId, session.uid) }.collectAsState(null)
    val publish by trips.publishStatus.collectAsState()
    val routeId = trip?.routeId ?: assignment?.routeId
    val students by remember(routeId) { routeId?.let { repo.routeStudents(schoolId, it) } ?: flowOf(emptyList()) }.collectAsState(emptyList())
    val attendance by remember(trip?.tripId) {
        trip?.let { repo.tripAttendance(schoolId, it.tripId, session.uid) } ?: flowOf(emptyList())
    }.collectAsState(emptyList())

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }

    fun startTrip() {
        error = null
        askPermission.request { granted ->
            if (!granted) { error = "Location permission is needed to start a trip."; return@request }
            busy = true
            scope.launch {
                trips.startTrip().onFailure { error = it.message ?: "Couldn't start the trip." }
                busy = false
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Hi, ${assignment?.driverName ?: "driver"}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onSignOut, enabled = trip == null) { Text("Sign out") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val a = assignment
                    when {
                        a == null -> Text("Loading your assignment…")
                        !a.isActive -> Text("Your driver account is inactive. Contact your transport manager.")
                        a.vehicleId == null || a.routeId == null -> Text("No bus or route assigned yet. Ask your transport manager.")
                        else -> {
                            Text("Bus ${a.vehicleLabel ?: a.vehicleId}", style = MaterialTheme.typography.titleMedium)
                            Text("Route: ${a.routeName ?: a.routeId}")
                        }
                    }
                }
            }
        }
        item {
            TripCard(
                trip = trip,
                canStart = assignment?.let { it.isActive && it.vehicleId != null && it.routeId != null } == true,
                publish = publish,
                busy = busy,
                onStart = ::startTrip,
                onResume = { trip?.let { t -> askPermission.request { ok -> if (ok) trips.resume(t) } } },
                onEnd = { confirmEnd = true },
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
        }
        if (students.isNotEmpty()) {
            item { Text("Students on this route", style = MaterialTheme.typography.titleMedium) }
            items(students, key = { it.id }) { s ->
                val picked = attendance.any { it.studentId == s.id && it.type == AttendanceType.PICKED_UP }
                val dropped = attendance.any { it.studentId == s.id && it.type == AttendanceType.DROPPED_OFF }
                StudentRow(s, picked, dropped, tripActive = trip != null) { type ->
                    val t = trip ?: return@StudentRow
                    scope.launch {
                        repo.recordAttendance(t.tripId, s.id, type).onFailure { error = it.message ?: "Couldn't save. Try again." }
                    }
                }
            }
        }
        item { androidx.compose.foundation.layout.Spacer(Modifier.height(24.dp)) }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End this trip?") },
            text = { Text("Location sharing stops and parents see the trip as finished.") },
            confirmButton = {
                Button(onClick = {
                    confirmEnd = false
                    val t = trip ?: return@Button
                    busy = true
                    scope.launch {
                        trips.endTrip(t).onFailure { error = it.message ?: "Couldn't end the trip." }
                        busy = false
                    }
                }) { Text("End trip") }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep driving") } },
        )
    }
}

@Composable
private fun TripCard(
    trip: ActiveTrip?, canStart: Boolean, publish: PublishStatus, busy: Boolean,
    onStart: () -> Unit, onResume: () -> Unit, onEnd: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (trip == null) {
                Text("No trip in progress", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = onStart, enabled = canStart && !busy,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                ) { Text(if (busy) "Starting…" else "Start trip", style = MaterialTheme.typography.titleMedium) }
            } else {
                val (label, color) = when (publish) {
                    is PublishStatus.Sharing -> "Sharing location" to SafeGreen
                    PublishStatus.WaitingForSignal -> "Waiting for GPS signal…" to DelayAmber
                    PublishStatus.Offline -> "No internet — location paused" to DelayAmber
                    is PublishStatus.Stopped -> "Location stopped: ${publish.reason}" to MaterialTheme.colorScheme.error
                    PublishStatus.Idle -> "Trip active, location not shared" to DelayAmber
                }
                Text("Trip in progress", style = MaterialTheme.typography.titleMedium)
                Text(label, color = color)
                if (publish is PublishStatus.Idle || publish is PublishStatus.Stopped) {
                    FilledTonalButton(onClick = onResume, modifier = Modifier.fillMaxWidth()) { Text("Resume sharing location") }
                }
                OutlinedButton(onClick = onEnd, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(if (busy) "Ending…" else "End trip")
                }
            }
        }
    }
}

@Composable
private fun StudentRow(s: RouteStudent, picked: Boolean, dropped: Boolean, tripActive: Boolean, onMark: (AttendanceType) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.name, style = MaterialTheme.typography.titleSmall)
            Text(listOfNotNull(s.className.ifBlank { null }, s.stopName).joinToString(", "), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onMark(AttendanceType.PICKED_UP) }, enabled = tripActive && !picked, modifier = Modifier.weight(1f)) {
                    Text(if (picked) "Picked up ✓" else "Picked up")
                }
                FilledTonalButton(onClick = { onMark(AttendanceType.DROPPED_OFF) }, enabled = tripActive && picked && !dropped, modifier = Modifier.weight(1f)) {
                    Text(if (dropped) "Dropped off ✓" else "Dropped off")
                }
            }
        }
    }
}
