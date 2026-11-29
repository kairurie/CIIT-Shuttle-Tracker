package ph.edu.ciit.shuttletracker.domain

/**
 * Student-side "am I on the shuttle?" check, run only on the phone (student GPS is never uploaded):
 * within [radiusM] (+ half the GPS accuracy) of the published shuttle position, both moving faster than
 * [minSpeedMs], for [required] consecutive fixes.
 */
class BoardingDetector(
    private val radiusM: Double = 35.0,
    private val minSpeedMs: Double = 1.5,
    private val required: Int = 3,
) {
    private var hits = 0
    fun reset() { hits = 0 }

    fun onFix(me: TowerGeo.P, mySpeed: Double, accuracyM: Double, shuttle: ShuttleState?): Boolean {
        val lat = shuttle?.lat; val lng = shuttle?.lng
        if (shuttle == null || shuttle.status != ShuttleStatus.EN_ROUTE || lat == null || lng == null) { hits = 0; return false }
        val d = TowerGeo.meters(me, TowerGeo.P(lat, lng))
        val close = d <= radiusM + accuracyM.coerceIn(0.0, 40.0) / 2
        val moving = mySpeed > minSpeedMs && (shuttle.speed ?: 0.0) > minSpeedMs
        hits = if (close && moving) hits + 1 else 0
        return hits >= required
    }
}
