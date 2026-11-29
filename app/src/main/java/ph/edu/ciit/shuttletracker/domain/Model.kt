package ph.edu.ciit.shuttletracker.domain

/** The two stops. Names are stored in the database as the enum name. */
enum class Tower(val label: String, val short: String) {
    INTERWEAVE("Interweave Tower", "Interweave"),
    GLITCH("Glitch Tower", "Glitch Tower");

    val other: Tower get() = if (this == INTERWEAVE) GLITCH else INTERWEAVE

    companion object {
        fun parse(s: String?): Tower? = entries.firstOrNull { it.name == s }
    }
}

enum class ShuttleStatus { OFFLINE, AT_TOWER, EN_ROUTE;
    companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: OFFLINE }
}

/** Shuttle constants (single source; capacity is also published in state). */
object Shuttle {
    const val ID = "ST-01"
    const val CAPACITY = 16
    const val ROUTE_NAME = "Campus Loop"
}

/** What the driver's phone publishes at shuttles/ST-01/state. All times are server-time millis. */
data class ShuttleState(
    val status: ShuttleStatus = ShuttleStatus.OFFLINE,
    /** Current tower (AT_TOWER) or origin tower (EN_ROUTE). */
    val tower: Tower? = null,
    val toTower: Tower? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val speed: Double? = null,
    val heading: Double? = null,
    val etaToDestSec: Int? = null,
    val progress: Double = 0.0,
    val seatsTaken: Int = 0,
    val capacity: Int = Shuttle.CAPACITY,
    val scheduledDepartureMs: Long? = null,
    val expectedDepartureMs: Long? = null,
    val delayMin: Int? = null,
    val arrivedAtMs: Long? = null,
    val departedAtMs: Long? = null,
    val updatedAt: Long = 0L,
    val connected: Boolean = false,
    val currentTripId: String? = null,
    /** Number of the trip in progress or the next trip today (completed + 1). */
    val tripNumber: Int? = null,
    /** Last driver quick message that explains a delay ("Delayed 5 min", ...). */
    val note: String? = null,
) {
    val seatsLeft: Int get() = (capacity - seatsTaken).coerceAtLeast(0)
    val isFull: Boolean get() = seatsTaken >= capacity
}

/** How live the published shuttle state is from the student's point of view. */
enum class Freshness { LIVE, RECENT, STALE, OFFLINE }

object Liveness {
    /** Driver heartbeat is every 10 s; after this the driver is considered gone. */
    const val OFFLINE_AFTER_MS = 45_000L
    const val LIVE_WITHIN_MS = 15_000L
    const val STALE_AFTER_MS = 30_000L

    fun freshness(s: ShuttleState?, serverNow: Long): Freshness {
        if (s == null || s.status == ShuttleStatus.OFFLINE || !s.connected) return Freshness.OFFLINE
        val age = serverNow - s.updatedAt
        return when {
            age > OFFLINE_AFTER_MS -> Freshness.OFFLINE
            age > STALE_AFTER_MS -> Freshness.STALE
            age > LIVE_WITHIN_MS -> Freshness.RECENT
            else -> Freshness.LIVE
        }
    }

    /** "Live" / "Updated 20 s ago" / "Last seen 2 min ago, may be inaccurate". */
    fun label(s: ShuttleState?, serverNow: Long): String {
        if (s == null || s.updatedAt == 0L) return "No data yet"
        val age = ((serverNow - s.updatedAt) / 1000).coerceAtLeast(0)
        return when (freshness(s, serverNow)) {
            Freshness.LIVE -> "Live"
            Freshness.RECENT -> "Updated $age s ago"
            Freshness.STALE -> "Updated $age s ago, may be inaccurate"
            Freshness.OFFLINE -> if (age < 3600) "Last seen ${(age + 59) / 60} min ago" else "Driver offline"
        }
    }
}

enum class QueueStatus(val wire: String) {
    COMING("coming"), WAITING("waiting");
    companion object { fun parse(s: String?) = entries.firstOrNull { it.wire == s } }
}

/** shuttles/ST-01/queue/{uid}: no personal data, only where and since when. */
data class QueueEntry(
    val uid: String,
    val tower: Tower,
    val status: QueueStatus,
    val since: Long,
    val lastSeen: Long,
)

enum class EventTarget { ALL, INTERWEAVE, GLITCH;
    fun matches(t: Tower?): Boolean = this == ALL || (t != null && name == t.name)
    companion object {
        fun of(t: Tower) = if (t == Tower.INTERWEAVE) INTERWEAVE else GLITCH
        fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: ALL
    }
}

enum class EventType { ON_THE_WAY, ARRIVING, ARRIVED, DELAYED, VAN_FULL, MESSAGE;
    companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: MESSAGE }
}

/** shuttles/ST-01/events/{id}: one announcement. Unique id = notifications are never "stuck". */
data class ShuttleEvent(
    val id: String,
    val type: EventType,
    val text: String,
    val target: EventTarget,
    val ts: Long,
    val etaSec: Int? = null,
)

/** shuttles/ST-01/boardings/{uid}: a student said / was detected boarding at [tower]. */
data class Boarding(val uid: String, val tower: Tower, val ts: Long)

enum class TripStatus { IN_PROGRESS, COMPLETED, INCOMPLETE;
    companion object { fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: IN_PROGRESS }
}

/** shuttles/ST-01/trips/{date}/{tripId}. */
data class TripRecord(
    val id: String,
    val dateKey: String,
    val number: Int?,
    val from: Tower,
    val to: Tower,
    val scheduledMs: Long?,
    val departedMs: Long,
    val arrivedMs: Long? = null,
    val rideSec: Int? = null,
    val dwellSec: Int? = null,
    val passengers: Int = 0,
    val lateMin: Int? = null,
    val status: TripStatus = TripStatus.IN_PROGRESS,
) {
    val direction: String get() = directionKey(from, to)
}

fun directionKey(from: Tower, to: Tower) = "${from.name}_TO_${to.name}"

/** shuttles/ST-01/counters/{date}. */
data class DailyCounters(
    val completed: Int = 0,
    val incomplete: Int = 0,
    val passengers: Int = 0,
    val rideSecTotal: Long = 0,
    val dwellSecTotal: Long = 0,
    val dwellCount: Int = 0,
    val onTime: Int = 0,
    val perDirection: Map<String, Int> = emptyMap(),
    /** tripIds already counted (exactly-once guard). */
    val counted: Set<String> = emptySet(),
) {
    val avgRideSec: Int? get() = if (completed > 0) (rideSecTotal / completed).toInt() else null
    val avgDwellSec: Int? get() = if (dwellCount > 0) (dwellSecTotal / dwellCount).toInt() else null
    val onTimePct: Int? get() = if (completed > 0) onTime * 100 / completed else null
}

enum class Role { STUDENT, DRIVER }

data class Account(val uid: String, val email: String, val role: Role, val displayName: String)
