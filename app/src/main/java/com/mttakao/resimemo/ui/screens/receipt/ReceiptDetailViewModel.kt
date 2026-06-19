package com.mttakao.resimemo.ui.screens.receipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceiptDetailLineItem(
    val itemId: Long,
    val name: String,
    val amount: Int,
    val categoryLabel: String
)

data class ReceiptDetailUiState(
    val isLoading: Boolean = true,
    val storeName: String = "",
    val dateText: String = "",
    val totalAmount: Int = 0,
    val taxAmount: Int? = null,
    val note: String = "",
    val lineItems: List<ReceiptDetailLineItem> = emptyList(),
    val errorMessage: String? = null,
    val isDeleting: Boolean = false
)

class ReceiptDetailViewModel(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository,
    private val receiptId: Long
) : ViewModel() {
    private val _uiState = MutableStateFlow(ReceiptDetailUiState())
    val uiState: StateFlow<ReceiptDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            loadReceipt()
        }
    }

    private suspend fun loadReceipt() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val categories = categoryRepository.getAllActiveCategories()
            receiptRepository.backfillMissingCategoriesForReceipt(receiptId, categories)
            val index = CategoryIndex(categories)
            val data = receiptRepository.getReceiptWithItems(receiptId)
            if (data == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "レシートが見つかりません"
                    )
                }
                return
            }
            val receipt = data.receipt
            _uiState.update {
                it.copy(
                    isLoading = false,
                    storeName = receipt.storeName,
                    dateText = DateUtils.formatPurchaseDate(receipt.purchasedAt),
                    totalAmount = receipt.totalAmount,
                    taxAmount = receipt.taxAmount,
                    note = receipt.note,
                    lineItems = data.items.map { item ->
                        ReceiptDetailLineItem(
                            itemId = item.id,
                            name = item.nameRaw,
                            amount = item.amount,
                            categoryLabel = index.pathLabel(item.categoryId)
                        )
                    }
                )
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "読み込みに失敗しました: ${e.message}"
                )
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { loadReceipt() }
    }

    fun deleteReceipt(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            try {
                receiptRepository.deleteReceipt(receiptId)
                _uiState.update { it.copy(isDeleting = false) }
                onSuccess()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        errorMessage = "削除に失敗しました: ${e.message}"
                    )
                }
            }
        }
    }
}

class ReceiptDetailViewModelFactory(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository,
    private val receiptId: Long
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ReceiptDetailViewModel(receiptRepository, categoryRepository, receiptId) as T
    }
}
