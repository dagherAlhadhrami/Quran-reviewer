package com.example.quranreviewer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.quranreviewer.data.MushafIndex
import com.example.quranreviewer.data.MushafPage

/**
 * Lists every mushaf page, grouped by juz, with search by page number or surah name.
 *
 * @param addedPages page numbers already in the review list; shown but not selectable.
 * @param multiSelect false when only one page makes sense (the memorization target).
 */
@Composable
fun MushafPagePicker(
    index: MushafIndex,
    addedPages: Set<Int>,
    multiSelect: Boolean,
    confirmLabel: String,
    onConfirm: (List<MushafPage>) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<Int>()) }
    val listState = rememberLazyListState()
    val results = remember(index, query) { index.search(query) }

    LaunchedEffect(query) { listState.scrollToItem(0) }

    fun toggle(number: Int) {
        selected = when {
            number in selected -> selected - number
            multiSelect -> selected + number
            else -> setOf(number)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(modifier = modifier) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("رقم الصفحة أو اسم السورة") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (results.isEmpty()) {
                    item {
                        Text(
                            text = "لا توجد صفحة مطابقة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                } else if (query.isBlank()) {
                    results.groupBy { it.juz }.forEach { (juz, juzPages) ->
                        item(key = "juz_$juz") {
                            Text(
                                text = "الجزء $juz",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(juzPages, key = { it.number }) { page ->
                            PageRow(
                                page = page,
                                isAdded = page.number in addedPages,
                                isSelected = page.number in selected,
                                multiSelect = multiSelect,
                                onClick = { toggle(page.number) }
                            )
                        }
                    }
                } else {
                    items(results, key = { it.number }) { page ->
                        PageRow(
                            page = page,
                            isAdded = page.number in addedPages,
                            isSelected = page.number in selected,
                            multiSelect = multiSelect,
                            onClick = { toggle(page.number) }
                        )
                    }
                }
            }

            Button(
                onClick = { onConfirm(index.pages.filter { it.number in selected }) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp)
            ) {
                Text(
                    text = if (multiSelect && selected.isNotEmpty()) {
                        "$confirmLabel (${selected.size})"
                    } else {
                        confirmLabel
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PageRow(
    page: MushafPage,
    isAdded: Boolean,
    isSelected: Boolean,
    multiSelect: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !isAdded, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "صفحة ${page.number}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = page.toMemorizedPage().label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // The whole card is the click target, so the controls only display state.
            when {
                isAdded -> Text(
                    text = "مضافة للمراجعة",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                multiSelect -> Checkbox(checked = isSelected, onCheckedChange = null)
                else -> RadioButton(selected = isSelected, onClick = null)
            }
        }
    }
}
