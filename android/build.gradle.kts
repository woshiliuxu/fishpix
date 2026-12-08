plugins {
    // 版本全部来自 gradle/libs.versions.toml。
    // AGP 9 起内置 Kotlin 支持，不能再应用 org.jetbrains.kotlin.android 插件。
    alias(libs.plugins.android.application) apply false
    // 本地源码副本 glasmio-icons（按需打包 SF Symbols）需要 library 插件。
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
