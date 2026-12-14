package com.example.campusradar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.math.roundToInt

/**
 * Foreground service: keeps GPS tracking alive when the app is minimised,
 * and shows a persistent notification with a Stop button.
 */
class LocationTrackingService : Service(), SensorEventListener {

    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var sensorManager: SensorManager

    private var running = false

    // BONUS 1: moving average over the last few GPS fixes to reduce jitter
    private val recentLocations = ArrayDeque<Location>()

    // BONUS 2: compass heading (smoothed)
    private var smoothedHeading = 0f
    private var hasHeading = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { handleLocation(it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking()
            return START_NOT_STICKY
        }
        startTracking()
        return START_NOT_STICKY
    }

    private fun startTracking() {
        // Must be called quickly after startForegroundService()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification("Hunting active – searching for GPS…"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )

        if (running) return
        running = true
        TrackingRepository.update { it.copy(tracking = true) }

        // High accuracy, one update every ~2 seconds
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .build()

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            // Permission was revoked
            stopTracking()
            return
        }

        // Compass
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun stopTracking() {
        cleanup()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanup() {
        if (!running) return
        running = false
        fusedClient.removeLocationUpdates(locationCallback)
        sensorManager.unregisterListener(this)
        recentLocations.clear()
        hasHeading = false
        TrackingRepository.reset()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- GPS ----------

    private fun handleLocation(location: Location) {
        // Keep the last N fixes and average them (simple smoothing)
        recentLocations.addLast(location)
        if (recentLocations.size > SMOOTHING_WINDOW) recentLocations.removeFirst()

        val lat = recentLocations.map { it.latitude }.average()
        val lon = recentLocations.map { it.longitude }.average()

        val distance = GeoUtils.haversine(lat, lon, PreyConfig.LAT, PreyConfig.LON)
        val bearing = GeoUtils.bearing(lat, lon, PreyConfig.LAT, PreyConfig.LON)
        val zone = Zone.fromDistance(distance)

        TrackingRepository.update {
            it.copy(
                hasFix = true,
                distanceM = distance,
                bearingDeg = bearing,
                zone = zone,
                accuracyM = location.accuracy
            )
        }

        val direction = GeoUtils.compassDirection(bearing)
        updateNotification("Hunting active – prey ${distance.roundToInt()} m $direction")
    }

    // ---------- Compass ----------

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return

        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        SensorManager.getOrientation(rotationMatrix, orientation)

        // orientation[0] is the azimuth in radians (-pi..pi), where 0 = magnetic north
        val heading = (Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f

        if (!hasHeading) {
            smoothedHeading = heading
            hasHeading = true
        } else {
            // Low-pass filter, taking care of the 359° -> 0° wrap-around
            var diff = heading - smoothedHeading
            while (diff > 180f) diff -= 360f
            while (diff < -180f) diff += 360f
            smoothedHeading = (smoothedHeading + 0.15f * diff + 360f) % 360f
        }

        TrackingRepository.update { it.copy(headingDeg = smoothedHeading) }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // ---------- Notification ----------

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hunt tracking",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, LocationTrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Campus Radar")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }

    companion object {
        private const val CHANNEL_ID = "hunt_tracking"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.example.campusradar.ACTION_STOP"
        private const val SMOOTHING_WINDOW = 5

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, LocationTrackingService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationTrackingService::class.java))
        }
    }
}
