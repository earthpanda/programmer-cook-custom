import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val sharedSigning = sharedSigning()

// 菜单数据包远端清单地址：默认固定 tag `menu-packs`（不用 releases/latest，避免被 App APK Release 抢占）；
// 可用 -Phowtocook.packManifestUrl=... 覆盖（测试 / 内网联调地址）。官方构建（未传属性）不得含任何内网 IP。
val packManifestUrl: String = (project.findProperty("howtocook.packManifestUrl") as String?)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json"

// App 自更新清单地址（v0.3.0）：固定 releases/latest/download/update.json（与菜单数据包固定 tag menu-packs 分离）；
// 可用 -Phowtocook.updateManifestUrl=... 覆盖（仅测试 / 内网联调；官方构建不带该属性）。
val updateManifestUrl: String = (project.findProperty("howtocook.updateManifestUrl") as String?)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: "https://github.com/yexingyu0319/howtocook-tv/releases/latest/download/update.json"

android {
    namespace = "com.yexingyu.howtocook.tv"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.yexingyu.howtocook.tv"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "0.3.0"
        buildConfigField("String", "PACK_MANIFEST_URL", "\"$packManifestUrl\"")
        buildConfigField("String", "APP_UPDATE_MANIFEST_URL", "\"$updateManifestUrl\"")
    }

    signingConfigs {
        // debug 与 release 共用同一把 key（团队统一签名；keystore 外置，不入库）
        create("shared") {
            storeFile = sharedSigning.storeFile
            storePassword = sharedSigning.storePassword
            keyAlias = sharedSigning.keyAlias
            keyPassword = sharedSigning.keyPassword
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/DEPENDENCIES",
            "/META-INF/LICENSE*",
            "/META-INF/NOTICE*",
        )
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.leanback:leanback:1.2.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.github.bumptech.glide:glide:4.16.0")

    testImplementation("junit:junit:4.13.2")
}

data class SharedSigning(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
)

/**
 * 读取外置签名配置：环境变量 HOWTOCOOKTV_KEYSTORE_PROPERTIES → local.properties 的
 * releaseSigningProperties → 工程根 keystore.properties → 本机固定路径 02-keys。
 * storeFile 相对 properties 所在目录解析。
 */
fun sharedSigning(): SharedSigning {
    val localFile = rootProject.file("local.properties")
    val localProperties = Properties().also { props ->
        if (localFile.isFile) localFile.inputStream().use { props.load(it) }
    }
    val candidates = listOfNotNull(
        System.getenv("HOWTOCOOKTV_KEYSTORE_PROPERTIES")?.let { rootProject.file(it) },
        localProperties.getProperty("releaseSigningProperties")?.let { rootProject.file(it) },
        rootProject.file("keystore.properties"),
        File("C:/ks02/github-apk-sources/02-keys/keystore.properties"),
    )
    val source = candidates.firstOrNull { it.isFile }
        ?: error(
            "缺少签名配置：请设置环境变量 HOWTOCOOKTV_KEYSTORE_PROPERTIES，" +
                "或在 local.properties 写 releaseSigningProperties=<绝对路径>。",
        )
    val properties = Properties().also { props ->
        source.inputStream().use { props.load(it) }
    }
    val storeFile = properties.getProperty("storeFile")
        ?: error("签名配置缺少 storeFile: ${source.absolutePath}")
    val storePassword = properties.getProperty("storePassword")
        ?: error("签名配置缺少 storePassword: ${source.absolutePath}")
    val keyAlias = properties.getProperty("keyAlias")
        ?: error("签名配置缺少 keyAlias: ${source.absolutePath}")
    val keyPassword = properties.getProperty("keyPassword") ?: storePassword
    val keystore = source.absoluteFile.parentFile.resolve(storeFile)
    require(keystore.isFile) { "签名 keystore 不存在: ${keystore.absolutePath}" }
    return SharedSigning(keystore, storePassword, keyAlias, keyPassword)
}
