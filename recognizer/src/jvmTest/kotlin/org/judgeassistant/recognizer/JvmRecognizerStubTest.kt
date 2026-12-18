package org.judgeassistant.recognizer

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Проверяет часть контракта `Recognizer`, которая не зависит от распознавания:
 * отбор файлов, порядок обработки и поведение при отсутствии входных данных.
 *
 * Требования взяты из изменения `add-input-protocols-folder` («Входная папка
 * с фотографиями протоколов», «Отбор файлов изображений», «Порядок обработки
 * файлов»). Точность распознавания здесь не проверяется: распознавания ещё нет.
 */
class JvmRecognizerStubTest {

    private lateinit var dir: File

    @BeforeEach
    fun setUp() {
        dir = Files.createTempDirectory("protocols-test").toFile()
    }

    @AfterEach
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun file(name: String): File = File(dir, name).apply { writeText("не изображение") }

    @Test
    fun `обрабатываются только поддерживаемые расширения, без учёта регистра`() {
        file("a.jpg")
        file("b.JPG")
        file("c.PnG")
        file("d.jpeg")
        file("e.txt")
        file("f.pdf")

        val result = JvmRecognizer(dir).recognize()

        assertEquals(
            listOf("a.jpg", "b.JPG", "c.PnG", "d.jpeg"),
            result.sheets.map { it.fileName },
        )
    }

    @Test
    fun `посторонние файлы пропускаются с предупреждением, обработка продолжается`() {
        file("a.jpg")
        file("readme.txt")
        file("scan.pdf")

        val result = JvmRecognizer(dir).recognize()

        assertEquals(1, result.sheets.size, "Изображение должно быть обработано")
        val warning = result.warnings.single { it.contains("неподдерживаемым расширением") }
        assertTrue(warning.contains("readme.txt"), "Предупреждение должно содержать пропущенный файл")
        assertTrue(warning.contains("scan.pdf"), "Предупреждение должно содержать пропущенный файл")
    }

    @Test
    fun `файлы идут в порядке сортировки по имени, а не файловой системы`() {
        // Лексикографический порядок: photo_10 идёт до photo_2.
        file("photo_10.jpg")
        file("photo_2.jpg")
        file("photo_1.jpg")

        val result = JvmRecognizer(dir).recognize()

        assertEquals(
            listOf("photo_1.jpg", "photo_10.jpg", "photo_2.jpg"),
            result.sheets.map { it.fileName },
        )
    }

    @Test
    fun `подпапки не обходятся, но о них сообщается`() {
        file("a.jpg")
        val nested = File(dir, "прошлый-год").apply { mkdirs() }
        File(nested, "old.jpg").writeText("не изображение")

        val result = JvmRecognizer(dir).recognize()

        assertEquals(listOf("a.jpg"), result.sheets.map { it.fileName })
        assertTrue(
            result.warnings.any { it.contains("Подпапки не обрабатываются") },
            "О наличии подпапок должно быть предупреждение",
        )
    }

    @Test
    fun `отсутствие папки даёт ошибку без частичного результата`() {
        val missing = File(dir, "нет-такой-папки")

        val result = JvmRecognizer(missing).recognize()

        assertTrue(result.sheets.isEmpty(), "Частичный результат формироваться не должен")
        assertTrue(result.warnings.any { it.contains("не найдена") })
    }

    @Test
    fun `пустая папка не возвращает пустой массив как успешный результат`() {
        val result = JvmRecognizer(dir).recognize()

        assertTrue(result.sheets.isEmpty())
        assertTrue(
            result.warnings.any { it.contains("нет изображений") },
            "Пустая папка должна быть отличима от успешной обработки",
        )
    }

    @Test
    fun `служебный gitkeep не считается посторонним файлом`() {
        file(".gitkeep")
        file("a.jpg")

        val result = JvmRecognizer(dir).recognize()

        assertTrue(
            result.warnings.none { it.contains(".gitkeep") },
            "Служебный файл проекта не должен попадать в предупреждения",
        )
    }

    @Test
    fun `нераспознанный лист помечен и не выдаётся за достоверный`() {
        // Пока конвейер не перенесён, ни один лист не может считаться
        // распознанным: пустые ячейки без пометки выглядели бы как результат.
        file("a.jpg")

        val result = JvmRecognizer(dir).recognize()

        val sheet = result.sheets.single()
        assertTrue(sheet.isProblematic, "Лист должен быть помечен как проблемный")
        assertTrue(sheet.cells.isEmpty(), "Ячейки не читаются, пока нет распознавания")
    }

    @Test
    fun `путь к файлу вместо папки обрабатывается без падения`() {
        val notADir = file("a.jpg")

        val result = JvmRecognizer(notADir).recognize()

        assertTrue(result.sheets.isEmpty())
        assertTrue(result.warnings.any { it.contains("не является папкой") })
    }
}
