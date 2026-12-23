package io.github.pasci199601815.twittergifconverter.ui

import androidx.annotation.StringRes
import io.github.pasci199601815.twittergifconverter.R

/** [files] are the license texts in `assets/licenses`. The LGPL builds on the GPL, so it needs both. */
enum class License(@StringRes val label: Int, val files: List<String>) {
    MIT(R.string.license_mit, listOf("MIT")),
    APACHE(R.string.license_apache, listOf("Apache-2.0")),
    LGPL(R.string.license_lgpl, listOf("LGPL-3", "GPL-3")),
    MPL(R.string.license_mpl, listOf("MPL-2.0")),
}

data class Library(val name: String, val owner: String, val license: License, val url: String)

/** Everything that ends up in the APK. Keep it in step with the dependencies in `app/build.gradle.kts`. */
val libraries = listOf(
    Library("FFmpeg", "FFmpeg developers", License.LGPL, "https://ffmpeg.org"),
    Library(
        "FFmpegKit",
        "Taner Sener, Anton Karpenko",
        License.LGPL,
        "https://github.com/sk3llo/ffmpeg_kit_flutter_android/tree/min",
    ),
    Library("Jetpack Compose", "Google", License.APACHE, "https://developer.android.com/compose"),
    Library("Material 3 for Compose", "Google", License.APACHE, "https://m3.material.io/develop/android/jetpack-compose"),
    Library(
        "AndroidX (Activity, DataStore, DocumentFile, Lifecycle, WorkManager and others)",
        "Google",
        License.APACHE,
        "https://github.com/androidx/androidx",
    ),
    Library("Guava ListenableFuture", "Google", License.APACHE, "https://github.com/google/guava"),
    Library("Kotlin", "JetBrains", License.APACHE, "https://github.com/JetBrains/kotlin"),
    Library("Kotlin Coroutines", "JetBrains", License.APACHE, "https://github.com/Kotlin/kotlinx.coroutines"),
    Library("Kotlin Serialization", "JetBrains", License.APACHE, "https://github.com/Kotlin/kotlinx.serialization"),
    Library("OkHttp", "Square", License.APACHE, "https://github.com/square/okhttp"),
    Library("Okio", "Square", License.APACHE, "https://github.com/square/okio"),
    Library("Public Suffix List", "Mozilla", License.MPL, "https://publicsuffix.org"),
    Library("JSpecify", "JSpecify authors", License.APACHE, "https://github.com/jspecify/jspecify"),
)
