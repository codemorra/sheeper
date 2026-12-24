#!/usr/bin/env python3
"""Generate the portal inscription's textures, models and block states using Python's standard library.

The inscription is a stone tablet of 2 by 2 blocks with a ram's head and cryptic signs, one per style of portal temple
and each broken in the manner of its temple. A relief of 32x32 pixels tells how far each pixel stands out from the wall:
missing, recessed or whole. The models are built from it, so cracks and broken edges have real depth. The signs are a
texture of their own, white on transparent, which the client draws glowing in the layout's color.

Usage:
    python3 scripts/textures/generate_inscription_textures.py

Writes, below src/main/resources/assets/sheeper, textures/block/portal_inscription_<style>.png,
textures/entity/portal_inscription_signs_<style>.png, models/block/portal_inscription_<style>_<part>.json and
blockstates/portal_inscription.json.
"""

import colorsys
import json
from pathlib import Path

from png_writer import encode_png

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/sheeper"

SIZE = 32
BLOCK = 16
# The whole tablet's edges in the picture, the last ones included.
LEFT, TOP, RIGHT, BOTTOM = 2, 1, 29, 30
MISSING, RECESSED, WHOLE = 0, 1, 2
CLEAR = (0, 0, 0, 0)
STYLES = ("mossy", "copper", "cave", "void", "rainbow")
# Name of a part, as seen by the reader, with its place in the picture.
PARTS = {"upper_left": (0, 0), "upper_right": (BLOCK, 0), "lower_left": (0, BLOCK), "lower_right": (BLOCK, BLOCK)}
# Turn of the model, which faces north, for every direction the tablet faces.
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270}

# Dark to light.
STONES = {
    "mossy": [(33, 38, 38), (43, 49, 48), (54, 60, 58), (66, 72, 69), (82, 88, 84)],
    "copper": [(36, 40, 43), (47, 52, 55), (59, 64, 67), (72, 77, 80), (92, 97, 98)],
    "cave": [(42, 40, 37), (54, 52, 47), (66, 63, 57), (80, 76, 69), (98, 93, 84)],
    "void": [(24, 24, 30), (38, 38, 46), (52, 52, 62), (68, 68, 80), (92, 92, 106)],
    "rainbow": [(150, 141, 132), (184, 176, 165), (208, 201, 190), (224, 218, 208), (240, 236, 228)],
}
# How strongly the rainbow tablet's felt is dyed, from 0 to 1.
FELT_SATURATION = 0.17
MOSS = [(52, 70, 26), (72, 94, 34), (94, 118, 46)]
VERDIGRIS = [(44, 96, 82), (62, 128, 108), (88, 160, 134)]
DRIPSTONE = [(98, 74, 62), (124, 98, 84), (150, 124, 106)]

RAM = ("..###.....###..",
       ".#...#...#...#.",
       "#..#..###..#..#",
       "#.##.#...#.##.#",
       "#....#.#.#....#",
       ".#...#...#...#.",
       "..##..#.#..##..",
       "......###......")
SIGNS = (
    ("#...#", "#.#.#", "#.#.#", "..#..", ".###."),
    (".##..", "#..#.", "..##.", ".#...", ".####"),
    ("..#..", ".#.#.", "#...#", ".....", "#####"),
    ("#.#.#", ".....", "#####", "..#..", "..#.."),
    ("####.", "...#.", ".#.#.", ".#...", ".####"),
    ("..#..", "#.#.#", "#.#.#", "#...#", ".###."),
    ("#..#.", "#..#.", ".##.#", "....#", "####."),
    (".###.", "#...#", "#.#.#", "#....", ".###."),
    ("#.###", "#.#..", "#.#.#", "..#.#", "###.#"),
    (".#.#.", "#.#.#", ".....", ".###.", "#...#"),
    ("##...", ".#.#.", ".###.", ".#.#.", "...##"),
    ("..#..", ".##..", "#.#.#", "..##.", "..#.."),
)
SIGN_ROWS = (13, 19, 25)
SIGN_COLUMNS = (5, 11, 17, 23)


def noise(x: int, y: int, seed: int) -> float:
    """Deterministic pseudo-random value in [0, 1] for a pixel."""
    value = ((x + 91) * 73856093) ^ ((y + 47) * 19349663) ^ ((seed + 5) * 2971215073)
    value = (value * 2654435761) & 0xFFFFFFFF
    value ^= value >> 15
    value = (value * 2246822519) & 0xFFFFFFFF
    value ^= value >> 13
    return (value & 0xFFFFFF) / 0xFFFFFF


def line(points: list) -> list:
    """Pixels of a line through the points, one step at a time."""
    pixels = [points[0]]
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        steps = max(abs(x1 - x0), abs(y1 - y0))
        pixels.extend((round(x0 + (x1 - x0) * step / steps), round(y0 + (y1 - y0) * step / steps))
                      for step in range(1, steps + 1))
    return pixels


def tinted(color: tuple, x: int, y: int) -> tuple:
    """Dyes the light felt in a pale rainbow, half a turn off the resting signs' rainbow, so that they stand out."""
    tint = colorsys.hsv_to_rgb(((x + y) / (4 * BLOCK) + 0.5) % 1, FELT_SATURATION, 1)
    return tuple(round(channel * part) for channel, part in zip(color, tint))


class Tablet:
    """A tablet's relief, stone colors and signs, whole until a style breaks it."""

    def __init__(self, style: str):
        self.style = style
        self.relief = [[WHOLE if LEFT <= x <= RIGHT and TOP <= y <= BOTTOM else MISSING for x in range(SIZE)]
                       for y in range(SIZE)]
        self.cover = {}
        self.signs = set()
        self.write()
        getattr(self, style)()

    def write(self):
        for y, row in enumerate(RAM):
            self.signs.update((9 + x, 3 + y) for x, mark in enumerate(row) if mark == "#" and 9 + x <= RIGHT)
        self.signs = {(x - 1, y) for x, y in self.signs}
        order = 0
        for top in SIGN_ROWS:
            for left in SIGN_COLUMNS:
                sign = SIGNS[order % len(SIGNS)]
                order += 1
                self.signs.update((left + x, top + y) for y, row in enumerate(sign) for x, mark in enumerate(row)
                                  if mark == "#")

    def cut(self, pixels, level: int):
        """Lowers pixels to a level; what is lower already stays."""
        for x, y in pixels:
            if 0 <= x < SIZE and 0 <= y < SIZE:
                self.relief[y][x] = min(self.relief[y][x], level)

    def level(self, x: int, y: int) -> int:
        return self.relief[y][x] if 0 <= x < SIZE and 0 <= y < SIZE else MISSING

    def edge_distance(self, x: int, y: int) -> int:
        return min(x - LEFT, RIGHT - x, y - TOP, BOTTOM - y)

    def pixels(self):
        return ((x, y) for y in range(SIZE) for x in range(SIZE))

    def mossy(self):
        """Washed round by the water, without its lower right corner, with moss in the cracks."""
        for x, y in self.pixels():
            dx = max(LEFT + 5 - x, x - (RIGHT - 5), 0)
            dy = max(TOP + 5 - y, y - (BOTTOM - 5), 0)
            if (dx * dx + dy * dy) ** 0.5 > 5.2 + noise(x // 2, y // 2, 1) * 0.9:
                self.cut([(x, y)], MISSING)
            # The corner breaks off along a rough diagonal.
            if x + y * 0.8 > 44.5 + noise(x // 3, y // 3, 2) * 3:
                self.cut([(x, y)], MISSING)
            elif x + y * 0.8 > 42.5 + noise(x // 2, y // 2, 3) * 3:
                self.cut([(x, y)], RECESSED)
        crack = line([(18, 24), (15, 20), (15, 17), (10, 12), (9, 8), (6, 4)])
        branch = line([(15, 18), (20, 12), (23, 11)])
        self.cut(crack + branch, RECESSED)
        for x, y in crack + branch + line([(3, 27), (9, 30), (15, 29)]):
            for ox, oy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
                if self.level(x + ox, y + oy) and noise(x + ox, y + oy, 4) > (0.25 if ox == oy == 0 else 0.6):
                    self.cover[(x + ox, y + oy)] = MOSS
        for x, y in self.pixels():
            if self.level(x, y) and y > 24 and noise(x // 3, y // 2, 5) + (y - 24) * 0.09 > 0.92:
                self.cover[(x, y)] = MOSS

    def copper(self):
        """Broken cleanly across, its lower piece slipped, with chipped edges and verdigris run down from the top."""
        def fracture(x):
            return 20.5 - x * 0.34 + (1 if x > 18 else 0)

        whole = {(x, y): self.relief[y][x] for x, y in self.pixels()}
        signs = self.signs
        self.signs = {(x, y) for x, y in signs if y < fracture(x)}
        self.signs |= {(x + 1, y) for x, y in signs if y >= fracture(x)}
        for x, y in self.pixels():
            below = y >= fracture(x)
            self.relief[y][x] = whole.get((x - 1, y), MISSING) if below else whole[(x, y)]
            if abs(y - fracture(x)) < 1:
                self.cut([(x, y)], RECESSED if 12 <= x <= 18 else MISSING)
        for cx, cy, radius in ((2, 7, 2.3), (29, 5, 1.8), (13, 1, 1.9), (30, 19, 2.6), (9, 30, 2.2), (22, 31, 2.6),
                               (3, 27, 1.7), (28, 1, 2.2)):
            for x, y in self.pixels():
                away = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 + noise(x, y, 11) * 0.7
                if away < radius:
                    self.cut([(x, y)], MISSING)
                elif away < radius + 0.9:
                    self.cut([(x, y)], RECESSED)
        self.cut(line([(20, 14), (23, 9), (22, 5)]), RECESSED)
        for column, length in ((4, 13), (5, 7), (11, 5), (18, 4), (24, 9), (25, 15), (26, 8), (15, 3)):
            for y in range(TOP, TOP + length):
                if noise(column, y, 12) > 0.15 + 0.5 * (y - TOP) / length:
                    self.cover[(column, y)] = VERDIGRIS

    def cave(self):
        """Flaking in broad scales, under a crust of dripstone that has worn some of the signs away."""
        for x, y in self.pixels():
            distance = self.edge_distance(x, y)
            if 0 <= distance < 2 and noise(x // 2, y // 2, 21) > 0.45 + distance * 0.3:
                self.cut([(x, y)], MISSING if distance == 0 else RECESSED)
        for cx, cy, width, height in ((24, 15, 5.5, 4.2), (6, 26, 5, 3.4), (4, 8, 3, 5), (17, 29, 5, 2.2)):
            for x, y in self.pixels():
                away = ((x - cx) / width) ** 2 + ((y - cy) / height) ** 2
                if away + noise(x // 2, y // 2, 22) * 0.45 < 1:
                    self.cut([(x, y)], RECESSED)
        self.cut(line([(20, 17), (15, 22), (15, 26), (12, 29)]), RECESSED)
        drops = {2: 3, 3: 6, 4: 9, 5: 5, 6: 3, 7: 2, 12: 2, 13: 2, 19: 2, 20: 2, 22: 2, 23: 3, 24: 6, 25: 4, 26: 7,
                 27: 11, 28: 6, 29: 3}
        for x in range(LEFT, RIGHT + 1):
            for y in range(TOP - 1, TOP + drops.get(x, 1)):
                self.cover[(x, y)] = DRIPSTONE
                self.relief[y][x] = WHOLE

    def void(self):
        """Cracked into pieces that have drifted apart, with gaps of nothing between them."""
        centers = ((7, 6, -1, 0), (22, 5, 1, -1), (5, 18, -1, 0), (16, 15, 0, 0), (27, 17, 1, 0), (9, 28, 0, 1),
                   (22, 27, 1, 1))
        signs, self.signs = self.signs, set()
        pieces = {}
        for x, y in self.pixels():
            away = sorted((((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 + noise(x // 2, y // 2, 31) * 1.1, index)
                          for index, (cx, cy, _, _) in enumerate(centers))
            if self.relief[y][x] and away[1][0] - away[0][0] > 1.35:
                pieces[(x, y)] = away[0][1]
        self.relief = [[MISSING] * SIZE for _ in range(SIZE)]
        for (x, y), index in pieces.items():
            _, _, ox, oy = centers[index]
            if 0 <= x + ox < SIZE and 0 <= y + oy < SIZE:
                self.relief[y + oy][x + ox] = WHOLE
                if (x, y) in signs:
                    self.signs.add((x + ox, y + oy))
        for x, y in self.pixels():
            open_sides = sum(not self.level(x + ox, y + oy) for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if open_sides >= 2 and noise(x, y, 32) > 0.55:
                self.cut([(x, y)], RECESSED)
            if open_sides >= 3:
                self.cut([(x, y)], MISSING)

    def rainbow(self):
        """Of light felt: frayed edges and a tear from above, held together by a few threads."""
        for x, y in self.pixels():
            distance = self.edge_distance(x, y)
            if distance == 0 and noise(x, y, 41) > 0.42:
                self.cut([(x, y)], MISSING)
            elif distance == 0:
                self.cut([(x, y)], RECESSED)
        for y in range(TOP, 19):
            middle = 25 - (y - TOP) * 0.42 + (noise(0, y // 2, 42) - 0.5) * 1.6
            half = max(0.5, 1.7 - (y - TOP) * 0.075)
            for x in range(SIZE):
                if abs(x - middle) < half and y not in (5, 9, 13):
                    self.cut([(x, y)], MISSING)
                elif abs(x - middle) < half + 0.8:
                    self.cut([(x, y)], RECESSED)
        for cx, cy, radius in ((2, 30, 3.4), (30, 27, 2.4)):
            self.cut([(x, y) for x, y in self.pixels()
                      if ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 + noise(x, y, 43) < radius], MISSING)

    def carved(self, x: int, y: int) -> bool:
        """Returns whether a sign is still there: only on the whole face, not below a cover."""
        return (x, y) in self.signs and self.level(x, y) == WHOLE and (x, y) not in self.cover

    def color(self, x: int, y: int) -> tuple:
        if not self.level(x, y):
            return CLEAR
        level = self.level(x, y)
        shade = 2 + (noise(x, y, 61) > 0.72) - (noise(x, y, 62) > 0.75)
        if self.style == "rainbow":
            shade = 2 + ((x + y) % 2 == 0) * (noise(x, y, 63) > 0.3)
        if level == RECESSED:
            # Below the grotto's flakes the stone is fresh and pale.
            shade += 1 if self.style == "cave" else -1
        # Light falls from the upper left.
        if level > self.level(x - 1, y) or level > self.level(x, y - 1):
            shade += 1
        elif level > self.level(x + 1, y) or level > self.level(x, y + 1):
            shade -= 1
        if self.carved(x, y):
            shade = 0
        elif self.carved(x - 1, y) or self.carved(x, y - 1):
            shade += 1
        ramp = STONES[self.style]
        cover = self.cover.get((x, y))
        if cover:
            ramp = cover
            shade = shade // 2 + (noise(x, y, 64) > 0.6)
        color = ramp[max(0, min(len(ramp) - 1, shade))]
        return (tinted(color, x, y) if self.style == "rainbow" else color) + (255,)

    def glow(self, x: int, y: int) -> tuple:
        if self.carved(x, y):
            return 255, 255, 255, 255
        near = self.level(x, y) == WHOLE and any(self.carved(x + ox, y + oy)
                                                 for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        return (255, 255, 255, 38) if near else CLEAR

    def boxes(self, left: int, top: int) -> list:
        """Covers a part's relief with as few boxes of one level as a simple sweep finds, as (x, y, width, height)."""
        taken = set()
        boxes = []
        for y in range(top, top + BLOCK):
            for x in range(left, left + BLOCK):
                level = self.level(x, y)
                if not level or (x, y) in taken:
                    continue
                width = 1
                while (x + width < left + BLOCK and self.level(x + width, y) == level
                       and (x + width, y) not in taken):
                    width += 1
                height = 1
                while y + height < top + BLOCK and all(
                        self.level(column, y + height) == level and (column, y + height) not in taken
                        for column in range(x, x + width)):
                    height += 1
                taken.update((column, row) for column in range(x, x + width) for row in range(y, y + height))
                boxes.append((x, y, width, height))
        return boxes

    def model(self, left: int, top: int) -> dict:
        """The part as a block model that faces north, where the picture's left side lies at the highest x."""
        def face(x, y, width, height):
            return {"uv": [x / 2, y / 2, (x + width) / 2, (y + height) / 2], "texture": "#tablet"}

        elements = []
        for x, y, width, height in self.boxes(left, top):
            level = self.level(x, y)
            columns, rows = range(x, x + width), range(y, y + height)
            faces = {"north": face(x, y, width, height)}
            if any(self.level(column, y - 1) < level for column in columns):
                faces["up"] = face(x, y, width, 1)
            if any(self.level(column, y + height) < level for column in columns):
                faces["down"] = face(x, y + height - 1, width, 1)
            if any(self.level(x - 1, row) < level for row in rows):
                faces["east"] = dict(face(x, y, 1, height))
            if any(self.level(x + width, row) < level for row in rows):
                faces["west"] = dict(face(x + width - 1, y, 1, height))
            elements.append({
                "from": [left + BLOCK - x - width, top + BLOCK - y - height, BLOCK - level],
                "to": [left + BLOCK - x, top + BLOCK - y, BLOCK],
                "faces": faces,
            })
        texture = f"sheeper:block/portal_inscription_{self.style}"
        return {"ambientocclusion": False, "textures": {"particle": texture, "tablet": texture}, "elements": elements}


def write(path: str, content: bytes):
    target = ASSETS / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(content)


def write_json(path: str, content: dict):
    write(path, (json.dumps(content, separators=(",", ":")) + "\n").encode())


def main():
    variants = {}
    for style in STYLES:
        tablet = Tablet(style)
        write(f"textures/block/portal_inscription_{style}.png",
              encode_png(SIZE, SIZE, [tablet.color(x, y) for x, y in tablet.pixels()]))
        write(f"textures/entity/portal_inscription_signs_{style}.png",
              encode_png(SIZE, SIZE, [tablet.glow(x, y) for x, y in tablet.pixels()]))
        for part, (left, top) in PARTS.items():
            model = f"block/portal_inscription_{style}_{part}"
            write_json(f"models/{model}.json", tablet.model(left, top))
            for facing, turn in FACINGS.items():
                variant = {"model": f"sheeper:{model}"}
                if turn:
                    variant["y"] = turn
                variants[f"facing={facing},part={part},style={style}"] = variant
    write_json("blockstates/portal_inscription.json", {"variants": variants})


if __name__ == "__main__":
    main()
