package ph.edu.ciit.shuttletracker.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** REAL-WORLD positions of the two towers (Interweave = Tower 1, Glitch = Tower 2). Refine here. */
object TowerGeo {
    data class P(val lat: Double, val lng: Double)

    val interweave = P(14.6295232, 121.0419378)
    val glitch = P(14.6289957, 121.0393949)

    /** "You're at the tower" radius for students (GPS indoors is poor, so be generous). */
    const val AT_TOWER_RADIUS_M = 90.0
    /** Shuttle counts as arrived within this distance of the destination. */
    const val ARRIVE_RADIUS_M = 70.0
    /** Auto-departure: moved this far from the tower ... */
    const val DEPART_DISTANCE_M = 40.0
    /** ... at at least this speed. */
    const val DEPART_SPEED_MS = 2.0
    /** Average walking speed used for the "walking takes about N min" hint. */
    const val WALK_SPEED_MS = 1.2
    /** Walking path is longer than the straight line. */
    const val WALK_DETOUR = 1.3

    fun of(t: Tower) = if (t == Tower.INTERWEAVE) interweave else glitch

    fun meters(a: P, b: P): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    val towerDistanceM: Double get() = meters(interweave, glitch)

    /** Walking time between the towers in seconds, from the real coordinates. */
    fun walkSec(): Int = (towerDistanceM * WALK_DETOUR / WALK_SPEED_MS).toInt()

    /** Which tower is [p] at, if any (closest within [radius]). */
    fun towerAt(p: P, radius: Double = AT_TOWER_RADIUS_M): Tower? =
        Tower.entries.map { it to meters(p, of(it)) }.filter { it.second <= radius }.minByOrNull { it.second }?.first

    fun lerp(from: P, to: P, t: Double) = P(from.lat + (to.lat - from.lat) * t, from.lng + (to.lng - from.lng) * t)
}

/**
 * Road polyline between the towers, used to measure progress along the real road instead of the straight
 * line. [WAYPOINTS] is ordered Interweave -> Glitch (both endpoints included). Use the driver's debug
 * "Record route" button to collect points, then paste them here. Empty middle = straight line.
 */
object RouteGeo {
    /** Intermediate waypoints from Interweave to Glitch. Paste recorded points here. */
    val WAYPOINTS: List<TowerGeo.P> = emptyList()

    fun path(from: Tower, to: Tower): List<TowerGeo.P> {
        val forward = listOf(TowerGeo.interweave) + WAYPOINTS + listOf(TowerGeo.glitch)
        return if (from == Tower.INTERWEAVE && to == Tower.GLITCH) forward else forward.reversed()
    }

    /** Length of [path] in meters. */
    fun length(path: List<TowerGeo.P>): Double = path.zipWithNext { a, b -> TowerGeo.meters(a, b) }.sum()

    data class Snap(val alongM: Double, val totalM: Double, val offRouteM: Double) {
        val progress: Double get() = if (totalM <= 0.0) 1.0 else (alongM / totalM).coerceIn(0.0, 1.0)
        val remainingM: Double get() = (totalM - alongM).coerceAtLeast(0.0)
    }

    /**
     * Projects [p] on the polyline: distance travelled along it, total length and how far off the road it is.
     * Uses a local equirectangular projection (fine for a few hundred meters).
     */
    fun snap(path: List<TowerGeo.P>, p: TowerGeo.P): Snap {
        require(path.size >= 2)
        val lat0 = Math.toRadians(path.first().lat)
        val mPerDegLat = 111_320.0
        val mPerDegLng = 111_320.0 * cos(lat0)
        fun xy(q: TowerGeo.P) = Pair((q.lng - path[0].lng) * mPerDegLng, (q.lat - path[0].lat) * mPerDegLat)
        val (px, py) = xy(p)
        var best = Double.MAX_VALUE
        var bestAlong = 0.0
        var acc = 0.0
        for (i in 0 until path.size - 1) {
            val (ax, ay) = xy(path[i]); val (bx, by) = xy(path[i + 1])
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val segLen = sqrt(len2)
            val t = if (len2 == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0.0, 1.0)
            val cx = ax + t * dx; val cy = ay + t * dy
            val d = sqrt((px - cx).pow(2) + (py - cy).pow(2))
            if (d < best) { best = d; bestAlong = acc + t * segLen }
            acc += segLen
        }
        return Snap(bestAlong, acc, best)
    }

    /** Point at fraction [t] (0..1) along [path], for drawing the shuttle when no GPS fix is published. */
    fun pointAt(path: List<TowerGeo.P>, t: Double): TowerGeo.P {
        val total = length(path)
        var target = t.coerceIn(0.0, 1.0) * total
        for (i in 0 until path.size - 1) {
            val seg = TowerGeo.meters(path[i], path[i + 1])
            if (target <= seg || i == path.size - 2) return TowerGeo.lerp(path[i], path[i + 1], if (seg == 0.0) 0.0 else (target / seg).coerceIn(0.0, 1.0))
            target -= seg
        }
        return path.last()
    }
}

/**
 * Keeps progress monotonic so GPS jitter never moves the shuttle backwards on the student's screen,
 * except for a real reversal larger than [backtrackToleranceM].
 */
class ProgressTracker(private val backtrackToleranceM: Double = 25.0) {
    private var bestAlong = 0.0
    fun reset() { bestAlong = 0.0 }
    fun update(s: RouteGeo.Snap): RouteGeo.Snap {
        bestAlong = if (s.alongM + backtrackToleranceM < bestAlong) s.alongM else maxOf(bestAlong, s.alongM)
        return s.copy(alongM = bestAlong)
    }
}
