package ph.edu.ciit.shuttletracker.domain

/** Counts for one tower. */
data class TowerQueue(
    val waiting: Int = 0,
    val coming: Int = 0,
    /** Server ms of the oldest entry (waiting or coming), null if empty. */
    val oldestSince: Long? = null,
) {
    val total: Int get() = waiting + coming
    fun oldestWaitSec(nowMs: Long): Int? = oldestSince?.let { ((nowMs - it) / 1000).toInt().coerceAtLeast(0) }
}

data class QueueSummary(val interweave: TowerQueue = TowerQueue(), val glitch: TowerQueue = TowerQueue()) {
    fun at(t: Tower) = if (t == Tower.INTERWEAVE) interweave else glitch
    val total: Int get() = interweave.total + glitch.total
}

object QueueAggregator {
    /** A queue entry whose heartbeat is older than this is ignored (ghost student). */
    const val STALE_AFTER_MS = 180_000L

    fun fresh(entries: Collection<QueueEntry>, nowMs: Long): List<QueueEntry> =
        entries.filter { nowMs - it.lastSeen <= STALE_AFTER_MS }

    /**
     * Entries are keyed by uid in the database, so a student pressing "I'm waiting" again overwrites the same
     * entry: counts can never contain duplicates. [distinctBy] protects against a list built from several
     * snapshots anyway.
     */
    fun summarize(entries: Collection<QueueEntry>, nowMs: Long): QueueSummary {
        val live = fresh(entries, nowMs).distinctBy { it.uid }
        fun of(t: Tower): TowerQueue {
            val here = live.filter { it.tower == t }
            return TowerQueue(
                waiting = here.count { it.status == QueueStatus.WAITING },
                coming = here.count { it.status == QueueStatus.COMING },
                oldestSince = here.minOfOrNull { it.since },
            )
        }
        return QueueSummary(of(Tower.INTERWEAVE), of(Tower.GLITCH))
    }
}
