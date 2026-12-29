package com.example.quranreviewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    private fun page(
        id: String = "id-1",
        startSurah: Int = 2,
        startAyah: Int = 1,
        endSurah: Int = 2,
        endAyah: Int = 5,
        intervalDays: Int = 3,
        easeFactor: Float = 2.4f,
        nextReviewDate: Long = 1_700_000_000_000L,
        reviewCount: Int = 4
    ) = MemorizedPage(
        id = id,
        startSurah = startSurah,
        startAyah = startAyah,
        endSurah = endSurah,
        endAyah = endAyah,
        startSurahName = "البقرة",
        endSurahName = "البقرة",
        intervalDays = intervalDays,
        easeFactor = easeFactor,
        nextReviewDate = nextReviewDate,
        reviewCount = reviewCount
    )

    private fun success(json: String): ImportResult.Success {
        val result = BackupManager.parseBackupJson(json)
        assertTrue("expected Success but got $result", result is ImportResult.Success)
        return result as ImportResult.Success
    }

    private fun error(json: String): ImportResult.Error {
        val result = BackupManager.parseBackupJson(json)
        assertTrue("expected Error but got $result", result is ImportResult.Error)
        return result as ImportResult.Error
    }

    // --- Round trip ---

    @Test
    fun `round trip preserves every scheduling field`() {
        val original = listOf(page(id = "a"), page(id = "b", startSurah = 18, endSurah = 18))
        val target = MemorizationTarget(36, 1, 36, 10, "يس", "يس")

        val restored = success(BackupManager.buildBackupJson(original, listOf(target)))

        assertEquals(2, restored.count)
        assertEquals(original, restored.pages)
        assertEquals(target, restored.plan.firstOrNull())
    }

    @Test
    fun `round trip with empty plan`() {
        val restored = success(BackupManager.buildBackupJson(listOf(page()), emptyList()))
        assertNull(restored.plan.firstOrNull())
        assertEquals(1, restored.count)
    }

    @Test
    fun `empty backup is valid`() {
        val restored = success(BackupManager.buildBackupJson(emptyList(), emptyList()))
        assertEquals(0, restored.count)
        assertNull(restored.plan.firstOrNull())
    }

    @Test
    fun `exported json is pretty printed and carries the current schema version`() {
        val json = BackupManager.buildBackupJson(listOf(page()), emptyList())
        assertTrue(json.contains("\n"))
        assertTrue(json.contains("\"schemaVersion\": $CURRENT_SCHEMA_VERSION"))
    }

    // --- Rejections ---

    @Test
    fun `non json is rejected`() {
        assertNotNull(error("this is not json at all").messageAr)
    }

    @Test
    fun `json that is not an object is rejected`() {
        error("[1, 2, 3]")
    }

    @Test
    fun `missing schema version is rejected`() {
        error("""{"pages": []}""")
    }

    @Test
    fun `newer schema version is rejected rather than guessed`() {
        error("""{"schemaVersion": 99, "pages": []}""")
    }

    @Test
    fun `missing pages array is rejected`() {
        error("""{"schemaVersion": 1}""")
    }

    @Test
    fun `pages of the wrong type is rejected`() {
        error("""{"schemaVersion": 1, "pages": "nope"}""")
    }

    @Test
    fun `surah number above 114 is rejected`() {
        error(BackupManager.buildBackupJson(listOf(page(startSurah = 200, endSurah = 200)), emptyList()))
    }

    @Test
    fun `surah number of zero is rejected`() {
        // Gson leaves absent Int fields at 0, so this also covers a page object with no range.
        error("""{"schemaVersion": 1, "pages": [{"id": "x"}]}""")
    }

    @Test
    fun `inverted surah range is rejected`() {
        error(BackupManager.buildBackupJson(listOf(page(startSurah = 10, endSurah = 2)), emptyList()))
    }

    @Test
    fun `inverted ayah range within one surah is rejected`() {
        error(BackupManager.buildBackupJson(listOf(page(startAyah = 9, endAyah = 3)), emptyList()))
    }

    @Test
    fun `ayah number below one is rejected`() {
        error(BackupManager.buildBackupJson(listOf(page(startAyah = 0)), emptyList()))
    }

    // --- Repairs ---

    @Test
    fun `ease factor above the ceiling is clamped not rejected`() {
        val restored = success(BackupManager.buildBackupJson(listOf(page(easeFactor = 9.0f)), emptyList()))
        assertEquals(2.5f, restored.pages.single().easeFactor, 0.0001f)
    }

    @Test
    fun `ease factor below the floor is clamped`() {
        val restored = success(BackupManager.buildBackupJson(listOf(page(easeFactor = 0.4f)), emptyList()))
        assertEquals(1.3f, restored.pages.single().easeFactor, 0.0001f)
    }

    @Test
    fun `absent ease factor falls back to the default rather than the floor`() {
        val json = """
            {"schemaVersion": 1, "pages": [
              {"id": "x", "startSurah": 1, "startAyah": 1, "endSurah": 1, "endAyah": 7,
               "intervalDays": 2, "nextReviewDate": 1700000000000, "reviewCount": 1}
            ]}
        """.trimIndent()
        assertEquals(2.5f, success(json).pages.single().easeFactor, 0.0001f)
    }

    @Test
    fun `non positive interval is repaired to one day`() {
        val restored = success(BackupManager.buildBackupJson(listOf(page(intervalDays = 0)), emptyList()))
        assertEquals(1, restored.pages.single().intervalDays)
    }

    @Test
    fun `missing next review date makes the page due now rather than failing the import`() {
        val before = System.currentTimeMillis()
        val restored = success(
            BackupManager.buildBackupJson(listOf(page(nextReviewDate = 0L)), emptyList())
        )
        val actual = restored.pages.single().nextReviewDate
        assertTrue("expected a repaired timestamp, got $actual", actual >= before)
    }

    @Test
    fun `blank id gets a fresh uuid`() {
        val restored = success(BackupManager.buildBackupJson(listOf(page(id = "")), emptyList()))
        assertTrue(restored.pages.single().id.isNotBlank())
    }

    @Test
    fun `duplicate ids are collapsed`() {
        val dupes = listOf(page(id = "same"), page(id = "same", startSurah = 5, endSurah = 5))
        val restored = success(BackupManager.buildBackupJson(dupes, emptyList()))
        assertEquals(1, restored.count)
    }

    @Test
    fun `out of range memorization target is dropped without failing the import`() {
        val json = """
            {"schemaVersion": 1, "pages": [],
             "memorizeTarget": {"startSurah": 0, "startAyah": 1, "endSurah": 0, "endAyah": 1}}
        """.trimIndent()
        val restored = success(json)
        assertNull(restored.plan.firstOrNull())
    }

    // --- Filename ---

    @Test
    fun `default file name is dated and ends in json`() {
        val name = BackupManager.defaultFileName()
        assertTrue(name, name.startsWith("quran-backup-"))
        assertTrue(name, name.endsWith(".json"))
    }

    @Test
    fun `page with no surah names does not crash and gets blank names`() {
        val json = """
            {"schemaVersion": 1, "pages": [
              {"id": "x", "startSurah": 1, "startAyah": 1, "endSurah": 1, "endAyah": 7,
               "intervalDays": 1, "easeFactor": 2.5, "nextReviewDate": 1700000000000}
            ]}
        """.trimIndent()
        val restored = success(json)
        assertEquals("", restored.pages.single().startSurahName)
        assertEquals("", restored.pages.single().endSurahName)
        assertNotNull(restored.pages.single().label)
    }

    @Test
    fun `memorization target with no surah names does not crash`() {
        val json = """
            {"schemaVersion": 1, "pages": [],
             "memorizeTarget": {"startSurah": 36, "startAyah": 1, "endSurah": 36, "endAyah": 10}}
        """.trimIndent()
        val target = success(json).plan.singleOrNull()
        assertNotNull(target)
        assertNotNull(target!!.label)
    }

    @Test
    fun `restore does not depend on the bundled surah assets`() {
        // Import must not validate against the surah assets, or a restore could silently discard
        // legitimate saved pages when one is missing.
        val restored = success(
            BackupManager.buildBackupJson(
                listOf(page(startSurah = 87, startAyah = 1, endSurah = 87, endAyah = 19)),
                emptyList()
            )
        )
        assertEquals(87, restored.pages.single().startSurah)
    }

    // --- Memorization plan ---

    private fun target(surah: Int) =
        MemorizationTarget(surah, 1, surah, 3, startSurahName = "س", endSurahName = "س")

    @Test
    fun `plan with several pages round trips in order`() {
        val plan = listOf(target(108), target(103), target(110))
        assertEquals(plan, success(BackupManager.buildBackupJson(emptyList(), plan)).plan)
    }

    @Test
    fun `older app versions still find the first page of the plan`() {
        val json = BackupManager.buildBackupJson(emptyList(), listOf(target(108), target(103)))
        val old = com.google.gson.JsonParser.parseString(json).asJsonObject
        assertEquals(108, old.getAsJsonObject("memorizeTarget").get("startSurah").asInt)
    }

    @Test
    fun `invalid and repeated plan entries are dropped`() {
        val plan = listOf(target(108), target(200), target(108), target(103))
        val restored = success(BackupManager.buildBackupJson(emptyList(), plan)).plan
        assertEquals(listOf(108, 103), restored.map { it.startSurah })
    }
}
