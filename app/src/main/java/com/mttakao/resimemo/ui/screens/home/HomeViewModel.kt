package com.mttakao.resimemo.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val todayTotal: Int = 0,
    val monthTotal: Int = 0,
    val recentReceipts: List<ReceiptEntity> = emptyList()
)

class HomeViewModel(
    repository: ReceiptRepository,
    preferences: AppPreferences
) : ViewModel() {
    private val todayStart = DateUtils.startOfToday()
    private val todayEnd = DateUtils.endOfToday()

    val uiState: StateFlow<HomeUiState> = preferences.monthStartDay.flatMapLatest { monthStartDay ->
        val period = MonthlyPeriodCalculator.currentPeriod(monthStartDay)
        combine(
            repository.observeTotalInRange(todayStart, todayEnd),
            repository.observeTotalInRange(period.startDateMillis, period.endDateExclusiveMillis),
            repository.observeRecentReceipts(5)
        ) { today, month, recent ->
            HomeUiState(
                todayTotal = today,
                monthTotal = month,
                recentReceipts = recent
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}

class HomeViewModelFactory(
    private val repository: ReceiptRepository,
    private val preferences: AppPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HomeViewModel(repository, preferences) as T
    }
}
