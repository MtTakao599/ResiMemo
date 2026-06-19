package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ResiMemoBackupExporterTest {

    private val categories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true)
    )

    private val receipts = listOf(
        ReceiptEntity(
            id = 100,
            storeName = "サミット 上北沢店",
            purchasedAt = 1_718_496_600_000,
            totalAmount = 1580,
            taxAmount = 143,
            imagePath = "/data/receipt_images/abc.jpg",
            note = "メモ",
            createdAt = 1L,
            updatedAt = 2L
        )
    )

    private val receiptItems = listOf(
        ReceiptItemEntity(
            id = 1000,
            receiptId = 100,
            categoryId = 3,
            nameRaw = "にんじん",
            amount = 178
        )
    )

    private val incomes = listOf(
        IncomeEntity(
            id = 2000,
            title = "給与",
            amount = 200_000,
            receivedAt = 1_719_360_000_000,
            categoryId = 1,
            memo = "",
            createdAt = 3L,
            updatedAt = 4L
        )
    )

    @Test
    fun export_includesSchemaMetadata() {
        val json = ResiMemoBackupExporter.export(
            appVersion = "0.8.0",
            categories = categories,
            receipts = receipts,
            receiptItems = receiptItems,
            incomes = incomes,
            settings = ResiMemoBackupSettings(monthStartDay = 1)
        )
        val root = JSONObject(json)

        assertEquals(2, root.getInt("schemaVersion"))
        assertEquals("ResiMemo", root.getString("appName"))
        assertEquals("0.8.0", root.getString("appVersion"))
        assertTrue(root.getString("exportedAt").isNotBlank())
        assertEquals(ResiMemoBackupSchema.NOTE, root.getString("note"))
    }

    @Test
    fun export_includesHouseholdTables() {
        val json = ResiMemoBackupExporter.export(
            appVersion = "0.8.0",
            categories = categories,
            receipts = receipts,
            receiptItems = receiptItems,
            incomes = incomes,
            settings = ResiMemoBackupSettings()
        )
        val root = JSONObject(json)

        assertEquals(3, root.getJSONArray("categories").length())
        assertEquals(1, root.getJSONArray("receipts").length())
        assertEquals(1, root.getJSONArray("receiptItems").length())
        assertEquals(1, root.getJSONArray("incomes").length())
        assertEquals(1, root.getJSONObject("settings").getInt("monthStartDay"))
        assertEquals("light", root.getJSONObject("settings").getString("themeMode"))
    }

    @Test
    fun export_doesNotIncludeDeveloperSecrets() {
        val json = ResiMemoBackupExporter.export(
            appVersion = "0.8.0",
            categories = categories,
            receipts = receipts,
            receiptItems = receiptItems,
            incomes = incomes,
            settings = ResiMemoBackupSettings()
        )

        assertFalse(json.contains("ai_parse_endpoint", ignoreCase = true))
        assertFalse(json.contains("ai_parse_token", ignoreCase = true))
        assertFalse(json.contains("ocr_debug", ignoreCase = true))
        assertFalse(json.contains("endpoint", ignoreCase = true))
        assertFalse(json.contains("token", ignoreCase = true))
    }

    @Test
    fun export_includesImageReferenceWithoutBinary() {
        val json = ResiMemoBackupExporter.export(
            appVersion = "0.8.0",
            categories = categories,
            receipts = receipts,
            receiptItems = receiptItems,
            incomes = incomes,
            settings = ResiMemoBackupSettings()
        )
        val receipt = JSONObject(json).getJSONArray("receipts").getJSONObject(0)

        assertEquals("receipt_images/abc.jpg", receipt.getString("imagePath"))
        assertEquals("abc.jpg", receipt.getString("imageFileName"))
        assertFalse(json.contains("base64", ignoreCase = true))
    }

    @Test
    fun export_includesRecurringData() {
        val templates = listOf(
            RecurringTemplateEntity(
                id = 1,
                type = "expense",
                title = "家賃",
                amount = 80_000,
                categoryId = 3,
                dayOfMonth = 25,
                memo = "",
                isActive = true,
                createdAt = 10L,
                updatedAt = 11L
            )
        )
        val occurrences = listOf(
            RecurringOccurrenceEntity(
                id = 1,
                templateId = 1,
                targetYearMonth = "2026-06",
                generatedReceiptId = 100,
                generatedIncomeId = null,
                createdAt = 12L
            )
        )
        val json = ResiMemoBackupExporter.export(
            appVersion = "0.8.2",
            categories = categories,
            receipts = receipts,
            receiptItems = receiptItems,
            incomes = incomes,
            recurringTemplates = templates,
            recurringOccurrences = occurrences,
            settings = ResiMemoBackupSettings()
        )
        val root = JSONObject(json)

        assertEquals(2, root.getInt("schemaVersion"))
        assertEquals(1, root.getJSONArray("recurringTemplates").length())
        assertEquals(1, root.getJSONArray("recurringOccurrences").length())
        assertEquals("家賃", root.getJSONArray("recurringTemplates").getJSONObject(0).getString("title"))
    }
}
