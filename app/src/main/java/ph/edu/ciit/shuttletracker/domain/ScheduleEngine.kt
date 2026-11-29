package ph.edu.ciit.shuttletracker.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** All schedule / day logic uses Manila time, regardless of the phone's time zone. */
val MANILA: ZoneId = ZoneId.of("Asia/Manila")

/**
 * The timetable. Times are minutes after midnight (Manila). [peaks] are inclusive minute windows.
 * Loaded from `schedule/default` in the database (editable without an app update); [ScheduleEngine.DEFAULT]
 * is the bundled fallback.
 */
data class Schedule(
    val departures: Map<Tower, List<Int>>,
    val peaks: List<IntRange>,
    val serviceDays: Set<DayOfWeek>,
    val holidays: Set<String> = emptySet(),
) {
    fun departures(t: Tower): List<Int> = departures[t].orEmpty().sorted()
}

object ScheduleEngine {
    private fun m(s: String): Int { val (h, mm) = s.split(":"); return h.trim().toInt() * 60 + mm.trim().toInt() }
    private fun list(vararg s: String) = s.map(::m)

    /** Bundled default (from the old DriverScheduleScreen slots). Replace with the real timetable. */
    val DEFAULT = Schedule(
        departures = mapOf(
            Tower.INTERWEAVE to list(
                "07:00", "07:30", "08:00", "08:30", "09:00", "09:30", "10:00", "10:30", "10:50", "11:10", "11:30",
                "12:00", "12:30", "12:50", "13:10", "13:30", "14:00", "14:30", "15:00", "15:20", "15:40",
                "16:00", "16:30", "17:00", "17:30", "18:00", "18:30", "19:00",
            ),
            Tower.GLITCH to list(
                "07:15", "07:45", "08:15", "08:45", "09:15", "09:45", "10:15", "10:40", "11:00", "11:20", "11:45",
                "12:15", "12:40", "13:00", "13:20", "13:45", "14:15", "14:45", "15:10", "15:30", "15:50",
                "16:15", "16:45", "17:15", "17:45", "18:15", "18:45",
            ),
        ),
        peaks = listOf(m("10:30")..m("11:20"), m("12:30")..m("13:20"), m("15:00")..m("15:50")),
        serviceDays = setOf(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
        ),
    )

    /** "HH:mm" (24 h) -> minutes, or null when malformed. Used when parsing the database copy. */
    fun parseHm(s: String): Int? = runCatching { m(s) }.getOrNull()?.takeIf { it in 0 until 24 * 60 }

    private val keyFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun zdt(ms: Long): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(MANILA)

    /** yyyy-MM-dd in Manila. Used as the trips / counters date key, so days roll over at Manila midnight. */
    fun dateKey(ms: Long): String = zdt(ms).format(keyFmt)

    fun formatTime(ms: Long): String = zdt(ms).format(timeFmt)

    fun formatMinutes(min: Int): String =
        LocalDate.of(2000, 1, 1).atStartOfDay(MANILA).plusMinutes(min.toLong()).format(timeFmt)

    fun isServiceDay(s: Schedule, ms: Long): Boolean {
        val d = zdt(ms)
        return d.dayOfWeek in s.serviceDays && dateKey(ms) !in s.holidays
    }

    /** Epoch millis of [minute] on the Manila day containing [dayMs]. */
    fun atMinute(dayMs: Long, minute: Int): Long =
        zdt(dayMs).toLocalDate().atStartOfDay(MANILA).plusMinutes(minute.toLong()).toInstant().toEpochMilli()

    fun minuteOfDay(ms: Long): Int = zdt(ms).let { it.hour * 60 + it.minute }

    fun isPeak(s: Schedule, ms: Long): Boolean = s.peaks.any { minuteOfDay(ms) in it }

    /** Today's departures from [from] (empty on a no-service day). */
    fun departuresToday(s: Schedule, from: Tower, nowMs: Long): List<Long> =
        if (!isServiceDay(s, nowMs)) emptyList() else s.departures(from).map { atMinute(nowMs, it) }

    /** Next scheduled departure from [from] at or after [nowMs] today, or null = no more trips today. */
    fun nextDeparture(s: Schedule, from: Tower, nowMs: Long): Long? =
        departuresToday(s, from, nowMs).firstOrNull { it >= nowMs }

    /** The departure after [afterMs] (strictly later), today. */
    fun departureAfter(s: Schedule, from: Tower, afterMs: Long): Long? =
        departuresToday(s, from, afterMs).firstOrNull { it > afterMs }

    /** The most recent departure from [from] at or before [nowMs] today. */
    fun previousDeparture(s: Schedule, from: Tower, nowMs: Long): Long? =
        departuresToday(s, from, nowMs).lastOrNull { it <= nowMs }

    /** First departure on the next service day (for "No more trips today · first trip Mon 7:00 AM"). */
    fun firstDepartureAfterToday(s: Schedule, from: Tower, nowMs: Long): Long? {
        var day = zdt(nowMs).toLocalDate().plusDays(1)
        repeat(8) {
            val ms = day.atStartOfDay(MANILA).toInstant().toEpochMilli() + 12 * 3_600_000L
            if (isServiceDay(s, ms)) return s.departures(from).firstOrNull()?.let { atMinute(ms, it) }
            day = day.plusDays(1)
        }
        return null
    }

    /**
     * The departure a dwelling shuttle at [from] is "for": the latest slot not more than [lateWindowMin] ago,
     * else the next one. A shuttle that arrives at 7:28 is serving the 7:30 slot; at 7:33 it is late for 7:30.
     */
    fun slotFor(s: Schedule, from: Tower, nowMs: Long, lateWindowMin: Int = 10): Long? {
        val prev = previousDeparture(s, from, nowMs)
        val next = nextDeparture(s, from, nowMs)
        return if (prev != null && nowMs - prev <= lateWindowMin * 60_000L) prev else next
    }

    data class Row(val ms: Long, val from: Tower, val peak: Boolean, val past: Boolean, val next: Boolean) {
        val to: Tower get() = from.other
    }

    /** Rows for one tower with past / next flags. */
    fun rows(s: Schedule, from: Tower, nowMs: Long): List<Row> {
        val list = departuresToday(s, from, nowMs)
        val nextIdx = list.indexOfFirst { it >= nowMs }
        return list.mapIndexed { i, ms -> Row(ms, from, isPeak(s, ms), ms < nowMs, i == nextIdx) }
    }

    /** Both towers merged in time order. */
    fun allRows(s: Schedule, nowMs: Long): List<Row> =
        Tower.entries.flatMap { rows(s, it, nowMs) }.sortedBy { it.ms }.let { rows ->
            val idx = rows.indexOfFirst { !it.past }
            rows.mapIndexed { i, r -> r.copy(next = i == idx) }
        }

    /** Gap between the next departure and the one after it (seconds), for "the shuttle after this one". */
    fun headwaySec(s: Schedule, from: Tower, nowMs: Long): Int? {
        val a = nextDeparture(s, from, nowMs) ?: return null
        val b = departureAfter(s, from, a) ?: return null
        return ((b - a) / 1000).toInt()
    }

    /** Whole minutes late ([actualMs] - [scheduledMs]), never negative. */
    fun lateMin(scheduledMs: Long?, actualMs: Long): Int? =
        scheduledMs?.let { (((actualMs - it) / 60_000L).toInt()).coerceAtLeast(0) }

    /** A trip is on time when it left at most this many minutes after schedule. */
    const val ON_TIME_GRACE_MIN = 3
}
