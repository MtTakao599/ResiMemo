package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.InitialCategories
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.dao.CategoryDao
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CategoryClassifierAdministrativeTest {

    private lateinit var index: CategoryIndex
    private lateinit var categoryDao: CategoryDao

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        categoryDao = db.categoryDao()
        CategorySeeder.ensureSeeded(categoryDao)
        index = CategoryIndex(categoryDao.getAllActiveSync())
    }

    @Test
    fun ensureSeeded_includesAdministrativeMajor() = runBlocking {
        val major = categoryDao.getAllActiveSync()
            .firstOrNull { it.name == "行政・手続き" && it.parentId == null }
        assertNotNull(major)
    }

    @Test
    fun ensureSeeded_includesResidentCertificatePath() {
        assertNotNull(index.resolveCategoryIdFromPath("行政・手続き > 証明書 > 住民票"))
    }

    @Test
    fun ensureSeeded_includesOtherCertificatePath() {
        assertNotNull(index.resolveCategoryIdFromPath("行政・手続き > 証明書 > その他証明書"))
    }

    @Test
    fun classify_localGovernmentCertificateFee_mapsToOtherCertificate() {
        val expected = index.resolveCategoryIdFromPath("行政・手続き > 証明書 > その他証明書")
        assertEquals(
            expected,
            CategoryClassifier.inferAdministrativeProcedure("地方公共団体証明書代", index)
        )
        assertEquals(
            expected,
            CategoryClassifier.classify("地方公共団体証明書代", "ファミリーマート", index)
        )
    }

    @Test
    fun classify_residentCertificate_mapsToResidentCertificate() {
        val expected = index.resolveCategoryIdFromPath("行政・手続き > 証明書 > 住民票")
        assertEquals(expected, CategoryClassifier.inferAdministrativeProcedure("住民票", index))
        assertEquals(expected, CategoryClassifier.inferAdministrativeProcedure("住民票写し", index))
    }

    @Test
    fun classify_sealCertificate_mapsToSealCertificate() {
        val expected = index.resolveCategoryIdFromPath("行政・手続き > 証明書 > 印鑑証明")
        assertEquals(expected, CategoryClassifier.inferAdministrativeProcedure("印鑑証明", index))
        assertEquals(expected, CategoryClassifier.inferAdministrativeProcedure("印鑑登録証明書", index))
    }

    @Test
    fun classify_familyRegister_mapsToFamilyRegister() {
        val expected = index.resolveCategoryIdFromPath("行政・手続き > 証明書 > 戸籍")
        assertEquals(expected, CategoryClassifier.inferAdministrativeProcedure("戸籍謄本", index))
    }

    @Test
    fun classify_taxCertificate_mapsToTaxCertificate() {
        val expected = index.resolveCategoryIdFromPath("行政・手続き > 証明書 > 課税・納税証明")
        assertEquals(expected, CategoryClassifier.inferAdministrativeProcedure("課税証明", index))
    }

    @Test
    fun classify_familyMartWithCertificateFee_notConvenienceStore() {
        val adminId = index.resolveCategoryIdFromPath("行政・手続き > 証明書 > その他証明書")
        val dailyId = index.resolveCategoryIdFromPath("日用品 > 消耗品 > その他消耗品")
        val result = CategoryClassifier.classify("地方公共団体証明書代", "ファミリーマート", index)
        assertEquals(adminId, result)
        assertTrue(result != dailyId)
    }

    @Test
    fun categoryDisplayOrder_includesAdministrativeMajor() {
        assertTrue(CategoryDisplayOrder.standardMajorOrder.contains("行政・手続き"))
        val adminIndex = CategoryDisplayOrder.standardMajorOrder.indexOf("行政・手続き")
        val taxIndex = CategoryDisplayOrder.standardMajorOrder.indexOf("税金・保険")
        assertTrue(adminIndex >= 0)
        assertTrue(taxIndex >= 0)
        assertTrue(adminIndex < taxIndex)
    }

    @Test
    fun ensureSeeded_doesNotRemoveExistingCategories() = runBlocking {
        val beforeMajors = categoryDao.getAllActiveSync()
            .filter { it.parentId == null }
            .map { it.name }
            .toSet()
        CategorySeeder.ensureSeeded(categoryDao)
        val afterMajors = categoryDao.getAllActiveSync()
            .filter { it.parentId == null }
            .map { it.name }
            .toSet()
        assertTrue(afterMajors.containsAll(beforeMajors))
        assertTrue(afterMajors.contains("食費"))
        assertTrue(afterMajors.contains("日用品"))
        assertTrue(afterMajors.contains("車関連"))
    }

    @Test
    fun ensureSeeded_doesNotDuplicateFullPath() = runBlocking {
        val countBefore = categoryDao.count()
        CategorySeeder.ensureSeeded(categoryDao)
        assertEquals(countBefore, categoryDao.count())
        val paths = InitialCategories.leafFullPaths()
        val residentPaths = paths.filter { it == "行政・手続き > 証明書 > 住民票" }
        assertEquals(1, residentPaths.size)
    }

    @Test
    fun ensureSeeded_includesBeautyMajor() {
        assertNotNull(index.resolveCategoryIdFromPath("美容・理容 > 理美容 > 美容院"))
    }

    @Test
    fun ensureSeeded_includesEducationMajor() {
        assertNotNull(index.resolveCategoryIdFromPath("教育・学習 > 学校 > 授業料"))
    }

    @Test
    fun ensureSeeded_includesPetMajor() {
        assertNotNull(index.resolveCategoryIdFromPath("ペット > ペット用品 > フード"))
    }

    @Test
    fun ensureSeeded_includesFinancialFeeMajor() {
        assertNotNull(index.resolveCategoryIdFromPath("金融・手数料 > 手数料 > ATM手数料"))
    }
}
