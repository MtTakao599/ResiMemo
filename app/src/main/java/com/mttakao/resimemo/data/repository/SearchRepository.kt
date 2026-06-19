package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.SearchDao
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.SearchExpenseItemRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.search.SearchMatcher
import com.mttakao.resimemo.domain.search.SearchPeriodResolver
import com.mttakao.resimemo.domain.search.SearchQuery
import com.mttakao.resimemo.domain.search.SearchResultItem
import com.mttakao.resimemo.domain.search.SearchResultType
import com.mttakao.resimemo.domain.search.SearchTarget

class SearchRepository(
    private val searchDao: SearchDao
) {
    suspend fun search(
        query: SearchQuery,
        categories: List<CategoryEntity>,
        monthStartDay: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SearchResultItem> {
        val index = CategoryIndex(categories)
        val keyword = query.keyword.trim()
        val categoryFilterIds = query.categoryId?.let(index::subtreeCategoryIds)

        val expenseRows: List<SearchExpenseItemRow>
        val incomeRows: List<IncomeEntity>

        if (keyword.isEmpty()) {
            val dateRange = SearchPeriodResolver.resolve(
                preset = query.periodPreset,
                monthStartDay = monthStartDay,
                customStartMillis = query.customStartMillis,
                customEndExclusiveMillis = query.customEndExclusiveMillis,
                nowMillis = nowMillis
            )
            val recentLimit = SearchQuery.RECENT_EMPTY_LIMIT
            if (dateRange == null) {
                expenseRows = when (query.target) {
                    SearchTarget.INCOME -> emptyList()
                    else -> searchDao.listRecentExpenseItems(recentLimit)
                }
                incomeRows = when (query.target) {
                    SearchTarget.EXPENSE -> emptyList()
                    else -> searchDao.listRecentIncomes(recentLimit)
                }
            } else {
                expenseRows = when (query.target) {
                    SearchTarget.INCOME -> emptyList()
                    else -> searchDao.listExpenseItemsInRange(
                        dateRange.startMillis,
                        dateRange.endExclusiveMillis,
                        recentLimit
                    )
                }
                incomeRows = when (query.target) {
                    SearchTarget.EXPENSE -> emptyList()
                    else -> searchDao.listIncomesInRange(
                        dateRange.startMillis,
                        dateRange.endExclusiveMillis,
                        recentLimit
                    )
                }
            }
            return mergeAndSort(
                expenseRows = expenseRows,
                incomeRows = incomeRows,
                index = index,
                keyword = "",
                categoryFilterIds = categoryFilterIds,
                limit = recentLimit
            )
        }

        val dateRange = SearchPeriodResolver.resolve(
            preset = query.periodPreset,
            monthStartDay = monthStartDay,
            customStartMillis = query.customStartMillis,
            customEndExclusiveMillis = query.customEndExclusiveMillis,
            nowMillis = nowMillis
        )
        val start = dateRange?.startMillis ?: 0L
        val end = dateRange?.endExclusiveMillis ?: Long.MAX_VALUE
        val pattern = SearchMatcher.likePattern(keyword)
        val fetchLimit = query.limit

        expenseRows = when (query.target) {
            SearchTarget.INCOME -> emptyList()
            else -> {
                val sqlRows = searchDao.searchExpenseItems(start, end, pattern, fetchLimit)
                if (sqlRows.isNotEmpty()) {
                    sqlRows
                } else {
                    searchDao.listExpenseItemsInRange(start, end, fetchLimit)
                }
            }
        }
        incomeRows = when (query.target) {
            SearchTarget.EXPENSE -> emptyList()
            else -> {
                val sqlRows = searchDao.searchIncomes(start, end, pattern, fetchLimit)
                if (sqlRows.isNotEmpty()) {
                    sqlRows
                } else {
                    searchDao.listIncomesInRange(start, end, fetchLimit)
                }
            }
        }

        return mergeAndSort(
            expenseRows = expenseRows,
            incomeRows = incomeRows,
            index = index,
            keyword = keyword,
            categoryFilterIds = categoryFilterIds,
            limit = query.limit
        )
    }

    private fun mergeAndSort(
        expenseRows: List<SearchExpenseItemRow>,
        incomeRows: List<IncomeEntity>,
        index: CategoryIndex,
        keyword: String,
        categoryFilterIds: Set<Long>?,
        limit: Int
    ): List<SearchResultItem> {
        val expenseItems = expenseRows.mapNotNull { row ->
            val categoryPath = index.pathLabel(row.categoryId)
            if (!matchesCategoryFilter(row.categoryId, categoryFilterIds)) return@mapNotNull null
            if (keyword.isNotEmpty() && !SearchMatcher.matchesKeyword(
                    keyword,
                    listOf(
                        row.storeName,
                        row.itemName,
                        row.itemNote.orEmpty(),
                        row.receiptNote.orEmpty(),
                        row.amount.toString()
                    ),
                    categoryPath
                )
            ) {
                return@mapNotNull null
            }
            SearchResultItem(
                id = row.itemId,
                type = SearchResultType.EXPENSE_ITEM,
                dateMillis = row.dateMillis,
                title = row.itemName,
                subtitle = row.storeName,
                amount = row.amount,
                categoryPath = categoryPath,
                receiptId = row.receiptId
            )
        }

        val incomeItems = incomeRows.mapNotNull { income ->
            val categoryPath = index.pathLabel(income.categoryId)
            if (!matchesCategoryFilter(income.categoryId, categoryFilterIds)) return@mapNotNull null
            if (keyword.isNotEmpty() && !SearchMatcher.matchesKeyword(
                    keyword,
                    listOf(income.title, income.memo, income.amount.toString()),
                    categoryPath
                )
            ) {
                return@mapNotNull null
            }
            SearchResultItem(
                id = income.id,
                type = SearchResultType.INCOME,
                dateMillis = income.receivedAt,
                title = income.title,
                subtitle = income.memo,
                amount = income.amount,
                categoryPath = categoryPath,
                incomeId = income.id
            )
        }

        return (expenseItems + incomeItems)
            .sortedWith(compareByDescending<SearchResultItem> { it.dateMillis }.thenByDescending { it.id })
            .take(limit)
    }

    private fun matchesCategoryFilter(categoryId: Long?, allowedIds: Set<Long>?): Boolean {
        if (allowedIds == null) return true
        if (categoryId == null) return false
        return categoryId in allowedIds
    }
}
