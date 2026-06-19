package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.calendar.MonthlyPeriod

const val EXCEL_TYPE_EXPENSE = "支出"
const val EXCEL_TYPE_INCOME = "収入"
const val EXCEL_TYPE_ADJUSTMENT = "値引・調整"

data class ExcelDetailRow(
    val dateMillis: Long,
    val yearMonth: String,
    val type: String,
    val storeName: String,
    val productName: String,
    val amount: Int,
    val major: String,
    val middle: String,
    val minor: String,
    val categoryPath: String,
    val memo: String,
    val receiptId: Long,
    val itemId: Long
)

data class ExcelBalanceRow(
    val label: String,
    val amount: Int?
)

data class ExcelCategorySummaryRow(
    val major: String,
    val middle: String,
    val minor: String,
    val categoryPath: String,
    val count: Int,
    val amount: Int,
    val sortMajorRank: Int,
    val sortMiddleOrder: Int,
    val sortMinorOrder: Int
)

data class ExcelStoreSummaryRow(
    val storeName: String,
    val count: Int,
    val amount: Int
)

data class ExcelProductSummaryRow(
    val productName: String,
    val count: Int,
    val totalAmount: Int,
    val averageAmount: Int,
    val mainCategory: String
)

data class ExcelIncomeRow(
    val dateMillis: Long,
    val title: String,
    val amount: Int,
    val major: String,
    val middle: String,
    val minor: String,
    val categoryPath: String,
    val memo: String,
    val incomeId: Long
)

data class ExcelAdjustmentRow(
    val dateMillis: Long,
    val storeName: String,
    val content: String,
    val amount: Int,
    val categoryPath: String,
    val receiptId: Long,
    val itemId: Long
)

data class MonthlyExcelExportData(
    val period: MonthlyPeriod,
    val detailRows: List<ExcelDetailRow>,
    val balanceRows: List<ExcelBalanceRow>,
    val categoryRows: List<ExcelCategorySummaryRow>,
    val storeRows: List<ExcelStoreSummaryRow>,
    val productRows: List<ExcelProductSummaryRow>,
    val incomeRows: List<ExcelIncomeRow>,
    val adjustmentRows: List<ExcelAdjustmentRow>
)
