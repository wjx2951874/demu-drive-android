package com.handemu.drive.core

import com.demu.account.ui.DemuAccountException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Demu 账户服务（account.handemu.com）：登录、发码、资料、头像、邮箱、密码。
 * 与微盘共用同一份 JWT（同一 secret），所以盘登录拿到的票据这一层直接能用。
 */
object Account {
    const val AUTH = "https://account.handemu.com"

    private fun raw(method: String, path: String, body: JSONObject?, token: String?): Pair<Int, String> {
        var last: Pair<Int, String>? = null
        for (attempt in 1..4) {
            try {
                val conn = URL(AUTH + path).openConnection() as HttpURLConnection
                try {
                    if (method == "PATCH") {
                        // HttpURLConnection 不认 PATCH，反射塞进去（和课程表同一手法）
                        conn.requestMethod = "POST"
                        runCatching {
                            val f = HttpURLConnection::class.java.getDeclaredField("method")
                            f.isAccessible = true
                            f.set(conn, "PATCH")
                        }
                    } else {
                        conn.requestMethod = method
                    }
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 25_000
                    conn.setRequestProperty("Accept", "application/json")
                    conn.setRequestProperty("Content-Type", "application/json")
                    if (!token.isNullOrBlank()) conn.setRequestProperty("Authorization", "Bearer $token")
                    if (body != null) {
                        conn.doOutput = true
                        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    }
                    val code = conn.responseCode
                    val st = if (code in 200..299) conn.inputStream else conn.errorStream
                    val text = st?.bufferedReader()?.use { it.readText() } ?: ""
                    val r = code to text
                    if (code < 500) return r
                    last = r
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                last = -1 to (e.message ?: "网络异常")
            }
            if (attempt < 4) Thread.sleep(800L * attempt)
        }
        return last ?: (-1 to "网络错误")
    }

    /** 出错统一抛 [DemuAccountException]，共享账户 UI 会把 message 显示在表单里 */
    fun call(method: String, path: String, body: JSONObject? = null, token: String? = null): JSONObject {
        val (code, text) = raw(method, path, body, token)
        if (code in 200..299) {
            return runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        }
        if (code <= 0 || code >= 500) throw DemuAccountException("网络不太好，等会儿再试一次", code)
        val msg = runCatching {
            val o = JSONObject(text)
            o.optString("detail").ifBlank {
                o.optString("message").ifBlank { o.optString("error") }
            }
        }.getOrDefault("")
        throw DemuAccountException(msg.ifBlank { "请求失败（HTTP $code）" }, code)
    }
}
