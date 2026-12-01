package com.aura.kidtrack.platform

import com.aura.kidtrack.feature.tracking.TripMapModel
import platform.UIKit.UIView

/**
 * Swift implements these with Google Maps iOS SDK and CoreLocation, and registers them at launch:
 *   IosPlatformBridges.shared.mapFactory = GoogleTripMapFactory()
 *   IosPlatformBridges.shared.locationSource = CoreLocationSource()
 * Keeps Kotlin free of cinterop to GoogleMaps.
 */
interface NativeMapFactory {
    fun createMapView(onUserGesture: () -> Unit): UIView
    fun update(view: UIView, model: TripMapModel)
}

/** Primitive params so Swift sees plain Double. Unknown speed/heading/accuracy = -1. */
interface NativeLocationListener {
    fun onFix(latitude: Double, longitude: Double, speedKmh: Double, headingDeg: Double, accuracyMeters: Double)
    fun onError(message: String)
}

interface NativeLocationSource {
    /** NOT_DETERMINED | DENIED | WHEN_IN_USE | ALWAYS */
    fun authorization(): String
    fun start(listener: NativeLocationListener)
    fun stop()
}

object IosPlatformBridges {
    var mapFactory: NativeMapFactory? = null
    var locationSource: NativeLocationSource? = null
}
