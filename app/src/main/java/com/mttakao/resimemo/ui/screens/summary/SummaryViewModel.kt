package com.mttakao.resimemo.ui.screens.summary

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.domain.calendar.MonthlyPeriod
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.domain.export.CategoryAggregationNode
import com.mttakao.resimemo.domain.export.MajorCategorySummary
import com.mttakao.resimemo.domain.export.MonthlyAggregation
import com.mttakao.resimemo.domain.export.MonthlyAggregationCalculator
import com.mttakao.resimemo.domain.export.MonthlyDashboardSummary
import com.mttakao.resimemo.domain.export.ProductAggregationSummary
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.IncomeRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.util.DateUtils
import com.mttakao.resimemo.util.MonthlyCsvExporter
import com.mttakao.resimemo.util.MonthlyExcelExporter
import com.mttakao.resimemo.domain.export.MonthlyExcelExportBuilder
import com.mttakao.resimemo.util.MonthlyPdfExporter
import com.mttakao.resimemo.util.MonthlyReportData
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MonthlyReceiptDisplay(
    val id: Long,
    val storeName: String,
    val purchaseDateLabel: String,
    val note: String,
    val amount: Int
)

private data class SummaryAggregationInput(
    val receipts: List<ReceiptExportRow>,
    val items: List<ReceiptItemExportRow>,
    val receiptList: List<ReceiptListRowEntity>,
    val incomes: List<IncomeEntity>,
    val categoryEntities: List<CategoryEntity>
)

data class SummaryUiState(
    val monthlyPeriod: MonthlyPeriod = MonthlyPeriodCalculator.currentPeriod(
        MonthlyPeriodCalculator.DEFAULT_MONTH_START_DAY
    ),
    val dashboard: MonthlyDashboardSummary = MonthlyDashboardSummary(
        actualSpending = 0,
        incomeTotal = 0,
        balance = 0,
        receiptCount = 0,
        dailyAverage = 0,
        maxSpendingDay = null,
        discountTotal = 0,
        positiveItemTotal = 0
    ),
    val storeRanking: List<StoreSummaryRow> = emptyList(),
    val dailySummaries: List<DailySummaryRow> = emptyList(),
    val categoryTree: List<CategoryAggregationNode> = emptyList(),
    val topProducts: List<ProductAggregationSummary> = emptyList(),
    val majorCategorySummaries: List<MajorCategorySummary> = emptyList(),
    val itemExportRows: List<ReceiptItemExportRow> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val receipts: List<MonthlyReceiptDisplay> = emptyList(),
    val isExporting: Boolean = false,
    val isCurrentMonth: Boolean = true
) {
    val rangeStart: Long get() = monthlyPeriod.startDateMillis
    val monthTotal: Int get() = dashboard.actualSpending
}

sealed class ExportEvent {
    data class Success(
        val message: String,
        val file: File,
        val mimeType: String
    ) : ExportEvent()

    data class Error(val message: String) : ExportEvent()
}

class SummaryViewModel(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository,
    private val incomeRepository: IncomeRepository,
    private val preferences: AppPreferences
) : ViewModel() {
    private val labelYearMonthFlow = MutableStateFlow(
        MonthlyPeriodCalculator.currentPeriod(preferences.getMonthStartDay()).labelYearMonth
    )
    private val exportingFlow = MutableStateFlow(false)
    private val _exportEvent = MutableSharedFlow<ExportEvent>()
    val exportEvent: SharedFlow<ExportEvent> = _exportEvent.asSharedFlow()

    private val categories = categoryRepository.observeActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<SummaryUiState> = combine(
        labelYearMonthFlow,
        preferences.monthStartDay
    ) { labelYearMonth, monthStartDay ->
        labelYearMonth to monthStartDay
    }.flatMapLatest { (labelYearMonth, monthStartDay) ->
        val period = MonthlyPeriodCalculator.forLabel(labelYearMonth, monthStartDay)
        val rangeStart = period.startDateMillis
        val rangeEnd = period.endDateExclusiveMillis
        val currentPeriod = MonthlyPeriodCalculator.currentPeriod(monthStartDay)
        combine(
            combine(
                receiptRepository.observeReceiptExportRows(rangeStart, rangeEnd),
                receiptRepository.observeItemExportRows(rangeStart, rangeEnd),
                receiptRepository.observeReceiptListInRange(rangeStart, rangeEnd),
                incomeRepository.observeInRange(rangeStart, rangeEnd),
                categories
            ) { receipts, items, receiptList, incomes, categoryEntities ->
                SummaryAggregationInput(
                    receipts = receipts,
                    items = items,
                    receiptList = receiptList,
                    incomes = incomes,
                    categoryEntities = categoryEntities
                )
            },
            exportingFlow
        ) { input, isExporting ->
            val aggregation = MonthlyAggregationCalculator.compute(
                receipts = input.receipts,
                items = input.items,
                categories = input.categoryEntities,
                rangeStartMillis = rangeStart,
                rangeEndExclusiveMillis = rangeEnd,
                incomes = input.incomes
            )
            SummaryUiState(
                monthlyPeriod = period,
                dashboard = aggregation.dashboard,
                storeRanking = aggregation.storeRanking,
                dailySummaries = aggregation.dailySummaries,
                categoryTree = aggregation.categoryTree,
                topProducts = aggregation.topProducts,
                majorCategorySummaries = aggregation.majorCategorySummaries,
                itemExportRows = input.items,
                categories = input.categoryEntities,
                receipts = buildReceiptDisplays(input.receiptList),
                isExporting = isExporting,
                isCurrentMonth = period.labelYearMonth == currentPeriod.labelYearMonth
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SummaryUiState())

    init {
        viewModelScope.launch {
            categoryRepository.backfillMissingItemCategories()
        }
    }

    fun previousMonth() {
        labelYearMonthFlow.value = MonthlyPeriodCalculator.addLabelMonths(labelYearMonthFlow.value, -1)
    }

    fun nextMonth() {
        labelYearMonthFlow.value = MonthlyPeriodCalculator.addLabelMonths(labelYearMonthFlow.value, 1)
    }

    fun goToCurrentMonth() {
        labelYearMonthFlow.value =
            MonthlyPeriodCalculator.currentPeriod(preferences.getMonthStartDay()).labelYearMonth
    }

    fun exportReceiptsCsv(context: Context) {
        export(context, mimeType = "text/csv", successMessage = "レシートCSVを出力しました") { period ->
            val receipts = receiptRepository.getReceiptExportRows(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            MonthlyCsvExporter.writeReceiptsCsv(context, receipts, period.exportFileKey)
        }
    }

    fun exportItemsCsv(context: Context) {
        export(context, mimeType = "text/csv", successMessage = "明細CSVを出力しました") { period ->
            val items = receiptRepository.getItemExportRows(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val incomes = incomeRepository.getInRange(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            MonthlyCsvExporter.writeItemsCsv(
                context,
                items,
                period.exportFileKey,
                categories.value,
                incomes
            )
        }
    }

    fun exportPdf(context: Context) {
        export(context, mimeType = "application/pdf", successMessage = "PDFを出力しました") { period ->
            val receipts = receiptRepository.getReceiptExportRows(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val items = receiptRepository.getItemExportRows(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val categoryEntities = categories.value
            val incomes = incomeRepository.getInRange(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val aggregation = MonthlyAggregationCalculator.compute(
                receipts = receipts,
                items = items,
                categories = categoryEntities,
                rangeStartMillis = period.startDateMillis,
                rangeEndExclusiveMillis = period.endDateExclusiveMillis,
                incomes = incomes
            )
            MonthlyPdfExporter.writeMonthlyReport(
                context,
                MonthlyReportData(
                    monthKey = period.exportFileKey,
                    monthLabel = period.monthLabel,
                    periodRangeLabel = period.periodRangeLabel,
                    monthTotal = aggregation.receiptTotal,
                    dashboard = aggregation.dashboard,
                    storeSummaries = aggregation.storeRanking,
                    dailySummaries = aggregation.dailySummaries,
                    majorCategorySummaries = aggregation.majorCategorySummaries,
                    categoryTree = aggregation.categoryTree,
                    receipts = receipts
                )
            )
        }
    }

    fun exportExcel(context: Context) {
        export(
            context,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            successMessage = "集計Excelを出力しました"
        ) { period ->
            val receipts = receiptRepository.getReceiptExportRows(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val items = receiptRepository.getItemExportRows(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val categoryEntities = categories.value
            val incomes = incomeRepository.getInRange(
                period.startDateMillis,
                period.endDateExclusiveMillis
            )
            val exportData = MonthlyExcelExportBuilder.build(
                period = period,
                receipts = receipts,
                items = items,
                categories = categoryEntities,
                incomes = incomes
            )
            MonthlyExcelExporter.writeMonthlyWorkbook(
                context = context,
                data = exportData,
                fileNameSuffix = period.excelExportFileNameSuffix
            )
        }
    }

    private fun export(
        context: Context,
        mimeType: String,
        successMessage: String,
        block: suspend (MonthlyPeriod) -> File
    ) {
        viewModelScope.launch {
            exportingFlow.update { true }
            val period = uiState.value.monthlyPeriod
            runCatching {
                block(period)
            }.onSuccess { file ->
                _exportEvent.emit(
                    ExportEvent.Success(
                        message = successMessage,
                        file = file,
                        mimeType = mimeType
                    )
                )
            }.onFailure { error ->
                _exportEvent.emit(
                    ExportEvent.Error(
                        message = error.message ?: "出力に失敗しました"
                    )
                )
            }
            exportingFlow.update { false }
        }
    }

    internal companion object {
        fun buildReceiptDisplays(receipts: List<ReceiptListRowEntity>): List<MonthlyReceiptDisplay> =
            receipts.map { receipt ->
                MonthlyReceiptDisplay(
                    id = receipt.id,
                    storeName = receipt.storeName,
                    purchaseDateLabel = DateUtils.formatPurchaseDate(receipt.purchasedAt),
                    note = receipt.note,
                    amount = receipt.totalAmount
                )
            }

        fun emptyMonthState(period: MonthlyPeriod): SummaryUiState =
            SummaryUiState(monthlyPeriod = period)
    }
}

class SummaryViewModelFactory(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository,
    private val incomeRepository: IncomeRepository,
    private val preferences: AppPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return SummaryViewModel(
            receiptRepository,
            categoryRepository,
            incomeRepository,
            preferences
        ) as T
    }
}
