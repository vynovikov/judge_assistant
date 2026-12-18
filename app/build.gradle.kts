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
// несовместим с Android-плагином в одном модуле. Поэтому задача `run` —
// обычный JavaExec, направленный на JVM-таргет.
tasks.register<JavaExec>("run") {
    group = "application"
    description = "Запускает обработку протоколов на ПК и печатает результат"

    val jvmMain = kotlin.jvm().compilations.getByName("main")
    dependsOn(jvmMain.compileTaskProvider)

    mainClass.set("org.judgeassistant.app.MainKt")
    classpath = jvmMain.output.allOutputs + jvmMain.runtimeDependencyFiles!!
    // Папка протоколов по умолчанию — в корне проекта, а не в модуле.
    workingDir = rootProject.projectDir

    // Аргументы пробрасываются: `./gradlew :app:run -Pargs="путь"`.
    if (project.hasProperty("args")) {
        args = (project.property("args") as String).split(" ")
    }
}
