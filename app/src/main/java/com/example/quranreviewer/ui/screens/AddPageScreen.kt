package com.example.quranreviewer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.example.quranreviewer.data.MushafPage
import com.example.quranreviewer.data.range
import com.example.quranreviewer.ui.MainViewModel
import com.example.quranreviewer.ui.components.MushafPagePicker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPageScreen(
    viewModel: MainViewModel,
    title: String,
    saveLabel: String,
    pageSaveLabel: String,
    multiSelect: Boolean,
    onSavePages: (List<MushafPage>) -> Unit,
    onSave: (startSurah: Int, startAyah: Int, endSurah: Int, endAyah: Int) -> Unit,
    onCancel: () -> Unit
) {
    val allSurahs by viewModel.availableSurahs.collectAsState()
    val mushafIndex by viewModel.mushafIndex.collectAsState()
    val memorizedPages by viewModel.pages.collectAsState()
    val addedPages = remember(mushafIndex, memorizedPages) {
        memorizedPages.mapNotNull { mushafIndex.pageNumberOf(it.range) }.toSet()
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    var startSurah by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var startAyahText by remember { mutableStateOf("") }
    var endSurah by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var endAyahText by remember { mutableStateOf("") }
    var endSurahManuallySet by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    fun onStartSurahSelected(surah: Pair<Int, String>) {
        startSurah = surah
        startAyahText = ""
        if (!endSurahManuallySet) {
            endSurah = surah
            endAyahText = ""
        }
        errorMessage = ""
    }

    fun onEndSurahSelected(surah: Pair<Int, String>) {
        endSurah = surah
        endAyahText = ""
        endSurahManuallySet = true
        errorMessage = ""
    }

    fun validate(): Boolean {
        val ss = startSurah ?: run { errorMessage = "اختر سورة البداية"; return false }
        val es = endSurah ?: run { errorMessage = "اختر سورة النهاية"; return false }
        val startAyah = startAyahText.toIntOrNull() ?: run { errorMessage = "أدخل رقم آية البداية"; return false }
        val endAyah = endAyahText.toIntOrNull() ?: run { errorMessage = "أدخل رقم آية النهاية"; return false }
        if (!viewModel.repository.isValidRange(ss.first, startAyah, es.first, endAyah)) {
            val startCount = viewModel.repository.getAyahCount(ss.first)
            val endCount = viewModel.repository.getAyahCount(es.first)
            errorMessage = when {
                ss.first > es.first -> "السورة الأولى يجب أن تكون قبل سورة النهاية"
                ss.first == es.first && startAyah > endAyah -> "آية البداية يجب أن تكون قبل آية النهاية"
                startAyah < 1 || startAyah > startCount -> "${ss.second} تحتوي على $startCount آية فقط"
                endAyah < 1 || endAyah > endCount -> "${es.second} تحتوي على $endCount آية فقط"
                else -> "النطاق المحدد غير صالح"
            }
            return false
        }
        errorMessage = ""
        return true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                listOf("بالصفحة", "بالآيات").forEachIndexed { i, label ->
                    Tab(
                        selected = selectedTab == i,
                        onClick = { selectedTab = i },
                        text = { Text(label, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            if (selectedTab == 0) {
                MushafPagePicker(
                    index = mushafIndex,
                    addedPages = addedPages,
                    multiSelect = multiSelect,
                    confirmLabel = pageSaveLabel,
                    onConfirm = onSavePages,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (allSurahs.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("جاري تحميل السور...", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "حدد نطاق الآيات",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    // Start
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                "بداية الحفظ",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                            SurahDropdown(
                                label = "السورة",
                                selected = startSurah,
                                allSurahs = allSurahs,
                                onSelected = { onStartSurahSelected(it) }
                            )
                            OutlinedTextField(
                                value = startAyahText,
                                onValueChange = { startAyahText = it.filter { c -> c.isDigit() } },
                                label = { Text("رقم الآية") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                suffix = {
                                    startSurah?.let {
                                        val count = viewModel.repository.getAyahCount(it.first)
                                        if (count > 0) Text("/ $count", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            )
                        }
                    }

                    // End
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                "نهاية الحفظ",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                            SurahDropdown(
                                label = "السورة",
                                selected = endSurah,
                                allSurahs = allSurahs,
                                onSelected = { onEndSurahSelected(it) }
                            )
                            OutlinedTextField(
                                value = endAyahText,
                                onValueChange = { endAyahText = it.filter { c -> c.isDigit() } },
                                label = { Text("رقم الآية") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                suffix = {
                                    endSurah?.let {
                                        val count = viewModel.repository.getAyahCount(it.first)
                                        if (count > 0) Text("/ $count", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            )
                        }
                    }

                    // Preview
                    if (startSurah != null && endSurah != null &&
                        startAyahText.isNotBlank() && endAyahText.isNotBlank()
                    ) {
                        val previewLabel = if (startSurah == endSurah) {
                            "${startSurah!!.second} $startAyahText–$endAyahText"
                        } else {
                            "${startSurah!!.second} ($startAyahText) → ${endSurah!!.second} ($endAyahText)"
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("معاينة", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text(
                                    text = previewLabel,
                                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl),
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (errorMessage.isNotBlank()) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                            Text("إلغاء")
                        }
                        Button(
                            onClick = {
                                if (validate()) {
                                    onSave(
                                        startSurah!!.first, startAyahText.toInt(),
                                        endSurah!!.first, endAyahText.toInt()
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(saveLabel, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahDropdown(
    label: String,
    selected: Pair<Int, String>?,
    allSurahs: List<Pair<Int, String>>,
    onSelected: (Pair<Int, String>) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(query, allSurahs) {
        if (query.isBlank()) allSurahs
        else allSurahs.filter {
            it.second.contains(query) || it.first.toString().startsWith(query)
        }
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = if (expanded) query else selected?.let { "${it.first} - ${it.second}" } ?: "",
            onValueChange = { query = it; expanded = true },
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded && filtered.isNotEmpty(),
            onDismissRequest = { expanded = false; query = "" },
            modifier = Modifier.heightIn(max = 300.dp)
        ) {
            filtered.forEach { surah ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${surah.first} - ${surah.second}",
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    onClick = { onSelected(surah); expanded = false; query = "" }
                )
            }
        }
    }
}
