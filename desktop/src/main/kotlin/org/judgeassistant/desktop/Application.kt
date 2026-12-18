package org.judgeassistant.desktop

import org.judgeassistant.domain.recognition.RecognizeProtocolsUseCase
import org.judgeassistant.domain.recognition.Recognizer
import org.judgeassistant.recognizer.JvmRecognizer
import java.io.File

/**
 * Приложение: сборка зависимостей и запуск сценария обработки.
 *
 * Единственное место, где известно, какая реализация [Recognizer]
 * используется. Домен о реализациях не знает — он получает готовый сценарий.
 * Благодаря этому смена реализации распознавания (ПК, Android, подставная
 * в тестах) не требует изменений в доменной логике.
 *
 * @property protocolsDir папка с фотографиями протоколов
 */
class Application(private val protocolsDir: File) {

    /**
     * Собирает приложение и выполняет обработку.
     *
     * Каждый запуск создаёт новый сценарий: он не хранит состояние между
     * вызовами, и повторный запуск не зависит от предыдущего.
     */
    fun run() {
        println("Judge Assistant — ПК-версия (инструмент разработчика)")
        println("Папка протоколов: ${protocolsDir.absolutePath}")
        println()

        val useCase = RecognizeProtocolsUseCase(recognizerFor(protocolsDir))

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

    /** Выбирает реализацию распознавания под текущую платформу. */
    private fun recognizerFor(protocolsDir: File): Recognizer =
        JvmRecognizer(protocolsDir)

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
}
