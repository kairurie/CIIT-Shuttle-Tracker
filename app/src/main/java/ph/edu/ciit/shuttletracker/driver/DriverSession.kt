package ph.edu.ciit.shuttletracker.driver

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.BuildConfig
import ph.edu.ciit.shuttletracker.data.Fix
import ph.edu.ciit.shuttletracker.data.Prefs
import ph.edu.ciit.shuttletracker.data.ShuttleRepository
import ph.edu.ciit.shuttletracker.domain.ArrivalDetector
import ph.edu.ciit.shuttletracker.domain.Boarding
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.DepartureDetector
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.EventTarget
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.ProgressTracker
import ph.edu.ciit.shuttletracker.domain.QueueAggregator
import ph.edu.ciit.shuttletracker.domain.QueueEntry
import ph.edu.ciit.shuttletracker.domain.QueueSummary
import ph.edu.ciit.shuttletracker.domain.RouteGeo
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.domain.TripLog
import ph.edu.ciit.shuttletracker.domain.TripRecord
import ph.edu.ciit.shuttletracker.domain.TripStatus

/** Everything the driver phone knows. Survives the screen going off (the location service keeps it alive). */
data class DriverState(
    val loaded: Boolean = false,
    val online: Boolean = false,
    val status: ShuttleStatus = ShuttleStatus.OFFLINE,
    val tower: Tower? = null,
    val toTower: Tower? = null,
    val seatsTaken: Int = 0,
    val arrivedAtMs: Long? = null,
    val departedAtMs: Long? = null,
    val etaSec: Int? = null,
    val progress: Double = 0.0,
    val trip: TripRecord? = null,
    val scheduledDepartureMs: Long? = null,
    val expectedDepartureMs: Long? = null,
    val delayMin: Int? = null,
    val lastFix: Fix? = null,
    val connected: Boolean = false,
    val lastSyncMs: Long? = null,
    val pendingWrites: Boolean = false,
    /** Seats before the arrival reset, offered as "Undo" for a few seconds. */
    val undoSeats: Int? = null,
    val note: String? = null,
    val recordingRoute: Boolean = false,
    val error: String? = null,
) {
    val capacity: Int get() = Shuttle.CAPACITY
    val seatsLeft: Int get() = (capacity - seatsTaken).coerceAtLeast(0)
    /** Tower the phone is at right now (GPS), for "Go online at ...". */
    val detectedTower: Tower? get() = lastFix?.let { TowerGeo.towerAt(it.p, 100.0) }
}

sealed interface DriverAlert {
    data class NewWaiting(val tower: Tower, val count: Int) : DriverAlert
    data class TripDone(val text: String) : DriverAlert
    data class Info(val text: String) : DriverAlert
}

/**
 * The driver's live logic: phases OFFLINE -> AT_TOWER (dwell / boarding) -> EN_ROUTE -> AT_TOWER ..., GPS
 * progress + ETA, heartbeat + onDisconnect, throttled partial writes, auto messages, seats, trip counter.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DriverSession(
    private val repo: ShuttleRepository,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
) {
    companion object {
        const val WRITE_EVERY_MS = 3_000L
        const val HEARTBEAT_MS = 10_000L
        const val SEND_GUARD_MS = 3_000L
        const val UNDO_MS = 10_000L
        private const val TAG = "DriverSession"
    }

    private val clock get() = repo.clock
    private val _state = MutableStateFlow(DriverState())
    val state: StateFlow<DriverState> = _state.asStateFlow()

    private val _queueRaw = MutableStateFlow<List<QueueEntry>>(emptyList())
    private val _queue = MutableStateFlow(QueueSummary())
    val queue: StateFlow<QueueSummary> = _queue.asStateFlow()
    private val _schedule = MutableStateFlow(ScheduleEngine.DEFAULT)
    val schedule: StateFlow<Schedule> = _schedule.asStateFlow()
    private val _counters = MutableStateFlow(DailyCounters())
    val counters: StateFlow<DailyCounters> = _counters.asStateFlow()
    private val _trips = MutableStateFlow<List<TripRecord>>(emptyList())
    val trips: StateFlow<List<TripRecord>> = _trips.asStateFlow()
    private val _alerts = MutableSharedFlow<DriverAlert>(extraBufferCapacity = 8)
    val alerts: SharedFlow<DriverAlert> = _alerts.asSharedFlow()
    /** Recorded breadcrumbs (debug "Record route"). */
    val breadcrumbs = mutableListOf<TowerGeo.P>()

    private val jobs = mutableListOf<Job>()
    private val pending = LinkedHashMap<String, Any?>()
    private var lastWriteMs = 0L
    private var lastSendMs = 0L
    private var speedEst = EtaCalculator.FALLBACK_SPEED_MS
    private val progressTracker = ProgressTracker()
    private val arrival = ArrivalDetector()
    private val departure = DepartureDetector()
    private var arrivingSent = false
    private var maxProgress = 0.0
    private val countedBoardings = mutableSetOf<String>()
    private var lastBoardings: List<Boarding> = emptyList()
    private var prevQueue = QueueSummary()

    fun start() {
        if (jobs.isNotEmpty()) return
        jobs += scope.launch { restore() }
        jobs += scope.launch {
            repo.queue().catch { fail("Can't read the queue: ${it.message}") }.collect { list ->
                _queueRaw.value = list; recomputeQueue()
            }
        }
        jobs += scope.launch { while (isActive) { recomputeQueue(); delay(15_000) } } // ages out ghost entries
        jobs += scope.launch { repo.schedule().catch { }.collect { _schedule.value = it } }
        jobs += scope.launch {
            repo.connected().catch { }.collect { c ->
                _state.update { it.copy(connected = c) }
                if (c && _state.value.online) {
                    repo.armDriverDisconnect()
                    publish(mapOf("connected" to true), immediate = true)
                }
            }
        }
        val dateKeys = flow { while (true) { emit(ScheduleEngine.dateKey(clock.now())); delay(30_000) } }.distinctUntilChanged()
        jobs += scope.launch {
            dateKeys.flatMapLatest { repo.counters(it) }.catch { }.collect { c ->
                _counters.value = c
                val n = c.completed + 1
                if (_state.value.online) publish(mapOf("tripNumber" to n))
            }
        }
        jobs += scope.launch { dateKeys.flatMapLatest { repo.trips(it) }.catch { }.collect { _trips.value = it } }
        jobs += scope.launch { repo.boardings().catch { }.collect { onBoardings(it) } }
        jobs += scope.launch { writerLoop() }
    }

    fun stop() {
        jobs.forEach { it.cancel() }; jobs.clear()
        _state.value = DriverState()
    }

    private fun fail(msg: String) { _state.update { it.copy(error = msg) } }
    fun clearError() = _state.update { it.copy(error = null) }

    // ----------------------------------------------------------------------------- restore / resume

    /** Driver app died mid-trip: resume the trip, or close it as incomplete if it's clearly over. */
    private suspend fun restore() {
        val now = clock.now()
        val remote = runCatching { repo.readState() }.getOrElse { fail("Can't reach server"); null }
        if (remote == null || remote.status == ShuttleStatus.OFFLINE) {
            _state.update { it.copy(loaded = true, seatsTaken = remote?.seatsTaken ?: 0) }
            return
        }
        val trip = remote.currentTripId?.let { id ->
            val key = ScheduleEngine.dateKey(remote.departedAtMs ?: now)
            runCatching { repo.readTrip(key, id) }.getOrNull()
        }
        val recent = now - remote.updatedAt < 10 * 60_000L
        when {
            remote.status == ShuttleStatus.EN_ROUTE && TripLog.resumeDecision(trip, now) == TripLog.Resume.RESUME && trip != null -> {
                _state.update {
                    it.copy(loaded = true, online = true, status = ShuttleStatus.EN_ROUTE, tower = trip.from, toTower = trip.to,
                        seatsTaken = remote.seatsTaken, departedAtMs = trip.departedMs, trip = trip,
                        etaSec = remote.etaToDestSec, progress = remote.progress, scheduledDepartureMs = trip.scheduledMs)
                }
                progressTracker.reset(); arrival.reset(); arrivingSent = (remote.etaToDestSec ?: 999) <= 60
                maxProgress = remote.progress
                publish(mapOf("connected" to true), immediate = true)
                _alerts.tryEmit(DriverAlert.Info("Trip to ${trip.to.short} resumed"))
            }
            remote.status == ShuttleStatus.EN_ROUTE -> {
                if (trip != null && trip.status == TripStatus.IN_PROGRESS) closeIncomplete(trip)
                _state.update { it.copy(loaded = true, seatsTaken = remote.seatsTaken) }
                publish(mapOf("status" to ShuttleStatus.OFFLINE.name, "currentTripId" to null, "connected" to false), immediate = true)
            }
            remote.status == ShuttleStatus.AT_TOWER && recent && remote.tower != null -> {
                _state.update {
                    it.copy(loaded = true, online = true, status = ShuttleStatus.AT_TOWER, tower = remote.tower,
                        seatsTaken = remote.seatsTaken, arrivedAtMs = remote.arrivedAtMs ?: now,
                        scheduledDepartureMs = remote.scheduledDepartureMs, expectedDepartureMs = remote.expectedDepartureMs,
                        delayMin = remote.delayMin, note = remote.note)
                }
                publish(mapOf("connected" to true), immediate = true)
            }
            else -> {
                _state.update { it.copy(loaded = true, seatsTaken = remote.seatsTaken) }
                publish(mapOf("status" to ShuttleStatus.OFFLINE.name, "connected" to false), immediate = true)
            }
        }
    }

    // ------------------------------------------------------------------------------------- phases

    /** Online at [tower], boarding, WITHOUT starting a trip. */
    fun goOnline(tower: Tower) {
        val now = clock.now()
        val sched = ScheduleEngine.slotFor(_schedule.value, tower, now)
        _state.update {
            it.copy(online = true, status = ShuttleStatus.AT_TOWER, tower = tower, toTower = null, arrivedAtMs = now,
                departedAtMs = null, etaSec = null, progress = 0.0, trip = null, scheduledDepartureMs = sched,
                expectedDepartureMs = null, delayMin = null, note = null, undoSeats = null)
        }
        departure.reset(); countedBoardings.clear()
        repo.armDriverDisconnect()
        publish(fullAtTower(), immediate = true)
        scope.launch { runCatching { repo.pruneEvents(now - 2 * 3_600_000L) } }
    }

    private fun fullAtTower(): Map<String, Any?> {
        val s = _state.value
        return mapOf(
            "status" to ShuttleStatus.AT_TOWER.name, "tower" to s.tower?.name, "toTower" to null,
            "seatsTaken" to s.seatsTaken, "capacity" to Shuttle.CAPACITY, "arrivedAtMs" to s.arrivedAtMs,
            "departedAtMs" to null, "scheduledDepartureMs" to s.scheduledDepartureMs,
            "expectedDepartureMs" to s.expectedDepartureMs, "delayMin" to s.delayMin, "etaToDestSec" to null,
            "progress" to 0.0, "connected" to true, "currentTripId" to null, "note" to s.note,
            "tripNumber" to _counters.value.completed + 1,
        )
    }

    /** Depart toward the other tower (button or auto-detected). */
    fun startTrip(auto: Boolean = false) {
        val s = _state.value
        if (s.status != ShuttleStatus.AT_TOWER || s.tower == null) return
        val now = clock.now()
        val from = s.tower; val to = from.other
        val dwell = s.arrivedAtMs?.let { ((now - it) / 1000).toInt() }
        val trip = TripLog.newTrip(repo.newTripId(), from, now, s.scheduledDepartureMs, s.seatsTaken, dwell)
        val ride = EtaCalculator.rideSec(_counters.value.avgRideSec)
        _state.update {
            it.copy(status = ShuttleStatus.EN_ROUTE, toTower = to, departedAtMs = now, trip = trip, etaSec = ride,
                progress = 0.0, note = null, undoSeats = null)
        }
        progressTracker.reset(); arrival.reset(); arrivingSent = false; maxProgress = 0.0
        scope.launch { runCatching { repo.saveTrip(trip) }.onFailure { fail("Trip not saved yet, will retry") } }
        publish(mapOf(
            "status" to ShuttleStatus.EN_ROUTE.name, "tower" to from.name, "toTower" to to.name,
            "departedAtMs" to now, "arrivedAtMs" to null, "currentTripId" to trip.id, "etaToDestSec" to ride,
            "progress" to 0.0, "seatsTaken" to s.seatsTaken, "note" to null, "expectedDepartureMs" to null, "delayMin" to null,
        ), immediate = true)
        autoEvent(EventType.ON_THE_WAY, "Shuttle left ${from.short}, ETA ${EtaCalculator.etaText(ride)}", EventTarget.of(to), ride)
        // boardings at this tower are now processed
        val done = lastBoardings.map { it.uid }
        scope.launch { runCatching { repo.clearBoardings(done) } }
        if (auto) _alerts.tryEmit(DriverAlert.Info("Departure detected, trip to ${to.short} started"))
    }

    private fun arrive() {
        val s = _state.value
        val trip = s.trip ?: return
        val to = s.toTower ?: return
        val now = clock.now()
        val sched = ScheduleEngine.slotFor(_schedule.value, to, now)
        _state.update {
            it.copy(status = ShuttleStatus.AT_TOWER, tower = to, toTower = null, arrivedAtMs = now, departedAtMs = null,
                etaSec = null, progress = 1.0, trip = null, scheduledDepartureMs = sched, expectedDepartureMs = null,
                delayMin = null, undoSeats = it.seatsTaken, seatsTaken = 0)
        }
        departure.reset(); countedBoardings.clear()
        publish(fullAtTower(), immediate = true)
        autoEvent(EventType.ARRIVED, "Shuttle is here at ${to.short}", EventTarget.of(to), 0)
        scope.launch {
            try {
                val n = repo.countCompletion(trip, now)
                val done = TripLog.complete(trip, now, n)
                repo.saveTrip(done)
                val late = if (TripLog.isOnTime(trip)) "on time" else "${trip.lateMin} min late"
                _alerts.tryEmit(DriverAlert.TripDone(
                    "Trip $n done · ${trip.passengers} passengers · ${EtaCalculator.etaText(done.rideSec)} · $late"))
            } catch (e: Exception) {
                fail("Trip not counted yet (offline). It will sync.")
            }
        }
        scope.launch { delay(UNDO_MS); _state.update { it.copy(undoSeats = null) } }
    }

    /** "I've arrived" fallback when GPS can't confirm arrival (e.g. weak signal near the building). */
    fun markArrived() { if (_state.value.status == ShuttleStatus.EN_ROUTE) arrive() }

    fun undoArrivalSeats() {
        val u = _state.value.undoSeats ?: return
        _state.update { it.copy(seatsTaken = u, undoSeats = null) }
        publish(mapOf("seatsTaken" to u), immediate = true)
    }

    private fun closeIncomplete(trip: TripRecord) {
        scope.launch {
            runCatching {
                repo.saveTrip(trip.copy(status = TripStatus.INCOMPLETE))
                repo.countIncomplete(trip)
            }
        }
    }

    /** "End trip / go offline" (hold 1.2 s). A trip in progress is logged as incomplete. */
    fun goOffline() {
        val s = _state.value
        s.trip?.let { if (s.status == ShuttleStatus.EN_ROUTE) closeIncomplete(it) }
        _state.update {
            it.copy(online = false, status = ShuttleStatus.OFFLINE, toTower = null, trip = null, etaSec = null,
                departedAtMs = null, arrivedAtMs = null, undoSeats = null)
        }
        publish(mapOf("status" to ShuttleStatus.OFFLINE.name, "toTower" to null, "currentTripId" to null,
            "etaToDestSec" to null, "connected" to false, "lat" to null, "lng" to null), immediate = true)
    }

    // -------------------------------------------------------------------------------------- seats

    fun changeSeats(delta: Int) {
        val n = (_state.value.seatsTaken + delta).coerceIn(0, Shuttle.CAPACITY)
        _state.update { it.copy(seatsTaken = n, undoSeats = null) }
        publish(mapOf("seatsTaken" to n), immediate = true)
    }

    /** One seat per student boarding signal during this dwell (driver can still correct with -/+). */
    private fun onBoardings(list: List<Boarding>) {
        lastBoardings = list
        val s = _state.value
        if (s.status != ShuttleStatus.AT_TOWER || s.tower == null) return
        val since = s.arrivedAtMs ?: return
        val fresh = list.filter { it.tower == s.tower && it.ts >= since && it.uid !in countedBoardings }
        if (fresh.isEmpty()) return
        countedBoardings += fresh.map { it.uid }
        changeSeats(fresh.size)
    }

    // ----------------------------------------------------------------------------------- messages

    /** Quick message from the Notify sheet. Returns false if blocked by the 3-second double-tap guard. */
    fun sendMessage(type: EventType, text: String, target: EventTarget): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastSendMs < SEND_GUARD_MS) return false
        lastSendMs = now
        scope.launch { runCatching { repo.postEvent(type, text, target, _state.value.etaSec) }.onFailure { fail("Message not sent: no connection") } }
        if (type == EventType.DELAYED || type == EventType.VAN_FULL) {
            _state.update { it.copy(note = text) }
            publish(mapOf("note" to text), immediate = true)
        }
        return true
    }

    private fun autoEvent(type: EventType, text: String, target: EventTarget, eta: Int?) {
        scope.launch { runCatching { repo.postEvent(type, text, target, eta) } }
    }

    // ------------------------------------------------------------------------- departure override

    /** "Edit departure": the expected departure students see (and the delay vs schedule). */
    fun setExpectedDeparture(ms: Long) {
        val s = _state.value
        val delay = ScheduleEngine.lateMin(s.scheduledDepartureMs, ms)
        _state.update { it.copy(expectedDepartureMs = ms, delayMin = delay) }
        publish(mapOf("expectedDepartureMs" to ms, "delayMin" to delay), immediate = true)
        val t = s.tower
        if (t != null && s.status == ShuttleStatus.AT_TOWER) {
            autoEvent(EventType.DELAYED, "Departure from ${t.short} moved to ${ScheduleEngine.formatTime(ms)}", EventTarget.ALL, null)
        }
    }

    fun clearOverride() {
        _state.update { it.copy(expectedDepartureMs = null, delayMin = null) }
        publish(mapOf("expectedDepartureMs" to null, "delayMin" to null), immediate = true)
    }

    /** Skip the current scheduled slot: the dwell now serves the next scheduled departure. */
    fun skipScheduledTrip() {
        val s = _state.value
        val t = s.tower ?: return
        val cur = s.scheduledDepartureMs ?: return
        val next = ScheduleEngine.departureAfter(_schedule.value, t, cur)
        _state.update { it.copy(scheduledDepartureMs = next, expectedDepartureMs = null, delayMin = null) }
        publish(mapOf("scheduledDepartureMs" to next, "expectedDepartureMs" to null, "delayMin" to null), immediate = true)
    }

    // ---------------------------------------------------------------------------------------- GPS

    fun onFix(fix: Fix) {
        _state.update { it.copy(lastFix = fix) }
        if (_state.value.recordingRoute) breadcrumbs += fix.p
        val s = _state.value
        if (!s.online) return
        val now = clock.now()
        if (fix.speed > 0.5) speedEst = speedEst * 0.7 + fix.speed * 0.3
        val pos = mapOf("lat" to fix.p.lat, "lng" to fix.p.lng, "speed" to fix.speed, "heading" to fix.bearing)
        when (s.status) {
            ShuttleStatus.EN_ROUTE -> {
                val from = s.tower ?: return; val to = s.toTower ?: return
                val path = RouteGeo.path(from, to)
                val snap = progressTracker.update(RouteGeo.snap(path, fix.p))
                maxProgress = maxOf(maxProgress, snap.progress)
                val eta = (snap.remainingM / speedEst.coerceAtLeast(2.5)).toInt()
                _state.update { it.copy(etaSec = eta, progress = snap.progress) }
                publish(pos + mapOf("progress" to snap.progress, "etaToDestSec" to eta))
                if (!arrivingSent && eta <= 60) {
                    arrivingSent = true
                    autoEvent(EventType.ARRIVING, "Shuttle arriving at ${to.short} in about 1 min", EventTarget.of(to), eta)
                }
                val since = now - (s.departedAtMs ?: now)
                if (arrival.onFix(TowerGeo.meters(fix.p, TowerGeo.of(to)), fix.accuracy, since)) { arrive(); return }
                // turned back to the origin tower: not a trip
                if (since > 45_000 && maxProgress > 0.3 && TowerGeo.meters(fix.p, TowerGeo.of(from)) < TowerGeo.ARRIVE_RADIUS_M) {
                    s.trip?.let(::closeIncomplete)
                    _alerts.tryEmit(DriverAlert.Info("Turned back to ${from.short}: trip logged as incomplete"))
                    _state.update { it.copy(status = ShuttleStatus.AT_TOWER, toTower = null, trip = null, arrivedAtMs = now, departedAtMs = null) }
                    publish(fullAtTower(), immediate = true)
                }
            }
            ShuttleStatus.AT_TOWER -> {
                publish(pos)
                val t = s.tower ?: return
                if (prefs.autoDepart && departure.onFix(TowerGeo.meters(fix.p, TowerGeo.of(t)), fix.speed)) startTrip(auto = true)
            }
            ShuttleStatus.OFFLINE -> Unit
        }
    }

    fun toggleRecording() {
        val on = !_state.value.recordingRoute
        if (!on && breadcrumbs.isNotEmpty() && BuildConfig.DEBUG) {
            // paste these into RouteGeo.WAYPOINTS
            Log.i("RouteRecord", breadcrumbs.joinToString(",\n", "listOf(\n", "\n)") { "TowerGeo.P(${it.lat}, ${it.lng})" })
        }
        if (on) breadcrumbs.clear()
        _state.update { it.copy(recordingRoute = on) }
    }

    // -------------------------------------------------------------------------------------- queue

    private fun recomputeQueue() {
        val q = QueueAggregator.summarize(_queueRaw.value, clock.now())
        val s = _state.value
        if (s.online && s.status == ShuttleStatus.AT_TOWER && s.tower != null) {
            val other = s.tower.other
            val before = prevQueue.at(other).total
            val now = q.at(other).total
            if (now > before) _alerts.tryEmit(DriverAlert.NewWaiting(other, now))
        }
        prevQueue = q
        _queue.value = q
    }

    // ------------------------------------------------------------------------------------- writes

    /** Queue a partial state write; flushed at most every 3 s (or now if [immediate]). */
    private fun publish(fields: Map<String, Any?>, immediate: Boolean = false) {
        synchronized(pending) { pending.putAll(fields) }
        if (immediate) flush()
    }

    private fun flush() {
        val m = synchronized(pending) { if (pending.isEmpty()) return; HashMap(pending).also { pending.clear() } }
        lastWriteMs = System.currentTimeMillis()
        _state.update { it.copy(pendingWrites = true) }
        // fire-and-forget: offline writes are queued by Firebase and sent when the connection is back
        scope.launch {
            runCatching { repo.updateState(m) }
                .onSuccess { _state.update { it.copy(lastSyncMs = System.currentTimeMillis(), pendingWrites = false, error = null) } }
                .onFailure { Log.w(TAG, "state write failed", it); fail("Can't save to server: ${it.message}") }
        }
    }

    private suspend fun writerLoop() {
        while (scope.isActive) {
            delay(1_000)
            val since = System.currentTimeMillis() - lastWriteMs
            val hasPending = synchronized(pending) { pending.isNotEmpty() }
            when {
                hasPending && since >= WRITE_EVERY_MS -> flush()
                _state.value.online && since >= HEARTBEAT_MS -> publish(mapOf("connected" to true), immediate = true)
            }
        }
    }
}
