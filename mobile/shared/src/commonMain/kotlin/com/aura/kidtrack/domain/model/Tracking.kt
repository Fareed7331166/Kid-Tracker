package com.aura.kidtrack.domain.model

data class GeoPoint(val latitude: Double, val longitude: Double)

/** Current vehicle position from RTDB liveLocations/{schoolId}/{vehicleId}. speed is km/h, heading degrees [0,360). */
data class LiveLocation(
    val driverId: String,
    val tripId: String,
    val point: GeoPoint,
    val speedKmh: Double?,
    val headingDeg: Double?,
    val updatedAtMillis: Long,   // server time
    val isOnline: Boolean,
)

/** A raw GPS fix from the platform (Fused Location on Android, CoreLocation on iOS). */
data class LocationFix(
    val point: GeoPoint,
    val speedKmh: Double?,
    val headingDeg: Double?,
    val accuracyMeters: Double?,
    val deviceTimeMillis: Long,
)

data class ActiveTrip(
    val tripId: String,
    val schoolId: String,
    val vehicleId: String,
    val routeId: String,
    val driverId: String,
)

data class MapStop(val id: String, val name: String, val point: GeoPoint, val highlighted: Boolean)

/** How much to trust the vehicle position the user is looking at. */
enum class Freshness { LIVE, DELAYED, STALE, OFFLINE }
