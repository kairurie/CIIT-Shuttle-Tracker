package ph.edu.ciit.shuttletracker.domain

import java.time.ZonedDateTime

/** Epoch millis for a Manila wall-clock time. 2026-11-30 is a Monday, 2026-11-29 a Sunday. */
fun manila(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0): Long =
    ZonedDateTime.of(y, mo, d, h, mi, s, 0, MANILA).toInstant().toEpochMilli()

fun monday(h: Int, mi: Int, s: Int = 0) = manila(2026, 11, 30, h, mi, s)

fun liveState(now: Long, block: ShuttleState.() -> ShuttleState = { this }) =
    ShuttleState(connected = true, updatedAt = now).block()
