package com.mttakao.resimemo.ui.screens.manual

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ManualEntryUiState(
    val dateText: String = DateUtils.formatInputDate(System.currentTimeMillis()),
    val storeName: String = "",
    val selectedCategoryId: Long? = null,
    val amountText: String = "",
    val note: String = "",
    val categories: List<CategoryEntity> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saved: Boolean = false
)

class ManualEntryViewModel(
    private val receiptRepository: ReceiptRepository,
    categoryRepository: CategoryRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(ManualEntryUiState())
    val uiState: StateFlow<ManualEntryUiState> = _uiState.asStateFlow()

    val categories = categoryRepository.observeActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            categories.collect { list ->
                val expenseCategories = CategoryIndex(list).categoriesForExpensePicker(list)
                _uiState.update { it.copy(categories = expenseCategories) }
            }
        }
    }

    fun updateDate(text: String) = _uiState.update { it.copy(dateText = text, errorMessage = null) }
    fun updateStoreName(text: String) = _uiState.update { it.copy(storeName = text, errorMessage = null) }
    fun updateCategory(id: Long?) = _uiState.update { it.copy(selectedCategoryId = id, errorMessage = null) }
    fun updateAmount(text: String) = _uiState.update { it.copy(amountText = text, errorMessage = null) }
    fun updateNote(text: String) = _uiState.update { it.copy(note = text) }

    fun save(onSuccess: () -> Unit) {
        val state = _uiState.value
        val amount = CurrencyUtils.parseYen(state.amountText)
        val date = DateUtils.parseInputDate(state.dateText)
        when {
            amount == null || amount <= 0 -> {
                _uiState.update { it.copy(errorMessage = "金額を入力してください") }
                return
            }
            date == null -> {
                _uiState.update { it.copy(errorMessage = "日付を yyyy-MM-dd 形式で入力してください") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                receiptRepository.saveManualEntry(
                    storeName = state.storeName,
                    purchasedAt = date,
                    totalAmount = amount,
                    categoryId = state.selectedCategoryId,
                    note = state.note
                )
                _uiState.update { it.copy(isSaving = false, saved = true) }
                onSuccess()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = "保存に失敗しました: ${e.message}")
                }
            }
        }
    }
}

class ManualEntryViewModelFactory(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ManualEntryViewModel(receiptRepository, categoryRepository) as T
    }
}
