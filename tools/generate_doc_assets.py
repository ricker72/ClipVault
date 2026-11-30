#!/usr/bin/env python3
"""Genera los assets animados de la documentación sin descargas ni páginas externas.

Requiere Pillow (ya usado por tools/generate_launcher_icons.py).

Uso:
    python tools/generate_doc_assets.py
    python tools/generate_doc_assets.py --check
"""

from __future__ import annotations

import argparse
import hashlib
import math
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_ASSETS = ROOT / "docs" / "assets"

BANNER_NAME = "banner.gif"
PRIVACY_NAME = "privacy.gif"
BANNER_SIZE = (1200, 300)
PRIVACY_SIZE = (256, 256)

BANNER_FRAMES = 48
PRIVACY_FRAMES = 36
FRAME_DURATION_MS = 70

PINK = (254, 44, 85)
CYAN = (37, 244, 238)
PURPLE = (123, 47, 247)
DARK = (10, 10, 15)
SURFACE = (22, 22, 30)
WHITE = (240, 242, 248)


def _font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    """Fuente determinista: usa la del sistema si existe y otherwise la de Pillow."""
    candidates = [
        "C:/Windows/Fonts/segoeuib.ttf" if bold else "C:/Windows/Fonts/segoeui.ttf",
        "C:/Windows/Fonts/arialbd.ttf" if bold else "C:/Windows/Fonts/arial.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
        if bold
        else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    ]
    for candidate in candidates:
        if Path(candidate).is_file():
            return ImageFont.truetype(candidate, size)
    return ImageFont.load_default()


def _blend(first: tuple[int, int, int], second: tuple[int, int, int], ratio: float) -> tuple[int, int, int]:
    return tuple(round(first[i] * (1.0 - ratio) + second[i] * ratio) for i in range(3))


def _darken(color: tuple[int, int, int], factor: float) -> tuple[int, int, int]:
    return tuple(round(channel * factor) for channel in color)


def _cycle(phase: float) -> tuple[int, int, int]:
    colors = (PINK, CYAN, PURPLE)
    position = (phase % 1.0) * len(colors)
    index = int(position)
    return _blend(colors[index], colors[(index + 1) % len(colors)], position - index)


def _centered_text(
    draw: ImageDraw.ImageDraw,
    text: str,
    font: ImageFont.FreeTypeFont | ImageFont.ImageFont,
    center_x: int,
    top: int,
    fill: tuple[int, int, int],
) -> None:
    box = draw.textbbox((0, 0), text, font=font)
    width = box[2] - box[0]
    draw.text((center_x - width // 2, top), text, font=font, fill=fill)


def _banner_frame(index: int) -> Image.Image:
    width, height = BANNER_SIZE
    phase = index / BANNER_FRAMES
    image = Image.new("RGB", BANNER_SIZE, DARK)
    draw = ImageDraw.Draw(image)

    for x in range(width):
        position = (x / width + phase) % 1.0
        if position < 0.5:
            color = _blend(PINK, PURPLE, position * 2.0)
        else:
            color = _blend(PURPLE, CYAN, (position - 0.5) * 2.0)
        draw.line([(x, 0), (x, height)], fill=_darken(color, 0.24))

    glow = Image.new("RGBA", BANNER_SIZE, (0, 0, 0, 0))
    glow_draw = ImageDraw.Draw(glow)
    for offset, color in ((0.0, PINK), (0.33, PURPLE), (0.66, CYAN)):
        angle = (phase + offset) * 2.0 * math.pi
        cx = int(width * (0.5 + 0.34 * math.cos(angle)))
        cy = int(height * (0.5 + 0.30 * math.sin(angle * 1.3)))
        radius = 130
        glow_draw.ellipse(
            (cx - radius, cy - radius, cx + radius, cy + radius),
            fill=(*color, 34),
        )
    image = Image.alpha_composite(image.convert("RGBA"), glow).convert("RGB")
    draw = ImageDraw.Draw(image)

    title_font = _font(76, bold=True)
    subtitle_font = _font(27, bold=False)
    center_x = width // 2

    _centered_text(draw, "Tiktok Downloader", title_font, center_x + 3, 81, DARK)
    _centered_text(draw, "Tiktok Downloader", title_font, center_x, 78, _cycle(phase))
    _centered_text(draw, "Kotlin  ·  Jetpack Compose  ·  Android 24+", subtitle_font, center_x, 172, CYAN)

    for dot in range(24):
        angle = dot * (2.0 * math.pi / 24) + phase * 2.0 * math.pi
        radius = 108 + 16 * math.sin(dot * 1.7 + phase * 6.283)
        x = int(center_x + radius * math.cos(angle))
        y = int(150 + 62 * math.sin(angle))
        size = 2 + dot % 3
        draw.ellipse((x - size, y - size, x + size, y + size), fill=_cycle(phase + dot / 24))

    bar_width = 720
    bar_left = (width - bar_width) // 2
    bar_top = 248
    draw.rounded_rectangle(
        (bar_left, bar_top, bar_left + bar_width, bar_top + 10),
        radius=5,
        fill=SURFACE,
    )
    filled = int(bar_width * ((phase * 2.0) % 1.0))
    if filled > 4:
        draw.rounded_rectangle(
            (bar_left, bar_top, bar_left + filled, bar_top + 10),
            radius=5,
            fill=_cycle(phase),
        )

    return image


def _privacy_frame(index: int) -> Image.Image:
    phase = index / PRIVACY_FRAMES
    size = PRIVACY_SIZE[0]
    image = Image.new("RGB", PRIVACY_SIZE, DARK)
    draw = ImageDraw.Draw(image)

    for radius in range(size // 2, 0, -8):
        intensity = 1.0 - radius / (size / 2)
        ring = _blend(DARK, _blend(PURPLE, CYAN, intensity), intensity * 0.30)
        draw.ellipse(
            (size // 2 - radius, size // 2 - radius, size // 2 + radius, size // 2 + radius),
            fill=ring,
        )

    pulse = 1.0 + 0.045 * math.sin(phase * 2.0 * math.pi)
    color = _cycle(phase)

    shield = [
        (size * 0.50, size * 0.16),
        (size * 0.79, size * 0.27),
        (size * 0.75, size * 0.60),
        (size * 0.50, size * 0.80),
        (size * 0.25, size * 0.60),
        (size * 0.21, size * 0.27),
    ]
    draw.polygon(shield, fill=_darken(color, 0.38))
    draw.line(shield + [shield[0]], fill=_darken(color, 0.75), width=3, joint="curve")

    body_half_w = int(40 * pulse)
    body_half_h = int(30 * pulse)
    cx, cy = size // 2, int(size * 0.55)
    draw.rounded_rectangle(
        (cx - body_half_w, cy - body_half_h, cx + body_half_w, cy + body_half_h),
        radius=10,
        fill=color,
    )
    arc_radius = int(25 * pulse)
    draw.arc(
        (
            cx - arc_radius,
            cy - body_half_h - arc_radius + 8,
            cx + arc_radius,
            cy - body_half_h + arc_radius + 8,
        ),
        start=180,
        end=360,
        fill=color,
        width=int(10 * pulse),
    )
    draw.ellipse((cx - 5, cy - 6, cx + 5, cy + 4), fill=DARK)
    draw.rounded_rectangle((cx - 3, cy, cx + 3, cy + 15), radius=2, fill=DARK)

    label_font = _font(20, bold=True)
    _centered_text(draw, "PRIVACIDAD", label_font, cx, int(size * 0.86), WHITE)

    return image


def generate_all(out_dir: Path) -> tuple[Path, Path]:
    out_dir.mkdir(parents=True, exist_ok=True)

    banner_frames = [_banner_frame(i) for i in range(BANNER_FRAMES)]
    banner_path = out_dir / BANNER_NAME
    banner_frames[0].save(
        banner_path,
        save_all=True,
        append_images=banner_frames[1:],
        duration=FRAME_DURATION_MS,
        loop=0,
        disposal=2,
        optimize=True,
    )

    privacy_frames = [_privacy_frame(i) for i in range(PRIVACY_FRAMES)]
    privacy_path = out_dir / PRIVACY_NAME
    privacy_frames[0].save(
        privacy_path,
        save_all=True,
        append_images=privacy_frames[1:],
        duration=FRAME_DURATION_MS + 20,
        loop=0,
        disposal=2,
        optimize=True,
    )

    return banner_path, privacy_path


def _sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def check(out_dir: Path) -> int:
    expected = ((out_dir / BANNER_NAME, BANNER_SIZE), (out_dir / PRIVACY_NAME, PRIVACY_SIZE))
    for path, size in expected:
        if not path.is_file():
            print(f"FALTA: {path}")
            return 1
        with Image.open(path) as image:
            if image.size != size:
                print(f"TAMAÑO INCORRECTO: {path} -> {image.size}")
                return 1
            if image.n_frames < 2:
                print(f"SIN ANIMACIÓN: {path} -> {image.n_frames} frame(s)")
                return 1
            print(f"OK: {path.name} {image.size[0]}x{image.size[1]} {image.n_frames} frames")

    with tempfile.TemporaryDirectory(prefix="ssd-docs-check-") as temporary:
        regenerated = generate_all(Path(temporary))
        for current, fresh in zip((item[0] for item in expected), regenerated):
            if _sha256(current) != _sha256(fresh):
                print(f"NO DETERMINISTA: {current.name}")
                return 1
    print("CHECK OK: assets válidos, animados y reproducibles")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="valida los assets existentes")
    parser.add_argument(
        "--out",
        type=Path,
        default=DEFAULT_ASSETS,
        help=f"directorio de salida (por defecto: {DEFAULT_ASSETS})",
    )
    args = parser.parse_args()

    if args.check:
        return check(args.out)

    for path in generate_all(args.out):
        print(f"GENERADO: {path} ({path.stat().st_size} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
