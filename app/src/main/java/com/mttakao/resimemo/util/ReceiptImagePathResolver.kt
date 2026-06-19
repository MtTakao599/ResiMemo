package com.mttakao.resimemo.util

import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.domain.backup.ResiMemoBackupDocument
import java.io.File

object ReceiptImagePathResolver {

  const val RECEIPT_IMAGES_DIR_NAME = "receipt_images"

  fun receiptImagesDirectory(filesDir: File): File =
    File(filesDir, RECEIPT_IMAGES_DIR_NAME)

  fun resolveExistingImageFile(imagePath: String?, imagesDir: File): File? {
    if (imagePath.isNullOrBlank()) return null
    val direct = File(imagePath)
    if (direct.isAbsolute && direct.exists()) return direct
    val byName = File(imagesDir, direct.name)
    return byName.takeIf { it.exists() }
  }

  fun imageFileName(imagePath: String?): String? {
    if (imagePath.isNullOrBlank()) return null
    return File(imagePath).name
  }

  fun zipEntryName(imagePath: String?): String? =
    imageFileName(imagePath)?.let { "$RECEIPT_IMAGES_DIR_NAME/$it" }

  fun absolutePathForStoredImage(filesDir: File, imagePath: String?): String? {
    val name = imageFileName(imagePath) ?: return null
    val absolute = File(receiptImagesDirectory(filesDir), name).absolutePath
    return absolute.takeIf { File(it).exists() }
  }

  fun normalizeDocumentImagePaths(
    document: ResiMemoBackupDocument,
    filesDir: File
  ): ResiMemoBackupDocument {
    val receipts = document.receipts.map { receipt ->
      val absolute = imageFileName(receipt.imagePath)?.let { name ->
        File(receiptImagesDirectory(filesDir), name).absolutePath
      }
      receipt.copy(imagePath = absolute?.takeIf { File(it).exists() })
    }
    return document.copy(receipts = receipts)
  }

  fun collectReferencedImageNames(receipts: List<ReceiptEntity>): Set<String> =
    receipts.mapNotNull { imageFileName(it.imagePath) }.toSet()
}
