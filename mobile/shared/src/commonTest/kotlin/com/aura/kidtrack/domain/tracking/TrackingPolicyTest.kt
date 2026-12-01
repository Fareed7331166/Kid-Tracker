package com.aura.kidtrack.domain.tracking

import com.aura.kidtrack.domain.model.Freshness
import com.aura.kidtrack.domain.model.GeoPoint
import com.aura.kidtrack.domain.model.LiveLocation
import com.aura.kidtrack.domain.model.LocationFix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Same cases as web-admin/src/features/tracking/trackingPolicy.test.ts — keep in sync.
class TrackingPolicyTest {
    private fun loc(updatedAt: Long, online: Boolean = true, speed: Double? = 30.0) =
        LiveLocation("d1", "t1", GeoPoint(31.5204, 74.3587), speed, 90.0, updatedAt, online)

    private fun fix(t: Long, speed: Double? = 30.0, acc: Double? = 10.0) =
        LocationFix(GeoPoint(31.5, 74.3), speed, 0.0, acc, t)

    @Test fun freshnessBands() {
        assertEquals(Freshness.LIVE, TrackingPolicy.freshness(loc(100_000), 130_000))
        assertEquals(Freshness.DELAYED, TrackingPolicy.freshness(loc(100_000), 130_001))
        assertEquals(Freshness.DELAYED, TrackingPolicy.freshness(loc(100_000), 220_000))
        assertEquals(Freshness.STALE, TrackingPolicy.freshness(loc(100_000), 220_001))
        assertEquals(Freshness.OFFLINE, TrackingPolicy.freshness(loc(100_000, online = false), 100_000))
        assertEquals(Freshness.LIVE, TrackingPolicy.freshness(loc(100_000), 90_000)) // future timestamp clamps to 0
    }

    @Test fun publishThrottle() {
        assertTrue(TrackingPolicy.shouldPublish(null, fix(0)))
        assertFalse(TrackingPolicy.shouldPublish(0, fix(6_999)))
        assertTrue(TrackingPolicy.shouldPublish(0, fix(7_000)))
        assertFalse(TrackingPolicy.shouldPublish(0, fix(24_999, speed = 2.0)))
        assertTrue(TrackingPolicy.shouldPublish(0, fix(25_000, speed = null)))
        assertFalse(TrackingPolicy.shouldPublish(null, fix(0, acc = 150.0)))
    }

    @Test fun eta() {
        val target = GeoPoint(31.5497, 74.3436) // ~3.5 km from loc()
        assertEquals(10, TrackingPolicy.etaMinutes(loc(0, speed = 30.0), target, Freshness.LIVE))
        assertEquals(19, TrackingPolicy.etaMinutes(loc(0, speed = 0.0), target, Freshness.DELAYED))
        assertNull(TrackingPolicy.etaMinutes(loc(0), target, Freshness.STALE))
        assertEquals(1, TrackingPolicy.etaMinutes(loc(0), GeoPoint(31.5204, 74.3587), Freshness.LIVE))
    }
}
