package com.mttakao.resimemo.util

import android.content.Context
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import java.io.File

/**
 * CameraX 撮影 JPEG を、ギャラリー読み込みと同様に EXIF 補正して [ImageStorage] へ保存する。
 */
object ReceiptCameraImageSaver {

    fun saveFromCaptureFile(
        context: Context,
        captureFile: File,
        prefix: String = "camera_"
    ): Result<String> {
        return try {
            runCatching {
                require(captureFile.exists() && captureFile.length() > 0L) {
                    "capture file missing or empty"
                }
                val bytes = captureFile.readBytes()
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("decode failed")
                val orientation = readExifOrientation(captureFile)
                val oriented = ImageStorage.applyExifOrientation(decoded, orientation)
                if (oriented !== decoded) {
                    decoded.recycle()
                }
                try {
                    ImageStorage.saveReceiptBitmap(context, oriented, prefix = prefix)
                        ?: throw IllegalStateException("save failed")
                } finally {
                    oriented.recycle()
                }
            }
        } finally {
            captureFile.delete()
        }
    }

    internal fun readExifOrientation(file: File): Int = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
}
