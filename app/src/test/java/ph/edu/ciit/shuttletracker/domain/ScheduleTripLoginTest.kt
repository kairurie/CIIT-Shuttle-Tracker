package ph.edu.ciit.shuttletracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ScheduleEngineTest {
    private val s = ScheduleEngine.DEFAULT

    @Test fun nextTrip_andFormatting() {
        val next = ScheduleEngine.nextDeparture(s, Tower.GLITCH, monday(12, 16))
        assertEquals(monday(12, 40), next)
        assertEquals("12:40 PM", ScheduleEngine.formatTime(next!!))
        assertEquals("7:00 PM", ScheduleEngine.formatTime(ScheduleEngine.departuresToday(s, Tower.INTERWEAVE, monday(8, 0)).last()))
    }

    @Test fun rows_pastAndNextFlags() {
        val rows = ScheduleEngine.rows(s, Tower.INTERWEAVE, monday(7, 45))
        assertTrue(rows[0].past && rows[1].past)
        assertTrue(rows[2].next)
        assertEquals(1, rows.count { it.next })
        assertTrue(rows.first { ScheduleEngine.minuteOfDay(it.ms) == 10 * 60 + 50 }.peak)
    }

    @Test fun noServiceOnSunday_andHolidays() {
        assertTrue(ScheduleEngine.departuresToday(s, Tower.INTERWEAVE, manila(2026, 11, 29, 9, 0)).isEmpty())
        val withHoliday = s.copy(holidays = setOf("2026-11-30"))
        assertNull(ScheduleEngine.nextDeparture(withHoliday, Tower.INTERWEAVE, monday(6, 0)))
        assertNotNull(ScheduleEngine.firstDepartureAfterToday(s, Tower.INTERWEAVE, manila(2026, 11, 29, 9, 0)))
    }

    @Test fun dateKey_rollsAtManilaMidnight_notUtc() {
        assertEquals("2026-11-30", ScheduleEngine.dateKey(monday(23, 59)))
        assertEquals("2026-12-01", ScheduleEngine.dateKey(manila(2026, 12, 1, 0, 1)))
        // 16:30 UTC on Nov 30 is 00:30 Dec 1 in Manila
        val utc = ZonedDateTime.of(2026, 11, 30, 16, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals("2026-12-01", ScheduleEngine.dateKey(utc))
    }

    @Test fun slotFor_lateWindow() {
        assertEquals(monday(7, 30), ScheduleEngine.slotFor(s, Tower.INTERWEAVE, monday(7, 28)))
        assertEquals(monday(7, 30), ScheduleEngine.slotFor(s, Tower.INTERWEAVE, monday(7, 33)))
        assertEquals(4, ScheduleEngine.lateMin(monday(7, 30), monday(7, 34)))
    }
}

class TripLogTest {
    private fun trip(id: String, from: Tower = Tower.INTERWEAVE, dep: Long = monday(10, 0), pax: Int = 5, sched: Long? = monday(10, 0)) =
        TripLog.newTrip(id, from, dep, sched, pax, dwellSec = 120)

    @Test fun completedTrip_countsOnce() {
        val t = trip("t1")
        val (c1, n) = TripLog.applyCompletion(DailyCounters(), t, monday(10, 2))!!
        assertEquals(1, n); assertEquals(1, c1.completed); assertEquals(5, c1.passengers)
        assertEquals(120, c1.avgRideSec)
        // GPS jitter / reconnect / restart re-applies the same trip: no change
        assertNull(TripLog.applyCompletion(c1, t, monday(10, 2, 10)))
    }

    @Test fun incomplete_isLoggedButNotCounted() {
        val c = TripLog.applyIncomplete(DailyCounters(), "t1")!!
        assertEquals(0, c.completed); assertEquals(1, c.incomplete)
        assertNull(TripLog.applyIncomplete(c, "t1"))
        assertNull(TripLog.applyCompletion(c, trip("t1"), monday(10, 2)))
    }

    @Test fun threeTrips_totalsAndDirections() {
        var c = DailyCounters()
        listOf(trip("a"), trip("b", Tower.GLITCH, monday(10, 10), 3, sched = monday(10, 2)), trip("c", pax = 8)).forEachIndexed { i, t ->
            c = TripLog.applyCompletion(c, t, t.departedMs + 60_000L * (i + 1))!!.first
        }
        assertEquals(3, c.completed)
        assertEquals(16, c.passengers)
        assertEquals(2, c.perDirection[directionKey(Tower.INTERWEAVE, Tower.GLITCH)])
        assertEquals(1, c.perDirection[directionKey(Tower.GLITCH, Tower.INTERWEAVE)])
        assertEquals(120, c.avgRideSec) // (60+120+180)/3
        assertEquals(66, c.onTimePct) // trip b left 8 min late
    }

    @Test fun resume_recentTrip_closeOldTrip() {
        val t = trip("t1")
        assertEquals(TripLog.Resume.RESUME, TripLog.resumeDecision(t, monday(10, 5)))
        assertEquals(TripLog.Resume.CLOSE_INCOMPLETE, TripLog.resumeDecision(t, monday(10, 30)))
        assertEquals(TripLog.Resume.NOTHING, TripLog.resumeDecision(t.copy(status = TripStatus.COMPLETED), monday(10, 5)))
    }

    @Test fun newDay_startsAtZero() {
        val late = trip("x", dep = monday(23, 58))
        assertEquals("2026-11-30", late.dateKey)
        assertEquals("2026-12-01", ScheduleEngine.dateKey(manila(2026, 12, 1, 0, 0)))
        assertEquals(0, DailyCounters().completed)
    }
}

class LoginFlowTest {
    private fun facts(verified: Boolean = true, challenge: Boolean = false, factors: Int = 0, inToken: Boolean = false, role: Role? = null) =
        AuthFacts("u", "a@ciit.edu.ph", verified, challenge, factors, inToken, role)

    @Test fun fullPath_signedOut_toSignedIn() {
        assertTrue(LoginFlow.decide(facts(verified = false)) is LoginStep.NeedsVerification)
        assertTrue(LoginFlow.decide(facts()) is LoginStep.NeedsEnrollment)
        assertEquals(LoginStep.NeedsCode, LoginFlow.decide(facts(challenge = true, factors = 1)))
        val done = LoginFlow.decide(facts(factors = 1, inToken = true))
        assertTrue(done is LoginStep.SignedIn)
    }

    @Test fun justEnrolled_mustEnterCodeAgain() {
        assertEquals(LoginStep.NeedsCode, LoginFlow.decide(facts(factors = 1, inToken = false)))
    }

    @Test fun driversCannotSkipEnrollment() {
        val step = LoginFlow.decide(facts(role = Role.DRIVER))
        assertTrue(step is LoginStep.NeedsEnrollment && step.mandatory)
        val signedIn = LoginFlow.decide(facts(role = Role.DRIVER, factors = 1, inToken = true)) as LoginStep.SignedIn
        assertEquals(Role.DRIVER, signedIn.account.role)
    }

    @Test fun backSignsOut() {
        assertEquals(LoginStep.SignedOut, LoginFlow.back(LoginStep.NeedsCode))
        assertEquals(LoginStep.SignedOut, LoginFlow.back(LoginStep.NeedsEnrollment("a", true)))
    }

    @Test fun schoolDomain() {
        assertTrue(LoginFlow.isSchoolEmail(" Name@CIIT.edu.ph "))
        assertFalse(LoginFlow.isSchoolEmail("name@gmail.com"))
        assertFalse(LoginFlow.allowed(AuthFacts("u", "x@gmail.com", true, false, 1, true, null)))
        assertTrue(LoginFlow.allowed(AuthFacts("u", "x@gmail.com", true, false, 1, true, Role.DRIVER)))
    }

    @Test fun codeInput_sanitizeAndPaste() {
        assertEquals("123456", CodeInput.sanitize(" 123-456 "))
        assertEquals("123456", CodeInput.sanitize("1234567890"))
        assertFalse(CodeInput.isComplete("12345"))
        assertTrue(CodeInput.isComplete("000000"))
        assertEquals("ABCD EFGH IJ", CodeInput.groupKey("ABCDEFGHIJ"))
    }
}
