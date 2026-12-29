package com.example.quranreviewer.data

import kotlin.math.roundToInt

/** Decides when a page comes back for review after it is rated. */
object ReviewScheduler {

    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val MEDIUM_GROWTH = 1.3f

    fun applyRating(
        page: MemorizedPage,
        rating: Rating,
        now: Long = System.currentTimeMillis()
    ): MemorizedPage {
        if (rating == Rating.WEAK) {
            return page.copy(
                intervalDays = 1,
                easeFactor = maxOf(1.3f, page.easeFactor - 0.2f),
                nextReviewDate = now + DAY_MS,
                reviewCount = page.reviewCount + 1
            )
        }
        if (page.nextReviewDate > now) return applyEarlyRating(page, rating, now)

        val newInterval = when (page.reviewCount) {
            0 -> if (rating == Rating.STRONG) 3 else 1
            1 -> if (rating == Rating.STRONG) 7 else 3
            // At least one day longer, or rounding would keep short intervals stuck forever.
            else -> maxOf(page.intervalDays + 1, grow(page.intervalDays, page, rating))
        }
        return page.copy(
            intervalDays = newInterval,
            easeFactor = if (rating == Rating.STRONG) minOf(2.5f, page.easeFactor + 0.1f)
            else page.easeFactor,
            nextReviewDate = now + newInterval * DAY_MS,
            reviewCount = page.reviewCount + 1
        )
    }

    /**
     * A page reviewed before it is due (common when reviewing a whole surah) only earns credit for
     * the days that really passed, and is never moved to an earlier date than it already had.
     */
    private fun applyEarlyRating(page: MemorizedPage, rating: Rating, now: Long): MemorizedPage {
        val lastReview = page.nextReviewDate - page.intervalDays * DAY_MS
        val daysPassed = ((now - lastReview) / DAY_MS).toInt().coerceAtLeast(0)
        val newInterval = grow(daysPassed, page, rating)
        val newDate = now + newInterval * DAY_MS
        val reviewed = page.copy(reviewCount = page.reviewCount + 1)
        return if (newDate <= page.nextReviewDate) reviewed
        else reviewed.copy(intervalDays = newInterval, nextReviewDate = newDate)
    }

    /**
     * STRONG multiplies by 1.4 to 2.0 depending on the page's ease (1.3 to 2.5), so it always
     * grows faster than MEDIUM.
     */
    private fun grow(days: Int, page: MemorizedPage, rating: Rating): Int {
        val factor = if (rating == Rating.STRONG) 1.4f + (page.easeFactor - 1.3f) * 0.5f
        else MEDIUM_GROWTH
        return (days * factor).roundToInt()
    }
}
