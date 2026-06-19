package com.mttakao.resimemo.domain.backup

/**
 * JSONバックアップのスキーマ定義。
 * 将来のZIP完全バックアップは別フォーマットとして追加可能（[HouseholdBackupFormat]）。
 */
object ResiMemoBackupSchema {
    const val CURRENT_VERSION = 2
    const val MIN_SUPPORTED_VERSION = 1
    const val APP_NAME = "ResiMemo"
    const val MIME_TYPE = "application/json"
    const val NOTE = "Receipt images are not included in this backup."
    const val IMAGES_NOT_INCLUDED_USER_MESSAGE = "レシート画像はこのバックアップには含まれません"

    const val KEY_SCHEMA_VERSION = "schemaVersion"
    const val KEY_APP_NAME = "appName"
    const val KEY_APP_VERSION = "appVersion"
    const val KEY_EXPORTED_AT = "exportedAt"
    const val KEY_NOTE = "note"
    const val KEY_CATEGORIES = "categories"
    const val KEY_RECEIPTS = "receipts"
    const val KEY_RECEIPT_ITEMS = "receiptItems"
    const val KEY_INCOMES = "incomes"
    const val KEY_SETTINGS = "settings"
    const val KEY_RECURRING_TEMPLATES = "recurringTemplates"
    const val KEY_RECURRING_OCCURRENCES = "recurringOccurrences"
}

enum class HouseholdBackupFormat {
    JSON,
    ZIP
}

const val FULL_BACKUP_MIME_TYPE = "application/zip"
