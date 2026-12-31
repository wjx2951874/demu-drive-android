package com.handemu.drive.core

import android.content.Context
import android.content.SharedPreferences

/** 本地状态：登录票据、账号信息、备份设置。全部落在私有 SharedPreferences。 */
object Store {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.applicationContext.getSharedPreferences("demu_drive", Context.MODE_PRIVATE)
        Api.token = sp.getString("token", null)
    }

    var token: String?
        get() = sp.getString("token", null)
        set(v) {
            sp.edit().apply {
                if (v == null) remove("token") else putString("token", v)
            }.apply()
            Api.token = v
        }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    var uid: String
        get() = sp.getString("uid", "") ?: ""
        set(v) = sp.edit().putString("uid", v).apply()

    var nickname: String
        get() = sp.getString("nickname", "") ?: ""
        set(v) = sp.edit().putString("nickname", v).apply()

    var email: String
        get() = sp.getString("email", "") ?: ""
        set(v) = sp.edit().putString("email", v).apply()

    var avatar: String
        get() = sp.getString("avatar", "") ?: ""
        set(v) = sp.edit().putString("avatar", v).apply()

    // ---- 相册备份 ----
    var backupEnabled: Boolean
        get() = sp.getBoolean("backup_enabled", false)
        set(v) = sp.edit().putBoolean("backup_enabled", v).apply()

    var backupWifiOnly: Boolean
        get() = sp.getBoolean("backup_wifi_only", true)
        set(v) = sp.edit().putBoolean("backup_wifi_only", v).apply()

    var backupFolderId: String
        get() = sp.getString("backup_folder", "") ?: ""
        set(v) = sp.edit().putString("backup_folder", v).apply()

    var backupSince: Long
        get() = sp.getLong("backup_since", 0L)
        set(v) = sp.edit().putLong("backup_since", v).apply()

    /** 底栏外观：0 柔光玻璃 / 1 悬浮 / 2 默认（跟 stamp 课程表、DemuConnect 同一套三态） */
    var barMode: Int
        get() = sp.getInt("bar_mode", 0)
        set(v) = sp.edit().putInt("bar_mode", v).apply()

    /** 上次停留的文件夹，下次打开 App 直接回到这里 */
    var lastFolder: String
        get() = sp.getString("last_folder", "") ?: ""
        set(v) = sp.edit().putString("last_folder", v).apply()

    fun clearLogin() {
        token = null
        uid = ""
        nickname = ""
        email = ""
        avatar = ""
        backupFolderId = ""
        backupSince = 0
        lastFolder = ""
    }

    fun isLoggedIn(): Boolean = !token.isNullOrBlank()
}
