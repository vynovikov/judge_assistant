package org.judgeassistant.app

import org.judgeassistant.domain.recognition.RecognizeProtocolsUseCase
import java.io.File

/**
 * Точка входа ПК-версии.
 *
 * Запуск: `./gradlew :app:run`
 *
 * Делает только две вещи: собирает приложение и печатает то, что вернул
 * сценарий. Доменной логики здесь нет — она в `:domain`, и точка входа
 * знает о ней ровно столько, сколько нужно для вызова [RecognizeProtocolsUseCase.work].
 *
 * Живёт в модуле `:app`, а не в `:recognizer`: владелец сценария запуска —
 * приложение, а `:recognizer` остаётся библиотекой распознавания без точки
 * входа и без представления о том, как его запускают.
 *
 * Пользовательского интерфейса нет намеренно: ПК-версия — инструмент
 * разработчика, а не рабочее место судьи.
 */
fun main(args: Array<String>) {
    val dir = File(args.firstOrNull() ?: "protocols")

    println("Judge Assistant — ПК-версия (инструмент разработчика)")
    println("Папка протоколов: ${dir.absolutePath}")
    println()

    val useCase = Application.build(dir)

    runCatching { useCase.work() }.fold(
        onSuccess = { printOutcome(it) },
        onFailure = { error ->
            println("Обработка не выполнена: ${error::class.simpleName}: ${error.message}")
            println()
            println("Это заглушка: конвейер распознавания ещё не перенесён.")
            println("Ожидаемые задачи — 2.1–2.5 изменения switch-recognizer-to-kotlin-onnx.")
        },
    )
}

private fun printOutcome(outcome: RecognizeProtocolsUseCase.Outcome) {
    println("Записей: ${outcome.sheets.size} " +
        "(распознано ${outcome.recognizedCount}, проблемных ${outcome.problematicCount})")

    if (outcome.gateNumbers.isNotEmpty()) {
        println("Ворота: ${outcome.gateNumbers.joinToString(", ")}")
    }

    if (outcome.sheets.isNotEmpty()) {
        // Ширина колонки имени — по самому длинному имени, чтобы имена
        // не обрезались: по ним результат сопоставляется с исходными файлами.
        val nameWidth = outcome.sheets.maxOf { it.fileName.length }.coerceAtLeast(4)

        println()
        println("${"Файл".padEnd(nameWidth)}  Ячеек  Состояние")
        println("-".repeat(nameWidth + 30))
        for (sheet in outcome.sheets) {
            val cells = sheet.cells.size.toString().padEnd(6)
            val state = sheet.problem?.message ?: "распознан"
            println("${sheet.fileName.padEnd(nameWidth)}  $cells $state")
        }
    }

    if (outcome.warnings.isNotEmpty()) {
        println()
        println("Предупреждения:")
        outcome.warnings.forEach { println("  - $it") }
    }

    if (outcome.nothingRecognized) {
        println()
        println("Ни один лист не распознан: конвейер распознавания не перенесён,")
        println("ячейки не читаются. Ожидаемые задачи — 2.1–2.5 изменения")
        println("switch-recognizer-to-kotlin-onnx.")
    }
}
