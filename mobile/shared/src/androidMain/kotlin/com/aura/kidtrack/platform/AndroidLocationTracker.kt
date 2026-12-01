package com.aura.kidtrack.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.LocationFix
import com.aura.kidtrack.domain.tracking.LocationPermission
import com.aura.kidtrack.domain.tracking.LocationTracker
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

class AndroidLocationTracker(private val context: Context) : LocationTracker {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    // While-in-use is enough: GPS runs in a foreground service started while the app is visible.
    override val permissionState: Flow<LocationPermission> = flowOf(
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) LocationPermission.GRANTED_WHILE_IN_USE else LocationPermission.DENIED
    )

    @SuppressLint("MissingPermission")
    override fun fixes(intervalMs: Long): Flow<LocationFix> = callbackFlow {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            close(SecurityException("Precise location permission not granted")); return@callbackFlow
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .setMinUpdateDistanceMeters(10f)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) { result.locations.forEach { trySend(it.toFix()) } }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { client.removeLocationUpdates(callback) }
    }

    private fun Location.toFix() = LocationFix(
        point = GeoPoint(latitude, longitude),
        speedKmh = if (hasSpeed()) speed * 3.6 else null,
        headingDeg = if (hasBearing()) bearing.toDouble() else null,
        accuracyMeters = if (hasAccuracy()) accuracy.toDouble() else null,
        deviceTimeMillis = System.currentTimeMillis(),
    )
}
