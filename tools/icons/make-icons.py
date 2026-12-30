#!/usr/bin/env python3
"""Render the launcher icons, the notification icon and the store icon.

The mark (tools/icons/src/fujinet-go-studio2-foreground.png) is the one every
FujiNet Go app uses, byte for byte, on the desktop app's tan.

    python3 tools/icons/make-icons.py
"""

import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
FOREGROUND = ROOT / "tools/icons/src/fujinet-go-studio2-foreground.png"
RES_DIR = ROOT / "app/src/main/res"
LAUNCHER_SRC_DIR = ROOT / "ic_launcher"

BACKGROUND = (0xC8, 0xB5, 0x8C, 0xFF)    # the console's case tan, as on the desktop
MASTER = 1024                            # render big, downsample with LANCZOS
CORNER_RADIUS = 0.22                     # fraction of the edge (flat icon only)
FOREGROUND_ZOOM = 1.18                   # Android's mask crops; compensate a little

# density -> (flat/legacy icon px, adaptive layer px)
# Adaptive layers are drawn at 108/72 of the legacy size (the standard
# Android adaptive-icon safe-zone ratio) so the launcher's own mask can crop
# them without clipping the FujiNet mark.
DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def mark() -> Image.Image:
    """The family's mark in black with a white centre, as on the desktop: white would be lost on the tan."""
    r, g, b, a = Image.open(FOREGROUND).convert("RGBA").split()
    return Image.merge("RGBA", (ImageChops.invert(r), ImageChops.invert(g), ImageChops.invert(b), a))


def ground(w: int, h: int) -> Image.Image:
    return Image.new("RGBA", (w, h), BACKGROUND)


def render_flat(size: int) -> Image.Image:
    """Rounded-square background + centred foreground, non-adaptive icon."""
    scale = 4
    shape = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(shape).rounded_rectangle(
        (0, 0, size * scale - 1, size * scale - 1),
        radius=int(size * scale * CORNER_RADIUS),
        fill=255,
    )
    icon = ground(size, size)
    icon.putalpha(shape.resize((size, size), Image.LANCZOS))

    art = mark()
    art_size = int(size * FOREGROUND_ZOOM)
    art = art.resize((art_size, art_size), Image.LANCZOS)
    offset = (size - art_size) // 2
    overlay = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    overlay.paste(art, (offset, offset), art)

    composed = Image.alpha_composite(icon, overlay)
    composed.putalpha(Image.composite(composed.getchannel("A"),
                                      Image.new("L", (size, size), 0),
                                      icon.getchannel("A")))
    return composed


def render_adaptive_back(size: int) -> Image.Image:
    return ground(size, size)


def render_adaptive_fore(size: int) -> Image.Image:
    # Adaptive foreground layers are drawn edge-to-edge (no rounding -- the
    # launcher applies its own mask) with the same zoom as the flat icon so
    # both variants read identically once masked.
    art = mark()
    art_size = int(size * FOREGROUND_ZOOM * 0.72)   # 0.72: adaptive safe zone
    art = art.resize((art_size, art_size), Image.LANCZOS)
    offset = (size - art_size) // 2
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.paste(art, (offset, offset), art)
    return canvas


def main() -> int:
    if not FOREGROUND.exists():
        print(f"missing artwork: {FOREGROUND}", file=sys.stderr)
        return 1

    for density, legacy_px in DENSITIES.items():
        mip_dir = RES_DIR / f"mipmap-{density}"
        mip_dir.mkdir(parents=True, exist_ok=True)

        flat = render_flat(legacy_px)
        flat.save(mip_dir / "ic_launcher.png")
        adaptive_px = int(legacy_px * 108 / 72)
        render_adaptive_back(adaptive_px).save(mip_dir / "ic_launcher_adaptive_back.png")
        render_adaptive_fore(adaptive_px).save(mip_dir / "ic_launcher_adaptive_fore.png")
        print(f"wrote {mip_dir}")

    # The status bar draws only the alpha of a notification icon.
    alpha = Image.open(FOREGROUND).convert("RGBA").getchannel("A")
    alpha = alpha.crop(alpha.getbbox())
    alpha.thumbnail((88, 88), Image.LANCZOS)
    note = Image.new("RGBA", (96, 96), (255, 255, 255, 0))
    solid = Image.new("RGBA", alpha.size, (255, 255, 255, 255))
    solid.putalpha(alpha)
    note.paste(solid, ((96 - alpha.width) // 2, (96 - alpha.height) // 2))
    (RES_DIR / "drawable-xxxhdpi").mkdir(parents=True, exist_ok=True)
    note.save(RES_DIR / "drawable-xxxhdpi/ic_notification.png")

    LAUNCHER_SRC_DIR.mkdir(parents=True, exist_ok=True)
    render_flat(MASTER).save(LAUNCHER_SRC_DIR / "1024.png")
    render_flat(512).save(LAUNCHER_SRC_DIR / "play_store_512.png")
    print(f"wrote {LAUNCHER_SRC_DIR}/1024.png, play_store_512.png")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
