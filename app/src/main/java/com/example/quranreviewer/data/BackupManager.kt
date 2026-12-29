package com.example.quranreviewer.data

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import java.time.LocalDate
import java.util.UUID

/**
 * Manual backup of user progress.
 *
 * Only the two SharedPreferences keys written by [SectionStorage] are backed up: the memorized
 * pages with their spaced-repetition state, and the memorization plan. The bundled
 * surah/tafsir assets are static and deliberately never included.
 */
const val CURRENT_SCHEMA_VERSION = 1

data class BackupFile(
    @SerializedName("schemaVersion") val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    @SerializedName("appVersionCode") val appVersionCode: Int = 1,
    @SerializedName("exportedAt") val exportedAt: Long = 0L,
    @SerializedName("pages") val pages: List<MemorizedPage>? = null,
    /** First page of the plan. Version 1.0 wrote and reads only this one. */
    @SerializedName("memorizeTarget") val memorizeTarget: MemorizationTarget? = null,
    @SerializedName("memorizePlan") val memorizePlan: List<MemorizationTarget>? = null
)

sealed class ImportResult {
    data class Success(
        val pages: List<MemorizedPage>,
        val plan: List<MemorizationTarget>
    ) : ImportResult() {
        val count: Int get() = pages.size
    }

    data class Error(val messageAr: String) : ImportResult()
}

object BackupManager {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun defaultFileName(): String = "quran-backup-${LocalDate.now()}.json"

    fun buildBackupJson(
        pages: List<MemorizedPage>,
        plan: List<MemorizationTarget>,
        appVersionCode: Int = 1,
        exportedAt: Long = System.currentTimeMillis()
    ): String = gson.toJson(
        BackupFile(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appVersionCode = appVersionCode,
            exportedAt = exportedAt,
            pages = pages,
            memorizeTarget = plan.firstOrNull(),
            memorizePlan = plan
        )
    )

    /**
     * Parses a backup file defensively.
     *
     * [SectionStorage.loadPages] swallows every exception and returns an empty list, so anything
     * that gets past this function and into storage can silently destroy the user's progress.
     * Nothing is written unless this returns [ImportResult.Success].
     *
     * Range fields (surah/ayah) are rejected outright when out of bounds -- they cannot be
     * repaired and signal a corrupt or foreign file. Scheduling fields (interval, ease factor,
     * next review date) are repaired to safe defaults instead, since a sane value exists and the
     * worst outcome is a page falling due immediately.
     *
     * Note this deliberately does NOT call [QuranRepository.isValidRange]: validating against the
     * bundled surah assets would discard legitimate saved pages if one were missing or unreadable.
     */
    fun parseBackupJson(json: String): ImportResult {
        val root = try {
            JsonParser.parseString(json)
        } catch (e: Exception) {
            return ImportResult.Error("تعذّر قراءة الملف: المحتوى ليس بصيغة JSON صالحة.")
        }

        if (root == null || !root.isJsonObject) {
            return ImportResult.Error("هذا الملف ليس نسخة احتياطية من التطبيق.")
        }
        val obj: JsonObject = root.asJsonObject

        val versionEl = obj.get("schemaVersion")
        if (versionEl == null || !versionEl.isJsonPrimitive) {
            return ImportResult.Error("هذا الملف ليس نسخة احتياطية من التطبيق.")
        }
        val version = try {
            versionEl.asInt
        } catch (e: Exception) {
            return ImportResult.Error("هذا الملف ليس نسخة احتياطية من التطبيق.")
        }
        if (version > CURRENT_SCHEMA_VERSION) {
            return ImportResult.Error(
                "هذه النسخة الاحتياطية أُنشئت بإصدار أحدث من التطبيق. حدِّث التطبيق ثم أعد المحاولة."
            )
        }

        val pagesEl = obj.get("pages")
        if (pagesEl == null || !pagesEl.isJsonArray) {
            return ImportResult.Error("الملف لا يحتوي على قائمة الصفحات.")
        }

        val parsed = try {
            gson.fromJson(obj, BackupFile::class.java)
        } catch (e: Exception) {
            return ImportResult.Error("تعذّر قراءة محتوى النسخة الاحتياطية.")
        } ?: return ImportResult.Error("تعذّر قراءة محتوى النسخة الاحتياطية.")

        val rawPages = parsed.pages
            ?: return ImportResult.Error("الملف لا يحتوي على قائمة الصفحات.")

        val now = System.currentTimeMillis()
        val repaired = mutableListOf<MemorizedPage>()
        val seenIds = mutableSetOf<String>()

        for (raw in rawPages) {
            // Gson instantiates via Unsafe, so declared non-null fields can still arrive null.
            val page: MemorizedPage? = raw
            if (page == null) {
                return ImportResult.Error("الملف يحتوي على صفحة فارغة غير صالحة.")
            }
            if (page.startSurah !in 1..114 || page.endSurah !in 1..114) {
                return ImportResult.Error(
                    "الملف يحتوي على بيانات غير صالحة (رقم سورة خارج النطاق ١-١١٤)."
                )
            }
            if (page.startSurah > page.endSurah) {
                return ImportResult.Error("الملف يحتوي على نطاق غير صالح (بداية بعد النهاية).")
            }
            if (page.startAyah < 1 || page.endAyah < 1) {
                return ImportResult.Error("الملف يحتوي على رقم آية غير صالح.")
            }
            if (page.startSurah == page.endSurah && page.startAyah > page.endAyah) {
                return ImportResult.Error("الملف يحتوي على نطاق غير صالح (بداية بعد النهاية).")
            }

            val rawId: String? = page.id
            val id = rawId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            if (!seenIds.add(id)) continue

            // Surah names are declared non-null but Gson leaves them null when the JSON omits
            // them, and MemorizedPage.label dereferences both -- so repair them here or the
            // import crashes with an NPE inside copy().
            val rawStartName: String? = page.startSurahName
            val rawEndName: String? = page.endSurahName

            repaired.add(
                page.copy(
                    id = id,
                    startSurahName = rawStartName ?: "",
                    endSurahName = rawEndName ?: "",
                    intervalDays = if (page.intervalDays < 1) 1 else page.intervalDays,
                    easeFactor = when {
                        page.easeFactor <= 0f -> 2.5f
                        else -> page.easeFactor.coerceIn(1.3f, 2.5f)
                    },
                    nextReviewDate = if (page.nextReviewDate <= 0L) now else page.nextReviewDate,
                    reviewCount = if (page.reviewCount < 0) 0 else page.reviewCount
                ).withFixedRange()
            )
        }

        val rawPlan: List<MemorizationTarget?> =
            parsed.memorizePlan ?: listOf(parsed.memorizeTarget)
        val plan = rawPlan.mapNotNull { repairTarget(it) }.distinctBy { it.range }

        return ImportResult.Success(pages = repaired, plan = plan)
    }

    /** Returns null for an unusable target: losing one is minor, unlike rejecting the backup. */
    private fun repairTarget(raw: MemorizationTarget?): MemorizationTarget? {
        if (raw == null ||
            raw.startSurah !in 1..114 || raw.endSurah !in 1..114 ||
            raw.startSurah > raw.endSurah ||
            raw.startAyah < 1 || raw.endAyah < 1 ||
            (raw.startSurah == raw.endSurah && raw.startAyah > raw.endAyah)
        ) return null

        // MemorizationTarget.label has the same non-null-name hazard.
        val startName: String? = raw.startSurahName
        val endName: String? = raw.endSurahName
        return raw.copy(
            startSurahName = startName ?: "",
            endSurahName = endName ?: ""
        ).withFixedRange()
    }
}
