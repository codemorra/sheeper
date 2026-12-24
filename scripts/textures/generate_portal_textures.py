#!/usr/bin/env python3
"""Generate the animated 32x32 arena portal surface textures using Python's standard library.

The lava surface is rising molten rock with drifting dark crust plates. The lightning surface is
a dark violet storm of swirling clouds that lights up in flashes, with forked bolts across it. The
water surface is blue-green water under drifting bright light waves, with bubbles rising through it.
The surfaces are translucent, their dark parts more than their bright ones, so the block behind a portal shows through.
Every frame is periodic in x, y and time, so the texture tiles seamlessly and loops without a jump.
The frames are stacked vertically; the .mcmeta file sets the frame time.

Usage:
    python3 scripts/textures/generate_portal_textures.py

Writes src/main/resources/assets/sheeper/textures/block/<element>_portal.png and its .mcmeta file.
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
# Opacity of a palette's darkest and brightest color, and of the lights on the surface: bolts, light waves, bubbles.
DARK_ALPHA, BRIGHT_ALPHA, LIGHT_ALPHA = 140, 215, 235
LAVA_PALETTE = [(46, 10, 6), (84, 16, 8), (138, 30, 10), (196, 62, 14), (236, 112, 24), (255, 168, 44),
                (255, 214, 96), (255, 246, 196)]

STORM_PALETTE = [(14, 8, 26), (24, 14, 44), (38, 22, 66), (56, 34, 94), (78, 50, 126), (104, 72, 160),
                 (138, 104, 198)]
BOLT_COLORS = [(176, 140, 255), (226, 208, 255), (255, 252, 226)]
# Frames in which a bolt crosses the surface, with the flash brightness of the whole storm.
FLASHES = {5: 0.55, 6: 0.3, 7: 0.12, 19: 0.4, 20: 0.18, 25: 0.25}
BOLT_SEEDS = {5: 11, 6: 11, 7: 11, 19: 12, 20: 12, 25: 13}

WATER_PALETTE = [(8, 38, 58), (12, 56, 80), (18, 78, 102), (26, 102, 122), (38, 128, 140), (58, 154, 158),
                 (92, 184, 182)]
CAUSTIC_COLORS = [(132, 212, 206), (196, 240, 232)]
BUBBLE_COLORS = [(150, 214, 226), (226, 248, 252)]
# Bubbles as (column, start row, rows risen per loop, size): each rises a whole multiple of the size per loop.
BUBBLES = [(3, 4, 32, 1), (9, 20, 64, 2), (14, 11, 32, 1), (20, 27, 32, 1), (25, 6, 64, 2), (29, 17, 32, 1)]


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
CLOUD_GRID, SWIRL_GRID = noise_grid(4, 4), noise_grid(8, 5)
DEPTH_GRID, WAVE_GRID = noise_grid(4, 6), noise_grid(8, 7)


def translucent(palette: list, level: int) -> tuple:
    """The palette's color at a level, more opaque the brighter it is."""
    return palette[level] + (round(DARK_ALPHA + (BRIGHT_ALPHA - DARK_ALPHA) * level / (len(palette) - 1)),)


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
            pixels.append(translucent(LAVA_PALETTE, level))
    return pixels


def bolt(seed: int) -> dict:
    """A forked bolt from the top to the bottom edge: pixel -> brightness index into BOLT_COLORS."""
    generator = random.Random(seed)
    pixels = {}

    def strike(x: float, y: int, end: int, core: int) -> None:
        while y < end:
            x += generator.choice((-1, -1, 0, 1, 1))
            pixels[(int(x) % SIZE, y)] = max(pixels.get((int(x) % SIZE, y), 0), core)
            if core == 2:
                pixels.setdefault((int(x + 1) % SIZE, y), 1)
            if core == 2 and generator.random() < 0.08:
                strike(x, y + 1, min(SIZE, y + 4 + generator.randrange(8)), 1)
            y += 1

    strike(generator.randrange(SIZE), 0, SIZE, 2)
    return pixels


def lightning_frame(index: int) -> list:
    phase = index / FRAMES
    flash = FLASHES.get(index, 0.0)
    bolt_pixels = bolt(BOLT_SEEDS[index]) if index in BOLT_SEEDS and flash >= 0.25 else {}
    pixels = []
    for y in range(SIZE):
        for x in range(SIZE):
            warped_y = (y + 2.0 * math.sin(2 * math.pi * (x / SIZE + phase))
                        + 1.0 * math.sin(2 * math.pi * (2 * x / SIZE - phase)))
            cloud = sample(CLOUD_GRID, x + phase * SIZE, warped_y)  # slow sideways drift
            swirl = sample(SWIRL_GRID, x - 2 * phase * SIZE, warped_y + phase * SIZE)  # faster churning
            value = 0.6 * cloud + 0.4 * swirl + flash * (0.5 + 0.5 * cloud)
            level = max(0, min(len(STORM_PALETTE) - 1, int((value - 0.15) / 0.75 * len(STORM_PALETTE))))
            color = translucent(STORM_PALETTE, level)
            if (x, y) in bolt_pixels:
                color = BOLT_COLORS[bolt_pixels[(x, y)]] + (LIGHT_ALPHA,)
            pixels.append(color)
    return pixels


def water_frame(index: int) -> list:
    phase = index / FRAMES
    bubble_pixels = {}
    for column, start, rise, size in BUBBLES:
        top = (start - rise * phase) % SIZE
        wobble = round(math.sin(2 * math.pi * (phase * 2 + column / SIZE)))
        for dy in range(size + 1):
            for dx in range(size + 1):
                edge = dx in (0, size) or dy in (0, size)
                if size == 1 or edge:
                    pixel = ((column + wobble + dx) % SIZE, int(top + dy) % SIZE)
                    bubble_pixels[pixel] = 1 if (dx, dy) == (0, 0) else 0
    pixels = []
    for y in range(SIZE):
        for x in range(SIZE):
            warped_x = (x + 2.0 * math.sin(2 * math.pi * (y / SIZE + phase))
                        + 1.0 * math.sin(2 * math.pi * (2 * y / SIZE - phase)))
            depth = sample(DEPTH_GRID, warped_x + phase * SIZE, y)  # slow sideways current
            wave = sample(WAVE_GRID, warped_x - phase * SIZE, y - phase * SIZE)  # light waves drifting across
            value = 0.65 * depth + 0.35 * wave
            level = max(0, min(len(WATER_PALETTE) - 1, int((value - 0.12) / 0.78 * len(WATER_PALETTE))))
            color = translucent(WATER_PALETTE, level)
            # Caustics: thin bright bands where two moving ripple patterns cross.
            ripple = (math.sin(2 * math.pi * (warped_x / SIZE * 2 + y / SIZE + phase))
                      + math.sin(2 * math.pi * (y / SIZE * 3 - x / SIZE - 2 * phase)))
            if ripple > 1.7:
                color = CAUSTIC_COLORS[1] + (LIGHT_ALPHA,)
            elif ripple > 1.45:
                color = CAUSTIC_COLORS[0] + (LIGHT_ALPHA,)
            if (x, y) in bubble_pixels:
                color = BUBBLE_COLORS[bubble_pixels[(x, y)]] + (LIGHT_ALPHA,)
            pixels.append(color)
    return pixels


def write(name: str, frame) -> None:
    pixels = [pixel for index in range(FRAMES) for pixel in frame(index)]
    texture = DESTINATION / f"{name}_portal.png"
    texture.write_bytes(encode_png(SIZE, SIZE * FRAMES, pixels))
    texture.with_name(texture.name + ".mcmeta").write_text(
        '{\n  "animation": {\n    "frametime": %d\n  }\n}\n' % FRAME_TIME_TICKS)
    print(f"Wrote {texture.relative_to(PROJECT_ROOT)}")


def main() -> None:
    write("lava", lava_frame)
    write("lightning", lightning_frame)
    write("water", water_frame)


if __name__ == "__main__":
    main()
