package com.pickspark.app.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.net.HttpURLConnection
import java.net.URL

object Net {
    private const val UA = "PickSpark/1.5 (Android)"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun getText(
        url: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15000,
        method: String = "GET",
        body: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "*/*")
            for ((k, v) in headers) setRequestProperty(k, v)
            instanceFollowRedirects = true
        }
        try {
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw RuntimeException("HTTP $code")
            text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun getJson(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 15000): JsonElement? {
        return try {
            val t = getText(url, headers, timeoutMs)
            json.parseToJsonElement(t)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun postJson(url: String, headers: Map<String, String>, body: String, timeoutMs: Int = 120000): String =
        getText(url, headers + mapOf("Content-Type" to "application/json"), timeoutMs, "POST", body)

    suspend fun ping(url: String, timeoutMs: Int = 2500): Boolean = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", UA)
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..499
        } catch (e: Exception) {
            false
        }
    }

    suspend fun downloadBytes(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 20000): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    setRequestProperty("User-Agent", UA)
                    instanceFollowRedirects = true
                }
                for ((k, v) in headers) conn.setRequestProperty(k, v)
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@withContext null
                }
                val bytes = conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                bytes
            } catch (e: Exception) {
                null
            }
        }
}
