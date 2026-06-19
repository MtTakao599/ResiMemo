package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.util.ReceiptImagePathResolver
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object FullBackupZipExporter {

  data class ExportResult(
    val manifest: FullBackupManifest,
    val bytes: ByteArray
  )

  fun export(
    backupJson: String,
    receipts: List<ReceiptEntity>,
    receiptImagesDir: File,
    appVersion: String,
    receiptItemCount: Int,
    incomeCount: Int,
    categoryCount: Int
  ): ExportResult {
    val missingImages = mutableListOf<String>()
    var imageCount = 0
    val output = java.io.ByteArrayOutputStream()
    val manifest: FullBackupManifest
    ZipOutputStream(output).use { zip ->
      zip.putNextEntry(ZipEntry(FullBackupManifest.ZIP_ENTRY_BACKUP_JSON))
      zip.write(backupJson.toByteArray(Charsets.UTF_8))
      zip.closeEntry()

      val packedNames = mutableSetOf<String>()
      receipts.forEach { receipt ->
        val imageFile = ReceiptImagePathResolver.resolveExistingImageFile(
          receipt.imagePath,
          receiptImagesDir
        )
        val entryName = ReceiptImagePathResolver.zipEntryName(receipt.imagePath)
        if (imageFile != null && entryName != null && packedNames.add(imageFile.name)) {
          zip.putNextEntry(ZipEntry(entryName))
          imageFile.inputStream().use { input -> input.copyTo(zip) }
          zip.closeEntry()
          imageCount++
        } else if (!receipt.imagePath.isNullOrBlank()) {
          missingImages += receipt.imagePath
        }
      }

      val manifestValue = FullBackupManifest(
        appVersion = appVersion,
        exportedAt = FullBackupManifest.nowExportedAt(),
        receiptCount = receipts.size,
        receiptItemCount = receiptItemCount,
        incomeCount = incomeCount,
        categoryCount = categoryCount,
        imageCount = imageCount,
        missingImageCount = missingImages.size,
        missingImages = missingImages
      )
      manifest = manifestValue
      zip.putNextEntry(ZipEntry(FullBackupManifest.ZIP_ENTRY_MANIFEST))
      zip.write(manifestValue.toJson().toByteArray(Charsets.UTF_8))
      zip.closeEntry()
    }
    return ExportResult(manifest = manifest, output.toByteArray())
  }

  fun writeToStream(
    backupJson: String,
    receipts: List<ReceiptEntity>,
    receiptImagesDir: File,
    appVersion: String,
    receiptItemCount: Int,
    incomeCount: Int,
    categoryCount: Int,
    outputStream: OutputStream
  ): FullBackupManifest {
    val result = export(
      backupJson = backupJson,
      receipts = receipts,
      receiptImagesDir = receiptImagesDir,
      appVersion = appVersion,
      receiptItemCount = receiptItemCount,
      incomeCount = incomeCount,
      categoryCount = categoryCount
    )
    outputStream.write(result.bytes)
    return result.manifest
  }
}
