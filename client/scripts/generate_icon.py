#!/usr/bin/env python3
"""Генерирует иконку окна OrbitWatch — вайрфрейм-Землю (тёмный диск, янтарные
береговые линии из Natural Earth 110m, тонкая бирюзовая корона атмосферы, точки
спутников с дугами орбит) — в src/desktopMain/resources/icon/ (PNG 16..256 + .ico).

Береговые линии берутся из уже лежащего рядом ne_110m_land.geojson и проектируются
ортографической проекцией (передняя полусфера). Суперсэмплинг 4x для сглаживания.

Запуск:  python scripts/generate_icon.py
"""
import json
import math
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
GEOJSON = os.path.join(HERE, "ne_110m_land.geojson")
OUT_DIR = os.path.join(HERE, "..", "src", "desktopMain", "resources", "icon")

SIZES = (16, 24, 32, 48, 64, 128, 256)
SS = 4  # суперсэмплинг для сглаживания

# Палитра SENTRY (theme/Color.kt).
BG = (10, 15, 31)        # GitSBg
AMBER = (255, 176, 32)   # GitSAmber
CYAN = (61, 224, 240)    # GitSCyan
GREEN = (57, 255, 156)   # GitSGreen
WHITE = (234, 255, 244)  # TypeWeather

LON0, LAT0 = 10.0, 12.0  # центр проекции (Африка/Европа/Азия — классический вид Земли)


def ortho(lon, lat, lon0=LON0, lat0=LAT0):
    """Ортографическая проекция (lon,lat) в градусах → (x, y, z); z>=0 — передняя полусфера."""
    p1 = math.radians(lat0)
    l0 = math.radians(lon0)
    p = math.radians(lat)
    ld = math.radians(lon) - l0
    x = math.cos(p) * math.sin(ld)
    y = math.cos(p1) * math.sin(p) - math.sin(p1) * math.cos(p) * math.cos(ld)
    z = math.sin(p1) * math.sin(p) + math.cos(p1) * math.cos(p) * math.cos(ld)
    return x, y, z


_RINGS = None


def rings():
    """Все кольца (внешние границы + озёра) из Natural Earth 110m land."""
    global _RINGS
    if _RINGS is None:
        with open(GEOJSON, encoding="utf-8") as f:
            data = json.load(f)
        out = []
        for feat in data["features"]:
            geom = feat["geometry"]
            coords = []
            if geom["type"] == "Polygon":
                coords = geom["coordinates"]
            elif geom["type"] == "MultiPolygon":
                coords = [ring for poly in geom["coordinates"] for ring in poly]
            for ring in coords:
                out.append([(float(p[0]), float(p[1])) for p in ring])
        _RINGS = out
    return _RINGS


def rings_for(size):
    """Для мелких размеров рисуем только крупные кольца (меньше шума)."""
    if size <= 24:
        return [r for r in rings() if len(r) >= 15]
    if size <= 48:
        return [r for r in rings() if len(r) >= 8]
    return rings()


def render_icon(size):
    s = size * SS
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx = cy = s / 2.0
    r = s * 0.40
    stroke = max(1, size // 48) * SS  # ~1px (<=32), 2px (48-64), 3px (128+)

    # Внешний ореол атмосферы (затухающий циан).
    for i, alpha in enumerate((44, 28, 15)):
        k = (i + 1) * SS * 0.7
        d.ellipse(
            [cx - r - k, cy - r - k, cx + r + k, cy + r + k],
            outline=CYAN + (alpha,),
            width=max(1, SS),
        )

    # Земной диск.
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=BG + (255,))

    # Янтарные береговые линии (передняя полусфера).
    for ring in rings_for(size):
        pts = []
        for lon, lat in ring:
            x, y, z = ortho(lon, lat)
            if z >= 0:
                pts.append((cx + x * r, cy - y * r))
            else:
                if len(pts) >= 2:
                    d.line(pts, fill=AMBER + (215,), width=stroke)
                pts = []
        if len(pts) >= 2:
            d.line(pts, fill=AMBER + (215,), width=stroke)

    # Тонкая бирюзовая оболочка по лимбу.
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=CYAN + (210,), width=max(1, SS))

    # Спутники: дуги орбит + точки (для крупных размеров).
    if size >= 48:
        dot = max(2, size // 20) * SS

        # Орбита 1 — наклонённый эллипс + зелёный спутник.
        a1, b1 = r * 1.30, r * 0.55
        d.arc([cx - a1, cy - b1, cx + a1, cy + b1], 180, 320, fill=CYAN + (150,), width=max(1, SS))
        t = math.radians(260)
        sx, sy = cx + a1 * math.cos(t), cy + b1 * math.sin(t)
        d.ellipse([sx - dot, sy - dot, sx + dot, sy + dot], fill=GREEN + (255,))

        # Орбита 2 — другая плоскость + янтарный спутник.
        a2, b2 = r * 0.45, r * 1.30
        d.arc([cx - a2, cy - b2, cx + a2, cy + b2], 60, 200, fill=CYAN + (110,), width=max(1, SS))
        t2 = math.radians(130)
        d.ellipse(
            [cx + a2 * math.cos(t2) - dot, cy + b2 * math.sin(t2) - dot,
             cx + a2 * math.cos(t2) + dot, cy + b2 * math.sin(t2) + dot],
            fill=AMBER + (255,),
        )

        # Ещё точка (белая) — верх-справа.
        d.ellipse([cx + r * 0.85 - dot, cy - r * 0.9 - dot,
                   cx + r * 0.85 + dot, cy - r * 0.9 + dot], fill=WHITE + (235,))

    return img.resize((size, size), Image.LANCZOS)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    icons = []
    for size in SIZES:
        img = render_icon(size)
        path = os.path.join(OUT_DIR, f"icon_{size}.png")
        img.save(path)
        icons.append(img)
        print(f"  {path}  ({size}x{size})")

    ico = os.path.join(OUT_DIR, "icon.ico")
    base = icons[-1]
    rest = list(reversed(icons[:-1]))
    sizes = list(reversed(SIZES))
    base.save(ico, format="ICO", append_images=rest, sizes=[(s, s) for s in sizes])
    print(f"  {ico}")


if __name__ == "__main__":
    main()
