package com.example.quranreviewer.data

import com.google.gson.Gson

/** A contiguous span of ayahs, used to match saved pages against printed mushaf pages. */
data class AyahRange(
    val startSurah: Int,
    val startAyah: Int,
    val endSurah: Int,
    val endAyah: Int
)

val MemorizedPage.range: AyahRange
    get() = AyahRange(startSurah, startAyah, endSurah, endAyah)

val MemorizationTarget.range: AyahRange
    get() = AyahRange(startSurah, startAyah, endSurah, endAyah)

/** One page of the 604-page Madinah mushaf. [surahs] names every surah appearing on it. */
data class MushafPage(
    val number: Int,
    val juz: Int,
    val startSurah: Int,
    val startAyah: Int,
    val endSurah: Int,
    val endAyah: Int,
    val surahs: List<String>
) {
    val range: AyahRange
        get() = AyahRange(startSurah, startAyah, endSurah, endAyah)

    fun toMemorizedPage(): MemorizedPage = MemorizedPage(
        startSurah = startSurah,
        startAyah = startAyah,
        endSurah = endSurah,
        endAyah = endAyah,
        startSurahName = surahs.first(),
        endSurahName = surahs.last()
    )

    fun toMemorizationTarget(): MemorizationTarget = MemorizationTarget(
        startSurah = startSurah,
        startAyah = startAyah,
        endSurah = endSurah,
        endAyah = endAyah,
        startSurahName = surahs.first(),
        endSurahName = surahs.last()
    )
}

/**
 * Page boundaries of the Madinah mushaf, read from assets/mushaf_pages.json.
 *
 * The boundaries follow the King Fahd Complex's current Hafs data. The older 1405 AH print (also
 * used by Tanzil) starts 25 of the 604 pages at a slightly different ayah.
 *
 * Page numbers are looked up from the ayah range rather than stored on [MemorizedPage], so pages
 * that were typed in by hand or restored from an older backup get their number too.
 */
class MushafIndex(val pages: List<MushafPage>) {

    private val numberByRange: Map<AyahRange, Int> = pages.associate { it.range to it.number }

    private val surahNames: Map<Int, String> = pages
        .flatMap { page -> page.surahs.mapIndexed { i, name -> page.startSurah + i to name } }
        .toMap()

    fun surahName(number: Int): String = surahNames[number] ?: number.toString()

    /** The mushaf page covering exactly [range], or null if the range is not one whole page. */
    fun pageNumberOf(range: AyahRange): Int? = numberByRange[range]

    fun titleOf(page: MemorizedPage): String = withNumber(page.range, page.label)

    fun titleOf(target: MemorizationTarget): String = withNumber(target.range, target.label)

    private fun withNumber(range: AyahRange, label: String): String =
        pageNumberOf(range)?.let { "صفحة $it • $label" } ?: label

    /**
     * Finds pages by number or surah name. A number lists the exact page first, then the pages
     * starting with those digits.
     */
    fun search(query: String): List<MushafPage> {
        val text = query.trim()
        if (text.isEmpty()) return pages

        // toIntOrNull also accepts Arabic-Indic digits.
        val number = text.toIntOrNull()
        if (number != null) {
            val prefix = number.toString()
            return pages
                .filter { it.number.toString().startsWith(prefix) }
                .sortedByDescending { it.number == number }
        }

        val name = normalizeArabic(text).removePrefix("سوره ")
        return pages.filter { page -> page.surahs.any { normalizeArabic(it).contains(name) } }
    }

    companion object {
        val EMPTY = MushafIndex(emptyList())

        fun parse(json: String): MushafIndex =
            MushafIndex(Gson().fromJson(json, Array<MushafPage>::class.java).toList())

        /** Makes "الاعراف" match "الأعراف": drops diacritics and unifies letter variants. */
        private fun normalizeArabic(text: String): String = text
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
            .replace(Regex("[أإآٱ]"), "ا")
            .replace('ى', 'ي')
            .replace('ة', 'ه')
    }
}
