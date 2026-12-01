package com.aura.kidtrack.platform

import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.LocationFix
import com.aura.kidtrack.domain.tracking.LocationPermission
import com.aura.kidtrack.domain.tracking.LocationTracker
import com.aura.kidtrack.feature.tracking.TripGateClosed
import com.aura.kidtrack.feature.tracking.TripLocationPublisher
import com.aura.kidtrack.feature.tracking.TripServiceLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

class IosLocationTracker : LocationTracker {
    private fun source() = IosPlatformBridges.locationSource
        ?: error("IosPlatformBridges.locationSource not registered in Swift")

    override val permissionState: Flow<LocationPermission> = flow {
        emit(
            when (source().authorization()) {
                "ALWAYS" -> LocationPermission.GRANTED_ALWAYS
                "WHEN_IN_USE" -> LocationPermission.GRANTED_WHILE_IN_USE
                "DENIED" -> LocationPermission.DENIED
                else -> LocationPermission.NOT_DETERMINED
            }
        )
    }

    /** CoreLocation has no interval; distanceFilter limits fixes and TrackingPolicy throttles writes. */
    override fun fixes(intervalMs: Long): Flow<LocationFix> = callbackFlow {
        val src = source()
        src.start(object : NativeLocationListener {
            override fun onFix(latitude: Double, longitude: Double, speedKmh: Double, headingDeg: Double, accuracyMeters: Double) {
                trySend(
                    LocationFix(
                        point = GeoPoint(latitude, longitude),
                        speedKmh = speedKmh.takeIf { it >= 0 },
                        headingDeg = headingDeg.takeIf { it >= 0 },
                        accuracyMeters = accuracyMeters.takeIf { it >= 0 },
                        deviceTimeMillis = currentTimeMillis(),
                    )
                )
            }
            override fun onError(message: String) { close(IllegalStateException(message)) }
        })
        awaitClose { src.stop() }
    }
}

/** iOS keeps running with UIBackgroundModes=location + allowsBackgroundLocationUpdates (blue status pill). */
class IosTripServiceLauncher(
    private val publisher: TripLocationPublisher,
    private val scope: CoroutineScope,
) : TripServiceLauncher {
    private var job: Job? = null
    override fun start(trip: ActiveTrip) {
        job?.cancel()
        job = scope.launch { try { publisher.run(trip) } catch (_: TripGateClosed) { } }
    }
    override fun stop() { job?.cancel(); job = null }
}
