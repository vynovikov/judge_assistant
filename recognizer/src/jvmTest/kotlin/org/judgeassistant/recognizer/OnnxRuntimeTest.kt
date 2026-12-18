package org.judgeassistant.recognizer

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.junit.jupiter.api.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Проверяет, что ONNX Runtime доступен на JVM и готов запускать модели
 * распознавания.
 *
 * Сами модели `PP-OCRv6_det_small`, `PP-OCRv6_rec_small` и определитель
 * поворота в репозиторий пока не добавлены (задача 1.4 изменения
 * `switch-recognizer-to-kotlin-onnx`), поэтому здесь проверяется загрузка
 * библиотеки и её API, а не вывод модели.
 */
class OnnxRuntimeTest {

    @Test
    fun `ONNX Runtime загружается и сообщает версию`() {
        val environment = OrtEnvironment.getEnvironment()
        assertNotNull(environment, "Среда ONNX Runtime должна создаваться")

        val version = environment.version
        assertNotNull(version, "Версия ONNX Runtime должна быть доступна")
        assertTrue(version.isNotBlank(), "Версия ONNX Runtime не должна быть пустой")
        println("ONNX Runtime версия: $version")
    }

    @Test
    fun `параметры сессии настраиваются без обращения к сети`() {
        val options = OrtSession.SessionOptions()
        try {
            // Уровень оптимизации задаётся локально; сеть не участвует.
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            options.setIntraOpNumThreads(1)
        } finally {
            options.close()
        }
    }
}
