package dev.graphite.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class SuggestTest {
    private val hour = 3_600_000L
    private val now = 1_000L * hour

    @Test
    fun bucketsCoverTheDay() {
        assertEquals(0, Suggest.bucket(0))
        assertEquals(2, Suggest.bucket(9))
        assertEquals(5, Suggest.bucket(23))
    }

    @Test
    fun recordCountsTotalAndTimeSlot() {
        val s = Suggest.record(Suggest.record(null, 9, 5L), 22, 7L)
        assertEquals(2, s.total)
        assertEquals(7L, s.last)
        assertEquals(listOf(0, 0, 1, 0, 0, 1), s.buckets)
    }

    @Test
    fun neverOpenedAppsAreNotSuggested() {
        assertEquals(emptyList<String>(), Suggest.rank(emptyMap(), listOf("a", "b"), 9, now, 4))
    }

    @Test
    fun timeOfDayBeatsRawTotals() {
        val old = now - 100 * hour
        val stats = mapOf(
            // Opened 5 times, always in the evening.
            "evening" to LaunchStat(5, old, listOf(0, 0, 0, 0, 5, 0)),
            // Opened 3 times, always in the morning.
            "morning" to LaunchStat(3, old, listOf(0, 0, 3, 0, 0, 0)),
        )
        assertEquals(listOf("morning", "evening"), Suggest.rank(stats, listOf("evening", "morning"), 9, now, 4))
        assertEquals(listOf("evening", "morning"), Suggest.rank(stats, listOf("evening", "morning"), 18, now, 4))
    }

    @Test
    fun respectsLimitAndCandidates() {
        val stats = mapOf(
            "a" to LaunchStat(9, now, List(6) { 0 }),
            "b" to LaunchStat(5, now, List(6) { 0 }),
            "c" to LaunchStat(1, now, List(6) { 0 }),
        )
        assertEquals(listOf("b"), Suggest.rank(stats, listOf("b", "c"), 9, now, 1))
    }
}
