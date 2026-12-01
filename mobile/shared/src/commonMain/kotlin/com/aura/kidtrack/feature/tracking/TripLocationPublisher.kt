package com.aura.kidtrack.feature.tracking

import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.repository.DriverTripRepository
import com.aura.kidtrack.domain.repository.TrackingRepository
import com.aura.kidtrack.domain.tracking.LocationTracker
import com.aura.kidtrack.domain.tracking.TrackingPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

sealed interface PublishStatus {
    data object Idle : PublishStatus
    data object WaitingForSignal : PublishStatus
    data class Sharing(val lastSentDeviceMillis: Long) : PublishStatus
    data object Offline : PublishStatus
    /** Trip gate closed (trip ended or reassigned) — stop the platform service. */
    data class Stopped(val reason: String) : PublishStatus
}

/**
 * Same loop on both phones; only the host differs
 * (Android: DriverLocationService foreground service, iOS: app scope with background location mode).
 * Offline fixes are dropped, not queued: a queued write would get a fresh server timestamp
 * on reconnect and show an old position as "live".
 */
class TripLocationPublisher(
    private val tracker: LocationTracker,
    private val trips: DriverTripRepository,
    private val tracking: TrackingRepository,
) {
    private val _status = MutableStateFlow<PublishStatus>(PublishStatus.Idle)
    val status: StateFlow<PublishStatus> = _status.asStateFlow()

    fun reset() { _status.value = PublishStatus.Idle }

    suspend fun run(trip: ActiveTrip) {
        _status.value = PublishStatus.WaitingForSignal
        try { collectAndPublish(trip) }
        catch (e: TripGateClosed) { throw e }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Throwable) { _status.value = PublishStatus.Stopped(e.message ?: "Location sharing stopped") }
    }

    private suspend fun collectAndPublish(trip: ActiveTrip) {
        var lastSent: Long? = null
        // Ask the OS for the faster rate; TrackingPolicy decides what is actually sent.
        combine(tracker.fixes(TrackingPolicy.MOVING_INTERVAL_MS), tracking.isConnected()) { fix, online -> fix to online }
            .collect { (fix, online) ->
                if (!online) { _status.value = PublishStatus.Offline; return@collect }
                if (!TrackingPolicy.shouldPublish(lastSent, fix)) return@collect
                trips.publish(trip, fix)
                    .onSuccess {
                        lastSent = fix.deviceTimeMillis
                        _status.value = PublishStatus.Sharing(fix.deviceTimeMillis)
                    }
                    .onFailure { e ->
                        if (e.isPermissionDenied()) {
                            _status.value = PublishStatus.Stopped("Trip is no longer active")
                            throw TripGateClosed()
                        }
                    }
            }
    }
}

class TripGateClosed : RuntimeException("Trip gate closed")

private fun Throwable.isPermissionDenied() =
    message?.contains("permission", ignoreCase = true) == true
