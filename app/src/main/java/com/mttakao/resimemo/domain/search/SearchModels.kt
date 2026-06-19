package com.mttakao.resimemo.domain.search

enum class SearchTarget {
    ALL,
    EXPENSE,
    INCOME
}

enum class SearchPeriodPreset {
    THIS_MONTH,
    LAST_MONTH,
    ALL,
    CUSTOM
}

data class SearchQuery(
    val keyword: String = "",
    val target: SearchTarget = SearchTarget.ALL,
    val periodPreset: SearchPeriodPreset = SearchPeriodPreset.ALL,
    val customStartMillis: Long? = null,
    val customEndExclusiveMillis: Long? = null,
    val categoryId: Long? = null,
    val limit: Int = MAX_RESULTS
) {
    companion object {
        const val MAX_RESULTS = 100
        const val RECENT_EMPTY_LIMIT = 20
    }
}

enum class SearchResultType {
    EXPENSE_ITEM,
    INCOME
}

data class SearchResultItem(
    val id: Long,
    val type: SearchResultType,
    val dateMillis: Long,
    val title: String,
    val subtitle: String,
    val amount: Int,
    val categoryPath: String,
    val receiptId: Long? = null,
    val incomeId: Long? = null
)
