import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// This file is not in git, because this repository is public
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
val signingKey: String? = localProperties.getProperty("signing.storeFile")

android {
    namespace = "app.isma"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.isma"
        minSdk = 24
        // Android 17 can silence apps that target it while they play in the background
        targetSdk = 36
        versionCode = 3
        versionName = "1.1"
        testInstrumentationRunner = "app.isma.IsmaTestRunner"

        val soundUrl = providers.gradleProperty("isma.soundUrl").get()
        buildConfigField("String", "SOUND_URL", "\"$soundUrl\"")
    }

    // The texts and the words of every phrase are in one place, with the tools that make them
    sourceSets.named("main") { assets.directories.add("../../app_data/assets") }

    signingConfigs {
        if (signingKey != null) {
            create("release") {
                storeFile = rootProject.file(signingKey)
                storePassword = localProperties.getProperty("signing.storePassword")
                keyAlias = localProperties.getProperty("signing.keyAlias")
                keyPassword = localProperties.getProperty("signing.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            optimization { enable = true }
            // Without the key of the app, everyone can still build and install their own version
            signingConfig = signingConfigs.getByName(if (signingKey != null) "release" else "debug")
        }
    }

    packaging {
        // Only Kotlin's debugger and its reflection need these, and the app uses neither
        resources.excludes += listOf("DebugProbesKt.bin", "kotlin/**/*.kotlin_builtins", "kotlin/*.kotlin_builtins")
    }

    bundle {
        // The app has its own switch, so every phone needs all languages
        language { enableSplit = false }
    }

    androidResources {
        generateLocaleConfig = true
        localeFilters += listOf("en", "ar", "in") // "in" is the old code of Indonesian, which Android still uses
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    lint {
        warningsAsErrors = true
        disable += "OldTargetApi" // See targetSdk
        disable += "MissingIntentFilterForMediaSearch" // The car offers a menu, but no voice search
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        // The versions of the libraries, which only tools such as the Layout Inspector read
        variant.packaging.resources.excludes.add("META-INF/*.version")
    }
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true // So nothing deprecated stays unnoticed
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // Compose brings an Espresso that is too old for Android 17
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.kotlin.test.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.okhttp.mockwebserver)
}
