"""Пакетное распознавание изображений в папке → JSON, и (опционально)
сверка с эталоном.

Два режима:
  * без --compare — как раньше: распознать все картинки → JSON-массив;
  * c --compare  — распознать, а рядом с каждой картинкой прочитать
    эталон file.md (список ожидаемых строк таблицы, одна строка эталона
    на строку файла) и вывести метрики точности распознавания.

Логика сравнения: из эталонных строк вытаскиваем токены (числа и слова),
нормализуем их так же, как нормируем распознанные (см. _norm_token),
и сравниваем как множества. Отдельно считаем recall/precision по
«цифровым» токенам — они для задачи важнее всего (время MM:SS, штрафы,
номера участников и ворот).
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

from server import list_images
from recognizer import recognize_image
from handler import build_json


# --- Сравнение с эталоном --------------------------------------------------

def _norm_token(tok: str) -> str:
    """Привести токен к каноническому виду для сравнения.

    Учитываем типичные артефакты OCR: заглавность, буква `о/О` вместо `0`,
    `S` вместо `5`, перепутанные `l/L/I` и `О`. Слова приводим к нижнему
    регистру без знаков пунктуации; чисто-цифровые — тоже к нижнему, чему
    не мешает, плюс заменяем латинские/похожие символы на цифру.
    """
    # Уберём хвостовые точки/тире у номеров ("5." -> "5", "12." -> "12")
    t = todo = tok.strip().strip(".,:!-").strip()
    # Если токен выглядит как число после замены похожих букв — нормализуем
    if re.fullmatch(r"[a-zA-ZОоSsIilLOo]{1,3}", t) is not None:
        t = t.replace("O", "0").replace("o", "0").replace("O", "0") \
             .replace("О", "0").replace("о", "0") \
             .replace("S", "5").replace("s", "5") \
             .replace("I", "1").replace("l", "1").replace("L", "1")
        if t.isdigit():
            return t
    return todo.lower()


def _is_numeric_token(tok: str) -> bool:
    """Числовой ли это токен после нормализации (время, штраф, номер)."""
    n = _norm_token(tok)
    return bool(re.fullmatch(r"\d{1,3}(:\d{1,2})?", n))


def _tokens_from_text(text: str) -> list[str]:
    """Разбить одну строку (распознанную или эталонную) на токены.

    Слова и числа разделяются пробелами; время "5:00" остаётся одним токеном.
    """
    return [t for t in re.split(r"[\s,;\"]+", text.strip()) if t]


def compare_with_expected(image: Path, lines) -> dict:
    """Сверить распознанные строки с эталоном file.md рядом с картинкой.

    Возвращает dict с отчётом: метрики recall/precision по всем токенам и
    отдельно по цифровым (важным для задачи). Если эталона нет — возвращает
    None-маркер в поле "missing".
    """
    md = image.with_suffix(".md")
    if not md.exists():
        return {"missing": md.name}

    expected_text = md.read_text(encoding="utf-8")
    exp_tokens = [t for line in expected_text.splitlines() if line.strip()
                  for t in _tokens_from_text(line)]
    rec_tokens = [t for l in lines for t in _tokens_from_text(l.text)]

    exp_norm = set(map(_norm_token, exp_tokens))
    rec_norm = set(map(_norm_token, rec_tokens))

    def metrics(exp: set[str], rec: set[str]) -> dict:
        hit = len(exp & rec)
        expn, recn = len(exp), len(rec)
        return {
            "expected": expn,
            "recognized": recn,
            "hit": hit,
            "recall": round(hit / expn, 3) if expn else 1.0,
            "precision": round(hit / recn, 3) if recn else 0.0,
            "missed": sorted(exp - rec),
            "extra": sorted(rec - exp),
        }

    exp_d = {t for t in exp_norm if _is_numeric_token(t)}
    rec_d = {t for t in rec_norm if _is_numeric_token(t)}
    return {
        "all": metrics(exp_norm, rec_norm),
        "digits": metrics(exp_d, rec_d),
    }


def _print_compare_report(rows: list[dict]) -> None:
    """Красивый вывод метрик для каждого файла + сводка."""
    agg_all = {"expected": 0, "recognized": 0, "hit": 0}
    agg_dig = {"expected": 0, "recognized": 0, "hit": 0}
    for r in rows:
        if r.get("missing"):
            print(f"[--] {r['_file']}: нет эталона {r['missing']}")
            continue
        a = r["cmp"]["all"]
        d = r["cmp"]["digits"]
        agg_all = {k: agg_all[k] + a[k] for k in agg_all}
        agg_dig = {k: agg_dig[k] + d[k] for k in agg_dig}
        print(f"[✓] {r['_file']}")
        print(f"     всего  : recall {a['recall']:.2f}  precision {a['precision']:.2f}"
              f"  ({a['hit']}/{a['expected']} найдено из {a['expected']})")
        print(f"     цифры  : recall {d['recall']:.2f}  precision {d['precision']:.2f}"
              f"  ({d['hit']}/{d['expected']} найдено из {d['expected']})")
        if d["missed"]:
            print(f"     не нашли цифрами: {d['missed']}")
        if d["extra"]:
            print(f"     лишние цифры    : {d['extra']}")
    for name, agg in (("ИТОГО всё", agg_all), ("ИТОГО цифры", agg_dig)):
        denom = agg["expected"]
        print(f"[#] {name}: recall {agg['hit']/denom:.3f}  precision "
              f"{agg['hit']/(agg['recognized'] or 1):.3f}  ({agg['hit']}/{denom})")


def main() -> int:
    parser = argparse.ArgumentParser(description="Распознать все фото в папке → JSON в файл")
    parser.add_argument("--folder", default="samples", help="папка с фото")
    parser.add_argument("--out", default=None, help="итоговый файл (по умолчанию prints to stdout)")
    parser.add_argument("--compare", action="store_true",
                        help="сверка с соседними file.md (эталонами) и вывод метрик")
    args = parser.parse_args()

    folder = Path(args.folder)
    images = list_images(folder)
    print(f"[*] Файлов в '{folder}': {len(images)}", file=sys.stderr)

    results: list[dict] = []
    for image in images:
        lines = recognize_image(image)
        item = build_json(lines).data
        item["_file"] = image.name  # служебное поле для сверки, какой файл дал результат
        if args.compare:
            item["cmp"] = compare_with_expected(image, lines)
        results.append(item)

    if args.compare:
        _print_compare_report(results)
        return 0

    payload = json.dumps(results, ensure_ascii=False, indent=2)
    if args.out:
        Path(args.out).write_text(payload, encoding="utf-8")
        print(f"[*] Записано в {args.out}", file=sys.stderr)
    else:
        print(payload)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())