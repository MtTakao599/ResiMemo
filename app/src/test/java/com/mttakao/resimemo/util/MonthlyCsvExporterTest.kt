package com.mttakao.resimemo.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MonthlyCsvExporterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val sampleCategories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 40, name = "調整", parentId = null, sortOrder = 3, isActive = true),
        CategoryEntity(id = 41, name = "値引・割引", parentId = 40, sortOrder = 0, isActive = true),
        CategoryEntity(id = 42, name = "値引・割引", parentId = 41, sortOrder = 0, isActive = true),
        CategoryEntity(id = 100, name = "収入", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 101, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "給与", parentId = 101, sortOrder = 0, isActive = true)
    )

    @Test
    fun writeReceiptsCsv_usesPeriodKeyInFileName() {
        val file = MonthlyCsvExporter.writeReceiptsCsv(
            context = context,
            receipts = emptyList(),
            monthKey = "2026-06_20260625-20260724"
        )
        assertTrue(file.name.contains("2026-06_20260625-20260724"))
    }

    @Test
    fun writeReceiptsCsv_writesExpectedColumnsAndRows() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val june8 = dayMillis(2026, Calendar.JUNE, 8)
        val receipts = listOf(
            ReceiptExportRow(
                id = 1,
                storeName = "店舗A",
                purchasedAt = june7,
                createdAt = june8,
                totalAmount = 1200,
                taxAmount = 120,
                itemCount = 3
            ),
            ReceiptExportRow(
                id = 2,
                storeName = "店舗,B",
                purchasedAt = null,
                createdAt = june8,
                totalAmount = 500,
                taxAmount = null,
                itemCount = 1
            )
        )

        val file = MonthlyCsvExporter.writeReceiptsCsv(context, receipts, "2026-06")
        val content = file.readText(Charsets.UTF_8)

        assertTrue(content.startsWith("\uFEFF"))
        assertTrue(content.contains("購入日,店舗名,合計,税額,明細件数"))
        assertTrue(content.contains("2026-06-07,店舗A,1200,120,3"))
        assertTrue(content.contains("2026-06-08,\"店舗,B\",500,,1"))
    }

    @Test
    fun writeItemsCsv_writesPivotFriendlyColumns() {
        val june10 = dayMillis(2026, Calendar.JUNE, 10)
        val items = listOf(
            ReceiptItemExportRow(
                purchasedAt = june10,
                createdAt = june10,
                storeName = "サミット 上北沢店",
                itemName = "にんじん",
                amount = 178,
                categoryId = 3
            )
        )

        val file = MonthlyCsvExporter.writeItemsCsv(context, items, "2026-06", sampleCategories)
        val content = file.readText(Charsets.UTF_8)

        assertTrue(content.startsWith("\uFEFF"))
        assertTrue(
            content.contains("購入日,購入年月,種別,店舗名,商品名,金額,大項目,中項目,小項目,カテゴリ")
        )
        assertTrue(
            content.contains(
                "2026-06-10,2026-06,支出,サミット 上北沢店,にんじん,178,食費,食材,野菜,食費 > 食材 > 野菜"
            )
        )
    }

    @Test
    fun categoryColumnsForItemExport_splitsThreeLevelCategory() {
        val index = CategoryIndex(sampleCategories)

        val columns = MonthlyCsvExporter.categoryColumnsForItemExport(3, index)

        assertEquals("食費", columns.major)
        assertEquals("食材", columns.middle)
        assertEquals("野菜", columns.minor)
        assertEquals("食費 > 食材 > 野菜", columns.fullPath)
    }

    @Test
    fun writeItemsCsv_writesDiscountAsNegativeAmountWithAdjustCategory() {
        val june15 = dayMillis(2026, Calendar.JUNE, 15)
        val items = listOf(
            ReceiptItemExportRow(
                purchasedAt = june15,
                createdAt = june15,
                storeName = "ココカラファイン 上北沢店",
                itemName = "部門割引",
                amount = -207,
                categoryId = 42
            )
        )

        val file = MonthlyCsvExporter.writeItemsCsv(context, items, "2026-06", sampleCategories)
        val content = file.readText(Charsets.UTF_8)

        assertTrue(
            content.contains(
                "2026-06-15,2026-06,支出,ココカラファイン 上北沢店,部門割引,-207,調整,値引・割引,値引・割引,調整 > 値引・割引 > 値引・割引"
            )
        )
        assertTrue(content.contains(",支出,"))
    }

    @Test
    fun writeItemsCsv_writesUnsetCategoryAsUncategorizedMajor() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val items = listOf(
            ReceiptItemExportRow(
                purchasedAt = june7,
                createdAt = june7,
                storeName = "店舗A",
                itemName = "商品1",
                amount = 300
            ),
            ReceiptItemExportRow(
                purchasedAt = null,
                createdAt = june7,
                storeName = "店舗A",
                itemName = "商品,2",
                amount = 200
            )
        )

        val file = MonthlyCsvExporter.writeItemsCsv(context, items, "2026-06")
        val content = file.readText(Charsets.UTF_8)

        assertTrue(content.contains("2026-06-07,2026-06,支出,店舗A,商品1,300,未分類,,,未分類"))
        assertTrue(content.contains("2026-06-07,2026-06,支出,店舗A,\"商品,2\",200,未分類,,,未分類"))
    }

    @Test
    fun writeItemsCsv_writesPurchaseMonthFromPurchaseDate() {
        val june15 = dayMillis(2026, Calendar.JUNE, 15)
        val items = listOf(
            ReceiptItemExportRow(
                purchasedAt = june15,
                createdAt = dayMillis(2026, Calendar.JUNE, 20),
                storeName = "店舗A",
                itemName = "商品",
                amount = 100
            )
        )

        val file = MonthlyCsvExporter.writeItemsCsv(context, items, "2026-06")
        val content = file.readText(Charsets.UTF_8)

        assertTrue(content.contains("2026-06-15,2026-06,支出,"))
    }

    @Test
    fun writeItemsCsv_writesIncomeRow() {
        val june25 = dayMillis(2026, Calendar.JUNE, 25)
        val incomes = listOf(
            IncomeEntity(
                id = 1,
                title = "給与",
                amount = 200_000,
                receivedAt = june25,
                categoryId = 102,
                createdAt = june25,
                updatedAt = june25
            )
        )

        val file = MonthlyCsvExporter.writeItemsCsv(
            context,
            items = emptyList(),
            monthKey = "2026-06",
            categories = sampleCategories,
            incomes = incomes
        )
        val content = file.readText(Charsets.UTF_8)

        assertTrue(
            content.contains(
                "2026-06-25,2026-06,収入,,給与,200000,収入,給与,給与,収入 > 給与 > 給与"
            )
        )
    }

    @Test
    fun writeItemsCsv_mergesExpenseAndIncomeRowsSortedByDate() {
        val june10 = dayMillis(2026, Calendar.JUNE, 10)
        val june25 = dayMillis(2026, Calendar.JUNE, 25)
        val items = listOf(
            ReceiptItemExportRow(
                purchasedAt = june10,
                createdAt = june10,
                storeName = "サミット",
                itemName = "にんじん",
                amount = 178,
                categoryId = 3
            )
        )
        val incomes = listOf(
            IncomeEntity(
                id = 1,
                title = "給与",
                amount = 200_000,
                receivedAt = june25,
                categoryId = 102,
                createdAt = june25,
                updatedAt = june25
            )
        )

        val file = MonthlyCsvExporter.writeItemsCsv(
            context,
            items,
            "2026-06",
            sampleCategories,
            incomes
        )
        val lines = file.readText(Charsets.UTF_8).trim().lines().drop(1)

        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("2026-06-10") && lines[0].contains(",支出,"))
        assertTrue(lines[1].contains("2026-06-25") && lines[1].contains(",収入,"))
    }

    @Test
    fun csvField_escapesCommasAndQuotes() {
        assertEquals("plain", MonthlyCsvExporter.csvField("plain"))
        assertEquals("\"a,b\"", MonthlyCsvExporter.csvField("a,b"))
        assertEquals("\"a\"\"b\"", MonthlyCsvExporter.csvField("a\"b"))
    }

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
