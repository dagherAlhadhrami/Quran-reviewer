package com.example.quranreviewer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranreviewer.data.BackupManager
import com.example.quranreviewer.ui.BackupUiState
import com.example.quranreviewer.ui.MainViewModel
import com.example.quranreviewer.ui.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(viewModel: MainViewModel) {
    val pages by viewModel.pages.collectAsState()
    val target by viewModel.memorizationTarget.collectAsState()
    val state by viewModel.backupState.collectAsState()
    val pending by viewModel.pendingImport.collectAsState()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackup(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.previewImport(it) } }

    val busy = state is BackupUiState.Working

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("النسخ الاحتياطي", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateTo(Screen.Home) }) {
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- What will be saved ---
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RtlText(
                        text = "بياناتك الحالية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    RtlText(
                        text = "عدد الصفحات المحفوظة: ${pages.size}",
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    RtlText(
                        text = "صفحة الحفظ الحالية: ${target?.label ?: "لا توجد"}",
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // --- Export ---
            Button(
                onClick = {
                    viewModel.clearBackupState()
                    exportLauncher.launch(BackupManager.defaultFileName())
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
            ) {
                Text("حفظ نسخة احتياطية", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            RtlText(
                text = "يُحفظ ملف JSON تختار مكانه بنفسك (التنزيلات، Google Drive، أي مكان). الملف يبقى موجوداً حتى لو حذفت التطبيق.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))
            HorizontalDivider()
            Spacer(Modifier.height(4.dp))

            // --- Import ---
            OutlinedButton(
                onClick = {
                    viewModel.clearBackupState()
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("استعادة من ملف", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            RtlText(
                text = "تنبيه: الاستعادة تستبدل كل صفحاتك الحالية بمحتوى الملف. سيُطلب تأكيدك أولاً.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )

            // --- Feedback ---
            when (val s = state) {
                is BackupUiState.Working -> {
                    Spacer(Modifier.height(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                is BackupUiState.ExportSuccess -> ResultCard(
                    text = "تم حفظ النسخة الاحتياطية بنجاح (${s.pageCount} صفحة).",
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    onContainer = MaterialTheme.colorScheme.onSecondaryContainer
                )

                is BackupUiState.ImportSuccess -> ResultCard(
                    text = "تمت الاستعادة بنجاح (${s.pageCount} صفحة).",
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    onContainer = MaterialTheme.colorScheme.onSecondaryContainer
                )

                is BackupUiState.Failure -> ResultCard(
                    text = s.messageAr,
                    container = MaterialTheme.colorScheme.errorContainer,
                    onContainer = MaterialTheme.colorScheme.onErrorContainer
                )

                BackupUiState.Idle -> Unit
            }
        }
    }

    // --- Restore confirmation: nothing is written to storage until this is accepted ---
    pending?.let { p ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelImport() },
            title = {
                RtlText(
                    text = "استعادة النسخة الاحتياطية؟",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                RtlText(
                    text = "يحتوي الملف على ${p.count} صفحة. سيتم استبدال صفحاتك الحالية " +
                        "(${pages.size} صفحة) ولا يمكن التراجع عن ذلك.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmImport() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) { Text("نعم، استعد البيانات") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelImport() }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ResultCard(text: String, container: Color, onContainer: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        RtlText(
            text = text,
            color = onContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}

/**
 * The app root lays out LTR (app_name is English and there are no Arabic locale resources), so
 * Arabic paragraphs need an explicit RTL text direction plus end alignment. Same convention as
 * AddPageScreen.kt and MemorizeScreen.kt.
 */
@Composable
private fun RtlText(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = style.copy(textDirection = TextDirection.Rtl),
        color = color,
        fontWeight = fontWeight,
        textAlign = TextAlign.End,
        modifier = modifier.fillMaxWidth()
    )
}
