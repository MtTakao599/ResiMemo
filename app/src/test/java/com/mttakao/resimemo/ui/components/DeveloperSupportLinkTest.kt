package com.mttakao.resimemo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DeveloperSupportLinkTest {

    @Test
    fun supportUrl_isCorrect() {
        assertEquals(
            "https://mttakao599.github.io/SnapSwift-site/#support",
            DEVELOPER_SUPPORT_URL
        )
    }
}
