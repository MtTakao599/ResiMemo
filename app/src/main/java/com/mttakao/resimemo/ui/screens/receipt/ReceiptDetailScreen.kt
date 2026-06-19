package com.mttakao.resimemo.ui.screens.receipt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckPattern
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import com.mttakao.resimemo.ui.components.AmountText
import com.mttakao.resimemo.ui.components.ReceiptTotalCheckCard
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.LabelValueRow
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.formScrollContent
import com.mttakao.resimemo.util.CurrencyUtils

@Composable
fun ReceiptDetailScreen(
    viewModel: ReceiptDetailViewModel,
    onNavigateUp: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    refreshToken: Boolean = false
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(refreshToken) {
        if (refreshToken) {
            viewModel.refresh()
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("レシートを削除しますか？") },
            text = {
                Text("このレシートと明細を削除します。この操作は元に戻せません。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteReceipt(onDeleted)
                    }
                ) {
                    Text("削除する", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    ResiMemoScaffold(
        title = "レシート詳細",
        onNavigateUp = onNavigateUp,
        bottomBar = if (!state.isLoading && state.errorMessage == null) {
            {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onEdit,
                        enabled = !state.isDeleting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("修正")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !state.isDeleting,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        if (state.isDeleting) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(end = 8.dp),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text("レシートを削除")
                    }
                }
            }
        } else {
            null
        }
    ) { paddingModifier ->
        when {
            state.isLoading -> {
                Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            state.errorMessage != null -> {
                Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            else -> {
                Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .formScrollContent()
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    InfoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LabelValueRow(label = "店舗名", value = state.storeName)
                            LabelValueRow(label = "購入日", value = state.dateText)
                            LabelValueRow(
                                label = "合計",
                                value = CurrencyUtils.formatYen(state.totalAmount)
                            )
                            LabelValueRow(
                                label = "税額",
                                value = state.taxAmount?.let(CurrencyUtils::formatYen) ?: "-"
                            )
                            if (state.note.isNotBlank()) {
                                LabelValueRow(label = "メモ", value = state.note)
                            }
                        }
                    }

                    ReceiptTotalCheckCard(
                        result = ReceiptTotalChecker.evaluate(
                            itemSum = state.lineItems.sumOf { it.amount },
                            itemCount = state.lineItems.size,
                            taxAmount = state.taxAmount,
                            totalAmount = state.totalAmount
                        )
                    )

                    Text("明細", style = MaterialTheme.typography.titleMedium)

                    if (state.lineItems.isEmpty()) {
                        Text(
                            text = "明細がありません",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.lineItems.forEachIndexed { index, item ->
                            key(LineItemLazyKeys.forSavedItem(item.itemId)) {
                            InfoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "明細 ${index + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = item.categoryLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    AmountText(amount = item.amount)
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}
