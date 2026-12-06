#!/usr/bin/env python3
"""Generate the 16x16 elemental core item textures using Python's standard library.

Each core is an irregular stone in the element's colors with glowing veins in the
element's pattern (branching cracks, waves, lightning) and small embedded flecks.
Palettes and vein patterns of all elements stay here so later elements only need
to be added to GENERATED. Only the lava core is generated and committed for now.

Usage:
    python3 scripts/textures/generate_core_textures.py

Writes src/main/resources/assets/sheeper/textures/item/<element>_core.png.
"""

import math
import struct
import zlib
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[2]
DESTINATION = PROJECT_ROOT / "src/main/resources/assets/sheeper/textures/item"
GENERATED = ("lava",)

SIZE = 16
CENTER_X, CENTER_Y = 7.5, 7.85
LIGHT = (-0.5, -0.65, 0.58)
LIGHT_LENGTH = math.sqrt(sum(c * c for c in LIGHT))
LIGHT = tuple(c / LIGHT_LENGTH for c in LIGHT)

ELEMENTS = {
    "lava": {
        "outline": (24, 12, 10),
        "stone": [(32, 20, 18), (48, 29, 25), (66, 40, 33), (88, 55, 44), (112, 74, 58), (140, 98, 78)],
        "glow": [(104, 20, 10), (170, 46, 14), (232, 100, 26), (255, 178, 58), (255, 238, 180)],
    },
    "water": {
        "outline": (10, 18, 30),
        "stone": [(22, 33, 46), (32, 49, 66), (45, 69, 90), (62, 93, 116), (86, 122, 146), (118, 156, 178)],
        "glow": [(16, 50, 108), (24, 100, 176), (44, 166, 220), (130, 224, 244), (230, 252, 255)],
    },
    "lightning": {
        "outline": (16, 12, 26),
        "stone": [(30, 24, 43), (44, 36, 64), (62, 52, 88), (86, 74, 116), (112, 100, 146), (144, 132, 178)],
        "glow": [(70, 28, 118), (130, 66, 204), (196, 150, 255), (255, 228, 96), (255, 255, 226)],
    },
}

# Vein polylines per element; the brightest points mark where the element "lives" in the stone.
VEINS = {
    "lava": [[(8, 8), (6, 6), (6, 4), (4, 3)], [(8, 8), (10, 6), (12, 6), (13, 4)],
             [(8, 8), (8, 10), (7, 12), (8, 14)], [(6, 6), (4, 7), (2, 7)],
             [(8, 10), (11, 11), (13, 11)], [(7, 12), (5, 13)], [(10, 6), (10, 4)]],
    "water": [[(x, round(5.5 + 0.85 * math.sin(x * 1.1 + 0.4))) for x in range(2, 15)],
              [(x, round(8.5 + 0.85 * math.sin(x * 1.1 + 2.3))) for x in range(1, 15)],
              [(x, round(11.5 + 0.75 * math.sin(x * 1.1 + 4.2))) for x in range(2, 14)]],
    "lightning": [[(11, 1), (8, 5), (10, 6), (6, 10), (8, 11), (5, 15)],
                  [(8, 5), (5, 4), (3, 5)], [(10, 6), (13, 8), (14, 7)], [(6, 10), (3, 10)]],
}
HOT_SPOTS = {"lava": [(8, 8)], "water": [(8, 8)], "lightning": [(8, 5), (6, 10)]}
FLECKS = [(4, 4), (11, 3), (12, 9), (5, 9), (10, 13), (3, 12), (13, 12), (7, 3)]

ORTHOGONAL = ((1, 0), (-1, 0), (0, 1), (0, -1))
TRANSPARENT = (0, 0, 0, 0)


def noise(x: int, y: int, seed: int = 0) -> float:
    """Deterministic pseudo-random value in [0, 1] for a pixel."""
    value = ((x + 1) * 73856093) ^ ((y + 1) * 19349663) ^ ((seed + 1) * 83492791)
    return ((value * 2654435761) & 0xFFFFFF) / 0xFFFFFF


def radius(angle: float) -> float:
    """Lumpy outline, slightly wider than tall; phases chosen so no edge runs straight."""
    return 6.9 + 0.35 * math.sin(2 * angle + 1.9) + 0.25 * math.sin(3 * angle + 0.2)


def inside(x: int, y: int) -> bool:
    dx, dy = x - CENTER_X, y - CENTER_Y
    return math.hypot(dx, dy) <= radius(math.atan2(dy, dx))


def interior(x: int, y: int) -> bool:
    """Inside the stone and not on its one-pixel outline."""
    return inside(x, y) and all(inside(x + dx, y + dy) for dx, dy in ORTHOGONAL)


def mix(a: tuple, b: tuple, amount: float) -> tuple:
    return tuple(round(a[i] * (1 - amount) + b[i] * amount) for i in range(3))


def line_pixels(start: tuple, end: tuple) -> list:
    """Pixels of a one-pixel Bresenham line including both end points.

    Ties are broken like Pillow's ImageDraw so the veins match the approved drafts.
    """
    x, y = start
    dx, dy = abs(end[0] - x), abs(end[1] - y)
    step_x = 1 if end[0] > x else -1
    step_y = 1 if end[1] > y else -1
    pixels = []
    if dx > dy:
        error = 2 * dy - dx
        for _ in range(dx):
            pixels.append((x, y))
            if error >= 0:
                y += step_y
                error -= 2 * dx
            error += 2 * dy
            x += step_x
    else:
        error = 2 * dx - dy
        for _ in range(dy):
            pixels.append((x, y))
            if error >= 0:
                x += step_x
                error -= 2 * dy
            error += 2 * dx
            y += step_y
    pixels.append(end)
    return pixels


def vein_pixels(element: str) -> set:
    pixels = set()
    for path in VEINS[element]:
        for start, end in zip(path, path[1:]):
            pixels.update(line_pixels(start, end))
    return {p for p in pixels if 0 <= p[0] < SIZE and 0 <= p[1] < SIZE and interior(*p)}


def draw_stone(element: str) -> dict:
    colors = ELEMENTS[element]
    palette = colors["stone"]
    image = {}
    for y in range(SIZE):
        for x in range(SIZE):
            if not inside(x, y):
                continue
            if not interior(x, y):
                image[(x, y)] = colors["outline"] + (255,)
                continue
            dx, dy = x - CENTER_X, y - CENTER_Y
            edge = radius(math.atan2(dy, dx))
            nx, ny = dx / edge, dy / edge
            nz = math.sqrt(max(0.0, 1 - nx * nx - ny * ny))
            facet = (noise(x // 3, y // 2, 7) - 0.5) * 0.2
            grain = (noise(x, y) - 0.5) * 0.1
            light = max(0, nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]) * 0.95 + 0.03 + facet + grain
            image[(x, y)] = palette[max(0, min(5, int(light * 6)))] + (255,)
    # Small specular chip on the lit shoulder.
    for pixel in ((5, 3), (6, 3)):
        if interior(*pixel):
            image[pixel] = mix(palette[5], (255, 255, 255), 0.35) + (255,)
    return image


def draw_veins(image: dict, element: str) -> None:
    glow = ELEMENTS[element]["glow"]
    veins = vein_pixels(element)
    for pixel in veins:
        distance = min(math.hypot(pixel[0] - hx, pixel[1] - hy) for hx, hy in HOT_SPOTS[element])
        level = 4 if distance < 1.25 else 3 if distance < 3.5 else 2 if distance < 5.5 else 1
        image[pixel] = glow[level] + (255,)
    # Tiny embedded flecks of the element inside the stone.
    for index, (x, y) in enumerate(FLECKS):
        if interior(x, y) and (x, y) not in veins:
            image[(x, y)] = glow[3 if index % 3 == 0 else 2] + (255,)


def png_chunk(kind: bytes, data: bytes) -> bytes:
    body = kind + data
    return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))


def encode_png(image: dict) -> bytes:
    """Encodes the pixel map as an 8-bit RGBA PNG; missing pixels are transparent."""
    rows = bytearray()
    for y in range(SIZE):
        rows.append(0)  # filter type: none
        for x in range(SIZE):
            rows.extend(image.get((x, y), TRANSPARENT))
    header = struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header)
            + png_chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + png_chunk(b"IEND", b""))


def main() -> None:
    for element in GENERATED:
        image = draw_stone(element)
        draw_veins(image, element)
        destination = DESTINATION / f"{element}_core.png"
        destination.write_bytes(encode_png(image))
        print(f"Wrote {destination.relative_to(PROJECT_ROOT)}")


if __name__ == "__main__":
    main()
