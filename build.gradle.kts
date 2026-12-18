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
// именем. Настройки берутся у модуля `:app` (главный класс, classpath,
// задача компиляции): только он знает, из чего собран.
//
// Настройки читаются как обычные значения, а не через задачу `:app:runApp`:
// обращение к задаче втянуло бы её в граф и программа выполнилась бы дважды.
tasks.register<JavaExec>("run") {
    group = "application"
    description = "Запускает ПК-версию: обрабатывает protocols/ и печатает результат"

    val app = project(":app")
    dependsOn(":app:${app.extra["appCompileTaskPath"]}")

    mainClass.set(app.extra["appMainClass"] as String)
    classpath = files(app.extra["appRuntimeClasspath"]!!)
    // Рабочий каталог — корень проекта: там же лежит `protocols/`.
    workingDir = rootProject.projectDir
    // Аргументы не передаются: путь к протоколам задан требованиями
    // `add-input-protocols-folder` — папка `protocols/` в корне проекта.
}
