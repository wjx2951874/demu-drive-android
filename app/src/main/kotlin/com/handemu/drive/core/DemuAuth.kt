package com.handemu.drive.core

import com.demu.account.ui.DemuAccountApi
import com.demu.account.ui.DemuAccountException
import com.demu.account.ui.DemuProfile
import com.demu.account.ui.DemuSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * 把共享账户库的 [DemuAccountApi] 接到 Demu 账户服务。
 * - 登录 / 注册 / 发码 / 忘记密码：走盘服务（和网页端同一套 Cookie 登录，登录完盘这边立即可用）
 * - 资料 / 头像 / 邮箱 / 密码：走 account.handemu.com（Bearer 同一张票据）
 */
class DemuAuthAdapter(
    private val tokenProvider: () -> String? = { Store.token },
    private val onTokenUpdated: (String) -> Unit = { Store.token = it },
    private val onProfileChanged: (DemuProfile) -> Unit = {},
) : DemuAccountApi {

    private fun token(): String =
        tokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw DemuAccountException("登录状态失效了，重新登录一下", 401)

    private fun profileOf(o: JSONObject): DemuProfile = DemuProfile(
        id = o.optInt("id", o.optString("id").toIntOrNull() ?: 0),
        email = o.optString("email"),
        username = o.optString("username"),
        nickname = o.optString("nickname"),
        avatarUrl = o.optString("avatar").ifBlank { o.optString("avatarUrl") },
        avatarPrevious = o.optString("avatar_previous").takeIf { it.isNotBlank() },
        createdAt = o.optString("created_at").ifBlank { o.optString("createdAt") },
    ).also(onProfileChanged)

    private fun sessionOf(token: String, o: JSONObject): DemuSession = DemuSession(
        token = token,
        email = o.optString("email"),
        username = o.optString("username"),
        nickname = o.optString("nickname"),
    )

    // ---------------- 认证 ----------------

    override suspend fun login(identifier: String, password: String): DemuSession =
        withContext(Dispatchers.IO) {
            val r = Repo.login(identifier, password)
            val t = token()
            val u = r.optJSONObject("user") ?: JSONObject()
            DemuSession(
                token = t,
                email = u.optString("email").ifBlank { Store.email },
                username = u.optString("username"),
                nickname = u.optString("nickname"),
            )
        }

    override suspend fun sendCode(email: String) {
        withContext(Dispatchers.IO) { Repo.sendCode(email) }
    }

    override suspend fun register(
        email: String,
        password: String,
        username: String,
        code: String,
        nickname: String,
    ): DemuSession = withContext(Dispatchers.IO) {
        Repo.register(email, code, username, password)
        if (nickname.isNotBlank()) {
            runCatching { updateNickname(nickname) }
        }
        DemuSession(
            token = token(),
            email = email,
            username = username,
            nickname = nickname.ifBlank { username },
        )
    }

    override suspend fun forgotCode(identifier: String): String =
        withContext(Dispatchers.IO) { Repo.forgotCode(identifier) }

    override suspend fun resetPassword(identifier: String, code: String, password: String): DemuSession =
        withContext(Dispatchers.IO) {
            Repo.resetPassword(identifier, code, password)
            DemuSession(token = token(), email = if (identifier.contains("@")) identifier else "", username = if (identifier.contains("@")) "" else identifier)
        }

    override suspend fun checkUsername(username: String): Boolean = withContext(Dispatchers.IO) {
        val r = runCatching {
            Account.call("POST", "/api/auth/check-username", JSONObject().put("username", username.trim()))
        }
        val available = r.getOrNull()?.optBoolean("available", false) == true
        if (available) true
        else throw DemuAccountException("这个用户名被人占了，换一个", 409)
    }

    override suspend fun checkCode(email: String, code: String) {
        withContext(Dispatchers.IO) {
            val r = runCatching {
                Account.call("POST", "/api/auth/check-code", JSONObject().put("email", email.trim()).put("code", code.trim()))
            }
            // 老版本 Worker 没有这个端点（404）就当通过，真正提交时还会再校验一次
            r.getOrElse { e -> if (e is DemuAccountException && e.status == 404) return@getOrElse JSONObject() else throw e }
        }
    }

    // ---------------- 资料 / 头像 ----------------

    override suspend fun me(): DemuProfile = withContext(Dispatchers.IO) {
        profileOf(Account.call("GET", "/api/auth/me", null, token()))
    }

    override suspend fun updateNickname(nickname: String): DemuProfile = withContext(Dispatchers.IO) {
        profileOf(Account.call("PATCH", "/api/auth/profile", JSONObject().put("nickname", nickname.trim()), token()))
    }

    override suspend fun updateAvatar(dataUrl: String?): DemuProfile = withContext(Dispatchers.IO) {
        val body = JSONObject()
        body.put("avatar", dataUrl ?: JSONObject.NULL)
        profileOf(Account.call("PATCH", "/api/auth/profile", body, token()))
    }

    override suspend fun restoreAvatar(): DemuProfile = withContext(Dispatchers.IO) {
        profileOf(Account.call("PATCH", "/api/auth/profile", JSONObject().put("restore_avatar", true), token()))
    }

    // ---------------- 邮箱 / 密码 ----------------

    override suspend fun sendChangeEmailCode(target: String, newEmail: String): String =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("target", target)
            if (newEmail.isNotBlank()) body.put("email", newEmail)
            val r = Account.call("POST", "/api/auth/change-email/send-code", body, token())
            r.optString("message").ifBlank { "验证码已发送" }
        }

    override suspend fun changeEmail(oldCode: String, newCode: String, newEmail: String): DemuProfile =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("old_code", oldCode.trim())
                .put("new_code", newCode.trim())
                .put("email", newEmail.trim())
            profileOf(Account.call("POST", "/api/auth/change-email", body, token()))
        }

    override suspend fun changePassword(oldPassword: String, newPassword: String): DemuSession =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("old_password", oldPassword).put("new_password", newPassword)
            val r = Account.call("POST", "/api/auth/change-password", body, token())
            val t = r.optString("token").ifBlank { token() }
            onTokenUpdated(t)
            sessionOf(t, r)
        }

    override suspend fun sendResetCode(): String = withContext(Dispatchers.IO) {
        val r = Account.call("POST", "/api/auth/send-reset-code", JSONObject(), token())
        r.optString("message").ifBlank { "验证码已发到当前邮箱" }
    }

    override suspend fun resetPasswordByCode(code: String, newPassword: String): DemuSession =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("code", code.trim()).put("password", newPassword)
            val r = Account.call("POST", "/api/auth/reset-password-by-code", body, token())
            val t = r.optString("token").ifBlank { token() }
            onTokenUpdated(t)
            sessionOf(t, r)
        }
}
