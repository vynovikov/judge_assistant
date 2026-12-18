package org.judgeassistant.domain.recognition

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Подставная реализация распознавания: ни моделей, ни OpenCV, ни изображений.
 * Возвращает заранее заданный результат.
 */
private class StubRecognizer(private val result: RecognitionResult) : Recognizer {
    var callCount = 0
        private set

    override fun recognize(): RecognitionResult {
        callCount++
        return result
    }
}

/** Пример доменной логики, потребляющей распознавание через интерфейс. */
private class FakeDomainLogic(private val recognizer: Recognizer) {
    /** Собирает ворота, встреченные на листах, — без обращения к распознаванию напрямую. */
    fun gatesSeen(): Set<Int> =
        recognizer.recognize().sheets.flatMap { it.cells.keys }.toSet()

    /** Перечисляет проблемные листы. */
    fun problematicSheets(): List<String> =
        recognizer.recognize().sheets.filter { it.isProblematic }.map { it.fileName }
}

class RecognizerBoundaryTest {

    private fun sheet(
        fileName: String,
        cells: Map<Int, RecognizedCell> = emptyMap(),
        problem: RecognitionProblem? = null,
    ) = RecognizedSheet(fileName, cells, problem)

    private fun cell(value: String?, confidence: Double) = RecognizedCell(value, confidence)

    @Test
    fun `доменная логика работает с подставной реализацией без распознавания и моделей`() {
        val stub = StubRecognizer(
            RecognitionResult(
                sheets = listOf(
                    sheet("photo_1.jpg", mapOf(1 to cell("2", 0.96), 2 to cell("50", 0.91))),
                    sheet("photo_2.jpg", mapOf(3 to cell("0", 0.99))),
                ),
            ),
        )

        val logic = FakeDomainLogic(stub)

        assertEquals(setOf(1, 2, 3), logic.gatesSeen())
        assertEquals(1, stub.callCount)
    }

    @Test
    fun `подмена реализации не требует изменений в доменной логике`() {
        val first = StubRecognizer(
            RecognitionResult(listOf(sheet("a.jpg", mapOf(1 to cell("2", 0.9))))),
        )
        val second = StubRecognizer(
            RecognitionResult(listOf(sheet("b.jpg", mapOf(4 to cell("50", 0.8))))),
        )

        // Один и тот же доменный код, две разные реализации — код не меняется.
        assertEquals(setOf(1), FakeDomainLogic(first).gatesSeen())
        assertEquals(setOf(4), FakeDomainLogic(second).gatesSeen())
    }

    @Test
    fun `независимость результата от порядка записей`() {
        val sheets = listOf(
            sheet("p2.jpg", mapOf(3 to cell("2", 0.9))),
            sheet("p1.jpg", mapOf(1 to cell("0", 0.95))),
        )

        val forward = FakeDomainLogic(StubRecognizer(RecognitionResult(sheets))).gatesSeen()
        val reversed = FakeDomainLogic(
            StubRecognizer(RecognitionResult(sheets.reversed())),
        ).gatesSeen()

        assertEquals(forward, reversed)
    }

    @Test
    fun `нераспознанное изображение помечается и не прерывает обработку остальных`() {
        val stub = StubRecognizer(
            RecognitionResult(
                sheets = listOf(
                    sheet("ok.jpg", mapOf(1 to cell("2", 0.9))),
                    sheet(
                        "bad.jpg",
                        problem = RecognitionProblem.GridNotDetected(columnsFound = 4, rowsFound = 0),
                    ),
                ),
            ),
        )

        assertEquals(listOf("bad.jpg"), FakeDomainLogic(stub).problematicSheets())
    }

    @Test
    fun `нераспознанная ячейка отличается от ячейки со значением ноль`() {
        val unrecognized = cell(value = null, confidence = 0.0)
        val zero = cell(value = "0", confidence = 0.99)

        assertTrue(unrecognized.isUnrecognized)
        assertFalse(zero.isUnrecognized)
        assertEquals(0.0, unrecognized.confidence)
        assertNotNull(zero.value)
    }

    @Test
    fun `сообщение о проблеме описывает причину`() {
        assertEquals(
            "Опорные точки листа не найдены",
            RecognitionProblem.ReferencePointsNotFound.message,
        )
        assertEquals(
            "Сетка таблицы не обнаружена: колонок 4, строк 0",
            RecognitionProblem.GridNotDetected(4, 0).message,
        )
        assertEquals(
            "Изображение не прочитано: повреждённый файл",
            RecognitionProblem.ImageUnreadable("повреждённый файл").message,
        )
    }

    @Test
    fun `уверенность вне диапазона отвергается`() {
        val error = runCatching { cell("2", 1.5) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException, "Ожидалось IllegalArgumentException, получено $error")
    }
}
