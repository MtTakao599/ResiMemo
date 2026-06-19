package com.mttakao.resimemo.util

/**
 * 撮影ガイド枠と OCR トリミングで共通の領域比率。
 * プレビュー上の枠と切り出し領域を一致させる。
 */
object ReceiptGuideSpec {
    const val WIDTH_RATIO = 0.75f
    const val HEIGHT_RATIO = 0.70f
    const val CORNER_RADIUS_DP = 16f

    fun cropRect(imageWidth: Int, imageHeight: Int): CropRect {
        val cropW = (imageWidth * WIDTH_RATIO).toInt().coerceIn(1, imageWidth)
        val cropH = (imageHeight * HEIGHT_RATIO).toInt().coerceIn(1, imageHeight)
        val left = ((imageWidth - cropW) / 2f).toInt().coerceIn(0, imageWidth - cropW)
        val top = ((imageHeight - cropH) / 2f).toInt().coerceIn(0, imageHeight - cropH)
        return CropRect(left, top, cropW, cropH)
    }

    data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)
}
