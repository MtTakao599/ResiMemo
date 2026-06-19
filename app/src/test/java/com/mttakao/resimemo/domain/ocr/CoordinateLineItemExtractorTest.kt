package com.mttakao.resimemo.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateLineItemExtractorTest {

    private val summitItems = listOf(
        SummitRow("1580軽", "特濃調製豆乳", "¥228", 228),
        SummitRow("1100軽", "にんじん", "¥178", 178),
        SummitRow("1100軽", "豆苗", "¥99", 99),
        SummitRow("1300軽", "豚ひき肉", "¥532", 532),
        SummitRow("1580軽", "鮮度たまご白10", "¥298", 298),
        SummitRow("1100軽", "トマト", "¥128", 128)
    )

    @Test
    fun extract_summitSameLineLayout_pairsSixItems() {
        val visionLines = buildSummitSameLineVisionLines()
        val result = CoordinateLineItemExtractor.extract(
            visionLines = visionLines,
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedItemCount = 6
        )

        assertEquals(6, result.items.size)
        assertEquals(OcrLineItemConfidence.HIGH, result.confidence)
        assertEquals(true, result.subtotalMatched)
        assertEquals(0, result.missingAmountCount)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.items.map { it.amount })
        assertEquals("特濃調製豆乳", result.items[0].name)
        assertEquals("1580", result.items[0].storeItemCode)
        assertEquals(ReceiptItemTaxType.REDUCED, result.items[0].taxType)
        assertEquals("豆苗", result.items[2].name)
        assertEquals("トマト", result.items[5].name)
    }

    @Test
    fun extract_summitSplitColumnLayout_pairsSixItemsByY() {
        val visionLines = buildSummitSplitColumnVisionLines()
        val result = CoordinateLineItemExtractor.extract(
            visionLines = visionLines,
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedItemCount = 6
        )

        assertEquals(6, result.items.size)
        assertEquals(true, result.subtotalMatched)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), result.items.map { it.amount })
        assertTrue(result.items.any { it.name == "鮮度たまご白10" })
        assertTrue(result.items.any { it.name == "豚ひき肉" })
    }

    @Test
    fun extract_summitSplitColumnWithCodes_assignsStoreItemCode() {
        val visionLines = buildSummitSplitColumnVisionLines(includeCodes = true)
        val result = CoordinateLineItemExtractor.extract(
            visionLines = visionLines,
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedItemCount = 6
        )

        assertEquals(6, result.items.size)
        val milk = result.items.first { it.name == "特濃調製豆乳" }
        assertEquals("1580", milk.storeItemCode)
        assertEquals(ReceiptItemTaxType.REDUCED, milk.taxType)
        assertEquals(228, milk.amount)
    }

    @Test
    fun extractYOrderedProductNames_productNameOnly_returnsSixNamesInReceiptOrder() {
        val visionLines = summitItems.mapIndexed { index, row ->
            val top = 500f + index * 52f
            val bottom = top + 46f
            OcrVisionLine(
                text = row.name,
                boundingBox = OcrBoundingBox(80f, top, 420f, bottom),
                blockIndex = 0,
                lineIndex = index
            )
        }
        val result = CoordinateLineItemExtractor.extractYOrderedProductNames(
            visionLines = visionLines,
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedItemCount = 6
        )

        assertEquals(6, result.names.size)
        assertEquals("特濃調製豆乳", result.names.first())
        assertEquals("トマト", result.names.last())
    }

    @Test
    fun extractYOrderedProductNames_prefersTopOverCenterYWhenBoxesOverlap() {
        val visionLines = listOf(
            visionProductLine("特濃調製豆乳", top = 500f, bottom = 546f, lineIndex = 0),
            visionProductLine("にんじん", top = 552f, bottom = 610f, lineIndex = 1),
            visionProductLine("豆苗", top = 556f, bottom = 590f, lineIndex = 2),
            visionProductLine("豚ひき肉", top = 608f, bottom = 654f, lineIndex = 3),
            visionProductLine("鮮度たまご白10", top = 660f, bottom = 706f, lineIndex = 4),
            visionProductLine("トマト", top = 712f, bottom = 758f, lineIndex = 5)
        )
        val result = CoordinateLineItemExtractor.extractYOrderedProductNames(
            visionLines = visionLines,
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedItemCount = 6
        )

        assertEquals(listOf("特濃調製豆乳", "にんじん", "豆苗", "豚ひき肉", "鮮度たまご白10", "トマト"), result.names)
    }

    @Test
    fun extractYOrderedProductNames_splitColumn_returnsSixNamesInReceiptOrder() {
        val result = CoordinateLineItemExtractor.extractYOrderedProductNames(
            visionLines = buildSummitSplitColumnVisionLines(),
            subtotal = 1463,
            tax = 117,
            total = 1580,
            expectedItemCount = 6
        )

        assertEquals(6, result.names.size)
        assertEquals(
            listOf("特濃調製豆乳", "にんじん", "豆苗", "豚ひき肉", "鮮度たまご白10", "トマト"),
            result.names
        )
    }

    @Test
    fun extract_viaOcrExtractor_prefersCoordinateForSplitReceipt() {
        val rawText = """
            サミット 上北沢店
            特濃調製豆乳
            にんじん
            豆苗
            豚ひき肉
            鮮度たまご白10
            トマト
            ¥228
            ¥178
            ¥99
            ¥532
            ¥298
            ¥128
            小計
            ¥1,463
            外8%
            ¥117
            合計
            ¥1,580
            お買上点数
            6点
        """.trimIndent()

        val textOnly = OcrExtractor.extract(rawText)
        val withCoordinates = OcrExtractor.extract(
            rawText = rawText,
            visionLines = buildSummitSplitColumnVisionLines(includeCodes = false)
        )

        assertEquals(6, withCoordinates.lineItems.size)
        assertEquals("text_split", withCoordinates.debug.lineItemSource)
        assertEquals(listOf(228, 178, 99, 532, 298, 128), withCoordinates.lineItems.map { it.amount })
        assertFalse(withCoordinates.debug.coordinateAdopted)
        assertTrue(withCoordinates.debug.textExtractionAdopted)
        assertTrue(withCoordinates.lineItems.size >= textOnly.lineItems.size)
    }

    private data class SummitRow(
        val code: String,
        val name: String,
        val amount: String,
        val amountValue: Int
    )

    private fun buildSummitSameLineVisionLines(): List<OcrVisionLine> {
        val imageWidth = 1000f
        var y = 600f
        val rowHeight = 56f
        return summitItems.mapIndexed { index, row ->
            val top = y + index * rowHeight
            val bottom = top + rowHeight - 8f
            OcrVisionLine(
                text = "${row.code} ${row.name} ${row.amount}",
                boundingBox = OcrBoundingBox(30f, top, imageWidth - 30f, bottom),
                blockIndex = 0,
                lineIndex = index,
                elements = listOf(
                    visionElement(row.code, 40f, top, 150f, bottom),
                    visionElement(row.name, 170f, top, 520f, bottom),
                    visionElement(row.amount, imageWidth - 150f, top, imageWidth - 40f, bottom)
                )
            )
        }
    }

    private fun buildSummitSplitColumnVisionLines(includeCodes: Boolean = false): List<OcrVisionLine> {
        val imageWidth = 1000f
        var y = 500f
        val rowHeight = 52f
        val lines = mutableListOf<OcrVisionLine>()
        var lineIndex = 0

        summitItems.forEachIndexed { index, row ->
            val top = y + index * rowHeight
            val bottom = top + rowHeight - 6f
            if (includeCodes) {
                lines.add(
                    OcrVisionLine(
                        text = row.code,
                        boundingBox = OcrBoundingBox(40f, top, 150f, bottom),
                        blockIndex = 0,
                        lineIndex = lineIndex++
                    )
                )
            }
            lines.add(
                OcrVisionLine(
                    text = row.name,
                    boundingBox = OcrBoundingBox(80f, top, 420f, bottom),
                    blockIndex = 0,
                    lineIndex = lineIndex++
                )
            )
            lines.add(
                OcrVisionLine(
                    text = row.amount,
                    boundingBox = OcrBoundingBox(imageWidth - 150f, top, imageWidth - 40f, bottom),
                    blockIndex = 0,
                    lineIndex = lineIndex++
                )
            )
        }
        return lines
    }

    private fun visionElement(
        text: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): OcrVisionElement = OcrVisionElement(
        text = text,
        boundingBox = OcrBoundingBox(left, top, right, bottom)
    )

    private fun visionProductLine(
        name: String,
        top: Float,
        bottom: Float,
        lineIndex: Int
    ): OcrVisionLine = OcrVisionLine(
        text = name,
        boundingBox = OcrBoundingBox(80f, top, 420f, bottom),
        blockIndex = 0,
        lineIndex = lineIndex
    )
}
