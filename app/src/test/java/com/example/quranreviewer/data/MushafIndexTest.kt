package com.example.quranreviewer.data

import com.google.gson.Gson
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs against the real bundled assets, so it also guards against missing or broken files. */
class MushafIndexTest {

    // Gradle runs unit tests with the module directory as the working directory.
    private val assets = File("src/main/assets")
    private val index = MushafIndex.parse(File(assets, "mushaf_pages.json").readText())
    private val surahs = File(assets, "surah").listFiles()!!.sortedBy { it.name }
        .map { Gson().fromJson(it.readText(), SurahJson::class.java) }

    @Test
    fun `all 114 surahs are bundled with 6236 consecutively numbered ayahs`() {
        assertEquals((1..114).toList(), surahs.map { it.number })
        surahs.forEach { s ->
            assertEquals(s.surah, (1..s.ayahs.size).toList(), s.ayahs.map { it.ayahNumber })
            assertTrue(s.surah, s.ayahs.all { it.text.isNotBlank() && it.tafsir.isNotEmpty() })
        }
        assertEquals(6236, surahs.sumOf { it.ayahs.size })
    }

    @Test
    fun `604 pages cover every ayah exactly once and in order`() {
        assertEquals((1..604).toList(), index.pages.map { it.number })
        val fromPages = index.pages.flatMap { p ->
            (p.startSurah..p.endSurah).flatMap { s ->
                val first = if (s == p.startSurah) p.startAyah else 1
                val last = if (s == p.endSurah) p.endAyah else surahs[s - 1].ayahs.size
                (first..last).map { s to it }
            }
        }
        assertEquals(surahs.flatMap { s -> s.ayahs.map { s.number to it.ayahNumber } }, fromPages)
    }

    @Test
    fun `page surah names match the surah files`() {
        index.pages.forEach { p ->
            (p.startSurah..p.endSurah).forEach { assertEquals(surahs[it - 1].surah, index.surahName(it)) }
            assertEquals((p.startSurah..p.endSurah).map { surahs[it - 1].surah }, p.surahs)
        }
    }

    @Test
    fun `hand typed range of a whole page gets its page number`() {
        val page = MemorizedPage(startSurah = 2, startAyah = 1, endSurah = 2, endAyah = 5)
        assertEquals(2, index.pageNumberOf(page.range))
        assertNull(index.pageNumberOf(page.copy(endAyah = 4).range))
    }

    @Test
    fun `number search puts the exact page first`() {
        assertEquals(listOf(60, 600, 601, 602, 603, 604), index.search("60").map { it.number })
        assertEquals(255, index.search("٢٥٥").single().number)
        assertTrue(index.search("605").isEmpty())
    }

    @Test
    fun `name search ignores hamza and finds surahs in the middle of a page`() {
        assertEquals(151, index.search("الاعراف").first().number)
        assertEquals(listOf(604), index.search("سورة الفلق").map { it.number })
    }

    @Test
    fun `memorized page keeps the range and names`() {
        val page = index.pages.last().toMemorizedPage()
        assertEquals(AyahRange(112, 1, 114, 6), page.range)
        assertEquals("صفحة 604 • الإخلاص (1) → الناس (6)", index.titleOf(page))
    }
}
