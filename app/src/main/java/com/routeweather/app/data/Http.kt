package com.routeweather.app.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Minimal HTTP GET. No API keys, no accounts: every service used by the app is a free, open
 * public endpoint. Each call site passes several mirrors so one server going down is not fatal.
 */
object Http {
    private const val USER_AGENT = "RouteWeather/1.0 (Android; personal non-commercial app)"

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun get(url: String, readTimeoutMs: Int = 45_000): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = readTimeoutMs
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw HttpException(code, body.take(300))
            return body
        } finally {
            conn.disconnect()
        }
    }

    /** Tries each URL in order and returns the first successful body. */
    fun getFirst(urls: List<String>, readTimeoutMs: Int = 45_000): String {
        var last: Exception? = null
        for (u in urls) {
            for (attempt in 0..1) {
                try {
                    return get(u, readTimeoutMs)
                } catch (e: HttpException) {
                    last = e
                    // 4xx (other than rate limit) won't get better by retrying the same server
                    if (e.code in 400..499 && e.code != 429) break
                } catch (e: IOException) {
                    last = e
                }
                if (attempt == 0) Thread.sleep(600)
            }
        }
        throw last ?: IOException("No servers configured")
    }
}

class HttpException(val code: Int, body: String) : IOException("HTTP $code: $body")
