package com.example.quranreviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quranreviewer.data.range
import com.example.quranreviewer.ui.MainViewModel
import com.example.quranreviewer.ui.Screen
import com.example.quranreviewer.ui.screens.AddPageScreen
import com.example.quranreviewer.ui.screens.BackupScreen
import com.example.quranreviewer.ui.screens.HomeScreen
import com.example.quranreviewer.ui.screens.MemorizeScreen
import com.example.quranreviewer.ui.screens.ReviewScreen
import com.example.quranreviewer.ui.screens.SurahListScreen
import com.example.quranreviewer.ui.theme.QuranReviewerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QuranReviewerTheme {
                QuranReviewerApp()
            }
        }
    }
}

@Composable
fun QuranReviewerApp() {
    val viewModel: MainViewModel = viewModel()
    val screen by viewModel.screen.collectAsState()

    if (screen != Screen.Home) {
        BackHandler { viewModel.navigateTo(Screen.Home) }
    }

    val mushafIndex by viewModel.mushafIndex.collectAsState()
    val pages by viewModel.pages.collectAsState()
    val plan by viewModel.plan.collectAsState()
    val reviewPages = remember(mushafIndex, pages) {
        pages.mapNotNull { mushafIndex.pageNumberOf(it.range) }.associateWith { "مضافة للمراجعة" }
    }
    val planPages = remember(mushafIndex, plan) {
        plan.mapNotNull { mushafIndex.pageNumberOf(it.range) }.associateWith { "في خطة الحفظ" }
    }

    when (val s = screen) {
        is Screen.Home -> HomeScreen(viewModel)
        is Screen.AddPage -> AddPageScreen(
            viewModel = viewModel,
            title = "إضافة صفحات محفوظة",
            saveLabel = "حفظ",
            pageSaveLabel = "إضافة للمراجعة",
            unavailablePages = reviewPages,
            onSavePages = { viewModel.addMushafPages(it) },
            onSave = { ss, sa, es, ea -> viewModel.addPage(ss, sa, es, ea) },
            onCancel = { viewModel.navigateTo(Screen.Home) }
        )
        is Screen.AddToPlan -> AddPageScreen(
            viewModel = viewModel,
            title = "إضافة إلى خطة الحفظ",
            saveLabel = "إضافة للخطة",
            pageSaveLabel = "إضافة للخطة",
            unavailablePages = planPages + reviewPages,
            onSavePages = { viewModel.addMushafPagesToPlan(it) },
            onSave = { ss, sa, es, ea -> viewModel.addRangeToPlan(ss, sa, es, ea) },
            onCancel = { viewModel.navigateTo(Screen.Home) }
        )
        is Screen.Memorize -> MemorizeScreen(viewModel)
        is Screen.Backup -> BackupScreen(viewModel)
        is Screen.SurahList -> SurahListScreen(viewModel)
        is Screen.Review -> ReviewScreen(viewModel, s.pageId)
    }
}
