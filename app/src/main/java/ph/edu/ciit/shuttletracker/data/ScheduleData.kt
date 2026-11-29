package ph.edu.ciit.shuttletracker.data

/** Official shuttle timetable (guide only; the live ETA comes from the shuttle's GPS). */
object ScheduleData {
    data class Row(val time: String, val from: Tower, val note: String)
    val today = listOf(
        Row("7:00 AM", Tower.INTERWEAVE, "Peak (every 10 min)"),
        Row("8:00 AM", Tower.GLITCH, "Peak (every 10 min)"),
        Row("10:00 AM", Tower.INTERWEAVE, "Regular (every 15 min)"),
        Row("12:00 PM", Tower.GLITCH, "Regular (every 15 min)"),
        Row("3:00 PM", Tower.INTERWEAVE, "Regular (every 15 min)"),
        Row("5:00 PM", Tower.GLITCH, "Regular (every 15 min)"),
        Row("7:00 PM", Tower.INTERWEAVE, "Last trip"),
    )
    fun formatEta(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)
}
