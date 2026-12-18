plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.roundwear.widgets"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    defaultConfig { minSdk = 24 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    api("androidx.recyclerview:recyclerview:1.4.0")
    api("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.wear.compose:compose-material3:1.8.0-alpha03")
    api("androidx.wear.compose:compose-material:1.8.0-alpha03")
    api("androidx.wear.compose:compose-foundation:1.8.0-alpha03")
    api(platform("androidx.compose:compose-bom:2026.09.00"))
    api("androidx.compose.foundation:foundation")
}
