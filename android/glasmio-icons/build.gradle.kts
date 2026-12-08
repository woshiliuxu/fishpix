// Glasmio 的 glasmio-icons 模块（0.1.6）本地源码副本。
//
// 为什么只把这一个模块搬进来：Maven 上的 glasmio-icons AAR 带了完整 SF Symbols 目录
// （75 个 .sfc / 约 73MB），而源码构建会跑 catalog packager，只打包「库自身 + 宿主源码里
// 真正引用到的符号名」。其余模块（core / glass / ui / scaffold）仍走 Maven AAR，
// 这样不需要 NDK / CMake（glasmio-glass 有 native 代码）。
//
// 打包选择由宿主的 gradle.properties 控制：
//   glasmio.sfcompose.sourceRoots=app/src/main
//   glasmio.sfcompose.keep=<库模块里引用、但不在本模块源码中的符号名>
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.neoruaa.glasmio.icons"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 33
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
    }
}

val sfComposeVersion = "0.1.2"
val symbolData = configurations.create("symbolData") {
    isCanBeConsumed = false
    isTransitive = false
}
dependencies {
    api(platform("androidx.compose:compose-bom:2026.09.00"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation:1.12.1")
    api("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.github.nevodev:sfcompose") {
        // The packed schema and ink measurements use this renderer's versioned format.
        version { strictly("[$sfComposeVersion]") }
        // Keep the Compose versions selected by Glasmio and its host.
        exclude(group = "androidx.compose", module = "compose-bom")
    }
    add(symbolData.name, "io.github.nevodev:sfcompose-catalog:$sfComposeVersion:build-data@zip")
}

@CacheableTask
abstract class PackageSfComposeAssets @Inject constructor(
    private val execOperations: ExecOperations,
) : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val packager: RegularFileProperty
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE)
    abstract val catalog: ConfigurableFileCollection
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val fontCatalog: RegularFileProperty
    @get:Internal abstract val sourceRoots: ConfigurableFileCollection
    @get:Input val selected: Boolean get() = !sourceRoots.isEmpty
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    val sources get() = sourceRoots.asFileTree.matching { include("**/*.kt", "**/*.java", "**/*.xml") }
    @get:Input abstract val keep: ListProperty<String>
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        // Windows 上常用 `python`，`python3` 可能是商店占位符（exit 9009）。
        val python = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            "python"
        } else {
            "python3"
        }
        val args = listOf(
            python, packager.get().asFile.absolutePath,
            "--catalog", catalog.singleFile.absolutePath,
            "--font-catalog", fontCatalog.get().asFile.absolutePath,
            "--output", outputDirectory.get().asFile.absolutePath,
        ) + sourceRoots.files.flatMap { listOf("--source", it.absolutePath) } +
            keep.get().flatMap { listOf("--keep", it) }
        execOperations.exec { commandLine(args) }
    }
}

val hostSources = rootProject.providers.gradleProperty("glasmio.sfcompose.sourceRoots").orNull
    ?.split(File.pathSeparator)?.filter(String::isNotBlank).orEmpty().map(rootProject::file)
val retainedSymbols = rootProject.providers.gradleProperty("glasmio.sfcompose.keep").orNull
    ?.split(',')?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()
val componentSources = rootProject.subprojects.filter { it.name.startsWith("glasmio-") }
    .map { it.file("src/main") }

val librarySymbols = tasks.register<PackageSfComposeAssets>("packageLibrarySfComposeAssets") {
    packager.set(rootProject.layout.projectDirectory.file("scripts/package_sfcompose.py"))
    fontCatalog.set(layout.projectDirectory.file("src/main/java/io/github/neoruaa/glasmio/icons/SfSymbolCatalog.kt"))
    inputs.file(rootProject.file("scripts/generate_sf_symbol_catalog.py")).withPathSensitivity(PathSensitivity.NONE)
    catalog.from(symbolData)
    if (hostSources.isNotEmpty()) {
        sourceRoots.from(componentSources, hostSources)
    }
    keep.set(retainedSymbols)
    outputDirectory.set(layout.buildDirectory.dir("generated/sfcompose/library/assets"))
}
androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(
        librarySymbols,
        PackageSfComposeAssets::outputDirectory,
    )
}
