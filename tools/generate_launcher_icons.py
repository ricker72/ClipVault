"""Generador determinista del icono de lanzador de Tiktok Downloader.

Única fuente de verdad para los PNG legacy, el foreground adaptativo y los
XML vectoriales. Ejecutar desde la raíz del proyecto:

    python tools/generate_launcher_icons.py
    python tools/generate_launcher_icons.py --check

Requiere Pillow. No forma parte del build de Android.
"""

from __future__ import annotations

import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"

VIEWPORT = 108.0
CENTER = (54.0, 54.0)
SAFE_RADIUS = 0.33 * VIEWPORT  # 35,64 dp: círculo seguro del icono adaptativo
SUPERSAMPLE = 4

BLACK = (0, 0, 0, 255)
PINK = (254, 44, 85, 255)
WHITE = (255, 255, 255, 255)
CYAN = (37, 244, 238, 255)

# Formas en coordenadas del viewport 108x108.
PINK_CIRCLE = (26.0, 22.0, 82.0, 78.0)  # centro (54,50), radio 28
ARROW_SHAFT = (50.0, 34.0, 58.0, 58.0)
ARROW_HEAD = ((43.0, 54.0), (65.0, 54.0), (54.0, 70.0))
CYAN_BAR = (43.0, 79.0, 65.0, 83.0)

LEGACY = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}
FOREGROUND = {
    "drawable-mdpi": 108,
    "drawable-hdpi": 162,
    "drawable-xhdpi": 216,
    "drawable-xxhdpi": 324,
    "drawable-xxxhdpi": 432,
}

FOREGROUND_XML = """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FE2C55"
        android:pathData="M54,22a28,28 0 1,0 0,56a28,28 0 1,0 0,-56Z" />
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M50,34h8v24h-8z" />
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M43,54h22l-11,16z" />
    <path
        android:fillColor="#25F4EE"
        android:pathData="M43,79h22v4h-22z" />
</vector>
"""

BACKGROUND_XML = """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#000000"
        android:pathData="M0,0h108v108h-108z" />
</vector>
"""


def scaled(value: float, size: int) -> int:
    return round(value * (size / VIEWPORT) * SUPERSAMPLE)


def render(size: int, *, background: bool, circular: bool) -> Image.Image:
    """Dibuja el icono a `size` píxeles con antialiasing por supersample."""
    dim = size * SUPERSAMPLE
    image = Image.new("RGBA", (dim, dim), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)

    if background:
        if circular:
            draw.ellipse((0, 0, dim - 1, dim - 1), fill=BLACK)
        else:
            draw.rectangle((0, 0, dim - 1, dim - 1), fill=BLACK)

    draw.ellipse(tuple(scaled(v, size) for v in PINK_CIRCLE), fill=PINK)
    draw.rectangle(tuple(scaled(v, size) for v in ARROW_SHAFT), fill=WHITE)
    draw.polygon([(scaled(x, size), scaled(y, size)) for x, y in ARROW_HEAD], fill=WHITE)
    draw.rectangle(tuple(scaled(v, size) for v in CYAN_BAR), fill=CYAN)

    image = image.resize((size, size), Image.Resampling.LANCZOS)
    if circular:
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
        image.putalpha(mask)
    return image


def write_xml() -> None:
    foreground = RES / "drawable" / "ic_launcher_foreground.xml"
    background = RES / "drawable" / "ic_launcher_background.xml"
    foreground.parent.mkdir(parents=True, exist_ok=True)
    foreground.write_text(FOREGROUND_XML, encoding="utf-8")
    background.write_text(BACKGROUND_XML, encoding="utf-8")
    print("xml", foreground.relative_to(ROOT))
    print("xml", background.relative_to(ROOT))


def write_pngs() -> None:
    for folder, size in FOREGROUND.items():
        target = RES / folder / "ic_launcher_foreground.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        render(size, background=False, circular=False).save(target)
        print("png", target.relative_to(ROOT), size)

    for folder, size in LEGACY.items():
        square = RES / folder / "ic_launcher.png"
        round_icon = RES / folder / "ic_launcher_round.png"
        render(size, background=True, circular=False).save(square)
        render(size, background=True, circular=True).save(round_icon)
        print("png", square.relative_to(ROOT), size)
        print("png", round_icon.relative_to(ROOT), size)


def check() -> None:
    points = []
    for x0, y0, x1, y1 in [ARROW_SHAFT, CYAN_BAR]:
        points.extend([(x0, y0), (x1, y0), (x0, y1), (x1, y1)])
    points.extend(ARROW_HEAD)
    # El círculo se mide por su centro y radio, no por las esquinas de su bbox.
    circle_center = ((PINK_CIRCLE[0] + PINK_CIRCLE[2]) / 2, (PINK_CIRCLE[1] + PINK_CIRCLE[3]) / 2)
    circle_radius = (PINK_CIRCLE[2] - PINK_CIRCLE[0]) / 2
    circle_distance = math.hypot(circle_center[0] - CENTER[0], circle_center[1] - CENTER[1]) + circle_radius

    max_distance = max(
        [math.hypot(x - CENTER[0], y - CENTER[1]) for x, y in points] + [circle_distance]
    )
    assert max_distance <= SAFE_RADIUS, (max_distance, SAFE_RADIUS)
    print("geometria: distancia_max", round(max_distance, 2), "radio_seguro", SAFE_RADIUS)

    for folder, size in FOREGROUND.items():
        image = Image.open(RES / folder / "ic_launcher_foreground.png").convert("RGBA")
        assert image.size == (size, size), (folder, image.size)
        alpha = image.getchannel("A").load()
        scale = size / VIEWPORT
        farthest = 0.0
        for y in range(size):
            for x in range(size):
                if alpha[x, y] > 40:
                    distance = math.hypot(x - CENTER[0] * scale, y - CENTER[1] * scale)
                    if distance > farthest:
                        farthest = distance
        assert farthest <= SAFE_RADIUS * scale + 1.5, (folder, farthest)

    for folder, size in LEGACY.items():
        square = Image.open(RES / folder / "ic_launcher.png").convert("RGBA")
        assert square.size == (size, size)
        assert square.getchannel("A").getextrema() == (255, 255), folder

        round_icon = Image.open(RES / folder / "ic_launcher_round.png").convert("RGBA")
        alpha = round_icon.getchannel("A")
        corners = [alpha.getpixel(p) for p in [(0, 0), (size - 1, 0), (0, size - 1), (size - 1, size - 1)]]
        assert corners == [0, 0, 0, 0], (folder, corners)

    foreground_xml = (RES / "drawable" / "ic_launcher_foreground.xml").read_text(encoding="utf-8")
    for token in ['viewportWidth="108"', "#FE2C55", "#FFFFFF", "#25F4EE", "M54,22a28,28"]:
        assert token in foreground_xml, token
    background_xml = (RES / "drawable" / "ic_launcher_background.xml").read_text(encoding="utf-8")
    assert "#000000" in background_xml

    print("check: OK — 15 PNG y 2 XML con geometria dentro de la zona segura")


if __name__ == "__main__":
    if "--check" in sys.argv:
        check()
    else:
        write_xml()
        write_pngs()
        check()
