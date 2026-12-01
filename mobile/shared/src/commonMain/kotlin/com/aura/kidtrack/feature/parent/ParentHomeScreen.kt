package com.aura.kidtrack.feature.parent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aura.kidtrack.domain.model.AuthSession
import com.aura.kidtrack.domain.repository.AttendanceType
import com.aura.kidtrack.domain.repository.ChildSummary
import com.aura.kidtrack.domain.repository.ParentRepository
import com.aura.kidtrack.feature.tracking.ParentTrackingController
import com.aura.kidtrack.feature.tracking.ParentTrackingScreen
import com.aura.kidtrack.feature.tracking.ParentTrackingState
import org.koin.compose.koinInject

@Composable
fun ParentHomeScreen(session: AuthSession, onSignOut: () -> Unit) {
    val repo = koinInject<ParentRepository>()
    val schoolId = session.schoolId ?: return
    val children by remember(session.uid) { repo.children(session.uid) }.collectAsState(null)
    var selected by remember { mutableStateOf<ChildSummary?>(null) }

    selected?.let { child ->
        ChildTracking(session, schoolId, child, onBack = { selected = null })
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Your children", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onSignOut) { Text("Sign out") }
            }
        }
        when {
            children == null -> item { Text("Loading…") }
            children!!.isEmpty() -> item {
                Text("No children are linked to this account yet. The school links children after checking guardian details.")
            }
            else -> items(children!!, key = { it.id }) { child ->
                val latest by remember(child.id) { repo.latestEvent(schoolId, child.id) }.collectAsState(null)
                Card(Modifier.fillMaxWidth().clickable { selected = child }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(child.name, style = MaterialTheme.typography.titleMedium)
                        Text(listOf(child.className, child.section).filter { it.isNotBlank() }.joinToString(" "))
                        Text(
                            when (latest?.type) {
                                AttendanceType.PICKED_UP -> "Latest: picked up by the bus"
                                AttendanceType.DROPPED_OFF -> "Latest: dropped off"
                                null -> "No bus activity yet"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        FilledTonalButton(onClick = { selected = child }) { Text("Track bus") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildTracking(session: AuthSession, schoolId: String, child: ChildSummary, onBack: () -> Unit) {
    val controller = koinInject<ParentTrackingController>()
    val state by remember(child.id) { controller.state(schoolId, session.uid, child.id) }
        .collectAsState(ParentTrackingState.Loading)
    Box(Modifier.fillMaxSize()) {
        ParentTrackingScreen(state)
        FilledTonalButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) {
            Text("← ${child.name}")
        }
    }
}
