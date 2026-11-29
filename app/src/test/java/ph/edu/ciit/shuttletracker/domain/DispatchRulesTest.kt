package ph.edu.ciit.shuttletracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.edu.ciit.shuttletracker.domain.DispatchRules.Verdict

class DispatchRulesTest {
    private val now = monday(10, 0)

    private fun input(
        here: TowerQueue = TowerQueue(), there: TowerQueue = TowerQueue(), seats: Int = 0,
        arrivedAgoSec: Int = 30, departure: Long? = now + 10 * 60_000,
    ) = DispatchRules.Input(
        here = Tower.INTERWEAVE, seatsTaken = seats, capacity = 16,
        queue = QueueSummary(interweave = here, glitch = there),
        arrivedAtMs = now - arrivedAgoSec * 1000L, departureMs = departure, nowMs = now,
    )

    @Test fun rule1_vanFull() {
        val a = DispatchRules.advise(input(seats = 16, here = TowerQueue(coming = 3)))
        assertEquals(Verdict.LEAVE_FULL, a.verdict)
    }

    @Test fun rule2_otherTowerWaitedTooLong() {
        val a = DispatchRules.advise(input(here = TowerQueue(coming = 2, oldestSince = now - 10_000),
            there = TowerQueue(waiting = 1, oldestSince = now - 300_000)))
        assertEquals(Verdict.LEAVE_NOW, a.verdict)
        assertTrue(a.reason, a.reason.contains("oldest waiting"))
    }

    @Test fun rule2_boundaryJustBelow_isNotForced() {
        val a = DispatchRules.advise(input(here = TowerQueue(coming = 2, oldestSince = now - 10_000),
            there = TowerQueue(waiting = 1, oldestSince = now - 299_000)))
        assertEquals(Verdict.WAIT, a.verdict)
    }

    @Test fun rule3_waitingThereNoneHere() {
        val a = DispatchRules.advise(input(there = TowerQueue(waiting = 1, oldestSince = now - 5_000)))
        assertEquals(Verdict.LEAVE_NOW, a.verdict)
        assertEquals("1 student waiting at Glitch Tower, none here", a.reason)
    }

    @Test fun rule4_comingHere_countdownThenLeave() {
        val a = DispatchRules.advise(input(here = TowerQueue(coming = 2, oldestSince = now - 30_000)))
        assertEquals(Verdict.WAIT, a.verdict)
        assertEquals(60, a.maxWaitRemainingSec)
        val b = DispatchRules.advise(input(here = TowerQueue(coming = 2, oldestSince = now - 90_000), arrivedAgoSec = 200))
        assertEquals(Verdict.LEAVE_NOW, b.verdict)
    }

    @Test fun rule5_bothTowers_waitBrieflyThenLeave() {
        val a = DispatchRules.advise(input(here = TowerQueue(waiting = 1, oldestSince = now - 10_000),
            there = TowerQueue(waiting = 1, oldestSince = now - 60_000), arrivedAgoSec = 60))
        assertEquals(Verdict.WAIT, a.verdict)
        val b = DispatchRules.advise(input(here = TowerQueue(waiting = 1, oldestSince = now - 10_000),
            there = TowerQueue(waiting = 1, oldestSince = now - 60_000), arrivedAgoSec = 240))
        assertEquals(Verdict.LEAVE_NOW, b.verdict)
    }

    @Test fun rule6_nobody_holdForSchedule() {
        val a = DispatchRules.advise(input())
        assertEquals(Verdict.HOLD_SCHEDULE, a.verdict)
        assertEquals(600, a.maxWaitRemainingSec)
    }

    @Test fun rule6_pastSchedule_idleLimit() {
        val a = DispatchRules.advise(input(departure = now - 60_000))
        assertEquals(Verdict.HOLD_SCHEDULE, a.verdict)
        val b = DispatchRules.advise(input(departure = now - DispatchRules.IDLE_LIMIT_SEC * 1000L))
        assertEquals(Verdict.LEAVE_NOW, b.verdict)
    }

    @Test fun alwaysHasReason() {
        listOf(input(), input(seats = 16), input(there = TowerQueue(waiting = 3, oldestSince = now))).forEach {
            assertTrue(DispatchRules.advise(it).reason.isNotBlank())
        }
    }
}
