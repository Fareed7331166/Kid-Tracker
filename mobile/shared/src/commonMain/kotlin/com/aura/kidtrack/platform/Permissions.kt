package com.aura.kidtrack.platform

import androidx.compose.runtime.Composable

/** Asks for what the driver needs before a trip: precise location (+ notifications on Android 13+). */
fun interface TripPermissionRequester {
    fun request(onResult: (granted: Boolean) -> Unit)
}

@Composable
expect fun rememberTripPermissionRequester(): TripPermissionRequester
