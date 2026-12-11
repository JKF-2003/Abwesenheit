package de.wirzwei.app.location

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import de.wirzwei.app.R
import de.wirzwei.app.data.Repository
import de.wirzwei.app.reminders.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Teilt den eigenen Standort, solange der Nutzer das in der App eingeschaltet hat.
 * Läuft als sichtbarer Vordergrunddienst mit dauerhafter Benachrichtigung –
 * man sieht also immer, dass geteilt wird, und kann es mit einem Tipp beenden.
 */
class LocationShareService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var code: String? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            _myLocation.value = loc
            val c = code ?: return
            scope.launch {
                val repo = Repository.get(applicationContext)
                runCatching {
                    PartnerLink.connect(c, repo.deviceId())
                    PartnerLink.publish(
                        LinkMessage("loc", repo.current().myName, loc.latitude, loc.longitude, loc.accuracy)
                    )
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            scope.launch {
                Repository.get(applicationContext).update { it.copy(sharingEnabled = false) }
            }
            stopSelf()
            return START_NOT_STICKY
        }

        val hasPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            stopSelf()
            return START_NOT_STICKY
        }

        val state = runBlocking { Repository.get(applicationContext).current() }
        code = state.coupleCode
        if (code == null || !state.sharingEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }

        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, LocationShareService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, Notifications.CHANNEL_LOCATION)
            .setSmallIcon(R.drawable.ic_heart_small)
            .setContentTitle("Standort wird geteilt")
            .setContentText("${state.partnerName.ifBlank { "Dein Partner" }} kann sehen, wo du bist.")
            .setOngoing(true)
            .setContentIntent(Notifications.openAppIntent(this))
            .addAction(0, "Teilen beenden", stopIntent)
            .build()

        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        )
        _running.value = true

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 60_000L)
            .setMinUpdateIntervalMillis(30_000L)
            .setMinUpdateDistanceMeters(20f)
            .build()
        try {
            fused.removeLocationUpdates(callback)
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        fused.removeLocationUpdates(callback)
        _running.value = false
        val c = code
        if (c != null) {
            // Beim Beenden den Standort vom Server nehmen – der Partner sieht dann nur noch "teilt gerade nicht".
            CoroutineScope(Dispatchers.IO).launch {
                withTimeoutOrNull(10_000) {
                    val repo = Repository.get(applicationContext)
                    val s = repo.current()
                    if (s.coupleCode == c) {
                        runCatching {
                            PartnerLink.connect(c, repo.deviceId())
                            PartnerLink.publishBlocking(LinkMessage("hi", s.myName))
                        }
                    }
                }
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 42
        private const val ACTION_STOP = "de.wirzwei.app.STOP_SHARING"

        private val _myLocation = MutableStateFlow<Location?>(null)
        val myLocation: StateFlow<Location?> = _myLocation

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LocationShareService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationShareService::class.java))
        }
    }
}
