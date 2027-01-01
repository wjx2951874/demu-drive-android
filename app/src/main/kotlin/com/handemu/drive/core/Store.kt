package com.handemu.drive.core

import android.content.Context
import android.content.SharedPreferences

/** 本地状态：登录票据、账号信息、备份设置。全部落在私有 SharedPreferences。 */
object Store {
    private lateinit var sp: SharedPreferences

    /** 界面外观：0 跟随系统 / 1 浅色 / 2 深色 */
    var themeMode: Int
        get() = sp.getInt("theme_mode", 0).takeIf { it in 0..2 } ?: 0
        set(v) = sp.edit().putInt("theme_mode", if (v in 0..2) v else 0).apply()

    /** 柔和玻璃（官方胶囊），四态里的默认值 */
    const val BAR_MODE_GLASS = 0

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.applicationContext.getSharedPreferences("demu_drive", Context.MODE_PRIVATE)
        Api.token = sp.getString("token", null)
        migrateBarMode()
    }

    /**
     * 1.1.0 把底栏从三态改成四态（旧 1=悬浮、2=默认；新 1=液态玻璃、2=悬浮）。
     * 旧值直接沿用会打开旧版没验证过的自写胶囊，升级后首次启动统一落回柔光玻璃，
     * 想要别的样式去设置里重新选。
     */
    private fun migrateBarMode() {
        if (sp.getInt("bar_mode_scheme", 0) >= 2) return
        sp.edit().putInt("bar_mode", BAR_MODE_GLASS).putInt("bar_mode_scheme", 2).apply()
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

    /**
     * 底栏外观（四态）：0 柔光玻璃 / 1 液态玻璃 / 2 悬浮 / 3 默认。
     * 写入侧白名单必须覆盖全部四个值；越界值一律落回柔光玻璃，避免拿未知值去分流。
     */
    var barMode: Int
        get() = sp.getInt("bar_mode", BAR_MODE_GLASS).takeIf { it in 0..3 } ?: BAR_MODE_GLASS
        set(v) = sp.edit().putInt("bar_mode", if (v in 0..3) v else BAR_MODE_GLASS).apply()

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
