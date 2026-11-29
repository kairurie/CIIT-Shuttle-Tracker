package ph.edu.ciit.shuttletracker.data

import kotlin.math.*

/** REAL-WORLD positions of the two towers (from the Google Maps pins: Interweave = Tower 1, Glitch = Tower 2). */
object TowerGeo {
    data class P(val lat: Double, val lng: Double)

    val interweave = P(14.6295232, 121.0419378)
    val glitch = P(14.6289957, 121.0393949)
    const val ARRIVE_RADIUS_M = 70.0

    fun of(t: Tower) = if (t == Tower.INTERWEAVE) interweave else glitch

    fun meters(a: P, b: P): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }

    /** Fraction (0..1) of the way from [from] to [to] that [p] has travelled (projection on the straight line). */
    fun fraction(from: P, to: P, p: P): Double {
        val ax = to.lng - from.lng; val ay = to.lat - from.lat
        val bx = p.lng - from.lng; val by = p.lat - from.lat
        val len2 = ax * ax + ay * ay
        return if (len2 == 0.0) 0.0 else ((ax * bx + ay * by) / len2).coerceIn(0.0, 1.0)
    }

    fun lerp(from: P, to: P, t: Float) = P(from.lat + (to.lat - from.lat) * t, from.lng + (to.lng - from.lng) * t)
}
