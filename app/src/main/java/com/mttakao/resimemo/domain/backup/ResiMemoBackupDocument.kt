package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity

data class ResiMemoBackupDocument(
    val schemaVersion: Int,
    val appName: String,
    val appVersion: String,
    val exportedAt: String,
    val categories: List<CategoryEntity>,
    val receipts: List<ReceiptEntity>,
    val receiptItems: List<ReceiptItemEntity>,
    val incomes: List<IncomeEntity>,
    val recurringTemplates: List<RecurringTemplateEntity> = emptyList(),
    val recurringOccurrences: List<RecurringOccurrenceEntity> = emptyList(),
    val settings: ResiMemoBackupSettings
)

data class BackupPreview(
    val exportedAt: String,
    val appVersion: String,
    val receiptCount: Int,
    val itemCount: Int,
    val incomeCount: Int,
    val categoryCount: Int,
    val recurringTemplateCount: Int = 0,
    val recurringOccurrenceCount: Int = 0,
    val includesImages: Boolean = false,
    val imageCount: Int = 0,
    val missingImageCount: Int = 0
) {
    companion object {
        fun from(
            document: ResiMemoBackupDocument,
            manifest: FullBackupManifest? = null
        ): BackupPreview = BackupPreview(
            exportedAt = document.exportedAt,
            appVersion = document.appVersion,
            receiptCount = document.receipts.size,
            itemCount = document.receiptItems.size,
            incomeCount = document.incomes.size,
            categoryCount = document.categories.size,
            recurringTemplateCount = document.recurringTemplates.size,
            recurringOccurrenceCount = document.recurringOccurrences.size,
            includesImages = manifest?.includesImages == true,
            imageCount = manifest?.imageCount ?: 0,
            missingImageCount = manifest?.missingImageCount ?: 0
        )
    }
}

sealed class BackupParseResult {
    data class Success(val document: ResiMemoBackupDocument) : BackupParseResult()
    data object InvalidJson : BackupParseResult()
    data object UnsupportedVersion : BackupParseResult()
    data object InvalidFormat : BackupParseResult()
}
