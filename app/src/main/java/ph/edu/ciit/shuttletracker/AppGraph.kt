package ph.edu.ciit.shuttletracker

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import ph.edu.ciit.shuttletracker.data.AuthRepository
import ph.edu.ciit.shuttletracker.data.FirebaseShuttleRepository
import ph.edu.ciit.shuttletracker.data.LocationProvider
import ph.edu.ciit.shuttletracker.data.Notifier
import ph.edu.ciit.shuttletracker.data.Prefs
import ph.edu.ciit.shuttletracker.data.ShuttleRepository
import ph.edu.ciit.shuttletracker.domain.Account
import ph.edu.ciit.shuttletracker.domain.Role
import ph.edu.ciit.shuttletracker.driver.DriverSession
import ph.edu.ciit.shuttletracker.student.StudentSession

/**
 * The app's object graph (plain constructor injection, created once in [ShuttleApp]). Sessions exist only
 * while someone with that role is signed in.
 */
class AppGraph(app: Application) {
    /** false when app/google-services.json was missing at build time -> "App not configured" screen. */
    val configured: Boolean = runCatching { FirebaseApp.getApps(app).isNotEmpty() }.getOrDefault(false)

    val prefs = Prefs(app)
    val location = LocationProvider(app)
    val notifier = Notifier(app)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val repo: ShuttleRepository? = if (configured) {
        val db = FirebaseDatabase.getInstance()
        runCatching { db.setPersistenceEnabled(true) } // offline cache (schedule, last state, queued writes)
        FirebaseShuttleRepository(db)
    } else null

    val auth: AuthRepository? = repo?.let { AuthRepository(FirebaseAuth.getInstance(), it) }

    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account.asStateFlow()

    var driver: DriverSession? = null
        private set
    var student: StudentSession? = null
        private set

    fun onSignedIn(a: Account) {
        val r = repo ?: return
        if (_account.value?.uid == a.uid && _account.value?.role == a.role) return
        stopSessions()
        _account.value = a
        when (a.role) {
            Role.DRIVER -> driver = DriverSession(r, prefs, scope).also { it.start() }
            Role.STUDENT -> student = StudentSession(r, prefs, location, notifier, scope) { auth?.uid }.also { it.start() }
        }
    }

    /** Goes offline / leaves the queue first (while still authorised to write), then signs out. */
    suspend fun signOut() {
        val r = repo
        val uid = auth?.uid
        withTimeoutOrNull(3_000) {
            driver?.let { if (it.state.value.online) { it.goOffline(); r?.updateState(mapOf("status" to "OFFLINE", "connected" to false)) } }
            student?.let { if (it.state.value.waiting != null && uid != null) r?.leaveQueue(uid) }
        }
        stopSessions()
        _account.value = null
        auth?.signOut()
    }

    private fun stopSessions() {
        driver?.stop(); driver = null
        student?.stop(); student = null
    }
}

class ShuttleApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}
