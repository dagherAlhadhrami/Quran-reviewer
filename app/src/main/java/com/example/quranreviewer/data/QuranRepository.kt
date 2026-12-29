package com.example.quranreviewer.data

import android.content.Context
import com.google.gson.Gson

class QuranRepository(private val context: Context) {

    private val gson = Gson()
    private val cache = mutableMapOf<Int, SurahJson>()
    private var availableFileNames: Array<String>? = null

    private fun getFileNames(): Array<String> {
        if (availableFileNames == null) {
            availableFileNames = context.assets.list("surah") ?: emptyArray()
        }
        return availableFileNames!!
    }

    private fun getSurahFileName(surahNumber: Int): String? {
        val prefix = surahNumber.toString().padStart(3, '0')
        return getFileNames().firstOrNull { it.startsWith(prefix) }
    }

    fun loadSurah(surahNumber: Int): SurahJson? {
        cache[surahNumber]?.let { return it }
        val fileName = getSurahFileName(surahNumber) ?: return null
        return try {
            val json = context.assets.open("surah/$fileName").bufferedReader().readText()
            val surah = gson.fromJson(json, SurahJson::class.java)
            cache[surahNumber] = surah
            surah
        } catch (e: Exception) {
            null
        }
    }

    fun loadMushafIndex(): MushafIndex = try {
        MushafIndex.parse(
            context.assets.open("mushaf_pages.json").bufferedReader().use { it.readText() }
        )
    } catch (e: Exception) {
        MushafIndex.EMPTY
    }

    fun getAyahsForPage(page: MemorizedPage): List<AyahWithSurah> {
        val result = mutableListOf<AyahWithSurah>()
        for (surahNum in page.startSurah..page.endSurah) {
            val surah = loadSurah(surahNum) ?: continue
            val startAyah = if (surahNum == page.startSurah) page.startAyah else 1
            val endAyah = if (surahNum == page.endSurah) page.endAyah else Int.MAX_VALUE
            surah.ayahs
                .filter { it.ayahNumber in startAyah..endAyah }
                .forEach { ayah ->
                    result.add(AyahWithSurah(surah.surah, surahNum, ayah))
                }
        }
        return result
    }

    fun getAvailableSurahNumbers(): List<Int> {
        return getFileNames()
            .mapNotNull { it.take(3).toIntOrNull() }
            .sorted()
    }

    fun getSurahName(surahNumber: Int): String {
        return loadSurah(surahNumber)?.surah ?: "سورة $surahNumber"
    }

    fun getAyahCount(surahNumber: Int): Int {
        return loadSurah(surahNumber)?.ayahs?.size ?: 0
    }

    fun isValidRange(startSurah: Int, startAyah: Int, endSurah: Int, endAyah: Int): Boolean {
        if (startSurah > endSurah) return false
        if (startSurah == endSurah && startAyah > endAyah) return false
        val startCount = getAyahCount(startSurah)
        val endCount = getAyahCount(endSurah)
        if (startCount == 0 || endCount == 0) return false
        if (startAyah < 1 || startAyah > startCount) return false
        if (endAyah < 1 || endAyah > endCount) return false
        return true
    }
}
