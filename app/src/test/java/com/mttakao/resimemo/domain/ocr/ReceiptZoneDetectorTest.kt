package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptZoneDetectorTest {

    private val summitWithSeparators = """
        サミット 上北沢店
        2026年06月10日(水) 15:10
        登録番号 T3011301002747

        ----------------
        1580軽　特濃調製豆乳　¥228
        1100軽　にんじん　　　¥178
        1100軽　豆苗　　　　　¥99
        1300軽　豚ひき肉　　　¥532
        1580軽　鮮度たまご白１０　¥298
        1100軽　トマト　　　　¥128

        小計     ¥1,463
        外8%     ¥117
        合計     ¥1,580
        クレジット  ¥1,580
    """.trimIndent().lines()

    private val oozekiWithCampaign = """
        株式会社オオゼキ
        登録番号 T3010901002207
        八幡山店
        TEL: 03-5316-3188
        領収証
        ★ おいしい夏の贈り物! オオゼキのお中元ギフト ★
        お中元のご予約ははがき・折込の他
        店No: 000000027
        レジ No: 000208
        2026年 6月 7日 (日曜日) 14時09分
        000027208精算8
        レシートNo: 0786
        お会計券 #000304 R8317 14:09
        000027046 4 6
        ン# 0011 *ロースショウガヤキヨウ ¥615
        ン# 0012 若鶏ささみ ¥566
        ン# 0022 シンタマネギ ブクロ ¥259
        ン# 0042 オオゼキ ギュウニュウ1000 ¥418
        ( 2個 x @209 )
        ン# 0045 Mコクサンダ イズ キヌ3P ¥129
        小計
        ¥1,987
        外税額 8%
        ¥158
        買上点数
        6点
        合計
        ¥2,145
        ICクレジット
        ¥2,145
    """.trimIndent().lines()

    @Test
    fun receiptZoneDetector_detectsSeparatorLines() {
        assertTrue(ReceiptZoneDetector.isSeparatorLine(""))
        assertTrue(ReceiptZoneDetector.isSeparatorLine("   "))
        assertTrue(ReceiptZoneDetector.isSeparatorLine("----------------"))
        assertTrue(ReceiptZoneDetector.isSeparatorLine("－－－－－－"))
        assertTrue(ReceiptZoneDetector.isSeparatorLine("========"))
        assertTrue(ReceiptZoneDetector.isSeparatorLine("********"))
        assertTrue(ReceiptZoneDetector.isSeparatorLine("---- ---- ----"))

        assertFalse(ReceiptZoneDetector.isSeparatorLine("小計"))
        assertFalse(ReceiptZoneDetector.isSeparatorLine("ン# 0011 *ロースショウガヤキヨウ ¥615"))
        assertFalse(ReceiptZoneDetector.isSeparatorLine("1580軽　特濃調製豆乳　¥228"))
    }

    @Test
    fun summit_detailZoneByBlankAndSubtotal() {
        val zone = ReceiptZoneDetector.detectDetailZone(
            summitWithSeparators,
            StoreHeuristics.summit
        )

        assertNotNull(zone)
        val detailZone = zone!!
        assertEquals(5, detailZone.startLineIndex)
        assertEquals("区切り線後の明細開始", detailZone.reason)
        assertTrue(detailZone.endLineIndex <= summitWithSeparators.indexOfFirst { it.contains("小計") })

        val detailLines = detailZone.sliceLines(summitWithSeparators)
        assertEquals(6, detailLines.count { it.contains("¥") })
        assertTrue(detailLines.none { it.contains("登録番号") })
        assertTrue(detailLines.none { it.contains("クレジット") })
    }

    @Test
    fun oozeki_detailZoneBetweenCampaignAndSubtotal() {
        val zone = ReceiptZoneDetector.detectDetailZone(
            oozekiWithCampaign,
            StoreHeuristics.oozeki
        )

        assertNotNull(zone)
        val detailZone = zone!!
        val firstCodeIndex = oozekiWithCampaign.indexOfFirst {
            ReceiptZoneDetector.isOozekiProductCodeLine(it)
        }
        val subtotalIndex = oozekiWithCampaign.indexOfFirst { it.trim() == "小計" }

        assertEquals(firstCodeIndex, detailZone.startLineIndex)
        assertEquals(subtotalIndex, detailZone.endLineIndex)
        assertTrue(detailZone.confidence == ZoneConfidence.HIGH || detailZone.confidence == ZoneConfidence.MEDIUM)

        val detailLines = detailZone.sliceLines(oozekiWithCampaign)
        assertEquals(5, detailLines.count { ReceiptZoneDetector.isOozekiProductCodeLine(it) })
    }

    @Test
    fun oozeki_excludesCampaignTextOutsideDetailZone() {
        val zone = ReceiptZoneDetector.detectDetailZone(
            oozekiWithCampaign,
            StoreHeuristics.oozeki
        )!!

        val campaignIndices = oozekiWithCampaign.mapIndexedNotNull { index, line ->
            index.takeIf {
                line.contains("お中元") ||
                    line.contains("ギフト") ||
                    line.contains("贈り物")
            }
        }

        assertTrue(campaignIndices.isNotEmpty())
        campaignIndices.forEach { index ->
            assertFalse(zone.containsIndex(index))
            assertNotNull(ReceiptZoneDetector.exclusionReasonOutsideZone(index, zone))
        }

        val metadataIndices = oozekiWithCampaign.mapIndexedNotNull { index, line ->
            index.takeIf {
                line.contains("株式会社") ||
                    line.contains("登録番号") ||
                    line.contains("レジ No")
            }
        }
        metadataIndices.forEach { index ->
            assertFalse(zone.containsIndex(index))
        }
    }

    @Test
    fun oozeki_excludesSummaryAmountsFromItemAmounts() {
        val zone = ReceiptZoneDetector.detectDetailZone(
            oozekiWithCampaign,
            StoreHeuristics.oozeki
        )!!

        val summaryAmountIndices = oozekiWithCampaign.mapIndexedNotNull { index, line ->
            index.takeIf {
                line.contains("1,987") || line.contains("2,145") || line.trim() == "¥158"
            }
        }
        summaryAmountIndices.forEach { index ->
            assertFalse(zone.containsIndex(index))
        }

        val refinement = ItemAmountRefiner.refine(
            lines = oozekiWithCampaign,
            subtotal = 1987,
            tax = 158,
            total = 2145,
            expectedCount = 5,
            storeProfile = StoreHeuristics.oozeki
        )

        assertEquals(listOf(615, 566, 259, 418, 129), refinement.adoptedAmounts.filterNotNull())
        assertFalse(refinement.rawCandidates.contains(1987))
        assertFalse(refinement.rawCandidates.contains(158))
        assertFalse(refinement.rawCandidates.contains(2145))
        assertFalse(refinement.rawCandidates.contains(209))
    }
}
