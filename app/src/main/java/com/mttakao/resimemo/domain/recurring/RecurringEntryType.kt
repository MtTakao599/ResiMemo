package com.mttakao.resimemo.domain.recurring

enum class RecurringEntryType(val value: String) {
    EXPENSE("expense"),
    INCOME("income");

    companion object {
        fun fromValue(value: String): RecurringEntryType? =
            entries.firstOrNull { it.value == value }
    }
}
