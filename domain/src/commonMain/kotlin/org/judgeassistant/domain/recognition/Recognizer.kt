package org.judgeassistant.domain.recognition

/**
 * Граница между доменной логикой и технической частью распознавания.
 *
 * Контракт определён требованиями `protocol-recognition`:
 * по одной записи на изображение, значения ячеек с ключом по номеру ворот,
 * уверенность распознавания. Тип листа, извлечение времени и любые расчёты
 * в обязанности `Recognizer` не входят — это домен.
 */
interface Recognizer {
    /**
     * Обрабатывает все изображения источника.
     *
     * Порядок записей в результате на смысл не влияет: тип листа
     * определяется заголовками колонок, а порядок промежуточных листов —
     * номерами ворот. Если изображение не удалось распознать, запись для него
     * всё равно присутствует и помечена как проблемная; обработка остальных
     * изображений не прерывается.
     */
    fun recognize(): RecognitionResult
}

/**
 * Результат распознавания целиком.
 *
 * @property sheets по одной записи на каждое обработанное изображение
 * @property warnings замечания, не прерывающие обработку (например,
 *  пропущенный файл с неподдерживаемым расширением)
 */
data class RecognitionResult(
    val sheets: List<RecognizedSheet>,
    val warnings: List<String> = emptyList(),
)

/**
 * Результат распознавания одного изображения.
 *
 * @property fileName имя исходного файла: однозначно указывает на источник
 * @property cells распознанные значения ячеек с ключом по номеру ворот;
 *  пустая карта означает, что ячейки распознать не удалось
 * @property problem признак проблемного изображения; при `null` изображение
 *  обработано без замечаний
 */
data class RecognizedSheet(
    val fileName: String,
    val cells: Map<Int, RecognizedCell>,
    val problem: RecognitionProblem? = null,
) {
    /** `true`, если лист не удалось распознать. */
    val isProblematic: Boolean get() = problem != null
}

/**
 * Значение одной ячейки.
 *
 * @property value распознанный текст; `null` означает, что ни один вариант
 *  предобработки не дал значения — это отличается от значения `"0"`
 * @property confidence уверенность распознавания в диапазоне `0.0..1.0`;
 *  при нераспознанной ячейке равна `0.0`
 */
data class RecognizedCell(
    val value: String?,
    val confidence: Double,
) {
    init {
        require(confidence in 0.0..1.0) {
            "Уверенность распознавания должна быть в диапазоне 0.0..1.0, получено $confidence"
        }
    }

    /** `true`, если вариант предобработки не дал распознанного значения. */
    val isUnrecognized: Boolean get() = value == null
}

/**
 * Причина, по которой изображение не удалось обработать.
 *
 * Сообщает о проблеме вместо выдачи частичных данных: по требованиям
 * `protocol-recognition` нераспознанное изображение не должно давать
 * неполный результат, выданный за достоверный.
 */
sealed interface RecognitionProblem {
    /** Опорные точки (ArUco-маркеры или углы рамки) не найдены. */
    data object ReferencePointsNotFound : RecognitionProblem

    /** Сетка таблицы не обнаружена или найдена неполной. */
    data class GridNotDetected(val columnsFound: Int, val rowsFound: Int) : RecognitionProblem

    /** Не удалось прочитать изображение. */
    data class ImageUnreadable(val reason: String) : RecognitionProblem

    /** Текст причины для журнала и предупреждений. */
    val message: String
        get() = when (this) {
            ReferencePointsNotFound -> "Опорные точки листа не найдены"
            is GridNotDetected -> "Сетка таблицы не обнаружена: колонок $columnsFound, строк $rowsFound"
            is ImageUnreadable -> "Изображение не прочитано: $reason"
        }
}
