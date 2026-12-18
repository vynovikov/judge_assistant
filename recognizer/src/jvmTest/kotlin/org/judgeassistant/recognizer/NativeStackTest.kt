package org.judgeassistant.recognizer

import org.bytedeco.javacpp.FloatPointer
import org.bytedeco.javacpp.indexer.UByteIndexer
import org.bytedeco.opencv.global.opencv_core
import org.bytedeco.opencv.global.opencv_imgproc
import org.bytedeco.opencv.opencv_core.Mat
import org.bytedeco.opencv.opencv_core.MatVector
import org.bytedeco.opencv.opencv_core.Rect
import org.bytedeco.opencv.opencv_core.Scalar
import org.bytedeco.opencv.opencv_core.Size
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Проверяет, что нативные библиотеки, на которых стоит конвейер распознавания,
 * доступны и работают на JVM. Точность здесь не проверяется — только
 * работоспособность операций, из которых состоит конвейер.
 */
class NativeStackTest {

    /**
     * Матрица 4x1 из точек `(x, y)` — формат, который принимает
     * `getPerspectiveTransform`. `Point2f` в поставке JavaCPP наследует
     * `FloatPointer`, поэтому точки задаются одним массивом.
     */
    private fun pointsOf(vararg xy: Float): Mat =
        Mat(4, 1, opencv_core.CV_32FC2, FloatPointer(*xy))

    /** Считает пиксели ярче 200 — «белые» для одноканального изображения. */
    private fun countWhite(mat: Mat): Int {
        val indexer = mat.createIndexer<UByteIndexer>()
        try {
            var white = 0
            for (row in 0 until mat.rows()) {
                for (col in 0 until mat.cols()) {
                    if (indexer.get(row.toLong(), col.toLong()).toInt() > 200) white++
                }
            }
            return white
        } finally {
            indexer.release()
        }
    }

    private fun pixelAt(mat: Mat, row: Int, col: Int): Int {
        val indexer = mat.createIndexer<UByteIndexer>()
        try {
            return indexer.get(row.toLong(), col.toLong()).toInt() and 0xFF
        } finally {
            indexer.release()
        }
    }

    @Test
    fun `OpenCV загружается и warpPerspective выпрямляет лист`() {
        // Белый прямоугольник 100x50 в чёрном изображении 200x200: имитация
        // листа, снятого под углом.
        Mat(200, 200, opencv_core.CV_8UC1, Scalar(0.0)).use { src ->
            opencv_imgproc.rectangle(src, Rect(50, 75, 100, 50), Scalar(255.0), -1, opencv_imgproc.LINE_8, 0)
            assertEquals(100 * 50, countWhite(src), "Прямоугольник должен быть залит целиком")

            // Углы прямоугольника: левый верх, правый верх, правый низ, левый низ.
            pointsOf(50f, 75f, 150f, 75f, 150f, 125f, 50f, 125f).use { srcPoints ->
                // Выпрямленный лист занимает кадр 400x200 целиком.
                pointsOf(0f, 0f, 400f, 0f, 400f, 200f, 0f, 200f).use { dstPoints ->
                    val transform = opencv_imgproc.getPerspectiveTransform(srcPoints, dstPoints)
                    val dst = Mat()
                    try {
                        opencv_imgproc.warpPerspective(
                            src,
                            dst,
                            transform,
                            Size(400, 200),
                            opencv_imgproc.INTER_LINEAR,
                            opencv_core.BORDER_CONSTANT,
                            Scalar(0.0),
                        )

                        assertEquals(400, dst.cols(), "Ширина выпрямленного листа")
                        assertEquals(200, dst.rows(), "Высота выпрямленного листа")

                        // Лист занимает кадр целиком, поэтому белым должно быть
                        // почти всё изображение, а центр — обязательно.
                        val white = countWhite(dst)
                        assertTrue(
                            white > 400 * 200 * 9 / 10,
                            "После выпрямления лист должен заполнять кадр, белых пикселей $white",
                        )
                        assertTrue(
                            pixelAt(dst, 100, 200) > 200,
                            "Центр выпрямленного листа должен быть белым",
                        )
                    } finally {
                        dst.release()
                        transform.release()
                    }
                }
            }
        }
    }

    @Test
    fun `адаптивная бинаризация выделяет линии на неравномерном фоне`() {
        // Адаптивная бинаризация выбрана потому, что глобальный порог Оцу
        // теряет линии на реальных фото. Проверяем саму операцию.
        Mat(80, 80, opencv_core.CV_8UC1, Scalar(0.0)).use { src ->
            // Градиент фона: слева темно, справа светло.
            val indexer = src.createIndexer<UByteIndexer>()
            try {
                for (row in 0 until src.rows()) {
                    for (col in 0 until src.cols()) {
                        indexer.put(row.toLong(), col.toLong(), col * 2)
                    }
                }
            } finally {
                indexer.release()
            }

            // Вертикальная тёмная линия поверх градиента.
            opencv_imgproc.rectangle(src, Rect(40, 0, 1, 80), Scalar(0.0), -1, opencv_imgproc.LINE_8, 0)

            val dst = Mat()
            try {
                opencv_imgproc.adaptiveThreshold(
                    src,
                    dst,
                    255.0,
                    opencv_imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                    opencv_imgproc.THRESH_BINARY,
                    11,
                    2.0,
                )
                assertEquals(80, dst.cols())
                assertEquals(80, dst.rows())
                // Линия должна выделиться нулём на фоне 255.
                assertEquals(0, pixelAt(dst, 40, 40), "Тёмная линия должна остаться тёмной")
                assertEquals(255, pixelAt(dst, 40, 10), "Фон слева должен стать белым")
                assertEquals(255, pixelAt(dst, 40, 70), "Фон справа должен стать белым")
            } finally {
                dst.release()
            }
        }
    }

    @Test
    fun `морфология выделяет горизонтальные линии`() {
        // Операция, которой ищется сетка таблицы.
        Mat(80, 120, opencv_core.CV_8UC1, Scalar(0.0)).use { src ->
            opencv_imgproc.rectangle(src, Rect(10, 40, 100, 1), Scalar(255.0), -1, opencv_imgproc.LINE_8, 0)
            opencv_imgproc.rectangle(src, Rect(60, 10, 1, 60), Scalar(255.0), -1, opencv_imgproc.LINE_8, 0)

            val horizontal = opencv_imgproc.getStructuringElement(opencv_imgproc.MORPH_RECT, Size(20, 1))
            val dst = Mat()
            try {
                opencv_imgproc.morphologyEx(src, dst, opencv_imgproc.MORPH_OPEN, horizontal)
                assertEquals(120, dst.cols())
                assertEquals(80, dst.rows())
                assertTrue(
                    pixelAt(dst, 40, 50) > 200,
                    "Горизонтальная линия должна сохраниться",
                )
                // Короткий вертикальный штрих высотой 60 px короче ядра 20... он
                // длиннее по вертикали, но ядро горизонтальное, поэтому штрих
                // шириной 1 px удаляется.
                assertTrue(
                    pixelAt(dst, 30, 60) < 100,
                    "Вертикальный штрих шириной 1 px должен быть удалён горизонтальным ядром",
                )
            } finally {
                dst.release()
                horizontal.release()
            }
        }
    }

    @Test
    fun `модуль ArUco доступен и словарь DICT_4X4_50 создаётся`() {
        // Словарь маркеров задан решением проекта: DICT_4X4_50, идентификаторы 0-3.
        val dictionary = org.bytedeco.opencv.global.opencv_objdetect.getPredefinedDictionary(
            org.bytedeco.opencv.global.opencv_objdetect.DICT_4X4_50,
        )
        try {
            assertEquals(50, dictionary.bytesList().rows(), "Число маркеров в словаре DICT_4X4_50")
        } finally {
            dictionary.close()
        }
    }

    @Test
    fun `маркер ArUco рисуется и обнаруживается детектором`() {
        // Сквозная проверка той операции, на которой стоит выпрямление листа:
        // маркер id 0 из словаря DICT_4X4_50 должен быть найден.
        val dictionary = org.bytedeco.opencv.global.opencv_objdetect.getPredefinedDictionary(
            org.bytedeco.opencv.global.opencv_objdetect.DICT_4X4_50,
        )
        val marker = Mat()
        val detector = org.bytedeco.opencv.opencv_objdetect.ArucoDetector(
            dictionary,
            org.bytedeco.opencv.opencv_objdetect.DetectorParameters(),
            org.bytedeco.opencv.opencv_objdetect.RefineParameters(),
        )

        try {
            // Маркер рисуется в белом поле: детектору ArUco нужен запас
            // (quiet zone) вокруг маркера, иначе его рамка сливается с краем
            // изображения и маркер не находится. На бланке это поле задаётся
            // отступом маркера от края листа.
            val markerSize = 120
            val margin = 40
            val canvas = Mat(
                markerSize + 2 * margin,
                markerSize + 2 * margin,
                opencv_core.CV_8UC1,
                Scalar(255.0),
            )

            try {
                org.bytedeco.opencv.global.opencv_objdetect.generateImageMarker(
                    dictionary,
                    0,
                    markerSize,
                    marker,
                    1,
                )

                val roi = canvas.apply(Rect(margin, margin, markerSize, markerSize))
                try {
                    marker.copyTo(roi)
                } finally {
                    roi.release()
                }

                val corners = MatVector()
                val ids = Mat()
                try {
                    detector.detectMarkers(canvas, corners, ids)
                    assertEquals(1L, corners.size(), "На изображении с одним маркером должен найтись один маркер")
                    assertEquals(1, ids.rows(), "Идентификатор маркера должен быть найден")
                    assertEquals(0, ids.ptr(0, 0).get(0L).toInt(), "Найден маркер с идентификатором 0")
                } finally {
                    corners.close()
                    ids.close()
                }
            } finally {
                canvas.close()
            }
        } finally {
            detector.close()
            marker.close()
            dictionary.close()
        }
    }
}
