package ph.edu.ciit.shuttletracker.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/**
 * Keeps the shuttle live between phones using Firebase Realtime Database.
 *
 *   shuttle/state            written by the DRIVER phone (position, ETA, seats, flags)
 *   shuttle/queue/{uid}      written by each waiting STUDENT phone (which tower they wait at)
 *   users/{uid}/role         "driver" | "student"
 *
 * If Firebase is not configured (no google-services.json) nothing here runs and the app uses the offline
 * simulator in ShuttleSim.
 */
object CloudSync {
    @Volatile var cloud = false
        private set

    private var scope: CoroutineScope? = null
    private var appCtx: Context? = null
    private var role: Role? = null
    private var locJob: Job? = null
    private val cleanups = mutableListOf<() -> Unit>()
    private var speedMs = 4.0 // smoothed shuttle speed (m/s), starts at ~14 km/h

    fun available(ctx: Context): Boolean = runCatching { FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)

    fun start(ctx: Context, role: Role) {
        stop()
        val app = ctx.applicationContext
        if (!available(app)) return
        cloud = true
        appCtx = app
        this.role = role
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = s
        val db = FirebaseDatabase.getInstance().reference
        if (role == Role.DRIVER) startDriver(s, db) else startStudent(s, db, app)
        restartLocation()
    }

    fun stop() {
        locJob?.cancel(); locJob = null
        scope?.cancel(); scope = null
        cleanups.forEach { runCatching { it() } }; cleanups.clear()
        if (cloud) ShuttleSim.reset()
        cloud = false
        ShuttleSim.mode = SimMode.LOCAL
    }

    /** Call after the location permission was answered. */
    fun restartLocation() {
        val ctx = appCtx ?: return
        val s = scope ?: return
        locJob?.cancel()
        if (!LocationProvider.hasPermission(ctx)) return
        locJob = s.launch {
            LocationProvider.updates(ctx).collect { loc ->
                val here = TowerGeo.P(loc.latitude, loc.longitude)
                if (role == Role.DRIVER) onDriverFix(here, if (loc.hasSpeed()) loc.speed.toDouble() else 0.0)
                else onStudentFix(here)
            }
        }
    }

    // ------------------------------------------------------------------------------------ driver
    private fun startDriver(s: CoroutineScope, db: com.google.firebase.database.DatabaseReference) {
        ShuttleSim.mode = SimMode.CLOUD_DRIVER
        val stateRef = db.child("shuttle/state")
        stateRef.child("active").onDisconnect().setValue(false) // app killed -> students see "not running"
        stateRef.child("tripRunning").onDisconnect().setValue(false)

        s.launch {
            ShuttleSim.state.sample(1500).collect { st ->
                stateRef.setValue(mapOf(
                    "active" to st.active, "tripRunning" to st.tripRunning, "from" to st.from.name,
                    "progress" to st.progress.toDouble(), "etaSeconds" to st.etaSeconds,
                    "seatsTaken" to st.seatsTaken, "driverNotified" to st.driverNotifiedStudents,
                    "departure" to st.departureLabel, "lat" to st.lat, "lng" to st.lng,
                    "updatedAt" to System.currentTimeMillis(),
                ))
            }
        }
        val queueRef = db.child("shuttle/queue")
        val l = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) { ShuttleSim.setQueued(snap.childrenCount.toInt()) }
            override fun onCancelled(e: DatabaseError) {}
        }
        queueRef.addValueEventListener(l)
        cleanups += { queueRef.removeEventListener(l) }
        // when a trip ends, empty the queue
        s.launch {
            ShuttleSim.state.map { it.tripRunning }.distinctUntilChanged().drop(1).collect { running ->
                if (!running) queueRef.removeValue()
            }
        }
    }

    private fun onDriverFix(p: TowerGeo.P, speed: Double) {
        val st = ShuttleSim.state.value
        if (!st.tripRunning) { ShuttleSim.setPosition(p.lat, p.lng); return }
        val a = TowerGeo.of(st.from); val b = TowerGeo.of(st.to)
        val total = TowerGeo.meters(a, b)
        val frac = TowerGeo.fraction(a, b, p)
        val remaining = TowerGeo.meters(p, b)
        if (speed > 0.5) speedMs = speedMs * 0.7 + speed * 0.3
        val eta = (remaining / speedMs.coerceAtLeast(2.5)).toInt()
        if (remaining < TowerGeo.ARRIVE_RADIUS_M || total == 0.0) ShuttleSim.finishTrip()
        else ShuttleSim.applyLive(frac.toFloat(), eta, p.lat, p.lng)
    }

    // ----------------------------------------------------------------------------------- student
    private fun startStudent(s: CoroutineScope, db: com.google.firebase.database.DatabaseReference, app: Context) {
        ShuttleSim.mode = SimMode.CLOUD_STUDENT
        val stateRef = db.child("shuttle/state")
        val l = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) {
                if (!snap.exists()) { ShuttleSim.applyRemote(SimState()); return }
                val fresh = (System.currentTimeMillis() - (snap.child("updatedAt").getValue(Long::class.java) ?: 0L)) < 90_000L
                val active = (snap.child("active").getValue(Boolean::class.java) ?: false) && fresh
                val from = runCatching { Tower.valueOf(snap.child("from").getValue(String::class.java) ?: "") }.getOrDefault(Tower.INTERWEAVE)
                ShuttleSim.applyRemote(SimState(
                    active = active,
                    tripRunning = active && (snap.child("tripRunning").getValue(Boolean::class.java) ?: false),
                    from = from, to = from.other,
                    progress = (snap.child("progress").getValue(Double::class.java) ?: 0.0).toFloat(),
                    etaSeconds = snap.child("etaSeconds").getValue(Int::class.java) ?: 0,
                    queued = ShuttleSim.state.value.queued,
                    seatsTaken = snap.child("seatsTaken").getValue(Int::class.java) ?: 0,
                    driverNotifiedStudents = snap.child("driverNotified").getValue(Boolean::class.java) ?: false,
                    departureLabel = snap.child("departure").getValue(String::class.java) ?: "",
                    lat = snap.child("lat").getValue(Double::class.java),
                    lng = snap.child("lng").getValue(Double::class.java),
                ))
            }
            override fun onCancelled(e: DatabaseError) {}
        }
        stateRef.addValueEventListener(l)
        cleanups += { stateRef.removeEventListener(l) }

        val queueRef = db.child("shuttle/queue")
        val ql = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) { ShuttleSim.setQueued(snap.childrenCount.toInt()) }
            override fun onCancelled(e: DatabaseError) {}
        }
        queueRef.addValueEventListener(ql)
        cleanups += { queueRef.removeEventListener(ql) }

        // this student pressed / cancelled "Notify driver"
        s.launch {
            ShuttleSim.state.map { it.studentWaitingAt }.distinctUntilChanged().collect { at ->
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@collect
                if (at != null) queueRef.child(uid).setValue(at.name) else queueRef.child(uid).removeValue()
            }
        }
        // driver pressed "Notify students" -> phone notification
        s.launch {
            ShuttleSim.state.map { it.driverNotifiedStudents }.distinctUntilChanged().drop(1).collect { on ->
                if (on) Notifier.show(app, "Your shuttle is on the way", "The driver is heading to your tower. Get ready!")
            }
        }
    }

    private fun onStudentFix(p: TowerGeo.P) {
        val st = ShuttleSim.state.value
        if (st.tripRunning && TowerGeo.meters(p, TowerGeo.of(st.to)) < TowerGeo.ARRIVE_RADIUS_M) ShuttleSim.markArrived()
    }
}
