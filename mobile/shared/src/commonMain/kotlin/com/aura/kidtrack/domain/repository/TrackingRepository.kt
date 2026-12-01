package com.aura.kidtrack.domain.repository

import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.LiveLocation
import com.aura.kidtrack.domain.model.LocationFix
import kotlinx.coroutines.flow.Flow

data class StudentStop(val studentId: String, val routeId: String?, val stopName: String?, val stopPoint: GeoPoint?)

interface TrackingRepository {
    /** Parent: active trips this parent is in the audience of (trips.audienceParentIds). */
    fun activeTripsForParent(schoolId: String, parentUid: String): Flow<List<ActiveTrip>>
    fun studentStop(studentId: String): Flow<StudentStop?>
    /** Null when there is no position (trip not started, gate closed, or no permission). */
    fun liveLocation(schoolId: String, vehicleId: String): Flow<LiveLocation?>
    /** RTDB .info/serverTimeOffset in ms. */
    fun serverTimeOffsetMs(): Flow<Long>
    fun isConnected(): Flow<Boolean>
}

interface DriverTripRepository {
    suspend fun startTrip(): Result<ActiveTrip>
    suspend fun endTrip(tripId: String): Result<Unit>
    /** Writes the full liveLocations node with server timestamp; also arms onDisconnect(isOnline=false). */
    suspend fun publish(trip: ActiveTrip, fix: LocationFix): Result<Unit>
}
