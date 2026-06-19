package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.ProductDao
import com.mttakao.resimemo.data.db.entity.ProductPriceSummaryRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ProductRepository(private val productDao: ProductDao) {
    fun observeProductSummaries(): Flow<List<ProductPriceSummaryRow>> =
        combine(
            productDao.observeProductPriceSummaries(),
            productDao.observeUnlinkedProductSummaries()
        ) { linked, unlinked ->
            (linked + unlinked)
                .filter { it.productName.isNotBlank() }
                .distinctBy { it.productName }
                .sortedBy { it.productName }
        }
}
