#!/usr/bin/env python3
"""Procedural 1024x1024 2-layer 3D Spatial Launcher Icon generator for Gravitas Spatial.

Produces:
  - icon_src/icon_bg.png : Deep cosmic obsidian-indigo radial gradient with cyan orbital gravity rings
  - icon_src/icon_fg.png : Transparent foreground showing golden post-and-lintel arch,
                           chrome impact cannonball, and crisp cyan trajectory vector arc
"""

from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

PROJECT_ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = PROJECT_ROOT / "icon_src"
SIZE = 1024


def make_background() -> Image.Image:
    img = Image.new("RGBA", (SIZE, SIZE), (10, 14, 28, 255))
    px = img.load()
    cx, cy = SIZE * 0.5, SIZE * 0.48
    for y in range(SIZE):
        for x in range(SIZE):
            dx = (x - cx) / (SIZE * 0.62)
            dy = (y - cy) / (SIZE * 0.62)
            d = min(1.0, math.hypot(dx, dy))
            r = int(26 * (1 - d) + 10 * d)
            g = int(42 * (1 - d) + 14 * d)
            b = int(78 * (1 - d) + 30 * d)
            px[x, y] = (r, g, b, 255)

    draw = ImageDraw.Draw(img, "RGBA")
    # Subtle gravity-well concentric rings
    for rad in (170, 270, 370, 465):
        draw.ellipse(
            [cx - rad, cy - rad, cx + rad, cy + rad],
            outline=(45, 200, 230, 58 if rad < 350 else 36),
            width=4,
        )
    # Perspective optical bench grid lines at bottom
    for gx in range(128, SIZE, 128):
        draw.line([(gx, 660), (cx + (gx - cx) * 1.45, 980)], fill=(45, 210, 235, 45), width=3)
    for gy in (690, 770, 860, 955):
        draw.line([(80, gy), (SIZE - 80, gy)], fill=(45, 210, 235, 42), width=3)
    return img


def make_foreground() -> Image.Image:
    # Draw at 2x super-sampling for razor-sharp antialiased edges
    s = SIZE * 2
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")

    # 1. Optical testbed horizon bar (titanium + cyan trim)
    d.rounded_rectangle([320, 1420, 1728, 1510], radius=24, fill=(44, 54, 72, 255), outline=(90, 224, 245, 255), width=8)

    # 2. 2-Tier Basalt & Warm Gold Arch Tower on right side
    # Tier 1 basalt pillars
    for px0 in (1060, 1420):
        d.rounded_rectangle([px0, 1080, px0 + 130, 1418], radius=18, fill=(72, 86, 108, 255), outline=(218, 174, 82, 255), width=10)
        d.rectangle([px0 - 8, 1080, px0 + 138, 1120], fill=(224, 178, 84, 255))
        d.rectangle([px0 - 8, 1378, px0 + 138, 1418], fill=(224, 178, 84, 255))
    # Tier 1 walnut/gold lintel beam
    d.rounded_rectangle([1000, 960, 1610, 1076], radius=22, fill=(146, 88, 48, 255), outline=(235, 192, 96, 255), width=10)

    # Tier 2 upper pillars & top beam (slightly tilted as if mid-impact!)
    for px0 in (1105, 1380):
        d.rounded_rectangle([px0, 680, px0 + 115, 956], radius=16, fill=(84, 98, 122, 255), outline=(218, 174, 82, 255), width=9)
    d.rounded_rectangle([1045, 575, 1560, 678], radius=20, fill=(158, 96, 52, 255), outline=(242, 200, 102, 255), width=10)

    # Copper keystone crown
    d.rounded_rectangle([1215, 420, 1390, 572], radius=24, fill=(214, 118, 62, 255), outline=(252, 218, 154, 255), width=10)

    # 3. Parabolic cyan gravity trajectory trail behind steel cannonball
    trail_pts = [
        (360, 1190), (470, 1060), (590, 965), (720, 905), (840, 885)
    ]
    d.line(trail_pts, fill=(40, 224, 245, 220), width=26, joint="curve")
    for tx, ty in trail_pts[:-1]:
        d.ellipse([tx - 18, ty - 18, tx + 18, ty + 18], fill=(120, 245, 255, 235))

    # 4. Impact shockwave burst star at contact edge
    cx_hit, cy_hit = 1020, 895
    for ang_deg in range(0, 360, 45):
        rad = math.radians(ang_deg)
        r_in, r_out = 55, 145
        d.line(
            [
                (cx_hit + r_in * math.cos(rad), cy_hit + r_in * math.sin(rad)),
                (cx_hit + r_out * math.cos(rad), cy_hit + r_out * math.sin(rad)),
            ],
            fill=(255, 168, 56, 255),
            width=18,
        )

    # 5. Machined Chrome Steel Cannonball with coral-orange hazard band
    bx, by, br = 825, 890, 178
    d.ellipse([bx - br, by - br, bx + br, by + br], fill=(195, 205, 218, 255), outline=(245, 250, 255, 255), width=12)
    # Specular metallic highlight crescent
    d.ellipse([bx - 125, by - 135, bx + 20, by - 10], fill=(246, 250, 255, 215))
    # Lower metallic shade
    d.pieslice([bx - br + 12, by - br + 12, bx + br - 12, by + br - 12], start=25, end=155, fill=(108, 120, 140, 190))
    # Coral hazard equator stripe
    d.rounded_rectangle([bx - br + 14, by - 26, bx + br - 14, by + 26], radius=16, fill=(238, 92, 46, 255))

    # Downsample smoothly with Lanczos filter to 1024x1024
    return img.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def main() -> int:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    bg_path = OUT_DIR / "icon_bg.png"
    fg_path = OUT_DIR / "icon_fg.png"
    make_background().save(bg_path, "PNG")
    make_foreground().save(fg_path, "PNG")
    print(f"Wrote {bg_path} ({bg_path.stat().st_size} bytes)")
    print(f"Wrote {fg_path} ({fg_path.stat().st_size} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
