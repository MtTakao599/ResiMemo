package com.mttakao.resimemo.util

import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.export.MonthlyAggregation

object MajorCategoryColors {
    private val colorMap: Map<String, Int> = mapOf(
        "食費" to 0xFF4CAF50.toInt(),
        "外食" to 0xFFFF9800.toInt(),
        "日用品" to 0xFF2196F3.toInt(),
        "調整" to 0xFF78909C.toInt(),
        "交通" to 0xFF9C27B0.toInt(),
        "車関連" to 0xFF6D4C41.toInt(),
        "医療" to 0xFFF44336.toInt(),
        "通信" to 0xFF3F51B5.toInt(),
        "住居" to 0xFF795548.toInt(),
        "水道光熱" to 0xFF00BCD4.toInt(),
        "娯楽" to 0xFFFFC107.toInt(),
        "衣服" to 0xFFE91E63.toInt(),
        "交際" to 0xFF8BC34A.toInt(),
        "税金・保険" to 0xFF607D8B.toInt(),
        "借入返済" to 0xFF455A64.toInt(),
        "その他" to 0xFF78909C.toInt(),
        CategoryIndex.UNCategorizedMajor to 0xFF9E9E9E.toInt(),
        MonthlyAggregation.TAX_ADJUSTMENT_CATEGORY to 0xFFB0BEC5.toInt()
    )

    fun colorFor(categoryName: String): Int =
        colorMap[categoryName] ?: 0xFF78909C.toInt()
}
