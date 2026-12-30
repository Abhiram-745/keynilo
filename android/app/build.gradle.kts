import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// llama.cpp is a git submodule pinned to b13604. Without it the app still builds, and runs on the rules
// alone, so people working on the UI do not need the NDK. A release build insists on it (see below).
val hasLlama = rootProject.file("llama.cpp/include/llama.h").exists()

// For a signed release from your own computer: android/keystore.properties, which Git ignores. On GitHub the bundle is
// signed after the build, by tools/sign_bundle.py, so that nothing in here ever sees that key.
val keystore = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun prop(name: String): String = providers.gradleProperty(name).get()

android {
    namespace = "app.safetykeyboard"
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "app.safetykeyboard"
        minSdk = 29
        targetSdk = 36
        versionCode = 11
        versionName = "1.9.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "MODEL_URL", "\"${prop("safety.model.url")}\"")
        buildConfigField("String", "MODEL_SHA256", "\"${prop("safety.model.sha256")}\"")
        buildConfigField("long", "MODEL_BYTES", "${prop("safety.model.bytes")}L")
        buildConfigField("String", "BEST_MODEL_URL", "\"${prop("safety.model.best.url")}\"")
        buildConfigField("String", "BEST_MODEL_SHA256", "\"${prop("safety.model.best.sha256")}\"")
        buildConfigField("long", "BEST_MODEL_BYTES", "${prop("safety.model.best.bytes")}L")
        buildConfigField("String", "SMALL_MODEL_URL", "\"${prop("safety.model.small.url")}\"")
        buildConfigField("String", "SMALL_MODEL_SHA256", "\"${prop("safety.model.small.sha256")}\"")
        buildConfigField("long", "SMALL_MODEL_BYTES", "${prop("safety.model.small.bytes")}L")
        buildConfigField("String", "VISION_MODEL_URL", "\"${prop("vision.model.url")}\"")
        buildConfigField("String", "VISION_MODEL_SHA256", "\"${prop("vision.model.sha256")}\"")
        buildConfigField("long", "VISION_MODEL_BYTES", "${prop("vision.model.bytes")}L")
        buildConfigField("String", "VISION_MMPROJ_URL", "\"${prop("vision.mmproj.url")}\"")
        buildConfigField("String", "VISION_MMPROJ_SHA256", "\"${prop("vision.mmproj.sha256")}\"")
        buildConfigField("long", "VISION_MMPROJ_BYTES", "${prop("vision.mmproj.bytes")}L")
        buildConfigField("String", "SITES_URL", "\"${prop("sites.list.url")}\"")
        buildConfigField("String", "PRIVACY_URL", "\"${prop("safety.privacy.url")}\"")
        buildConfigField("String", "CONTACT_EMAIL", "\"${prop("safety.contact.email")}\"")
        buildConfigField("String", "CLERK_KEY", "\"${prop("clerk.publishable.key")}\"")
        buildConfigField("String", "SUPABASE_URL", "\"${prop("supabase.url")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${prop("supabase.anon.key")}\"")
        buildConfigField("String", "NTFY_URL", "\"${prop("ntfy.server.url")}\"")
        buildConfigField("String", "INVITE_URL", "\"${prop("family.invite.url")}\"")
        manifestPlaceholders["inviteHost"] = uri(prop("family.invite.url")).host
        manifestPlaceholders["invitePath"] = uri(prop("family.invite.url")).path
        buildConfigField("String", "FIREBASE_PROJECT", "\"${prop("firebase.project")}\"")
        buildConfigField("String", "FIREBASE_APP", "\"${prop("firebase.app")}\"")
        buildConfigField("String", "FIREBASE_KEY", "\"${prop("firebase.key")}\"")
        buildConfigField("String", "FIREBASE_SENDER", "\"${prop("firebase.sender")}\"")
        buildConfigField("boolean", "MODEL_TUNED", prop("safety.model.tuned"))

        if (hasLlama) {
            externalNativeBuild { cmake { arguments += "-DCMAKE_BUILD_TYPE=Release" } }
            ndk { abiFilters += prop("safety.abis").split(",").map { it.trim() } }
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

    signingConfigs {
        keystore.getProperty("storeFile")?.let { path ->
            create("upload") {
                storeFile = rootProject.file(path)
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Unsigned when no key is configured. Play only accepts a bundle signed with the upload key.
            signingConfig = signingConfigs.findByName("upload")
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
    androidResources { noCompress += "gguf" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { resources.excludes += setOf("META-INF/*.version", "META-INF/{AL2.0,LGPL2.1}", "kotlin/**", "DebugProbesKt.bin") }
    // The list of libraries that AGP adds for Play is encrypted, so nobody can check it. Leave it out.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    lint {
        warningsAsErrors = true    // there are none, and this keeps it so
        abortOnError = true
        checkReleaseBuilds = false   // CI runs lintDebug as its own step
        // Chromebooks with an Intel chip: the model would be too slow there, so there is no engine for them. The rules still work.
        disable += "ChromeOsAbiSupport"
        disable += "ObsoleteSdkInt"   // wants mipmap-anydpi without v26, and then the build cannot find the icon
        // Depends on what else is installed on the computer. We target what Google Play asks for: see docs/RELEASE_CHECKLIST.md.
        disable += "OldTargetApi"
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                // Google's copy of Maven Central. The original often refuses GitHub's machines.
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                it.systemProperty("robolectric.dependency.repo.id", "google-maven-central")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.maxHeapSize = "3g"
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 3)
                // Points at a Linux build of the bridge and the GGUFs for NativeEngineTest and VisionEngineTest, and at recorded glides for GlideTest. Skipped when unset.
                for (key in listOf("safety.engine.lib", "safety.engine.model", "safety.engine.unseen", "safety.engine.careful", "safety.engine.vision", "safety.engine.mmproj", "safety.glides")) {
                    providers.systemProperty(key).orNull?.let { v -> it.systemProperty(key, v) }
                }
                providers.systemProperty("safety.engine.lib").orNull?.let { v -> it.systemProperty("java.library.path", File(v).parent) }
            }
        }
    }
}

roborazzi { outputDir.set(file("src/test/screenshots")) }

// A Play build without the engine would quietly be a rules-only app, so stop instead.
if (!hasLlama) {
    tasks.matching { it.name == "bundleRelease" }.configureEach {
        doFirst { error("llama.cpp is missing. Run: git submodule update --init --depth 1 android/llama.cpp") }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.03.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.navigation:navigation-compose:2.9.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Families, which are optional: signing in, and alerts for guardians.
    // 1.5.1 is the newest one for Kotlin 2.3. It may not choose our version of Compose, and we do not sign in through Google Play's services.
    implementation("com.clerk:clerk-android-api:1.5.1") {
        exclude(group = "androidx.compose", module = "compose-bom")
        exclude(group = "androidx.credentials", module = "credentials-play-services-auth")
    }
    implementation("org.unifiedpush.android:connector:3.3.6")
    // Rings at a guardian's phone (family/GooglePush.kt). It measures nothing, and starts for guardians only.
    implementation("com.google.firebase:firebase-messaging:26.0.3")
    implementation("androidx.work:work-runtime-ktx:2.11.2")
    // Pure-Java offline QR code decoder (Apache 2.0, zero Play Services, zero network).
    implementation("com.google.zxing:core:3.5.3")
    // Plays the people who are drawn in parts (ui/art/Acting.kt). The files are in the app: nothing is downloaded.
    implementation("com.airbnb.android:lottie-compose:6.7.1")

    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation(platform("androidx.compose:compose-bom:2026.03.01"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")   // the real parser: Android's is only a stub in plain unit tests
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test.ext:junit-ktx:1.3.0")
    testImplementation("androidx.work:work-testing:2.11.2")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.59.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.59.0")

    // On a phone or emulator: ./gradlew :app:connectedDebugAndroidTest -Psafety.abis=x86_64
    androidTestImplementation("androidx.test.ext:junit-ktx:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
