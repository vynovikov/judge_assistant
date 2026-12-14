"""Тесты простейшего обработчика (handler.build_json / to_json).

Сейчас проверяем элементарную логику скелета: строки -> JSON.
Валидаторы и раскладка по колонкам появятся на следующих этапах.
"""
from __future__ import annotations

import json
import unittest

from handler import build_json, to_json
from recognizer import RecognizedLine


class TestHandlerSkeleton(unittest.TestCase):

    def test_build_json_returns_recognized_lines(self):
        lines = [
            RecognizedLine(text="K1", center_ratio=0.2, top_ratio=0.3),
            RecognizedLine(text="5:00", center_ratio=0.5, top_ratio=0.3),
        ]
        result = build_json(lines)
        self.assertEqual(result.data["recognizedCount"], 2)
        self.assertEqual(result.data["rows"], ["K1", "5:00"])

    def test_to_json_produces_valid_json(self):
        lines = [RecognizedLine(text="50", center_ratio=0.4, top_ratio=0.1)]
        out = to_json(lines)
        parsed = json.loads(out)  # должна быть валидной JSON
        self.assertEqual(parsed["rows"], ["50"])

    def test_empty_input(self):
        result = build_json([])
        self.assertEqual(result.data["recognizedCount"], 0)
        self.assertEqual(result.data["rows"], [])


if __name__ == "__main__":
    unittest.main()
