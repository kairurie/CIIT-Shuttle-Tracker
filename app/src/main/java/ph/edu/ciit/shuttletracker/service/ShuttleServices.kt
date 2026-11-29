package ph.edu.ciit.shuttletracker.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.data.Notifier
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus

/**
 * Driver: keeps GPS publishing while the screen is off / app in background.
 * Type `location` (Android 14+ requirement for continuous location; no time limit). Started from the UI
 * when the driver goes online (a foreground start, which Android 12+ requires).
 */
class DriverLocationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val graph = (application as ShuttleApp).graph
        if (intent?.action == ACTION_STOP || !graph.location.hasPermission()) { stopSelf(); return START_NOT_STICKY }
        val n = graph.notifier.ongoing("Sharing shuttle location", "Students see the live position and ETA")
        try {
            ServiceCompat.startForeground(this, Notifier.ID_DRIVER_SERVICE, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
        } catch (e: Exception) {
            stopSelf(); return START_NOT_STICKY
        }
        if (job == null) {
            job = scope.launch {
                launch {
                    graph.location.updates(highAccuracy = true, intervalMs = INTERVAL_MS).catch { }.collect { fix ->
                        graph.driver?.onFix(fix)
                    }
                }
                while (isActive) {
                    val s = graph.driver?.state?.value
                    if (s == null || !s.online) { stopSelf(); break }
                    val text = when (s.status) {
                        ShuttleStatus.EN_ROUTE -> "To ${s.toTower?.short} · ETA ${EtaCalculator.etaText(s.etaSec)}"
                        else -> "At ${s.tower?.short} · ${s.seatsTaken}/${s.capacity} on board"
                    }
                    graph.notifier.updateOngoing(Notifier.ID_DRIVER_SERVICE, "Sharing shuttle location", text)
                    delay(5_000)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        /** Driver GPS interval (shown on the driving screen). */
        const val INTERVAL_MS = 3_000L
        private const val ACTION_STOP = "stop"
        fun start(ctx: Context) = ContextCompat.startForegroundService(ctx, Intent(ctx, DriverLocationService::class.java))
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, DriverLocationService::class.java)) }
    }
}

/**
 * Student: "Waiting for shuttle" ongoing notification while the student is in the queue or on board, so the
 * database listener (and alerts like "Head down now") keep working with the phone locked.
 * Type `location` when location is allowed (on-device boarding / arrival detection), else `dataSync`
 * (6 h/day limit on Android 15, more than any waiting session). Stops itself when the session ends.
 */
class StudentWaitService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val graph = (application as ShuttleApp).graph
        val n = graph.notifier.ongoing("Waiting for the shuttle", "We'll tell you when to head down")
        val type = when {
            Build.VERSION.SDK_INT < 29 -> 0
            graph.location.hasPermission() -> ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            else -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        }
        try {
            ServiceCompat.startForeground(this, Notifier.ID_STUDENT_SERVICE, n, type)
        } catch (e: Exception) {
            stopSelf(); return START_NOT_STICKY
        }
        if (job == null) {
            job = scope.launch {
                while (isActive) {
                    val ss = graph.student
                    val st = ss?.state?.value
                    if (ss == null || st == null || !st.active) { stopSelf(); break }
                    val p = st.pickup
                    val text = if (st.onBoard) "On board to ${st.destination?.short}" else if (p != null) {
                        val eta = EtaCalculator.compute(ss.shuttle.value, p, graph.repo!!.clock.now(), ss.rideSec, ss.dwellSec, ss.schedule.value)
                        val v = EtaCalculator.verdict(eta, graph.prefs.student.value.walkDownMin * 60, st.missed)
                        "${v.text} · ETA ${EtaCalculator.etaText(eta.etaSec)} at ${p.short}"
                    } else "Waiting"
                    graph.notifier.updateOngoing(Notifier.ID_STUDENT_SERVICE, "Waiting for the shuttle", text)
                    delay(10_000)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        fun start(ctx: Context) = runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, StudentWaitService::class.java)) }
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, StudentWaitService::class.java)) }
    }
}
