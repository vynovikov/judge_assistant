package org.judgeassistant.recognizer

import org.judgeassistant.domain.recognition.Recognizer
import org.judgeassistant.domain.recognition.RecognitionResult

/**
 * Реализация распознавания для Android.
 *
 * Использует тот же конвейер и те же ONNX-модели, что и ПК-версия: результат
 * не должен зависеть от платформы. Отличие — источник изображений: на Android
 * это галерея и хранилище, а не папка `protocols/`, поэтому источник передаётся
 * извне.
 *
 * Перенос конвейера выполняется задачами изменения
 * `switch-recognizer-to-kotlin-onnx`.
 */
class AndroidRecognizer(
    private val source: ImageSource,
) : Recognizer {

    /** Источник изображений на Android: галерея или хранилище устройства. */
    fun interface ImageSource {
        /** Возвращает изображения в порядке обработки. */
        fun load(): List<ByteArray>
    }

    override fun recognize(): RecognitionResult {
        TODO("Конвейер распознавания переносится задачами 2.1–2.5")
    }
}
