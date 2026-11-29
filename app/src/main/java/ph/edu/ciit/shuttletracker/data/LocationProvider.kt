package ph.edu.ciit.shuttletracker.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import ph.edu.ciit.shuttletracker.domain.TowerGeo

/** One GPS fix. Student fixes never leave the phone. */
data class Fix(val p: TowerGeo.P, val speed: Double, val accuracy: Double, val bearing: Double?, val timeMs: Long) {
    /** Driver header chip: GPS OK when accuracy is within 25 m. */
    val good: Boolean get() = accuracy <= 25.0
}

class LocationProvider(private val ctx: Context) {
    fun hasPermission() =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasFine() =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Phone-wide location switch. */
    fun servicesOn(): Boolean {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    /**
     * Live fixes. [highAccuracy] = GPS (driver, on-board student); otherwise balanced power (Wi-Fi / cell),
     * which is enough to tell which tower a student is at. Closes quietly if permission is missing or revoked.
     */
    @SuppressLint("MissingPermission")
    fun updates(highAccuracy: Boolean, intervalMs: Long): Flow<Fix> = callbackFlow {
        if (!hasPermission()) { close(); return@callbackFlow }
        val client = LocationServices.getFusedLocationProviderClient(ctx)
        val prio = if (highAccuracy && hasFine()) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val req = LocationRequest.Builder(prio, intervalMs).setMinUpdateIntervalMillis(intervalMs / 2).build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(r: LocationResult) {
                r.lastLocation?.let { l ->
                    trySend(Fix(
                        TowerGeo.P(l.latitude, l.longitude),
                        if (l.hasSpeed()) l.speed.toDouble() else 0.0,
                        if (l.hasAccuracy()) l.accuracy.toDouble() else 50.0,
                        if (l.hasBearing()) l.bearing.toDouble() else null,
                        l.time,
                    ))
                }
            }
        }
        try {
            client.requestLocationUpdates(req, cb, Looper.getMainLooper())
        } catch (e: SecurityException) {
            close(); return@callbackFlow
        }
        awaitClose { client.removeLocationUpdates(cb) }
    }
}
