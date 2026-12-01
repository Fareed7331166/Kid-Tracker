package com.aura.kidtrack.domain.tracking

import com.aura.kidtrack.domain.model.Freshness
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.LiveLocation
import com.aura.kidtrack.domain.model.LocationFix
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Single source of tracking behaviour. The web portal has a line-for-line port in
 * web-admin/src/features/tracking/trackingPolicy.ts; both are tested against the same cases
 * (docs/TRACKING.md). Change both together.
 */
object TrackingPolicy {
    const val LIVE_MAX_AGE_MS = 30_000L
    const val DELAYED_MAX_AGE_MS = 120_000L

    const val MOVING_SPEED_KMH = 7.0
    const val MOVING_INTERVAL_MS = 7_000L
    const val STATIONARY_INTERVAL_MS = 25_000L
    const val MAX_ACCURACY_M = 100.0

    const val ETA_MIN_SPEED_KMH = 15.0
    const val ETA_ROAD_FACTOR = 1.3

    /** [serverNowMillis] = device clock + RTDB serverTimeOffset, so skewed phones don't misreport. */
    fun freshness(location: LiveLocation, serverNowMillis: Long): Freshness {
        if (!location.isOnline) return Freshness.OFFLINE
        val age = max(0L, serverNowMillis - location.updatedAtMillis)
        return when {
            age <= LIVE_MAX_AGE_MS -> Freshness.LIVE
            age <= DELAYED_MAX_AGE_MS -> Freshness.DELAYED
            else -> Freshness.STALE
        }
    }

    fun publishIntervalMs(speedKmh: Double?): Long =
        if ((speedKmh ?: 0.0) >= MOVING_SPEED_KMH) MOVING_INTERVAL_MS else STATIONARY_INTERVAL_MS

    /** Driver side: decide whether a new fix is worth a network write. */
    fun shouldPublish(lastPublishedDeviceMillis: Long?, fix: LocationFix): Boolean {
        val acc = fix.accuracyMeters
        if (acc != null && acc > MAX_ACCURACY_M) return false
        if (lastPublishedDeviceMillis == null) return true
        return fix.deviceTimeMillis - lastPublishedDeviceMillis >= publishIntervalMs(fix.speedKmh)
    }

    /** Rough straight-line ETA. Null when the position can't be trusted — never show a confident wrong ETA. */
    fun etaMinutes(location: LiveLocation, target: GeoPoint, freshness: Freshness): Int? {
        if (freshness == Freshness.STALE || freshness == Freshness.OFFLINE) return null
        val km = distanceKm(location.point, target) * ETA_ROAD_FACTOR
        val speed = max(location.speedKmh ?: 0.0, ETA_MIN_SPEED_KMH)
        return max(1, ceil(km / speed * 60.0).toInt())
    }

    fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371.0
        val dLat = (b.latitude - a.latitude).toRadians()
        val dLng = (b.longitude - a.longitude).toRadians()
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(a.latitude.toRadians()) * cos(b.latitude.toRadians()) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * atan2(sqrt(h), sqrt(1 - h))
    }

    private fun Double.toRadians() = this * kotlin.math.PI / 180.0
}
