#!/usr/bin/env python3
"""Render the Android TV banner (drawable-xhdpi/banner.png): the family's
layout in this app's colours.

    python3 tools/icons/make-banner.py
"""

import importlib.util
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/res/drawable-xhdpi/banner.png"

spec = importlib.util.spec_from_file_location("icons", ROOT / "tools/icons/make-icons.py")
icons = importlib.util.module_from_spec(spec)
spec.loader.exec_module(icons)

TITLE = (0x1A, 0x18, 0x14, 255)
SUBTITLE = TITLE

SIZE = (320, 180)
SCALE = 4  # supersample for clean edges, then downsample

TITLE_FONT = "/usr/share/fonts/noto/NotoSans-Bold.ttf"
SUBTITLE_FONT = "/usr/share/fonts/noto/NotoSans-Regular.ttf"


def main() -> int:
    w, h = SIZE[0] * SCALE, SIZE[1] * SCALE
    canvas = icons.ground(w, h)

    # Logo mark, left-aligned, vertically centred.
    art = icons.mark()
    mark_size = int(h * 0.62)
    art = art.resize((mark_size, mark_size), Image.LANCZOS)
    mark_x = int(w * 0.05)
    mark_y = (h - mark_size) // 2
    canvas.paste(art, (mark_x, mark_y), art)

    draw = ImageDraw.Draw(canvas)
    text_x = mark_x + mark_size + int(w * 0.02)

    title_font = ImageFont.truetype(TITLE_FONT, int(h * 0.155))
    subtitle_font = ImageFont.truetype(SUBTITLE_FONT, int(h * 0.115))

    title = "FujiNet Go"
    subtitle = "Studio II"

    title_bbox = draw.textbbox((0, 0), title, font=title_font)
    subtitle_bbox = draw.textbbox((0, 0), subtitle, font=subtitle_font)
    title_h = title_bbox[3] - title_bbox[1]
    subtitle_h = subtitle_bbox[3] - subtitle_bbox[1]
    gap = int(h * 0.07)

    block_h = title_h + gap + subtitle_h
    title_y = (h - block_h) // 2 - title_bbox[1]
    subtitle_y = title_y + title_h + gap - subtitle_bbox[1]

    draw.text((text_x, title_y), title, font=title_font, fill=TITLE)
    draw.text((text_x, subtitle_y), subtitle, font=subtitle_font, fill=SUBTITLE)

    banner = canvas.resize(SIZE, Image.LANCZOS).convert("RGB")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    banner.save(OUT)
    print(f"wrote {OUT}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
