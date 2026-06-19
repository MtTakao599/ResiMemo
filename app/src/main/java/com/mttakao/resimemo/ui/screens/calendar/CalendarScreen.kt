package com.mttakao.resimemo.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.ReceiptListRow
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding
import com.mttakao.resimemo.ui.screens.daily.DailyIncomeDisplay
import com.mttakao.resimemo.ui.screens.daily.DailyReceiptDisplay
import com.mttakao.resimemo.ui.theme.AmountColors
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    onNavigateUp: () -> Unit,
    onReceiptClick: (Long) -> Unit,
    onIncomeClick: (Long) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ResiMemoScaffold(title = "カレンダー", onNavigateUp = onNavigateUp) { paddingModifier ->
        LazyColumn(
            modifier = paddingModifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = screenScrollContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                CalendarMonthSelector(
                    monthLabel = DateUtils.formatMonth(state.monthStart),
                    isCurrentMonth = state.isCurrentMonth,
                    onPrevious = viewModel::previousMonth,
                    onNext = viewModel::nextMonth,
                    onCurrentMonth = viewModel::goToCurrentMonth
                )
            }

            item {
                CalendarWeekdayHeader(labels = state.weekdayLabels)
            }

            item {
                CalendarGrid(
                    cells = state.cells,
                    onDayClick = { dayStart ->
                        dayStart?.let(viewModel::selectDay)
                    }
                )
            }

            item {
                state.selectedDayDetail?.let { detail ->
                    CalendarDayDetailCard(
                        detail = detail,
                        onReceiptClick = onReceiptClick,
                        onIncomeClick = onIncomeClick
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthSelector(
    monthLabel: String,
    isCurrentMonth: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCurrentMonth: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "前月",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = monthLabel,
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "翌月",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (!isCurrentMonth) {
            TextButton(onClick = onCurrentMonth) {
                Text("今月へ戻る", color = AmountColors.incomeAmountColor())
            }
        }
    }
}

@Composable
private fun CalendarWeekdayHeader(labels: List<String>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = AmountColors.secondaryAmountColor()
            )
        }
    }
}

@Composable
private fun CalendarGrid(
    cells: List<CalendarDayCellUi>,
    onDayClick: (Long?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { cell ->
                    CalendarDayCell(
                        cell = cell,
                        modifier = Modifier.weight(1f),
                        onClick = { onDayClick(cell.dayStart) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    cell: CalendarDayCellUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val background = when {
        cell.dayStart == null -> MaterialTheme.colorScheme.surface
        cell.isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val borderColor = when {
        cell.isToday -> AmountColors.incomeAmountColor()
        cell.isSelected -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }

    Column(
        modifier = modifier
            .aspectRatio(0.82f)
            .clip(shape)
            .background(background, shape)
            .border(width = if (cell.isToday) 1.5.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(enabled = cell.dayStart != null, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (cell.dayOfMonth == null) return@Column

        Text(
            text = cell.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (cell.isSelected || cell.isToday) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
            },
            fontWeight = if (cell.isSelected || cell.isToday) FontWeight.Bold else FontWeight.Normal
        )
        if (cell.incomeTotal > 0) {
            Text(
                text = CurrencyUtils.formatCalendarCompact(cell.incomeTotal, isIncome = true),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                color = AmountColors.incomeAmountColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        if (cell.expenseTotal != 0) {
            Text(
                text = CurrencyUtils.formatCalendarCompact(cell.expenseTotal),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                color = AmountColors.expenseAmountColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CalendarDayDetailCard(
    detail: CalendarDayDetailUi,
    onReceiptClick: (Long) -> Unit,
    onIncomeClick: (Long) -> Unit
) {
    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = detail.dateLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (detail.showExpenseSummary) {
                CalendarSummaryRow(
                    label = "支出",
                    amountText = CurrencyUtils.formatYen(detail.expenseTotal),
                    valueColor = AmountColors.expenseAmountColor()
                )
            }
            if (detail.showIncomeSummary) {
                CalendarSummaryRow(
                    label = "収入",
                    amountText = CurrencyUtils.formatYen(detail.incomeTotal),
                    valueColor = AmountColors.incomeAmountColor()
                )
            }

            if (detail.isEmpty) {
                Text(
                    text = "この日の記録はありません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (detail.receipts.isNotEmpty()) {
                    Text("支出", style = MaterialTheme.typography.labelLarge)
                    detail.receipts.forEach { receipt ->
                        CalendarReceiptRow(receipt = receipt, onClick = { onReceiptClick(receipt.id) })
                    }
                }
                if (detail.incomes.isNotEmpty()) {
                    Text("収入", style = MaterialTheme.typography.labelLarge)
                    detail.incomes.forEach { income ->
                        CalendarIncomeRow(
                            income = income,
                            onClick = { onIncomeClick(income.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarSummaryRow(
    label: String,
    amountText: String,
    valueColor: androidx.compose.ui.graphics.Color? = null
) {
    val resolvedColor = valueColor ?: AmountColors.expenseAmountColor()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = amountText,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = resolvedColor
        )
    }
}

@Composable
private fun CalendarReceiptRow(
    receipt: DailyReceiptDisplay,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ReceiptListRow(
            storeName = receipt.storeName,
            categoryLabel = "",
            note = if (receipt.itemCount > 0) "${receipt.itemCount}明細" else "",
            amount = receipt.amount,
            amountColor = AmountColors.expenseAmountColor(),
            onClick = onClick
        )
    }
}

@Composable
private fun CalendarIncomeRow(
    income: DailyIncomeDisplay,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ReceiptListRow(
            storeName = income.title,
            categoryLabel = "収入",
            note = income.memo,
            amount = income.amount,
            amountColor = AmountColors.incomeAmountColor(),
            onClick = onClick
        )
    }
}
