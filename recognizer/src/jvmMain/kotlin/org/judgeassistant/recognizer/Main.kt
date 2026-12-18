package org.judgeassistant.recognizer

import org.judgeassistant.domain.recognition.RecognitionResult
import java.io.File

/**
 * Точка входа ПК-версии: вызывает `Recognizer` и печатает то, что он вернул.
 *
 * Запуск: `./gradlew :recognizer:run`
 *
 * Пользовательского интерфейса нет намеренно — ПК-версия является инструментом
 * разработчика. Вывод идёт в консоль, чтобы результат распознавания можно было
 * сверить с исходными фотографиями.
 *
 * Путь к папке протоколов можно задать аргументом; по умолчанию берётся
 * `protocols/` в корне проекта.
 */
fun main(args: Array<String>) {
    val dir = File(args.firstOrNull() ?: "protocols")

    println("Judge Assistant — ПК-версия (инструмент разработчика)")
    println("Папка протоколов: ${dir.absolutePath}")
    println()

    val recognizer = JvmRecognizer(dir)

    // Реализация может упасть: пока это заглушка, но и в дальнейшем отказ
    // распознавания не должен выглядеть как пустой успешный результат.
    val result = runCatching { recognizer.recognize() }

    result.fold(
        onSuccess = { printResult(it) },
        onFailure = { error ->
            println("Обработка не выполнена: ${error::class.simpleName}: ${error.message}")
            println()
            println("Это заглушка: конвейер распознавания ещё не перенесён.")
            println("Ожидаемые задачи — 2.1–2.5 изменения switch-recognizer-to-kotlin-onnx.")
        },
    )
}

private fun printResult(result: RecognitionResult) {
    println("Записей: ${result.sheets.size}")

    if (result.sheets.isNotEmpty()) {
        // Ширина колонки имени — по самому длинному имени, чтобы имена не
        // обрезались: по ним результат сопоставляется с исходными файлами.
        val nameWidth = result.sheets.maxOf { it.fileName.length }.coerceAtLeast(4)

        println()
        println("${"Файл".padEnd(nameWidth)}  Ячеек  Состояние")
        println("-".repeat(nameWidth + 30))
        for (sheet in result.sheets) {
            val cells = sheet.cells.size.toString().padEnd(6)
            val state = sheet.problem?.message ?: "распознан"
            println("${sheet.fileName.padEnd(nameWidth)}  $cells $state")
        }
    }

    if (result.warnings.isNotEmpty()) {
        println()
        println("Предупреждения:")
        result.warnings.forEach { println("  - $it") }
    }

    println()
    println("Заглушка: конвейер распознавания не перенесён, ячейки не читаются.")
    println("Ожидаемые задачи — 2.1–2.5 изменения switch-recognizer-to-kotlin-onnx.")
}
