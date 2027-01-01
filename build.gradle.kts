plugins {
    // 与 DemuSteps / FaceTool 同一套工具链（AGP 9.4.1 + Kotlin 2.4.20 + JDK 21）
    // AGP 必须 >= 9.1.0：Miuix 0.9.4 传递依赖 compose 1.12.0，其 POM 要求 AGP 9.1.0+
    id("com.android.application") version "9.4.1" apply false
    id("com.android.library") version "9.4.1" apply false
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
