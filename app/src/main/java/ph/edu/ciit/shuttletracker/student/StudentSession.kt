package ph.edu.ciit.shuttletracker.student

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.data.Fix
import ph.edu.ciit.shuttletracker.data.LocationProvider
import ph.edu.ciit.shuttletracker.data.Notifier
import ph.edu.ciit.shuttletracker.data.Prefs
import ph.edu.ciit.shuttletracker.data.ShuttleRepository
import ph.edu.ciit.shuttletracker.domain.BoardingDetector
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.QueueAggregator
import ph.edu.ciit.shuttletracker.domain.QueueEntry
import ph.edu.ciit.shuttletracker.domain.QueueStatus
import ph.edu.ciit.shuttletracker.domain.QueueSummary
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.ShuttleEvent
import ph.edu.ciit.shuttletracker.domain.ShuttleState
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo

data class ArrivedInfo(val left: Tower, val arrived: Tower, val rideSec: Int?)

data class StudentState(
    val loaded: Boolean = false,
    val pickup: Tower? = null,
    /** Tower my GPS says I'm at (within 90 m), on-device only. */
    val gpsTower: Tower? = null,
    val lastFix: Fix? = null,
    /** null = not in the queue. */
    val waiting: QueueStatus? = null,
    val onBoard: Boolean = false,
    val boardedAtMs: Long? = null,
    val arrived: ArrivedInfo? = null,
    val missed: Boolean = false,
    val connected: Boolean = true,
    val error: String? = null,
    /** Last driver message for my tower (shown as the reason for delay / full). */
    val lastEvent: ShuttleEvent? = null,
) {
    val destination: Tower? get() = pickup?.other
    val active: Boolean get() = waiting != null || onBoard
}

/**
 * Student live logic: pickup tower, "I'm waiting" queue entry (idempotent, heartbeat, onDisconnect), boarding
 * and arrival detection on the phone, missed-shuttle detection, alerts (driver events + "Head down now").
 * Student location never leaves the phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StudentSession(
    private val repo: ShuttleRepository,
    private val prefs: Prefs,
    private val location: LocationProvider,
    private val notifier: Notifier,
    private val scope: CoroutineScope,
    private val uid: () -> String?,
) {
    companion object { const val HEARTBEAT_MS = 60_000L }

    private val clock get() = repo.clock
    private val _state = MutableStateFlow(StudentState())
    val state: StateFlow<StudentState> = _state.asStateFlow()
    private val _shuttle = MutableStateFlow<ShuttleState?>(null)
    val shuttle: StateFlow<ShuttleState?> = _shuttle.asStateFlow()
    private val _queueRaw = MutableStateFlow<List<QueueEntry>>(emptyList())
    private val _queue = MutableStateFlow(QueueSummary())
    val queue: StateFlow<QueueSummary> = _queue.asStateFlow()
    private val _schedule = MutableStateFlow(ScheduleEngine.DEFAULT)
    val schedule: StateFlow<Schedule> = _schedule.asStateFlow()
    private val _counters = MutableStateFlow(DailyCounters())
    val counters: StateFlow<DailyCounters> = _counters.asStateFlow()

    /** UI visible: run low-power location to know which tower I'm at. */
    private val uiVisible = MutableStateFlow(false)
    private val jobs = mutableListOf<Job>()
    private var heartbeatJob: Job? = null
    private val boarding = BoardingDetector()
    private var prevShuttle: ShuttleState? = null
    private var lastVerdict: EtaCalculator.Verdict? = null
    private val sessionStart = System.currentTimeMillis()

    val rideSec: Int get() = EtaCalculator.rideSec(_counters.value.avgRideSec)
    val dwellSec: Int get() = EtaCalculator.dwellSec(_counters.value.avgDwellSec)

    fun start() {
        if (jobs.isNotEmpty()) return
        jobs += scope.launch { restore() }
        jobs += scope.launch {
            repo.state().catch { e -> _state.update { it.copy(error = "Can't reach server") } }.collect { s ->
                onShuttle(s); _state.update { it.copy(error = null) }
            }
        }
        jobs += scope.launch { repo.queue().catch { }.collect { _queueRaw.value = it; recomputeQueue() } }
        jobs += scope.launch { while (isActive) { delay(15_000); recomputeQueue() } }
        jobs += scope.launch { repo.schedule().catch { }.collect { _schedule.value = it } }
        jobs += scope.launch {
            repo.connected().catch { }.collect { c ->
                _state.update { it.copy(connected = c) }
                val me = uid(); val st = _state.value
                if (c && me != null && st.waiting != null && st.pickup != null) {
                    // after a reconnect: re-arm onDisconnect and re-assert the entry
                    repo.armQueueDisconnect(me)
                    runCatching { repo.joinQueue(me, st.pickup, st.waiting, keepSince = true) }
                }
            }
        }
        val dateKeys = flow { while (true) { emit(ScheduleEngine.dateKey(clock.now())); delay(30_000) } }.distinctUntilChanged()
        jobs += scope.launch { dateKeys.flatMapLatest { repo.counters(it) }.catch { }.collect { _counters.value = it } }
        // announcements since this app session started (unique ids, so every one fires)
        jobs += scope.launch {
            delay(1_500) // let the server clock offset arrive
            repo.events(clock.now() - 60_000).catch { }.collect(::onEvent)
        }
        // location: GPS while waiting / on board (the service keeps the process alive), balanced while the UI is open
        jobs += scope.launch {
            combine(uiVisible, _state.map { it.active to it.onBoard }.distinctUntilChanged(), _shuttle.map { nearMe(it) }.distinctUntilChanged()) { vis, (active, onBoard), near ->
                when {
                    onBoard || (active && near) -> 1   // high accuracy
                    active || vis -> 2                 // balanced
                    else -> 0
                }
            }.distinctUntilChanged().flatMapLatest { mode ->
                when (mode) {
                    1 -> location.updates(highAccuracy = true, intervalMs = 4_000)
                    2 -> location.updates(highAccuracy = false, intervalMs = 10_000)
                    else -> emptyFlow()
                }
            }.catch { }.collect(::onFix)
        }
        // verdict watcher: "Head down now" alert at the moment it flips
        jobs += scope.launch { while (isActive) { checkVerdict(); delay(5_000) } }
    }

    fun stop() {
        jobs.forEach { it.cancel() }; jobs.clear()
        heartbeatJob?.cancel(); heartbeatJob = null
        _state.value = StudentState()
    }

    fun setUiVisible(v: Boolean) { uiVisible.value = v }

    /** Restore the waiting session after rotation / process death from my own queue entry. */
    private suspend fun restore() {
        val me = uid() ?: return
        val e = runCatching { repo.readQueueEntry(me) }.getOrNull()
        if (e != null && clock.now() - e.lastSeen <= QueueAggregator.STALE_AFTER_MS) {
            _state.update { it.copy(loaded = true, pickup = e.tower, waiting = e.status) }
            repo.armQueueDisconnect(me)
            startHeartbeat()
        } else {
            _state.update { it.copy(loaded = true) }
        }
    }

    // ---------------------------------------------------------------------------------- actions

    fun setPickup(t: Tower) {
        val st = _state.value
        if (st.pickup == t) return
        _state.update { it.copy(pickup = t, missed = false, arrived = null) }
        // changing tower while in the queue moves the entry (still one entry per uid)
        if (st.waiting != null) notifyWaiting()
        lastVerdict = null
    }

    /**
     * "Notify Driver: I'm waiting". No cooldown: press, cancel and press again as often as you like. The entry is
     * keyed by uid, so the driver never sees duplicates.
     */
    fun notifyWaiting() {
        val me = uid() ?: return
        val t = _state.value.pickup ?: return
        val status = if (_state.value.gpsTower == t) QueueStatus.WAITING else (_state.value.waiting ?: QueueStatus.COMING)
        _state.update { it.copy(waiting = status, missed = false, arrived = null) }
        repo.armQueueDisconnect(me)
        scope.launch { runCatching { repo.joinQueue(me, t, status, keepSince = true) }.onFailure { offlineNote() } }
        startHeartbeat()
    }

    /** "I'm here" (downstairs at the pickup). */
    fun imHere() {
        val me = uid() ?: return
        val t = _state.value.pickup ?: return
        _state.update { it.copy(waiting = QueueStatus.WAITING) }
        scope.launch { runCatching { repo.joinQueue(me, t, QueueStatus.WAITING, keepSince = true) }.onFailure { offlineNote() } }
    }

    fun cancelWaiting() {
        val me = uid() ?: return
        heartbeatJob?.cancel(); heartbeatJob = null
        _state.update { it.copy(waiting = null) }
        scope.launch { runCatching { repo.leaveQueue(me) }.onFailure { offlineNote() } }
    }

    /** "I'm boarding" (fallback) or detected on board: leaves the queue and tells the driver's seat counter. */
    fun imBoarding() {
        val me = uid() ?: return
        val t = _state.value.pickup ?: return
        heartbeatJob?.cancel(); heartbeatJob = null
        _state.update { it.copy(onBoard = true, boardedAtMs = clock.now(), waiting = null, missed = false) }
        scope.launch {
            runCatching { repo.leaveQueue(me) }
            runCatching { repo.reportBoarding(me, t) }
        }
    }

    /** "I'm not on the shuttle" (wrong detection). */
    fun notOnBoard() { _state.update { it.copy(onBoard = false, boardedAtMs = null) }; boarding.reset() }

    fun closeArrived() {
        val dest = _state.value.arrived?.arrived
        _state.update { it.copy(arrived = null, onBoard = false, boardedAtMs = null, pickup = dest ?: it.pickup) }
    }

    private fun offlineNote() = _state.update { it.copy(error = "Offline: will send when back online") }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(HEARTBEAT_MS)
                val me = uid() ?: break
                if (_state.value.waiting == null) break
                runCatching { repo.heartbeatQueue(me) }
            }
        }
    }

    // ------------------------------------------------------------------------------- live inputs

    private fun nearMe(s: ShuttleState?): Boolean {
        val p = _state.value.pickup ?: return false
        return s?.status == ShuttleStatus.EN_ROUTE && s.toTower == p && (s.etaToDestSec ?: 999) < 150 ||
            (s?.status == ShuttleStatus.AT_TOWER && s.tower == p)
    }

    private fun recomputeQueue() { _queue.value = QueueAggregator.summarize(_queueRaw.value, clock.now()) }

    private fun onShuttle(s: ShuttleState?) {
        val prev = prevShuttle
        prevShuttle = s
        _shuttle.value = s
        val st = _state.value
        val p = st.pickup ?: return
        // missed: it left my tower while I was still "coming" / waiting and not on board
        if (prev?.status == ShuttleStatus.AT_TOWER && prev.tower == p && s?.status == ShuttleStatus.EN_ROUTE && s.tower == p &&
            st.waiting != null && !st.onBoard) {
            _state.update { it.copy(missed = true) }
            if (notifier.canPost()) notifier.alert("You missed this shuttle", "Stay in the queue, the driver still sees you for the next trip.")
        }
        if (s?.status == ShuttleStatus.AT_TOWER && s.tower == p && st.missed) _state.update { it.copy(missed = false) }
        // arrival: I'm on board and the shuttle is now at my destination
        if (st.onBoard && s?.status == ShuttleStatus.AT_TOWER && s.tower == p.other) {
            val ride = st.boardedAtMs?.let { b -> s.arrivedAtMs?.let { ((it - (prev?.departedAtMs ?: b)) / 1000).toInt() } }
            arrive(ride)
        }
    }

    private fun arrive(rideSec: Int?) {
        val st = _state.value
        val from = st.pickup ?: return
        if (st.arrived != null) return
        _state.update { it.copy(arrived = ArrivedInfo(from, from.other, rideSec?.coerceAtLeast(0)), onBoard = false) }
        if (notifier.canPost()) notifier.alert("You have arrived", "Welcome to ${from.other.label}")
    }

    private fun onFix(fix: Fix) {
        val gt = TowerGeo.towerAt(fix.p)
        _state.update { it.copy(lastFix = fix, gpsTower = gt) }
        val st = _state.value
        // auto "waiting now" when GPS shows me at the pickup
        if (st.waiting == QueueStatus.COMING && gt != null && gt == st.pickup) imHere()
        if (st.waiting != null && !st.onBoard && boarding.onFix(fix.p, fix.speed, fix.accuracy, _shuttle.value)) imBoarding()
        if (st.onBoard && st.destination != null && TowerGeo.meters(fix.p, TowerGeo.of(st.destination!!)) < TowerGeo.ARRIVE_RADIUS_M) {
            val ride = st.boardedAtMs?.let { ((clock.now() - it) / 1000).toInt() }
            arrive(ride)
        }
    }

    private fun onEvent(e: ShuttleEvent) {
        if (prefs.eventSeen(e.id)) return
        val st = _state.value
        if (!e.target.matches(st.pickup)) return
        prefs.markEventSeen(e.id)
        _state.update { it.copy(lastEvent = e) }
        // pop a notification only for students who are actually waiting / riding (no spam for idle viewers)
        if (!st.active && e.type != EventType.MESSAGE) return
        val title = when (e.type) {
            EventType.ON_THE_WAY -> "Shuttle is on the way"
            EventType.ARRIVING -> "Shuttle arriving in 1 min"
            EventType.ARRIVED -> "Shuttle is here"
            EventType.DELAYED -> "Shuttle delayed"
            EventType.VAN_FULL -> "Van is full"
            EventType.MESSAGE -> "Message from the driver"
        }
        notifier.alert(title, e.text)
    }

    private fun checkVerdict() {
        val st = _state.value
        val p = st.pickup ?: return
        if (st.waiting == null || st.onBoard) { lastVerdict = null; return }
        val eta = EtaCalculator.compute(_shuttle.value, p, clock.now(), rideSec, dwellSec, _schedule.value)
        val v = EtaCalculator.verdict(eta, prefs.student.value.walkDownMin * 60, st.missed).verdict
        if (v == EtaCalculator.Verdict.HEAD_DOWN && lastVerdict == EtaCalculator.Verdict.STAY_INSIDE && st.waiting == QueueStatus.COMING) {
            notifier.alert("Head down now", "Shuttle reaches ${p.short} in ${EtaCalculator.etaText(eta.etaSec)}. Are you downstairs? Tap \"I'm here\".")
        }
        if (v != EtaCalculator.Verdict.NO_SHUTTLE) lastVerdict = v
    }
}
