import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Приложение — внешний слой: оно знает и о домене, и о реализациях
            // распознавания. Ни домен, ни распознавание о приложении не знают.
            api(project(":domain"))
        }

        // Реализация распознавания объявляется на платформенных source set-ах:
        // точка входа лежит в `jvmMain` и видит только зависимости своего
        // таргета. `JvmRecognizer` существует лишь на JVM, поэтому в
        // `commonMain` его быть не может.
        jvmMain.dependencies {
            implementation(project(":recognizer"))
        }

        androidMain.dependencies {
            implementation(project(":recognizer"))
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.junit.jupiter)
            runtimeOnly(libs.junit.platform.launcher)
        }
    }
}

android {
    namespace = "org.judgeassistant.app"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// ПК-версия — инструмент разработчика: запускается из консоли, без интерфейса.
// Плагин `application` сюда не подходит: он приносит плагин `java`, который
// несовместим с Android-плагином в одном модуле. Поэтому запуск — обычный
// JavaExec, направленный на JVM-таргет.
//
// Конфигурация запуска описана один раз — здесь, потому что только модуль
// знает свой classpath и главный класс. Корневая задача `run` берёт эти
// значения и выполняет программу; сама она ничего не дублирует.
val jvmMainCompilation = kotlin.jvm().compilations.getByName("main")

extra["appMainClass"] = "org.judgeassistant.app.MainKt"
extra["appRuntimeClasspath"] = jvmMainCompilation.output.allOutputs +
    jvmMainCompilation.runtimeDependencyFiles!!
extra["appCompileTaskPath"] = jvmMainCompilation.compileTaskProvider.name

// Задача названа `runApp`, а не `run`: запуск должен быть одним действием
// с одним видимым именем, и это имя (`run`) объявлено в корне проекта.
tasks.register<JavaExec>("runApp") {
    dependsOn(jvmMainCompilation.compileTaskProvider)

    mainClass.set("org.judgeassistant.app.MainKt")
    classpath = jvmMainCompilation.output.allOutputs +
        jvmMainCompilation.runtimeDependencyFiles!!
    // Папка протоколов задана относительно корня проекта, а не модуля.
    workingDir = rootProject.projectDir
}
