package ph.edu.ciit.shuttletracker.domain

/**
 * "Leave now or wait?" advice for the driver while dwelling at a tower. The verdict is advice only.
 * Every threshold is here; tune them freely.
 */
object DispatchRules {
    /** Never advise holding longer than this when someone waits at the other tower. */
    const val MAX_DWELL_SEC = 240
    /** If anyone has waited at the other tower this long, say leave now. */
    const val FORCE_LEAVE_OTHER_WAIT_SEC = 300
    /** Wait this long for "coming" students at the current tower. */
    const val GRACE_FOR_COMING_SEC = 90
    /** Nobody anywhere and past schedule: after this long idle, advise leaving on schedule anyway. */
    const val IDLE_LIMIT_SEC = 600

    enum class Verdict { LEAVE_NOW, LEAVE_FULL, WAIT, HOLD_SCHEDULE }

    data class Advice(val verdict: Verdict, val reason: String, val maxWaitRemainingSec: Int? = null) {
        val title: String get() = when (verdict) {
            Verdict.LEAVE_NOW -> "Leave now"
            Verdict.LEAVE_FULL -> "Leave now, van full"
            Verdict.WAIT -> maxWaitRemainingSec?.let { "Wait up to ${fmt(it)}" } ?: "Wait, boarding"
            Verdict.HOLD_SCHEDULE -> "Hold for schedule"
        }
    }

    data class Input(
        val here: Tower,
        val seatsTaken: Int,
        val capacity: Int,
        val queue: QueueSummary,
        /** Server ms the shuttle arrived at [here]. */
        val arrivedAtMs: Long,
        /** Scheduled (or driver-edited expected) departure for this dwell. */
        val departureMs: Long?,
        val nowMs: Long,
    )

    private fun students(n: Int) = if (n == 1) "1 student" else "$n students"
    private fun fmt(sec: Int): String = if (sec >= 60) "${(sec + 59) / 60} min" else "$sec s"
    private fun minText(sec: Int) = if (sec < 90) "$sec s" else "${(sec + 30) / 60} min"

    /** Rules evaluated in order; first match wins. */
    fun advise(i: Input): Advice {
        val there = i.here.other
        val qHere = i.queue.at(i.here)
        val qThere = i.queue.at(there)
        val dwell = ((i.nowMs - i.arrivedAtMs) / 1000).toInt().coerceAtLeast(0)
        val oldestThere = qThere.oldestWaitSec(i.nowMs) ?: 0

        // 1. van full
        if (i.seatsTaken >= i.capacity) return Advice(Verdict.LEAVE_FULL, "All ${i.capacity} seats taken")

        // 2. someone has waited too long at the other tower
        if (qThere.total > 0 && oldestThere >= FORCE_LEAVE_OTHER_WAIT_SEC) {
            return Advice(Verdict.LEAVE_NOW,
                "${students(qThere.total)} at ${there.short}, oldest waiting ${minText(oldestThere)}")
        }

        // 3. waiting there, nobody here
        if (qThere.total > 0 && qHere.total == 0) {
            return Advice(Verdict.LEAVE_NOW, "${students(qThere.total)} waiting at ${there.short}, none here")
        }

        // 4. students coming here (or at the stop), none at the other tower
        if (qHere.total > 0 && qThere.total == 0) {
            if (qHere.coming > 0) {
                val start = maxOf(i.arrivedAtMs, qHere.oldestSince ?: i.arrivedAtMs)
                val left = GRACE_FOR_COMING_SEC - ((i.nowMs - start) / 1000).toInt()
                return if (left > 0) Advice(Verdict.WAIT, "${students(qHere.coming)} heading down here", left)
                else Advice(Verdict.LEAVE_NOW, "Waited ${GRACE_FOR_COMING_SEC} s for students coming down")
            }
            val left = (MAX_DWELL_SEC - dwell).coerceAtLeast(0)
            return if (left > 0) Advice(Verdict.WAIT, "Board the ${students(qHere.waiting)} waiting here", left)
            else Advice(Verdict.LEAVE_NOW, "Boarding has taken ${minText(dwell)}")
        }

        // 5. waiting at both towers
        if (qHere.total > 0 && qThere.total > 0) {
            val left = (MAX_DWELL_SEC - dwell).coerceAtMost(FORCE_LEAVE_OTHER_WAIT_SEC - oldestThere)
            return if (left > 0) Advice(Verdict.WAIT,
                "Board ${students(qHere.total)} here, ${qThere.total} waiting at ${there.short}", left)
            else Advice(Verdict.LEAVE_NOW, "${students(qThere.total)} waiting at ${there.short}")
        }

        // 6. nobody anywhere
        val dep = i.departureMs
        if (dep == null) return Advice(Verdict.HOLD_SCHEDULE, "Nobody waiting · no more scheduled trips today")
        val untilDep = ((dep - i.nowMs) / 1000).toInt()
        if (untilDep > 0) {
            return Advice(Verdict.HOLD_SCHEDULE,
                "Nobody waiting · scheduled ${ScheduleEngine.formatTime(dep)}", untilDep)
        }
        val idle = -untilDep
        return if (idle < IDLE_LIMIT_SEC) Advice(Verdict.HOLD_SCHEDULE,
            "Past ${ScheduleEngine.formatTime(dep)} · leave when someone appears", IDLE_LIMIT_SEC - idle)
        else Advice(Verdict.LEAVE_NOW, "Idle ${minText(idle)} past schedule, run the trip")
    }
}
