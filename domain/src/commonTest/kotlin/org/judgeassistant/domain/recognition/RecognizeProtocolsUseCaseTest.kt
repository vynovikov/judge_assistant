package org.judgeassistant.domain.recognition

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Проверяет, что сценарий обработки работает с подставной реализацией
 * распознавания: без моделей, без OpenCV, без изображений и без файловой
 * системы.
 */
private class RecordingStubRecognizer(private val result: RecognitionResult) : Recognizer {
    var callCount = 0
        private set

    override fun recognize(): RecognitionResult {
        callCount++
        return result
    }
}

class RecognizeProtocolsUseCaseTest {

    private fun sheet(
        fileName: String,
        cells: Map<Int, RecognizedCell> = emptyMap(),
        problem: RecognitionProblem? = null,
    ) = RecognizedSheet(fileName, cells, problem)

    private fun cell(value: String, confidence: Double = 0.9) = RecognizedCell(value, confidence)

    @Test
    fun `сценарий вызывает recognize у переданного распознавателя`() {
        val recognizer = RecordingStubRecognizer(RecognitionResult(listOf(sheet("a.jpg"))))

        RecognizeProtocolsUseCase(recognizer).work()

        assertEquals(1, recognizer.callCount, "recognize должен быть вызван ровно один раз")
    }

    @Test
    fun `распознанные и проблемные листы разделяются`() {
        val recognizer = RecordingStubRecognizer(
            RecognitionResult(
                sheets = listOf(
                    sheet("ok1.jpg", mapOf(1 to cell("2"))),
                    sheet("bad.jpg", problem = RecognitionProblem.ReferencePointsNotFound),
                    sheet("ok2.jpg", mapOf(2 to cell("50"))),
                ),
            ),
        )

        val outcome = RecognizeProtocolsUseCase(recognizer).work()

        assertEquals(3, outcome.sheets.size, "Все записи должны сохраниться")
        assertEquals(2, outcome.recognizedCount)
        assertEquals(1, outcome.problematicCount)
        assertFalse(outcome.nothingRecognized)
    }

    @Test
    fun `номера ворот собираются с распознанных листов и не дублируются`() {
        val recognizer = RecordingStubRecognizer(
            RecognitionResult(
                sheets = listOf(
                    sheet("p1.jpg", mapOf(1 to cell("2"), 2 to cell("50"))),
                    // Тот же ворот 2 на другом листе и ворот 3.
                    sheet("p2.jpg", mapOf(2 to cell("0"), 3 to cell("2"))),
                    // Нераспознанный лист в сбор ворот не попадает.
                    sheet("bad.jpg", mapOf(9 to cell("2")), RecognitionProblem.ReferencePointsNotFound),
                ),
            ),
        )

        val outcome = RecognizeProtocolsUseCase(recognizer).work()

        assertEquals(setOf(1, 2, 3), outcome.gateNumbers)
    }

    @Test
    fun `порядок записей сохраняется`() {
        val recognizer = RecordingStubRecognizer(
            RecognitionResult(listOf(sheet("a.jpg"), sheet("b.jpg"), sheet("c.jpg"))),
        )

        val outcome = RecognizeProtocolsUseCase(recognizer).work()

        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), outcome.sheets.map { it.fileName })
    }

    @Test
    fun `нераспознанные листы не выдаются за достоверные`() {
        val recognizer = RecordingStubRecognizer(
            RecognitionResult(
                listOf(sheet("bad.jpg", problem = RecognitionProblem.GridNotDetected(4, 0))),
            ),
        )

        val outcome = RecognizeProtocolsUseCase(recognizer).work()

        assertTrue(outcome.nothingRecognized, "Ни один лист не распознан — это должно быть видно")
        assertEquals(0, outcome.recognizedCount)
        assertTrue(outcome.gateNumbers.isEmpty())
    }

    @Test
    fun `пустой результат не считается провалом распознавания`() {
        // Пустая папка — это отсутствие входных данных, а не отказ
        // распознавания: различать эти случаи важно для сообщений.
        val recognizer = RecordingStubRecognizer(
            RecognitionResult(emptyList(), warnings = listOf("нет изображений")),
        )

        val outcome = RecognizeProtocolsUseCase(recognizer).work()

        assertFalse(outcome.nothingRecognized)
        assertEquals(0, outcome.sheets.size)
        assertEquals(listOf("нет изображений"), outcome.warnings)
    }

    @Test
    fun `замечания распознавания передаются без изменений`() {
        val warnings = listOf("Пропущен файл readme.txt", "Подпапки не обрабатываются: old")
        val recognizer = RecordingStubRecognizer(RecognitionResult(listOf(sheet("a.jpg")), warnings))

        val outcome = RecognizeProtocolsUseCase(recognizer).work()

        assertEquals(warnings, outcome.warnings)
    }
}
