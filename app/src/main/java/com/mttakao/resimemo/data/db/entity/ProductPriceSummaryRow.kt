package com.mttakao.resimemo.data.db.entity

data class ProductPriceSummaryRow(
    val productId: Long?,
    val productName: String,
    val minPrice: Int?,
    val maxPrice: Int?,
    val avgPrice: Double?,
    val lastPrice: Int?,
    val lastPurchasedAt: Long?
)
