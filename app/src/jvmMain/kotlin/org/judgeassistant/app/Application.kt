package org.judgeassistant.app

import org.judgeassistant.domain.recognition.RecognizeProtocolsUseCase
import org.judgeassistant.domain.recognition.Recognizer
import org.judgeassistant.recognizer.JvmRecognizer
import java.io.File

/**
 * Сборка приложения: единственное место, где известно, какая реализация
 * [Recognizer] используется.
 *
 * Домен о реализациях не знает — он получает готовый сценарий. Благодаря
 * этому смена реализации распознавания (ПК, Android, подставная в тестах)
 * не требует изменений в доменной логике.
 */
object Application {

    /** Собирает сценарий обработки для указанной папки протоколов. */
    fun build(protocolsDir: File): RecognizeProtocolsUseCase =
        RecognizeProtocolsUseCase(recognizerFor(protocolsDir))

    /** Выбирает реализацию распознавания под текущую платформу. */
    private fun recognizerFor(protocolsDir: File): Recognizer =
        JvmRecognizer(protocolsDir)
}
