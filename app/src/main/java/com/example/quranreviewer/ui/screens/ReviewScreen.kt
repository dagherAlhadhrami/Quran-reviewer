package com.example.quranreviewer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranreviewer.data.AyahWithSurah
import com.example.quranreviewer.data.Rating
import com.example.quranreviewer.ui.MainViewModel
import com.example.quranreviewer.ui.Screen
import com.example.quranreviewer.ui.components.TafseerSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(viewModel: MainViewModel, pageId: String) {
    val ayahs by viewModel.currentAyahs.collectAsState()
    val isLoading by viewModel.isLoadingAyahs.collectAsState()
    val mushafIndex by viewModel.mushafIndex.collectAsState()
    val page = viewModel.currentPage(pageId)

    val session by viewModel.surahSession.collectAsState()
    // Keyed by page so that each page opens at its first ayah.
    val listState = rememberSaveable(pageId, saver = LazyListState.Saver) { LazyListState() }

    var selectedAyah by remember { mutableStateOf<AyahWithSurah?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = page?.let { mushafIndex.titleOf(it) } ?: "مراجعة",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateTo(Screen.Home) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    session?.let {
                        Text(
                            text = "${it.position + 1} / ${it.pageIds.size}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        TextButton(onClick = { viewModel.skipInSurah() }) { Text("تخطي") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        bottomBar = {
            RatingBar(onRate = { rating -> viewModel.rateAndContinue(pageId, rating) })
        }
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "اضغط على أي آية لرؤية تفسيرها",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                }

                var currentSurahNumber = -1
                ayahs.forEach { entry ->
                    if (entry.surahNumber != currentSurahNumber) {
                        currentSurahNumber = entry.surahNumber
                        item { SurahHeader(entry.surahName) }
                    }
                    item(key = "${entry.surahNumber}_${entry.ayah.ayahNumber}") {
                        AyahCard(ayahWithSurah = entry, onClick = { selectedAyah = entry })
                    }
                }
            }
        }
    }

    selectedAyah?.let { item ->
        TafseerSheet(ayah = item.ayah, surahName = item.surahName, onDismiss = { selectedAyah = null })
    }
}

@Composable
private fun SurahHeader(surahName: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(vertical = 8.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "سورة $surahName",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun AyahCard(ayahWithSurah: AyahWithSurah, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = " ﴿${ayahWithSurah.ayah.ayahNumber}﴾",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = ayahWithSurah.ayah.text,
                        fontSize = 22.sp,
                        lineHeight = 40.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                // Switch back to LTR for the hint label so it renders correctly
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "اضغط للتفسير",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

@Composable
private fun RatingBar(onRate: (Rating) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "كيف كانت مراجعتك؟",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onRate(Rating.WEAK) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("ضعيف", fontWeight = FontWeight.Bold)
                    Text("غداً", style = MaterialTheme.typography.labelSmall)
                }
            }
            Button(
                onClick = { onRate(Rating.MEDIUM) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF57C00))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("متوسط", fontWeight = FontWeight.Bold)
                    Text("قريباً", style = MaterialTheme.typography.labelSmall)
                }
            }
            Button(
                onClick = { onRate(Rating.STRONG) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("قوي", fontWeight = FontWeight.Bold)
                    Text("لاحقاً", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
