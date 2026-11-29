package ph.edu.ciit.shuttletracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.edu.ciit.shuttletracker.domain.EtaCalculator.Situation
import ph.edu.ciit.shuttletracker.domain.EtaCalculator.Verdict

class EtaCalculatorTest {
    private val sched = ScheduleEngine.DEFAULT
    private val ride = 70
    private val dwell = 120
    private val now = monday(10, 5)

    private fun eta(s: ShuttleState?, pickup: Tower = Tower.INTERWEAVE, t: Long = now) =
        EtaCalculator.compute(s, pickup, t, ride, dwell, sched)

    @Test fun shuttleAtMyTower_isHere_withDeparture() {
        val e = eta(liveState(now) { copy(status = ShuttleStatus.AT_TOWER, tower = Tower.INTERWEAVE, expectedDepartureMs = now + 120_000) })
        assertEquals(Situation.HERE, e.situation)
        assertEquals(0, e.etaSec)
        assertEquals(120, e.departsInSec)
        assertTrue(e.message.contains("leaves in about 2 min"))
    }

    @Test fun enRouteToMe_usesPublishedEta() {
        val e = eta(liveState(now) { copy(status = ShuttleStatus.EN_ROUTE, tower = Tower.GLITCH, toTower = Tower.INTERWEAVE, etaToDestSec = 90) })
        assertEquals(Situation.COMING_TO_ME, e.situation)
        assertEquals(90, e.etaSec)
    }

    @Test fun atOtherTower_waitPlusRide() {
        val e = eta(liveState(now) { copy(status = ShuttleStatus.AT_TOWER, tower = Tower.GLITCH, expectedDepartureMs = now + 60_000) })
        assertEquals(Situation.AT_OTHER, e.situation)
        assertEquals(60 + ride, e.etaSec)
    }

    @Test fun atOtherTower_pastExpected_justRide() {
        val e = eta(liveState(now) { copy(status = ShuttleStatus.AT_TOWER, tower = Tower.GLITCH, expectedDepartureMs = now - 60_000) })
        assertEquals(ride, e.etaSec)
    }

    @Test fun headingAway_arrivePlusDwellPlusRide() {
        val e = eta(liveState(now) { copy(status = ShuttleStatus.EN_ROUTE, tower = Tower.INTERWEAVE, toTower = Tower.GLITCH, etaToDestSec = 50) })
        assertEquals(Situation.HEADING_AWAY, e.situation)
        assertEquals(50 + dwell + ride, e.etaSec)
    }

    @Test fun mirroredDirection_glitchPickup() {
        val e = eta(liveState(now) { copy(status = ShuttleStatus.EN_ROUTE, tower = Tower.INTERWEAVE, toTower = Tower.GLITCH, etaToDestSec = 50) }, Tower.GLITCH)
        assertEquals(Situation.COMING_TO_ME, e.situation)
        assertEquals(50, e.etaSec)
    }

    @Test fun offline_nextScheduledTrip() {
        val e = eta(ShuttleState(status = ShuttleStatus.AT_TOWER, connected = false, updatedAt = now))
        assertEquals(Situation.OFFLINE, e.situation)
        assertEquals(monday(10, 30), e.nextScheduledMs)
        assertEquals(25 * 60, e.etaSec)
        assertTrue(e.message, e.message.contains("10:30 AM"))
    }

    @Test fun offline_afterLastTrip() {
        val e = eta(null, t = monday(19, 30))
        assertEquals(Situation.OFFLINE, e.situation)
        assertNull(e.etaSec)
        assertEquals("No more trips today", e.message)
    }

    @Test fun sunday_noService() {
        val sun = manila(2026, 11, 29, 10, 0)
        assertEquals(Situation.NO_SERVICE, eta(null, t = sun).situation)
    }

    @Test fun staleData_lowConfidence_thenOffline() {
        val base = liveState(now) { copy(status = ShuttleStatus.EN_ROUTE, toTower = Tower.INTERWEAVE, tower = Tower.GLITCH, etaToDestSec = 60) }
        assertFalse(eta(base).lowConfidence)
        assertTrue(eta(base.copy(updatedAt = now - 40_000)).lowConfidence)
        assertEquals(Situation.OFFLINE, eta(base.copy(updatedAt = now - 50_000)).situation)
    }

    @Test fun serverTime_notPhoneTime_decidesLiveness() {
        // a phone whose clock is 5 minutes fast still sees the driver as live, because `now` is server-corrected
        val serverNow = now
        val s = liveState(serverNow - 5_000) { copy(status = ShuttleStatus.AT_TOWER, tower = Tower.GLITCH) }
        assertEquals(Freshness.LIVE, Liveness.freshness(s, serverNow))
    }

    @Test fun rideSec_neverBelowMinimum() {
        assertEquals(EtaCalculator.MIN_RIDE_SEC, EtaCalculator.rideSec(10))
        assertTrue(EtaCalculator.rideSec(null) >= EtaCalculator.MIN_RIDE_SEC)
    }

    // ---- verdict
    private fun comingEta(sec: Int) = EtaCalculator.Eta(Situation.COMING_TO_ME, sec, message = "")

    @Test fun verdict_headDown_atThreshold() {
        assertEquals(Verdict.HEAD_DOWN, EtaCalculator.verdict(comingEta(240), 180, false).verdict)
    }

    @Test fun verdict_stayInside_aboveThreshold() {
        val v = EtaCalculator.verdict(comingEta(400), 180, false)
        assertEquals(Verdict.STAY_INSIDE, v.verdict)
        assertEquals(3, v.minutes)
    }

    @Test fun verdict_here_andMissed() {
        assertEquals(Verdict.BOARD_NOW, EtaCalculator.verdict(EtaCalculator.Eta(Situation.HERE, 0, message = ""), 180, false).verdict)
        assertEquals(Verdict.MISSED, EtaCalculator.verdict(EtaCalculator.Eta(Situation.HEADING_AWAY, 400, message = ""), 180, true).verdict)
    }

    // ---- smoother
    @Test fun smoother_countsDownAndIgnoresTinyIncreases() {
        val s = EtaSmoother()
        assertEquals(120, s.smooth(120, Situation.COMING_TO_ME, 0))
        val a = s.smooth(125, Situation.COMING_TO_ME, 10_000)!!
        assertTrue("should not go up by a few seconds: $a", a <= 111)
        val b = s.smooth(600, Situation.COMING_TO_ME, 11_000)!!
        assertEquals(600, b) // big jump accepted
    }

    // ---- class planner
    @Test fun classPlanner_spareMinutes() {
        val t = monday(12, 40)
        val p = EtaCalculator.planClass(comingEta(300), t, ride, dwell, 30 * 60, monday(13, 0), 300)
        assertNotNull(p)
        // arrive at 12:40 + 300 + 30 + 70 s = 12:46:40 -> 13 min to spare
        assertEquals(13, p!!.spareMin)
        assertTrue(p.headline, p.headline.contains("13 min to spare"))
        assertNotNull(p.walkHint)
    }

    @Test fun classPlanner_late() {
        val t = monday(12, 58)
        val p = EtaCalculator.planClass(comingEta(300), t, ride, dwell, null, monday(13, 0), 300)!!
        assertTrue(p.spareMin < 0)
        assertTrue(p.headline.contains("late"))
    }
}
