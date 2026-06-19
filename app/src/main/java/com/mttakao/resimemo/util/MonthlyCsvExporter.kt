package com.mttakao.resimemo.util

import android.content.Context
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.export.MonthlyAggregation
import java.io.File
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object MonthlyCsvExporter {
    private const val UTF8_BOM = "\uFEFF"
    private const val TYPE_EXPENSE = "支出"
    private const val TYPE_INCOME = "収入"
    private const val ITEMS_CSV_HEADER =
        "購入日,購入年月,種別,店舗名,商品名,金額,大項目,中項目,小項目,カテゴリ\n"

    internal data class ItemCsvCategoryColumns(
        val major: String,
        val middle: String,
        val minor: String,
        val fullPath: String
    )

    fun writeReceiptsCsv(
        context: Context,
        receipts: List<ReceiptExportRow>,
        monthKey: String
    ): File {
        val file = ExportFileHelper.createExportFile(context, "resimemo_receipts_$monthKey.csv")
        file.outputStream().use { output ->
            OutputStreamWriter(output, StandardCharsets.UTF_8).use { writer ->
                writer.write(UTF8_BOM)
                writer.write("購入日,店舗名,合計,税額,明細件数\n")
                MonthlyAggregation.sortReceipts(receipts, ascending = true).forEach { row ->
                    val purchaseDate = DateUtils.formatInputDate(
                        MonthlyAggregation.purchaseDateForExport(row.purchasedAt, row.createdAt)
                    )
                    val tax = row.taxAmount?.toString().orEmpty()
                    writer.write(
                        listOf(
                            csvField(purchaseDate),
                            csvField(row.storeName),
                            csvField(row.totalAmount.toString()),
                            csvField(tax),
                            csvField(row.itemCount.toString())
                        ).joinToString(",") + "\n"
                    )
                }
            }
        }
        return file
    }

    fun writeItemsCsv(
        context: Context,
        items: List<ReceiptItemExportRow>,
        monthKey: String,
        categories: List<CategoryEntity> = emptyList(),
        incomes: List<IncomeEntity> = emptyList()
    ): File {
        val index = CategoryIndex(categories)
        val file = ExportFileHelper.createExportFile(context, "resimemo_items_$monthKey.csv")
        file.outputStream().use { output ->
            OutputStreamWriter(output, StandardCharsets.UTF_8).use { writer ->
                writer.write(UTF8_BOM)
                writer.write(ITEMS_CSV_HEADER)
                val rows = buildList {
                    items.forEach { row ->
                        val purchaseMillis = MonthlyAggregation.purchaseDateForItemExport(row)
                        add(
                            ItemCsvSortRow(
                                sortMillis = purchaseMillis,
                                sortKey = row.storeName + row.itemName,
                                fields = expenseItemFields(row, purchaseMillis, index)
                            )
                        )
                    }
                    incomes.forEach { income ->
                        add(
                            ItemCsvSortRow(
                                sortMillis = income.receivedAt,
                                sortKey = income.title,
                                fields = incomeItemFields(income, index)
                            )
                        )
                    }
                }.sortedWith(compareBy({ it.sortMillis }, { it.sortKey }))
                rows.forEach { row ->
                    writer.write(row.fields.joinToString(",") { csvField(it) } + "\n")
                }
            }
        }
        return file
    }

    private data class ItemCsvSortRow(
        val sortMillis: Long,
        val sortKey: String,
        val fields: List<String>
    )

    private fun expenseItemFields(
        row: ReceiptItemExportRow,
        purchaseMillis: Long,
        index: CategoryIndex
    ): List<String> {
        val categoryColumns = categoryColumnsForItemExport(row.categoryId, index)
        return listOf(
            DateUtils.formatInputDate(purchaseMillis),
            DateUtils.formatMonthKey(purchaseMillis),
            TYPE_EXPENSE,
            row.storeName,
            row.itemName,
            row.amount.toString(),
            categoryColumns.major,
            categoryColumns.middle,
            categoryColumns.minor,
            categoryColumns.fullPath
        )
    }

    private fun incomeItemFields(
        income: IncomeEntity,
        index: CategoryIndex
    ): List<String> {
        val receivedMillis = income.receivedAt
        val categoryColumns = categoryColumnsForItemExport(income.categoryId, index)
        return listOf(
            DateUtils.formatInputDate(receivedMillis),
            DateUtils.formatMonthKey(receivedMillis),
            TYPE_INCOME,
            "",
            income.title,
            income.amount.toString(),
            categoryColumns.major,
            categoryColumns.middle,
            categoryColumns.minor,
            categoryColumns.fullPath
        )
    }

    internal fun categoryColumnsForItemExport(
        categoryId: Long?,
        index: CategoryIndex
    ): ItemCsvCategoryColumns {
        if (categoryId == null) {
            return unsetCategoryColumns()
        }
        val fullPath = index.pathLabel(categoryId)
        if (fullPath == "カテゴリ未設定") {
            return unsetCategoryColumns()
        }
        val parts = fullPath.split(" > ")
        return ItemCsvCategoryColumns(
            major = parts[0],
            middle = parts.getOrNull(1).orEmpty(),
            minor = parts.getOrNull(2).orEmpty(),
            fullPath = fullPath
        )
    }

    private fun unsetCategoryColumns(): ItemCsvCategoryColumns =
        ItemCsvCategoryColumns(
            major = CategoryIndex.UNCategorizedMajor,
            middle = "",
            minor = "",
            fullPath = CategoryIndex.UNCategorizedMajor
        )

    internal fun csvField(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
