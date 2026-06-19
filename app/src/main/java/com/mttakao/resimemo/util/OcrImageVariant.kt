package com.mttakao.resimemo.util

import android.graphics.Bitmap

data class OcrImageVariant(
    val variantName: String,
    val bitmap: Bitmap,
    val note: String,
    val debugInfo: String = ""
)
