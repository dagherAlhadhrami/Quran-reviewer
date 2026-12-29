package com.example.quranreviewer.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.quranreviewer.data.AyahWithSurah
import com.example.quranreviewer.data.BackupManager
import com.example.quranreviewer.data.ImportResult
import com.example.quranreviewer.data.MemorizationTarget
import com.example.quranreviewer.data.MemorizedPage
import com.example.quranreviewer.data.MushafIndex
import com.example.quranreviewer.data.MushafPage
import com.example.quranreviewer.data.QuranRepository
import com.example.quranreviewer.data.Rating
import com.example.quranreviewer.data.ReviewScheduler
import com.example.quranreviewer.data.SectionStorage
import com.example.quranreviewer.data.SurahGroup
import com.example.quranreviewer.data.range
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class Screen {
    object Home : Screen()
    object AddPage : Screen()
    object SetMemorizeTarget : Screen()
    object Memorize : Screen()
    object Backup : Screen()
    object SurahList : Screen()
    data class Review(val pageId: String) : Screen()
}

/** A run through every saved page of one surah, whether due or not. */
data class SurahSession(val pageIds: List<String>, val position: Int = 0)

sealed class BackupUiState {
    object Idle : BackupUiState()
    object Working : BackupUiState()
    data class ExportSuccess(val pageCount: Int) : BackupUiState()
    data class ImportSuccess(val pageCount: Int) : BackupUiState()
    data class Failure(val messageAr: String) : BackupUiState()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val repository = QuranRepository(application)
    private val storage = SectionStorage(application)

    private val _pages = MutableStateFlow<List<MemorizedPage>>(emptyList())
    val pages: StateFlow<List<MemorizedPage>> = _pages.asStateFlow()

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _currentAyahs = MutableStateFlow<List<AyahWithSurah>>(emptyList())
    val currentAyahs: StateFlow<List<AyahWithSurah>> = _currentAyahs.asStateFlow()

    private val _isLoadingAyahs = MutableStateFlow(false)
    val isLoadingAyahs: StateFlow<Boolean> = _isLoadingAyahs.asStateFlow()

    private val _availableSurahs = MutableStateFlow<List<Pair<Int, String>>>(emptyList())
    val availableSurahs: StateFlow<List<Pair<Int, String>>> = _availableSurahs.asStateFlow()

    private val _mushafIndex = MutableStateFlow(MushafIndex.EMPTY)
    val mushafIndex: StateFlow<MushafIndex> = _mushafIndex.asStateFlow()

    private val _memorizationTarget = MutableStateFlow<MemorizationTarget?>(null)
    val memorizationTarget: StateFlow<MemorizationTarget?> = _memorizationTarget.asStateFlow()

    private val _memorizeAyahs = MutableStateFlow<List<AyahWithSurah>>(emptyList())
    val memorizeAyahs: StateFlow<List<AyahWithSurah>> = _memorizeAyahs.asStateFlow()

    /** Null during the normal review, which follows due dates. */
    private val _surahSession = MutableStateFlow<SurahSession?>(null)
    val surahSession: StateFlow<SurahSession?> = _surahSession.asStateFlow()

    private val _backupState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _pendingImport = MutableStateFlow<ImportResult.Success?>(null)
    val pendingImport: StateFlow<ImportResult.Success?> = _pendingImport.asStateFlow()

    val duePages: List<MemorizedPage>
        get() = _pages.value
            .filter { it.isDueToday }
            .sortedWith(compareBy({ it.nextReviewDate }, { it.startSurah }, { it.startAyah }))

    init {
        _pages.value = storage.loadPages()
        _memorizationTarget.value = storage.loadMemorizationTarget()
        viewModelScope.launch(Dispatchers.IO) {
            // Before the surah names: that step parses every surah file and takes much longer.
            _mushafIndex.value = repository.loadMushafIndex()
            val list = repository.getAvailableSurahNumbers().map { num ->
                num to repository.getSurahName(num)
            }
            _availableSurahs.value = list
        }
    }

    // --- Review ---

    fun startReview(page: MemorizedPage) {
        _surahSession.value = null
        openPage(page)
    }

    fun startSurahReview(group: SurahGroup) {
        val first = group.pages.firstOrNull() ?: return
        _surahSession.value = SurahSession(group.pages.map { it.id })
        openPage(first)
    }

    /** Moves to the next page of the surah without rating the current one. */
    fun skipInSurah() {
        if (_isLoadingAyahs.value) return
        _surahSession.value?.let { openNextInSurah(it) }
    }

    private fun openNextInSurah(session: SurahSession) {
        val position = session.position + 1
        val next = session.pageIds.getOrNull(position)?.let { currentPage(it) }
        if (next == null) {
            _surahSession.value = null
            _screen.value = Screen.Home
        } else {
            _surahSession.value = session.copy(position = position)
            openPage(next)
        }
    }

    private fun openPage(page: MemorizedPage) {
        _isLoadingAyahs.value = true
        viewModelScope.launch {
            val ayahs = withContext(Dispatchers.IO) { repository.getAyahsForPage(page) }
            _currentAyahs.value = ayahs
            _isLoadingAyahs.value = false
            _screen.value = Screen.Review(page.id)
        }
    }

    fun startNextDueReview() {
        duePages.firstOrNull()?.let { startReview(it) }
    }

    fun rateAndContinue(pageId: String, rating: Rating) {
        // The rated page stays on screen while the next one loads; ignore a second tap.
        if (_isLoadingAyahs.value) return
        val pages = _pages.value.toMutableList()
        val index = pages.indexOfFirst { it.id == pageId }
        if (index == -1) return

        pages[index] = ReviewScheduler.applyRating(pages[index], rating)
        _pages.value = pages
        storage.savePages(pages)

        _surahSession.value?.let {
            openNextInSurah(it)
            return
        }

        val nextDue = pages
            .filter { it.isDueToday && it.id != pageId }
            .sortedWith(compareBy({ it.nextReviewDate }, { it.startSurah }, { it.startAyah }))
            .firstOrNull()
        if (nextDue != null) startReview(nextDue) else _screen.value = Screen.Home
    }

    // --- Memorized pages ---

    fun addPage(startSurah: Int, startAyah: Int, endSurah: Int, endAyah: Int) {
        val page = MemorizedPage(
            startSurah = startSurah,
            startAyah = startAyah,
            endSurah = endSurah,
            endAyah = endAyah,
            startSurahName = repository.getSurahName(startSurah),
            endSurahName = repository.getSurahName(endSurah)
        )
        val pages = _pages.value.toMutableList()
        pages.add(page)
        _pages.value = pages
        storage.savePages(pages)
        _screen.value = Screen.Home
    }

    /** Adds whole mushaf pages, skipping any that are already in the review list. */
    fun addMushafPages(mushafPages: List<MushafPage>) {
        val existing = _pages.value.map { it.range }.toSet()
        val added = mushafPages.filter { it.range !in existing }.map { it.toMemorizedPage() }
        val pages = _pages.value + added
        _pages.value = pages
        storage.savePages(pages)
        _screen.value = Screen.Home
    }

    fun deletePage(pageId: String) {
        val pages = _pages.value.filter { it.id != pageId }
        _pages.value = pages
        storage.savePages(pages)
    }

    fun currentPage(pageId: String): MemorizedPage? = _pages.value.firstOrNull { it.id == pageId }

    // --- Memorization target ---

    fun setMemorizationTarget(startSurah: Int, startAyah: Int, endSurah: Int, endAyah: Int) {
        val target = MemorizationTarget(
            startSurah = startSurah,
            startAyah = startAyah,
            endSurah = endSurah,
            endAyah = endAyah,
            startSurahName = repository.getSurahName(startSurah),
            endSurahName = repository.getSurahName(endSurah)
        )
        _memorizationTarget.value = target
        storage.saveMemorizationTarget(target)
        _screen.value = Screen.Home
    }

    fun clearMemorizationTarget() {
        _memorizationTarget.value = null
        storage.saveMemorizationTarget(null)
    }

    fun openMemorizeScreen() {
        val target = _memorizationTarget.value ?: return
        _screen.value = Screen.Memorize
        viewModelScope.launch {
            val ayahs = withContext(Dispatchers.IO) {
                repository.getAyahsForPage(
                    com.example.quranreviewer.data.MemorizedPage(
                        startSurah = target.startSurah,
                        startAyah = target.startAyah,
                        endSurah = target.endSurah,
                        endAyah = target.endAyah
                    )
                )
            }
            _memorizeAyahs.value = ayahs
        }
    }

    fun completeMemorization() {
        val target = _memorizationTarget.value ?: return
        addPage(target.startSurah, target.startAyah, target.endSurah, target.endAyah)
        _memorizationTarget.value = null
        storage.saveMemorizationTarget(null)
        // addPage already navigates to Home
    }

    // --- Backup ---

    private fun appVersionCode(): Int = try {
        val ctx = getApplication<Application>()
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode.toInt()
    } catch (e: Exception) {
        1
    }

    fun exportBackup(uri: Uri) {
        _backupState.value = BackupUiState.Working
        val pages = _pages.value
        val target = _memorizationTarget.value
        viewModelScope.launch {
            val state = withContext<BackupUiState>(Dispatchers.IO) {
                try {
                    val json = BackupManager.buildBackupJson(pages, target, appVersionCode())
                    // "wt" truncates. Plain "w" leaves trailing bytes from a longer previous
                    // file, which turns an overwritten backup into invalid JSON.
                    val out = getApplication<Application>()
                        .contentResolver.openOutputStream(uri, "wt")
                        ?: return@withContext BackupUiState.Failure("تعذّر فتح الملف للكتابة.")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    BackupUiState.ExportSuccess(pages.size)
                } catch (e: Exception) {
                    BackupUiState.Failure(
                        "تعذّر حفظ النسخة الاحتياطية: ${e.localizedMessage ?: "خطأ غير معروف"}"
                    )
                }
            }
            _backupState.value = state
        }
    }

    /** Reads and validates a backup file without writing anything yet. */
    fun previewImport(uri: Uri) {
        _backupState.value = BackupUiState.Working
        viewModelScope.launch {
            val result = withContext<ImportResult>(Dispatchers.IO) {
                try {
                    val text = getApplication<Application>()
                        .contentResolver.openInputStream(uri)
                        ?.use { it.readBytes().toString(Charsets.UTF_8) }
                    if (text == null) {
                        ImportResult.Error("تعذّر فتح الملف للقراءة.")
                    } else {
                        BackupManager.parseBackupJson(text)
                    }
                } catch (e: Exception) {
                    ImportResult.Error(
                        "تعذّر قراءة الملف: ${e.localizedMessage ?: "خطأ غير معروف"}"
                    )
                }
            }
            when (result) {
                is ImportResult.Success -> {
                    _pendingImport.value = result
                    _backupState.value = BackupUiState.Idle
                }
                is ImportResult.Error -> {
                    _pendingImport.value = null
                    _backupState.value = BackupUiState.Failure(result.messageAr)
                }
            }
        }
    }

    /** Commits a previously previewed import. Destructive: replaces all existing progress. */
    fun confirmImport() {
        val pending = _pendingImport.value ?: return
        storage.replaceAll(pending.pages, pending.target)
        // init() reads storage exactly once at construction, so the in-memory state has to be
        // refreshed here or the UI keeps showing pre-restore data until the next cold start.
        _pages.value = pending.pages
        _memorizationTarget.value = pending.target
        _pendingImport.value = null
        _backupState.value = BackupUiState.ImportSuccess(pending.count)
    }

    fun cancelImport() {
        _pendingImport.value = null
        _backupState.value = BackupUiState.Idle
    }

    fun clearBackupState() {
        _backupState.value = BackupUiState.Idle
    }

    // --- Navigation ---

    fun navigateTo(screen: Screen) {
        _screen.value = screen
    }
}
