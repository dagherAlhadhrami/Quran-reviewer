package com.example.quranreviewer.data

import com.google.gson.annotations.SerializedName
import java.util.UUID

data class TafsirEntry(
    val type: String,
    val text: String
)

data class Ayah(
    @SerializedName("ayah_number") val ayahNumber: Int,
    val text: String,
    @SerializedName("tafsir") val tafsir: List<TafsirEntry>
)

data class SurahJson(
    val surah: String,
    val number: Int,
    val ayahs: List<Ayah>
)

data class AyahWithSurah(
    val surahName: String,
    val surahNumber: Int,
    val ayah: Ayah
)

enum class Rating { WEAK, MEDIUM, STRONG }

data class MemorizationTarget(
    val startSurah: Int,
    val startAyah: Int,
    val endSurah: Int,
    val endAyah: Int,
    val startSurahName: String = "",
    val endSurahName: String = ""
) {
    val label: String
        get() = if (startSurah == endSurah && startSurahName.isNotBlank()) {
            "$startSurahName $startAyah–$endAyah"
        } else {
            "${startSurahName.ifBlank { "س$startSurah" }} ($startAyah) → ${endSurahName.ifBlank { "س$endSurah" }} ($endAyah)"
        }
}

fun MemorizationTarget.toMemorizedPage(): MemorizedPage = MemorizedPage(
    startSurah = startSurah,
    startAyah = startAyah,
    endSurah = endSurah,
    endAyah = endAyah,
    startSurahName = startSurahName,
    endSurahName = endSurahName
)

data class MemorizedPage(
    val id: String = UUID.randomUUID().toString(),
    val startSurah: Int,
    val startAyah: Int,
    val endSurah: Int,
    val endAyah: Int,
    val startSurahName: String = "",
    val endSurahName: String = "",
    val intervalDays: Int = 1,
    val easeFactor: Float = 2.5f,
    val nextReviewDate: Long = System.currentTimeMillis(),
    val reviewCount: Int = 0
) {
    val label: String
        get() {
            val start = "${startSurahName.ifBlank { "س$startSurah" }} ($startAyah)"
            val end = "${endSurahName.ifBlank { "س$endSurah" }} ($endAyah)"
            return if (startSurah == endSurah && startSurahName.isNotBlank()) {
                "${startSurahName} $startAyah–$endAyah"
            } else {
                "$start → $end"
            }
        }

    val isDueToday: Boolean
        get() = nextReviewDate <= System.currentTimeMillis()

    val nextReviewDays: Int
        get() {
            val diffMs = nextReviewDate - System.currentTimeMillis()
            return if (diffMs <= 0) 0 else ((diffMs / (24L * 60 * 60 * 1000)) + 1).toInt()
        }
}
