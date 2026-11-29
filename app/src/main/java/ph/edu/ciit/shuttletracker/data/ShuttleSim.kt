package ph.edu.ciit.shuttletracker.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Tower(val label: String) {
    INTERWEAVE("Interweave Tower"), GLITCH("Glitch Tower");
    val other get() = if (this == INTERWEAVE) GLITCH else INTERWEAVE
}

/** What both panels see. Driver writes it, student reads it (later: Firebase Realtime DB). */
data class SimState(
    val active: Boolean = false,          // driver tapped "Go active"
    val tripRunning: Boolean = false,     // shuttle is moving
    val from: Tower = Tower.INTERWEAVE,
    val to: Tower = Tower.GLITCH,
    val progress: Float = 0f,             // 0..1 along the route from -> to
    val etaSeconds: Int = 0,              // time until the shuttle reaches [from] pickup or [to] drop-off
    val queued: Int = 3,                  // students waiting
    val seatsTaken: Int = 5,              // van capacity 16
    val capacity: Int = 16,
    val driverNotifiedStudents: Boolean = false,
    val studentWaitingAt: Tower? = null,  // student pressed "Notify driver"
    val departureLabel: String = "10:00 AM",
    val arrivedAtDestination: Boolean = false,
    val lat: Double? = null,              // live shuttle GPS (cloud mode)
    val lng: Double? = null,
)

enum class SimMode { LOCAL, CLOUD_DRIVER, CLOUD_STUDENT }

/**
 * Hard-coded shuttle simulator. A trip takes [TRIP_SECONDS] real seconds so you can demo the whole flow.
 * Replace with real GPS + Firebase later; screens only read [state].
 */
object ShuttleSim {
    const val TRIP_SECONDS = 60
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @Volatile var mode: SimMode = SimMode.LOCAL
    private var job: Job? = null
    private val _state = MutableStateFlow(SimState())
    val state: StateFlow<SimState> = _state.asStateFlow()

    fun setActive(active: Boolean) = _state.update {
        if (!active) it.copy(active = false, tripRunning = false, progress = 0f, driverNotifiedStudents = false)
        else it.copy(active = true)
    }

    fun notifyStudents() = _state.update { it.copy(driverNotifiedStudents = true) }
    fun setDeparture(label: String) = _state.update { it.copy(departureLabel = label) }
    fun studentNotifyDriver(at: Tower) = _state.update { it.copy(studentWaitingAt = at, queued = it.queued + 1) }
    fun studentCancelWaiting() = _state.update { it.copy(studentWaitingAt = null, queued = (it.queued - 1).coerceAtLeast(0)) }
    fun clearArrival() = _state.update { it.copy(arrivedAtDestination = false) }

    fun startTrip(from: Tower) {
        if (mode == SimMode.CLOUD_STUDENT) return // only the driver's phone moves the shuttle
        job?.cancel()
        _state.update {
            it.copy(active = true, tripRunning = true, from = from, to = from.other, progress = 0f,
                etaSeconds = TRIP_SECONDS, arrivedAtDestination = false)
        }
        if (mode == SimMode.CLOUD_DRIVER) return // progress + ETA come from the driver's GPS (CloudSync)
        job = scope.launch {
            val step = 250L
            val total = TRIP_SECONDS * 1000L
            var t = 0L
            while (t < total) {
                delay(step); t += step
                _state.update {
                    it.copy(progress = (t / total.toFloat()).coerceAtMost(1f),
                        etaSeconds = ((total - t) / 1000L).toInt())
                }
            }
            _state.update { it.copy(tripRunning = false, progress = 1f, etaSeconds = 0, arrivedAtDestination = true,
                studentWaitingAt = null, queued = 0) }
        }
    }

    fun endTrip() {
        job?.cancel()
        _state.update { it.copy(tripRunning = false, active = false, progress = 0f, etaSeconds = 0,
            driverNotifiedStudents = false) }
    }

    // ---- cloud helpers ------------------------------------------------------------------------
    fun setQueued(n: Int) = _state.update { it.copy(queued = n) }

    /** Driver GPS -> progress / ETA / position. */
    fun applyLive(progress: Float, etaSeconds: Int, lat: Double, lng: Double) =
        _state.update { it.copy(progress = progress, etaSeconds = etaSeconds, lat = lat, lng = lng) }

    fun setPosition(lat: Double, lng: Double) = _state.update { it.copy(lat = lat, lng = lng) }

    fun finishTrip() {
        job?.cancel()
        _state.update { it.copy(tripRunning = false, progress = 1f, etaSeconds = 0, arrivedAtDestination = true,
            studentWaitingAt = null, queued = 0) }
    }

    /** Student phone reached the destination tower. */
    fun markArrived() = _state.update { if (it.arrivedAtDestination) it else it.copy(arrivedAtDestination = true) }

    /** Student side: copy what the driver published. Keeps this phone's own fields. */
    fun applyRemote(r: SimState) = _state.update {
        r.copy(studentWaitingAt = it.studentWaitingAt, arrivedAtDestination = it.arrivedAtDestination)
    }

    fun reset() { job?.cancel(); _state.value = SimState() }
}
