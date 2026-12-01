package com.aura.kidtrack.domain.tracking

import com.aura.kidtrack.domain.model.LocationFix
import kotlinx.coroutines.flow.Flow

/** Platform GPS. Android: FusedLocationProviderClient. iOS: CLLocationManager (Swift, bridged). */
interface LocationTracker {
    val permissionState: Flow<LocationPermission>
    /** Cold flow: collecting starts updates, cancelling stops them. */
    fun fixes(intervalMs: Long): Flow<LocationFix>
}

enum class LocationPermission { GRANTED_ALWAYS, GRANTED_WHILE_IN_USE, DENIED, NOT_DETERMINED }
