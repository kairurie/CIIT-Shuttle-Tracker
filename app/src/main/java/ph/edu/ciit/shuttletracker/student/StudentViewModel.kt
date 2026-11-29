package ph.edu.ciit.shuttletracker.student

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.data.Prefs
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.EtaSmoother
import ph.edu.ciit.shuttletracker.domain.Freshness
import ph.edu.ciit.shuttletracker.domain.Liveness
import ph.edu.ciit.shuttletracker.domain.QueueSummary
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.ShuttleState
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.service.StudentWaitService

/** Everything the student screens draw (recomputed every second from session + clock). */
data class StudentUi(
    val st: StudentState = StudentState(),
    val shuttle: ShuttleState? = null,
    val queue: QueueSummary = QueueSummary(),
    val schedule: Schedule = ScheduleEngine.DEFAULT,
    val counters: DailyCounters = DailyCounters(),
    val settings: Prefs.StudentSettings = Prefs.StudentSettings(),
    val now: Long = System.currentTimeMillis(),
    val eta: EtaCalculator.Eta? = null,
    /** Smoothed seconds for the big number. */
    val etaShown: Int? = null,
    val verdict: EtaCalculator.VerdictResult? = null,
    val plan: EtaCalculator.ClassPlan? = null,
    val rideSec: Int = EtaCalculator.MIN_RIDE_SEC,
) {
    val freshness: Freshness get() = Liveness.freshness(shuttle, now)
    val freshLabel: String get() = Liveness.label(shuttle, now)
    val online: Boolean get() = freshness != Freshness.OFFLINE
    /** "Trip N today": the trip in progress, or the next one while dwelling. */
    val tripNumber: Int get() = shuttle?.tripNumber ?: (counters.completed + 1)
    val walkHintSec: Int get() = TowerGeo.walkSec()
}

class StudentViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = (app as ShuttleApp).graph
    val session: StudentSession? = graph.student
    val prefs = graph.prefs
    private val smoother = EtaSmoother()

    private val ticker = flow { while (true) { emit(graph.repo?.clock?.now() ?: System.currentTimeMillis()); delay(1_000) } }

    val ui: StateFlow<StudentUi> = session?.let { ss ->
        combine(ss.state, ss.shuttle, ss.queue, ss.schedule, ss.counters) { st, sh, q, sc, c -> StudentUi(st, sh, q, sc, c) }
            .combine(prefs.student) { u, set -> u.copy(settings = set) }
            .combine(ticker) { u, now -> compute(u.copy(now = now), ss) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudentUi())
    } ?: MutableStateFlow(StudentUi())

    private fun compute(u: StudentUi, ss: StudentSession): StudentUi {
        val p = u.st.pickup ?: return u
        val ride = ss.rideSec
        val dwell = ss.dwellSec
        val eta = EtaCalculator.compute(u.shuttle, p, u.now, ride, dwell, u.schedule)
        val shown = smoother.smooth(eta.etaSec, eta.situation, u.now)
        val verdict = EtaCalculator.verdict(eta.copy(etaSec = shown ?: eta.etaSec), u.settings.walkDownMin * 60, u.st.missed)
        val plan = u.settings.classMinute?.let { cm ->
            val classMs = ScheduleEngine.atMinute(u.now, cm)
            if (classMs < u.now) null
            else EtaCalculator.planClass(eta, u.now, ride, dwell, ScheduleEngine.headwaySec(u.schedule, p, u.now), classMs, TowerGeo.walkSec())
        }
        return u.copy(eta = eta, etaShown = shown, verdict = verdict, plan = plan, rideSec = ride)
    }

    fun setVisible(v: Boolean) = session?.setUiVisible(v)
    fun setPickup(t: Tower) = session?.setPickup(t)

    fun notifyWaiting() {
        session?.notifyWaiting()
        StudentWaitService.start(getApplication())
    }

    fun imHere() = session?.imHere()
    fun cancelWaiting() = session?.cancelWaiting()
    fun imBoarding() { session?.imBoarding(); StudentWaitService.start(getApplication()) }
    fun notOnBoard() = session?.notOnBoard()
    fun closeArrived() = session?.closeArrived()

    /** Restart the service after process death if the restored session is still active. */
    fun syncService() { if (session?.state?.value?.active == true) StudentWaitService.start(getApplication()) }

    fun setWalkDown(min: Int) = prefs.updateStudent { it.copy(walkDownMin = min) }
    fun setClass(minute: Int?, tower: Tower?) = prefs.updateStudent { it.copy(classMinute = minute, classTower = tower) }
    fun onboardingSeen() = prefs.updateStudent { it.copy(onboardingSeen = true) }

    /** True when the shuttle state says it's at my pickup (for the drawn map marker). */
    fun shuttleAtTower(s: ShuttleState?): Tower? = if (s?.status == ShuttleStatus.AT_TOWER) s.tower else null
}
