package com.mttakao.resimemo.ui.screens.receipt

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.domain.aiassist.AiAssistPromptBuilder
import com.mttakao.resimemo.domain.aiassist.AiJsonImportResult
import com.mttakao.resimemo.domain.aiassist.ResiMemoAiJsonImporter
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.util.AiAssistShareHelper
import kotlinx.coroutines.launch

@Composable
fun AiAssistJsonImportPanel(
    categoryPaths: List<String>,
    localOcrHint: OcrExtractedData?,
    onImportConfirmed: (OcrExtractedData) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = false,
    standalone: Boolean = false,
    showDebugDetail: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(defaultExpanded) }
    var privacyExpanded by rememberSaveable { mutableStateOf(false) }
    var pasteText by rememberSaveable { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<AiJsonImportResult.Success?>(null) }
    var importError by remember { mutableStateOf<AiJsonImportResult.Failure?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        val text = AiAssistShareHelper.readTextFromUri(context, uri)
        if (text.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar(AiAssistUiLabels.FILE_READ_ERROR) }
        } else {
            pasteText = text
            importError = null
        }
    }

    pendingImport?.let { success ->
        AiJsonImportConfirmDialog(
            success = success,
            onDismiss = { pendingImport = null },
            onConfirm = {
                onImportConfirmed(success.data)
                pendingImport = null
            }
        )
    }

    val importContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (standalone) {
                Text(
                    text = AiAssistUiLabels.DESC_INTRO,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = AiAssistUiLabels.SECTION_HOW_TO,
                style = MaterialTheme.typography.titleSmall
            )
            listOf(
                AiAssistUiLabels.STEP_1,
                AiAssistUiLabels.STEP_2,
                AiAssistUiLabels.STEP_3,
                AiAssistUiLabels.STEP_4,
                AiAssistUiLabels.STEP_5
            ).forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = {
                    val prompt = AiAssistPromptBuilder.build(categoryPaths, localOcrHint)
                    if (AiAssistShareHelper.copyToClipboard(context, AiAssistUiLabels.COPY_PROMPT, prompt)) {
                        scope.launch { snackbarHostState.showSnackbar(AiAssistUiLabels.COPY_PROMPT_DONE) }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(AiAssistUiLabels.COPY_PROMPT)
            }

            Text(
                text = AiAssistUiLabels.PASTE_LABEL,
                style = MaterialTheme.typography.titleSmall
            )
            OutlinedTextField(
                value = pasteText,
                onValueChange = {
                    pasteText = it
                    importError = null
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 8,
                placeholder = { Text(AiAssistUiLabels.PASTE_PLACEHOLDER) }
            )

            Button(
                onClick = {
                    handleImportText(
                        text = pasteText,
                        categoryPaths = categoryPaths,
                        showDebugDetail = showDebugDetail,
                        onSuccess = {
                            importError = null
                            pendingImport = it
                        },
                        onFailure = { importError = it }
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = pasteText.isNotBlank()
            ) {
                Text(AiAssistUiLabels.IMPORT_BUTTON)
            }

            OutlinedButton(
                onClick = {
                    filePickerLauncher.launch(arrayOf("text/plain", "application/json", "text/*"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(AiAssistUiLabels.SELECT_FILE)
            }

            importError?.let { failure ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = AiAssistUiLabels.IMPORT_ERROR_TITLE,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                        Text(
                            text = failure.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        failure.debugDetail?.let { detail ->
                            Text(
                                text = "詳細:\n$detail",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { privacyExpanded = !privacyExpanded },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "プライバシーについて",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { privacyExpanded = !privacyExpanded }) {
                            Icon(
                                imageVector = if (privacyExpanded) {
                                    Icons.Default.ExpandLess
                                } else {
                                    Icons.Default.ExpandMore
                                },
                                contentDescription = if (privacyExpanded) "閉じる" else "開く"
                            )
                        }
                    }
                    if (privacyExpanded) {
                        Text(
                            text = AiAssistUiLabels.PRIVACY_NOTE,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (standalone) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            importContent()
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AiAssistUiLabels.SECTION_TITLE,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "閉じる" else "開く"
                        )
                    }
                }
                if (expanded) {
                    importContent()
                }
            }
        }
    }
}

@Composable
private fun AiJsonImportConfirmDialog(
    success: AiJsonImportResult.Success,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AiAssistUiLabels.IMPORT_CONFIRM_TITLE) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "取り込んだ内容を確認・修正画面で編集してから保存してください。",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = buildString {
                        append("店舗: ${success.document.storeName ?: "未設定"}\n")
                        append("購入日: ${success.document.purchasedAt ?: "未設定"}\n")
                        append("合計: ${success.document.total ?: "未設定"}\n")
                        append("明細: ${success.document.items.size}件")
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                if (success.validation.warnings.isNotEmpty()) {
                    Text("警告:", style = MaterialTheme.typography.labelMedium)
                    success.validation.warnings.take(8).forEach { warning ->
                        Text("・$warning", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("確認・修正へ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        }
    )
}

private fun handleImportText(
    text: String,
    categoryPaths: List<String>,
    showDebugDetail: Boolean,
    onSuccess: (AiJsonImportResult.Success) -> Unit,
    onFailure: (AiJsonImportResult.Failure) -> Unit
) {
    when (val result = ResiMemoAiJsonImporter.import(text, categoryPaths, showDebugDetail)) {
        is AiJsonImportResult.Success -> onSuccess(result)
        is AiJsonImportResult.Failure -> onFailure(result)
    }
}
