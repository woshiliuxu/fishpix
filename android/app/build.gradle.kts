import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // @Serializable 的序列化器由该编译器插件生成；没有它 @Serializable 只是个普通注解。
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 版本号单一来源：根目录 `version.properties`。
 * CI 打 tag 时用 `-Pfishpix.versionName=3.0.1 -Pfishpix.versionCode=18` 覆盖，不修改文件。
 */
val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) file.reader(Charsets.UTF_8).use { load(it) }
}

fun buildVersionName(): String =
    providers.gradleProperty("fishpix.versionName").orNull
        ?: versionProps.getProperty("versionName", "0.1.0")

fun buildVersionCode(): Int =
    (providers.gradleProperty("fishpix.versionCode").orNull
        ?: versionProps.getProperty("versionCode", "1")).toInt()

android {
    namespace = "com.fishpix.app"
    // Glasmio 0.1.6 / Compose 1.12 的 AAR 要求 minCompileSdk=37 + minCompileMinorSdk=1。
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.fishpix.app"
        minSdk = 33
        targetSdk = 36
        versionCode = buildVersionCode()
        versionName = buildVersionName()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    /**
     * 正式签名只在提供了 keystore 时启用：
     *  - CI：Secrets 还原出 release.jks，并通过环境变量传入路径与口令；
     *  - 本地：没有 keystore 就落回 debug 签名（当前内测状态）。
     * 这样同一个脚本既能出内测包，也能出可长期升级的正式包，不必改代码。
     */
    signingConfigs {
        val keystorePath = System.getenv("FISHPIX_KEYSTORE")
        if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("FISHPIX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("FISHPIX_KEY_ALIAS")
                keyPassword = System.getenv("FISHPIX_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8：debug dex 约 76MB（未混淆），开混淆后降到十几 MB。
            isMinifyEnabled = true
            isShrinkResources = true
            // 有正式 keystore 就用它，没有就用 debug 签名保证包能装。
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // AGP 9 内置 Kotlin：jvmTarget 自动跟随 compileOptions.targetCompatibility (21)。
    buildFeatures {
        compose = true
        // 检查更新与关于页要读 BuildConfig.VERSION_NAME / VERSION_CODE。
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            // 纯 JVM 单测（富文本清洗、解析映射）不需要 Android 资源，关闭默认的资源依赖。
            isIncludeAndroidResources = false
        }
    }
}

// 产物命名：FishPiX-v<versionName>-<versionCode>.apk，debug 包再加 -debug 后缀。
// 本地打包与 CI 共用这一套规则（CI 用 -P 覆盖版本号时也会跟着变）。
androidComponents {
    onVariants { variant ->
        val suffix = if (variant.buildType == "debug") "-debug" else ""
        val base = "FishPiX-v${buildVersionName()}-${buildVersionCode()}$suffix"
        variant.outputs.forEach { output ->
            output.outputFileName.set("$base.apk")
        }
    }
}

dependencies {
    // glasmio-icons 走本地源码副本（按需打包 SF Symbols）。
    // 其余 Glasmio 模块的 AAR 会传递依赖 Maven 上的 glasmio-icons（完整 73MB 目录），必须排除。
    configurations.all {
        exclude(group = "io.github.neoruaa.glasmio", module = "glasmio-icons")
    }

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.glasmio.core)
    implementation(libs.glasmio.glass)
    implementation(libs.glasmio.ui)
    implementation(libs.glasmio.scaffold)
    implementation(project(":glasmio-icons"))

    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    // GIF / 动态 WebP 解码器：只有 coil-compose 时 Coil 只会取动图的第一帧，
    // 聊天里的 GIF 表情发出去看着就是一张静态图。解码器要在 ImageLoader 里注册才生效。
    implementation(libs.coil.gif)
    // 勋章接口返回 image/svg+xml；没有这个解码器 AsyncImage 会直接失败。
    implementation(libs.coil.svg)
    // 统一 JSON 解码（FishpiApi 里手写 JSONObject 的新接口逐步迁到这里）。
    implementation(libs.kotlinx.serialization.json)
    // 视频播放：Media3 ExoPlayer + 官方 PlayerView 控制条（TextureView 渲染，避开系统 VideoView/SurfaceView 在部分机型上的原生崩溃）。
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    testImplementation(libs.junit)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
