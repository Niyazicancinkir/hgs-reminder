package com.hgs.kalkan.service

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.data.OverpassClient
import com.hgs.kalkan.data.TollBooth
import com.hgs.kalkan.logic.Notifier
import com.hgs.kalkan.logic.PassageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Araç hareket halindeyken (uygulama kapalı olsa bile) konumu izleyen ve
 * önbellekteki gişelerden birine 50 m yaklaşıldığında geçiş kaydı açan
 * foreground servis.
 */
class LocationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient

    @Volatile
    private var booths: List<TollBooth> = emptyList()

    /** boothId -> son tetiklenme zamanı (5 dk cooldown için). */
    private val cooldowns = HashMap<Long, Long>()

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                checkBooths(location)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        _running.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground()
        loadBoothsAndTrack()
        return START_STICKY
    }

    private fun startAsForeground() {
        val type = if (Build.VERSION.SDK_INT >= 29) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(
            this, Notifier.SERVICE_NOTIFICATION_ID, Notifier.serviceNotification(this), type
        )
    }

    private fun loadBoothsAndTrack() {
        scope.launch {
            Graph.boothDao.observeAll().collect { booths = it }
        }
        scope.launch {
            var cached = Graph.boothDao.getAll()
            if (cached.isEmpty()) {
                // İlk açılış: yedek listeyi yükle, sonra Overpass'tan güncellemeyi dene.
                Graph.boothDao.insertAll(OverpassClient.fallbackBooths)
                cached = Graph.boothDao.getAll()
                runCatching {
                    val fresh = OverpassClient.fetchTurkeyTollBooths()
                    if (fresh.isNotEmpty()) {
                        Graph.boothDao.deleteAll()
                        Graph.boothDao.insertAll(fresh)
                        Graph.prefs.lastBoothSync = System.currentTimeMillis()
                        cached = fresh
                    }
                }
            }
            startLocationUpdates()
        }
    }

    private fun startLocationUpdates() {
        val fine = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fine) {
            Log.w(TAG, "Konum izni yok, servis durduruluyor")
            stopSelf()
            return
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4_000L)
            .setMinUpdateIntervalMillis(2_000L)
            .setMinUpdateDistanceMeters(5f)
            .build()

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.e(TAG, "Konum güncellemeleri başlatılamadı", e)
            stopSelf()
        }
    }

    private fun checkBooths(location: Location) {
        val distance = FloatArray(1)
        var nearest: NearestBooth? = null
        for (booth in booths) {
            Location.distanceBetween(location.latitude, location.longitude, booth.lat, booth.lon, distance)
            if (nearest == null || distance[0] < nearest.distanceMeters) {
                nearest = NearestBooth(booth.name, distance[0])
            }
        }
        _nearestBooth.value = nearest
        // Yürüme/duraklama kaynaklı yanlış tetiklemeyi azalt: ~11 km/s altını yoksay.
        if (location.hasSpeed() && location.speed < MIN_VEHICLE_SPEED_MPS) return

        val now = System.currentTimeMillis()
        val results = FloatArray(1)
        for (booth in booths) {
            // Kaba ön filtre (~1,1 km'lik kutu) — binlerce gişede hızlı eleme.
            if (kotlin.math.abs(booth.lat - location.latitude) > 0.01) continue
            if (kotlin.math.abs(booth.lon - location.longitude) > 0.013) continue

            Location.distanceBetween(
                location.latitude, location.longitude, booth.lat, booth.lon, results
            )
            if (results[0] > TRIGGER_RADIUS_METERS) continue

            val lastTrigger = cooldowns[booth.id] ?: 0L
            if (now - lastTrigger < COOLDOWN_MS) continue
            cooldowns[booth.id] = now

            scope.launch {
                PassageManager.registerPassage(
                    this@LocationService, booth.name, booth.lat, booth.lon, simulated = false
                )
            }
        }
    }

    override fun onDestroy() {
        fusedClient.removeLocationUpdates(locationCallback)
        scope.cancel()
        _running.value = false
        _nearestBooth.value = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "LocationService"
        private const val ACTION_STOP = "com.hgs.kalkan.STOP"

        const val TRIGGER_RADIUS_METERS = 50f
        val COOLDOWN_MS = TimeUnit.MINUTES.toMillis(5)
        const val MIN_VEHICLE_SPEED_MPS = 3f

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running
        private val _nearestBooth = MutableStateFlow<NearestBooth?>(null)
        val nearestBooth: StateFlow<NearestBooth?> = _nearestBooth

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, LocationService::class.java)
            )
        }

        data class NearestBooth(val name: String, val distanceMeters: Float)

        fun stop(context: Context) {
            context.startService(
                Intent(context, LocationService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
