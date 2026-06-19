package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity

/** アプリ全体で共通のカテゴリ表示順（大項目 → 中項目 → 小項目） */
object CategoryDisplayOrder {

    /** UI 表示用の大項目順（DB seed 順とは別） */
    val standardMajorOrder: List<String> = listOf(
        "食費",
        "外食",
        "日用品",
        "交通",
        "車関連",
        "医療",
        "通信",
        "住居",
        "水道光熱",
        "娯楽",
        "衣服",
        "交際",
        "美容・理容",
        "教育・学習",
        "ペット",
        "行政・手続き",
        "金融・手数料",
        "税金・保険",
        "借入返済",
        "調整",
        "収入",
        "その他",
    )

    fun majorRank(name: String): Int {
        val index = standardMajorOrder.indexOf(name)
        return if (index >= 0) index else standardMajorOrder.size + name.hashCode()
    }

    fun compareMajors(a: CategoryEntity, b: CategoryEntity): Int {
        val rankDiff = majorRank(a.name).compareTo(majorRank(b.name))
        if (rankDiff != 0) return rankDiff
        val sortDiff = a.sortOrder.compareTo(b.sortOrder)
        if (sortDiff != 0) return sortDiff
        return a.id.compareTo(b.id)
    }

    fun compareChildren(a: CategoryEntity, b: CategoryEntity): Int {
        val sortDiff = a.sortOrder.compareTo(b.sortOrder)
        if (sortDiff != 0) return sortDiff
        return a.id.compareTo(b.id)
    }

    fun sortMajors(
        categories: List<CategoryEntity>,
        includeIncome: Boolean = true
    ): List<CategoryEntity> =
        categories
            .filter { it.parentId == null }
            .filter { includeIncome || it.name != IncomeCategoryRules.MAJOR }
            .sortedWith(::compareMajors)

    fun sortChildren(categories: List<CategoryEntity>): List<CategoryEntity> =
        categories.sortedWith(::compareChildren)
}
