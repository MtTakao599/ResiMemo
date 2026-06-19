package com.mttakao.resimemo.util

import android.content.Context
import com.mttakao.resimemo.domain.export.MonthlyExcelExportData
import org.dhatim.fastexcel.Workbook
import org.dhatim.fastexcel.Worksheet
import java.io.File

object MonthlyExcelExporter {

    const val SHEET_INTRO = "はじめに"
    const val SHEET_DETAILS = "明細データ"
    const val SHEET_BALANCE = "月別収支"
    const val SHEET_CATEGORY = "カテゴリ別集計"
    const val SHEET_STORE = "店舗別集計"
    const val SHEET_PRODUCT = "商品別集計"
    const val SHEET_INCOME = "収入一覧"
    const val SHEET_ADJUSTMENT = "値引・調整"

    fun writeMonthlyWorkbook(
        context: Context,
        data: MonthlyExcelExportData,
        fileNameSuffix: String
    ): File {
        val file = ExportFileHelper.createExportFile(context, "resimemo_excel_$fileNameSuffix.xlsx")
        file.outputStream().use { output ->
            Workbook(output, "ResiMemo", "09.0001").use { workbook ->
                writeIntroSheet(workbook, data)
                writeDetailSheet(workbook, data)
                writeBalanceSheet(workbook, data)
                writeCategorySheet(workbook, data)
                writeStoreSheet(workbook, data)
                writeProductSheet(workbook, data)
                writeIncomeSheet(workbook, data)
                writeAdjustmentSheet(workbook, data)
            }
        }
        return file
    }

    private fun writeIntroSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_INTRO)
        val period = data.period
        val lines = listOf(
            "レシメモ Excel出力",
            "",
            "対象期間:",
            period.periodRangeLabel,
            "",
            "このファイルには、レシメモに保存された家計簿データと集計結果が含まれます。",
            "",
            "Excel出力は集計・確認用です。データ移行にはバックアップ・復元を使用してください。",
            "",
            "シート説明:",
            "・明細データ: Excelで自由に集計するための元データ",
            "・月別収支: 収入、支出、収支の概要",
            "・カテゴリ別集計: 大項目、中項目、小項目ごとの支出集計",
            "・店舗別集計: 店舗ごとの支出集計",
            "・商品別集計: 商品名ごとの支出集計",
            "・収入一覧: 収入データ",
            "・値引・調整: 値引、割引、チケット利用などの調整明細"
        )
        lines.forEachIndexed { index, line ->
            ws.value(index, 0, line)
        }
        ws.width(0, 72.0)
    }

    private fun writeDetailSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_DETAILS)
        val headers = listOf(
            "日付", "年月", "種別", "店舗名", "商品名", "金額",
            "大項目", "中項目", "小項目", "カテゴリ", "メモ", "レシートID", "明細ID"
        )
        writeHeaderRow(ws, headers)
        data.detailRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, DateUtils.formatInputDate(row.dateMillis))
            ws.value(r, 1, row.yearMonth)
            ws.value(r, 2, row.type)
            ws.value(r, 3, row.storeName)
            ws.value(r, 4, row.productName)
            ws.value(r, 5, row.amount.toDouble())
            ws.value(r, 6, row.major)
            ws.value(r, 7, row.middle)
            ws.value(r, 8, row.minor)
            ws.value(r, 9, row.categoryPath)
            ws.value(r, 10, row.memo)
            if (row.receiptId > 0) ws.value(r, 11, row.receiptId.toDouble())
            if (row.itemId > 0) ws.value(r, 12, row.itemId.toDouble())
        }
        setColumnWidths(ws, listOf(12.0, 10.0, 12.0, 20.0, 24.0, 10.0, 14.0, 14.0, 14.0, 28.0, 24.0, 12.0, 12.0))
    }

    private fun writeBalanceSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_BALANCE)
        writeHeaderRow(ws, listOf("項目", "金額"))
        data.balanceRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, row.label)
            row.amount?.let { ws.value(r, 1, it.toDouble()) }
        }
        setColumnWidths(ws, listOf(18.0, 14.0))
    }

    private fun writeCategorySheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_CATEGORY)
        val headers = listOf("大項目", "中項目", "小項目", "カテゴリ", "件数", "金額")
        writeHeaderRow(ws, headers)
        data.categoryRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, row.major)
            ws.value(r, 1, row.middle)
            ws.value(r, 2, row.minor)
            ws.value(r, 3, row.categoryPath)
            ws.value(r, 4, row.count.toDouble())
            ws.value(r, 5, row.amount.toDouble())
        }
        setColumnWidths(ws, listOf(14.0, 14.0, 14.0, 28.0, 8.0, 12.0))
    }

    private fun writeStoreSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_STORE)
        writeHeaderRow(ws, listOf("店舗名", "件数", "金額"))
        data.storeRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, row.storeName)
            ws.value(r, 1, row.count.toDouble())
            ws.value(r, 2, row.amount.toDouble())
        }
        setColumnWidths(ws, listOf(28.0, 8.0, 12.0))
    }

    private fun writeProductSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_PRODUCT)
        val headers = listOf("商品名", "件数", "合計金額", "平均金額", "主なカテゴリ")
        writeHeaderRow(ws, headers)
        data.productRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, row.productName)
            ws.value(r, 1, row.count.toDouble())
            ws.value(r, 2, row.totalAmount.toDouble())
            ws.value(r, 3, row.averageAmount.toDouble())
            ws.value(r, 4, row.mainCategory)
        }
        setColumnWidths(ws, listOf(28.0, 8.0, 12.0, 12.0, 28.0))
    }

    private fun writeIncomeSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_INCOME)
        val headers = listOf(
            "日付", "収入名", "金額", "大項目", "中項目", "小項目", "カテゴリ", "メモ", "収入ID"
        )
        writeHeaderRow(ws, headers)
        data.incomeRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, DateUtils.formatInputDate(row.dateMillis))
            ws.value(r, 1, row.title)
            ws.value(r, 2, row.amount.toDouble())
            ws.value(r, 3, row.major)
            ws.value(r, 4, row.middle)
            ws.value(r, 5, row.minor)
            ws.value(r, 6, row.categoryPath)
            ws.value(r, 7, row.memo)
            ws.value(r, 8, row.incomeId.toDouble())
        }
        setColumnWidths(ws, listOf(12.0, 20.0, 12.0, 14.0, 14.0, 14.0, 24.0, 24.0, 10.0))
    }

    private fun writeAdjustmentSheet(workbook: Workbook, data: MonthlyExcelExportData) {
        val ws = workbook.newWorksheet(SHEET_ADJUSTMENT)
        val headers = listOf("日付", "店舗名", "内容", "金額", "カテゴリ", "レシートID", "明細ID")
        writeHeaderRow(ws, headers)
        data.adjustmentRows.forEachIndexed { index, row ->
            val r = index + 1
            ws.value(r, 0, DateUtils.formatInputDate(row.dateMillis))
            ws.value(r, 1, row.storeName)
            ws.value(r, 2, row.content)
            ws.value(r, 3, row.amount.toDouble())
            ws.value(r, 4, row.categoryPath)
            ws.value(r, 5, row.receiptId.toDouble())
            ws.value(r, 6, row.itemId.toDouble())
        }
        setColumnWidths(ws, listOf(12.0, 20.0, 24.0, 10.0, 28.0, 12.0, 12.0))
    }

    private fun writeHeaderRow(ws: Worksheet, headers: List<String>) {
        headers.forEachIndexed { column, header ->
            ws.value(0, column, header)
            ws.style(0, column).bold().set()
        }
    }

    private fun setColumnWidths(ws: Worksheet, widths: List<Double>) {
        widths.forEachIndexed { column, width ->
            ws.width(column, width)
        }
    }
}
