package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object ResiMemoBackupExporter {

    fun export(
        appVersion: String,
        categories: List<CategoryEntity>,
        receipts: List<ReceiptEntity>,
        receiptItems: List<ReceiptItemEntity>,
        incomes: List<IncomeEntity>,
        recurringTemplates: List<RecurringTemplateEntity> = emptyList(),
        recurringOccurrences: List<RecurringOccurrenceEntity> = emptyList(),
        settings: ResiMemoBackupSettings
    ): String {
        val exportedAt = Instant.now()
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

        return JSONObject().apply {
            put(ResiMemoBackupSchema.KEY_SCHEMA_VERSION, ResiMemoBackupSchema.CURRENT_VERSION)
            put(ResiMemoBackupSchema.KEY_APP_NAME, ResiMemoBackupSchema.APP_NAME)
            put(ResiMemoBackupSchema.KEY_APP_VERSION, appVersion)
            put(ResiMemoBackupSchema.KEY_EXPORTED_AT, exportedAt)
            put(ResiMemoBackupSchema.KEY_NOTE, ResiMemoBackupSchema.NOTE)
            put(ResiMemoBackupSchema.KEY_CATEGORIES, categoriesToJsonArray(categories))
            put(ResiMemoBackupSchema.KEY_RECEIPTS, receiptsToJsonArray(receipts))
            put(ResiMemoBackupSchema.KEY_RECEIPT_ITEMS, receiptItemsToJsonArray(receiptItems))
            put(ResiMemoBackupSchema.KEY_INCOMES, incomesToJsonArray(incomes))
            put(ResiMemoBackupSchema.KEY_RECURRING_TEMPLATES, recurringTemplatesToJsonArray(recurringTemplates))
            put(ResiMemoBackupSchema.KEY_RECURRING_OCCURRENCES, recurringOccurrencesToJsonArray(recurringOccurrences))
            put(ResiMemoBackupSchema.KEY_SETTINGS, settingsToJson(settings))
        }.toString(2)
    }

    private fun categoriesToJsonArray(categories: List<CategoryEntity>): JSONArray = JSONArray().also { array ->
        categories.forEach { category ->
            array.put(
                JSONObject().apply {
                    put("id", category.id)
                    put("name", category.name)
                    put("parentId", category.parentId ?: JSONObject.NULL)
                    put("sortOrder", category.sortOrder)
                    put("isActive", category.isActive)
                }
            )
        }
    }

    private fun receiptsToJsonArray(receipts: List<ReceiptEntity>): JSONArray = JSONArray().also { array ->
        receipts.forEach { receipt ->
            array.put(
                JSONObject().apply {
                    put("id", receipt.id)
                    put("storeName", receipt.storeName)
                    put("purchasedAt", ResiMemoBackupDateCodec.formatEpochMillisOrNull(receipt.purchasedAt) ?: JSONObject.NULL)
                    put("totalAmount", receipt.totalAmount)
                    put("taxAmount", receipt.taxAmount ?: JSONObject.NULL)
                    put("note", receipt.note)
                    put("createdAt", receipt.createdAt)
                    put("updatedAt", receipt.updatedAt)
                    imageReference(receipt.imagePath)?.let { ref ->
                        put("imagePath", ref)
                    }
                    imageFileName(receipt.imagePath)?.let { name ->
                        put("imageFileName", name)
                    }
                }
            )
        }
    }

    private fun receiptItemsToJsonArray(items: List<ReceiptItemEntity>): JSONArray = JSONArray().also { array ->
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("receiptId", item.receiptId)
                    put("nameRaw", item.nameRaw)
                    put("amount", item.amount)
                    put("categoryId", item.categoryId ?: JSONObject.NULL)
                    put("quantity", item.quantity ?: JSONObject.NULL)
                    put("unitPrice", item.unitPrice ?: JSONObject.NULL)
                    put("note", item.note)
                    put("rawLine", item.rawLine ?: JSONObject.NULL)
                    put("storeItemCode", item.storeItemCode ?: JSONObject.NULL)
                    put("taxType", item.taxType ?: JSONObject.NULL)
                }
            )
        }
    }

    private fun incomesToJsonArray(incomes: List<IncomeEntity>): JSONArray = JSONArray().also { array ->
        incomes.forEach { income ->
            array.put(
                JSONObject().apply {
                    put("id", income.id)
                    put("title", income.title)
                    put("amount", income.amount)
                    put("receivedAt", ResiMemoBackupDateCodec.formatEpochMillis(income.receivedAt))
                    put("categoryId", income.categoryId ?: JSONObject.NULL)
                    put("memo", income.memo)
                    put("createdAt", income.createdAt)
                    put("updatedAt", income.updatedAt)
                }
            )
        }
    }

    private fun settingsToJson(settings: ResiMemoBackupSettings): JSONObject = JSONObject().apply {
        put("monthStartDay", settings.monthStartDay)
        put("themeMode", settings.themeMode.storageValue)
    }

    private fun recurringTemplatesToJsonArray(
        templates: List<RecurringTemplateEntity>
    ): JSONArray = JSONArray().also { array ->
        templates.forEach { template ->
            array.put(
                JSONObject().apply {
                    put("id", template.id)
                    put("type", template.type)
                    put("title", template.title)
                    put("amount", template.amount)
                    put("categoryId", template.categoryId ?: JSONObject.NULL)
                    put("dayOfMonth", template.dayOfMonth)
                    put("memo", template.memo)
                    put("isActive", template.isActive)
                    put("createdAt", template.createdAt)
                    put("updatedAt", template.updatedAt)
                }
            )
        }
    }

    private fun recurringOccurrencesToJsonArray(
        occurrences: List<RecurringOccurrenceEntity>
    ): JSONArray = JSONArray().also { array ->
        occurrences.forEach { occurrence ->
            array.put(
                JSONObject().apply {
                    put("id", occurrence.id)
                    put("templateId", occurrence.templateId)
                    put("targetYearMonth", occurrence.targetYearMonth)
                    put("generatedReceiptId", occurrence.generatedReceiptId ?: JSONObject.NULL)
                    put("generatedIncomeId", occurrence.generatedIncomeId ?: JSONObject.NULL)
                    put("createdAt", occurrence.createdAt)
                }
            )
        }
    }

    private fun imageReference(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val name = File(path).name
        return "receipt_images/$name"
    }

    private fun imageFileName(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return File(path).name
    }
}
