package com.aura.kidtrack.data.repository

import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.LiveLocation
import com.aura.kidtrack.domain.model.LocationFix
import com.aura.kidtrack.domain.repository.DriverTripRepository
import com.aura.kidtrack.domain.repository.StudentStop
import com.aura.kidtrack.domain.repository.TrackingRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.database.FirebaseDatabase
import dev.gitlive.firebase.database.ServerValue
import dev.gitlive.firebase.database.database
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.functions.FirebaseFunctions
import dev.gitlive.firebase.functions.functions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

// NOTE: written against the GitLive Firebase Kotlin SDK 2.x API (where{} builder, ServerValue in
// @Serializable classes). Pin the version in libs.versions.toml and re-check these call sites.

@Serializable
private data class TripDto(
    val schoolId: String = "", val vehicleId: String = "", val routeId: String = "", val driverId: String = "",
)

@Serializable
private data class StudentStopDto(
    val routeId: String? = null, val stopName: String? = null,
    val stopLatitude: Double? = null, val stopLongitude: Double? = null,
)

@Serializable
private data class LiveLocationReadDto(
    val driverId: String = "", val tripId: String = "",
    val latitude: Double = 0.0, val longitude: Double = 0.0,
    val speed: Double? = null, val heading: Double? = null,
    val updatedAt: Double = 0.0, val isOnline: Boolean = false,
)

@Serializable
private data class LiveLocationWriteDto(
    val driverId: String, val tripId: String,
    val latitude: Double, val longitude: Double,
    val speed: Double?, val heading: Double?,
    val updatedAt: ServerValue = ServerValue.TIMESTAMP, // rules require updatedAt == now
    val isOnline: Boolean = true,
)

@Serializable
private data class StartTripResult(
    val tripId: String, val schoolId: String, val vehicleId: String, val routeId: String, val driverId: String,
)

class FirebaseTrackingRepository(
    private val firestore: FirebaseFirestore = Firebase.firestore,
    private val database: FirebaseDatabase = Firebase.database,
) : TrackingRepository {

    override fun activeTripsForParent(schoolId: String, parentUid: String): Flow<List<ActiveTrip>> =
        firestore.collection("trips")
            .where { "schoolId" equalTo schoolId }
            .where { "audienceParentIds" contains parentUid }
            .where { "tripStatus" equalTo "ACTIVE" }
            .snapshots
            .map { qs ->
                qs.documents.map { d ->
                    val t = d.data<TripDto>()
                    ActiveTrip(d.id, t.schoolId, t.vehicleId, t.routeId, t.driverId)
                }
            }

    override fun studentStop(studentId: String): Flow<StudentStop?> =
        firestore.document("students/$studentId").snapshots.map { snap ->
            if (!snap.exists) return@map null
            val s = snap.data<StudentStopDto>()
            val point = if (s.stopLatitude != null && s.stopLongitude != null) GeoPoint(s.stopLatitude, s.stopLongitude) else null
            StudentStop(studentId, s.routeId, s.stopName, point)
        }

    override fun liveLocation(schoolId: String, vehicleId: String): Flow<LiveLocation?> =
        database.reference("liveLocations/$schoolId/$vehicleId").valueEvents
            .map { snap ->
                if (!snap.exists) null else snap.value<LiveLocationReadDto>().let {
                    LiveLocation(
                        driverId = it.driverId, tripId = it.tripId,
                        point = GeoPoint(it.latitude, it.longitude),
                        speedKmh = it.speed, headingDeg = it.heading,
                        updatedAtMillis = it.updatedAt.toLong(), isOnline = it.isOnline,
                    )
                }
            }
            // Gate closed → rules deny the listener. Treat as "no position", not a crash.
            .catch { emit(null) }

    override fun serverTimeOffsetMs(): Flow<Long> =
        database.reference(".info/serverTimeOffset").valueEvents.map { it.value<Double?>()?.toLong() ?: 0L }

    override fun isConnected(): Flow<Boolean> =
        database.reference(".info/connected").valueEvents.map { it.value<Boolean?>() ?: false }
}

class FirebaseDriverTripRepository(
    private val database: FirebaseDatabase = Firebase.database,
    private val functions: FirebaseFunctions = Firebase.functions("asia-south1"), // keep in sync with Functions region
) : DriverTripRepository {

    private var disconnectArmedFor: String? = null

    override suspend fun startTrip(): Result<ActiveTrip> = runCatching {
        val r = functions.httpsCallable("startTrip").invoke().data<StartTripResult>()
        ActiveTrip(r.tripId, r.schoolId, r.vehicleId, r.routeId, r.driverId)
    }

    override suspend fun endTrip(tripId: String): Result<Unit> = runCatching {
        functions.httpsCallable("endTrip").invoke(mapOf("tripId" to tripId))
        disconnectArmedFor = null
    }

    override suspend fun publish(trip: ActiveTrip, fix: LocationFix): Result<Unit> = runCatching {
        val ref = database.reference("liveLocations/${trip.schoolId}/${trip.vehicleId}")
        ref.setValue(
            LiveLocationWriteDto(
                driverId = trip.driverId, tripId = trip.tripId,
                latitude = fix.point.latitude, longitude = fix.point.longitude,
                speed = fix.speedKmh?.coerceIn(0.0, 200.0),
                heading = fix.headingDeg?.let { ((it % 360) + 360) % 360 },
            )
        )
        if (disconnectArmedFor != trip.tripId) {
            ref.child("isOnline").onDisconnect().setValue(false)
            disconnectArmedFor = trip.tripId
        }
    }
}
