package ph.edu.ciit.shuttletracker.domain

/**
 * Trip counter rules (pure). A trip = one completed one-way run: departure from tower A, arrival detected at
 * tower B. Ended early / turned back = INCOMPLETE and not counted. Counting is exactly-once per tripId: the
 * counters node remembers which tripIds it already counted, and the database applies [applyCompletion]
 * inside a transaction.
 */
object TripLog {
    /** A trip still IN_PROGRESS after this long is considered over (closed as incomplete on resume). */
    const val MAX_TRIP_MS = 20 * 60_000L

    fun newTrip(id: String, from: Tower, departedMs: Long, scheduledMs: Long?, passengers: Int, dwellSec: Int?) =
        TripRecord(
            id = id, dateKey = ScheduleEngine.dateKey(departedMs), number = null, from = from, to = from.other,
            scheduledMs = scheduledMs, departedMs = departedMs, passengers = passengers, dwellSec = dwellSec,
            lateMin = ScheduleEngine.lateMin(scheduledMs, departedMs),
        )

    fun complete(trip: TripRecord, arrivedMs: Long, number: Int): TripRecord = trip.copy(
        arrivedMs = arrivedMs,
        rideSec = ((arrivedMs - trip.departedMs) / 1000).toInt().coerceAtLeast(0),
        number = number,
        status = TripStatus.COMPLETED,
    )

    fun isOnTime(trip: TripRecord): Boolean = (trip.lateMin ?: 0) <= ScheduleEngine.ON_TIME_GRACE_MIN

    /**
     * Adds a completed trip to the day's counters. Returns null when [trip] was already counted (no change:
     * GPS jitter, reconnect or app restart can't double count). The returned Int is the trip's number.
     */
    fun applyCompletion(c: DailyCounters, trip: TripRecord, arrivedMs: Long): Pair<DailyCounters, Int>? {
        if (trip.id in c.counted) return null
        val number = c.completed + 1
        val done = complete(trip, arrivedMs, number)
        val dir = trip.direction
        val next = c.copy(
            completed = number,
            passengers = c.passengers + trip.passengers,
            rideSecTotal = c.rideSecTotal + (done.rideSec ?: 0),
            dwellSecTotal = c.dwellSecTotal + (trip.dwellSec ?: 0),
            dwellCount = c.dwellCount + if (trip.dwellSec != null) 1 else 0,
            onTime = c.onTime + if (isOnTime(trip)) 1 else 0,
            perDirection = c.perDirection + (dir to (c.perDirection[dir] ?: 0) + 1),
            counted = c.counted + trip.id,
        )
        return next to number
    }

    /** Ended early / turned back: logged as incomplete, does not change the completed count. */
    fun applyIncomplete(c: DailyCounters, tripId: String): DailyCounters? {
        if (tripId in c.counted) return null
        return c.copy(incomplete = c.incomplete + 1, counted = c.counted + tripId)
    }

    /** What to do with a trip found IN_PROGRESS when the driver app starts again. */
    enum class Resume { RESUME, CLOSE_INCOMPLETE, NOTHING }

    fun resumeDecision(trip: TripRecord?, nowMs: Long): Resume = when {
        trip == null || trip.status != TripStatus.IN_PROGRESS -> Resume.NOTHING
        nowMs - trip.departedMs <= MAX_TRIP_MS && ScheduleEngine.dateKey(nowMs) == trip.dateKey -> Resume.RESUME
        else -> Resume.CLOSE_INCOMPLETE
    }
}

/**
 * Arrival detection with hysteresis: [required] consecutive fixes within the arrival radius of the
 * destination, and at least [minTripMs] after departure, so a fix bouncing on the radius edge fires once.
 */
class ArrivalDetector(private val required: Int = 2, private val minTripMs: Long = 15_000L) {
    private var hits = 0
    private var fired = false
    fun reset() { hits = 0; fired = false }

    /** Returns true exactly once per trip, on the fix that confirms arrival. */
    fun onFix(distToDestM: Double, accuracyM: Double, sinceDepartMs: Long): Boolean {
        if (fired) return false
        val radius = TowerGeo.ARRIVE_RADIUS_M + accuracyM.coerceIn(0.0, 30.0) / 2
        hits = if (distToDestM <= radius && sinceDepartMs >= minTripMs) hits + 1 else 0
        if (hits >= required) { fired = true; return true }
        return false
    }
}

/** Auto-departure: moved > DEPART_DISTANCE_M from the tower at > DEPART_SPEED_MS for [required] fixes. */
class DepartureDetector(private val required: Int = 2) {
    private var hits = 0
    fun reset() { hits = 0 }
    fun onFix(distFromTowerM: Double, speedMs: Double): Boolean {
        hits = if (distFromTowerM > TowerGeo.DEPART_DISTANCE_M && speedMs > TowerGeo.DEPART_SPEED_MS) hits + 1 else 0
        return hits >= required
    }
}
