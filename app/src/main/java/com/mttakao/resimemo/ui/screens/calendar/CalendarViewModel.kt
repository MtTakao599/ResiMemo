package com.mttakao.resimemo.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.repository.IncomeRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.calendar.DailyBalanceAggregator
import com.mttakao.resimemo.domain.calendar.DayBalance
import com.mttakao.resimemo.ui.screens.daily.DailyIncomeDisplay
import com.mttakao.resimemo.ui.screens.daily.DailyReceiptDisplay
import com.mttakao.resimemo.util.CalendarGridUtils
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class CalendarDayCellUi(
    val dayStart: Long?,
    val dayOfMonth: Int?,
    val expenseTotal: Int,
    val incomeTotal: Int,
    val isToday: Boolean,
    val isSelected: Boolean
)

data class CalendarDayDetailUi(
    val dateLabel: String,
    val expenseTotal: Int,
    val incomeTotal: Int,
    val balance: Int,
    val receipts: List<DailyReceiptDisplay>,
    val incomes: List<DailyIncomeDisplay>,
    val isEmpty: Boolean
) {
    /** カレンダー詳細では収入サマリー行を出すか（0円の日は非表示） */
    val showIncomeSummary: Boolean get() = incomeTotal > 0

    /** カレンダー詳細では支出サマリー行を出すか */
    val showExpenseSummary: Boolean get() = expenseTotal != 0
}

data class CalendarUiState(
    val monthStart: Long = DateUtils.startOfMonth(System.currentTimeMillis()),
    val selectedDayStart: Long = DateUtils.startOfToday(),
    val weekdayLabels: List<String> = CalendarGridUtils.WEEKDAY_LABELS_MONDAY_FIRST,
    val cells: List<CalendarDayCellUi> = emptyList(),
    val selectedDayDetail: CalendarDayDetailUi? = null,
    val isCurrentMonth: Boolean = true
)

class CalendarViewModel(
    private val receiptRepository: ReceiptRepository,
    private val incomeRepository: IncomeRepository
) : ViewModel() {

    private val monthStartFlow = MutableStateFlow(DateUtils.startOfMonth(System.currentTimeMillis()))
    private val selectedDayFlow = MutableStateFlow(CalendarGridUtils.defaultSelectedDayForMonth(monthStartFlow.value))

    val uiState: StateFlow<CalendarUiState> = monthStartFlow.flatMapLatest { monthStart ->
        combine(
            receiptRepository.observeReceiptListInRange(monthStart, DateUtils.endOfMonth(monthStart)),
            incomeRepository.observeInRange(monthStart, DateUtils.endOfMonth(monthStart)),
            selectedDayFlow
        ) { receipts, incomes, selectedDay ->
            val balances = DailyBalanceAggregator.aggregateByDay(receipts, incomes)
            val monthEnd = DateUtils.endOfMonth(monthStart)
            val selectedInMonth = selectedDay.takeIf { it in monthStart until monthEnd }
                ?: CalendarGridUtils.defaultSelectedDayForMonth(monthStart)
            val cells = CalendarGridUtils.buildMonthGrid(monthStart).map { cell ->
                val balance = cell.dayStart?.let { balances[it] }
                CalendarDayCellUi(
                    dayStart = cell.dayStart,
                    dayOfMonth = cell.dayOfMonth,
                    expenseTotal = balance?.expenseTotal ?: 0,
                    incomeTotal = balance?.incomeTotal ?: 0,
                    isToday = cell.dayStart?.let(CalendarGridUtils::isToday) == true,
                    isSelected = cell.dayStart == selectedInMonth
                )
            }
            CalendarUiState(
                monthStart = monthStart,
                selectedDayStart = selectedInMonth,
                cells = cells,
                selectedDayDetail = buildDayDetail(selectedInMonth, balances[selectedInMonth]),
                isCurrentMonth = DateUtils.formatMonthKey(monthStart) ==
                    DateUtils.formatMonthKey(System.currentTimeMillis())
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarUiState())

    fun previousMonth() {
        monthStartFlow.value = DateUtils.addMonths(monthStartFlow.value, -1)
        selectedDayFlow.value = CalendarGridUtils.defaultSelectedDayForMonth(monthStartFlow.value)
    }

    fun nextMonth() {
        monthStartFlow.value = DateUtils.addMonths(monthStartFlow.value, 1)
        selectedDayFlow.value = CalendarGridUtils.defaultSelectedDayForMonth(monthStartFlow.value)
    }

    fun goToCurrentMonth() {
        val currentMonth = DateUtils.startOfMonth(System.currentTimeMillis())
        monthStartFlow.value = currentMonth
        selectedDayFlow.value = DateUtils.startOfToday()
    }

    fun selectDay(dayStart: Long) {
        selectedDayFlow.value = dayStart
    }

    internal companion object {
        fun buildDayDetail(dayStart: Long, balance: DayBalance?): CalendarDayDetailUi {
            if (balance == null) {
                return CalendarDayDetailUi(
                    dateLabel = DateUtils.formatDateLong(dayStart),
                    expenseTotal = 0,
                    incomeTotal = 0,
                    balance = 0,
                    receipts = emptyList(),
                    incomes = emptyList(),
                    isEmpty = true
                )
            }
            return CalendarDayDetailUi(
                dateLabel = DateUtils.formatDateLong(dayStart),
                expenseTotal = balance.expenseTotal,
                incomeTotal = balance.incomeTotal,
                balance = balance.balance,
                receipts = balance.receipts,
                incomes = balance.incomes,
                isEmpty = balance.receiptCount == 0 && balance.incomeCount == 0
            )
        }
    }
}

class CalendarViewModelFactory(
    private val receiptRepository: ReceiptRepository,
    private val incomeRepository: IncomeRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return CalendarViewModel(receiptRepository, incomeRepository) as T
    }
}
