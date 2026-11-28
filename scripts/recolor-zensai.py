#!/usr/bin/env python3
"""Färbt rote Pixel in Bildern und SVGs auf Zensai-Violett um.

Findet PNG/SVG-Dateien in den Textur- und Icon-Ordnern des Clients und des
Launchers, verschiebt den Farbton roter Pixel in den Violettbereich (~275°) und
lässt Helligkeit, Sättigung und Alphakanal unangetastet – Schattierungen und
Transparenz bleiben also erhalten.

Rot gilt ein Pixel, wenn sein Farbton in [340°, 360°] ∪ [0°, 20°] liegt und die
Sättigung mindestens 0.35 beträgt. Reines Schwarz/Weiß/Grau und andere Farben
werden nie angefasst.

Aufruf:
    python scripts/recolor-zensai.py --dry-run     # nur auflisten
    python scripts/recolor-zensai.py               # schreiben
"""

from __future__ import annotations

import colorsys
import re
import sys
from pathlib import Path

try:
    from PIL import Image
except ImportError:  # pragma: no cover - Hinweis statt Traceback
    print("Pillow fehlt. Installieren mit:  python -m pip install --user Pillow")
    raise SystemExit(2)

ROOT = Path(__file__).resolve().parent.parent

for stream in (sys.stdout, sys.stderr):
    try:
        stream.reconfigure(encoding="utf-8", errors="replace")
    except (AttributeError, ValueError):
        pass

SEARCH_ROOTS = [
    ROOT / "client-mod" / "common" / "src" / "main" / "resources" / "assets" / "trsclient",
    ROOT / "client-mod" / "fabric" / "src" / "main" / "resources",
    ROOT / "client-mod" / "forge" / "src" / "main" / "resources",
    ROOT / "client-mod" / "neoforge" / "src" / "main" / "resources",
    ROOT / "client-mod" / "legacy" / "src" / "main" / "resources",
    ROOT / "client-mod" / "legacy-1.7.10" / "src" / "main" / "resources",
    ROOT / "client-mod" / "forge-1.13.2" / "src" / "main" / "resources",
    ROOT / "client-mod" / "forge-mojmap-legacy" / "src" / "main" / "resources",
    ROOT / "app" / "public",
    ROOT / "app" / "assets",
    # Programm-Symbole (Windows/Linux/macOS, Android und iOS teilen sich diesen Ordner).
    ROOT / "src-tauri" / "icons",
]

TARGET_HUE = 275.0 / 360.0
MIN_SATURATION = 0.35
# Rot liegt um 0/360 herum; dieser Bereich ist „rot“.
RED_RANGES = ((340.0, 360.0), (0.0, 20.0))


def is_red(hue_deg: float, saturation: float) -> bool:
    if saturation < MIN_SATURATION:
        return False
    return any(low <= hue_deg <= high for low, high in RED_RANGES)


def recolor_png(path: Path, dry_run: bool) -> int:
    with Image.open(path) as img:
        has_alpha = img.mode in ("RGBA", "LA") or (img.mode == "P" and "transparency" in img.info)
        image = img.convert("RGBA")
    pixels = image.load()
    width, height = image.size
    changed = 0
    for y in range(height):
        for x in range(width):
            r, g, b, a = pixels[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if not is_red(h * 360.0, s):
                continue
            nr, ng, nb = colorsys.hsv_to_rgb(TARGET_HUE, s, v)
            pixels[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
            changed += 1
    if changed and not dry_run:
        if not has_alpha:
            image.convert("RGB").save(path)
        else:
            image.save(path)
    return changed


SVG_COLOR = re.compile(r"#([0-9a-fA-F]{6})\b")


def shift_hex(hex_value: str) -> str:
    r, g, b = (int(hex_value[i : i + 2], 16) for i in (0, 2, 4))
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    if not is_red(h * 360.0, s):
        return hex_value
    nr, ng, nb = colorsys.hsv_to_rgb(TARGET_HUE, s, v)
    return f"{round(nr * 255):02x}{round(ng * 255):02x}{round(nb * 255):02x}"


ICO_SIZES = [(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)]


def recolor_ico(path: Path, dry_run: bool) -> int:
    with Image.open(path) as img:
        image = img.convert("RGBA")
    pixels = image.load()
    width, height = image.size
    changed = 0
    for y in range(height):
        for x in range(width):
            r, g, b, a = pixels[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if not is_red(h * 360.0, s):
                continue
            nr, ng, nb = colorsys.hsv_to_rgb(TARGET_HUE, s, v)
            pixels[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
            changed += 1
    if changed and not dry_run:
        # Alle Größen neu schreiben, damit Explorer und Taskleiste dasselbe Symbol zeigen.
        image.save(path, format="ICO", sizes=ICO_SIZES)
    return changed


def recolor_svg(path: Path, dry_run: bool) -> int:
    text = path.read_text(encoding="utf-8")
    changed = 0

    def repl(match: re.Match[str]) -> str:
        nonlocal changed
        new = shift_hex(match.group(1))
        if new != match.group(1):
            changed += 1
        return f"#{new}"

    out = SVG_COLOR.sub(repl, text)
    if changed and not dry_run:
        path.write_text(out, encoding="utf-8")
    return changed


def main() -> int:
    dry = "--dry-run" in sys.argv
    files = 0
    pixels = 0
    for root in SEARCH_ROOTS:
        if not root.exists():
            continue
        for path in sorted(root.rglob("*")):
            if path.suffix.lower() not in (".png", ".svg", ".ico"):
                continue
            # Nur Texturen und Icons – keine Screenshots oder Dokumente.
            if "screenshot" in path.name.lower():
                continue
            suffix = path.suffix.lower()
            try:
                if suffix == ".png":
                    n = recolor_png(path, dry)
                elif suffix == ".ico":
                    n = recolor_ico(path, dry)
                else:
                    n = recolor_svg(path, dry)
            except Exception as exc:  # pragma: no cover - defekte Datei
                print(f"!! {path.relative_to(ROOT)}: {exc}")
                continue
            if n:
                files += 1
                pixels += n
                print(f"{path.relative_to(ROOT)}: {n} pixel/farbe(n)")
    verb = "würde" if dry else "hat"
    print(f"\n{verb} {pixels} Pixel/Farben in {files} Datei(en) umgefärbt")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
