package com.mttakao.resimemo.ui.screens.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.ProductPriceSummaryRow
import com.mttakao.resimemo.data.repository.ProductRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ProductPriceViewModel(repository: ProductRepository) : ViewModel() {
    val products: StateFlow<List<ProductPriceSummaryRow>> =
        repository.observeProductSummaries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

class ProductPriceViewModelFactory(
    private val repository: ProductRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ProductPriceViewModel(repository) as T
    }
}
