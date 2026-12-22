import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// The app builds without llama.cpp and then runs on the regex rules alone. That lets you test the
// keyboard and warnings before the model is ready. Once android/llama.cpp exists, it is compiled in.
val hasLlama = rootProject.file("llama.cpp/include/llama.h").exists()

// Optional, for the "cloud" flavour only. Put safeBrowsingKey=... in android/local.properties, never in git.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "org.example.safetykeyboard"   // change this to your own before you share the app
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "org.example.safetykeyboard"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
        if (hasLlama) {
            externalNativeBuild { cmake { arguments += "-DCMAKE_BUILD_TYPE=Release" } }
            // arm64 is every real phone. Add "x86_64" to run the model in the emulator (slower build).
            ndk { abiFilters += "arm64-v8a" }
        }
    }

    if (hasLlama) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.31.6"
            }
        }
    }

    // Two versions of the app. "offline" has no internet permission at all, so it cannot send
    // anything anywhere, and anyone can check that in the manifest. "cloud" adds the optional link check.
    flavorDimensions += "network"
    productFlavors {
        create("offline") {
            dimension = "network"
            isDefault = true
        }
        create("cloud") {
            dimension = "network"
            applicationIdSuffix = ".cloud"
            buildConfigField("String", "SAFE_BROWSING_KEY", "\"${localProperties.getProperty("safeBrowsingKey", "")}\"")
        }
    }

    buildFeatures { buildConfig = true }
    androidResources { noCompress += "gguf" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")   // the real parser: Android's is only a stub in unit tests
}
