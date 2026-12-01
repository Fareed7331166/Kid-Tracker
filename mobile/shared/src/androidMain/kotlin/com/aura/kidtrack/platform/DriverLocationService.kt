package com.aura.kidtrack.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.aura.kidtrack.domain.model.ActiveTrip
import com.aura.kidtrack.feature.tracking.TripGateClosed
import com.aura.kidtrack.feature.tracking.TripLocationPublisher
import com.aura.kidtrack.feature.tracking.TripServiceLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

/**
 * Foreground service (type=location) that hosts the shared TripLocationPublisher.
 * Runs only between startTrip and endTrip; the persistent notification is required by Android
 * and tells the driver their location is being shared.
 */
class DriverLocationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { shutdown(); return START_NOT_STICKY }
        val trip = intent?.toTrip() ?: run { shutdown(); return START_NOT_STICKY }

        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
        )
        job?.cancel()
        job = scope.launch {
            val publisher = GlobalContext.get().get<TripLocationPublisher>()
            try { publisher.run(trip) } catch (_: TripGateClosed) { } finally { shutdown() }
        }
        return START_REDELIVER_INTENT
    }

    private fun shutdown() {
        job?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private fun notification() = run {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Trip location", NotificationManager.IMPORTANCE_LOW))
        }
        NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Trip in progress")
            .setContentText("Sharing bus location with the school and parents")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation) // replace with app icon
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "trip_location"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_STOP = "com.aura.kidtrack.STOP_TRIP_LOCATION"

        private fun Intent.toTrip(): ActiveTrip? {
            return ActiveTrip(
                tripId = getStringExtra("tripId") ?: return null,
                schoolId = getStringExtra("schoolId") ?: return null,
                vehicleId = getStringExtra("vehicleId") ?: return null,
                routeId = getStringExtra("routeId") ?: return null,
                driverId = getStringExtra("driverId") ?: return null,
            )
        }

        fun launcher(context: Context) = object : TripServiceLauncher {
            override fun start(trip: ActiveTrip) {
                val i = Intent(context, DriverLocationService::class.java)
                    .putExtra("tripId", trip.tripId).putExtra("schoolId", trip.schoolId)
                    .putExtra("vehicleId", trip.vehicleId).putExtra("routeId", trip.routeId)
                    .putExtra("driverId", trip.driverId)
                ContextCompat.startForegroundService(context, i)
            }
            override fun stop() {
                context.startService(Intent(context, DriverLocationService::class.java).setAction(ACTION_STOP))
            }
        }
    }
}
