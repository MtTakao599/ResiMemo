package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.domain.settings.AppThemeMode
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object ResiMemoBackupParser {

    fun parse(json: String): BackupParseResult {
        val root = try {
            JSONObject(json)
        } catch (_: JSONException) {
            return BackupParseResult.InvalidJson
        }

        val schemaVersion = root.optInt(ResiMemoBackupSchema.KEY_SCHEMA_VERSION, -1)
        if (schemaVersion < ResiMemoBackupSchema.MIN_SUPPORTED_VERSION ||
            schemaVersion > ResiMemoBackupSchema.CURRENT_VERSION
        ) {
            return BackupParseResult.UnsupportedVersion
        }

        val appName = root.optString(ResiMemoBackupSchema.KEY_APP_NAME, "")
        if (!appName.equals(ResiMemoBackupSchema.APP_NAME, ignoreCase = true)) {
            return BackupParseResult.InvalidFormat
        }

        val exportedAt = root.optString(ResiMemoBackupSchema.KEY_EXPORTED_AT, "").trim()
        if (exportedAt.isEmpty()) {
            return BackupParseResult.InvalidFormat
        }

        val categoriesArray = root.optJSONArray(ResiMemoBackupSchema.KEY_CATEGORIES)
            ?: return BackupParseResult.InvalidFormat
        if (categoriesArray.length() == 0) {
            return BackupParseResult.InvalidFormat
        }

        val receiptsArray = root.optJSONArray(ResiMemoBackupSchema.KEY_RECEIPTS)
            ?: return BackupParseResult.InvalidFormat
        val receiptItemsArray = root.optJSONArray(ResiMemoBackupSchema.KEY_RECEIPT_ITEMS)
            ?: return BackupParseResult.InvalidFormat
        val incomesArray = root.optJSONArray(ResiMemoBackupSchema.KEY_INCOMES)
            ?: return BackupParseResult.InvalidFormat

        val categories = parseCategories(categoriesArray) ?: return BackupParseResult.InvalidFormat
        val categoryIds = categories.map { it.id }.toSet()
        if (!validateCategoryTree(categories, categoryIds)) {
            return BackupParseResult.InvalidFormat
        }

        val receipts = parseReceipts(receiptsArray) ?: return BackupParseResult.InvalidFormat
        val receiptIds = receipts.map { it.id }.toSet()

        val receiptItems = parseReceiptItems(receiptItemsArray, receiptIds, categoryIds)
            ?: return BackupParseResult.InvalidFormat

        val incomes = parseIncomes(incomesArray, categoryIds) ?: return BackupParseResult.InvalidFormat

        val recurringTemplates = parseRecurringTemplates(
            root.optJSONArray(ResiMemoBackupSchema.KEY_RECURRING_TEMPLATES),
            categoryIds
        ) ?: return BackupParseResult.InvalidFormat

        val templateIds = recurringTemplates.map { it.id }.toSet()
        val recurringOccurrences = parseRecurringOccurrences(
            root.optJSONArray(ResiMemoBackupSchema.KEY_RECURRING_OCCURRENCES),
            templateIds,
            receiptIds,
            incomes.map { it.id }.toSet()
        ) ?: return BackupParseResult.InvalidFormat

        val settings = parseSettings(root.optJSONObject(ResiMemoBackupSchema.KEY_SETTINGS))

        return BackupParseResult.Success(
            ResiMemoBackupDocument(
                schemaVersion = schemaVersion,
                appName = appName,
                appVersion = root.optString(ResiMemoBackupSchema.KEY_APP_VERSION, ""),
                exportedAt = exportedAt,
                categories = categories,
                receipts = receipts,
                receiptItems = receiptItems,
                incomes = incomes,
                recurringTemplates = recurringTemplates,
                recurringOccurrences = recurringOccurrences,
                settings = settings
            )
        )
    }

    private fun parseCategories(array: JSONArray): List<CategoryEntity>? {
        val categories = mutableListOf<CategoryEntity>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: return null
            val id = obj.optLong("id", -1)
            val name = obj.optString("name", "").trim()
            if (id <= 0 || name.isEmpty()) return null
            val parentId = obj.optNullableLong("parentId")
            val sortOrder = obj.optInt("sortOrder", 0)
            val isActive = when {
                obj.has("isActive") -> obj.optBoolean("isActive", true)
                obj.has("active") -> obj.optBoolean("active", true)
                else -> true
            }
            categories += CategoryEntity(
                id = id,
                name = name,
                parentId = parentId,
                sortOrder = sortOrder,
                isActive = isActive
            )
        }
        return categories
    }

    private fun validateCategoryTree(
        categories: List<CategoryEntity>,
        categoryIds: Set<Long>
    ): Boolean {
        return categories.all { category ->
            category.parentId == null || category.parentId in categoryIds
        }
    }

    private fun parseReceipts(array: JSONArray): List<ReceiptEntity>? {
        val receipts = mutableListOf<ReceiptEntity>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: return null
            val id = obj.optLong("id", -1)
            val storeName = obj.optString("storeName", "").trim()
            if (id <= 0 || storeName.isEmpty()) return null

            val purchasedAtRaw = obj.optString("purchasedAt", "").trim()
            val purchasedAt = if (purchasedAtRaw.isEmpty() || purchasedAtRaw == "null") {
                null
            } else {
                ResiMemoBackupDateCodec.parseToEpochMillis(purchasedAtRaw) ?: return null
            }

            val totalAmount = obj.optIntAmount("totalAmount", "total") ?: return null
            val taxAmount = obj.optNullableInt("taxAmount")
            val note = obj.optString("note", obj.optString("memo", ""))
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val updatedAt = obj.optLong("updatedAt", createdAt)
            val imagePath = obj.optString("imagePath", "").trim().ifEmpty { null }

            receipts += ReceiptEntity(
                id = id,
                storeId = null,
                storeName = storeName,
                purchasedAt = purchasedAt,
                totalAmount = totalAmount,
                taxAmount = taxAmount,
                imagePath = imagePath,
                note = note,
                createdAt = createdAt,
                updatedAt = updatedAt
            )
        }
        return receipts
    }

    private fun parseReceiptItems(
        array: JSONArray,
        receiptIds: Set<Long>,
        categoryIds: Set<Long>
    ): List<ReceiptItemEntity>? {
        val items = mutableListOf<ReceiptItemEntity>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: return null
            val id = obj.optLong("id", -1)
            val receiptId = obj.optLong("receiptId", -1)
            val nameRaw = obj.optString("nameRaw", obj.optString("name", "")).trim()
            if (id <= 0 || receiptId <= 0 || nameRaw.isEmpty()) return null
            if (receiptId !in receiptIds) return null

            val amount = obj.optIntAmount("amount") ?: return null
            val categoryId = obj.optNullableLong("categoryId")?.takeIf { it in categoryIds }

            items += ReceiptItemEntity(
                id = id,
                receiptId = receiptId,
                productId = null,
                categoryId = categoryId,
                nameRaw = nameRaw,
                amount = amount,
                quantity = obj.optNullableDouble("quantity"),
                unitPrice = obj.optNullableDouble("unitPrice"),
                note = obj.optString("note", ""),
                rawLine = obj.optNullableString("rawLine"),
                storeItemCode = obj.optNullableString("storeItemCode"),
                taxType = obj.optNullableString("taxType")
            )
        }
        return items
    }

    private fun parseIncomes(
        array: JSONArray,
        categoryIds: Set<Long>
    ): List<IncomeEntity>? {
        val incomes = mutableListOf<IncomeEntity>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: return null
            val id = obj.optLong("id", -1)
            val title = obj.optString("title", "").trim()
            if (id <= 0 || title.isEmpty()) return null

            val amount = obj.optIntAmount("amount") ?: return null
            val receivedAtRaw = obj.optString("receivedAt", "").trim()
            val receivedAt = ResiMemoBackupDateCodec.parseToEpochMillis(receivedAtRaw) ?: return null
            val categoryId = obj.optNullableLong("categoryId")?.takeIf { it in categoryIds }
            val memo = obj.optString("memo", "")
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val updatedAt = obj.optLong("updatedAt", createdAt)

            incomes += IncomeEntity(
                id = id,
                title = title,
                amount = amount,
                receivedAt = receivedAt,
                categoryId = categoryId,
                memo = memo,
                createdAt = createdAt,
                updatedAt = updatedAt
            )
        }
        return incomes
    }

    private fun parseRecurringTemplates(
        array: JSONArray?,
        categoryIds: Set<Long>
    ): List<RecurringTemplateEntity>? {
        if (array == null) return emptyList()
        val templates = mutableListOf<RecurringTemplateEntity>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: return null
            val id = obj.optLong("id", -1)
            val type = obj.optString("type", "").trim()
            val title = obj.optString("title", "").trim()
            if (id <= 0 || title.isEmpty()) return null
            if (type != "expense" && type != "income") return null

            val amount = obj.optIntAmount("amount") ?: return null
            val dayOfMonth = obj.optInt("dayOfMonth", -1)
            if (dayOfMonth !in 1..31) return null

            val categoryId = obj.optNullableLong("categoryId")?.takeIf { it in categoryIds }
            val memo = obj.optString("memo", "")
            val isActive = obj.optBoolean("isActive", true)
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val updatedAt = obj.optLong("updatedAt", createdAt)

            templates += RecurringTemplateEntity(
                id = id,
                type = type,
                title = title,
                amount = amount,
                categoryId = categoryId,
                dayOfMonth = dayOfMonth,
                memo = memo,
                isActive = isActive,
                createdAt = createdAt,
                updatedAt = updatedAt
            )
        }
        return templates
    }

    private fun parseRecurringOccurrences(
        array: JSONArray?,
        templateIds: Set<Long>,
        receiptIds: Set<Long>,
        incomeIds: Set<Long>
    ): List<RecurringOccurrenceEntity>? {
        if (array == null) return emptyList()
        val occurrences = mutableListOf<RecurringOccurrenceEntity>()
        val seenKeys = mutableSetOf<Pair<Long, String>>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: return null
            val id = obj.optLong("id", -1)
            val templateId = obj.optLong("templateId", -1)
            val targetYearMonth = obj.optString("targetYearMonth", "").trim()
            if (id <= 0 || templateId <= 0 || targetYearMonth.isEmpty()) return null
            if (templateId !in templateIds) return null
            val key = templateId to targetYearMonth
            if (key in seenKeys) return null
            seenKeys += key

            val generatedReceiptId = obj.optNullableLong("generatedReceiptId")
                ?.takeIf { it in receiptIds }
            val generatedIncomeId = obj.optNullableLong("generatedIncomeId")
                ?.takeIf { it in incomeIds }
            if (generatedReceiptId == null && generatedIncomeId == null) return null

            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            occurrences += RecurringOccurrenceEntity(
                id = id,
                templateId = templateId,
                targetYearMonth = targetYearMonth,
                generatedReceiptId = generatedReceiptId,
                generatedIncomeId = generatedIncomeId,
                createdAt = createdAt
            )
        }
        return occurrences
    }

    private fun parseSettings(obj: JSONObject?): ResiMemoBackupSettings {
        if (obj == null) {
            return ResiMemoBackupSettings()
        }
        val monthStartDay = MonthlyPeriodCalculator.sanitizeMonthStartDay(
            obj.optInt("monthStartDay", ResiMemoBackupSettings.DEFAULT_MONTH_START_DAY)
        )
        val themeMode = if (obj.has("themeMode") && !obj.isNull("themeMode")) {
            AppThemeMode.fromStorage(obj.getString("themeMode"))
        } else {
            AppThemeMode.DEFAULT
        }
        return ResiMemoBackupSettings(monthStartDay = monthStartDay, themeMode = themeMode)
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key)
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        if (opt(key) !is Number) return null
        return optInt(key)
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        if (opt(key) !is Number) return null
        return optDouble(key)
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "").trim()
        return value.ifEmpty { null }
    }

    private fun JSONObject.optIntAmount(vararg keys: String): Int? {
        for (key in keys) {
            if (!has(key) || isNull(key)) continue
            val value = opt(key)
            if (value !is Number) return null
            return optInt(key)
        }
        return null
    }
}
