package com.aura.kidtrack.feature.tracking

import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.repository.DriverTripRepository

/** Hosts [TripLocationPublisher] where the OS allows background GPS. */
interface TripServiceLauncher {
    fun start(trip: ActiveTrip)
    fun stop()
}

class DriverTripController(
    private val repo: DriverTripRepository,
    private val launcher: TripServiceLauncher,
    private val publisher: TripLocationPublisher,
) {
    val publishStatus = publisher.status

    /** After an app restart the trip may still be ACTIVE on the server; resume GPS without a new trip. */
    fun resume(trip: ActiveTrip) = launcher.start(trip)

    /** Server validates driver/vehicle/route and opens the RTDB gate before any GPS is sent. */
    suspend fun startTrip(): Result<ActiveTrip> = repo.startTrip().onSuccess { launcher.start(it) }

    /** Stop GPS first so no write races the gate closing. */
    suspend fun endTrip(trip: ActiveTrip): Result<Unit> {
        launcher.stop()
        publisher.reset()
        return repo.endTrip(trip.tripId)
    }
}
