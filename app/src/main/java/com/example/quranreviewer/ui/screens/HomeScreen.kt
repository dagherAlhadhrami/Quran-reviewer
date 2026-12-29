package com.example.quranreviewer.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranreviewer.data.MemorizationTarget
import com.example.quranreviewer.data.MemorizedPage
import com.example.quranreviewer.ui.MainViewModel
import com.example.quranreviewer.ui.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: MainViewModel) {
    val pages by viewModel.pages.collectAsState()
    val plan by viewModel.plan.collectAsState()
    val mushafIndex by viewModel.mushafIndex.collectAsState()
    var pageToDelete by remember { mutableStateOf<MemorizedPage?>(null) }
    var showAllDue by remember { mutableStateOf(false) }
    var showAllUpcoming by remember { mutableStateOf(false) }
    // Same order as the normal review, so the preview shows what comes up first.
    val duePages = pages.filter { it.isDueToday }
        .sortedWith(compareBy({ it.nextReviewDate }, { it.startSurah }, { it.startAyah }))
    val upcomingPages = pages.filter { !it.isDueToday }.sortedBy { it.nextReviewDate }
    val visibleDue = if (showAllDue) duePages else duePages.take(PAGES_PREVIEW_SIZE)
    val visibleUpcoming =
        if (showAllUpcoming) upcomingPages else upcomingPages.take(PAGES_PREVIEW_SIZE)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مراجعة القرآن", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { viewModel.navigateTo(Screen.Backup) }) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "النسخ الاحتياطي"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.navigateTo(Screen.AddPage) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة للمراجعة") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = 16.dp, bottom = 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- Memorization plan ---
            item {
                MemorizationCard(
                    plan = plan,
                    titleOf = { mushafIndex.titleOf(it) },
                    onStudy = { viewModel.openMemorizeScreen(it) },
                    onAdd = { viewModel.navigateTo(Screen.AddToPlan) },
                    onRemove = { viewModel.removeFromPlan(it) }
                )
            }

            item { HorizontalDivider() }

            // --- Stats ---
            item {
                StatsCard(dueCount = duePages.size, totalCount = pages.size)
            }

            // --- Start review button ---
            if (duePages.isNotEmpty()) {
                item {
                    Button(
                        onClick = { viewModel.startNextDueReview() },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(
                            "ابدأ المراجعة (${duePages.size} صفحات)",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // --- Review due pages one surah at a time ---
            if (duePages.isNotEmpty()) {
                item {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(Screen.SurahList) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("مراجعة حسب السورة", fontWeight = FontWeight.Bold) }
                }
            }

            // --- Due pages ---
            if (duePages.isNotEmpty()) {
                item { SectionHeader("مستحقة اليوم") }
                items(visibleDue.size, key = { visibleDue[it].id }) { i ->
                    PageCard(
                        page = visibleDue[i],
                        title = mushafIndex.titleOf(visibleDue[i]),
                        isDue = true,
                        onClick = { viewModel.startReview(visibleDue[i]) },
                        onDelete = { pageToDelete = visibleDue[i] }
                    )
                }
                if (duePages.size > PAGES_PREVIEW_SIZE) {
                    item {
                        ShowAllButton(
                            expanded = showAllDue,
                            total = duePages.size,
                            onClick = { showAllDue = !showAllDue }
                        )
                    }
                }
            }

            // --- Upcoming pages ---
            if (upcomingPages.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader("قادمة")
                }
                items(visibleUpcoming.size, key = { visibleUpcoming[it].id }) { i ->
                    PageCard(
                        page = visibleUpcoming[i],
                        title = mushafIndex.titleOf(visibleUpcoming[i]),
                        isDue = false,
                        onClick = { viewModel.startReview(visibleUpcoming[i]) },
                        onDelete = { pageToDelete = visibleUpcoming[i] }
                    )
                }
                if (upcomingPages.size > PAGES_PREVIEW_SIZE) {
                    item {
                        ShowAllButton(
                            expanded = showAllUpcoming,
                            total = upcomingPages.size,
                            onClick = { showAllUpcoming = !showAllUpcoming }
                        )
                    }
                }
            }

            if (pages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "لا توجد صفحات للمراجعة",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "اضغط + لإضافة الصفحات التي حفظتها",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    pageToDelete?.let { page ->
        AlertDialog(
            onDismissRequest = { pageToDelete = null },
            title = {
                Text(
                    "حذف الصفحة؟",
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    "سيتم حذف «${mushafIndex.titleOf(page)}» وسجل مراجعتها، ولا يمكن التراجع عن ذلك.",
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Rtl),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePage(page.id)
                        pageToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("نعم، احذف") }
            },
            dismissButton = {
                TextButton(onClick = { pageToDelete = null }) { Text("إلغاء") }
            }
        )
    }
}

private const val PLAN_PREVIEW_SIZE = 3
private const val PAGES_PREVIEW_SIZE = 5

@Composable
private fun ShowAllButton(expanded: Boolean, total: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(if (expanded) "عرض أقل" else "عرض الكل ($total)")
    }
}

@Composable
private fun MemorizationCard(
    plan: List<MemorizationTarget>,
    titleOf: (MemorizationTarget) -> String,
    onStudy: (MemorizationTarget) -> Unit,
    onAdd: () -> Unit,
    onRemove: (MemorizationTarget) -> Unit
) {
    var showAll by remember { mutableStateOf(false) }
    val visible = if (showAll) plan else plan.take(PLAN_PREVIEW_SIZE)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (plan.isEmpty()) "خطة الحفظ" else "خطة الحفظ (${plan.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End
            )
            if (plan.isEmpty()) {
                Text(
                    text = "لم تحدد صفحات للحفظ بعد",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
            }
            visible.forEach { target ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onRemove(target) }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = "إزالة من الخطة",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Button(
                        onClick = { onStudy(target) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                    ) { Text("ادرس", fontWeight = FontWeight.Bold) }
                    Text(
                        text = titleOf(target),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
            if (plan.size > PLAN_PREVIEW_SIZE) {
                TextButton(onClick = { showAll = !showAll }) {
                    Text(
                        if (showAll) "عرض أقل"
                        else "عرض الباقي (${plan.size - PLAN_PREVIEW_SIZE})"
                    )
                }
            }
            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Text("إضافة صفحات للحفظ", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatsCard(dueCount: Int, totalCount: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem(label = "إجمالي الصفحات", value = totalCount.toString())
            StatItem(label = "مستحقة اليوم", value = dueCount.toString())
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(text = label, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun PageCard(
    page: MemorizedPage,
    title: String,
    isDue: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isDue) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 12.dp, bottom = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "حذف",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End
                )
                Spacer(Modifier.height(4.dp))
                if (isDue) {
                    Text(
                        "مستحقة الآن",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        "بعد ${page.nextReviewDays} أيام • كل ${page.intervalDays} يوم",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
