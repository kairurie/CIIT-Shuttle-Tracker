package ph.edu.ciit.shuttletracker.data

import kotlinx.coroutines.flow.Flow
import ph.edu.ciit.shuttletracker.domain.Boarding
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.EventTarget
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.QueueEntry
import ph.edu.ciit.shuttletracker.domain.QueueStatus
import ph.edu.ciit.shuttletracker.domain.Role
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ShuttleEvent
import ph.edu.ciit.shuttletracker.domain.ShuttleState
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TripRecord

/** Server-corrected clock: phone time + Firebase's measured offset. Use it for every cross-phone comparison. */
fun interface ServerClock { fun now(): Long }

/**
 * Everything the app reads / writes about the shuttle. One real implementation ([FirebaseShuttleRepository]);
 * a fake exists only in the unit-test source set. Flows complete with an exception when the server rejects
 * the read (e.g. permission denied) so the UI can show "Can't reach server".
 */
interface ShuttleRepository {
    val clock: ServerClock

    /** `.info/connected`: true while this phone has a live connection to the database. */
    fun connected(): Flow<Boolean>

    fun state(): Flow<ShuttleState?>
    fun queue(): Flow<List<QueueEntry>>
    /** Timetable from the database, falling back to the bundled default (emits the default first). */
    fun schedule(): Flow<Schedule>
    /** Each announcement created at or after [sinceMs], once. */
    fun events(sinceMs: Long): Flow<ShuttleEvent>
    fun counters(dateKey: String): Flow<DailyCounters>
    fun trips(dateKey: String): Flow<List<TripRecord>>
    fun boardings(): Flow<List<Boarding>>

    // ------------------------------------------------------------------------------- student writes
    /** Idempotent: keyed by uid, so pressing again just overwrites the same entry. */
    suspend fun joinQueue(uid: String, tower: Tower, status: QueueStatus, keepSince: Boolean)
    suspend fun heartbeatQueue(uid: String)
    suspend fun leaveQueue(uid: String)
    suspend fun readQueueEntry(uid: String): QueueEntry?
    /** Removes the entry if this phone disconnects (app killed, signal lost). Re-arm after each reconnect. */
    fun armQueueDisconnect(uid: String)
    suspend fun reportBoarding(uid: String, tower: Tower)

    // -------------------------------------------------------------------------------- driver writes
    suspend fun readState(): ShuttleState?
    /** Partial update of state; always also writes `updatedAt` = server time. Pass null to delete a field. */
    suspend fun updateState(fields: Map<String, Any?>)
    /** onDisconnect -> connected=false (status is kept so a trip can resume). Re-arm after each reconnect. */
    fun armDriverDisconnect()
    suspend fun postEvent(type: EventType, text: String, target: EventTarget, etaSec: Int? = null)
    suspend fun pruneEvents(beforeMs: Long)
    fun newTripId(): String
    suspend fun saveTrip(trip: TripRecord)
    suspend fun readTrip(dateKey: String, id: String): TripRecord?
    /** Transaction on counters/{date}: counts [trip] exactly once and returns its trip number. */
    suspend fun countCompletion(trip: TripRecord, arrivedMs: Long): Int
    suspend fun countIncomplete(trip: TripRecord)
    suspend fun clearBoardings(uids: Collection<String>)

    // ---------------------------------------------------------------------------------------- users
    /** users/{uid}/role, set by an admin only. null = no role node (a student). */
    suspend fun readRole(uid: String): Role?
}
