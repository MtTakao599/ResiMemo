package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CategoryHierarchyPickerTest {

    private lateinit var allCategories: List<CategoryEntity>
    private lateinit var index: CategoryIndex

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        CategorySeeder.ensureSeeded(db.categoryDao())
        allCategories = db.categoryDao().getAllActiveSync()
        index = CategoryIndex(allCategories)
    }

    @Test
    fun orderedMajorCategories_followStandardOrder() {
        val names = index.orderedMajorCategories().map { it.name }
        val foodIndex = names.indexOf("食費")
        val carIndex = names.indexOf("車関連")
        val incomeIndex = names.indexOf("収入")
        val otherIndex = names.indexOf("その他")

        assertTrue(foodIndex >= 0)
        assertTrue(carIndex > foodIndex)
        assertTrue(incomeIndex > carIndex)
        assertTrue(otherIndex > incomeIndex)
    }

    @Test
    fun expensePicker_excludesIncomeMajor() {
        val expenseIndex = CategoryIndex(index.categoriesForExpensePicker(allCategories))
        val majors = expenseIndex.orderedMajorCategories()

        assertTrue(majors.none { it.name == "収入" })
        assertTrue(majors.any { it.name == "食費" })
        assertTrue(majors.any { it.name == "車関連" })
    }

    @Test
    fun incomePicker_onlyIncomeMajor() {
        val incomeIndex = CategoryIndex(index.categoriesForIncomePicker(allCategories))
        val majors = incomeIndex.orderedMajorCategories()

        assertEquals(listOf("収入"), majors.map { it.name })
    }

    @Test
    fun orderedChildren_foodIngredients_followStandardOrder() {
        val major = index.orderedMajorCategories().first { it.name == "食費" }
        val middle = index.orderedChildren(major.id).first { it.name == "食材" }
        val minors = index.orderedChildren(middle.id).map { it.name }

        assertEquals("野菜", minors.first())
        assertTrue(minors.contains("肉"))
        assertTrue(minors.contains("その他食材"))
    }

    @Test
    fun orderedChildren_carRelated_followStandardOrder() {
        val major = index.orderedMajorCategories().first { it.name == "車関連" }
        val middles = index.orderedChildren(major.id).map { it.name }

        assertEquals(
            listOf("燃料", "通行・駐車", "維持費", "保険・税金", "利用サービス", "その他"),
            middles
        )

        val maintenance = index.orderedChildren(major.id).first { it.name == "維持費" }
        val minors = index.orderedChildren(maintenance.id).map { it.name }
        assertEquals("車検", minors.first())
        assertTrue(minors.contains("洗車"))
    }

    @Test
    fun searchPickerOptions_returnsFullPathMatches() {
        val results = index.searchPickerOptions("洗剤").map { it.displayLabel }
        assertTrue(results.contains("日用品 > 消耗品 > 洗剤"))
    }

    @Test
    fun fullPathPickerOptions_sortedByMajorOrder() {
        val labels = index.fullPathPickerOptions().map { it.displayLabel }
        val firstFood = labels.indexOfFirst { it.startsWith("食費 >") }
        val firstCar = labels.indexOfFirst { it.startsWith("車関連 >") }
        assertTrue(firstFood >= 0)
        assertTrue(firstCar > firstFood)
    }

    @Test
    fun management_middleItems_filteredByMajor() {
        val major = index.orderedMajorCategories().first { it.name == "食費" }
        val items = CategoryManagement.buildDisplayItems(
            allCategories,
            CategoryManagementLevel.MIDDLE,
            filterMajorId = major.id
        )

        assertTrue(items.all { it.fullPath.startsWith("食費 >") })
        assertTrue(items.any { it.fullPath == "食費 > 食材" })
    }

    @Test
    fun management_minorItems_filteredByMiddle() {
        val major = index.orderedMajorCategories().first { it.name == "食費" }
        val middle = index.orderedChildren(major.id).first { it.name == "食材" }
        val items = CategoryManagement.buildDisplayItems(
            allCategories,
            CategoryManagementLevel.MINOR,
            filterMiddleId = middle.id
        )

        assertTrue(items.all { it.fullPath.startsWith("食費 > 食材 >") })
        assertTrue(items.any { it.fullPath == "食費 > 食材 > 野菜" })
    }
}
