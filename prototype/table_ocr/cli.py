"""CLI: распознать фото протокола и вывести JSON черновик.

Пример запуска:
    .venv/bin/python cli.py samples/protocol.jpg

Флаг --lines выведет сырые распознанные строки (для отладки OCR).
"""
from __future__ import annotations

import argparse
import sys

from handler import build_json
from recognizer import recognize_image


def main() -> int:
    parser = argparse.ArgumentParser(description="Распознать протокол и выдать JSON")
    parser.add_argument("image", help="путь к изображению (фото протокола)")
    parser.add_argument("--lines", action="store_true", help="вывести сырые строки OCR")
    args = parser.parse_args()

    print(f"[*] Распознаю: {args.image}", file=sys.stderr)
    try:
        lines = recognize_image(args.image)
    except Exception as exc:  # noqa: BLE001
        print(f"[!] Ошибка распознавания: {exc}", file=sys.stderr)
        return 1

    result = build_json(lines)

    if args.lines:
        print("--- Сырые строки ---", file=sys.stderr)
        for ln in lines:
            print(ln, file=sys.stderr)

    print(result.to_json())
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
