package com.mttakao.resimemo.ui.screens.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.RecurringEntryRepository
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.recurring.RecurringEntryType
import com.mttakao.resimemo.util.CurrencyUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecurringTemplateEditUiState(
    val isEditMode: Boolean = false,
    val templateId: Long? = null,
    val type: RecurringEntryType = RecurringEntryType.EXPENSE,
    val title: String = "",
    val amountText: String = "",
    val selectedCategoryId: Long? = null,
    val dayOfMonthText: String = "25",
    val memo: String = "",
    val isActive: Boolean = true,
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val incomeCategories: List<CategoryEntity> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val pickerCategories: List<CategoryEntity>
        get() = when (type) {
            RecurringEntryType.EXPENSE -> expenseCategories
            RecurringEntryType.INCOME -> incomeCategories
        }
}

class RecurringTemplateEditViewModel(
    private val recurringEntryRepository: RecurringEntryRepository,
    categoryRepository: CategoryRepository,
    private val templateId: Long?
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecurringTemplateEditUiState(isEditMode = templateId != null))
    val uiState: StateFlow<RecurringTemplateEditUiState> = _uiState.asStateFlow()

    private val allCategories = categoryRepository.observeActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            allCategories.collect { list ->
                val index = CategoryIndex(list)
                val expenseCategories = index.categoriesForExpensePicker(list)
                val incomeCategories = index.categoriesForIncomePicker(list)
                _uiState.update { current ->
                    val defaultCategory = when (current.type) {
                        RecurringEntryType.EXPENSE -> expenseCategories.firstOrNull()?.id
                        RecurringEntryType.INCOME -> incomeCategories.firstOrNull { it.parentId != null }?.id
                    }
                    current.copy(
                        expenseCategories = expenseCategories,
                        incomeCategories = incomeCategories,
                        selectedCategoryId = current.selectedCategoryId ?: defaultCategory
                    )
                }
            }
        }

        if (templateId != null) {
            viewModelScope.launch {
                val template = recurringEntryRepository.getTemplateById(templateId) ?: return@launch
                val type = RecurringEntryType.fromValue(template.type) ?: RecurringEntryType.EXPENSE
                _uiState.update {
                    it.copy(
                        templateId = template.id,
                        type = type,
                        title = template.title,
                        amountText = template.amount.toString(),
                        selectedCategoryId = template.categoryId,
                        dayOfMonthText = template.dayOfMonth.toString(),
                        memo = template.memo,
                        isActive = template.isActive
                    )
                }
            }
        }
    }

    fun updateType(type: RecurringEntryType) {
        _uiState.update { current ->
            val categories = when (type) {
                RecurringEntryType.EXPENSE -> current.expenseCategories
                RecurringEntryType.INCOME -> current.incomeCategories
            }
            current.copy(
                type = type,
                selectedCategoryId = categories.firstOrNull()?.id,
                errorMessage = null
            )
        }
    }

    fun updateTitle(text: String) = _uiState.update { it.copy(title = text, errorMessage = null) }
    fun updateAmount(text: String) = _uiState.update { it.copy(amountText = text, errorMessage = null) }
    fun updateCategory(id: Long?) = _uiState.update { it.copy(selectedCategoryId = id, errorMessage = null) }
    fun updateDayOfMonth(text: String) = _uiState.update { it.copy(dayOfMonthText = text, errorMessage = null) }
    fun updateMemo(text: String) = _uiState.update { it.copy(memo = text) }
    fun updateActive(active: Boolean) = _uiState.update { it.copy(isActive = active) }

    fun save(onSuccess: () -> Unit) {
        val state = _uiState.value
        val title = state.title.trim()
        if (title.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "名称を入力してください") }
            return
        }
        val amount = CurrencyUtils.parseYen(state.amountText)
        if (amount == null || amount < 1) {
            _uiState.update { it.copy(errorMessage = "金額は1円以上で入力してください") }
            return
        }
        val dayOfMonth = state.dayOfMonthText.trim().toIntOrNull()
        if (dayOfMonth == null || dayOfMonth !in 1..31) {
            _uiState.update { it.copy(errorMessage = "毎月の日付は1〜31で入力してください") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                if (state.isEditMode && state.templateId != null) {
                    val updated = recurringEntryRepository.updateTemplate(
                        id = state.templateId,
                        title = title,
                        amount = amount,
                        categoryId = state.selectedCategoryId,
                        dayOfMonth = dayOfMonth,
                        memo = state.memo,
                        isActive = state.isActive
                    )
                    if (!updated) {
                        _uiState.update { it.copy(isSaving = false, errorMessage = "テンプレートが見つかりません") }
                        return@launch
                    }
                } else {
                    recurringEntryRepository.saveTemplate(
                        type = state.type,
                        title = title,
                        amount = amount,
                        categoryId = state.selectedCategoryId,
                        dayOfMonth = dayOfMonth,
                        memo = state.memo,
                        isActive = state.isActive
                    )
                }
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = e.message ?: "保存に失敗しました")
                }
            }
        }
    }
}

class RecurringTemplateEditViewModelFactory(
    private val recurringEntryRepository: RecurringEntryRepository,
    private val categoryRepository: CategoryRepository,
    private val templateId: Long?
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RecurringTemplateEditViewModel::class.java)) {
            return RecurringTemplateEditViewModel(
                recurringEntryRepository,
                categoryRepository,
                templateId
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
