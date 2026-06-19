package com.mttakao.resimemo.ui.screens.daily

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.ui.components.AmountText
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.ReceiptListRow
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils

@Composable
fun DailyListScreen(
    viewModel: DailyListViewModel,
    onNavigateUp: () -> Unit,
    onReceiptClick: (Long) -> Unit,
    onIncomeClick: (Long) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ResiMemoScaffold(title = "日別一覧", onNavigateUp = onNavigateUp) { paddingModifier ->
        LazyColumn(
            modifier = paddingModifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = screenScrollContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = viewModel::previousMonth) {
                        Text("前月")
                    }
                    Text(
                        text = state.monthlyPeriod.monthLabel,
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(onClick = viewModel::nextMonth) {
                        Text("翌月")
                    }
                }
            }

            item {
                InfoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.monthIncomeTotal > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("収入合計", style = MaterialTheme.typography.labelLarge)
                                AmountText(
                                    amount = state.monthIncomeTotal,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("支出合計", style = MaterialTheme.typography.labelLarge)
                            AmountText(
                                amount = state.monthExpenseTotal,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
            }

            if (state.groups.isEmpty()) {
                item {
                    Text(
                        text = "この月の記録はありません",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.groups.forEach { group ->
                item(key = "header_${group.dayStart}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateUtils.formatDate(group.dayStart),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                if (group.incomeTotal > 0) {
                                    Text(
                                        text = "収入 ${CurrencyUtils.formatYen(group.incomeTotal)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (group.expenseTotal > 0) {
                                    AmountText(amount = group.expenseTotal)
                                }
                            }
                        }
                    }
                }
                items(group.entries, key = { entry ->
                    when (entry) {
                        is DailyEntry.Income -> "income_${entry.display.id}"
                        is DailyEntry.Receipt -> "receipt_${entry.display.id}"
                    }
                }) { entry ->
                    when (entry) {
                        is DailyEntry.Income -> {
                            ReceiptListRow(
                                storeName = entry.display.title,
                                categoryLabel = "収入",
                                note = entry.display.memo,
                                amount = entry.display.amount,
                                onClick = { onIncomeClick(entry.display.id) }
                            )
                        }
                        is DailyEntry.Receipt -> {
                            ReceiptListRow(
                                storeName = entry.display.storeName,
                                categoryLabel = "",
                                note = entry.display.note,
                                amount = entry.display.amount,
                                onClick = { onReceiptClick(entry.display.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
