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

// Запуск ПК-версии: `./gradlew run`.
//
// Задача объявлена только здесь — чтобы `run` был одним действием с одним
// именем. Выполняет она задачу `:desktop:run` из штатного плагина
// `application`: там точка входа, там classpath и рабочий каталог.
//
// Зависимость идёт от `:desktop:run`, но сама она не выполняется второй раз:
// корневая задача только перенаправляет выполнение.
tasks.register("run") {
    group = "application"
    description = "Запускает ПК-версию: обрабатывает protocols/ и печатает результат"
    dependsOn(":desktop:run")
}
