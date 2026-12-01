package com.aura.kidtrack.feature.tracking

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.aura.kidtrack.domain.model.GeoPoint
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

private fun GeoPoint.toLatLng() = LatLng(latitude, longitude)

@Composable
actual fun TripMap(model: TripMapModel, onUserGesture: () -> Unit, modifier: Modifier) {
    val camera = rememberCameraPositionState()
    val gesture by rememberUpdatedState(onUserGesture)

    // 4. follow vehicle
    LaunchedEffect(model.vehicle, model.followVehicle) {
        val v = model.vehicle ?: return@LaunchedEffect
        if (model.followVehicle) camera.animate(CameraUpdateFactory.newLatLngZoom(v.toLatLng(), FOLLOW_ZOOM))
    }
    // 4. user pan/zoom stops following
    LaunchedEffect(camera.isMoving) {
        if (camera.isMoving && camera.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) gesture()
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = camera,
        uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false, mapToolbarEnabled = false),
    ) {
        // 3. route
        if (model.routePath.size >= 2) {
            Polyline(points = model.routePath.map { it.toLatLng() }, color = Color(0xFF1769AA), width = 10f)
        }
        // 2. stops
        model.stops.forEach { stop ->
            val state = remember(stop.id, stop.point) { MarkerState(stop.point.toLatLng()) }
            Marker(
                state = state,
                title = stop.name,
                icon = BitmapDescriptorFactory.defaultMarker(
                    if (stop.highlighted) BitmapDescriptorFactory.HUE_YELLOW else BitmapDescriptorFactory.HUE_AZURE
                ),
            )
        }
        // 1. vehicle
        model.vehicle?.let { v ->
            val state = remember { MarkerState(v.toLatLng()) }
            SideEffect { state.position = v.toLatLng() }
            Marker(
                state = state,
                title = "School bus",
                icon = remember { busIcon() },
                anchor = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
                flat = true,
                rotation = (model.headingDeg ?: 0.0).toFloat(),
                alpha = if (model.isFaded) 0.45f else 1f,
                zIndex = 10f,
            )
        }
    }
}

/** Same glyph as iOS (Swift) and web (SVG): yellow disc, blue arrow pointing to heading. */
private fun busIcon(sizePx: Int = 96): BitmapDescriptor {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val r = sizePx / 2f
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = 0xFFFFFFFF.toInt(); c.drawCircle(r, r, r, p)
    p.color = 0xFFF4B323.toInt(); c.drawCircle(r, r, r * 0.84f, p)
    p.color = 0xFF1769AA.toInt()
    val arrow = Path().apply {
        moveTo(r, r * 0.35f); lineTo(r * 1.45f, r * 1.5f); lineTo(r, r * 1.22f); lineTo(r * 0.55f, r * 1.5f); close()
    }
    c.drawPath(arrow, p)
    return BitmapDescriptorFactory.fromBitmap(bmp)
}
