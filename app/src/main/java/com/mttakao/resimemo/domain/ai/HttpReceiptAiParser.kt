package com.mttakao.resimemo.domain.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class HttpReceiptAiParser(
    private val endpointUrl: String,
    private val timeoutMillis: Int = DEFAULT_TIMEOUT_MILLIS,
    private val authToken: String = ""
) : ReceiptAiParser {

    override suspend fun parse(request: AiReceiptParseRequest): AiReceiptParseResponse =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlString = endpointUrl.trim()
                if (!EndpointUrlValidator.isValidHttpUrl(urlString)) {
                    throw ReceiptAiParserException(
                        "不正なURL",
                        MalformedURLException(urlString)
                    )
                }
                val url = URL(urlString)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = timeoutMillis
                    readTimeout = timeoutMillis
                    doOutput = true
                    buildRequestHeaders(authToken).forEach { (key, value) ->
                        setRequestProperty(key, value)
                    }
                }
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(request.toJson().toString())
                }
                val responseCode = connection.responseCode
                val stream = if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val body = stream?.let { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
                }.orEmpty()
                if (responseCode !in 200..299) {
                    throw ReceiptAiParserException("HTTP $responseCode: ${body.take(200)}")
                }
                if (body.isBlank()) {
                    throw ReceiptAiParserException("空のレスポンス")
                }
                parseResponseBody(body)
            } catch (e: ReceiptAiParserException) {
                throw e
            } catch (e: MalformedURLException) {
                throw ReceiptAiParserException("不正なURL: ${e.message}", e)
            } catch (e: UnknownHostException) {
                throw ReceiptAiParserException("ホスト不明: ${e.message}", e)
            } catch (e: SocketTimeoutException) {
                throw ReceiptAiParserException("通信タイムアウト: ${e.message}", e)
            } catch (e: IOException) {
                throw ReceiptAiParserException("通信失敗: ${e.message}", e)
            } catch (e: SecurityException) {
                throw ReceiptAiParserException("ネットワーク権限なし: ${e.message}", e)
            } catch (e: Exception) {
                throw ReceiptAiParserException(
                    "${e.javaClass.simpleName}: ${e.message ?: "通信失敗"}",
                    e
                )
            } finally {
                connection?.disconnect()
            }
        }

    private fun parseResponseBody(body: String): AiReceiptParseResponse {
        val trimmed = body.trim()
        return try {
            AiReceiptParseResponse.fromJsonString(trimmed)
        } catch (primary: Exception) {
            try {
                val jsonStart = trimmed.indexOf('{')
                val jsonEnd = trimmed.lastIndexOf('}')
                if (jsonStart >= 0 && jsonEnd > jsonStart) {
                    AiReceiptParseResponse.fromJson(JSONObject(trimmed.substring(jsonStart, jsonEnd + 1)))
                } else {
                    throw ReceiptAiParserException("JSON parse失敗", primary)
                }
            } catch (e: Exception) {
                throw ReceiptAiParserException("JSON parse失敗: ${e.message}", e)
            }
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 15_000
        const val AUTH_HEADER_NAME = "X-ResiMemo-Token"

        internal fun buildRequestHeaders(authToken: String): Map<String, String> =
            buildMap {
                put("Content-Type", "application/json; charset=utf-8")
                put("Accept", "application/json")
                authToken.trim().takeIf { it.isNotEmpty() }?.let { token ->
                    put(AUTH_HEADER_NAME, token)
                }
            }
    }
}
