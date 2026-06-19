package com.mttakao.resimemo.ui.screens.summary

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.category.IncomeCategoryRules
import com.mttakao.resimemo.domain.export.CategoryDrillDownCalculator
import com.mttakao.resimemo.domain.export.CategoryDrillDownSelection
import com.mttakao.resimemo.domain.export.SummaryChartData
import com.mttakao.resimemo.ui.theme.ResiMemoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class SummaryChartsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val june15 = Calendar.getInstance(Locale.JAPAN).apply {
        set(2026, Calendar.JUNE, 15, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val expenseCategories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "肉", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 40, name = DiscountCategoryRules.MAJOR, parentId = null, sortOrder = 3, isActive = true),
        CategoryEntity(id = 41, name = DiscountCategoryRules.MIDDLE, parentId = 40, sortOrder = 0, isActive = true),
        CategoryEntity(id = 42, name = DiscountCategoryRules.MINOR, parentId = 41, sortOrder = 0, isActive = true),
        CategoryEntity(id = 100, name = IncomeCategoryRules.MAJOR, parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 101, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
        CategoryEntity(id = 1023, name = "給与", parentId = 101, sortOrder = 0, isActive = true)
    )

    @Test
    fun summaryCharts_rendersExpenseChartsAndExcludesIncomeFromDrillDown() {
        val dailyPoints = SummaryChartData.buildDailySpendingPoints(
            dailySummaries = listOf(
                DailySummaryRow(dayStart = june15, totalAmount = 1978, receiptCount = 1)
            ),
            maxSpendingDayStart = june15
        )
        val expenseItems = listOf(
            ReceiptItemExportRow(
                purchasedAt = june15,
                createdAt = june15,
                storeName = "サミット 上北沢店",
                itemName = "豚肉",
                amount = 2185,
                categoryId = 102
            ),
            ReceiptItemExportRow(
                purchasedAt = june15,
                createdAt = june15,
                storeName = "サミット 上北沢店",
                itemName = "部門割引",
                amount = -207,
                categoryId = 42
            )
        )
        val drillDownView = CategoryDrillDownCalculator.buildView(
            items = expenseItems + incomeItem(),
            categories = expenseCategories,
            selection = CategoryDrillDownSelection()
        )

        composeRule.setContent {
            ResiMemoTheme {
                Column {
                    StoreRankingWithBarsCard(
                        stores = listOf(
                            StoreSummaryRow(
                                storeName = "サミット 上北沢店",
                                totalAmount = 1978,
                                receiptCount = 1
                            )
                        )
                    )
                    DailySpendingChartCard(points = dailyPoints)
                    CategoryDrillDownChartCard(
                        view = drillDownView,
                        selection = CategoryDrillDownSelection(),
                        categoryTree = emptyList(),
                        onDrillInto = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("summary_store_amount_0").assertExists()
        composeRule.onNodeWithTag("summary_daily_chart").assertExists()
        composeRule.onNodeWithTag("summary_category_chart").assertExists()
        composeRule.onNodeWithTag("summary_category_breadcrumb").assertExists()
        composeRule.onNodeWithTag("summary_category_adjustment").assertExists()
        composeRule.onNodeWithText("調整", substring = true).assertExists()
        composeRule.onNodeWithText("6/15", substring = true).assertExists()
        assert(drillDownView.slices.none { it.name == IncomeCategoryRules.MAJOR })
        assert(drillDownView.adjustments.any { it.amount < 0 })
    }

    private fun incomeItem() = ReceiptItemExportRow(
        purchasedAt = june15,
        createdAt = june15,
        storeName = "",
        itemName = "給与",
        amount = 200_000,
        categoryId = 1023
    )
}
