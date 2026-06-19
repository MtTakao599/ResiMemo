package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertTrue
import org.junit.Test

class OcrResultQualityScorerTest {

    @Test
    fun score_prefersSubtotalMatchedOverNoisyAmounts() {
        val good = OcrExtractedData(
            rawText = "サミット\n2026年06月10日\n特濃調製豆乳\n228\n178\n99\n532\n298\n128\n小計\n1463\n117\n1580\nお買上点数 6点",
            storeName = "サミット",
            purchasedAt = 1L,
            totalAmount = 1580,
            subtotalAmount = 1463,
            taxAmount = 117,
            lineItems = listOf(
                OcrLineItem(name = "特濃調製豆乳", amount = 228),
                OcrLineItem(name = "にんじん", amount = 178),
                OcrLineItem(name = "豆苗", amount = 99),
                OcrLineItem(name = "豚ひき肉", amount = 532),
                OcrLineItem(name = "鮮度たまご白10", amount = 298),
                OcrLineItem(name = "トマト", amount = 128)
            ),
            debug = OcrExtractionDebug(
                productNameCandidates = List(6) { "商品$it" },
                normalizedAmountCandidates = listOf(228, 178, 99, 532, 298, 128),
                subtotalMatched = true
            )
        )
        val noisy = good.copy(
            lineItems = good.lineItems.mapIndexed { index, item ->
                if (index == 2) item.copy(amount = 991) else item
            },
            debug = good.debug.copy(
                normalizedAmountCandidates = listOf(228, 178, 991, 532, 298, 128),
                subtotalMatched = false
            )
        )

        val goodScore = OcrResultQualityScorer.score(good)
        val noisyScore = OcrResultQualityScorer.score(noisy)
        assertTrue(goodScore > noisyScore)
    }

    @Test
    fun score_canCompareCandidateProfiles() {
        val guideLike = OcrExtractedData(
            rawText = "サミット\n2026/06/10\n合計 1580",
            storeName = "サミット",
            purchasedAt = 1L,
            totalAmount = 1580,
            subtotalAmount = 1463,
            taxAmount = 117,
            lineItems = emptyList(),
            debug = OcrExtractionDebug(productNameCandidates = listOf("特濃調製豆乳", "にんじん"))
        )
        val enhancedLike = guideLike.copy(
            debug = guideLike.debug.copy(
                productNameCandidates = listOf("サニッ止", "特濃調製豆乳"),
                normalizedAmountCandidates = listOf(991, 228, 178)
            ),
            lineItems = listOf(OcrLineItem(name = "サニッ止", amount = 991))
        )

        assertTrue(OcrResultQualityScorer.score(guideLike) > OcrResultQualityScorer.score(enhancedLike))
    }

    @Test
    fun needsAdditionalCandidates_trueForLowQuality() {
        val lowQuality = OcrExtractedData(
            rawText = "サミット\n合計",
            storeName = "サミット",
            purchasedAt = null,
            totalAmount = null,
            lineItems = listOf(OcrLineItem(name = "にんじん", amount = 178)),
            debug = OcrExtractionDebug(productNameCandidates = listOf("にんじん"))
        )
        val quality = OcrResultQualityScorer.scoreDetailed(lowQuality)
        assertTrue(OcrResultQualityScorer.needsAdditionalCandidates(quality, lowQuality))
    }

    @Test
    fun needsAdditionalCandidates_falseWhenTotalCheckOk() {
        val ok = OcrExtractedData(
            rawText = "サミット\n2026/06/10\n合計 1580",
            storeName = "サミット",
            purchasedAt = 1L,
            totalAmount = 1580,
            subtotalAmount = 1580,
            taxAmount = 117,
            lineItems = listOf(
                OcrLineItem(name = "特濃調製豆乳", amount = 790),
                OcrLineItem(name = "にんじん", amount = 790)
            ),
            debug = OcrExtractionDebug(
                productNameCandidates = listOf("特濃調製豆乳", "にんじん"),
                subtotalMatched = true
            )
        )
        val quality = OcrResultQualityScorer.scoreDetailed(ok)
        assertTrue(quality.totalCheckOk)
        assertTrue(!OcrResultQualityScorer.needsAdditionalCandidates(quality, ok))
    }

    @Test
    fun isPreferred_totalCheckOkWins() {
        val totalOk = OcrExtractedData(
            rawText = "サミット\n合計 1580",
            storeName = "サミット",
            purchasedAt = 1L,
            totalAmount = 1580,
            subtotalAmount = 1580,
            taxAmount = 117,
            lineItems = listOf(
                OcrLineItem(name = "特濃調製豆乳", amount = 790),
                OcrLineItem(name = "にんじん", amount = 790)
            ),
            debug = OcrExtractionDebug(subtotalMatched = true)
        )
        val totalNg = totalOk.copy(
            lineItems = emptyList(),
            debug = OcrExtractionDebug(subtotalMatched = false)
        )
        val okQuality = OcrResultQualityScorer.scoreDetailed(totalOk)
        val ngQuality = OcrResultQualityScorer.scoreDetailed(totalNg)

        assertTrue(
            OcrResultQualityScorer.isPreferred(
                candidateQuality = okQuality,
                candidateData = totalOk,
                candidate = com.mttakao.resimemo.util.OcrImageCandidate(
                    id = com.mttakao.resimemo.util.OcrImageCandidate.ID_CONTRAST,
                    label = "contrast",
                    path = "a",
                    priority = 1
                ),
                incumbentQuality = ngQuality,
                incumbentData = totalNg,
                incumbentCandidate = com.mttakao.resimemo.util.OcrImageCandidate(
                    id = com.mttakao.resimemo.util.OcrImageCandidate.ID_ORIGINAL,
                    label = "original",
                    path = "b",
                    priority = 0
                )
            )
        )
    }
}
