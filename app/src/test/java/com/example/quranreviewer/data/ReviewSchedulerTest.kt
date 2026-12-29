package com.example.quranreviewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewSchedulerTest {

    private val day = 24L * 60 * 60 * 1000
    private val start = 1_800_000_000_000L

    private fun page(interval: Int = 1, count: Int = 0, ease: Float = 2.5f, next: Long = start) =
        MemorizedPage(
            startSurah = 2, startAyah = 1, endSurah = 2, endAyah = 5,
            intervalDays = interval, reviewCount = count, easeFactor = ease, nextReviewDate = next
        )

    /** Rates the page on each due date and returns the resulting intervals. */
    private fun intervals(first: MemorizedPage, rating: Rating, times: Int): List<Int> {
        var page = first
        return List(times) {
            page = ReviewScheduler.applyRating(page, rating, page.nextReviewDate)
            page.intervalDays
        }
    }

    @Test
    fun `strong ratings double the interval`() {
        assertEquals(listOf(3, 7, 14, 28, 56, 112, 224), intervals(page(), Rating.STRONG, 7))
    }

    @Test
    fun `medium ratings grow slowly`() {
        assertEquals(listOf(1, 3, 4, 5, 7, 9, 12), intervals(page(), Rating.MEDIUM, 7))
    }

    @Test
    fun `weak brings the page back tomorrow and it can still grow again`() {
        val weak = ReviewScheduler.applyRating(page(262, 6), Rating.WEAK, start)
        assertEquals(1, weak.intervalDays)
        assertEquals(start + day, weak.nextReviewDate)
        assertEquals(listOf(2, 3, 4), intervals(weak, Rating.MEDIUM, 3))
    }

    @Test
    fun `strong always grows at least as fast as medium`() {
        for (ease in listOf(1.3f, 1.8f, 2.5f)) for (interval in 1..300) {
            val p = page(interval, 5, ease)
            val strong = ReviewScheduler.applyRating(p, Rating.STRONG, start).intervalDays
            val medium = ReviewScheduler.applyRating(p, Rating.MEDIUM, start).intervalDays
            assertTrue("$ease $interval", strong >= medium && medium > interval)
        }
    }

    @Test
    fun `early strong review soon after the last one keeps the schedule`() {
        val p = page(100, 5, next = start + 99 * day)
        val rated = ReviewScheduler.applyRating(p, Rating.STRONG, start)
        assertEquals(p.copy(reviewCount = 6), rated)
    }

    @Test
    fun `early strong review near the due date extends from the days passed`() {
        val p = page(100, 5, next = start + 10 * day)
        val rated = ReviewScheduler.applyRating(p, Rating.STRONG, start)
        assertEquals(180, rated.intervalDays)
        assertEquals(start + 180 * day, rated.nextReviewDate)
    }

    @Test
    fun `rating repeatedly in one day does not push the page away`() {
        var p = page()
        repeat(6) { p = ReviewScheduler.applyRating(p, Rating.STRONG, start) }
        assertEquals(start + 3 * day, p.nextReviewDate)
    }

    @Test
    fun `surah groups are ordered and include pages shared between surahs`() {
        val last = MemorizedPage("604", 112, 1, 114, 6)
        val second = MemorizedPage("3", 2, 6, 2, 16)
        val first = MemorizedPage("2", 2, 1, 2, 5)
        val groups = listOf(last, second, first).groupBySurah()
        assertEquals(listOf(2, 112, 113, 114), groups.map { it.surahNumber })
        assertEquals(listOf("2", "3"), groups[0].pages.map { it.id })
        assertEquals(listOf("604"), groups[2].pages.map { it.id })
    }
}
