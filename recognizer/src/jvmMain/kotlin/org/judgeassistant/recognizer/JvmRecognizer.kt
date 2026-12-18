package org.judgeassistant.recognizer

import org.judgeassistant.domain.recognition.Recognizer
import org.judgeassistant.domain.recognition.RecognitionResult

/**
 * Реализация распознавания для ПК.
 *
 * ПК-версия — инструмент разработчика: она запускает конвейер над папкой
 * `protocols/` и не содержит пользовательского интерфейса.
 *
 * Конвейер (выпрямление по ArUco-маркерам, поиск сетки, нарезка ячеек,
 * перебор предобработок, вызов ONNX-моделей) переносится отдельными задачами
 * изменения `switch-recognizer-to-kotlin-onnx`. Сейчас реализована только
 * граница: она объявлена и подключена к домену.
 */
class JvmRecognizer(
    private val protocolsDir: String,
) : Recognizer {

    override fun recognize(): RecognitionResult {
        TODO("Конвейер распознавания переносится задачами 2.1–2.5")
    }
}
