"""Модуль распознавания (OCR) — десктопный вариант.

Реализация использует rapidocr v3 с rec-моделью для КИРИЛЛИЦЫ
(LangRec.CYRILLIC), поэтому русские фамилии и заголовки распознаются
корректно. Раньше default-модель (китайско-латинский словарь) ломала
кириллицу в похожие латинские буквы (Канатоходов → KaHaTOXOAOB).

Интерфейс максимально простой и единый для обоих вариантов (десктоп/Android):
на вход — путь к файлу изображения, на выход — список RecognizedLine.
На Android тот же интерфейс реализует ML Kit, поэтому handler-модуль
не зависит от того, какой OCR используется.
"""
from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True)
class RecognizedLine:
    """Одна распознанная строка текста + грубая горизонтальная позиция.

    center_ratio: положение мыса строки по горизонтали в долях ширины
                  изображения (0.0 — левый край, 1.0 — правый).
    top_ratio:    вертикальная позиция в долях высоты (0.0 — верх).
    """
    text: str
    center_ratio: float
    top_ratio: float

    def __str__(self) -> str:
        return f"RecognizedLine(text={self.text!r}, cx={self.center_ratio:.3f}, ty={self.top_ratio:.3f})"


class OcrEngine:
    """Обёртка над rapidocr (кириллическая rec-модель) с ленивой инициализацией."""

    def __init__(self) -> None:
        self._ocr = None
        self._page_hw: tuple[int, int] | None = None

    def _ensure_loaded(self) -> None:
        if self._ocr is None:
            from rapidocr import EngineType, LangRec, ModelType, OCRVersion, RapidOCR

            self._ocr = RapidOCR(
                params={
                    "Rec.lang_type": LangRec.CYRILLIC,
                    "Rec.model_type": ModelType.MOBILE,
                    "Rec.ocr_version": OCRVersion.PPOCRV5,
                    "Rec.engine_type": EngineType.ONNXRUNTIME,
                }
            )

    def recognize(self, image_path: str | Path) -> list[RecognizedLine]:
        """Распознать текст на изображении, вернуть упорядоченные строки.

        rapidocr v3 возвращает RapidOCROutput с полями .txts (строки) и
        .boxes (numpy (N,4,2), координаты в пикселях). center_ratio/top_ratio
        считаем как доли ширины/высоты исходного изображения.
        """
        self._ensure_loaded()
        path = str(image_path)
        self._page_hw = self._image_size(image_path)
        if self._page_hw is None:
            return []

        result = self._ocr(path)
        texts = list(result.txts or ())
        boxes = result.boxes.tolist() if result.boxes is not None else []

        lines: list[RecognizedLine] = []
        for text, box in zip(texts, boxes):
            if not text:
                continue
            lines.append(self._box_to_line(text, box))

        self._sort(lines)
        return lines

    @staticmethod
    def _image_size(image_path) -> tuple[int, int] | None:
        """Ширина и высота картинки в пикселях."""
        try:
            from PIL import Image

            with Image.open(image_path) as im:
                return im.size  # (width, height)
        except Exception:  # noqa: BLE001
            return None

    def _box_to_line(self, text: str, box) -> "RecognizedLine":
        """Собрать RecognizedLine из текста и box rapidocr.

        box — numpy/map-совместимый список из 4 точек [x, y] в пикселях.
        center_ratio/top_ratio нормируем на ширину/высоту страницы.
        """
        w, h = self._page_hw or (1, 1)
        if box is not None and len(box) >= 1:
            xs = [float(p[0]) for p in box]
            ys = [float(p[1]) for p in box]
            cx = round((min(xs) + max(xs)) / 2.0 / w, 4)
            ty = round(min(ys) / h, 4)
        else:
            cx, ty = 0.0, 0.0
        return RecognizedLine(text=text, center_ratio=cx, top_ratio=ty)

    @staticmethod
    def _sort(lines: list["RecognizedLine"]) -> None:
        lines.sort(key=lambda l: (round(l.top_ratio, 3), l.center_ratio))


# --- Единая точка вызова для десктопа ----------------------------------

def recognize_image(image_path: str | Path) -> list[RecognizedLine]:
    """Удобная функция-фасад: распознать изображение, вернуть строки."""
    return OcrEngine().recognize(image_path)
