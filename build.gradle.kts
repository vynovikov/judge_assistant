plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.library) apply false
}

// Общие настройки Android-таргета. Android SDK берётся из ANDROID_HOME
// или из local.properties (sdk.dir); в репозиторий путь не попадает.
extra["androidSdkDir"] = run {
    val local = rootProject.file("local.properties")
    val fromLocal = if (local.exists()) {
        local.readLines()
            .firstOrNull { it.startsWith("sdk.dir=") }
            ?.removePrefix("sdk.dir=")
            ?.trim()
    } else {
        null
    }
    fromLocal ?: System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
}
