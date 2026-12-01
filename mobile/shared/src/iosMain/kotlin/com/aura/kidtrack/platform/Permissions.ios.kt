package com.aura.kidtrack.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** iOS shows its prompt when CoreLocationSource.start() runs; only a hard DENIED blocks the trip here. */
@Composable
actual fun rememberTripPermissionRequester(): TripPermissionRequester = remember {
    TripPermissionRequester { onResult ->
        onResult(IosPlatformBridges.locationSource?.authorization() != "DENIED")
    }
}
