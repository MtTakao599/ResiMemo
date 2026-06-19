package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class IncomeCategoryTest {

    private lateinit var categories: List<com.mttakao.resimemo.data.db.entity.CategoryEntity>

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        CategorySeeder.ensureSeeded(db.categoryDao())
        categories = db.categoryDao().getAllActiveSync()
    }

    @Test
    fun initialCategories_includeIncomeHierarchy() {
        val index = CategoryIndex(categories)

        assertNotNull(index.resolveCategoryIdFromPath(IncomeCategoryRules.SALARY_PATH))
        assertNotNull(index.resolveCategoryIdFromPath("収入 > 副収入 > アプリ収益"))
        assertNotNull(index.resolveCategoryIdFromPath("収入 > 副収入 > 開発支援"))
        assertNotNull(index.resolveCategoryIdFromPath("収入 > その他 > その他収入"))
    }

    @Test
    fun expenseSelectablePaths_excludeIncomeCategories() {
        val index = CategoryIndex(categories)
        val paths = index.allSelectablePathLabels()

        assertTrue(paths.none { it.startsWith("収入 >") })
        assertTrue(paths.contains("食費 > 食材 > 野菜"))
    }

    @Test
    fun incomePickerOptions_excludeExpenseCategories() {
        val index = CategoryIndex(categories)
        val incomeCategories = index.categoriesForIncomePicker(categories)
        val incomeIndex = CategoryIndex(incomeCategories)
        val labels = incomeIndex.fullPathPickerOptions().map { it.displayLabel }

        assertTrue(labels.all { it.startsWith("収入 >") })
        assertFalse(labels.any { it.startsWith("食費 >") })
    }

    @Test
    fun expensePickerOptions_excludeIncomeCategories() {
        val index = CategoryIndex(categories)
        val expenseCategories = index.categoriesForExpensePicker(categories)
        val expenseIndex = CategoryIndex(expenseCategories)
        val labels = expenseIndex.fullPathPickerOptions().map { it.displayLabel }

        assertTrue(labels.none { it.startsWith("収入 >") })
        assertTrue(labels.contains("日用品 > 消耗品 > 洗剤"))
    }

    @Test
    fun classifier_neverAssignsIncomeCategoryToExpenseItems() {
        val index = CategoryIndex(categories)

        val vegetableId = CategoryClassifier.classify(
            productName = "ブロッコリー",
            storeName = "スーパー",
            index = index
        )

        assertNotNull(vegetableId)
        assertTrue(!index.isIncomeCategory(vegetableId))
    }
}
