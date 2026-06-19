package com.mttakao.resimemo.domain.export

data class MajorCategorySummary(
    val categoryName: String,
    val amount: Int,
    val percentage: Float,
    /** 円グラフのスライスに含めるか（マイナス調整は別枠表示） */
    val includeInPieChart: Boolean = amount > 0
)
