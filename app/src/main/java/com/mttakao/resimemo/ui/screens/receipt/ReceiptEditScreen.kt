package com.mttakao.resimemo.ui.screens.receipt

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.ui.components.AiReparseDevButton
import com.mttakao.resimemo.ui.components.LoadingOverlay
import com.mttakao.resimemo.ui.components.ReceiptTotalCheckCard
import com.mttakao.resimemo.ui.components.CategoryPickerButton
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.LabelValueRow
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.formScrollContent
import com.mttakao.resimemo.util.CurrencyUtils

@Composable
fun ReceiptEditScreen(
    viewModel: ReceiptEditViewModel,
    onCancel: () -> Unit,
    onSaved: (Long) -> Unit,
    onGoHome: () -> Unit = {},
    simplifiedMode: Boolean = true,
    enableAiParseSettings: Boolean = AiParseFeature.isSettingsEnabled
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navigateAway = onCancel

    LaunchedEffect(state.savedReceiptId) {
        val receiptId = state.savedReceiptId ?: return@LaunchedEffect
        onSaved(receiptId)
        onGoHome()
    }

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
    }

    if (state.showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDiscardConfirm,
            title = { Text("変更を破棄しますか？") },
            text = { Text("編集した内容は保存されません。") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDiscard(navigateAway) }) {
                    Text("破棄して戻る")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDiscardConfirm) {
                    Text("編集を続ける")
                }
            }
        )
    }

    if (state.showMissingAmountConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissMissingAmountConfirm,
            title = { Text("未入力の明細があります") },
            text = {
                Text(
                    "金額が未入力の明細が${state.totalCheck.missingItemAmountCount}件あります。" +
                        "このまま保存すると未入力行は保存されません。修正しますか？"
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissMissingAmountConfirm) {
                    Text("修正する")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmSaveWithMissingAmounts(onSaved) }) {
                    Text("このまま保存")
                }
            }
        )
    }

    if (state.isLoading) {
        ResiMemoScaffold(
            title = if (state.isExistingEdit) "レシートを修正" else "内容の確認・修正",
            onNavigateUp = { viewModel.requestCancel(navigateAway) }
        ) { paddingModifier ->
            Column(modifier = paddingModifier.fillMaxSize()) {
                LoadingOverlay(message = "読み込み中...")
            }
        }
        return
    }

    val screenTitle = if (state.isExistingEdit) "レシートを修正" else "内容の確認・修正"
    val saveButtonText = if (state.isExistingEdit) "変更を保存" else "この内容で保存"
    val saveCompleted = state.savedReceiptId != null
    val canSave = !state.isSaving && !saveCompleted

    androidx.compose.material3.Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        ResiMemoScaffold(
            title = screenTitle,
            onNavigateUp = {
                if (saveCompleted) {
                    onGoHome()
                } else {
                    viewModel.requestCancel(navigateAway)
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.save(onSaved) },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                        }
                        Text(saveButtonText)
                    }
                    OutlinedButton(
                        onClick = {
                            if (saveCompleted) {
                                onGoHome()
                            } else {
                                viewModel.requestCancel(navigateAway)
                            }
                        },
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("キャンセル")
                    }
                }
            }
        ) { paddingModifier ->
        Column(
            modifier = paddingModifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .formScrollContent()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (state.isExistingEdit) {
                    "内容を修正して保存してください"
                } else {
                    "読み取り結果を確認し、必要な箇所を修正してください"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (enableAiParseSettings && state.showAiReparseButton) {
                state.aiParseStatusMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = state.storeName,
                onValueChange = viewModel::updateStoreName,
                label = { Text("店舗名") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.dateText,
                onValueChange = viewModel::updateDate,
                label = { Text("購入日 (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("例: 2026-06-14") }
            )
            state.dateWarning?.let { warning ->
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text("明細", style = MaterialTheme.typography.titleMedium)

            if (state.lineItems.isEmpty()) {
                Text(
                    text = "明細がありません。「明細を追加」から入力してください。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.lineItems.forEachIndexed { index, item ->
                key(LineItemLazyKeys.forEditableItem(item, index)) {
                if (simplifiedMode) {
                    SimpleLineItemEditor(
                        index = index,
                        item = item,
                        categories = state.categories,
                        onChange = { viewModel.updateLineItem(index, it) },
                        onRemove = { viewModel.removeLineItem(index) }
                    )
                } else {
                    LineItemEditor(
                        item = item,
                        categories = state.categories,
                        onChange = { viewModel.updateLineItem(index, it) },
                        onRemove = { viewModel.removeLineItem(index) }
                    )
                }
                }
            }

            OutlinedButton(
                onClick = viewModel::addLineItem,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("明細を追加")
            }

            if (!state.isExistingEdit) {
                SubtotalCheckCard(subtotalCheck = state.subtotalCheck)
            }

            Text("レシート合計", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = state.totalAmountText,
                onValueChange = viewModel::updateTotalAmount,
                label = { Text("合計金額") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            OutlinedTextField(
                value = state.taxAmountText,
                onValueChange = viewModel::updateTaxAmount,
                label = { Text("税額") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            TotalCheckCard(totalCheck = state.totalCheck)

            if (enableAiParseSettings && state.showAiReparseButton && !state.isExistingEdit) {
                AiReparseDevButton(
                    onClick = viewModel::requestAiReparse,
                    isRunning = state.isAiReparseRunning,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!simplifiedMode) {
                OutlinedTextField(
                    value = state.note,
                    onValueChange = viewModel::updateNote,
                    label = { Text("メモ") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        }
        }
    }
}

@Composable
private fun SubtotalCheckCard(subtotalCheck: SubtotalCheckState) {
    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("小計チェック", style = MaterialTheme.typography.titleMedium)
            LabelValueRow(
                label = "明細合計",
                value = CurrencyUtils.formatYen(subtotalCheck.itemsTotal)
            )
            LabelValueRow(
                label = "読み取った小計",
                value = subtotalCheck.ocrSubtotal?.let(CurrencyUtils::formatYen) ?: "未取得"
            )
            RowAmountLine(
                label = "差額",
                amount = subtotalCheck.difference
            )
            if (subtotalCheck.hasMissingItemAmounts) {
                Text(
                    text = "金額未入力の明細があります（${subtotalCheck.missingItemAmountCount}件）",
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            CheckStatusRow(
                isOk = subtotalCheck.isOkDisplay,
                okText = subtotalCheck.statusMessage ?: "小計一致",
                warningText = when {
                    subtotalCheck.isOkDisplay -> subtotalCheck.statusMessage ?: "小計一致"
                    subtotalCheck.hasMissingItemAmounts -> "未入力の明細は合計に含まれていません"
                    subtotalCheck.ocrSubtotal == null -> "読み取った小計が取得できませんでした"
                    else -> "小計に差があります。明細を確認してください"
                }
            )
        }
    }
}

@Composable
private fun CheckStatusRow(isOk: Boolean, okText: String, warningText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (isOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        Text(
            text = if (isOk) okText else warningText,
            color = if (isOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun TotalCheckCard(totalCheck: com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckResult) {
    ReceiptTotalCheckCard(result = totalCheck)
}

@Composable
private fun RowAmountLine(label: String, amount: Int?) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = amount?.let { CurrencyUtils.formatYen(it) } ?: "-",
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun SimpleLineItemEditor(
    index: Int,
    item: EditableLineItem,
    categories: List<com.mttakao.resimemo.data.db.entity.CategoryEntity>,
    onChange: (EditableLineItem) -> Unit,
    onRemove: () -> Unit
) {
    var categoryDialogOpen by remember { mutableStateOf(false) }

    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "明細 ${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = item.name,
                onValueChange = { onChange(item.copy(name = it)) },
                label = { Text("商品名") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = item.amountText,
                onValueChange = { onChange(item.copy(amountText = it)) },
                label = { Text("金額") },
                placeholder = { Text("未入力") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = item.name.isNotBlank() && item.amountText.isBlank()
            )
            CategoryPickerButton(
                categoryId = item.categoryId,
                categories = categories,
                onCategorySelected = { onChange(item.copy(categoryId = it)) },
                showDialog = categoryDialogOpen,
                onShowDialogChange = { categoryDialogOpen = it }
            )
            OutlinedButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                Text("削除")
            }
        }
    }
}

@Composable
private fun LineItemEditor(
    item: EditableLineItem,
    categories: List<com.mttakao.resimemo.data.db.entity.CategoryEntity>,
    onChange: (EditableLineItem) -> Unit,
    onRemove: () -> Unit
) {
    var categoryDialogOpen by remember { mutableStateOf(false) }

    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = item.name,
                onValueChange = { onChange(item.copy(name = it)) },
                label = { Text("商品名") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = item.amountText,
                onValueChange = { onChange(item.copy(amountText = it)) },
                label = { Text("金額") },
                placeholder = { Text("未入力") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = item.name.isNotBlank() && item.amountText.isBlank()
            )
            OutlinedTextField(
                value = item.quantityText,
                onValueChange = { onChange(item.copy(quantityText = it)) },
                label = { Text("数量") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            CategoryPickerButton(
                categoryId = item.categoryId,
                categories = categories,
                onCategorySelected = { onChange(item.copy(categoryId = it)) },
                showDialog = categoryDialogOpen,
                onShowDialogChange = { categoryDialogOpen = it }
            )

            OutlinedButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                Text("この行を削除")
            }
        }
    }
}
