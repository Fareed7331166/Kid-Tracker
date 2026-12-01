package com.aura.kidtrack.feature.tracking

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aura.kidtrack.domain.model.Freshness
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.MapStop

/**
 * Platform-neutral description of what the map must show. Every platform renders exactly this:
 * 1. vehicle marker at [vehicle], rotated by [headingDeg], drawn faded when STALE/OFFLINE
 * 2. stop markers; the highlighted one is the child's stop
 * 3. [routePath] polyline when provided (staff/driver only; parents get none for privacy)
 * 4. camera follows the vehicle while [followVehicle]; any user pan/zoom calls onUserGesture
 * 5. nothing vehicle-related when [vehicle] is null
 */
data class TripMapModel(
    val vehicle: GeoPoint?,
    val headingDeg: Double?,
    val freshness: Freshness?,
    val stops: List<MapStop> = emptyList(),
    val routePath: List<GeoPoint> = emptyList(),
    val followVehicle: Boolean = true,
) {
    /** Faded vehicle marker = position can't be trusted. */
    val isFaded: Boolean get() = freshness == Freshness.STALE || freshness == Freshness.OFFLINE
}

const val FOLLOW_ZOOM = 15f

/** Android: maps-compose. iOS: GMSMapView from Swift via [com.aura.kidtrack.platform.NativeMapFactory]. */
@Composable
expect fun TripMap(model: TripMapModel, onUserGesture: () -> Unit, modifier: Modifier = Modifier)
