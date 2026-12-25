plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val appVersion = providers.gradleProperty("appVersion").get()
val (major, minor, bugfix) = appVersion.split(".").map(String::toInt)

val signingKeystore = providers.environmentVariable("SIGNING_KEYSTORE_FILE").orNull
val signingPassword = providers.environmentVariable("SIGNING_PASSWORD").orNull

android {
    namespace = "io.github.pasci199601815.gifdownloader"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.pasci199601815.gifdownloader"
        minSdk = 29
        targetSdk = 37
        versionCode = major * 1_000_000 + minor * 1_000 + bugfix
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "FX_API", "\"https://api.fxtwitter.com\"")
        buildConfigField("String", "VX_API", "\"https://api.vxtwitter.com\"")
        buildConfigField("String", "REPO_URL", "\"https://github.com/pasci199601815/GIF-Downloader\"")
    }

    signingConfigs {
        if (signingKeystore != null) {
            create("release") {
                storeFile = file(signingKeystore)
                storeType = "PKCS12"
                storePassword = signingPassword
                keyAlias = "release"
                keyPassword = signingPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            // ARMv9 phones run arm64-v8a natively; Android has no separate ARMv9 ABI.
            ndk { abiFilters += "arm64-v8a" }
        }
        // The release build pointed at the local mock server that the Playwright tests start.
        create("e2e") {
            initWith(getByName("release"))
            applicationIdSuffix = ".e2e"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            ndk { abiFilters += "x86_64" }
            buildConfigField("String", "FX_API", "\"http://127.0.0.1:8099/fx\"")
            buildConfigField("String", "VX_API", "\"http://127.0.0.1:8099/vx\"")
            buildConfigField("String", "REPO_URL", "\"http://127.0.0.1:8099/repo\"")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        warningsAsErrors = true
        // Release builds target ARM phones only.
        disable += "ChromeOsAbiSupport"
        // The icon only links from mipmap-anydpi-v26, although minSdk is already higher.
        disable += "ObsoleteSdkInt"
        // Version bumps are a deliberate choice, not a reason to fail CI on an unrelated commit.
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

/** Adds CHANGELOG.md to the assets, so that the app can show it without internet. */
abstract class CopyChangelog : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val changelog: RegularFileProperty

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @TaskAction
    fun copy() {
        changelog.get().asFile.copyTo(assets.file("CHANGELOG.md").get().asFile, overwrite = true)
    }
}

val copyChangelog = tasks.register<CopyChangelog>("copyChangelog") {
    changelog = rootProject.layout.projectDirectory.file("CHANGELOG.md")
}

androidComponents {
    onVariants { it.sources.assets?.addGeneratedSourceDirectory(copyChangelog, CopyChangelog::assets) }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.documentfile)
    implementation(libs.work.runtime)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.ffmpeg.kit)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
    testImplementation(libs.test.core)
    testImplementation(libs.test.ext.junit)

    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.core)
    androidTestImplementation(libs.test.ext.junit)
    androidTestImplementation(libs.coroutines.test)
}
