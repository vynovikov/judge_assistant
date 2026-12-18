plugins {
    // Чистый JVM-модуль, без Kotlin Multiplatform и без Android-плагина:
    // точка входа для ПК не имеет платформенных вариантов. Благодаря этому
    // доступен штатный плагин `application`, который даёт задачу `run`
    // и сборку дистрибутива (`installDist`).
    //
    // Версия не указана: плагины Kotlin уже на classpath сборки (их приносит
    // KMP-модуль), поэтому повторное указание версии здесь не разрешается.
    id("org.jetbrains.kotlin.jvm")
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("org.judgeassistant.desktop.MainKt")
}

dependencies {
    implementation(project(":domain"))
    // Реализация распознавания для ПК. Модуль отдаёт JVM-артефакт
    // (`jvmApiElements`), поэтому KMP-зависимость разрешается как обычная.
    implementation(project(":recognizer"))

    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// Папка протоколов задана требованиями `add-input-protocols-folder` —
// `protocols/` в корне проекта. Рабочий каталог запуска — тоже корень,
// поэтому путь в `main` относительный.
tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}
