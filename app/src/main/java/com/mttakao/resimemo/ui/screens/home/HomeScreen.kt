package com.mttakao.resimemo.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.SnackbarHostState
import com.mttakao.resimemo.ui.components.AmountText
import com.mttakao.resimemo.ui.components.DeveloperSupportLink
import kotlinx.coroutines.launch
import com.mttakao.resimemo.ui.components.ReceiptListRow
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding
import com.mttakao.resimemo.ui.screens.receipt.ReceiptCaptureUiLabels
import com.mttakao.resimemo.util.DateUtils

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onManualEntry: () -> Unit,
    onIncomeEntry: () -> Unit,
    onReceiptCapture: () -> Unit,
    onReceiptFromGallery: () -> Unit,
    onDailyList: () -> Unit,
    onCalendar: () -> Unit,
    onSummary: () -> Unit,
    onSearch: () -> Unit,
    onProductPrice: () -> Unit,
    onSettings: () -> Unit,
    onAiJsonImport: () -> Unit,
    onReceiptClick: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    ResiMemoScaffold(
        title = "レシメモ",
        snackbarHostState = snackbarHostState,
        actions = {
            DeveloperSupportLink(
                modifier = Modifier.padding(end = 4.dp),
                onOpenFailure = {
                    scope.launch {
                        snackbarHostState.showSnackbar("ブラウザを開けませんでした")
                    }
                }
            )
        }
    ) { paddingModifier ->
        LazyColumn(
            modifier = paddingModifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = screenScrollContentPadding(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HomeSummaryCard(
                    todayTotal = state.todayTotal,
                    monthTotal = state.monthTotal
                )
            }

            item {
                Button(
                    onClick = onAiJsonImport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        text = ReceiptCaptureUiLabels.HOME_AI_RECEIPT,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            item {
                Text(
                    text = "支出を登録",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onReceiptCapture,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(ReceiptCaptureUiLabels.HOME_CAPTURE)
                    }
                    OutlinedButton(
                        onClick = onReceiptFromGallery,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(ReceiptCaptureUiLabels.HOME_FROM_PHOTO)
                    }
                    OutlinedButton(
                        onClick = onManualEntry,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(ReceiptCaptureUiLabels.HOME_MANUAL_ENTRY)
                    }
                }
            }

            item {
                Text(
                    text = "収入",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onIncomeEntry,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("収入を登録")
                }
            }

            item {
                Text(
                    text = "確認",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSearch, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.Default.Search, contentDescription = null)
                        Text("検索", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = onCalendar, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Text("カレンダー", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = onDailyList, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
                        Text("日別一覧", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = onSummary, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.Default.PieChart, contentDescription = null)
                        Text("月別集計", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onProductPrice, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.Default.ShoppingBag, contentDescription = null)
                        Text("商品価格", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Icon(Icons.Default.Settings, contentDescription = null)
                        Text("設定", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            item {
                Text(
                    text = "最近の記録",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.recentReceipts.isEmpty()) {
                item {
                    Text(
                        text = "レシートを撮影または写真から読み込み、内容を確認してから保存できます。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    Text(
                        text = "まだ記録がありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.recentReceipts, key = { it.id }) { receipt ->
                    ReceiptListRow(
                        storeName = receipt.storeName,
                        categoryLabel = DateUtils.formatDate(
                            DateUtils.receiptListDayStart(receipt.purchasedAt, receipt.createdAt)
                        ),
                        note = receipt.note,
                        amount = receipt.totalAmount,
                        onClick = { onReceiptClick(receipt.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSummaryCard(
    todayTotal: Int,
    monthTotal: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SummaryAmountRow(
                label = "今日の支出",
                amount = todayTotal,
                amountStyle = MaterialTheme.typography.titleLarge
            )
            SummaryAmountRow(
                label = "今月の支出",
                amount = monthTotal,
                amountStyle = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun SummaryAmountRow(
    label: String,
    amount: Int,
    amountStyle: androidx.compose.ui.text.TextStyle
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        AmountText(
            amount = amount,
            style = amountStyle
        )
    }
}
