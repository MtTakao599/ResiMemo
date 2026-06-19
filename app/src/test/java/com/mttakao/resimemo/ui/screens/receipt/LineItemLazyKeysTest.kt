package com.mttakao.resimemo.ui.screens.receipt

import com.mttakao.resimemo.domain.ocr.OcrExtractor
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineItemLazyKeysTest {

    @Test
    fun ocrPreviewKeys_uniqueForDuplicateNameAndAmount() {
        val lineItems = listOf(
            OcrLineItem(name = "ダブルジップフリーザーバ", amount = 100),
            OcrLineItem(name = "ダブルジップフリーザーバ", amount = 100)
        )
        val keys = lineItems.mapIndexed { index, _ -> LineItemLazyKeys.forOcrPreview(index) }
        assertTrue(LineItemLazyKeys.areUnique(keys))
        assertEquals(listOf("ocr_preview_0", "ocr_preview_1"), keys)
    }

    @Test
    fun editableItemKeys_uniqueForDuplicateUnsavedItems() {
        val items = listOf(
            EditableLineItem(name = "ダブルジップフリーザーバ", amountText = "100", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ダブルジップフリーザーバ", amountText = "100", quantityText = "1", categoryId = null)
        )
        val keys = items.mapIndexed { index, item -> LineItemLazyKeys.forEditableItem(item, index) }
        assertTrue(LineItemLazyKeys.areUnique(keys))
        assertNotEquals(keys[0], keys[1])
    }

    @Test
    fun editableItemKeys_uniqueForDuplicateSameCategory() {
        val categoryId = 42L
        val items = listOf(
            EditableLineItem(name = "同じ商品", amountText = "100", quantityText = "1", categoryId = categoryId),
            EditableLineItem(name = "同じ商品", amountText = "100", quantityText = "1", categoryId = categoryId)
        )
        val keys = items.mapIndexed { index, item -> LineItemLazyKeys.forEditableItem(item, index) }
        assertTrue(LineItemLazyKeys.areUnique(keys))
    }

    @Test
    fun editableItemKeys_usesItemIdForSavedItems() {
        val item = EditableLineItem(
            itemId = 99L,
            tempId = "should-not-be-used",
            name = "保存済み",
            amountText = "100",
            quantityText = "1",
            categoryId = null
        )
        assertEquals("item_99", LineItemLazyKeys.forEditableItem(item, 0))
    }

    @Test
    fun savedItemKeys_useDbId() {
        assertEquals("item_7", LineItemLazyKeys.forSavedItem(7L))
    }

    @Test
    fun daisoFixture_producesUniqueOcrPreviewKeys() {
        val raw = """
            ダイソー 京王リトナード八幡山店
            ダブルジップフリーザーバ ¥100外
            ダブルジップフリーザーバ ¥100外
            フローリングウェットシート ¥100外
            ドアストッパー ¥100外
            小計 4点 ¥400
            10%税額 ¥40
            合計 ¥440
        """.trimIndent()
        val data = OcrExtractor.extract(raw)
        assertTrue(data.lineItems.size >= 2)
        val keys = data.lineItems.mapIndexed { index, _ -> LineItemLazyKeys.forOcrPreview(index) }
        assertTrue(
            "Duplicate line items must produce unique LazyColumn keys: $keys",
            LineItemLazyKeys.areUnique(keys)
        )
    }
}
