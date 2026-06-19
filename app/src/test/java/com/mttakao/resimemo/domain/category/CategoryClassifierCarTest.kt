package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CategoryClassifierCarTest {

    private lateinit var index: CategoryIndex

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        CategorySeeder.ensureSeeded(db.categoryDao())
        index = CategoryIndex(db.categoryDao().getAllActiveSync())
    }

    @Test
    fun inferCarRelated_fuelKeywords_mapToGasoline() {
        val gasId = index.resolveCategoryIdFromPath("車関連 > 燃料 > ガソリン")
        assertNotNull(gasId)

        assertEquals(
            gasId,
            CategoryClassifier.inferCarRelated("ENEOS 〇〇店", "レギュラー", index)
        )
        assertEquals(
            gasId,
            CategoryClassifier.inferCarRelated("エネオス", "給油", index)
        )
        assertEquals(
            gasId,
            CategoryClassifier.classify("ガソリン", "シンエネ", index)
        )
    }

    @Test
    fun inferCarRelated_dieselKeyword_mapsToDiesel() {
        val dieselId = index.resolveCategoryIdFromPath("車関連 > 燃料 > 軽油")
        assertNotNull(dieselId)
        assertEquals(dieselId, CategoryClassifier.inferCarRelated("", "軽油 40L", index))
    }

    @Test
    fun inferCarRelated_parkingKeywords_mapToParking() {
        val parkingId = index.resolveCategoryIdFromPath("車関連 > 通行・駐車 > 駐車場")
        assertNotNull(parkingId)

        assertEquals(
            parkingId,
            CategoryClassifier.inferCarRelated("タイムズ 〇〇", "駐車料金", index)
        )
        assertEquals(
            parkingId,
            CategoryClassifier.inferCarRelated("三井のリパーク", "利用料", index)
        )
    }

    @Test
    fun inferCarRelated_highwayKeywords_mapToToll() {
        val tollId = index.resolveCategoryIdFromPath("車関連 > 通行・駐車 > 高速料金")
        assertNotNull(tollId)

        assertEquals(tollId, CategoryClassifier.inferCarRelated("NEXCO", "ETC通行料", index))
        assertEquals(tollId, CategoryClassifier.inferCarRelated("", "首都高 通行料", index))
    }

    @Test
    fun classify_doesNotAssignLifeInsuranceToCarCategory() {
        val lifeInsuranceId = index.resolveCategoryIdFromPath("税金・保険 > 保険 > 生命保険")
        assertNotNull(lifeInsuranceId)

        val classified = CategoryClassifier.classify(
            productName = "生命保険 月払",
            storeName = "〇〇生命",
            index = index
        )
        assertEquals(null, classified)
    }
}
