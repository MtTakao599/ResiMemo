package com.mttakao.resimemo.ui.screens.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.export.CategoryDrillDownCalculator
import com.mttakao.resimemo.domain.export.CategoryDrillDownSelection
import com.mttakao.resimemo.domain.export.MonthlyDashboardSummary
import com.mttakao.resimemo.domain.export.SummaryChartData
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils
import com.mttakao.resimemo.util.ExportFileHelper
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(
    viewModel: SummaryViewModel,
    onNavigateUp: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onReceiptClick: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var categoryDrillDownSelection by remember { mutableStateOf(CategoryDrillDownSelection()) }
    LaunchedEffect(state.monthlyPeriod.labelYearMonth) {
        categoryDrillDownSelection = CategoryDrillDownSelection()
    }
    val dailyChartPoints = remember(state.dailySummaries, state.dashboard.maxSpendingDay) {
        SummaryChartData.buildDailySpendingPoints(
            dailySummaries = state.dailySummaries,
            maxSpendingDayStart = state.dashboard.maxSpendingDay?.dayStart
        )
    }
    val categoryDrillDownView = remember(
        state.itemExportRows,
        state.categories,
        categoryDrillDownSelection
    ) {
        CategoryDrillDownCalculator.buildView(
            items = state.itemExportRows,
            categories = state.categories,
            selection = categoryDrillDownSelection
        )
    }
    val hasAnyData = state.dashboard.incomeTotal > 0 ||
        state.dashboard.actualSpending > 0 ||
        state.dashboard.receiptCount > 0

    LaunchedEffect(viewModel) {
        viewModel.exportEvent.collect { event ->
            when (event) {
                is ExportEvent.Success -> {
                    snackbarHostState.showSnackbar(event.message)
                    ExportFileHelper.shareFile(context, event.file, event.mimeType)
                }
                is ExportEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
        ResiMemoScaffold(
            title = "月別集計",
            onNavigateUp = onNavigateUp
        ) { paddingModifier ->
            LazyColumn(
                modifier = paddingModifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = screenScrollContentPadding(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    MonthSelector(
                        monthLabel = state.monthlyPeriod.monthLabel,
                        periodRangeLabel = state.monthlyPeriod.periodRangeLabel.takeIf {
                            state.monthlyPeriod.showsPeriodRange
                        },
                        isCurrentMonth = state.isCurrentMonth,
                        onPrevious = viewModel::previousMonth,
                        onNext = viewModel::nextMonth,
                        onCurrentMonth = viewModel::goToCurrentMonth
                    )
                }

                item {
                    MonthlyBalanceSummaryCard(
                        dashboard = state.dashboard,
                        monthLabel = state.monthlyPeriod.monthLabel,
                        hasAnyData = hasAnyData
                    )
                }

                item {
                    DailySpendingChartCard(points = dailyChartPoints)
                }

                item {
                    CategoryDrillDownChartCard(
                        view = categoryDrillDownView,
                        selection = categoryDrillDownSelection,
                        categoryTree = state.categoryTree,
                        onDrillInto = { rowName ->
                            categoryDrillDownSelection = CategoryDrillDownCalculator.drillInto(
                                selection = categoryDrillDownSelection,
                                rowName = rowName,
                                currentLevel = categoryDrillDownView.level
                            )
                        },
                        onBack = {
                            categoryDrillDownSelection = CategoryDrillDownCalculator.goBack(
                                categoryDrillDownSelection
                            )
                        }
                    )
                }

                item {
                    StoreRankingWithBarsCard(stores = state.storeRanking)
                }

                item {
                    SummaryExportCard(
                        isExporting = state.isExporting,
                        onExportReceiptsCsv = { viewModel.exportReceiptsCsv(context) },
                        onExportItemsCsv = { viewModel.exportItemsCsv(context) },
                        onExportPdf = { viewModel.exportPdf(context) },
                        onExportExcel = { viewModel.exportExcel(context) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthSelector(
    monthLabel: String,
    periodRangeLabel: String?,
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
                    tint = MonthlySummaryColors.sectionTitle()
                )
            }
            Text(
                text = monthLabel,
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MonthlySummaryColors.sectionTitle()
            )
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "翌月",
                    tint = MonthlySummaryColors.sectionTitle()
                )
            }
        }
        periodRangeLabel?.let { rangeLabel ->
            Text(
                text = "集計期間: $rangeLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MonthlySummaryColors.sectionTitle()
            )
        }
        if (!isCurrentMonth) {
            TextButton(onClick = onCurrentMonth) {
                Text("今月へ戻る", color = MonthlySummaryColors.primaryAmount())
            }
        }
    }
}

@Composable
private fun MonthlyBalanceSummaryCard(
    dashboard: MonthlyDashboardSummary,
    monthLabel: String,
    hasAnyData: Boolean
) {
    SummaryCard {
        SummarySectionTitle(text = "今月の収支")
        Text(
            text = monthLabel,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MonthlySummaryColors.cardSubtitle()
        )
        if (!hasAnyData) {
            SummaryChartEmptyMessage(text = "この月の記録はまだありません")
        } else {
            SummaryMetricRow(
                label = "収入",
                amount = dashboard.incomeTotal,
                emphasis = SummaryAmountEmphasis.Income,
                amountStyle = MaterialTheme.typography.titleLarge
            )
            SummaryMetricRow(
                label = "支出",
                amount = dashboard.actualSpending,
                emphasis = SummaryAmountEmphasis.Expense,
                amountStyle = MaterialTheme.typography.titleLarge
            )
            SummaryCardDivider()
            SummaryBalanceRow(balance = dashboard.balance)
            SummaryCardDivider()
            SummaryLabelValueRow(label = "レシート枚数", value = "${dashboard.receiptCount}件")
            SummaryLabelValueRow(
                label = "1日平均支出",
                value = CurrencyUtils.formatYen(dashboard.dailyAverage)
            )
            dashboard.maxSpendingDay?.let { maxDay ->
                SummaryLabelValueRow(
                    label = "最大支出日",
                    value = "${formatShortDate(maxDay.dayStart)}  ${CurrencyUtils.formatYen(maxDay.totalAmount)}"
                )
            } ?: SummaryLabelValueRow(label = "最大支出日", value = "—")
            if (dashboard.discountTotal < 0) {
                SummaryMetricRow(
                    label = "値引・割引",
                    amount = dashboard.discountTotal,
                    emphasis = SummaryAmountEmphasis.Adjustment
                )
            }
        }
    }
}

private fun formatShortDate(dayStart: Long): String {
    val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = dayStart }
    return "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
}
