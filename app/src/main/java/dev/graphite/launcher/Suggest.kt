package dev.graphite.launcher

/** How often an app was opened: in total, most recently, and per four-hour slot of the day. */
data class LaunchStat(
    val total: Int = 0,
    val last: Long = 0L,
    val buckets: List<Int> = List(Suggest.BUCKETS) { 0 },
)

/** Picks the apps most likely to be wanted right now. Pure Kotlin so it can be unit tested. */
object Suggest {
    const val BUCKETS = 6
    private const val HOUR_MS = 3_600_000L

    fun bucket(hourOfDay: Int): Int = (hourOfDay / 4).coerceIn(0, BUCKETS - 1)

    fun record(stat: LaunchStat?, hourOfDay: Int, now: Long): LaunchStat {
        val s = stat ?: LaunchStat()
        val b = bucket(hourOfDay)
        return LaunchStat(
            total = s.total + 1,
            last = now,
            buckets = s.buckets.mapIndexed { i, v -> if (i == b) v + 1 else v },
        )
    }

    /**
     * Ranks [candidates] by use at this time of day, overall use and recency.
     * Apps never opened are left out, so the row stays empty on a fresh install.
     */
    fun rank(
        stats: Map<String, LaunchStat>,
        candidates: List<String>,
        hourOfDay: Int,
        now: Long,
        limit: Int,
    ): List<String> {
        val b = bucket(hourOfDay)
        return candidates
            .mapNotNull { key ->
                val s = stats[key] ?: return@mapNotNull null
                if (s.total <= 0) return@mapNotNull null
                val age = now - s.last
                val recency = when {
                    age < HOUR_MS -> 4
                    age < 24 * HOUR_MS -> 2
                    else -> 0
                }
                key to (s.buckets.getOrElse(b) { 0 } * 3 + s.total + recency)
            }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .take(limit)
            .map { it.first }
    }
}
