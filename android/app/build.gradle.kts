import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing comes from environment variables (CI) or a local, git-ignored keystore.properties.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? = System.getenv(env) ?: keystoreProps.getProperty(key)

android {
    namespace = "app.bosunarr"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.bosunarr"
        minSdk = 29
        targetSdk = 36
        versionCode = (System.getenv("BOSUNARR_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("BOSUNARR_VERSION_NAME") ?: "0.1.0-dev"
    }

    signingConfigs {
        create("release") {
            val path = signingValue("storeFile", "BOSUNARR_KEYSTORE_PATH")
            if (path != null) {
                storeFile = file(path)
                storePassword = signingValue("storePassword", "BOSUNARR_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "BOSUNARR_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "BOSUNARR_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Lint reports in CI but doesn't fail the build yet: the first run's findings are triaged, then a baseline
    // (lint-baseline.xml) is committed and abortOnError turned back on.
    lint {
        abortOnError = false
        checkDependencies = false
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.work.runtime)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    // Google Sans Flex, downloaded through Google Play services (falls back to the system font).
    implementation(libs.compose.ui.text.google.fonts)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.tink.android)
    // App lock (BiometricPrompt: strong biometric or the device PIN/pattern/password).
    implementation(libs.androidx.biometric)
    // SSH (Server type): JSch fork + BouncyCastle for Ed25519 / curve25519 / chacha20 on every Android version.
    implementation(libs.jsch)
    implementation(libs.bouncycastle.prov)

    // Home-screen widgets (Glance) refreshed by WorkManager; androidx.startup hooks "app opened" refreshes.
    implementation(libs.glance.appwidget)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.startup.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.sshd.core)
}
