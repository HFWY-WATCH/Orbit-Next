plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-parcelize")
    alias(libs.plugins.cnwearoverlay)
}

val releaseKeystorePath = providers.environmentVariable("ORBIT_KEYSTORE_FILE").orNull
val releaseKeystorePassword = providers.environmentVariable("ORBIT_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("ORBIT_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("ORBIT_KEY_PASSWORD").orNull
val universalApkOnly = providers.gradleProperty("orbit.universalApkOnly")
    .map { it.toBoolean() }
    .getOrElse(false)
val hasReleaseSigning = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

// Orbit-Next：内置默认密钥，保证同一个 APK 的签名稳定，应用内更新才能覆盖安装
val defaultKeystore = rootProject.file("keystore/orbit-next-release.jks")
val effectiveKeystorePath = if (hasReleaseSigning) releaseKeystorePath else defaultKeystore.absolutePath
val effectiveKeystorePassword = if (hasReleaseSigning) releaseKeystorePassword else "orbitnext2026"
val effectiveKeyAlias = if (hasReleaseSigning) releaseKeyAlias else "orbitnext"
val effectiveKeyPassword = if (hasReleaseSigning) releaseKeyPassword else "orbitnext2026"

android {
    namespace = "com.qx.orbit.bili"
    compileSdk {
        version = release(37){
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.qx.orbit.bili"
        minSdk = 24
        targetSdk = 36
        // Orbit-Next 版本号：versionCode 由 versionName 派生，改版本只改这一处。
        //
        // 五段：<主>.<次>.<日更>.<月>.<本月第几版>
        // 派生：主*10_000_000 + 次*1_000_000 + 日更*10_000 + 月*100 + 序号
        //
        // 0.6.0.12.12 -> 6001212，比 0.5.24.12.8 的 752008 大，老用户能正常收到更新。
        // 上游 0.6.0 自己写的是 versionCode = 600，照抄会让新包版本号比线上小，
        // 用户既收不到更新也无法覆盖安装，所以这里必须用派生值。
        val orbitVersionName = "0.6.0.12.23-miuix"
        val orbitVersionCode = orbitVersionName.substringBefore("-").split(".").let { v ->
            fun seg(i: Int) = v.getOrNull(i)?.toIntOrNull() ?: 0
            seg(0) * 10_000_000 + seg(1) * 1_000_000 + seg(2) * 10_000 + seg(3) * 100 + seg(4)
        }
        versionCode = orbitVersionCode
        versionName = orbitVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resValue("string", "app_verCode", orbitVersionCode.toString())
        resValue("string", "app_version", orbitVersionName)
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file(requireNotNull(effectiveKeystorePath))
            storePassword = effectiveKeystorePassword
            keyAlias = effectiveKeyAlias
            keyPassword = effectiveKeyPassword
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            // 本机 R8 会被系统杀掉，且新代码里的 Gson 反射模型还没补全 keep 规则，
            // 先关掉保证能出包、能跑起来
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/main/keepRules/rules.keep"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    useLibrary("wear-sdk")
    buildFeatures {
        compose = true
        buildConfig = true
    }
    flavorDimensions += "player"
    productFlavors {
        create("full") {
            dimension = "player"
            buildConfigField("boolean", "HAS_IJK", "true")
            proguardFiles("src/full/keepRules/ijk.keep")
            versionNameSuffix = "-full"
        }
        create("lite") {
            dimension = "player"
            buildConfigField("boolean", "HAS_IJK", "false")
            versionNameSuffix = "-lite"
        }
    }
    splits {
        abi {
            isEnable = !universalApkOnly
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = true
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val ver = output.versionName.get()
            val abi = output.filters
                .filter { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }
                .map { it.identifier }
                .singleOrNull() ?: "universal"
            output.outputFileName.set("Orbit-${ver}-${abi}-release.apk")
        }
    }
}


dependencies {
    implementation(project(":core"))
    implementation(project(":miuix-wear"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    // 加载动画用 Expressive 的 LoadingIndicator，BOM 里的 material3 1.4 没有这个组件
    implementation(libs.wear.material3.expressive)
    implementation(libs.material3)
    implementation(libs.compose.navigation)
    implementation(libs.compose.ui.tooling)
    implementation(libs.material.icons.extended)
    implementation(libs.core.splashscreen)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.wear.tooling.preview)

    // Retrofit + OkHttp + Gson
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)
    implementation(libs.coroutines.core)
    implementation(libs.lifecycle.viewmodel.compose)

    // ijkplayer (full flavor only) + DFMNext + DanmakuFlameMaster
    "fullImplementation"(project(":ijkplayer-java"))
    implementation(project(":DFMNext"))
    implementation(project(":DanmakuFlameMaster"))

    // Brotli decompression
    implementation(libs.dec)

    // Protobuf (for danmaku parsing)
    implementation(libs.protobuf.javalite)

    // Jsoup (for HTML parsing in OpusApi, CookieRefreshApi)
    implementation(libs.jsoup)

    // Shizuku
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // Coil for Compose
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // Material Color Utilities (Monet)
    implementation(libs.material.color.utilities)

    // 官方 Miuix 组件库：设置里的滑块直接用它的 Slider
    implementation(libs.miuix)
    // 官方 Miuix 扩展图标库：HyperOS 风格的设置/通用图标
    implementation(libs.miuix.icons)

    // AppCompat + RecyclerView
    implementation(libs.appcompat)
    implementation(libs.recyclerview)

    // ZXing (for QR code in LoginApi)
    implementation(libs.core)

    // PhotoView (for image viewer)
    implementation(libs.photoview)

    // Horologist Audio UI
    implementation(libs.horologist.audio.ui)
    implementation(libs.horologist.media.ui)

    // Media3 (ExoPlayer)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.datasource.okhttp)

    // EventBus
    implementation(libs.eventbus)
    debugImplementation(libs.ui.test.manifest)
    debugImplementation(libs.ui.tooling)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:${libs.versions.coroutines.get()}")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
