package com.mttakao.resimemo.ui.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.RecurringEntryRepository
import com.mttakao.resimemo.data.repository.RegisterRecurringMonthResult
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.recurring.RecurringDateCalculator
import com.mttakao.resimemo.domain.recurring.RecurringEntryListBuilder
import com.mttakao.resimemo.domain.recurring.RecurringEntryType
import com.mttakao.resimemo.util.CurrencyUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

data class RecurringCandidateUi(
    val templateId: Long,
    val title: String,
    val type: RecurringEntryType,
    val amount: Int,
    val amountText: String,
    val dayOfMonth: Int,
    val scheduledDateMillis: Long,
    val scheduledDateLabel: String,
    val monthDayLabel: String
)

data class RecurringRegisteredUi(
    val templateId: Long,
    val title: String,
    val type: RecurringEntryType,
    val amount: Int,
    val amountText: String
)

data class RecurringTemplateListItemUi(
    val id: Long,
    val title: String,
    val type: RecurringEntryType,
    val amountText: String,
    val dayOfMonth: Int,
    val isActive: Boolean,
    val categoryPath: String
)

data class RecurringEntryUiState(
    val yearMonth: String = RecurringDateCalculator.currentYearMonth(),
    val yearMonthLabel: String = "",
    val candidates: List<RecurringCandidateUi> = emptyList(),
    val registered: List<RecurringRegisteredUi> = emptyList(),
    val templates: List<RecurringTemplateListItemUi> = emptyList(),
    val confirmTarget: RecurringCandidateUi? = null,
    val isRegistering: Boolean = false,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null
)

class RecurringEntryViewModel(
    private val recurringEntryRepository: RecurringEntryRepository,
    categoryRepository: CategoryRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _actionState = MutableStateFlow(RecurringActionState())
    private val categories = categoryRepository.observeActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<RecurringEntryUiState> = preferences.monthStartDay.flatMapLatest { monthStartDay ->
        val yearMonth = RecurringDateCalculator.currentYearMonth(monthStartDay)
        combine(
            recurringEntryRepository.observeAllTemplates(),
            recurringEntryRepository.observeOccurrencesForMonth(yearMonth),
            categories,
            _actionState
        ) { templates, occurrences, categoryList, action ->
            buildUiState(yearMonth, monthStartDay, templates, occurrences, categoryList, action)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecurringEntryUiState())

    fun requestRegister(candidate: RecurringCandidateUi) {
        _actionState.update { it.copy(confirmTarget = candidate, errorMessage = null) }
    }

    fun dismissConfirm() {
        _actionState.update { it.copy(confirmTarget = null) }
    }

    fun confirmRegister() {
        val target = _actionState.value.confirmTarget ?: return
        viewModelScope.launch {
            _actionState.update { it.copy(isRegistering = true, errorMessage = null) }
            val yearMonth = uiState.value.yearMonth
            when (val result = recurringEntryRepository.registerForMonth(target.templateId, yearMonth)) {
                is RegisterRecurringMonthResult.Success -> {
                    _actionState.update {
                        it.copy(
                            isRegistering = false,
                            confirmTarget = null,
                            snackbarMessage = "今月分を登録しました"
                        )
                    }
                }
                RegisterRecurringMonthResult.AlreadyRegistered -> {
                    _actionState.update {
                        it.copy(
                            isRegistering = false,
                            confirmTarget = null,
                            errorMessage = "すでに今月分は登録済みです"
                        )
                    }
                }
                RegisterRecurringMonthResult.TemplateInactive -> {
                    _actionState.update {
                        it.copy(
                            isRegistering = false,
                            confirmTarget = null,
                            errorMessage = "無効なテンプレートです"
                        )
                    }
                }
                RegisterRecurringMonthResult.TemplateNotFound -> {
                    _actionState.update {
                        it.copy(
                            isRegistering = false,
                            confirmTarget = null,
                            errorMessage = "テンプレートが見つかりません"
                        )
                    }
                }
                is RegisterRecurringMonthResult.InvalidType -> {
                    _actionState.update {
                        it.copy(
                            isRegistering = false,
                            confirmTarget = null,
                            errorMessage = "不明な種別です"
                        )
                    }
                }
            }
        }
    }

    fun setTemplateActive(templateId: Long, isActive: Boolean) {
        viewModelScope.launch {
            recurringEntryRepository.setTemplateActive(templateId, isActive)
            val message = if (isActive) "テンプレートを有効にしました" else "テンプレートを無効にしました"
            _actionState.update { it.copy(snackbarMessage = message) }
        }
    }

    fun consumeSnackbar() {
        _actionState.update { it.copy(snackbarMessage = null) }
    }

    fun consumeError() {
        _actionState.update { it.copy(errorMessage = null) }
    }

    private fun buildUiState(
        yearMonth: String,
        monthStartDay: Int,
        templates: List<com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity>,
        occurrences: List<com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity>,
        categories: List<CategoryEntity>,
        action: RecurringActionState
    ): RecurringEntryUiState {
        val index = CategoryIndex(categories)
        val partition = RecurringEntryListBuilder.partitionForMonth(templates, occurrences, yearMonth)

        val candidates = partition.candidates.mapNotNull { entry ->
            val type = RecurringEntryType.fromValue(entry.template.type) ?: return@mapNotNull null
            val scheduledDate = RecurringDateCalculator.resolveDateForPeriod(
                yearMonth,
                entry.template.dayOfMonth,
                monthStartDay
            )
            RecurringCandidateUi(
                templateId = entry.template.id,
                title = entry.template.title,
                type = type,
                amount = entry.template.amount,
                amountText = formatAmount(type, entry.template.amount),
                dayOfMonth = entry.template.dayOfMonth,
                scheduledDateMillis = scheduledDate,
                scheduledDateLabel = formatJapaneseDate(scheduledDate),
                monthDayLabel = formatMonthDay(scheduledDate)
            )
        }

        val registered = partition.registered.mapNotNull { entry ->
            val type = RecurringEntryType.fromValue(entry.template.type) ?: return@mapNotNull null
            RecurringRegisteredUi(
                templateId = entry.template.id,
                title = entry.template.title,
                type = type,
                amount = entry.template.amount,
                amountText = formatAmount(type, entry.template.amount)
            )
        }

        val templateItems = templates
            .sortedWith(compareBy({ !it.isActive }, { it.title }, { it.id }))
            .mapNotNull { template ->
                val type = RecurringEntryType.fromValue(template.type) ?: return@mapNotNull null
                RecurringTemplateListItemUi(
                    id = template.id,
                    title = template.title,
                    type = type,
                    amountText = formatAmount(type, template.amount),
                    dayOfMonth = template.dayOfMonth,
                    isActive = template.isActive,
                    categoryPath = template.categoryId?.let { index.pathLabel(it) } ?: "未設定"
                )
            }

        return RecurringEntryUiState(
            yearMonth = yearMonth,
            yearMonthLabel = formatYearMonthLabel(yearMonth),
            candidates = candidates,
            registered = registered,
            templates = templateItems,
            confirmTarget = action.confirmTarget,
            isRegistering = action.isRegistering,
            snackbarMessage = action.snackbarMessage,
            errorMessage = action.errorMessage
        )
    }

    private fun formatAmount(type: RecurringEntryType, amount: Int): String =
        when (type) {
            RecurringEntryType.EXPENSE -> CurrencyUtils.formatYen(amount)
            RecurringEntryType.INCOME -> "+${CurrencyUtils.formatYen(amount)}"
        }

    private fun formatMonthDay(millis: Long): String {
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        return "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
    }

    private fun formatJapaneseDate(millis: Long): String {
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        return "${cal.get(Calendar.YEAR)}年${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
    }

    private fun formatYearMonthLabel(yearMonth: String): String {
        val (year, month) = RecurringDateCalculator.parseYearMonth(yearMonth)
        return "${year}年${month}月"
    }

    private data class RecurringActionState(
        val confirmTarget: RecurringCandidateUi? = null,
        val isRegistering: Boolean = false,
        val snackbarMessage: String? = null,
        val errorMessage: String? = null
    )
}

class RecurringEntryViewModelFactory(
    private val recurringEntryRepository: RecurringEntryRepository,
    private val categoryRepository: CategoryRepository,
    private val preferences: AppPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RecurringEntryViewModel::class.java)) {
            return RecurringEntryViewModel(
                recurringEntryRepository,
                categoryRepository,
                preferences
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
