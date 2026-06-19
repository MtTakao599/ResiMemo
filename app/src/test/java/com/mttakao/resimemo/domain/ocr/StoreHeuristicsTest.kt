package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreHeuristicsTest {

    @Test
    fun detectProfile_summitRemainsDedicated() {
        val profile = StoreHeuristics.detectProfile("サミット 上北沢店", listOf("サミット 上北沢店"))
        assertEquals(StoreHeuristics.summit, profile)
        assertTrue(StoreHeuristics.isDedicatedParsing(profile))
    }

    @Test
    fun detectProfile_oozekiRemainsDedicated() {
        val profile = StoreHeuristics.detectProfile("オオゼキ", listOf("井 #1234 テスト"))
        assertEquals(StoreHeuristics.oozeki, profile)
        assertTrue(StoreHeuristics.isDedicatedParsing(profile))
    }

    @Test
    fun detectProfile_keioStore_isGenericNameOnly() {
        val profile = StoreHeuristics.detectProfile(
            "京王ストア 調布店",
            listOf("京王ストア 調布店", "合計 1,234")
        )
        assertEquals(StoreHeuristics.keioStore, profile)
        assertFalse(StoreHeuristics.isDedicatedParsing(profile))
    }

    @Test
    fun detectProfile_life_isGenericNameOnly() {
        val profile = StoreHeuristics.detectProfile(
            "ライフ 中野店",
            listOf("ライフ 中野店")
        )
        assertEquals(StoreHeuristics.life, profile)
        assertTrue(StoreHeuristics.isGenericSupermarket(profile))
    }

    @Test
    fun detectProfile_donQuixote_isNameOnly() {
        val profile = StoreHeuristics.detectProfile(
            "MEGAドン・キホーテ 渋谷店",
            listOf("MEGAドン・キホーテ 渋谷店")
        )
        assertEquals(StoreHeuristics.donQuixote, profile)
        assertFalse(StoreHeuristics.isDedicatedParsing(profile))
    }

    @Test
    fun detectProfile_costco_isNameOnly() {
        val profile = StoreHeuristics.detectProfile(
            "コストコホールセール",
            listOf("コストコホールセール")
        )
        assertEquals(StoreHeuristics.costco, profile)
        assertFalse(StoreHeuristics.isDedicatedParsing(profile))
    }

    @Test
    fun detectProfile_megaDonBeforeGenericDon() {
        val profile = StoreHeuristics.detectProfile(
            "MEGAドン・キホーテ",
            listOf("MEGAドン・キホーテ")
        )
        assertEquals(StoreHeuristics.donQuixote, profile)
    }

    @Test
    fun resolveStoreName_lifeWithBranch() {
        val lines = listOf("ライフ 中野店", "合計 2,000")
        val resolved = StoreHeuristics.resolveStoreName(
            profile = StoreHeuristics.life,
            lines = lines,
            branchShopName = "中野店"
        )
        assertNotNull(resolved)
        assertTrue(resolved!!.contains("ライフ"))
        assertTrue(resolved.contains("中野"))
    }

    @Test
    fun resolveStoreName_genericDetectionWithoutExplicitProfile() {
        val lines = listOf("まいばすけっと 東中野3丁目店", "合計 980")
        val resolved = StoreHeuristics.resolveStoreName(
            profile = null,
            lines = lines,
            branchShopName = null
        )
        assertNotNull(resolved)
        assertTrue(resolved!!.startsWith("まいばすけっと"))
        assertTrue(resolved.contains("東中野"))
    }

    @Test
    fun resolveStoreName_aeonStyleDetected() {
        val profile = StoreHeuristics.detectProfile("イオンスタイル 板橋", listOf("イオンスタイル 板橋"))
        assertEquals(StoreHeuristics.aeon, profile)
        val resolved = StoreHeuristics.resolveStoreName(profile, listOf("イオンスタイル 板橋"), null)
        assertTrue(resolved!!.contains("イオン"))
    }

    @Test
    fun productMisreadKeywords_genericProfileIsEmpty() {
        assertTrue(StoreHeuristics.productMisreadKeywords(StoreHeuristics.life).isEmpty())
        assertTrue(StoreHeuristics.productMisreadKeywords(StoreHeuristics.donQuixote).isEmpty())
    }

    @Test
    fun productMisreadKeywords_summitKeepsMisreads() {
        assertTrue(StoreHeuristics.productMisreadKeywords(StoreHeuristics.summit).isNotEmpty())
    }

    @Test
    fun detectProfile_restaurantStillWinsOverSupermarketKeyword() {
        val lines = listOf(
            "会計明細",
            "注文内容",
            "単価",
            "金額",
            "合計(消費税込)",
            "イオン 飲み物"
        )
        val profile = StoreHeuristics.detectProfile(lines.joinToString("\n"), lines)
        assertEquals(StoreHeuristics.restaurant, profile)
    }

    @Test
    fun detectProfile_unknownStoreReturnsNull() {
        assertNull(
            StoreHeuristics.detectProfile("不明店", listOf("不明店"))
        )
    }

    @Test
    fun resolveStoreName_keioSingleLineStoreName() {
        val lines = listOf("京王ストア八幡山店", "合計 ¥214")
        val resolved = StoreHeuristics.resolveStoreName(
            profile = StoreHeuristics.keioStore,
            lines = lines,
            branchShopName = "八幡山店"
        )
        assertEquals("京王ストア 八幡山店", resolved)
    }

    @Test
    fun detectProfile_daiso_isGenericNameOnly() {
        val profile = StoreHeuristics.detectProfile(
            "DAISO\nダイソー京王リトナード八幡山店",
            listOf("DAISO", "ダイソー京王リトナード八幡山店")
        )
        assertEquals(StoreHeuristics.daiso, profile)
        assertFalse(StoreHeuristics.isDedicatedParsing(profile))
    }

    @Test
    fun resolveStoreName_daisoWithBranch() {
        val lines = listOf("DAISO", "ダイソー京王リトナード八幡山店", "合計 ¥440")
        val resolved = StoreHeuristics.resolveStoreName(
            profile = StoreHeuristics.daiso,
            lines = lines,
            branchShopName = "八幡山店"
        )
        assertEquals("ダイソー 京王リトナード八幡山店", resolved)
    }
}
