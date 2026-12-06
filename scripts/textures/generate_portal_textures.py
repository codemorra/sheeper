#!/usr/bin/env python3
"""Generate the animated 32x32 arena portal surface textures using Python's standard library.

The lava surface is rising molten rock with drifting dark crust plates. Every frame is
periodic in x, y and time, so the texture tiles seamlessly and loops without a jump.
The frames are stacked vertically; the .mcmeta file sets the frame time.

Usage:
    python3 scripts/textures/generate_portal_textures.py

Writes src/main/resources/assets/sheeper/textures/block/lava_portal.png and its .mcmeta file.
"""

import math
import random
from pathlib import Path

from png_writer import encode_png

PROJECT_ROOT = Path(__file__).resolve().parents[2]
DESTINATION = PROJECT_ROOT / "src/main/resources/assets/sheeper/textures/block"
FRAME_TIME_TICKS = 2

SIZE = 32
FRAMES = 32
LAVA_PALETTE = [(46, 10, 6), (84, 16, 8), (138, 30, 10), (196, 62, 14), (236, 112, 24), (255, 168, 44),
                (255, 214, 96), (255, 246, 196)]


def noise_grid(cells: int, seed: int) -> list:
    generator = random.Random(seed)
    return [[generator.random() for _ in range(cells)] for _ in range(cells)]


def sample(grid: list, x: float, y: float) -> float:
    """Smoothly interpolated, wrapping value noise over the texture."""
    cells = len(grid)
    fx, fy = x / SIZE * cells, y / SIZE * cells
    x0, y0 = math.floor(fx), math.floor(fy)
    tx, ty = fx - x0, fy - y0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    a, b = grid[y0 % cells][x0 % cells], grid[y0 % cells][(x0 + 1) % cells]
    c, d = grid[(y0 + 1) % cells][x0 % cells], grid[(y0 + 1) % cells][(x0 + 1) % cells]
    return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty


RISE_GRID, CHURN_GRID, CRUST_GRID = noise_grid(4, 1), noise_grid(8, 2), noise_grid(8, 3)


def lava_frame(index: int) -> list:
    phase = index / FRAMES
    pixels = []
    for y in range(SIZE):
        for x in range(SIZE):
            warped_x = (x + 2.2 * math.sin(2 * math.pi * (y / SIZE + phase))
                        + 1.2 * math.sin(2 * math.pi * (2 * y / SIZE - phase)))
            rise = sample(RISE_GRID, warped_x, y + phase * SIZE)  # slow upward flow
            churn = sample(CHURN_GRID, warped_x + phase * SIZE, y + 2 * phase * SIZE)  # faster diagonal bubbles
            crust = sample(CRUST_GRID, warped_x - phase * SIZE, y + phase * SIZE)  # drifting dark crust plates
            value = 0.6 * rise + 0.4 * churn
            if crust < 0.3:
                value -= (0.3 - crust) * 2.2
            value += 0.06 * math.sin(2 * math.pi * (x / SIZE * 3 + y / SIZE * 2 + 3 * phase))  # shimmer
            level = max(0, min(len(LAVA_PALETTE) - 1, int((value - 0.12) / 0.8 * len(LAVA_PALETTE))))
            pixels.append(LAVA_PALETTE[level] + (255,))
    return pixels


def main() -> None:
    pixels = [pixel for index in range(FRAMES) for pixel in lava_frame(index)]
    texture = DESTINATION / "lava_portal.png"
    texture.write_bytes(encode_png(SIZE, SIZE * FRAMES, pixels))
    texture.with_name(texture.name + ".mcmeta").write_text(
        '{\n  "animation": {\n    "frametime": %d\n  }\n}\n' % FRAME_TIME_TICKS)
    print(f"Wrote {texture.relative_to(PROJECT_ROOT)}")


if __name__ == "__main__":
    main()
