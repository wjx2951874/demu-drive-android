import java.util.Properties

plugins {
    id("com.android.application")
    // AGP 9 内置 Kotlin 支持，不要再加 org.jetbrains.kotlin.android
    id("org.jetbrains.kotlin.plugin.compose")
}

// 签名信息优先读环境变量，其次读 local.properties（都不进仓库）
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(env: String, key: String): String? =
    System.getenv(env) ?: localProps.getProperty(key)

val keystorePath = signingValue("DEMUDRIVE_KEYSTORE", "demudrive.keystore")

android {
    namespace = "com.handemu.drive"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.handemu.drive"
        minSdk = 33
        targetSdk = 35
        versionCode = 13
        versionName = "1.1.7"
    }

    signingConfigs {
        create("release") {
            if (keystorePath != null && file(keystorePath).exists()) {
                storeFile = file(keystorePath)
                storePassword = signingValue("DEMUDRIVE_STORE_PASS", "demudrive.storePassword")
                keyAlias = signingValue("DEMUDRIVE_KEY_ALIAS", "demudrive.keyAlias") ?: "demudrive"
                keyPassword = signingValue("DEMUDRIVE_KEY_PASS", "demudrive.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null && file(keystorePath).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        // Miuix 0.9.4 字节码是 Java 21，必须 JDK 21 + AGP 9 才能正确脱糖
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")

    // Miuix —— HyperOS 设计规范组件库
    // 共享账户中心（和 stamp 课程表、DemuConnect 同一个库）
    // 账户中心用源码模块一起编译：jitpack 上那版是对着 Miuix 0.9.4 编的，
    // 运行在 0.9.5-rc08 上 Scaffold/TopAppBar 签名对不上，进账户页会 NoSuchMethodError 闪退
    implementation(project(":account-ui"))
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc08")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.5-rc08")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:0.9.5-rc08")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc08")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc08")
    implementation("top.yukonga.miuix.kmp:miuix-material-android:0.9.5-rc08")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:0.9.5-rc08")
    implementation("androidx.compose.material:material-icons-core:1.7.8")

    // Miuix 弹窗/菜单内部引用 androidx.navigationevent，缺了直接编译不过
    implementation("androidx.navigationevent:navigationevent:1.1.2")
    implementation("androidx.navigationevent:navigationevent-compose:1.1.2")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
