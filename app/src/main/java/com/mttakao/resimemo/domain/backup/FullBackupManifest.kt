package com.mttakao.resimemo.domain.backup

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class FullBackupManifest(
  val appName: String = ResiMemoBackupSchema.APP_NAME,
  val backupType: String = BACKUP_TYPE_FULL,
  val schemaVersion: Int = ResiMemoBackupSchema.CURRENT_VERSION,
  val appVersion: String,
  val exportedAt: String,
  val includesImages: Boolean = true,
  val receiptCount: Int,
  val receiptItemCount: Int,
  val incomeCount: Int,
  val categoryCount: Int,
  val imageCount: Int,
  val missingImageCount: Int,
  val missingImages: List<String> = emptyList()
) {
  fun toJson(): String = JSONObject().apply {
    put("appName", appName)
    put("backupType", backupType)
    put("schemaVersion", schemaVersion)
    put("appVersion", appVersion)
    put("exportedAt", exportedAt)
    put("includesImages", includesImages)
    put("receiptCount", receiptCount)
    put("receiptItemCount", receiptItemCount)
    put("incomeCount", incomeCount)
    put("categoryCount", categoryCount)
    put("imageCount", imageCount)
    put("missingImageCount", missingImageCount)
    put("missingImages", JSONArray(missingImages))
  }.toString(2)

  companion object {
    const val BACKUP_TYPE_FULL = "full"
    const val ZIP_ENTRY_MANIFEST = "manifest.json"
    const val ZIP_ENTRY_BACKUP_JSON = "backup.json"

    fun nowExportedAt(): String =
      Instant.now()
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    fun fromJson(json: String): FullBackupManifest? = runCatching {
      val obj = JSONObject(json)
      val missing = mutableListOf<String>()
      val missingArray = obj.optJSONArray("missingImages")
      if (missingArray != null) {
        for (i in 0 until missingArray.length()) {
          missing += missingArray.optString(i)
        }
      }
      FullBackupManifest(
        appName = obj.optString("appName", ResiMemoBackupSchema.APP_NAME),
        backupType = obj.optString("backupType", BACKUP_TYPE_FULL),
        schemaVersion = obj.optInt("schemaVersion", ResiMemoBackupSchema.CURRENT_VERSION),
        appVersion = obj.optString("appVersion", ""),
        exportedAt = obj.optString("exportedAt", ""),
        includesImages = obj.optBoolean("includesImages", true),
        receiptCount = obj.optInt("receiptCount", 0),
        receiptItemCount = obj.optInt("receiptItemCount", 0),
        incomeCount = obj.optInt("incomeCount", 0),
        categoryCount = obj.optInt("categoryCount", 0),
        imageCount = obj.optInt("imageCount", 0),
        missingImageCount = obj.optInt("missingImageCount", missing.size),
        missingImages = missing
      )
    }.getOrNull()
  }
}
