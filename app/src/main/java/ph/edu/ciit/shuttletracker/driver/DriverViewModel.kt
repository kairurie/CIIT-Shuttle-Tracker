package ph.edu.ciit.shuttletracker.driver

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.DispatchRules
import ph.edu.ciit.shuttletracker.domain.EventTarget
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.QueueSummary
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TripRecord
import ph.edu.ciit.shuttletracker.service.DriverLocationService

/** Everything a driver screen draws, recomputed every second. */
data class DriverUi(
    val s: DriverState = DriverState(),
    val queue: QueueSummary = QueueSummary(),
    val counters: DailyCounters = DailyCounters(),
    val trips: List<TripRecord> = emptyList(),
    val schedule: Schedule = ScheduleEngine.DEFAULT,
    val now: Long = System.currentTimeMillis(),
) {
    val dwellSec: Int get() = s.arrivedAtMs?.let { ((now - it) / 1000).toInt().coerceAtLeast(0) } ?: 0

    /** Departure this dwell is for: driver edit > schedule slot. */
    val departureMs: Long? get() = s.expectedDepartureMs ?: s.scheduledDepartureMs

    val advice: DispatchRules.Advice?
        get() {
            val t = s.tower ?: return null
            if (s.status != ShuttleStatus.AT_TOWER) return null
            return DispatchRules.advise(DispatchRules.Input(t, s.seatsTaken, s.capacity, queue, s.arrivedAtMs ?: now, departureMs, now))
        }

    /** Next 3 departures from both towers (merged, time order). */
    val next3: List<ScheduleEngine.Row> get() = ScheduleEngine.allRows(schedule, now).filter { !it.past }.take(3)

    /** Seconds since the last GPS fix, null = none yet. */
    val gpsAgeSec: Int? get() = s.lastFix?.let { ((System.currentTimeMillis() - it.timeMs) / 1000).toInt() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DriverViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = (app as ShuttleApp).graph
    val session: DriverSession? = graph.driver
    val prefs = graph.prefs
    val location = graph.location

    private val ticker = flow { while (true) { emit(graph.repo?.clock?.now() ?: System.currentTimeMillis()); delay(1_000) } }

    val ui: StateFlow<DriverUi> = session?.let { ss ->
        combine(ss.state, ss.queue, ss.counters, ss.trips, ss.schedule) { s, q, c, t, sc -> DriverUi(s, q, c, t, sc) }
            .combine(ticker) { u, now -> u.copy(now = now) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DriverUi())
    } ?: MutableStateFlow(DriverUi())

    val alerts = session?.alerts ?: emptyFlow()

    private var previewJob: Job? = null

    /** While the screen is visible and offline: low-power GPS so we can show "You're at Glitch Tower". */
    fun setVisible(visible: Boolean) {
        previewJob?.cancel(); previewJob = null
        if (!visible || session == null) return
        previewJob = viewModelScope.launch {
            location.updates(highAccuracy = true, intervalMs = 5_000).catch { }.collect { fix ->
                if (session.state.value.online.not()) session.onFix(fix)
            }
        }
    }

    /** Keeps the location service in step with the online flag (also after a restored trip). */
    fun syncService() {
        val online = session?.state?.value?.online == true
        val ctx = getApplication<Application>()
        if (online && location.hasPermission()) DriverLocationService.start(ctx) else if (!online) DriverLocationService.stop(ctx)
    }

    fun goOnline(t: Tower) { session?.goOnline(t); syncService() }
    fun goOffline() { session?.goOffline(); syncService() }
    fun startTrip() = session?.startTrip()
    fun seats(d: Int) = session?.changeSeats(d)
    fun undoSeats() = session?.undoArrivalSeats()
    fun send(type: EventType, text: String, target: EventTarget) = session?.sendMessage(type, text, target) ?: false
    fun setDeparture(ms: Long) = session?.setExpectedDeparture(ms)
    fun clearOverride() = session?.clearOverride()
    fun skipTrip() = session?.skipScheduledTrip()
    fun toggleRecording() = session?.toggleRecording()
    fun clearError() = session?.clearError()
}
