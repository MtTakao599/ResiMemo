package com.mttakao.resimemo.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class HttpReceiptAiParserTest {

    @Test
    fun buildRequestHeaders_includesAuthTokenWhenConfigured() {
        val headers = HttpReceiptAiParser.buildRequestHeaders("relay-secret")
        assertEquals("application/json; charset=utf-8", headers["Content-Type"])
        assertEquals("relay-secret", headers[HttpReceiptAiParser.AUTH_HEADER_NAME])
    }

    @Test
    fun buildRequestHeaders_omitsAuthTokenWhenBlank() {
        val headers = HttpReceiptAiParser.buildRequestHeaders("")
        assertFalse(headers.containsKey(HttpReceiptAiParser.AUTH_HEADER_NAME))
    }

    @Test
    fun endpointUrlValidator_rejectsInvalidUrls() {
        assertFalse(EndpointUrlValidator.isValidHttpUrl(""))
        assertFalse(EndpointUrlValidator.isValidHttpUrl("not-a-url"))
        assertFalse(EndpointUrlValidator.isValidHttpUrl("ftp://example.com"))
        assertTrue(EndpointUrlValidator.isValidHttpUrl("https://example.com/parse"))
        assertTrue(EndpointUrlValidator.isValidHttpUrl("http://127.0.0.1:8080/api"))
    }
}
