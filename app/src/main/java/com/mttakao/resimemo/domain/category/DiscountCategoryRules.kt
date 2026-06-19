package com.mttakao.resimemo.domain.category

object DiscountCategoryRules {

    const val MAJOR = "調整"
    const val MIDDLE = "値引・割引"
    const val MINOR = "値引・割引"
    const val MINOR_TICKET = "チケット利用"

    private val keywords = listOf(
        "部門割引",
        "値引",
        "割引",
        "クーポン",
        "チケット値引",
        "チケット値直引",
        "チケット利用",
        "ポイント利用",
        "調整",
        "店舗割引",
        "まとめ値引",
        "無料券",
        "優待券",
        "商品券"
    )

    private val ticketKeywords = listOf(
        "チケット値引",
        "チケット値直引",
        "チケット利用",
        "無料券",
        "優待券",
        "商品券"
    )

    fun isDiscountLineName(name: String): Boolean {
        val normalized = name.trim()
        if (normalized.isBlank()) return false
        return keywords.any { keyword -> normalized.contains(keyword) }
    }

    fun isTicketDiscountLineName(name: String): Boolean {
        val normalized = name.trim()
        if (normalized.isBlank()) return false
        return ticketKeywords.any { keyword -> normalized.contains(keyword) }
    }

    fun matchesDiscountLine(name: String, amount: Int?): Boolean =
        amount != null && amount < 0 && isDiscountLineName(name)

    fun categoryId(index: CategoryIndex): Long? =
        index.idOf(MAJOR, MIDDLE, MINOR)

    fun ticketCategoryId(index: CategoryIndex): Long? =
        index.idOf(MAJOR, MIDDLE, MINOR_TICKET) ?: categoryId(index)

    fun resolveCategoryId(index: CategoryIndex, name: String, amount: Int?): Long? {
        if (!matchesDiscountLine(name, amount)) return null
        return if (isTicketDiscountLineName(name)) {
            ticketCategoryId(index)
        } else {
            categoryId(index)
        }
    }
}
