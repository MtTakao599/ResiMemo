package com.mttakao.resimemo.ui.screens.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.IncomeRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.calendar.DailyBalanceAggregator
import com.mttakao.resimemo.domain.calendar.MonthlyPeriod
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class DailyReceiptDisplay(
    val id: Long,
    val storeName: String,
    val categoryLabel: String,
    val note: String,
    val amount: Int,
    val itemCount: Int = 0
)

data class DailyIncomeDisplay(
    val id: Long,
    val title: String,
    val amount: Int,
    val memo: String
)

sealed class DailyEntry {
    data class Receipt(val display: DailyReceiptDisplay) : DailyEntry()
    data class Income(val display: DailyIncomeDisplay) : DailyEntry()
}

data class DailyGroup(
    val dayStart: Long,
    val expenseTotal: Int,
    val incomeTotal: Int,
    val entries: List<DailyEntry>
) {
    val totalAmount: Int get() = expenseTotal + incomeTotal
}

data class DailyListUiState(
    val monthlyPeriod: MonthlyPeriod = MonthlyPeriodCalculator.currentPeriod(
        MonthlyPeriodCalculator.DEFAULT_MONTH_START_DAY
    ),
    val groups: List<DailyGroup> = emptyList(),
    val monthExpenseTotal: Int = 0,
    val monthIncomeTotal: Int = 0
) {
    val monthStart: Long get() = monthlyPeriod.startDateMillis
    val monthTotal: Int get() = monthExpenseTotal
}

class DailyListViewModel(
    private val receiptRepository: ReceiptRepository,
    private val incomeRepository: IncomeRepository,
    private val preferences: AppPreferences
) : ViewModel() {
    private val labelYearMonthFlow = MutableStateFlow(
        MonthlyPeriodCalculator.currentPeriod(preferences.getMonthStartDay()).labelYearMonth
    )

    val uiState: StateFlow<DailyListUiState> = combine(
        labelYearMonthFlow,
        preferences.monthStartDay
    ) { labelYearMonth, monthStartDay ->
        labelYearMonth to monthStartDay
    }.flatMapLatest { (labelYearMonth, monthStartDay) ->
        val period = MonthlyPeriodCalculator.forLabel(labelYearMonth, monthStartDay)
        val monthStart = period.startDateMillis
        val monthEnd = period.endDateExclusiveMillis
        combine(
            receiptRepository.observeReceiptListInRange(monthStart, monthEnd),
            incomeRepository.observeInRange(monthStart, monthEnd),
            receiptRepository.observeTotalInRange(monthStart, monthEnd),
            incomeRepository.observeTotalInRange(monthStart, monthEnd)
        ) { receipts, incomes, expenseTotal, incomeTotal ->
            DailyListUiState(
                monthlyPeriod = period,
                groups = DailyBalanceAggregator.buildDailyGroups(receipts, incomes),
                monthExpenseTotal = expenseTotal,
                monthIncomeTotal = incomeTotal
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyListUiState())

    internal companion object {
        fun buildDailyGroups(
            receipts: List<com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity>,
            incomes: List<IncomeEntity>
        ): List<DailyGroup> = DailyBalanceAggregator.buildDailyGroups(receipts, incomes)
    }

    fun previousMonth() {
        labelYearMonthFlow.value = MonthlyPeriodCalculator.addLabelMonths(labelYearMonthFlow.value, -1)
    }

    fun nextMonth() {
        labelYearMonthFlow.value = MonthlyPeriodCalculator.addLabelMonths(labelYearMonthFlow.value, 1)
    }
}

class DailyListViewModelFactory(
    private val receiptRepository: ReceiptRepository,
    private val incomeRepository: IncomeRepository,
    private val preferences: AppPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return DailyListViewModel(receiptRepository, incomeRepository, preferences) as T
    }
}
