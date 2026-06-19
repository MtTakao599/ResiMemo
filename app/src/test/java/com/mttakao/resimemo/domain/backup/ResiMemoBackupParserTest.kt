package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ResiMemoBackupParserTest {

    private val validJson = """
        {
          "schemaVersion": 1,
          "appName": "ResiMemo",
          "appVersion": "0.8.0",
          "exportedAt": "2026-06-16T12:00:00+09:00",
          "note": "Receipt images are not included in this backup.",
          "categories": [
            {"id": 1, "name": "食費", "parentId": null, "sortOrder": 0, "isActive": true},
            {"id": 2, "name": "食材", "parentId": 1, "sortOrder": 0, "active": true},
            {"id": 3, "name": "野菜", "parentId": 2, "sortOrder": 0, "isActive": true}
          ],
          "receipts": [
            {
              "id": 100,
              "storeName": "サミット",
              "purchasedAt": "2026-06-10T18:30:00+09:00",
              "totalAmount": 1580,
              "taxAmount": 143,
              "note": "",
              "createdAt": 1,
              "updatedAt": 2,
              "imagePath": "receipt_images/abc.jpg"
            }
          ],
          "receiptItems": [
            {"id": 1000, "receiptId": 100, "nameRaw": "にんじん", "amount": 178, "categoryId": 3}
          ],
          "incomes": [
            {
              "id": 2000,
              "title": "給与",
              "amount": 200000,
              "receivedAt": "2026-06-25",
              "categoryId": 1,
              "memo": "",
              "createdAt": 3,
              "updatedAt": 4
            }
          ],
          "settings": {"monthStartDay": 1}
        }
    """.trimIndent()

    @Test
    fun parse_validJson_returnsDocument() {
        val result = ResiMemoBackupParser.parse(validJson)
        assertTrue(result is BackupParseResult.Success)
        val document = (result as BackupParseResult.Success).document

        assertEquals(1, document.schemaVersion)
        assertEquals("ResiMemo", document.appName)
        assertEquals("0.8.0", document.appVersion)
        assertEquals(3, document.categories.size)
        assertEquals(1, document.receipts.size)
        assertEquals(1, document.receiptItems.size)
        assertEquals(1, document.incomes.size)
        assertEquals(1, document.settings.monthStartDay)
        assertTrue(document.recurringTemplates.isEmpty())
        assertTrue(document.recurringOccurrences.isEmpty())
    }

    @Test
    fun parse_invalidJson_isRejected() {
        assertTrue(ResiMemoBackupParser.parse("{not json") is BackupParseResult.InvalidJson)
    }

    @Test
    fun parse_unsupportedSchemaVersion_isRejected() {
        val json = validJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertTrue(ResiMemoBackupParser.parse(json) is BackupParseResult.UnsupportedVersion)
    }

    @Test
    fun parse_brokenReceiptItemReference_isRejected() {
        val json = validJson.replace("\"receiptId\": 100", "\"receiptId\": 999")
        assertTrue(ResiMemoBackupParser.parse(json) is BackupParseResult.InvalidFormat)
    }

    @Test
    fun parse_brokenCategoryParent_isRejected() {
        val json = validJson.replace("\"parentId\": 1", "\"parentId\": 999")
        assertTrue(ResiMemoBackupParser.parse(json) is BackupParseResult.InvalidFormat)
    }

    @Test
    fun parse_schemaVersion2_includesRecurringData() {
        val json = validJson
            .replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")
            .replace(
                "\"settings\": {\"monthStartDay\": 1}",
                """
                "recurringTemplates": [
                  {
                    "id": 1,
                    "type": "expense",
                    "title": "家賃",
                    "amount": 80000,
                    "categoryId": 3,
                    "dayOfMonth": 25,
                    "memo": "",
                    "isActive": true,
                    "createdAt": 10,
                    "updatedAt": 11
                  }
                ],
                "recurringOccurrences": [
                  {
                    "id": 1,
                    "templateId": 1,
                    "targetYearMonth": "2026-06",
                    "generatedReceiptId": 100,
                    "generatedIncomeId": null,
                    "createdAt": 12
                  }
                ],
                "settings": {"monthStartDay": 1}
                """.trimIndent()
            )
        val document = (ResiMemoBackupParser.parse(json) as BackupParseResult.Success).document
        assertEquals(2, document.schemaVersion)
        assertEquals(1, document.recurringTemplates.size)
        assertEquals(1, document.recurringOccurrences.size)
        assertEquals("家賃", document.recurringTemplates.single().title)
    }

    @Test
    fun parseSettings_withoutThemeMode_defaultsToLight() {
        val result = ResiMemoBackupParser.parse(validJson)
        val document = (result as BackupParseResult.Success).document
        assertEquals(com.mttakao.resimemo.domain.settings.AppThemeMode.LIGHT, document.settings.themeMode)
    }

    @Test
    fun parseSettings_withThemeMode_parsesValue() {
        val json = validJson.replace(
            """"settings": {"monthStartDay": 1}""",
            """"settings": {"monthStartDay": 1, "themeMode": "light"}"""
        )
        val document = (ResiMemoBackupParser.parse(json) as BackupParseResult.Success).document
        assertEquals(com.mttakao.resimemo.domain.settings.AppThemeMode.LIGHT, document.settings.themeMode)
    }

    @Test
    fun parseSettings_invalidThemeMode_fallsBackToLight() {
        val json = validJson.replace(
            """"settings": {"monthStartDay": 1}""",
            """"settings": {"monthStartDay": 1, "themeMode": "neon"}"""
        )
        val document = (ResiMemoBackupParser.parse(json) as BackupParseResult.Success).document
        assertEquals(com.mttakao.resimemo.domain.settings.AppThemeMode.LIGHT, document.settings.themeMode)
    }
}
