package com.handemu.drive.core

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(
    val httpCode: Int,
    val errorCode: String?,
    val userMessage: String,
) : Exception(userMessage)

/**
 * 微盘服务端接口。全部走 https://drive.handemu.com。
 * 不引 OkHttp：这台机器要能稳定编出 APK，少一个依赖少一类坑。
 */
object Api {
    const val BASE = "https://drive.handemu.com"

    /** 登录后拿到的 demu_drive_token，请求时用 Cookie 头带上 */
    @Volatile
    var token: String? = null

    fun url(path: String): String = if (path.startsWith("http")) path else BASE + path

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun open(path: String, method: String): HttpURLConnection {
        val c = URL(url(path)).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15_000
        c.readTimeout = 45_000
        c.instanceFollowRedirects = false
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("User-Agent", "DemuDrive-Android/1.0.0")
        token?.let { c.setRequestProperty("Cookie", "demu_drive_token=$it") }
        return c
    }

    private fun readText(c: HttpURLConnection): String {
        val stream: InputStream = if (c.responseCode in 200..299) {
            c.inputStream ?: return ""
        } else {
            c.errorStream ?: return ""
        }
        return stream.use { s ->
            val buf = ByteArrayOutputStream()
            val tmp = ByteArray(16 * 1024)
            while (true) {
                val n = s.read(tmp)
                if (n <= 0) break
                buf.write(tmp, 0, n)
            }
            buf.toString("UTF-8")
        }
    }

    private fun parse(code: Int, text: String): JSONObject {
        val obj = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrElse { JSONObject() }
        if (code !in 200..299) {
            val msg = obj.optString("message").ifBlank {
                when (code) {
                    401 -> "登录状态失效，重新登录一下"
                    403 -> "没有权限"
                    404 -> "找不到了"
                    413 -> "空间不够了"
                    429 -> "操作太频繁，等会儿再试"
                    else -> "服务器返回 $code"
                }
            }
            throw ApiException(code, obj.optString("error").ifBlank { null }, msg)
        }
        return obj
    }

    fun request(
        path: String,
        method: String = "GET",
        body: ByteArray? = null,
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
    ): JSONObject {
        val c = open(path, method)
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", contentType)
            c.setFixedLengthStreamingMode(body.size)
            c.outputStream.use { it.write(body) }
        }
        val code = c.responseCode
        val text = readText(c)
        c.disconnect()
        return parse(code, text)
    }

    fun get(path: String): JSONObject = request(path, "GET")

    fun post(path: String, json: JSONObject? = null): JSONObject =
        request(path, "POST", json?.toString()?.toByteArray(Charsets.UTF_8) ?: ByteArray(0))

    fun patch(path: String, json: JSONObject): JSONObject =
        request(path, "PATCH", json.toString().toByteArray(Charsets.UTF_8))

    fun delete(path: String): JSONObject = request(path, "DELETE")

    /** 流式上传（分片 / COS 预签名 PUT），bodyProvider 每次调用重新读一遍 */
    fun putStream(
        path: String,
        length: Long,
        contentType: String?,
        bodyProvider: (java.io.OutputStream) -> Unit,
    ): Int {
        val c = open(path, "PUT")
        contentType?.let { c.setRequestProperty("Content-Type", it) }
        c.doOutput = true
        c.setFixedLengthStreamingMode(length)
        c.outputStream.use { bodyProvider(it) }
        val code = c.responseCode
        readText(c)
        c.disconnect()
        return code
    }

    /** 取原始字节流（缩略图 / 预览 / 下载），返回 (流, 长度)，调用方负责关闭 */
    fun stream(path: String): Pair<InputStream, Long> {
        val c = open(path, "GET")
        val code = c.responseCode
        if (code == 302 || code == 301) {
            val loc = c.getHeaderField("Location")
            c.disconnect()
            if (loc.isNullOrBlank()) throw ApiException(code, null, "下载地址无效")
            val c2 = URL(loc).openConnection() as HttpURLConnection
            c2.connectTimeout = 15_000
            c2.readTimeout = 60_000
            val c2code = c2.responseCode
            if (c2code !in 200..299) {
                c2.disconnect()
                throw ApiException(c2code, null, "下载失败（$c2code）")
            }
            return c2.inputStream to c2.contentLengthLong
        }
        if (code !in 200..299) {
            val text = readText(c)
            c.disconnect()
            val msg = runCatching { JSONObject(text).optString("message") }.getOrDefault("")
            throw ApiException(code, null, msg.ifBlank { "加载失败（$code）" })
        }
        return c.inputStream to c.contentLengthLong
    }

    /** 从 Set-Cookie 里抠出登录票据 */
    fun tokenFromCookie(headers: Map<String, List<String>>): String? {
        val raw = headers["set-cookie"] ?: headers["Set-Cookie"] ?: return null
        for (line in raw) {
            val m = Regex("demu_drive_token=([^;]+)").find(line)
            if (m != null) {
                val v = m.groupValues[1]
                if (v.isNotBlank()) return v
            }
        }
        return null
    }

    /** 登录接口要读 Set-Cookie，单独走一遍 */
    fun postWithCookie(path: String, json: JSONObject): Pair<JSONObject, String?> {
        val c = open(path, "POST")
        val body = json.toString().toByteArray(Charsets.UTF_8)
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.setFixedLengthStreamingMode(body.size)
        c.outputStream.use { it.write(body) }
        val code = c.responseCode
        val text = readText(c)
        val headers = c.headerFields ?: emptyMap()
        c.disconnect()
        return parse(code, text) to tokenFromCookie(headers)
    }
}
