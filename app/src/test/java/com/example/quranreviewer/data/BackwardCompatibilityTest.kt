package com.example.quranreviewer.data

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Data written by version 1.0 must keep loading with its review history intact. */
class BackwardCompatibilityTest {

    // Exactly the fields version 1.0 stored in SharedPreferences and in backup files.
    private val storedPages = """[
        {"id":"a","startSurah":2,"startAyah":1,"endSurah":2,"endAyah":5,
         "startSurahName":"البقرة","endSurahName":"البقرة","intervalDays":17,"easeFactor":2.3,
         "nextReviewDate":1790000000000,"reviewCount":6},
        {"id":"b","startSurah":74,"startAyah":48,"endSurah":74,"endAyah":55,
         "startSurahName":"المدثر","endSurahName":"المدثر","intervalDays":7,"easeFactor":2.1,
         "nextReviewDate":1791000000000,"reviewCount":3}]"""

    private val expected = listOf(
        MemorizedPage("a", 2, 1, 2, 5, "البقرة", "البقرة", 17, 2.3f, 1790000000000, 6),
        MemorizedPage("b", 74, 48, 74, 56, "المدثر", "المدثر", 7, 2.1f, 1791000000000, 3)
    )

    @Test
    fun `stored pages keep their history`() {
        val type = object : TypeToken<List<MemorizedPage>>() {}.type
        val pages: List<MemorizedPage> = Gson().fromJson(storedPages, type)
        assertEquals(expected, pages.map { it.withFixedRange() })
    }

    @Test
    fun `old backup restores with its history`() {
        val result = BackupManager.parseBackupJson(
            """{"schemaVersion":1,"appVersionCode":1,"exportedAt":1,"pages":$storedPages,
                "memorizeTarget":{"startSurah":74,"startAyah":48,"endSurah":74,"endAyah":55,
                "startSurahName":"المدثر","endSurahName":"المدثر"}}"""
        )
        assertTrue(result is ImportResult.Success)
        result as ImportResult.Success
        assertEquals(expected, result.pages)
        assertEquals(56, result.plan.single().endAyah)
    }

    @Test
    fun `other ranges are left alone`() {
        val page = MemorizedPage(startSurah = 74, startAyah = 1, endSurah = 74, endAyah = 54)
        assertEquals(page, page.withFixedRange())
        val later = MemorizedPage(startSurah = 55, startAyah = 1, endSurah = 55, endAyah = 55)
        assertEquals(later, later.withFixedRange())
    }
}
