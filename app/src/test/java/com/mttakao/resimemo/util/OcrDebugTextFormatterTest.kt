package com.mttakao.resimemo.util

import com.mttakao.resimemo.domain.ocr.OcrEngine
import com.mttakao.resimemo.domain.ocr.OcrExtractor
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrDebugTextFormatterTest {

    private val sampleAppInfo = OcrDebugAppInfo(
        appName = "ResiMemo",
        versionName = "1.0.0-test",
        versionCode = 42L,
        buildType = "debug",
        isDebugBuild = true,
        manufacturer = "TestMaker",
        model = "TestModel",
        androidVersion = "14",
        timestamp = "2026-06-12 10:00:00"
    )

    private val sampleInputInfo = OcrDebugInputInfo(
        captureSource = "camera",
        usedCameraX = true,
        originalImagePath = "/data/receipt_original.jpg",
        ocrImagePath = "/data/receipt_ocr.jpg",
        guideImagePath = "/data/receipt_guide.jpg",
        whiteCropImagePath = null,
        originalImageSizeLabel = "3024x4032",
        ocrImageSizeLabel = "1200x1600",
        ocrImageWasCropped = true,
        guideCropped = true,
        whiteRegionDetected = true,
        whiteRegionScore = 0.85f,
        whiteRegionFailureReason = null,
        shadowCorrectionApplied = true,
        averageLuminance = 180f,
        cropConfidence = "high",
        whiteCropRect = "10,20,1000,1500",
        selectedOcrVariant = "white_crop",
        ocrVariantCandidates = listOf("original", "white_crop"),
        usedGuideFallback = false,
        ocrEngine = OcrEngine.JAPANESE,
        usedLatinFallback = false
    )

    @Test
    fun format_includesNumberedOcrFullText() {
        val extracted = OcrExtractor.extract(komedaRaw)
        val text = formatWith(extracted)

        assertTrue(text.contains("## 3. OCR全文"))
        assertTrue(text.contains("[001] コメダ珈琲店"))
        assertTrue(text.contains("lineCount:"))
    }

    @Test
    fun format_includesStoreProfileAndLineItemSource() {
        val extracted = OcrExtractor.extract(komedaRaw)
        val text = formatWith(extracted)

        assertTrue(text.contains("storeProfileId: komeda"))
        assertTrue(text.contains("lineItemSource: komeda"))
    }

    @Test
    fun format_includesFinalAdoptedItems() {
        val extracted = OcrExtractor.extract(komedaRaw)
        val text = formatWith(extracted)

        assertTrue(text.contains("## 6. 明細"))
        assertTrue(text.contains("item[1].name: アイスミルクコーヒー"))
        assertTrue(text.contains("item[4].name: グラタン"))
    }

    @Test
    fun format_includesKomedaStoreSpecificDebug() {
        val extracted = OcrExtractor.extract(komedaRaw)
        val text = formatWith(extracted)

        assertTrue(text.contains("[Komeda]"))
        assertTrue(text.contains("komedaProfileDetected: true"))
        assertTrue(text.contains("komedaTicketDiscountApplied:") || text.contains("komedaAppliedTicketDiscounts"))
        assertTrue(text.contains("komedaTotalSource:"))
    }

    @Test
    fun format_includesMatsumotoStoreSpecificDebugWhenPresent() {
        val extracted = OcrExtractor.extract(matsumotoRaw)
        val text = formatWith(extracted)

        assertTrue(text.contains("[Matsumoto Kiyoshi]"))
        assertTrue(text.contains("matsumotoDetectedProductLines:"))
    }

    @Test
    fun format_doesNotIncludeSensitiveAiOrAuthFields() {
        val extracted = OcrExtractor.extract(komedaRaw).copy(
            debug = OcrExtractor.extract(komedaRaw).debug.copy(
                aiParseEndpointConfigured = true,
                aiParseAttempted = true,
                aiRawJsonPreview = """{"token":"sk-secret","endpoint":"https://api.example.com/parse"}""",
                aiParseTriggerReason = "low confidence",
                aiParseFailureException = "401 Unauthorized api_key=abc123"
            )
        )
        val text = formatWith(extracted)

        assertFalse(text.contains("sk-secret"))
        assertFalse(text.contains("api.example.com"))
        assertFalse(text.contains("api_key"))
        assertFalse(text.contains("aiRawJsonPreview"))
        assertFalse(text.contains("aiParseEndpoint"))
        assertFalse(text.contains("token"))
        assertFalse(text.contains("endpoint"))
    }

    @Test
    fun formatEmpty_producesMinimalExport() {
        val text = OcrDebugTextFormatter.formatEmpty(sampleAppInfo)

        assertTrue(text.contains("ResiMemo OCR Debug Export"))
        assertTrue(text.contains("appName: ResiMemo"))
        assertTrue(text.contains("(OCR result not available)"))
    }

    @Test
    fun format_includesAppAndDeviceInfo() {
        val extracted = minimalExtracted()
        val text = formatWith(extracted)

        assertTrue(text.contains("versionName: 1.0.0-test"))
        assertTrue(text.contains("versionCode: 42"))
        assertTrue(text.contains("device.manufacturer: TestMaker"))
        assertTrue(text.contains("captureSource: camera"))
    }

    @Test
    fun buildFileName_matchesExpectedPattern() {
        val name = OcrDebugShareHelper.buildFileName(
            java.time.LocalDateTime.of(2026, 6, 12, 15, 30, 45)
        )
        assertTrue(name.matches(Regex("resimemo_ocr_debug_\\d{8}_\\d{6}\\.txt")))
        assertTrue(name.startsWith("resimemo_ocr_debug_20260612_153045"))
    }

    @Test
    fun format_doesNotIncludeImageBinaryOrSecrets() {
        val extracted = OcrExtractor.extract(komedaRaw)
        val text = formatWith(extracted)

        assertTrue(text.contains("imageBinaryIncluded: false"))
        assertTrue(text.contains("base64ImageIncluded: false"))
        assertFalse(text.contains("data:image/"))
        assertFalse(Regex("""[A-Za-z0-9+/]{80,}""").containsMatchIn(text))
        assertFalse(text.contains("sk-secret"))
    }

    @Test
    fun format_includesRequiredDebugSections() {
        val extracted = OcrExtractor.extract(komedaRaw)
        val text = formatWith(extracted, progressLog = listOf("OCR開始", "抽出完了"))

        assertTrue(text.contains("## 3. OCR全文"))
        assertTrue(text.contains("## 4. 抽出サマリー"))
        assertTrue(text.contains("## 5. 店舗判定"))
        assertTrue(text.contains("## 6. 明細"))
        assertTrue(text.contains("## 7. 金額候補"))
        assertTrue(text.contains("## 8. 除外行"))
        assertTrue(text.contains("## 9. 店舗別デバッグ"))
        assertTrue(text.contains("## 10. スコアリング情報"))
        assertTrue(text.contains("## 11. 処理ログ"))
        assertTrue(text.contains("- OCR開始"))
        assertTrue(text.contains("captureSource:"))
        assertTrue(text.contains("selectedOcrVariant:"))
    }

    private fun formatWith(
        extracted: OcrExtractedData,
        progressLog: List<String> = listOf("OCR開始", "抽出完了")
    ): String {
        val totalCheck = ReceiptTotalChecker.evaluate(
            itemSum = extracted.lineItems.sumOf { it.amount ?: 0 },
            itemCount = extracted.lineItems.size,
            taxAmount = extracted.taxAmount,
            totalAmount = extracted.totalAmount,
            missingItemAmountCount = extracted.debug.missingAmountCount
        )
        return OcrDebugTextFormatter.format(
            OcrDebugContext(
                appInfo = sampleAppInfo,
                inputInfo = sampleInputInfo,
                extracted = extracted,
                progressLog = progressLog,
                totalCheck = totalCheck,
                ocrCandidateEvaluations = emptyList(),
                selectedAdoptReason = "white_crop highest score"
            )
        )
    }

    private fun minimalExtracted() = OcrExtractedData(
        rawText = "テスト店\n合計 100",
        storeName = "テスト店",
        purchasedAt = null,
        totalAmount = 100,
        lineItems = listOf(OcrLineItem(name = "商品", amount = 100, rawLine = "商品 100"))
    )

    private val komedaRaw = """
        コメダ珈琲店
        コメダ珈琲店 調布仙川店
        2026/06/15 08:46
        アイスミルクコーヒー ¥620
        9枚チケット値引 620 -¥620
        山食 玉子[1] ¥0
        ホットドッグ ¥540
        グラタン ¥1,020
        小計 4点 ¥1,560
        合計 ¥1,560
        (内)消費税等 ¥141
    """.trimIndent()

    private val matsumotoRaw = """
        マツモトキヨシ 調布店
        2026/06/10 12:00
        商品A 198
        商品B 330
        小計 528
        合計 528
        (内消費税等 48)
    """.trimIndent()
}
