#!/usr/bin/env python3
"""Rebrand user-facing strings of "TRS Launcher" / "TRS Client" to "Zensai".

Works on the localized JSON files of the launcher (app/locales/*.json) and of the
in-game client (client-mod/common/src/main/resources/assets/trsclient/i18n/*.json).

Hard rules (see AGENTS.md / NOTICE):
  * Legal text stays byte-identical: the author notice lives in
    `settings.about.notice` (launcher) / `about.notice` (client) and is hash-checked
    by app/utils/authorNotice.ts, core/legal/AuthorNotice.java and their tests.
    Anything under `settings.about` is left untouched as well (third-party credits,
    licences, attribution).
  * Machine identifiers are not touched: only human-readable values are rewritten.
  * Product codes in the form `TRS-XXXX-XXXX` keep their prefix, because the server
    issues codes with that format.

Usage:  python scripts/zensai-rebrand-locales.py [--dry-run]
"""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Windows consoles default to cp1252; the locale files are UTF-8.
for stream in (sys.stdout, sys.stderr):
    try:
        stream.reconfigure(encoding="utf-8", errors="replace")
    except (AttributeError, ValueError):
        pass

FILES = sorted((ROOT / "app" / "locales").glob("*.json")) + sorted(
    (ROOT / "client-mod" / "common" / "src" / "main" / "resources" / "assets" / "trsclient" / "i18n").glob("*.json")
)

# Areas whose text is legal/attribution text and must not change.
PROTECTED_PREFIXES = ("settings.about", "about")

# Longest phrases first so "TRS Client" wins over a bare "TRS".
PHRASES = [
    ("TRS Client", "Zensai Client"),
    ("TRS Launcher", "Zensai Launcher"),
    ("TRS Menu", "Zensai Menu"),
    ("TRS Settings", "Zensai Settings"),
    ("TRS Boost", "Zensai Boost"),
    ("TRS Relay", "Zensai Relay"),
    ("TRS Link", "Zensai Link"),
    ("TRS Hosting", "Zensai Hosting"),
    ("TRS capes", "Zensai capes"),
    ("TRS cape", "Zensai cape"),
    ("TRS services", "Zensai services"),
    ("TRS service", "Zensai service"),
    ("TRS API", "Zensai API"),
    ("TRS server", "Zensai server"),
    ("TRS team", "Zensai team"),
]
# A bare "TRS" that is neither part of a longer word nor a product code ("TRS-ABCD-1234").
BARE = re.compile(r"(?<![A-Za-z0-9-])TRS(?![A-Za-z0-9-])")


def rebrand(text: str) -> str:
    for old, new in PHRASES:
        text = text.replace(old, new)
    return BARE.sub("Zensai", text)


def walk(node, path: str, changes: list[tuple[str, str, str]]):
    if isinstance(node, dict):
        return {k: walk(v, f"{path}.{k}" if path else k, changes) for k, v in node.items()}
    if isinstance(node, str):
        if any(path == p or path.startswith(p + ".") for p in PROTECTED_PREFIXES):
            return node
        new = rebrand(node)
        if new != node:
            changes.append((path, node, new))
        return new
    return node


def main() -> int:
    dry = "--dry-run" in sys.argv
    total = 0
    for file in FILES:
        if not file.exists():
            continue
        raw = file.read_text(encoding="utf-8")
        data = json.loads(raw)
        changes: list[tuple[str, str, str]] = []
        new_data = walk(data, "", changes)
        if not changes:
            print(f"{file.relative_to(ROOT)}: no change")
            continue
        total += len(changes)
        print(f"{file.relative_to(ROOT)}: {len(changes)} string(s)")
        for path, old, new in changes[:3]:
            print(f"    {path}\n      - {old[:110]}\n      + {new[:110]}")
        if not dry:
            out = json.dumps(new_data, indent=2, ensure_ascii=False) + "\n"
            # Safety net: the legal text must survive untouched.
            if "Original TRS Launcher by Ohev Tamerin" in raw and not (
                "Original TRS Launcher by Ohev Tamerin" in out
            ):
                print(f"!! {file}: author notice would change – skipping")
                continue
            file.write_text(out, encoding="utf-8")
    print(f"\n{'would change' if dry else 'changed'} {total} string(s) in {len(FILES)} file(s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
