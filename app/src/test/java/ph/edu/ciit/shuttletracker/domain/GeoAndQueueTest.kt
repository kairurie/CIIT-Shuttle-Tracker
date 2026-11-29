package ph.edu.ciit.shuttletracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoAndQueueTest {
    private val path = RouteGeo.path(Tower.INTERWEAVE, Tower.GLITCH)

    @Test fun towerDistance_isAbout280m() {
        assertEquals(280.0, TowerGeo.towerDistanceM, 30.0)
        assertTrue(TowerGeo.walkSec() in 200..400)
    }

    @Test fun towerAt_detectsWithinRadius() {
        assertEquals(Tower.INTERWEAVE, TowerGeo.towerAt(TowerGeo.interweave))
        assertEquals(Tower.GLITCH, TowerGeo.towerAt(TowerGeo.glitch))
        assertNull(TowerGeo.towerAt(TowerGeo.lerp(TowerGeo.interweave, TowerGeo.glitch, 0.5)))
    }

    @Test fun snap_progressAlongRoute() {
        val mid = RouteGeo.snap(path, TowerGeo.lerp(TowerGeo.interweave, TowerGeo.glitch, 0.5))
        assertEquals(0.5, mid.progress, 0.02)
        assertEquals(1.0, RouteGeo.snap(path, TowerGeo.glitch).progress, 0.01)
        assertEquals(0.0, RouteGeo.snap(path, TowerGeo.interweave).progress, 0.01)
    }

    @Test fun progress_monotonicUnderJitter() {
        val t = ProgressTracker()
        var last = 0.0
        val fracs = listOf(0.1, 0.2, 0.18, 0.3, 0.29, 0.5, 0.48, 0.7, 0.9)
        fracs.forEach { f ->
            val s = t.update(RouteGeo.snap(path, TowerGeo.lerp(TowerGeo.interweave, TowerGeo.glitch, f)))
            assertTrue("went back at $f", s.progress >= last - 1e-9)
            last = s.progress
        }
    }

    @Test fun arrival_firesOnceDespiteJitter() {
        val d = ArrivalDetector()
        val dists = listOf(120.0, 60.0, 80.0, 60.0, 50.0, 40.0, 75.0, 30.0, 20.0)
        val fired = dists.count { d.onFix(it, 5.0, 60_000) }
        assertEquals(1, fired)
    }

    @Test fun arrival_notRightAfterDeparture() {
        val d = ArrivalDetector()
        assertFalse(d.onFix(10.0, 5.0, 1_000))
        assertFalse(d.onFix(10.0, 5.0, 2_000))
    }

    @Test fun departure_needsDistanceAndSpeed() {
        val d = DepartureDetector()
        assertFalse(d.onFix(60.0, 0.5))
        assertFalse(d.onFix(60.0, 3.0))
        assertTrue(d.onFix(70.0, 3.0))
    }

    @Test fun boarding_needsConsecutiveFixesNearMovingShuttle() {
        val b = BoardingDetector()
        val p = TowerGeo.lerp(TowerGeo.interweave, TowerGeo.glitch, 0.4)
        val s = ShuttleState(status = ShuttleStatus.EN_ROUTE, lat = p.lat, lng = p.lng, speed = 4.0, connected = true)
        assertFalse(b.onFix(p, 4.0, 10.0, s))
        assertFalse(b.onFix(p, 4.0, 10.0, s))
        assertTrue(b.onFix(p, 4.0, 10.0, s))
        b.reset()
        assertFalse(b.onFix(p, 0.0, 10.0, s)) // standing still: not on board
    }

    // ---- queue
    private val now = 1_000_000_000L
    private fun e(uid: String, t: Tower, st: QueueStatus, since: Long = now - 60_000, seen: Long = now) =
        QueueEntry(uid, t, st, since, seen)

    @Test fun queue_countsPerTower_comingVsWaiting() {
        val s = QueueAggregator.summarize(listOf(
            e("a", Tower.INTERWEAVE, QueueStatus.WAITING), e("b", Tower.INTERWEAVE, QueueStatus.COMING),
            e("c", Tower.GLITCH, QueueStatus.WAITING, since = now - 400_000),
        ), now)
        assertEquals(1, s.interweave.waiting); assertEquals(1, s.interweave.coming)
        assertEquals(1, s.glitch.waiting); assertEquals(400, s.glitch.oldestWaitSec(now))
        assertEquals(3, s.total)
    }

    @Test fun queue_staleEntriesIgnored() {
        val s = QueueAggregator.summarize(listOf(e("a", Tower.GLITCH, QueueStatus.WAITING, seen = now - 181_000)), now)
        assertEquals(0, s.total)
    }

    @Test fun queue_renotifyIsIdempotent_noCooldownNoDuplicates() {
        // the database stores entries keyed by uid; simulate notify / cancel / notify / notify quickly
        val db = linkedMapOf<String, QueueEntry>()
        db["u1"] = e("u1", Tower.GLITCH, QueueStatus.COMING)
        db.remove("u1")
        db["u1"] = e("u1", Tower.GLITCH, QueueStatus.COMING)
        db["u1"] = e("u1", Tower.GLITCH, QueueStatus.WAITING)
        assertEquals(1, QueueAggregator.summarize(db.values, now).glitch.total)
        // even a list with a duplicate snapshot counts once
        assertEquals(1, QueueAggregator.summarize(db.values + db.values, now).glitch.total)
    }
}
