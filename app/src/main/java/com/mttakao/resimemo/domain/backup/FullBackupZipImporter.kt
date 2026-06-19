package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.util.ReceiptImagePathResolver
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class FullBackupZipPayload(
  val document: ResiMemoBackupDocument,
  val manifest: FullBackupManifest?
)

object FullBackupZipImporter {

  fun isZip(bytes: ByteArray): Boolean =
    bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

  fun parse(bytes: ByteArray): FullBackupParseResult {
    if (!isZip(bytes)) return FullBackupParseResult.InvalidZip
    var backupJson: String? = null
    var manifest: FullBackupManifest? = null
    ZipInputStream(bytes.inputStream()).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        val content = zip.readBytes()
        when (entry.name) {
          FullBackupManifest.ZIP_ENTRY_BACKUP_JSON ->
            backupJson = content.toString(Charsets.UTF_8)
          FullBackupManifest.ZIP_ENTRY_MANIFEST ->
            manifest = FullBackupManifest.fromJson(content.toString(Charsets.UTF_8))
        }
        zip.closeEntry()
        entry = zip.nextEntry
      }
    }
    val json = backupJson ?: return FullBackupParseResult.InvalidZip
    return when (val parsed = ResiMemoBackupParser.parse(json)) {
      is BackupParseResult.Success -> FullBackupParseResult.Success(
        FullBackupZipPayload(document = parsed.document, manifest = manifest)
      )
      BackupParseResult.InvalidJson -> FullBackupParseResult.InvalidBackupJson
      BackupParseResult.UnsupportedVersion -> FullBackupParseResult.UnsupportedVersion
      BackupParseResult.InvalidFormat -> FullBackupParseResult.InvalidBackupJson
    }
  }

  fun extractImages(
    bytes: ByteArray,
    filesDir: File
  ): Int {
    val imagesDir = ReceiptImagePathResolver.receiptImagesDirectory(filesDir).apply { mkdirs() }
    var count = 0
    ZipInputStream(bytes.inputStream()).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        if (!entry.isDirectory && entry.name.startsWith("${ReceiptImagePathResolver.RECEIPT_IMAGES_DIR_NAME}/")) {
          val outFile = File(imagesDir, File(entry.name).name)
          outFile.outputStream().use { output -> zip.copyTo(output) }
          count++
        }
        zip.closeEntry()
        entry = zip.nextEntry
      }
    }
    return count
  }

  fun readStream(inputStream: InputStream): ByteArray = inputStream.use { it.readBytes() }
}

sealed class FullBackupParseResult {
  data class Success(val payload: FullBackupZipPayload) : FullBackupParseResult()
  data object InvalidZip : FullBackupParseResult()
  data object InvalidBackupJson : FullBackupParseResult()
  data object UnsupportedVersion : FullBackupParseResult()
}
