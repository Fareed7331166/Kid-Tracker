package com.aura.kidtrack.feature.tracking

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.aura.kidtrack.platform.IosPlatformBridges
import kotlinx.cinterop.ExperimentalForeignApi

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun TripMap(model: TripMapModel, onUserGesture: () -> Unit, modifier: Modifier) {
    val factory = IosPlatformBridges.mapFactory
    if (factory == null) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Map not configured") }
        return
    }
    val gesture by rememberUpdatedState(onUserGesture)
    UIKitView(
        factory = { factory.createMapView { gesture() } },
        modifier = modifier,
        update = { view -> factory.update(view, model) },
    )
}
