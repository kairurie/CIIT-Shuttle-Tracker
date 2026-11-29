package ph.edu.ciit.shuttletracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ph.edu.ciit.shuttletracker.domain.Tower

/** Small per-phone settings (SharedPreferences). Nothing here leaves the phone. */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("shuttle_prefs", Context.MODE_PRIVATE)

    data class StudentSettings(
        /** "How long to get downstairs" in minutes: 2 / 3 / 5 / 7. */
        val walkDownMin: Int = 3,
        /** Next class start, minutes after midnight (Manila), or null. */
        val classMinute: Int? = null,
        val classTower: Tower? = null,
        val onboardingSeen: Boolean = false,
    )

    private val _student = MutableStateFlow(readStudent())
    val student: StateFlow<StudentSettings> = _student.asStateFlow()

    private fun readStudent() = StudentSettings(
        walkDownMin = sp.getInt("walkDownMin", 3),
        classMinute = sp.getInt("classMinute", -1).takeIf { it >= 0 },
        classTower = Tower.parse(sp.getString("classTower", null)),
        onboardingSeen = sp.getBoolean("onboardingSeen", false),
    )

    fun updateStudent(f: (StudentSettings) -> StudentSettings) {
        val n = f(_student.value)
        sp.edit()
            .putInt("walkDownMin", n.walkDownMin)
            .putInt("classMinute", n.classMinute ?: -1)
            .putString("classTower", n.classTower?.name)
            .putBoolean("onboardingSeen", n.onboardingSeen)
            .apply()
        _student.value = n
    }

    var keepScreenOn: Boolean
        get() = sp.getBoolean("keepScreenOn", true)
        set(v) { sp.edit().putBoolean("keepScreenOn", v).apply() }

    var batteryHintShown: Boolean
        get() = sp.getBoolean("batteryHintShown", false)
        set(v) { sp.edit().putBoolean("batteryHintShown", v).apply() }

    /** The location permission dialog was shown at least once (to tell "denied" from "never asked"). */
    var locationAsked: Boolean
        get() = sp.getBoolean("locationAsked", false)
        set(v) { sp.edit().putBoolean("locationAsked", v).apply() }

    var autoDepart: Boolean
        get() = sp.getBoolean("autoDepart", true)
        set(v) { sp.edit().putBoolean("autoDepart", v).apply() }

    /** Announcement ids already shown on this phone (so a reconnect never repeats one). */
    fun eventSeen(id: String): Boolean = id in (sp.getStringSet("seenEvents", emptySet()) ?: emptySet())

    fun markEventSeen(id: String) {
        val cur = (sp.getStringSet("seenEvents", emptySet()) ?: emptySet()).toMutableList()
        cur.add(id)
        sp.edit().putStringSet("seenEvents", cur.takeLast(60).toSet()).apply()
    }
}
