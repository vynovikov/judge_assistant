#!/usr/bin/env bash
# Обновляет блок состояния в AGENTS.md по фактическому содержимому openspec/.
# Запускать перед коммитом: scripts/update-state.sh
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"

[[ -f AGENTS.md ]] || { echo "нет AGENTS.md" >&2; exit 1; }

python3 - <<'PY'
import re
import sys
from pathlib import Path

root = Path.cwd()
target = root / 'AGENTS.md'

# --- сбор фактов ---
spec_dirs = sorted(d for d in (root / 'openspec' / 'specs').iterdir() if d.is_dir())
specs_count = len(spec_dirs)

req_count = 0
for d in spec_dirs:
    f = d / 'spec.md'
    if f.is_file():
        req_count += sum(1 for line in f.read_text(encoding='utf-8').splitlines()
                         if line.startswith('### Requirement:'))

rows, total, done = [], 0, 0
for d in sorted((root / 'openspec' / 'changes').iterdir()):
    if not d.is_dir() or d.name == 'archive':
        continue
    tf = d / 'tasks.md'
    if not tf.is_file():
        continue
    lines = tf.read_text(encoding='utf-8').splitlines()
    t = sum(1 for l in lines if l.startswith('- ['))
    x = sum(1 for l in lines if l.startswith('- [x]'))
    total += t
    done += x
    rows.append(f'| `{d.name}` | {x}/{t} |')
changes_count = len(rows)

# --- состояние кода ---
# Наличие каркаса определяется по исходникам Kotlin, а не по отметке в тексте.
build_files = list(root.glob('*/build.gradle.kts'))
kt_files = [p for p in root.glob('*/src/*/kotlin/**/*.kt') if p.is_file()]
modules = sorted(p.parent.name for p in build_files)

if not kt_files:
    code_line = '**Кода нет.** Всё, что сделано — спецификации и планы.'
else:
    module_list = ', '.join(f'`{m}`' for m in modules) if modules else '—'
    code_line = (f'**Каркас кода есть.** Модулей: {len(modules)} ({module_list}); '
                 f'исходников Kotlin: {len(kt_files)}.')

progress = '\n'.join(rows)
block = f"""<!-- BEGIN STATE (обновляется scripts/update-state.sh) -->
{code_line}

| Артефакт | Состояние |
|---|---|
| `openspec/specs/` | {specs_count} capabilities, {req_count} требований — базовое описание системы |
| `openspec/changes/` | {changes_count} изменений, {total} задач, выполнено {done} |
| `schemes/` | 3 бланка .docx с ArUco-маркерами — исходные схемы |
| `protocols/` | фотографии протоколов; игнорируются git, лежат локально |

**Важно:** основные спеки частично устарели. Изменения правят их, но
ни одно не применено — это происходит при архивации, а архивировать можно
только реализованное. Читая основную спеку, проверь, не правит ли её
какой-нибудь change: например, в `service-topology` до сих пор написано
«два сервиса» и «REST», хотя решено, что сервис один и REST удалён.

### Изменения и прогресс

| Изменение | Задачи |
|---|---|
{progress}
<!-- END STATE -->"""

src = target.read_text(encoding='utf-8')
pat = re.compile(r'<!-- BEGIN STATE.*?<!-- END STATE -->', re.S)
if not pat.search(src):
    sys.exit('не найден блок состояния в AGENTS.md')

target.write_text(pat.sub(lambda _: block, src, count=1), encoding='utf-8')
print(f'обновлено: AGENTS.md — {specs_count} capabilities, {req_count} требований, '
      f'{changes_count} изменений, {done}/{total} задач')
PY
