package com.handemu.drive.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** 业务层：把服务端接口包成 App 好用的形状。全部在 IO 线程执行。 */
object Repo {

    private fun itemOf(o: JSONObject): DriveItem = DriveItem(
        id = o.optString("id"),
        name = o.optString("name"),
        kind = o.optString("kind", "file"),
        size = o.optLong("size"),
        mime = o.optString("mime"),
        parentId = if (o.isNull("parentId")) null else o.optString("parentId").ifBlank { null },
        starred = o.optBoolean("starred"),
        updatedAt = o.optLong("updatedAt"),
        trashedAt = if (o.isNull("trashedAt")) null else o.optLong("trashedAt"),
        refs = o.optInt("refs"),
    )

    private fun itemsOf(a: JSONArray?): List<DriveItem> {
        if (a == null) return emptyList()
        val out = ArrayList<DriveItem>(a.length())
        for (i in 0 until a.length()) out.add(itemOf(a.getJSONObject(i)))
        return out
    }

    private fun quotaOf(o: JSONObject): Quota = Quota(
        spaceUsed = o.optLong("spaceUsed"),
        spaceLimit = o.optLong("spaceLimit", 5L * 1024 * 1024 * 1024),
        monthUsed = o.optLong("monthUsed"),
        monthLimit = o.optLong("monthLimit", 3L * 1024 * 1024 * 1024),
    )

    // ---------------- 账号 ----------------

    suspend fun login(identifier: String, password: String): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().put("identifier", identifier).put("password", password)
        val (res, cookie) = Api.postWithCookie("/api/auth/login", body)
        cookie?.let { Store.token = it }
        if (Store.token.isNullOrBlank()) throw ApiException(401, null, "登录成功但没拿到票据，重试一次")
        val u = res.optJSONObject("user") ?: JSONObject()
        Store.uid = u.optString("id")
        Store.nickname = u.optString("nickname")
        Store.email = u.optString("email").ifBlank { identifier }
        res
    }

    suspend fun sendCode(email: String): String = withContext(Dispatchers.IO) {
        val r = Api.post("/api/auth/register/send-code", JSONObject().put("email", email))
        r.optString("message").ifBlank { "验证码已发到邮箱" }
    }

    suspend fun register(email: String, code: String, username: String, password: String): JSONObject =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("email", email).put("code", code)
                .put("username", username).put("password", password)
            val (res, cookie) = Api.postWithCookie("/api/auth/register", body)
            cookie?.let { Store.token = it }
            val u = res.optJSONObject("user")
            if (u != null) {
                Store.uid = u.optString("id")
                Store.nickname = u.optString("nickname")
                Store.email = u.optString("email").ifBlank { email }
            }
            res
        }

    suspend fun forgotCode(identifier: String): String = withContext(Dispatchers.IO) {
        val r = Api.post("/api/auth/forgot-code", JSONObject().put("identifier", identifier))
        r.optString("message").ifBlank { "验证码已发到绑定邮箱" }
    }

    suspend fun resetPassword(identifier: String, code: String, password: String): JSONObject =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("identifier", identifier).put("code", code).put("password", password)
            val (res, cookie) = Api.postWithCookie("/api/auth/reset-password", body)
            cookie?.let { Store.token = it }
            res
        }

    /** 首屏一次拿全：是否已启用、账号、配额 */
    suspend fun session(): MeInfo = withContext(Dispatchers.IO) {
        val r = Api.get("/api/auth/session")
        val u = r.optJSONObject("user") ?: JSONObject()
        if (!Store.nickname.isBlank()) { /* 保留本地头像信息 */ }
        Store.uid = u.optString("id", Store.uid)
        if (u.optString("nickname").isNotBlank()) Store.nickname = u.optString("nickname")
        if (u.optString("email").isNotBlank()) Store.email = u.optString("email")
        Store.avatar = u.optString("avatar")
        val q = quotaOf(r.optJSONObject("quota") ?: JSONObject())
        MeInfo(
            enabled = r.optBoolean("enabled", false),
            uid = Store.uid,
            nickname = Store.nickname,
            email = Store.email,
            quota = q,
        )
    }

    /** 显式启用本服务（第一次进微盘才建用户与配额） */
    suspend fun enable(): MeInfo = withContext(Dispatchers.IO) {
        Api.post("/api/auth/enable", JSONObject())
        session()
    }

    suspend fun me(): MeInfo = withContext(Dispatchers.IO) {
        val r = Api.get("/api/me")
        val u = r.optJSONObject("user") ?: JSONObject()
        val stats = r.optJSONObject("stats") ?: JSONObject()
        val q = quotaOf(r.optJSONObject("quota") ?: JSONObject())
        MeInfo(
            enabled = r.optBoolean("enabled", true),
            uid = u.optString("id", Store.uid),
            nickname = u.optString("nickname", Store.nickname),
            email = u.optString("email", Store.email),
            quota = q,
            fileCount = stats.optInt("fileCount"),
            folderCount = stats.optInt("folderCount"),
        )
    }

    suspend fun logout() {
        withContext(Dispatchers.IO) { runCatching { Api.post("/api/auth/logout", JSONObject()) } }
        Store.clearLogin()
    }

    // ---------------- 文件 ----------------

    suspend fun ls(parent: String?, q: String = ""): LsResult = withContext(Dispatchers.IO) {
        val sb = StringBuilder("/api/drive/ls?")
        if (!parent.isNullOrBlank()) sb.append("parent=${Api.enc(parent)}&")
        if (q.isNotBlank()) sb.append("q=${Api.enc(q)}&")
        val r = Api.get(sb.toString())
        val crumbsJson = r.optJSONArray("breadcrumb")
        val crumbs = ArrayList<Crumb>()
        if (crumbsJson != null) {
            for (i in 0 until crumbsJson.length()) {
                val c = crumbsJson.getJSONObject(i)
                crumbs.add(Crumb(c.optString("id"), c.optString("name")))
            }
        }
        LsResult(
            parentId = if (r.isNull("parentId")) null else r.optString("parentId"),
            crumbs = crumbs,
            items = itemsOf(r.optJSONArray("items")),
        )
    }

    suspend fun starred(): List<DriveItem> = withContext(Dispatchers.IO) {
        itemsOf(Api.get("/api/drive/starred").optJSONArray("items"))
    }

    suspend fun recent(): List<DriveItem> = withContext(Dispatchers.IO) {
        itemsOf(Api.get("/api/drive/recent").optJSONArray("items"))
    }

    suspend fun trash(): List<DriveItem> = withContext(Dispatchers.IO) {
        itemsOf(Api.get("/api/drive/trash").optJSONArray("items"))
    }

    suspend fun mkdir(parent: String?, name: String): DriveItem = withContext(Dispatchers.IO) {
        val body = JSONObject().put("name", name)
        if (parent != null) body.put("parentId", parent)
        val r = Api.post("/api/drive/folder", body)
        itemOf(r.optJSONObject("node") ?: JSONObject())
    }

    suspend fun rename(id: String, name: String) {
        withContext(Dispatchers.IO) { Api.patch("/api/drive/node/$id", JSONObject().put("name", name)) }
    }

    suspend fun move(ids: List<String>, targetId: String?) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("ids", JSONArray(ids))
            if (targetId != null) body.put("targetId", targetId)
            Api.post("/api/drive/move", body)
        }
    }

    suspend fun copy(ids: List<String>, targetId: String?) {
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("ids", JSONArray(ids))
            if (targetId != null) body.put("targetId", targetId)
            Api.post("/api/drive/copy", body)
        }
    }

    suspend fun toTrash(ids: List<String>) {
        withContext(Dispatchers.IO) {
            for (id in ids) Api.delete("/api/drive/node/$id")
        }
    }

    suspend fun restore(ids: List<String>) {
        withContext(Dispatchers.IO) {
            Api.post("/api/drive/trash/restore", JSONObject().put("ids", JSONArray(ids)))
        }
    }

    suspend fun purge(ids: List<String>): JSONObject = withContext(Dispatchers.IO) {
        Api.post("/api/drive/purge", JSONObject().put("ids", JSONArray(ids)))
    }

    suspend fun clearTrash(): JSONObject = withContext(Dispatchers.IO) {
        Api.delete("/api/drive/trash")
    }

    suspend fun star(ids: List<String>, on: Boolean) {
        withContext(Dispatchers.IO) {
            Api.post("/api/drive/star", JSONObject().put("ids", JSONArray(ids)).put("starred", on))
        }
    }

    // ---------------- 分享 ----------------

    suspend fun shares(): List<ShareItem> = withContext(Dispatchers.IO) {
        val arr = Api.get("/api/share").optJSONArray("items") ?: JSONArray()
        val out = ArrayList<ShareItem>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            out.add(
                ShareItem(
                    id = s.optString("id"),
                    token = s.optString("token"),
                    url = s.optString("url"),
                    nodeName = s.optString("nodeName"),
                    hasPassword = s.optBoolean("hasPassword"),
                    sponsor = s.optBoolean("sponsor"),
                    expiresAt = if (s.isNull("expiresAt")) null else s.optLong("expiresAt"),
                    maxDownloads = s.optInt("maxDownloads"),
                    downloads = s.optInt("downloads"),
                    views = s.optInt("views"),
                    revoked = s.optBoolean("revoked"),
                )
            )
        }
        out
    }

    suspend fun createShare(
        nodeId: String,
        expiresDays: Int,
        maxDownloads: Int,
        usePassword: Boolean,
        password: String,
        sponsor: Boolean,
    ): ShareItem = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("nodeId", nodeId)
            .put("expiresDays", expiresDays)
            .put("maxDownloads", maxDownloads)
            .put("usePassword", usePassword)
            .put("password", password)
            .put("sponsor", sponsor)
        val r = Api.post("/api/share", body)
        val s = r.optJSONObject("share") ?: JSONObject()
        ShareItem(
            id = s.optString("id"),
            token = s.optString("token"),
            url = s.optString("url"),
            nodeName = s.optString("nodeName"),
            hasPassword = s.optBoolean("hasPassword"),
            sponsor = s.optBoolean("sponsor"),
            expiresAt = if (s.isNull("expiresAt")) null else s.optLong("expiresAt"),
            maxDownloads = s.optInt("maxDownloads"),
            downloads = s.optInt("downloads"),
            views = s.optInt("views"),
            revoked = s.optBoolean("revoked"),
        )
    }

    suspend fun revokeShare(id: String) {
        withContext(Dispatchers.IO) { Api.delete("/api/share/$id") }
    }

    // ---------------- 应用专用密码（WebDAV） ----------------

    data class DavState(val enabled: Boolean, val account: String, val url: String)

    suspend fun davState(): DavState = withContext(Dispatchers.IO) {
        val r = Api.get("/api/dav")
        DavState(
            enabled = r.optBoolean("enabled"),
            account = r.optString("account"),
            url = r.optString("url"),
        )
    }

    /** 生成专属码：明文只返回这一次 */
    suspend fun davCreate(): Pair<String, String> = withContext(Dispatchers.IO) {
        val r = Api.post("/api/dav", JSONObject())
        r.optString("password") to r.optString("account")
    }

    suspend fun davDelete() {
        withContext(Dispatchers.IO) { Api.delete("/api/dav") }
    }

    fun shareLink(token: String): String = "https://drive.handemu.com/s/$token"
}
