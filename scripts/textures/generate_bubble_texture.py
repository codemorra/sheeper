#!/usr/bin/env python3
"""Generate the gray bubble that boss effects and air vents tint in the void and rainbow layouts.

It has the shape of vanilla's bubble, whose own blue would turn dark under most tints. Uses Python's standard library.

Usage:
    python3 scripts/textures/generate_bubble_texture.py

Writes src/main/resources/assets/sheeper/textures/particle/tinted_bubble.png.
"""

from pathlib import Path

from png_writer import encode_png

PROJECT_ROOT = Path(__file__).resolve().parents[2]
DESTINATION = PROJECT_ROOT / "src/main/resources/assets/sheeper/textures/particle/tinted_bubble.png"

# "#" is the rim, "+" its lighter lower right side and "o" the highlight.
ROWS = (
    "........",
    "...###..",
    "..#...#.",
    ".#.oo..+",
    ".#.o...+",
    ".#.....+",
    "..#...+.",
    "...+++..",
)
COLORS = {
    ".": (0, 0, 0, 0),
    "#": (205, 205, 205, 255),
    "+": (236, 236, 236, 255),
    "o": (255, 255, 255, 255),
}


def main() -> None:
    DESTINATION.parent.mkdir(parents=True, exist_ok=True)
    pixels = [COLORS[texel] for row in ROWS for texel in row]
    DESTINATION.write_bytes(encode_png(len(ROWS[0]), len(ROWS), pixels))
    print(f"Wrote {DESTINATION.relative_to(PROJECT_ROOT)}")


if __name__ == "__main__":
    main()
