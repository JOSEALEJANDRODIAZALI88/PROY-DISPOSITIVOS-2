package com.example.paceia.auth

import java.net.HttpURLConnection
import java.net.URL

data class HttpResp(val code: Int, val body: String, val networkError: String? = null) {
    val ok: Boolean get() = code in 200..299
    val isNetworkFailure: Boolean get() = networkError != null
}

object Http {
    fun request(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        contentType: String = "application/json"
    ): HttpResp {
        var conn: HttpURLConnection? = null
        return try {
            val c = URL(url).openConnection() as HttpURLConnection
            conn = c
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            for ((k, v) in headers) c.setRequestProperty(k, v)
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", contentType)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            HttpResp(code, stream?.bufferedReader()?.use { it.readText() } ?: "")
        } catch (e: Exception) {
            HttpResp(-1, "", e.message ?: "Sin conexión")
        } finally {
            conn?.disconnect()
        }
    }
}
