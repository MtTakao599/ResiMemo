package com.mttakao.resimemo.data.db

import com.mttakao.resimemo.data.db.dao.CategoryDao
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryIndex
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CategorySeederTest {

    private lateinit var categoryDao: CategoryDao

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.mttakao.resimemo.data.db.ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        categoryDao = db.categoryDao()
    }

    @Test
    fun ensureSeeded_insertsFullHierarchyOnEmptyDatabase() = runBlocking {
        CategorySeeder.ensureSeeded(categoryDao)

        val all = categoryDao.getAllActiveSync()
        assertTrue(all.size >= InitialCategories.majorNames.size)
        assertNotNull(findMinorCategory(all, "食費", "食材", "野菜"))
        assertNotNull(findMinorCategory(all, "外食", "外食", "居酒屋"))
        assertNotNull(findMinorCategory(all, "日用品", "消耗品", "洗剤"))
        assertNotNull(findMinorCategory(all, "調整", "値引・割引", "値引・割引"))
        assertNotNull(findMinorCategory(all, "交通", "公共交通", "電車"))
        assertNotNull(findMinorCategory(all, "交通", "公共交通", "新幹線"))
        assertNotNull(findMinorCategory(all, "交通", "その他交通", "駐輪場"))
        assertNotNull(findMinorCategory(all, "車関連", "燃料", "ガソリン"))
        assertNotNull(findMinorCategory(all, "車関連", "保険・税金", "自動車保険"))
        assertNotNull(findMinorCategory(all, "借入返済", "返済", "カードローン"))
        assertNotNull(findMinorCategory(all, "収入", "副収入", "開発支援"))
        assertNotNull(findMinorCategory(all, "行政・手続き", "証明書", "住民票"))
        assertNotNull(findMinorCategory(all, "行政・手続き", "証明書", "その他証明書"))
        assertNotNull(findMinorCategory(all, "美容・理容", "理美容", "美容院"))
        assertNotNull(findMinorCategory(all, "教育・学習", "学校", "授業料"))
        assertNotNull(findMinorCategory(all, "ペット", "ペット用品", "フード"))
        assertNotNull(findMinorCategory(all, "金融・手数料", "手数料", "ATM手数料"))
    }

    @Test
    fun ensureSeeded_addsMissingHierarchyToFlatCategories() = runBlocking {
        InitialCategories.majorNames.forEachIndexed { index, name ->
            categoryDao.insert(
                CategoryEntity(
                    name = name,
                    parentId = null,
                    sortOrder = index,
                    isActive = true
                )
            )
        }

        CategorySeeder.ensureSeeded(categoryDao)

        val all = categoryDao.getAllActiveSync()
        assertNotNull(findMinorCategory(all, "食費", "食材", "肉"))
        assertNotNull(findMinorCategory(all, "車関連", "通行・駐車", "高速料金"))
    }

    @Test
    fun ensureSeeded_doesNotDuplicateExistingFullPath() = runBlocking {
        CategorySeeder.ensureSeeded(categoryDao)
        val countAfterFirst = categoryDao.count()

        CategorySeeder.ensureSeeded(categoryDao)

        assertEquals(countAfterFirst, categoryDao.count())
    }

    @Test
    fun ensureSeeded_doesNotRemoveExistingCustomCategories() = runBlocking {
        CategorySeeder.ensureSeeded(categoryDao)
        val customId = categoryDao.insert(
            CategoryEntity(
                name = "マイカスタム",
                parentId = null,
                sortOrder = 99,
                isActive = true
            )
        )

        CategorySeeder.ensureSeeded(categoryDao)

        assertNotNull(categoryDao.getById(customId))
    }

    @Test
    fun ensureSeeded_allowsSameNameUnderDifferentParents() = runBlocking {
        CategorySeeder.ensureSeeded(categoryDao)
        val all = categoryDao.getAllActiveSync()
        val index = CategoryIndex(all)

        assertNotNull(index.resolveCategoryIdFromPath("食費 > 食材 > その他食材"))
        assertNotNull(index.resolveCategoryIdFromPath("日用品 > 消耗品 > その他消耗品"))
        assertNotEqualsPath(
            index.resolveCategoryIdFromPath("食費 > 食材 > その他食材"),
            index.resolveCategoryIdFromPath("日用品 > 消耗品 > その他消耗品")
        )
    }

    @Test
    fun ensureSeeded_addsOnlyMissingStandardCategories() = runBlocking {
        val major = categoryDao.insert(
            CategoryEntity(name = "食費", parentId = null, sortOrder = 0, isActive = true)
        )
        val middle = categoryDao.insert(
            CategoryEntity(name = "食材", parentId = major, sortOrder = 0, isActive = true)
        )
        categoryDao.insert(
            CategoryEntity(name = "野菜", parentId = middle, sortOrder = 0, isActive = true)
        )
        val before = categoryDao.count()

        CategorySeeder.ensureSeeded(categoryDao)

        val all = categoryDao.getAllActiveSync()
        assertTrue(categoryDao.count() > before)
        assertNotNull(findMinorCategory(all, "食費", "食材", "肉"))
        assertNotNull(findMinorCategory(all, "交通", "公共交通", "電車"))
    }

    private fun assertNotEqualsPath(a: Long?, b: Long?) {
        assertNotNull(a)
        assertNotNull(b)
        assertTrue(a != b)
    }

    private fun findMinorCategory(
        all: List<CategoryEntity>,
        majorName: String,
        middleName: String,
        minorName: String
    ): CategoryEntity? {
        val major = all.firstOrNull { it.name == majorName && it.parentId == null } ?: return null
        val middle = all.firstOrNull { it.name == middleName && it.parentId == major.id } ?: return null
        return all.firstOrNull { it.name == minorName && it.parentId == middle.id }
    }
}
