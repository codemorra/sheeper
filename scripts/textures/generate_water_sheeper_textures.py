#!/usr/bin/env python3
"""Generate the Water Sheeper's fleece texture and its glow texture using Python's standard library.

The wool is deep blue and lies in rows of small curls, lighter on the back than at the belly; crest and ear fins have
Leviaram's membranes with rays. The glow texture holds only the luminous spots on the crest, on black, for the additive
glow layer. Face, skin and legs are not part of it: they keep the texture of the vanilla sheep.

The void and rainbow layouts have variants of both: purple, and all colors from the head to the tail.

BOXES mirrors the cubes of WaterSheeperFleeceModel (texture offset, size and place in model units); change both
together. Every model unit is SCALE texels wide.

Usage:
    python3 scripts/textures/generate_water_sheeper_textures.py

Writes water_sheeper.png and water_sheeper_glow.png, and the same with _void and _rainbow after "water_sheeper", to
src/main/resources/assets/sheeper/textures/entity.
"""

from colorsys import hsv_to_rgb, rgb_to_hsv
from math import floor
from pathlib import Path

from png_writer import encode_png

PROJECT_ROOT = Path(__file__).resolve().parents[2]
DESTINATION = PROJECT_ROOT / "src/main/resources/assets/sheeper/textures/entity"

WIDTH, HEIGHT = 128, 64
SCALE = 2

# Name: texture offset (u, v), cube size (x, y, z) and lowest corner in the standing model, without the slight
# rotations of some parts. The place lets the curls and the shading run on from cube to cube.
BOXES = {
    "trunk": ((0, 0), (11, 8.5, 17), (-5.5, 4.5, -8.5)),
    "back": ((56, 0), (9, 2, 14.5), (-4.5, 3.2, -7)),
    "shoulders": ((35, 26), (12, 6, 5.5), (-6, 5.5, -6.5)),
    "hips": ((70, 26), (12, 6, 6), (-6, 5.8, 1.5)),
    "rump": ((56, 17), (9, 7, 2), (-4.5, 5, 8)),
    "ruff": ((0, 26), (10, 9.5, 4), (-5, 2.5, -9.5)),
    "ruff_wide": ((27, 45), (13, 9.5, 3), (-6.5, 2.5, -6.5)),
    "ruff_top": ((59, 45), (9, 1.5, 3.5), (-4.5, 1.3, -9)),
    "front_leg": ((103, 0), (5, 4.5, 5), (0.5, 12, -7.5)),
    "hind_leg": ((91, 45), (5, 4.5, 5), (0.5, 12, 4.5)),
    "cap": ((0, 40), (7, 6.5, 6.5), (-3.5, 1.5, -12)),
    "cap_top": ((106, 26), (6, 1.5, 5), (-3, 0.5, -11.5)),
    "forelock": ((50, 40), (5, 2, 3), (-2.5, -0.5, -13)),
    "forelock_curl": ((66, 40), (4, 1.5, 1.5), (-2, -0.5, -14.5)),
    "forelock_tip": ((77, 40), (3, 1, 1), (-1.5, 0, -15)),
    "ear_fin": ((85, 40), (2.5, 2.5, 0.5), (3.3, 2.6, -11.5)),
    "crest_low": ((103, 10), (0.5, 1, 3.5), (-0.25, 3, -4.5)),
    "crest_high": ((111, 10), (0.5, 1.5, 4), (-0.25, 2.5, -1)),
    "crest_low_tip": ((103, 16), (0.5, 1, 2.5), (-0.25, 2, -3)),
    "crest_high_tip": ((109, 16), (0.5, 1, 3), (-0.25, 1.5, 0.5)),
}

# Dark to light.
WOOL = [(10, 24, 48), (15, 40, 72), (24, 62, 98), (38, 90, 126), (62, 126, 154), (104, 168, 184)]
# Membranes and their darker rays, as on Leviaram's crest and fin.
FIN = [(18, 58, 72), (34, 100, 108), (62, 146, 142), (112, 190, 172)]
# Luminous spots per look; the normal one has no name.
GLOW = {"": (90, 220, 205), "void": (222, 140, 255), "rainbow": (255, 244, 190)}
BLACK = (0, 0, 0)
TRANSPARENT = (0, 0, 0, 0)

# One curl, as steps in WOOL: a light rim that rolls in on one side, a hollow below it and a dark seam to the next.
CURL = ((-1, 1, 2, 1, -1), (1, 1, 0, 2, 0), (0, 0, -1, 1, 0), (-1, 0, 0, 0, -1), (-2, -1, -1, -1, -2))
CURL_WIDTH = 5
ROW_HEIGHT = 4
# Heights in the model between which the wool darkens from the back to the belly.
BACK_Y, BELLY_Y = 4, 13
# The rainbow variant's hue at the forelock; one full turn leads from there to the rump.
FRONT_HUE = 0.95
FRONT_Z, REAR_Z = -15, 10
# Parts whose wool is lighter, so that head and ruff stand out from the body.
LIGHTER = {"ruff": 0.32, "ruff_wide": 0.32, "cap": 0.2, "cap_top": 0.2, "forelock": 0.2, "forelock_curl": 0.2,
           "forelock_tip": 0.2}


def noise(x: int, y: int, z: int, seed: int) -> float:
    """Deterministic pseudo-random value in [0, 1] for a cell."""
    value = ((x + 91) * 73856093) ^ ((y + 47) * 19349663) ^ ((z + 13) * 83492791) ^ ((seed + 5) * 2971215073)
    value = (value * 2654435761) & 0xFFFFFFFF
    value ^= value >> 15
    value = (value * 2246822519) & 0xFFFFFFFF
    value ^= value >> 13
    return (value & 0xFFFFFF) / 0xFFFFFF


def faces(box: str) -> dict:
    """Texel rectangles (x, y, width, height) of a cube's faces in Minecraft's box layout.

    Keys name the cube side. In model space y points down, so "top" is the lowest y; "front" is the lowest z and
    "left" the lowest x.
    """
    (u, v), (width, height, depth), _ = BOXES[box]
    layout = {
        "top": (u + depth, v, width, depth),
        "bottom": (u + depth + width, v, width, depth),
        "left": (u, v + depth, depth, height),
        "front": (u + depth, v + depth, width, height),
        "right": (u + depth + width, v + depth, depth, height),
        "back": (u + 2 * depth + width, v + depth, width, height),
    }
    return {side: tuple(round(value * SCALE) for value in area) for side, area in layout.items()}


def place(box: str, side: str, x: int, y: int) -> tuple:
    """Model coordinates of a texel's center."""
    _, (width, height, depth), (left, top, front) = BOXES[box]
    across, down = (x + 0.5) / SCALE, (y + 0.5) / SCALE
    if side in ("top", "bottom"):
        return left + across, top if side == "top" else top + height, front + depth - down
    if side in ("left", "right"):
        return (left, top + down, front + depth - across) if side == "left" else (
            left + width, top + down, front + across)
    return (left + across, top + down, front) if side == "front" else (
        left + width - across, top + down, front + depth)


def wool(box: str, side: str, x: int, y: int) -> tuple:
    """Rows of curls that run along the body and, on top, away from the spine to both sides."""
    model_x, model_y, model_z = place(box, side, x, y)
    level_face = side in ("top", "bottom")
    along = floor((model_x if side in ("front", "back") else model_z) * SCALE + 100)
    down = floor((abs(model_x) if level_face else model_y + 1) * SCALE + 20)
    row = down // ROW_HEIGHT
    along += (row * 2 + (row % 3 == 1)) % CURL_WIDTH + (noise(row, 0, 0, 8) > 0.5)
    column = along // CURL_WIDTH
    variation = noise(column, row, int(level_face), 4)
    # Some curls sit lower or roll in on the other side.
    line = down % ROW_HEIGHT + (0 if variation > 0.12 else 1)
    texel = along % CURL_WIDTH
    if noise(column, row, 3, 5) <= 0.4:
        texel = CURL_WIDTH - 1 - texel
    depth = max(0, min(1, (model_y - BACK_Y) / (BELLY_Y - BACK_Y)))
    shade = 2.55 - 1.5 * depth + LIGHTER.get(box, 0) + 0.9 * (variation - 0.5) + 0.8 * CURL[line][texel]
    shade += {"top": 0.55, "bottom": -1}.get(side, 0)
    return WOOL[max(0, min(len(WOOL) - 1, round(shade)))]


def ear_fin(side: str, x: int, y: int, width: int) -> tuple:
    """Rays from the head to the lighter rim."""
    if side not in ("front", "back"):
        return FIN[3 if side == "right" else 1]
    outward = x if side == "front" else width - 1 - x
    return FIN[0 if y % 2 == 1 else 2 if outward > 2 else 1]


def crest(box: str, side: str, x: int, y: int, width: int) -> tuple:
    """Color of a membrane between upright rays, lighter toward its edge, and whether the texel shines."""
    tip = box.endswith("tip")
    if side not in ("left", "right"):
        return FIN[3 if tip else 1], False
    along = x if side == "right" else width - 1 - x
    if along % 3 == 0:
        return FIN[0], False
    if tip:
        return FIN[3 if y == 0 else 2], y == 1 and along == 1
    return FIN[2 if y == 0 else 1], False


def texel(box: str, side: str, x: int, y: int, width: int) -> tuple:
    """Color, and whether the texel shines."""
    if box == "ear_fin":
        return ear_fin(side, x, y, width), False
    if box.startswith("crest"):
        return crest(box, side, x, y, width)
    return wool(box, side, x, y), False


def hsv(hue: float, saturation: float, value: float) -> tuple:
    return tuple(round(255 * part) for part in hsv_to_rgb(hue % 1, min(1, saturation), min(1, value)))


def recolor(look: str, box: str, side: str, x: int, y: int, normal: tuple) -> tuple:
    """Turns a texel of the normal texture into the look's: purple, or a rainbow that runs from the head to the tail."""
    hue, saturation, value = rgb_to_hsv(*(part / 255 for part in normal))
    fin = box.startswith(("ear", "crest"))
    if look == "void":
        # The membranes stay a little redder than the wool, as they are greener in the normal look.
        return hsv(0.76 + (0.05 if fin else 0), saturation * (0.8 if fin else 0.9), value * 1.05)
    along = (place(box, side, x, y)[2] - FRONT_Z) / (REAR_Z - FRONT_Z)
    return hsv(FRONT_HUE + along + (0.5 if fin else 0), 0.35 + 0.45 * saturation, 1 - (1 - value) ** 2.2)


def draw(look: str) -> tuple:
    """Draws a look's fleece and glow texture as {(x, y): (r, g, b, a)}; the normal look's name is empty."""
    fleece, glow = {}, {}
    for box in BOXES:
        for side, (left, top, width, height) in faces(box).items():
            for y in range(height):
                for x in range(width):
                    assert (left + x, top + y) not in fleece, f"{box} overlaps another cube"
                    color, light = texel(box, side, x, y, width)
                    if look:
                        color = recolor(look, box, side, x, y, color)
                    fleece[(left + x, top + y)] = color + (255,)
                    if light:
                        glow[(left + x, top + y)] = GLOW[look] + (255,)
    return pad(fleece), glow


def pad(image: dict) -> dict:
    """Continues every face by one texel into the unused area around it.

    A pixel on a cube's edge may read the texel beyond the face. A transparent one would leave a hole there, which shows
    as a thin line of background between two cubes.
    """
    padded = dict(image)
    for x, y in image:
        for beside in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if 0 <= beside[0] < WIDTH * SCALE and 0 <= beside[1] < HEIGHT * SCALE:
                padded.setdefault(beside, image[(x, y)])
    return padded


def main() -> None:
    width, height = WIDTH * SCALE, HEIGHT * SCALE
    for look in ("", "void", "rainbow"):
        fleece, glow = draw(look)
        name = f"water_sheeper_{look}" if look else "water_sheeper"
        for suffix, image, empty in (("", fleece, TRANSPARENT), ("_glow", glow, BLACK + (255,))):
            pixels = [image.get((x, y), empty) for y in range(height) for x in range(width)]
            (DESTINATION / f"{name}{suffix}.png").write_bytes(encode_png(width, height, pixels))


if __name__ == "__main__":
    main()
