package ph.edu.ciit.shuttletracker.data

import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Query
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import ph.edu.ciit.shuttletracker.domain.Boarding
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.EventTarget
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.QueueEntry
import ph.edu.ciit.shuttletracker.domain.QueueStatus
import ph.edu.ciit.shuttletracker.domain.Role
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.ShuttleEvent
import ph.edu.ciit.shuttletracker.domain.ShuttleState
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TripLog
import ph.edu.ciit.shuttletracker.domain.TripRecord
import ph.edu.ciit.shuttletracker.domain.TripStatus
import java.time.DayOfWeek
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Realtime Database implementation. Layout (see DECISIONS.md / database.rules.json):
 *   users/{uid}/role · schedule/default · shuttles/ST-01/{state,queue,events,boardings,trips,counters}
 */
class FirebaseShuttleRepository(private val db: FirebaseDatabase) : ShuttleRepository {
    private val root = db.reference
    private val base = root.child("shuttles").child(Shuttle.ID)
    private val stateRef = base.child("state")
    private val queueRef = base.child("queue")
    private val eventsRef = base.child("events")
    private val boardingsRef = base.child("boardings")
    private val tripsRef = base.child("trips")
    private val countersRef = base.child("counters")
    private val scheduleRef = root.child("schedule").child("default")

    @Volatile private var offsetMs = 0L
    override val clock = ServerClock { System.currentTimeMillis() + offsetMs }

    init {
        // .info/serverTimeOffset: how far this phone's clock is from the server (fixes clock-skew bugs)
        root.child(".info/serverTimeOffset").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) { offsetMs = (s.value as? Number)?.toLong() ?: 0L }
            override fun onCancelled(e: DatabaseError) {}
        })
        scheduleRef.keepSynced(true) // cached on disk -> works without internet
    }

    // ----------------------------------------------------------------------------------- reading

    private fun valueFlow(q: Query): Flow<DataSnapshot> = callbackFlow {
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) { trySend(s) }
            override fun onCancelled(e: DatabaseError) { close(e.toException()) }
        }
        q.addValueEventListener(l)
        awaitClose { q.removeEventListener(l) }
    }

    override fun connected(): Flow<Boolean> =
        valueFlow(root.child(".info/connected")).map { it.getValue(Boolean::class.java) == true }.distinctUntilChanged()

    override fun state(): Flow<ShuttleState?> = valueFlow(stateRef).map { if (it.exists()) parseState(it) else null }

    override fun queue(): Flow<List<QueueEntry>> = valueFlow(queueRef).map { s -> s.children.mapNotNull(::parseQueue) }

    override fun schedule(): Flow<Schedule> =
        valueFlow(scheduleRef).map { parseSchedule(it) ?: ScheduleEngine.DEFAULT }.onStart { emit(ScheduleEngine.DEFAULT) }

    override fun events(sinceMs: Long): Flow<ShuttleEvent> = callbackFlow {
        val q = eventsRef.orderByChild("ts").startAt(sinceMs.toDouble())
        val l = object : ChildEventListener {
            override fun onChildAdded(s: DataSnapshot, prev: String?) { parseEvent(s)?.let { trySend(it) } }
            override fun onChildChanged(s: DataSnapshot, prev: String?) {}
            override fun onChildRemoved(s: DataSnapshot) {}
            override fun onChildMoved(s: DataSnapshot, prev: String?) {}
            override fun onCancelled(e: DatabaseError) { close(e.toException()) }
        }
        q.addChildEventListener(l)
        awaitClose { q.removeEventListener(l) }
    }

    override fun counters(dateKey: String): Flow<DailyCounters> = valueFlow(countersRef.child(dateKey)).map(::parseCounters)

    override fun trips(dateKey: String): Flow<List<TripRecord>> =
        valueFlow(tripsRef.child(dateKey)).map { s -> s.children.mapNotNull { parseTrip(it, dateKey) }.sortedBy { it.departedMs } }

    override fun boardings(): Flow<List<Boarding>> = valueFlow(boardingsRef).map { s ->
        s.children.mapNotNull { c ->
            val t = Tower.parse(c.str("tower")) ?: return@mapNotNull null
            Boarding(c.key ?: return@mapNotNull null, t, c.long("ts") ?: 0L)
        }
    }

    // ----------------------------------------------------------------------------------- student

    override suspend fun joinQueue(uid: String, tower: Tower, status: QueueStatus, keepSince: Boolean) {
        val r = queueRef.child(uid)
        val existing = if (keepSince) readQueueEntry(uid) else null
        val m = mutableMapOf<String, Any>(
            "tower" to tower.name, "status" to status.wire, "lastSeen" to ServerValue.TIMESTAMP,
            "since" to if (existing != null && existing.tower == tower) existing.since else ServerValue.TIMESTAMP,
        )
        r.setValue(m).await()
    }

    override suspend fun heartbeatQueue(uid: String) {
        queueRef.child(uid).child("lastSeen").setValue(ServerValue.TIMESTAMP).await()
    }

    override suspend fun leaveQueue(uid: String) {
        queueRef.child(uid).onDisconnect().cancel()
        queueRef.child(uid).removeValue().await()
    }

    override suspend fun readQueueEntry(uid: String): QueueEntry? = parseQueue(queueRef.child(uid).get().await())

    override fun armQueueDisconnect(uid: String) { queueRef.child(uid).onDisconnect().removeValue() }

    override suspend fun reportBoarding(uid: String, tower: Tower) {
        boardingsRef.child(uid).setValue(mapOf("tower" to tower.name, "ts" to ServerValue.TIMESTAMP)).await()
    }

    // ------------------------------------------------------------------------------------ driver

    override suspend fun readState(): ShuttleState? = stateRef.get().await().let { if (it.exists()) parseState(it) else null }

    override suspend fun updateState(fields: Map<String, Any?>) {
        val m = HashMap<String, Any?>(fields)
        m["updatedAt"] = ServerValue.TIMESTAMP
        stateRef.updateChildren(m).await()
    }

    override fun armDriverDisconnect() { stateRef.child("connected").onDisconnect().setValue(false) }

    override suspend fun postEvent(type: EventType, text: String, target: EventTarget, etaSec: Int?) {
        val m = mutableMapOf<String, Any>("type" to type.name, "text" to text.take(140), "target" to target.name, "ts" to ServerValue.TIMESTAMP)
        if (etaSec != null) m["etaSec"] = etaSec
        eventsRef.push().setValue(m).await()
    }

    override suspend fun pruneEvents(beforeMs: Long) {
        val old = eventsRef.orderByChild("ts").endAt(beforeMs.toDouble()).get().await()
        val m = old.children.mapNotNull { it.key }.associate { it to null }
        if (m.isNotEmpty()) eventsRef.updateChildren(m).await()
    }

    override fun newTripId(): String = tripsRef.push().key ?: "t${System.currentTimeMillis()}"

    override suspend fun saveTrip(trip: TripRecord) {
        tripsRef.child(trip.dateKey).child(trip.id).setValue(tripMap(trip)).await()
    }

    override suspend fun readTrip(dateKey: String, id: String): TripRecord? =
        tripsRef.child(dateKey).child(id).get().await().let { if (it.exists()) parseTrip(it, dateKey) else null }

    override suspend fun countCompletion(trip: TripRecord, arrivedMs: Long): Int {
        val ref = countersRef.child(trip.dateKey)
        var number = 0
        val committed = runTransaction(ref) { data ->
            val c = parseCounters(data)
            val r = TripLog.applyCompletion(c, trip, arrivedMs) ?: return@runTransaction false
            number = r.second
            writeCounters(data, r.first, trip.id, r.second)
            true
        }
        if (!committed || number == 0) {
            // already counted earlier (restart / jitter): read the stored number
            number = (ref.child("counted").child(trip.id).get().await().value as? Number)?.toInt() ?: 0
        }
        return number
    }

    override suspend fun countIncomplete(trip: TripRecord) {
        runTransaction(countersRef.child(trip.dateKey)) { data ->
            val c = parseCounters(data)
            val next = TripLog.applyIncomplete(c, trip.id) ?: return@runTransaction false
            writeCounters(data, next, trip.id, 0)
            true
        }
    }

    override suspend fun clearBoardings(uids: Collection<String>) {
        if (uids.isEmpty()) return
        boardingsRef.updateChildren(uids.associateWith { null }).await()
    }

    override suspend fun readRole(uid: String): Role? =
        when (root.child("users").child(uid).child("role").get().await().getValue(String::class.java)) {
            "driver" -> Role.DRIVER
            "student" -> Role.STUDENT
            else -> null
        }

    // ------------------------------------------------------------------------------------ helpers

    /** Runs [block] as a transaction; block returns false to abort without writing. Returns committed. */
    private suspend fun runTransaction(ref: DatabaseReference, block: (MutableData) -> Boolean): Boolean =
        suspendCancellableCoroutine { cont ->
            ref.runTransaction(object : Transaction.Handler {
                override fun doTransaction(d: MutableData): Transaction.Result =
                    if (block(d)) Transaction.success(d) else Transaction.abort()
                override fun onComplete(e: DatabaseError?, committed: Boolean, s: DataSnapshot?) {
                    if (e != null) cont.resumeWithException(e.toException()) else cont.resume(committed)
                }
            })
        }

    private fun writeCounters(d: MutableData, c: DailyCounters, tripId: String, number: Int) {
        d.child("completed").value = c.completed
        d.child("incomplete").value = c.incomplete
        d.child("passengers").value = c.passengers
        d.child("rideSecTotal").value = c.rideSecTotal
        d.child("dwellSecTotal").value = c.dwellSecTotal
        d.child("dwellCount").value = c.dwellCount
        d.child("onTime").value = c.onTime
        c.perDirection.forEach { (k, v) -> d.child("perDirection").child(k).value = v }
        d.child("counted").child(tripId).value = number
    }

    private fun tripMap(t: TripRecord): Map<String, Any?> = mapOf(
        "number" to t.number, "from" to t.from.name, "to" to t.to.name, "scheduledMs" to t.scheduledMs,
        "departedMs" to t.departedMs, "arrivedMs" to t.arrivedMs, "rideSec" to t.rideSec, "dwellSec" to t.dwellSec,
        "passengers" to t.passengers, "lateMin" to t.lateMin, "status" to t.status.name,
    )

    companion object {
        private fun DataSnapshot.str(k: String) = child(k).value as? String
        private fun DataSnapshot.long(k: String) = (child(k).value as? Number)?.toLong()
        private fun DataSnapshot.int(k: String) = (child(k).value as? Number)?.toInt()
        private fun DataSnapshot.dbl(k: String) = (child(k).value as? Number)?.toDouble()
        private fun MutableData.long(k: String) = (child(k).value as? Number)?.toLong()

        fun parseState(s: DataSnapshot) = ShuttleState(
            status = ShuttleStatus.parse(s.str("status")),
            tower = Tower.parse(s.str("tower")), toTower = Tower.parse(s.str("toTower")),
            lat = s.dbl("lat"), lng = s.dbl("lng"), speed = s.dbl("speed"), heading = s.dbl("heading"),
            etaToDestSec = s.int("etaToDestSec"), progress = s.dbl("progress") ?: 0.0,
            seatsTaken = s.int("seatsTaken") ?: 0, capacity = s.int("capacity") ?: Shuttle.CAPACITY,
            scheduledDepartureMs = s.long("scheduledDepartureMs"), expectedDepartureMs = s.long("expectedDepartureMs"),
            delayMin = s.int("delayMin"), arrivedAtMs = s.long("arrivedAtMs"), departedAtMs = s.long("departedAtMs"),
            updatedAt = s.long("updatedAt") ?: 0L, connected = s.child("connected").value == true,
            currentTripId = s.str("currentTripId"), tripNumber = s.int("tripNumber"), note = s.str("note"),
        )

        fun parseQueue(s: DataSnapshot): QueueEntry? {
            if (!s.exists()) return null
            val t = Tower.parse(s.str("tower")) ?: return null
            val st = QueueStatus.parse(s.str("status")) ?: return null
            return QueueEntry(s.key ?: return null, t, st, s.long("since") ?: 0L, s.long("lastSeen") ?: 0L)
        }

        fun parseEvent(s: DataSnapshot): ShuttleEvent? {
            val id = s.key ?: return null
            return ShuttleEvent(
            id = id, type = EventType.parse(s.str("type")), text = s.str("text") ?: "",
            target = EventTarget.parse(s.str("target")), ts = s.long("ts") ?: 0L, etaSec = s.int("etaSec"),
            )
        }

        fun parseTrip(s: DataSnapshot, dateKey: String): TripRecord? {
            val id = s.key ?: return null
            val from = Tower.parse(s.str("from")) ?: return null
            val to = Tower.parse(s.str("to")) ?: return null
            val dep = s.long("departedMs") ?: return null
            return TripRecord(
            id = id, dateKey = dateKey, number = s.int("number"), from = from, to = to,
            scheduledMs = s.long("scheduledMs"), departedMs = dep,
            arrivedMs = s.long("arrivedMs"), rideSec = s.int("rideSec"), dwellSec = s.int("dwellSec"),
            passengers = s.int("passengers") ?: 0, lateMin = s.int("lateMin"), status = TripStatus.parse(s.str("status")),
            )
        }

        fun parseCounters(s: DataSnapshot) = DailyCounters(
            completed = s.int("completed") ?: 0, incomplete = s.int("incomplete") ?: 0,
            passengers = s.int("passengers") ?: 0, rideSecTotal = s.long("rideSecTotal") ?: 0,
            dwellSecTotal = s.long("dwellSecTotal") ?: 0, dwellCount = s.int("dwellCount") ?: 0,
            onTime = s.int("onTime") ?: 0,
            perDirection = s.child("perDirection").children.associate { (it.key ?: "") to ((it.value as? Number)?.toInt() ?: 0) },
            counted = s.child("counted").children.mapNotNull { it.key }.toSet(),
        )

        fun parseCounters(d: MutableData) = DailyCounters(
            completed = d.long("completed")?.toInt() ?: 0, incomplete = d.long("incomplete")?.toInt() ?: 0,
            passengers = d.long("passengers")?.toInt() ?: 0, rideSecTotal = d.long("rideSecTotal") ?: 0,
            dwellSecTotal = d.long("dwellSecTotal") ?: 0, dwellCount = d.long("dwellCount")?.toInt() ?: 0,
            onTime = d.long("onTime")?.toInt() ?: 0,
            perDirection = d.child("perDirection").children.associate { (it.key ?: "") to ((it.value as? Number)?.toInt() ?: 0) },
            counted = d.child("counted").children.mapNotNull { it.key }.toSet(),
        )

        /** schedule/default -> Schedule, or null when missing / malformed (then the bundled default is used). */
        fun parseSchedule(s: DataSnapshot): Schedule? {
            if (!s.exists()) return null
            fun times(t: Tower) = s.child(t.name).children.mapNotNull { (it.value as? String)?.let(ScheduleEngine::parseHm) }
            val deps = Tower.entries.associateWith(::times)
            if (deps.values.all { it.isEmpty() }) return null
            val peaks = s.child("peaks").children.mapNotNull { c ->
                val parts = (c.value as? String)?.split("-") ?: return@mapNotNull null
                val a = parts.getOrNull(0)?.let(ScheduleEngine::parseHm); val b = parts.getOrNull(1)?.let(ScheduleEngine::parseHm)
                if (a != null && b != null) a..b else null
            }
            val days = s.child("serviceDays").children.mapNotNull { c ->
                DayOfWeek.entries.firstOrNull { it.name.startsWith(((c.value as? String) ?: "").uppercase().take(3)) }
            }.toSet().ifEmpty { ScheduleEngine.DEFAULT.serviceDays }
            val holidays = s.child("holidays").children.mapNotNull { it.key }.toSet()
            return Schedule(deps, peaks, days, holidays)
        }
    }
}
