#!/usr/bin/env python3
"""Validate all structural, link, line-cap, JSON, code-citation, and safety invariants for design-conduct/."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DC_DIR = ROOT / "design-conduct"
JAVA_ROOT = ROOT / "app/src/main/java/com/oryno/piggy_ledger"

FORBIDDEN = [
    "public/" + "assets/aistudio",
    "beta " + "images",
    "Swim." + "png",
    "search." + "png",
]

errors = []
warnings = []

all_files = sorted(p for p in DC_DIR.rglob("*") if p.is_file())
file_count = len(all_files)

# 1. Line limits & forbidden paths
for f in all_files:
    try:
        text = f.read_text(encoding="utf-8")
    except Exception as exc:
        errors.append(f"Unreadable {f.relative_to(ROOT)}: {exc}")
        continue
    lines = text.splitlines()
    rel = str(f.relative_to(DC_DIR))
    limit = 150 if rel == "INDEX.md" else 400
    if len(lines) >= limit:
        errors.append(f"Line limit exceeded: {rel} has {len(lines)} lines (must be < {limit})")
    for bad in FORBIDDEN:
        if bad in text:
            errors.append(f"Forbidden reference '{bad}' in {rel}")

# 2. JSON validity
for jf in sorted(DC_DIR.rglob("*.json")):
    try:
        json.loads(jf.read_text(encoding="utf-8"))
    except Exception as exc:
        errors.append(f"Invalid JSON {jf.relative_to(DC_DIR)}: {exc}")

# 3. Markdown links resolve
link_re = re.compile(r"\[[^\]]+\]\(([^)]+)\)")
for mf in sorted(DC_DIR.rglob("*.md")):
    text = mf.read_text(encoding="utf-8")
    for m in link_re.finditer(text):
        target = m.group(1).strip()
        if target.startswith("http") or target.startswith("#"):
            continue
        target_path = target.split("#", 1)[0]
        resolved = (mf.parent / target_path).resolve()
        if not resolved.exists():
            errors.append(f"Broken link in {mf.relative_to(DC_DIR)}: {target}")

# 4. INDEX.md coverage of deliverables
index_text = (DC_DIR / "INDEX.md").read_text(encoding="utf-8")
for f in all_files:
    rel = str(f.relative_to(DC_DIR))
    if rel in {"INDEX.md", "_meta/scripts/validate_design_conduct.py"}:
        continue
    if rel not in index_text and "_template.md" not in rel:
        warnings.append(f"Not directly linked in INDEX.md: {rel}")

# 5. Conduct 7-column rule tables
conduct_files = sorted(p for p in (DC_DIR / "conduct").glob("*.md") if p.name != "_template.md")
if len(conduct_files) != 11:
    errors.append(f"Expected 11 conduct docs, found {len(conduct_files)}")
for cf in conduct_files:
    lines = cf.read_text(encoding="utf-8").splitlines()
    in_first_table = False
    seen_first_table = False
    for idx, line in enumerate(lines, 1):
        s = line.strip()
        if s.startswith("|") and s.endswith("|"):
            if not seen_first_table:
                in_first_table = True
                seen_first_table = True
            if in_first_table:
                cols = len(s.strip("|").split("|"))
                if cols != 7:
                    errors.append(f"{cf.relative_to(DC_DIR)}:{idx} primary table has {cols} cols (expected 7)")
        elif in_first_table:
            in_first_table = False
    if not seen_first_table:
        errors.append(f"{cf.relative_to(DC_DIR)} missing conduct table")

# 6. Screen count check
screen_docs = [p for p in (DC_DIR / "screens").rglob("*.md") if p.name != "_template.md"]
if len(screen_docs) != 37:
    errors.append(f"Expected 37 screen docs, found {len(screen_docs)}")

# 7. Spot-check code path:line citations across subpackages
kt_by_name = {}
for p in JAVA_ROOT.rglob("*.kt"):
    kt_by_name.setdefault(p.name, []).append(p)

line_cache = {}


def resolve_source(path_str: str):
    for c in (ROOT / path_str, JAVA_ROOT / path_str, JAVA_ROOT / "ui" / path_str):
        if c.is_file():
            return c
    if "/" not in path_str:
        matches = kt_by_name.get(path_str, [])
        if len(matches) == 1:
            return matches[0]
    return None


code_ref_re = re.compile(
    r"\b((?:app/src/main/java/com/oryno/piggy_ledger/|ui/|data/|service/|navigation/)?[A-Za-z0-9_./]+\.kt):(\d+)(?:[-–](\d+))?"
)
checked_refs = 0
for mf in sorted(DC_DIR.rglob("*.md")):
    text = mf.read_text(encoding="utf-8")
    for m in code_ref_re.finditer(text):
        path_str, start_s, end_s = m.group(1), m.group(2), m.group(3)
        resolved = resolve_source(path_str)
        if not resolved:
            errors.append(f"Missing cited source in {mf.relative_to(DC_DIR)}: {path_str}")
            continue
        if resolved not in line_cache:
            line_cache[resolved] = len(resolved.read_text(encoding="utf-8").splitlines())
        max_l = int(end_s or start_s)
        checked_refs += 1
        if max_l > line_cache[resolved]:
            errors.append(
                f"Out-of-range line in {mf.relative_to(DC_DIR)}: {path_str}:{max_l} > {line_cache[resolved]}"
            )

print(f"Files: {file_count} | Screens: {len(screen_docs)} | Conduct: {len(conduct_files)} | Checked code refs: {checked_refs}")
if warnings:
    print("Warnings:")
    for w in warnings:
        print(f"  WARN: {w}")
if errors:
    print("Errors:")
    for e in errors:
        print(f"  ERR: {e}")
    sys.exit(1)
print("VALIDATION PASSED (0 errors)")
