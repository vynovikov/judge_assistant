"""Модуль обработки данных (единый, на все платформы).

НА ЭТОМ ЭТАПЕ — СКЕЛЕТ: самая простая логика, чтобы убедиться,
что конвейер «распознаватель → обработчик → JSON» работает.

Логика обработчика не привязана к конкретному OCR: она получает на вход
список RecognizedLine и отдаёт JSON. На Android ту же функцию вызывает
ML Kit-распознаватель, поэтому код обработки остаётся одинаковым.
"""
from __future__ import annotations

import json
from dataclasses import dataclass, field, asdict
from typing import Sequence

from recognizer import RecognizedLine


@dataclass
class ParsedResult:
    """Результат обработки: строки + собранный JSON (как dict)."""
    lines: list[RecognizedLine] = field(default_factory=list)
    data: dict = field(default_factory=dict)

    def to_json(self, indent: int = 2) -> str:
        return json.dumps(self.data, ensure_ascii=False, indent=indent)


def build_json(lines: Sequence[RecognizedLine]) -> ParsedResult:
    """Минимальный обработчик: пакует распознанные строки в JSON.

    Пока просто кладёт все распознанные строки в список. Разбиение на
    колонки таблицы, валидаторы и флаги «сомнительных» полей добавим
    на следующих этапах, когда убедимся, что оба OCR работают.
    """
    raw_lines = [l.text for l in lines]

    data = {
        "recognizedCount": len(raw_lines),
        "rows": raw_lines,
    }
    return ParsedResult(lines=list(lines), data=data)


def to_json(lines: Sequence[RecognizedLine]) -> str:
    """Фасад: вернуть JSON-строку для заданных строк."""
    return build_json(lines).to_json()
