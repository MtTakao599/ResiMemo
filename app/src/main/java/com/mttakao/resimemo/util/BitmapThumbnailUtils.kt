package com.mttakao.resimemo.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlin.math.max

object BitmapThumbnailUtils {

    fun decodeThumbnail(path: String, maxSizePx: Int = 512): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val longestEdge = max(bounds.outWidth, bounds.outHeight)
        while (longestEdge / sampleSize > maxSizePx) {
            sampleSize *= 2
        }

        return BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        )
    }
}
