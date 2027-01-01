package com.handemu.drive.core

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * 未捕获异常落盘：写到 files/crash/last.txt。
 * 闪退排查没有 adb 的时候，这一份堆栈是唯一线索；装完用户能在文件管理器里翻到。
 */
object CrashLog {

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val text = buildString {
                    appendLine("time: ${System.currentTimeMillis()}")
                    appendLine("thread: ${thread.name}")
                    appendLine("version: ${DemoVersion.NAME}")
                    val sw = StringWriter()
                    error.printStackTrace(PrintWriter(sw))
                    appendLine(sw.toString())
                }
                val dir = File(app.filesDir, "crash").apply { mkdirs() }
                File(dir, "last.txt").writeText(text)
            }
            // 交给系统原本的处理器，保持"应用已停止运行"的正常行为
            previous?.uncaughtException(thread, error)
        }
    }

    /** 读上一次崩溃堆栈，没有就返回 null */
    fun last(ctx: Context): String? = runCatching {
        val f = File(File(ctx.filesDir, "crash"), "last.txt")
        if (f.exists()) f.readText() else null
    }.getOrNull()

    fun path(ctx: Context): String = File(File(ctx.filesDir, "crash"), "last.txt").absolutePath
}

/** 只在崩溃日志里标一下版本，避免和旧日志混在一起 */
internal object DemoVersion {
    const val NAME = "1.1.4"
}
