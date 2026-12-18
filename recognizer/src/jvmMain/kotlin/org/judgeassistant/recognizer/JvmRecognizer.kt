package org.judgeassistant.recognizer

import org.judgeassistant.domain.recognition.RecognitionProblem
import org.judgeassistant.domain.recognition.RecognitionResult
import org.judgeassistant.domain.recognition.RecognizedSheet
import org.judgeassistant.domain.recognition.Recognizer
import java.io.File

/**
 * Реализация распознавания для ПК.
 *
 * ПК-версия — инструмент разработчика: она запускает конвейер над папкой
 * `protocols/` и не содержит пользовательского интерфейса.
 *
 * **Состояние: заглушка.** Конвейер (выпрямление по ArUco-маркерам, поиск
 * сетки, нарезка ячеек, перебор предобработок, вызов ONNX-моделей) ещё не
 * перенесён — это задачи 2.1–2.5 изменения `switch-recognizer-to-kotlin-onnx`.
 *
 * Заглушка выполняет только ту часть контракта, которая не требует
 * распознавания: отбор файлов и порядок обработки по требованиям
 * `add-input-protocols-folder`. Ячейки она не читает и возвращает их пустыми,
 * помечая каждый лист как нераспознанный. Это сделано намеренно: результат
 * не должен выглядеть достоверным, пока распознавания нет.
 */
class JvmRecognizer(
    private val protocolsDir: File,
) : Recognizer {

    override fun recognize(): RecognitionResult {
        if (!protocolsDir.exists()) {
            return RecognitionResult(
                sheets = emptyList(),
                warnings = listOf("Папка ${protocolsDir.path} не найдена"),
            )
        }
        if (!protocolsDir.isDirectory) {
            return RecognitionResult(
                sheets = emptyList(),
                warnings = listOf("${protocolsDir.path} не является папкой"),
            )
        }

        val entries = protocolsDir.listFiles().orEmpty()
        val warnings = mutableListOf<String>()

        // Подпапки не обходятся: иначе прошлогодние фото попали бы в текущее
        // соревнование. О наличии подпапок сообщаем, но содержимое не берём.
        val subdirs = entries.filter { it.isDirectory }
        if (subdirs.isNotEmpty()) {
            warnings += "Подпапки не обрабатываются: " +
                subdirs.joinToString { it.name }
        }

        val images = entries
            .filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
            .sortedBy { it.name }

        val skipped = entries
            .filter { it.isFile && it.extension.lowercase() !in IMAGE_EXTENSIONS }
            // `.gitkeep` — служебный файл самого проекта, а не посторонний файл
            // судьи: предупреждать о нём значило бы шуметь на пустой папке.
            .filterNot { it.name == ".gitkeep" }
            .sortedBy { it.name }
        if (skipped.isNotEmpty()) {
            warnings += "Пропущены файлы с неподдерживаемым расширением: " +
                skipped.joinToString { it.name }
        }

        if (images.isEmpty()) {
            return RecognitionResult(
                sheets = emptyList(),
                warnings = warnings + "В папке ${protocolsDir.path} нет изображений",
            )
        }

        // Записи создаются по одной на изображение и в порядке сортировки имён.
        // Ячейки пусты: распознавания нет, поэтому каждый лист помечен как
        // нераспознанный, а не выдан за достоверный.
        val sheets = images.map { file ->
            RecognizedSheet(
                fileName = file.name,
                cells = emptyMap(),
                problem = RecognitionProblem.ImageUnreadable(
                    "распознавание не реализовано: задачи 2.1–2.5",
                ),
            )
        }

        return RecognitionResult(sheets = sheets, warnings = warnings)
    }

    private companion object {
        /** Расширения, которые обрабатываются. Регистр не учитывается. */
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png")
    }
}
