package com.mttakao.resimemo.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptImageCropperTest {

    @Test
    fun cropRect_matchesGuideRatios() {
        val rect = ReceiptGuideSpec.cropRect(imageWidth = 1000, imageHeight = 2000)
        assertEquals(125, rect.left)
        assertEquals(300, rect.top)
        assertEquals(750, rect.width)
        assertEquals(1400, rect.height)
    }
}
