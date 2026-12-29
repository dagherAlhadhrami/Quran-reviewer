package com.example.quranreviewer.data

/**
 * Earlier versions shipped Al-Muddathir (74) with ayah 56 merged into 55, so 55 was the last ayah
 * that could be chosen. A saved range ending there meant the end of the surah; extend it to 56 so
 * the final ayah is not dropped. Review scheduling is left untouched.
 */
private fun fixedEndAyah(endSurah: Int, endAyah: Int): Int =
    if (endSurah == 74 && endAyah == 55) 56 else endAyah

fun MemorizedPage.withFixedRange(): MemorizedPage {
    val fixed = fixedEndAyah(endSurah, endAyah)
    return if (fixed == endAyah) this else copy(endAyah = fixed)
}

fun MemorizationTarget.withFixedRange(): MemorizationTarget {
    val fixed = fixedEndAyah(endSurah, endAyah)
    return if (fixed == endAyah) this else copy(endAyah = fixed)
}
