package com.example.quranreviewer.data

/** Pages of one surah, in mushaf order. */
data class SurahGroup(
    val surahNumber: Int,
    val pages: List<MemorizedPage>
)

/** Groups pages by surah. A page containing several surahs is listed under each of them. */
fun List<MemorizedPage>.groupBySurah(): List<SurahGroup> =
    flatMap { page -> (page.startSurah..page.endSurah).map { it to page } }
        .groupBy({ it.first }, { it.second })
        .toSortedMap()
        .map { (surah, pages) ->
            SurahGroup(surah, pages.sortedWith(compareBy({ it.startSurah }, { it.startAyah })))
        }
