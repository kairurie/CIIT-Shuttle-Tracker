package ph.edu.ciit.shuttletracker.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * Live ETA of the shuttle to MY pickup tower, plus the "go now or wait?" verdict and the class planner.
 * Pure Kotlin: every input is passed in (state, schedule, server-corrected `now`), so it is unit-tested.
 */
object EtaCalculator {
    /** Extra margin on top of the student's "time to get downstairs". */
    const val WALK_BUFFER_SEC = 60
    /** Dwell used until enough real dwell times are recorded. */
    const val DEFAULT_DWELL_SEC = 120
    /** A ride is never shorter than this, even if the towers were closer. */
    const val MIN_RIDE_SEC = 45
    /** Shuttle speed used when no ride has been measured yet (m/s, ~14 km/h on campus). */
    const val FALLBACK_SPEED_MS = 4.0
    /** Time to load passengers once the shuttle is at my tower. */
    const val BOARDING_ALLOWANCE_SEC = 30
    /** Published data older than this makes the ETA low-confidence. */
    const val LOW_CONFIDENCE_AFTER_MS = Liveness.STALE_AFTER_MS

    enum class Situation { HERE, COMING_TO_ME, AT_OTHER, HEADING_AWAY, OFFLINE, NO_SERVICE }

    data class Eta(
        val situation: Situation,
        /** Seconds until the shuttle is at my tower; null = unknown (no more trips today). */
        val etaSec: Int?,
        /** When the shuttle is here: seconds until it is expected to leave. */
        val departsInSec: Int? = null,
        val message: String,
        val lowConfidence: Boolean = false,
        /** For OFFLINE: the next scheduled departure from my tower (server ms). */
        val nextScheduledMs: Long? = null,
    )

    /** Measured average ride, else route length / fallback speed, never below [MIN_RIDE_SEC]. */
    fun rideSec(measuredAvgSec: Int?): Int {
        if (measuredAvgSec != null && measuredAvgSec > 0) return max(MIN_RIDE_SEC, measuredAvgSec)
        val len = RouteGeo.length(RouteGeo.path(Tower.INTERWEAVE, Tower.GLITCH))
        return max(MIN_RIDE_SEC, (len / FALLBACK_SPEED_MS).toInt())
    }

    fun dwellSec(measuredAvgSec: Int?): Int = measuredAvgSec?.takeIf { it > 0 } ?: DEFAULT_DWELL_SEC

    private fun mins(sec: Int) = max(1, (sec + 59) / 60)

    fun compute(
        state: ShuttleState?,
        pickup: Tower,
        nowMs: Long,
        rideSec: Int,
        dwellSec: Int,
        schedule: Schedule,
    ): Eta {
        val fresh = Liveness.freshness(state, nowMs)
        if (state == null || fresh == Freshness.OFFLINE) {
            if (!ScheduleEngine.isServiceDay(schedule, nowMs)) {
                return Eta(Situation.NO_SERVICE, null, message = "The shuttle is not running today")
            }
            val next = ScheduleEngine.nextDeparture(schedule, pickup, nowMs)
            return if (next == null) Eta(Situation.OFFLINE, null, message = "No more trips today")
            else Eta(
                Situation.OFFLINE, ((next - nowMs) / 1000).toInt(),
                message = "No shuttle running. Next trip at ${ScheduleEngine.formatTime(next)}",
                lowConfidence = true, nextScheduledMs = next,
            )
        }
        val low = nowMs - state.updatedAt > LOW_CONFIDENCE_AFTER_MS
        val other = pickup.other
        val expectedDep = state.expectedDepartureMs ?: state.scheduledDepartureMs
            ?: state.arrivedAtMs?.let { it + dwellSec * 1000L }
        return when {
            state.status == ShuttleStatus.AT_TOWER && state.tower == pickup -> {
                val dep = expectedDep?.let { ((it - nowMs) / 1000).toInt().coerceAtLeast(0) }
                Eta(Situation.HERE, 0, dep,
                    if (dep != null && dep > 0) "Shuttle is here, boarding · leaves in about ${mins(dep)} min"
                    else "Shuttle is here, boarding", low)
            }
            state.status == ShuttleStatus.EN_ROUTE && state.toTower == pickup -> {
                val eta = state.etaToDestSec ?: rideSec
                Eta(Situation.COMING_TO_ME, eta.coerceAtLeast(0), message = "Shuttle is on the way", lowConfidence = low)
            }
            state.status == ShuttleStatus.AT_TOWER && state.tower == other -> {
                val wait = expectedDep?.let { ((it - nowMs) / 1000).toInt().coerceAtLeast(0) } ?: dwellSec
                Eta(Situation.AT_OTHER, wait + rideSec,
                    message = if (wait > 0) "Shuttle is at ${other.short}, expected to leave in about ${mins(wait)} min"
                    else "Shuttle is at ${other.short}, leaving soon", lowConfidence = low)
            }
            state.status == ShuttleStatus.EN_ROUTE && state.toTower == other -> {
                val eta = (state.etaToDestSec ?: rideSec).coerceAtLeast(0) + dwellSec + rideSec
                Eta(Situation.HEADING_AWAY, eta, message = "Shuttle is heading to ${other.short} first", lowConfidence = low)
            }
            else -> Eta(Situation.OFFLINE, null, message = "Shuttle status unknown", lowConfidence = true)
        }
    }

    // ------------------------------------------------------------------------------------- verdict

    enum class Verdict { STAY_INSIDE, HEAD_DOWN, BOARD_NOW, MISSED, NO_SHUTTLE }

    data class VerdictResult(val verdict: Verdict, val text: String, val minutes: Int? = null)

    /**
     * Head down when ETA <= walk-down + buffer; stay inside otherwise; "board now" when the shuttle is at my tower;
     * "missed" when it left while I was still coming.
     */
    fun verdict(eta: Eta, walkDownSec: Int, missed: Boolean): VerdictResult {
        if (missed && eta.situation != Situation.HERE) {
            val n = eta.etaSec?.let(::mins)
            return VerdictResult(Verdict.MISSED, if (n != null) "Missed it, next shuttle in about $n min" else "Missed it", n)
        }
        return when (eta.situation) {
            Situation.HERE -> VerdictResult(Verdict.BOARD_NOW, "Shuttle is here, board now")
            Situation.OFFLINE, Situation.NO_SERVICE -> VerdictResult(Verdict.NO_SHUTTLE, eta.message)
            else -> {
                val e = eta.etaSec ?: return VerdictResult(Verdict.NO_SHUTTLE, eta.message)
                val lead = walkDownSec + WALK_BUFFER_SEC
                if (e <= lead) VerdictResult(Verdict.HEAD_DOWN, "Head down now")
                else {
                    val n = mins(e - lead)
                    VerdictResult(Verdict.STAY_INSIDE, "Stay inside, about $n more min", n)
                }
            }
        }
    }

    // --------------------------------------------------------------------------------- class planner

    data class ClassPlan(
        val arriveNextMs: Long,
        val arriveAfterMs: Long?,
        val classMs: Long,
        /** Minutes to spare (negative = late) with the next shuttle. */
        val spareMin: Int,
        val spareAfterMin: Int?,
        val headline: String,
        val walkHint: String?,
    )

    fun planClass(
        eta: Eta, nowMs: Long, rideSec: Int, dwellSec: Int, headwaySec: Int?, classMs: Long, walkSec: Int,
    ): ClassPlan? {
        val e = when (eta.situation) {
            Situation.HERE -> eta.departsInSec ?: 0
            else -> eta.etaSec ?: return null
        }
        val toDest = e + BOARDING_ALLOWANCE_SEC + rideSec
        val arrive = nowMs + toDest * 1000L
        val gap = headwaySec ?: (rideSec * 2 + dwellSec)
        val arrive2 = arrive + gap * 1000L
        fun spare(a: Long) = Math.floorDiv(classMs - a, 60_000L).toInt()
        val s1 = spare(arrive)
        val s2 = spare(arrive2)
        val at = ScheduleEngine.formatTime(arrive)
        val cl = ScheduleEngine.formatTime(classMs)
        val headline = when {
            s1 >= 0 && s2 >= 0 -> "You'd arrive $at, class at $cl. $s1 min to spare. The one after also works."
            s1 >= 0 -> "You'd arrive $at, class at $cl. $s1 min to spare. Take this one."
            else -> "You'd be ${abs(s1)} min late (arrive $at, class at $cl). Leave now."
        }
        val walkHint = if (toDest > walkSec) "Walking takes about ${mins(walkSec)} min" else null
        return ClassPlan(arrive, arrive2, classMs, s1, s2, headline, walkHint)
    }

    fun etaText(sec: Int?): String = when {
        sec == null -> "—"
        sec <= 0 -> "Now"
        sec < 60 -> "<1 min"
        else -> "${(sec + 59) / 60} min"
    }
}

/**
 * Smooths ETA updates so the big number counts down steadily: between updates it decreases with time, a new
 * value is blended in, and tiny increases (< [jitterSec]) are ignored. A change of situation resets it.
 */
class EtaSmoother(private val alpha: Double = 0.35, private val jitterSec: Int = 15) {
    private var lastSec: Double? = null
    private var lastMs = 0L
    private var lastSituation: EtaCalculator.Situation? = null

    fun reset() { lastSec = null; lastSituation = null }

    fun smooth(raw: Int?, situation: EtaCalculator.Situation, nowMs: Long): Int? {
        if (raw == null) { reset(); return null }
        val prev = lastSec
        if (prev == null || situation != lastSituation) {
            lastSec = raw.toDouble(); lastMs = nowMs; lastSituation = situation
            return raw
        }
        val predicted = (prev - (nowMs - lastMs) / 1000.0).coerceAtLeast(0.0)
        var next = predicted + alpha * (raw - predicted)
        if (next > predicted && next - predicted < jitterSec) next = predicted
        // big jumps (e.g. driver edited departure) are taken at once
        if (abs(raw - predicted) > 180) next = raw.toDouble()
        lastSec = next; lastMs = nowMs
        return ceil(next).toInt()
    }
}
