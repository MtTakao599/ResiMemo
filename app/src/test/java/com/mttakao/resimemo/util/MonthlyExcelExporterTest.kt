package com.mttakao.resimemo.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.domain.export.EXCEL_TYPE_ADJUSTMENT
import com.mttakao.resimemo.domain.export.EXCEL_TYPE_EXPENSE
import com.mttakao.resimemo.domain.export.EXCEL_TYPE_INCOME
import com.mttakao.resimemo.domain.export.MonthlyExcelExportBuilder
import com.mttakao.resimemo.util.DateUtils
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileInputStream
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MonthlyExcelExporterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val sampleCategories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 10, name = "車関連", parentId = null, sortOrder = 4, isActive = true),
        CategoryEntity(id = 11, name = "燃料", parentId = 10, sortOrder = 0, isActive = true),
        CategoryEntity(id = 12, name = "ガソリン", parentId = 11, sortOrder = 0, isActive = true),
        CategoryEntity(id = 20, name = "行政・手続き", parentId = null, sortOrder = 15, isActive = true),
        CategoryEntity(id = 21, name = "証明書", parentId = 20, sortOrder = 0, isActive = true),
        CategoryEntity(id = 22, name = "その他証明書", parentId = 21, sortOrder = 0, isActive = true),
        CategoryEntity(id = 40, name = "調整", parentId = null, sortOrder = 19, isActive = true),
        CategoryEntity(id = 41, name = "値引・割引", parentId = 40, sortOrder = 0, isActive = true),
        CategoryEntity(id = 42, name = "値引・割引", parentId = 41, sortOrder = 0, isActive = true),
        CategoryEntity(id = 100, name = "収入", parentId = null, sortOrder = 20, isActive = true),
        CategoryEntity(id = 101, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "給与", parentId = 101, sortOrder = 0, isActive = true)
    )

    @Test
    fun writeMonthlyWorkbook_createsXlsxFile() {
        val file = exportSampleWorkbook(monthStartDay = 1)
        assertTrue(file.exists())
        assertTrue(file.name.endsWith(".xlsx"))
    }

    @Test
    fun writeMonthlyWorkbook_containsAllSheets() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val names = (0 until workbook.numberOfSheets).map { workbook.getSheetName(it) }
        assertEquals(
            listOf(
                MonthlyExcelExporter.SHEET_INTRO,
                MonthlyExcelExporter.SHEET_DETAILS,
                MonthlyExcelExporter.SHEET_BALANCE,
                MonthlyExcelExporter.SHEET_CATEGORY,
                MonthlyExcelExporter.SHEET_STORE,
                MonthlyExcelExporter.SHEET_PRODUCT,
                MonthlyExcelExporter.SHEET_INCOME,
                MonthlyExcelExporter.SHEET_ADJUSTMENT
            ),
            names
        )
        workbook.close()
    }

    @Test
    fun detailSheet_hasCategoryPivotColumns() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_DETAILS)
        assertEquals("日付", sheet.getRow(0).getCell(0).stringCellValue)
        assertEquals("大項目", sheet.getRow(0).getCell(6).stringCellValue)
        assertEquals("中項目", sheet.getRow(0).getCell(7).stringCellValue)
        assertEquals("小項目", sheet.getRow(0).getCell(8).stringCellValue)
        val gasRow = findRowByProduct(sheet, "ガソリン")
        assertNotNull(gasRow)
        assertEquals("車関連", gasRow!!.getCell(6).stringCellValue)
        assertEquals("燃料", gasRow.getCell(7).stringCellValue)
        assertEquals("ガソリン", gasRow.getCell(8).stringCellValue)
        workbook.close()
    }

    @Test
    fun incomeSheet_listsIncomeRows() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_INCOME)
        assertEquals("収入名", sheet.getRow(0).getCell(1).stringCellValue)
        val incomeRow = sheet.getRow(1)
        assertEquals("給与", incomeRow.getCell(1).stringCellValue)
        assertEquals(200_000.0, incomeRow.getCell(2).numericCellValue, 0.01)
        workbook.close()
    }

    @Test
    fun adjustmentSheet_keepsNegativeAmounts() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_ADJUSTMENT)
        val row = sheet.getRow(1)
        assertEquals("クーポン値引", row.getCell(2).stringCellValue)
        assertTrue(row.getCell(3).numericCellValue < 0)
        workbook.close()
    }

    @Test
    fun detailSheet_marksDiscountAsAdjustmentType() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_DETAILS)
        val row = findRowByProduct(sheet, "クーポン値引")
        assertNotNull(row)
        assertEquals(EXCEL_TYPE_ADJUSTMENT, row!!.getCell(2).stringCellValue)
        assertTrue(row.getCell(5).numericCellValue < 0)
        workbook.close()
    }

    @Test
    fun categorySheet_includesAdministrativeAndCarCategories() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_CATEGORY)
        val paths = (1..sheet.lastRowNum).mapNotNull { rowIndex ->
            sheet.getRow(rowIndex)?.getCell(3)?.stringCellValue
        }
        assertTrue(paths.any { it.contains("行政・手続き") })
        assertTrue(paths.any { it.contains("車関連") })
        workbook.close()
    }

    @Test
    fun writeMonthlyWorkbook_usesCustomPeriodInFileName() {
        val file = exportSampleWorkbook(monthStartDay = 25)
        assertTrue(file.name.contains("2026-06_20260625-20260724"))
    }

    @Test
    fun writeMonthlyWorkbook_usesShortFileNameForCalendarMonth() {
        val file = exportSampleWorkbook(monthStartDay = 1)
        assertEquals("resimemo_excel_2026-06.xlsx", file.name)
    }

    @Test
    fun introSheet_containsPeriodRange() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 25))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_INTRO)
        val text = sheet.getRow(3).getCell(0).stringCellValue
        assertTrue(text.contains("2026/06/25"))
        assertTrue(text.contains("2026/07/24"))
        workbook.close()
    }

    @Test
    fun zeroTotalReceipt_doesNotCrash() {
        val file = exportWorkbook(
            receipts = listOf(
                ReceiptExportRow(
                    id = 99,
                    storeName = "0円店",
                    purchasedAt = dayMillis(2026, Calendar.JUNE, 10),
                    createdAt = dayMillis(2026, Calendar.JUNE, 10),
                    totalAmount = 0,
                    taxAmount = null,
                    itemCount = 1
                )
            ),
            items = listOf(
                ReceiptItemExportRow(
                    purchasedAt = dayMillis(2026, Calendar.JUNE, 10),
                    createdAt = dayMillis(2026, Calendar.JUNE, 10),
                    storeName = "0円店",
                    itemName = "サンプル",
                    amount = 0,
                    categoryId = 3,
                    receiptId = 99,
                    itemId = 999
                )
            ),
            incomes = emptyList(),
            monthStartDay = 1
        )
        assertTrue(file.length() > 0)
    }

    @Test
    fun balanceSheet_containsIncomeExpenseAndBalance() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        val sheet = workbook.getSheet(MonthlyExcelExporter.SHEET_BALANCE)
        val labels = (1..sheet.lastRowNum).mapNotNull { sheet.getRow(it)?.getCell(0)?.stringCellValue }
        assertTrue(labels.contains("収入合計"))
        assertTrue(labels.contains("支出合計"))
        assertTrue(labels.contains("収支"))
        workbook.close()
    }

    @Test
    fun storeAndProductSheets_existWithHeaders() {
        val workbook = openWorkbook(exportSampleWorkbook(monthStartDay = 1))
        assertEquals("店舗名", workbook.getSheet(MonthlyExcelExporter.SHEET_STORE).getRow(0).getCell(0).stringCellValue)
        assertEquals("商品名", workbook.getSheet(MonthlyExcelExporter.SHEET_PRODUCT).getRow(0).getCell(0).stringCellValue)
        workbook.close()
    }

    private fun exportSampleWorkbook(monthStartDay: Int) =
        exportWorkbook(
            receipts = sampleReceipts(),
            items = sampleItems(),
            incomes = sampleIncomes(),
            monthStartDay = monthStartDay
        )

    private fun exportWorkbook(
        receipts: List<ReceiptExportRow>,
        items: List<ReceiptItemExportRow>,
        incomes: List<IncomeEntity>,
        monthStartDay: Int
    ): java.io.File {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, monthStartDay)
        val data = MonthlyExcelExportBuilder.build(
            period = period,
            receipts = receipts,
            items = items,
            categories = sampleCategories,
            incomes = incomes
        )
        return MonthlyExcelExporter.writeMonthlyWorkbook(
            context = context,
            data = data,
            fileNameSuffix = period.excelExportFileNameSuffix
        )
    }

    private fun openWorkbook(file: java.io.File): XSSFWorkbook =
        FileInputStream(file).use { XSSFWorkbook(it) }

    private fun sampleReceipts(): List<ReceiptExportRow> = listOf(
        ReceiptExportRow(
            id = 1,
            storeName = "ENEOS",
            purchasedAt = dayMillis(2026, Calendar.JUNE, 12),
            createdAt = dayMillis(2026, Calendar.JUNE, 12),
            totalAmount = 2204,
            taxAmount = 200,
            itemCount = 1
        ),
        ReceiptExportRow(
            id = 2,
            storeName = "区役所",
            purchasedAt = dayMillis(2026, Calendar.JUNE, 18),
            createdAt = dayMillis(2026, Calendar.JUNE, 18),
            totalAmount = 200,
            taxAmount = null,
            itemCount = 1
        ),
        ReceiptExportRow(
            id = 3,
            storeName = "スーパー",
            purchasedAt = dayMillis(2026, Calendar.JUNE, 20),
            createdAt = dayMillis(2026, Calendar.JUNE, 20),
            totalAmount = 1156,
            taxAmount = null,
            itemCount = 2
        )
    )

    private fun sampleItems(): List<ReceiptItemExportRow> = listOf(
        ReceiptItemExportRow(
            purchasedAt = dayMillis(2026, Calendar.JUNE, 12),
            createdAt = dayMillis(2026, Calendar.JUNE, 12),
            storeName = "ENEOS",
            itemName = "ガソリン",
            amount = 2204,
            categoryId = 12,
            receiptId = 1,
            itemId = 101
        ),
        ReceiptItemExportRow(
            purchasedAt = dayMillis(2026, Calendar.JUNE, 18),
            createdAt = dayMillis(2026, Calendar.JUNE, 18),
            storeName = "区役所",
            itemName = "住民票",
            amount = 200,
            categoryId = 22,
            receiptId = 2,
            itemId = 102
        ),
        ReceiptItemExportRow(
            purchasedAt = dayMillis(2026, Calendar.JUNE, 20),
            createdAt = dayMillis(2026, Calendar.JUNE, 20),
            storeName = "スーパー",
            itemName = "にんじん",
            amount = 178,
            categoryId = 3,
            receiptId = 3,
            itemId = 103
        ),
        ReceiptItemExportRow(
            purchasedAt = dayMillis(2026, Calendar.JUNE, 20),
            createdAt = dayMillis(2026, Calendar.JUNE, 20),
            storeName = "スーパー",
            itemName = "クーポン値引",
            amount = -120,
            categoryId = 42,
            receiptId = 3,
            itemId = 104
        )
    )

    private fun sampleIncomes(): List<IncomeEntity> {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        return listOf(
            IncomeEntity(
                id = 50,
                title = "給与",
                amount = 200_000,
                receivedAt = receivedAt,
                categoryId = 102,
                memo = "6月給与",
                createdAt = receivedAt,
                updatedAt = receivedAt
            )
        )
    }

    private fun findRowByProduct(
        sheet: org.apache.poi.ss.usermodel.Sheet,
        productName: String
    ): org.apache.poi.ss.usermodel.Row? {
        for (rowIndex in 1..sheet.lastRowNum) {
            val row = sheet.getRow(rowIndex) ?: continue
            if (row.getCell(4)?.stringCellValue == productName) return row
        }
        return null
    }

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        DateUtils.startOfDay(
            Calendar.getInstance(Locale.JAPAN).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
}
