package com.aura.kidtrack.feature.tracking

import com.aura.kidtrack.domain.model.Freshness
import com.aura.kidtrack.domain.model.LiveLocation
import com.aura.kidtrack.domain.model.MapStop
import com.aura.kidtrack.domain.repository.TrackingRepository
import com.aura.kidtrack.domain.tracking.TrackingPolicy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import com.aura.kidtrack.platform.currentTimeMillis

sealed interface ParentTrackingState {
    data object Loading : ParentTrackingState
    data object NoActiveTrip : ParentTrackingState
    data object WaitingForBus : ParentTrackingState // trip active, no position yet
    data class Live(
        val location: LiveLocation,
        val freshness: Freshness,
        val ageSeconds: Long,
        val etaMinutes: Int?,
        val childStop: MapStop?,
    ) : ParentTrackingState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ParentTrackingController(
    private val repo: TrackingRepository,
    private val nowMillis: () -> Long = ::currentTimeMillis,
) {
    fun state(schoolId: String, parentUid: String, studentId: String): Flow<ParentTrackingState> =
        combine(repo.studentStop(studentId), repo.activeTripsForParent(schoolId, parentUid)) { stop, trips ->
            stop to trips.firstOrNull { it.routeId == stop?.routeId }
        }.flatMapLatest { (stop, trip) ->
            if (trip == null) return@flatMapLatest flowOf(ParentTrackingState.NoActiveTrip)
            val childStop = stop?.stopPoint?.let { MapStop(stop.studentId, stop.stopName ?: "Stop", it, highlighted = true) }
            combine(repo.liveLocation(trip.schoolId, trip.vehicleId), repo.serverTimeOffsetMs(), ticker()) { loc, offset, _ ->
                if (loc == null || loc.tripId != trip.tripId) return@combine ParentTrackingState.WaitingForBus
                val now = nowMillis() + offset
                val freshness = TrackingPolicy.freshness(loc, now)
                ParentTrackingState.Live(
                    location = loc,
                    freshness = freshness,
                    ageSeconds = ((now - loc.updatedAtMillis).coerceAtLeast(0)) / 1000,
                    etaMinutes = childStop?.let { TrackingPolicy.etaMinutes(loc, it.point, freshness) },
                    childStop = childStop,
                )
            }
        }

    /** Re-evaluates freshness when no new position arrives. */
    private fun ticker(periodMs: Long = 5_000) = flow { while (true) { emit(Unit); delay(periodMs) } }
}
