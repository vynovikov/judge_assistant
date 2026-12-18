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

// Запуск ПК-версии из корня проекта: `./gradlew run`.
//
// Сама задача живёт в `:app` — там точка входа и там известно, какие модули
// участвуют в обработке. Здесь только делегирование, чтобы не помнить имя
// модуля при запуске.
tasks.register("run") {
    group = "application"
    description = "Запускает ПК-версию: обрабатывает protocols/ и печатает результат"
    dependsOn(":app:run")
}
