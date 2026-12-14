"""Распознаватель как HTTP-сервер (заглушка первой итерации).

Правит одну роль из спецификации: Recognizer отвечает на сигнал «распознать».
Распознаватель знает свою папку заранее (из конфига/аргумента/переменной
окружения), сканирует её и распознаёт последовательно все изображения,
возвращая массив из N JSON — по одному на фото (шаг 4 топологии в docs/spec.md).

Контракт:
    GET /recognize
        → 200 application/json: массив из N объектов (по распознанному листу):
              [ {"recognizedCount": N, "rows": [...] }, ... ]

Папка задаётся:
    1) аргументом --folder, либо
    2) переменной окружения JA_DOCS_FOLDER, либо
    3) по умолчанию — подпапка samples/ рядом со скриптом.

Запуск:
    .venv/bin/python server.py --folder samples --port 8080
"""
from __future__ import annotations

import argparse
import os
import sys
from pathlib import Path

from aiohttp import web

from handler import build_json
from recognizer import RecognizedLine
from recognizer import recognize_image


IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".bmp", ".webp", ".tif", ".tiff"}


def list_images(folder: Path) -> list[Path]:
    """Все файлы-изображения в папке, отсортированные по имени."""
    return sorted(
        p for p in folder.iterdir() if p.is_file() and p.suffix.lower() in IMAGE_EXTS
    )


def recognize_folder(folder: Path) -> list[dict]:
    """Распознать последовательно все изображения папки в массив JSON-листов."""
    images = list_images(folder)
    results: list[dict] = []
    for image in images:
        lines = recognize_image(image)
        results.append(build_json(lines).data)
    return results


async def handle_recognize(request: web.Request) -> web.Response:
    """GET /recognize → массив из N JSON (по одному на фото из папки)."""
    folder: Path = request.app["folder"]
    try:
        data = recognize_folder(folder)
    except Exception as exc:  # noqa: BLE001
        return web.json_response({"error": str(exc)}, status=500)
    return web.json_response(data)


def _resolve_folder(args: argparse.Namespace) -> Path:
    raw = (
        args.folder
        or os.environ.get("JA_DOCS_FOLDER")
        or str(Path(__file__).resolve().parent / "samples")
    )
    folder = Path(raw).expanduser().resolve()
    if not folder.is_dir():
        raise SystemExit(f"[!] Папка не найдена: {folder}")
    return folder


def main() -> int:
    parser = argparse.ArgumentParser(description="Распознаватель — HTTP-сервер (заглушка)")
    parser.add_argument("--folder", help="папка с фото протоколов (иначе env JA_DOCS_FOLDER)")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8080)
    args = parser.parse_args()

    folder = _resolve_folder(args)
    print(f"[*] Распознаватель стартует; папка: {folder}", file=sys.stderr)

    app = web.Application()
    app["folder"] = folder
    app.router.add_get("/recognize", handle_recognize)

    web.run_app(app, host=args.host, port=args.port)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())