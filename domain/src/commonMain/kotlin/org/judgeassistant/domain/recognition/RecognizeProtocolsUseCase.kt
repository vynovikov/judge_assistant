package org.judgeassistant.domain.recognition

/**
 * Сценарий обработки соревнования.
 *
 * Получает распознавание через интерфейс [Recognizer] и не знает, откуда
 * берутся изображения и как они читаются: это забота технического слоя.
 * Домен не зависит ни от Android, ни от OpenCV, ни от файловой системы —
 * поэтому сценарий проверяется с подставной реализацией, без моделей
 * и без изображений.
 *
 * @property recognizer источник распознанных листов
 */
class RecognizeProtocolsUseCase(
    private val recognizer: Recognizer,
) {

    /**
     * Выполняет обработку: получает результат распознавания и разбирает его.
     *
     * Смысловая обработка (определение типа листа, сборка попыток, расчёт,
     * валидация) добавляется изменениями `implement-scoring-and-validation`
     * и `use-sheet-numbers-and-attempt-columns`. Сейчас сценарий приводит
     * результат к виду, пригодному для показа: он не выдаёт нераспознанные
     * листы за достоверные и отделяет замечания от данных.
     */
    fun work(): Outcome {
        val result = recognizer.recognize()

        val recognized = result.sheets.filterNot { it.isProblematic }
        val problematic = result.sheets.filter { it.isProblematic }

        return Outcome(
            // Порядок записей сохраняется: смысл результата не должен зависеть
            // от порядка, но и менять его без причины не следует.
            sheets = result.sheets,
            recognizedCount = recognized.size,
            problematicCount = problematic.size,
            gateNumbers = recognized.flatMap { it.cells.keys }.toSortedSet(),
            warnings = result.warnings,
        )
    }

    /**
     * Результат обработки.
     *
     * @property sheets все записи распознавания, включая нераспознанные
     * @property recognizedCount число листов без замечаний
     * @property problematicCount число нераспознанных листов
     * @property gateNumbers номера ворот, встреченные на распознанных листах
     * @property warnings замечания, не прерывающие обработку
     */
    data class Outcome(
        val sheets: List<RecognizedSheet>,
        val recognizedCount: Int,
        val problematicCount: Int,
        val gateNumbers: Set<Int>,
        val warnings: List<String>,
    ) {
        /** `true`, если ни один лист не распознан. */
        val nothingRecognized: Boolean
            get() = sheets.isNotEmpty() && recognizedCount == 0
    }
}
