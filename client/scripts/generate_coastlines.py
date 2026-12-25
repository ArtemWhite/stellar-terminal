#!/usr/bin/env python3
"""Генерирует CoastlinesData.kt из Natural Earth 110m land (упрощённые береговые линии).

Скачивает (с кешем) ne_110m_land.geojson, извлекает все кольца полигонов (внешние границы
континентов + озёра), квантует координаты до 0.1° и эмитит Kotlin-объект с компактной
строкой-кодировкой (пары целых lon*10,lat*10, кольца разделены маркером). Декодирование
происходит один раз лениво на клиенте.

Запуск:  python scripts/generate_coastlines.py
"""
import json
import os
import urllib.request

URL = (
    "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/"
    "master/geojson/ne_110m_land.geojson"
)
QUANT = 10            # масштаб: lon*10 / lat*10 → шаг 0.1°
RING_SEPARATOR = -30000
MIN_RING_POINTS = 3

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(SCRIPT_DIR, "ne_110m_land.geojson")
OUT = os.path.normpath(
    os.path.join(
        SCRIPT_DIR,
        "..",
        "src",
        "commonMain",
        "kotlin",
        "com",
        "artemwhite",
        "client",
        "adapters",
        "driving",
        "ui",
        "components",
        "CoastlinesData.kt",
    )
)


def fetch() -> dict:
    if not os.path.exists(CACHE):
        req = urllib.request.Request(URL, headers={"User-Agent": "orbitwatch-coastlines"})
        with urllib.request.urlopen(req, timeout=60) as r:
            data = r.read()
        with open(CACHE, "wb") as f:
            f.write(data)
    with open(CACHE, "r", encoding="utf-8") as f:
        return json.load(f)


def rings_of(geometry: dict) -> list:
    kind = geometry["type"]
    coords = geometry["coordinates"]
    if kind == "Polygon":
        polys = [coords]
    elif kind == "MultiPolygon":
        polys = coords
    else:
        return []
    result = []
    for poly in polys:
        for ring in poly:
            pts = []
            prev = None
            for lon, lat in ring:
                x = int(round(lon * QUANT))
                y = int(round(lat * QUANT))
                if (x, y) == prev:
                    continue
                pts.append((x, y))
                prev = (x, y)
            if len(pts) >= MIN_RING_POINTS:
                result.append(pts)
    return result


def encode(rings: list) -> str:
    tokens = []
    for ring in rings:
        for x, y in ring:
            tokens.append(str(x))
            tokens.append(str(y))
        tokens.append(str(RING_SEPARATOR))
    # Убираем финальный маркер (не нужен после последнего кольца).
    if tokens and tokens[-1] == str(RING_SEPARATOR):
        tokens.pop()
    return ",".join(tokens)


def main() -> None:
    data = fetch()
    rings = rings_of(data["features"][0]["geometry"]) if data["features"] else []
    rings = [rings_of(f["geometry"]) for f in data["features"] if f["geometry"] is not None]
    flat = [r for group in rings for r in group]

    total_pts = sum(len(r) for r in flat)
    encoded = encode(flat)
    print(f"rings={len(flat)} points={total_pts} encoded={len(encoded)} chars")

    header = """package com.artemwhite.client.adapters.driving.ui.components

import com.artemwhite.client.core.domain.spacemap.Vec3
import com.artemwhite.client.core.domain.spacemap.lonLatToSphere

/**
 * Упрощённые мировые береговые линии (Natural Earth 110m land), сгенерированы скриптом
 * `scripts/generate_coastlines.py`. Встраиваются как данные (commonMain без файлового
 * доступа), декодируются лениво один раз: пары целых `lon*10,lat*10` (шаг 0.1°), кольца
 * разделены маркером [RING_SEPARATOR]. Каждое кольцо — ломаная точек на единичной сфере.
 */
object CoastlinesData {
    /** Кольца береговых линий: каждое кольцо — список точек на единичной сфере. */
    val rings: List<List<Vec3>> by lazy { decode() }

    /** Маркер-разделитель колец (вне диапазона координат lon*10 ∈ [-1800,1800]). */
    private const val RING_SEPARATOR = -30000

    private const val ENCODED =
"""
    # Разбиваем на короткие single-line строки по ~96 символов и конкатенируем через `+`,
    # чтобы не вводить переносы/пробелы внутрь данных (декодирование — split(',')).
    width = 96
    chunks = [encoded[i:i + width] for i in range(0, len(encoded), width)]
    lines = ['        "%s"' % c for c in chunks]
    body = ("\n" + " +\n".join(lines) + "\n")

    footer = """
    private fun decode(): List<List<Vec3>> {
        val tokens = ENCODED.split(',')
        val out = ArrayList<List<Vec3>>(64)
        var cur = ArrayList<Vec3>(512)
        var i = 0
        while (i + 1 < tokens.size) {
            val a = tokens[i].trim().toIntOrNull() ?: break
            if (a == RING_SEPARATOR) {
                if (cur.isNotEmpty()) out.add(cur)
                cur = ArrayList(512)
                i++
                continue
            }
            val b = tokens[i + 1].trim().toIntOrNull() ?: break
            cur.add(lonLatToSphere(a / 10.0, b / 10.0))
            i += 2
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }
}
"""

    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write(header)
        f.write(body)
        f.write(footer)
    print(f"wrote {OUT}")


if __name__ == "__main__":
    main()
