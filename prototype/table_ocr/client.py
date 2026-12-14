"""Заглушка основного сервиса JudgeAssistant — HTTP-клиент к распознавателю.

На первой итерации JudgeAssistant показан в роли простого клиента: он посылает
распознавателю сигнал «распознать» (как в шаге 3 топологии docs/spec.md) и
печатает ответ — массив из N JSON, по одному на фото.

Контракт:
    GET {base_url}/recognize  → 200 JSON-массив из N объектов листа.

Запуск (после поднятия server.py, см. README):
    .venv/bin/python client.py [--url http://127.0.0.1:8080]
"""
from __future__ import annotations

import argparse
import json
import sys

import httpx


def recognize(base_url: str) -> list:
    """Послать сигнал «распознать» и вернуть JSON-массив листов."""
    resp = httpx.get(f"{base_url.rstrip('/')}/recognize", timeout=120.0)
    resp.raise_for_status()
    return resp.json()


def main() -> int:
    parser = argparse.ArgumentParser(description="JudgeAssistant — HTTP-клиент (заглушка)")
    parser.add_argument("--url", default="http://127.0.0.1:8080", help="адрес распознавателя")
    args = parser.parse_args()

    print(f"[*] Шлю сигнал распознать: {args.url}/recognize", file=sys.stderr)
    try:
        data = recognize(args.url)
    except httpx.HTTPError as exc:
        print(f"[!] Сетевая ошибка: {exc}", file=sys.stderr)
        return 1

    print(json.dumps(data, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())