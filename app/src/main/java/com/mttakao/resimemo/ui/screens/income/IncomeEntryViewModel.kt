package com.mttakao.resimemo.ui.screens.income

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.IncomeRepository
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.IncomeCategoryRules
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IncomeEntryUiState(
    val dateText: String = DateUtils.formatInputDate(System.currentTimeMillis()),
    val title: String = "",
    val amountText: String = "",
    val selectedCategoryId: Long? = null,
    val memo: String = "",
    val categories: List<CategoryEntity> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    val errorMessage: String? = null,
    val loadErrorMessage: String? = null,
    val editIncomeId: Long? = null
) {
    val isEditMode: Boolean get() = editIncomeId != null
}

class IncomeEntryViewModel(
    private val incomeRepository: IncomeRepository,
    categoryRepository: CategoryRepository,
    private val editIncomeId: Long? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        if (editIncomeId != null) {
            IncomeEntryUiState(isLoading = true, editIncomeId = editIncomeId)
        } else {
            IncomeEntryUiState()
        }
    )
    val uiState: StateFlow<IncomeEntryUiState> = _uiState.asStateFlow()

    private val allCategories = categoryRepository.observeActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            allCategories.collect { list ->
                val incomeCategories = CategoryIndex(list).categoriesForIncomePicker(list)
                val index = CategoryIndex(list)
                val defaultCategoryId = if (editIncomeId != null) {
                    index.resolveCategoryIdFromPath(IncomeCategoryRules.OTHER_INCOME_PATH)
                } else {
                    index.resolveCategoryIdFromPath(IncomeCategoryRules.SALARY_PATH)
                }
                _uiState.update { current ->
                    current.copy(
                        categories = incomeCategories,
                        selectedCategoryId = current.selectedCategoryId
                            ?: defaultCategoryId
                            ?: incomeCategories.firstOrNull { it.parentId != null }?.id
                    )
                }
            }
        }

        editIncomeId?.let { incomeId ->
            viewModelScope.launch {
                val income = incomeRepository.getIncomeById(incomeId)
                if (income == null) {
                    _uiState.update {
                        it.copy(isLoading = false, loadErrorMessage = "収入が見つかりません")
                    }
                    return@launch
                }
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        dateText = DateUtils.formatInputDate(income.receivedAt),
                        title = income.title,
                        amountText = income.amount.toString(),
                        selectedCategoryId = income.categoryId ?: current.selectedCategoryId,
                        memo = income.memo
                    )
                }
            }
        }
    }

    fun updateDate(text: String) = _uiState.update { it.copy(dateText = text, errorMessage = null) }
    fun updateTitle(text: String) = _uiState.update { it.copy(title = text, errorMessage = null) }
    fun updateAmount(text: String) = _uiState.update { it.copy(amountText = text, errorMessage = null) }
    fun updateCategory(id: Long?) = _uiState.update { it.copy(selectedCategoryId = id, errorMessage = null) }
    fun updateMemo(text: String) = _uiState.update { it.copy(memo = text) }

    fun requestDeleteConfirm() = _uiState.update { it.copy(showDeleteConfirm = true) }
    fun dismissDeleteConfirm() = _uiState.update { it.copy(showDeleteConfirm = false) }

    fun save(onSuccess: () -> Unit) {
        val state = _uiState.value
        val amount = CurrencyUtils.parseYen(state.amountText)
        val date = DateUtils.parseInputDate(state.dateText)
        when {
            date == null -> {
                _uiState.update { it.copy(errorMessage = "日付の形式が正しくありません") }
                return
            }
            amount == null || amount < 1 -> {
                _uiState.update { it.copy(errorMessage = "金額は1円以上で入力してください") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val success = if (editIncomeId != null) {
                    incomeRepository.updateIncome(
                        id = editIncomeId,
                        title = state.title,
                        amount = amount,
                        receivedAt = date,
                        categoryId = state.selectedCategoryId,
                        memo = state.memo
                    )
                } else {
                    incomeRepository.saveIncome(
                        title = state.title,
                        amount = amount,
                        receivedAt = date,
                        categoryId = state.selectedCategoryId,
                        memo = state.memo
                    )
                    true
                }
                if (!success) {
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = "保存に失敗しました")
                    }
                    return@launch
                }
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = "保存に失敗しました: ${e.message}")
                }
            }
        }
    }

    fun delete(onSuccess: () -> Unit) {
        val incomeId = editIncomeId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, showDeleteConfirm = false, errorMessage = null) }
            try {
                val deleted = incomeRepository.deleteIncome(incomeId)
                if (deleted) {
                    _uiState.update { it.copy(isDeleting = false) }
                    onSuccess()
                } else {
                    _uiState.update {
                        it.copy(isDeleting = false, errorMessage = "削除に失敗しました")
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isDeleting = false, errorMessage = "削除に失敗しました: ${e.message}")
                }
            }
        }
    }
}

class IncomeEntryViewModelFactory(
    private val incomeRepository: IncomeRepository,
    private val categoryRepository: CategoryRepository,
    private val editIncomeId: Long? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return IncomeEntryViewModel(incomeRepository, categoryRepository, editIncomeId) as T
    }
}
