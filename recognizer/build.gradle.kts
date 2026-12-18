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
            // Технический слой знает о домене (реализует его интерфейс),
            // домен о техническом слое — нет.
            api(project(":domain"))
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.junit.jupiter)
            runtimeOnly(libs.junit.platform.launcher)
        }

        jvmMain.dependencies {
            implementation(libs.opencv)
            runtimeOnly(libs.openblas)
            runtimeOnly("org.bytedeco:opencv:${libs.versions.opencv.get()}:linux-x86_64")
            runtimeOnly("org.bytedeco:openblas:${libs.versions.openblas.get()}:linux-x86_64")
            runtimeOnly("org.bytedeco:javacpp:${libs.versions.javacpp.get()}:linux-x86_64")
            implementation(libs.onnxruntime.jvm)
        }

        androidMain.dependencies {
            implementation(libs.opencv)
            // На Android нативные библиотеки пакуются под каждую ABI.
            implementation("org.bytedeco:opencv:${libs.versions.opencv.get()}:android-arm64")
            implementation("org.bytedeco:openblas:${libs.versions.openblas.get()}:android-arm64")
            implementation("org.bytedeco:javacpp:${libs.versions.javacpp.get()}:android-arm64")
            implementation(libs.onnxruntime.android)
        }
    }
}

android {
    namespace = "org.judgeassistant.recognizer"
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
    description = "Запускает распознавание протоколов на ПК и печатает результат"

    val jvmMain = kotlin.jvm().compilations.getByName("main")
    dependsOn(jvmMain.compileTaskProvider)

    mainClass.set("org.judgeassistant.recognizer.MainKt")
    classpath = jvmMain.output.allOutputs + jvmMain.runtimeDependencyFiles!!
    // Папка протоколов по умолчанию — в корне проекта, а не в модуле.
    workingDir = rootProject.projectDir

    // Аргументы пробрасываются: `./gradlew :recognizer:run --args="путь"`.
    if (project.hasProperty("args")) {
        args = (project.property("args") as String).split(" ")
    }
}
