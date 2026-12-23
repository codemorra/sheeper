#!/usr/bin/env python3
"""Generate Leviaram's body texture and its glow texture using Python's standard library.

The body has scales in deep-sea blue on back, flanks and arms, pale belly plates, a long, dark ram's head with a light
muzzle, bone-colored ribbed horns overgrown with barnacles and coral, dark hooves and a collar of wet wool; its trident,
crown, shoulder guard and tail rings are tarnished gold. Crest and fin have membranes with rays, and stumps show flesh
and bone. The glow texture holds only the luminous spots, on black, for the additive glow layer.

The void and rainbow layouts have variants of both: in the void everything that is blue or green turns purple; in the
rainbow layout it runs through all colors from head to tail, with fluffy pale wool, polished gold and a friendly face.

BOXES mirrors the cubes of LeviaramModel (texture offset and size in model units); change
both together. Every model unit is SCALE texels wide.

Usage:
    python3 scripts/textures/generate_leviaram_textures.py

Writes leviaram.png and leviaram_glow.png, and the same with _void and _rainbow after "leviaram", to
src/main/resources/assets/sheeper/textures/entity.
"""

from colorsys import hsv_to_rgb, rgb_to_hsv
from pathlib import Path

from png_writer import encode_png

PROJECT_ROOT = Path(__file__).resolve().parents[2]
DESTINATION = PROJECT_ROOT / "src/main/resources/assets/sheeper/textures/entity"

MODEL_SIZE = 128
SCALE = 2
SIZE = MODEL_SIZE * SCALE

# Name: texture offset (u, v) and cube size (x, y, z), as in LeviaramModel.
BOXES = {
    "chest": ((64, 0), (10, 4, 6.5)),
    "ribs": ((64, 11), (8, 3.5, 5.5)),
    "belly": ((64, 20), (5, 4.5, 4)),
    "hips": ((64, 29), (7, 3, 5)),
    "head": ((30, 0), (6, 5, 5)),
    "face": ((34, 20), (5, 5, 5)),
    "muzzle": ((30, 10), (4, 4, 4)),
    "ear": ((52, 17), (3, 1.5, 1)),
    "horn_0": ((64, 40), (3, 3, 3)),
    "horn_1": ((76, 40), (2.5, 3, 2.5)),
    "horn_2": ((86, 40), (2.5, 3, 2.5)),
    "horn_3": ((96, 40), (2, 3, 2)),
    "horn_4": ((104, 40), (2, 2.5, 2)),
    "horn_5": ((112, 40), (1.5, 2.5, 1.5)),
    "horn_6": ((118, 40), (1, 2, 1)),
    "barnacle": ((64, 80), (1, 1, 1)),
    "coral_stem": ((70, 80), (1, 1, 2.5)),
    "coral_twig": ((78, 80), (1, 1, 1)),
    "crown_front": ((64, 48), (6.5, 1.5, 0.5)),
    "crown_side": ((80, 48), (0.5, 1.5, 5)),
    "crown_back": ((64, 51), (6.5, 1.5, 0.5)),
    "crown_tall_prong": ((64, 54), (1, 2.5, 0.5)),
    "crown_prong": ((68, 54), (1, 1.5, 0.5)),
    "crown_stump": ((72, 54), (1, 0.5, 0.5)),
    "collar": ((64, 58), (9, 2.5, 7.5)),
    "collar_front": ((98, 58), (6, 2, 1)),
    "collar_back": ((98, 62), (7, 2, 1)),
    "collar_strand": ((98, 66), (1, 3, 0.5)),
    "guard": ((64, 70), (3.5, 2.5, 4.5)),
    "guard_plate": ((82, 70), (1, 3, 3.5)),
    "shoulder": ((98, 0), (3, 4, 3.5)),
    "arm": ((24, 19), (2.5, 7, 2.5)),
    "trident_shaft": ((60, 20), (1, 20, 1)),
    "trident_bar": ((20, 52), (7, 1, 1)),
    "trident_side_prong": ((20, 55), (1, 5, 1)),
    "trident_middle_prong": ((26, 55), (1, 7, 1)),
    "trident_collar": ((32, 55), (2, 2, 2)),
    "neck": ((0, 51), (4, 3, 4)),
    "tail_0": ((0, 32), (6.5, 4.5, 5.5)),
    "tail_1": ((24, 32), (5.5, 4, 5.5)),
    "tail_2": ((0, 42), (4.5, 3, 5.5)),
    "tail_3": ((20, 42), (3, 2, 5.5)),
    "tail_4": ((38, 42), (2, 1.5, 5.5)),
    "crest": ((64, 84), (0.5, 1, 4)),
    "crest_spine": ((74, 84), (0.5, 1, 3)),
    "crest_low_spine": ((82, 84), (0.5, 0.5, 3)),
    "ring_1": ((64, 90), (6.5, 5, 1)),
    "ring_3": ((80, 90), (4, 3, 1)),
    "fin_lobe": ((64, 98), (3.5, 0.5, 6.5)),
    "fin_outer_lobe": ((84, 98), (3, 0.5, 5.5)),
    "fin_middle": ((102, 98), (3, 0.5, 3.5)),
    "stump_0": ((64, 106), (6, 4, 2.5)),
    "stump_1": ((82, 106), (5.5, 3.5, 2.5)),
    "stump_2": ((100, 106), (4.5, 3, 2.5)),
    "stump_3": ((64, 114), (3.5, 2, 2.5)),
    "stump_4": ((78, 114), (2, 1, 2.5)),
}

# Per torso cube: its upper edge in texels below the neck, so scales and plates run on from cube to cube, and the
# width of the scales on either side of the breast plates.
TORSO = {"chest": (0, 5), "ribs": (8, 3), "belly": (13, 1), "hips": (22, 3)}

# Dark to light.
SCALES = [(9, 27, 44), (14, 44, 64), (21, 66, 86), (32, 94, 108), (56, 130, 134)]
BELLY = [(62, 98, 96), (112, 150, 132), (146, 180, 152), (176, 204, 172)]
# One scale from its root to its rim; the next row lies half a scale beside it.
SCALE_SHADES = ((1, 2, 2, 1), (2, 3, 3, 2), (1, 2, 2, 1), (0, 1, 1, 0))
SKIN = [(10, 28, 42), (17, 46, 62), (26, 64, 78), (40, 86, 96)]
MUZZLE = [(34, 60, 68), (66, 98, 98), (100, 132, 124)]
HORN = [(112, 74, 66), (176, 134, 108), (208, 178, 146), (232, 212, 182)]
HOOF = [(20, 18, 25), (38, 34, 43), (62, 57, 67)]
GOLD = [(74, 60, 38), (132, 106, 56), (186, 152, 80), (228, 202, 130)]
PATINA = (58, 122, 112)
SHAFT = [(16, 26, 34), (28, 46, 54), (44, 70, 76)]
# Wet wool, as dark and green as seaweed.
WOOL = [(20, 40, 36), (36, 64, 50), (58, 92, 64), (92, 124, 82)]
BARNACLE = [(70, 72, 70), (150, 150, 138), (196, 194, 178)]
CORAL = [(112, 44, 52), (166, 72, 72), (206, 116, 100)]
# Membranes of crest and fin with their darker rays.
FIN = [(18, 58, 72), (34, 100, 108), (62, 146, 142), (112, 190, 172)]
FLESH = [(58, 24, 36), (96, 42, 50), (132, 66, 66)]
BONE = (208, 200, 174)
EYE = (228, 178, 82)
FANG = (226, 216, 190)
PUPIL = (12, 14, 20)
# First texel of the eyes from the forehead.
EYE_START = 4
GLOW_CORE = (130, 255, 236)
GLOW_HALO = (18, 96, 92)
# The void variant's eyes and luminous spots.
VOID_EYE = (244, 128, 255)
VOID_GLOW_CORE = (222, 140, 255)
VOID_GLOW_HALO = (74, 24, 112)
# The friendly face of the rainbow variant.
FRIENDLY_SKIN = [(40, 72, 132), (54, 108, 164), (76, 146, 194), (112, 184, 214), (164, 220, 230)]
FRIENDLY_MUZZLE = [(124, 142, 178), (172, 194, 212), (212, 226, 228), (242, 246, 238)]
# From the upper lid down to the light lower part of the iris.
FRIENDLY_EYE = [(30, 20, 48), (52, 32, 88), (104, 60, 156), (178, 116, 214)]
SPARKLE = (255, 255, 255)
BLUSH = (255, 132, 164)
NOSE = [(156, 72, 104), (220, 124, 146), (250, 176, 186)]
SMILE = (112, 50, 88)
# Hues of blue and green parts, which the variants recolor.
WATER_HUES = (0.28, 0.63)
# Hue in the rainbow variant at the neck; one full turn leads from there to the tail's tip.
NECK_HUE = 0.95
# Texels from the neck to the hips' lower edge and from there to the tail's tip.
TORSO_LENGTH = 28
TAIL_LENGTH = 55
BLACK = (0, 0, 0)
TRANSPARENT = (0, 0, 0, 0)


def noise(x: int, y: int, seed: int) -> float:
    """Deterministic pseudo-random value in [0, 1] for a texel."""
    value = ((x + 1) * 73856093) ^ ((y + 1) * 19349663) ^ ((seed + 1) * 83492791)
    return ((value * 2654435761) & 0xFFFFFF) / 0xFFFFFF


def mix(a: tuple, b: tuple, amount: float) -> tuple:
    return tuple(round(a[i] * (1 - amount) + b[i] * amount) for i in range(3))


def faces(box: str) -> dict:
    """Texel rectangles (x, y, width, height) of a cube's faces in Minecraft's box layout.

    Keys name the cube side. In model space y points down, so "top" is the lowest y, and "front"
    is the lowest z. On tail cubes "top" is the back, "bottom" the belly and "front" the tip end.
    """
    (u, v), (width, height, depth) = BOXES[box]
    layout = {
        "top": (u + depth, v, width, depth),
        "bottom": (u + depth + width, v, width, depth),
        "left": (u, v + depth, depth, height),
        "front": (u + depth, v + depth, width, height),
        "right": (u + depth + width, v + depth, depth, height),
        "back": (u + 2 * depth + width, v + depth, width, height),
    }
    return {side: tuple(round(value * SCALE) for value in area) for side, area in layout.items()}


def scale_color(across: int, along: int, darkness: float, seed: int) -> tuple:
    """One texel of overlapping rounded scales, 4 x 4 texels each; `along` runs toward the tail tip."""
    row = along // 4
    shifted = across + (row % 2) * 2
    shade = SCALE_SHADES[along % 4][shifted % 4]
    if shade == 3 and noise(shifted // 4, row, seed) > 0.6:
        shade = 4
    return mix(SCALES[shade], SCALES[0], darkness)


def belly_color(across: int, width: int, along: int, darkness: float) -> tuple:
    """One texel of the cross plates, 4 texels long, darker toward their rim."""
    shade = (3, 2, 2, 0)[along % 4]
    if across in (0, width - 1):
        shade = max(0, shade - 1)
    return mix(BELLY[shade], SCALES[1], darkness)


def torso(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    start, rim = TORSO[box]
    along = y + start
    if side == "top":
        return scale_color(x, y, 0.25, 1)
    if side == "bottom":
        return SCALES[1]
    if side == "front":
        # The breast plates narrow toward the neck.
        rim += max(0, 2 - y // 2) if box == "chest" else 0
        if rim <= x < width - rim:
            return belly_color(x - rim, width - 2 * rim, along, 0)
        return scale_color(x, along, 0.05, 2)
    if side == "back":
        spine = abs(x - (width - 1) / 2) < 1.1
        return scale_color(x, along, 0.6 if spine else 0.3, 3)
    return scale_color(x, along, 0.12, 4)


def tail(index: int, side: str, x: int, y: int, width: int, height: int) -> tuple:
    darkness = 0.08 + 0.1 * index
    if side == "bottom":
        # Drawn from the tip end up, so the plates continue those of the torso.
        return belly_color(x, width, y, darkness * 0.8)
    if side == "top":
        spine = abs(x - (width - 1) / 2) < 1.1
        return scale_color(x, y, min(0.85, darkness + (0.45 if spine else 0.2)), 5 + index)
    if side in ("left", "right"):
        along = x if side == "left" else width - 1 - x
        if y == height - 1:
            return mix(BELLY[0], SCALES[1], 0.3 + darkness)
        return scale_color(y, along, darkness + 0.15 * (1 - y / height), 5 + index)
    if side == "back":
        # The waist end shows on a severed segment.
        return wound(x, y, width, height)
    return mix(SCALES[1], SCALES[0], darkness)


def wound(x: int, y: int, width: int, height: int) -> tuple:
    """A cut end: flesh around the bone inside a rim of scales."""
    if x in (0, width - 1) or y in (0, height - 1):
        return SCALES[1]
    across, along = abs(x - (width - 1) / 2), abs(y - (height - 1) / 2)
    if across <= max(0.5, width / 10) and along <= 0.5:
        return BONE
    return FLESH[0 if noise(x, y, 95) > 0.7 else 2 if across < width / 4 and along < height / 4 else 1]


def stump(side: str, x: int, y: int, width: int, height: int) -> tuple:
    if side == "front":
        return wound(x, y, width, height)
    return mix(FLESH[1 if noise(x, y, 96) > 0.5 else 0], SCALES[0], 0.35)


def crest(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Rays that rise from the back, lighter toward the edge."""
    if side in ("left", "right"):
        return FIN[0 if x % 3 == 2 else 1 if box == "crest" else 2]
    return FIN[2 if side == "top" else 1]


def fin(side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Rays along the lobes; the membrane lightens toward the rim, which is the texture's lower end."""
    if side not in ("top", "bottom"):
        return FIN[3 if side == "front" else 1]
    if y == height - 1:
        return FIN[3]
    if x % 3 == 1:
        return FIN[0]
    return mix(FIN[1], FIN[2], y / height) if noise(x, y, 97) > 0.2 else FIN[1]


def head(side: str, x: int, y: int, width: int, height: int) -> tuple:
    shade = 1 + (noise(x, y, 20) > 0.72)
    if side == "bottom" or y >= height - 2 and side != "top":
        shade = 0
    if side == "top" and abs(x - (width - 1) / 2) < 1.1:
        shade = 3
    return SKIN[shade]


def face(side: str, x: int, y: int, width: int, height: int) -> tuple:
    """The upper part of the long face: stern eyes in dark sockets under brows that slant slightly toward
    the nose."""
    if side == "top":
        column = x if x < width // 2 else width - 1 - x
        # The upper end of the texture lies at the forehead, the lower one at the muzzle.
        if column < 2 and y == EYE_START + 1 or column == 0 and y == EYE_START:
            return EYE
        brow = EYE_START - 1 + column // 2
        if column < 4 and y in (brow - 1, brow):
            return SKIN[0 if y == brow else 3]
        if column < 3 and EYE_START <= y < EYE_START + 3:
            return SKIN[0]
        if y in (height - 3, height - 1) and column >= 2:
            # Snarl folds across the bridge.
            return SKIN[0]
        return mix(SKIN[3 if column >= 3 else 1 + (noise(x, y, 21) > 0.7)], MUZZLE[1], 0.35 * y / height)
    if side in ("left", "right"):
        toward_muzzle = x if side == "left" else width - 1 - x
        if y == 0 and toward_muzzle in (EYE_START, EYE_START + 1):
            return EYE
        if EYE_START - 2 <= toward_muzzle < EYE_START + 3 and y < 3:
            return SKIN[0]
        # The cheek darkens toward the jaw.
        base = SKIN[2 if noise(x, y, 22) > 0.7 else 1]
        return mix(mix(base, MUZZLE[1], 0.35 * toward_muzzle / width), SKIN[0], 0.6 * max(0, y - 5) / height)
    # The rim around the muzzle; close to its color, so the step does not look like a strap.
    return mix(SKIN[2], MUZZLE[1], 0.35) if side == "front" else SKIN[0]


def muzzle(side: str, x: int, y: int, width: int, height: int) -> tuple:
    """The narrow end of the face with flared nostrils and a grim mouth with fangs."""
    column = x if x < width // 2 else width - 1 - x
    if side == "front":
        # The nostrils slant down toward the middle.
        if (column, y) in ((1, 1), (2, 1), (2, 2)):
            return PUPIL
        if y in (4, 5):
            fang = column == 1 or column == 3 and y == 4
            return FANG if fang else PUPIL
        if column == width // 2 - 1 and y == 3:
            return MUZZLE[0]
        return MUZZLE[2 if y < 3 else 1 if y == 3 else 0]
    if side == "top":
        if y in (1, 3) and column >= 1:
            return SKIN[0]
        return mix(SKIN[3 if column >= 2 else 2], MUZZLE[2], 0.25 + 0.5 * y / height)
    if side in ("left", "right"):
        toward_nose = x if side == "left" else width - 1 - x
        # The corners of the mouth are drawn down toward the cheek.
        mouth = 4 if toward_nose >= 5 else 5 if toward_nose >= 2 else 6
        if y in (mouth, mouth + 1):
            return FANG if toward_nose in (6, 3) and y == mouth or toward_nose == 6 else PUPIL
        return mix(SKIN[1], MUZZLE[0 if y > mouth else 2], 0.35 + 0.6 * toward_nose / width)
    return MUZZLE[0]


def ear(side: str, x: int, y: int, width: int, height: int) -> tuple:
    if side == "front" and 0 < y < height - 1 and x > 0:
        return MUZZLE[1]
    return SKIN[2 if side in ("top", "front") else 1]


def horn(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Cross ribs along each piece of the horn; the pieces redden toward the root, where growth covers them."""
    piece = int(box[-1])
    if side in ("top", "bottom"):
        return HORN[1 if piece < 6 else 3]
    if piece < 4 and noise(x, y, 60 + 7 * piece + len(side)) > 0.9 + 0.02 * piece:
        return BARNACLE[1]
    # The texture's lower end lies toward the root.
    color = HORN[(3, 2, 0)[y % 3]]
    if piece < 3 and noise(x, y, 80 + 7 * piece + len(side)) > 0.84:
        return mix(color, WOOL[1], 0.6)
    return mix(color, HORN[0], max(0, 0.4 - 0.1 * piece))


def growth(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Barnacles with a dark opening, and coral with lighter tips."""
    if box == "barnacle":
        return BARNACLE[0 if (x, y) == (1, 1) else 2 if y == 0 else 1]
    if box == "coral_twig":
        return CORAL[2 if noise(x, y, 90) > 0.4 else 1]
    return CORAL[1 if noise(x, y, 91) > 0.35 else 0]


def tarnished_gold(x: int, y: int, height: int, seed: int) -> tuple:
    """Hammered gold, light along its upper edge and with patina toward the lower one."""
    if noise(x, y, seed) > 0.86 - 0.25 * y / height:
        return mix(PATINA, GOLD[0], 0.25)
    if y == 0:
        return GOLD[3]
    if y == height - 1:
        return GOLD[0]
    return GOLD[1 if noise(x, y, seed + 1) > 0.6 else 2]


def guard(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    if side == "bottom":
        return GOLD[0]
    if side == "top":
        return GOLD[3 if x in (0, width - 1) else 2 if noise(x, y, 73) > 0.25 else 1]
    # A groove divides the plates.
    if y == height // 2:
        return GOLD[0]
    return tarnished_gold(x, y, height, 74)


def wool(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Curls of 3 x 3 texels, each with a light upper rim; strands darken toward their ends."""
    if box == "collar_strand":
        return WOOL[2 if y < 2 else 1 if y < height - 1 or noise(x, y, 41) > 0.5 else 0]
    if side == "bottom":
        return WOOL[0]
    row = y // 3
    shifted = x + 2 * (row % 2)
    inside = (shifted % 3, y % 3)
    shade = 0 if inside == (2, 2) else 3 if inside == (0, 0) else 2 if 0 in inside else 1
    if noise(shifted // 3, row, 42) > 0.65:
        shade = max(0, shade - 1)
    return WOOL[shade]


def arm(side: str, x: int, y: int, width: int, height: int) -> tuple:
    hoof = 5
    if side == "top":
        return scale_color(x, y, 0.1, 30)
    if side == "bottom":
        return HOOF[0]
    if y >= height - hoof:
        if side == "front" and x == width // 2:
            return BLACK
        return HOOF[2 if y == height - hoof else 1]
    if y == height - hoof - 1:
        return BELLY[1]
    return scale_color(x, y, 0.05 + 0.25 * y / height, 30)


def trident(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Tarnished gold with patina on a dark shaft with gold rings."""
    if box == "trident_shaft" and y % 13 not in (0, 1):
        # A winding groove; the sides continue it around the shaft.
        return SHAFT[(y + x + (0 if side in ("left", "right") else width)) % 6 // 2]
    if box in ("trident_side_prong", "trident_middle_prong") and side not in ("top", "bottom") and y < 3:
        # Sharpened points.
        return GOLD[3]
    if noise(x, y, 50) > 0.8:
        return PATINA
    edge = x == 0 or y == height - 1
    return GOLD[1 if edge else 2]


def color(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    if box in TORSO:
        return torso(box, side, x, y, width, height)
    if box.startswith("tail"):
        return tail(int(box[-1]), side, x, y, width, height)
    if box.startswith("horn"):
        return horn(box, side, x, y, width, height)
    if box in ("barnacle", "coral_stem", "coral_twig"):
        return growth(box, side, x, y, width, height)
    if box.startswith("crown"):
        return tarnished_gold(x, y, height, 70)
    if box.startswith("guard"):
        return guard(box, side, x, y, width, height)
    if box.startswith("collar"):
        return wool(box, side, x, y, width, height)
    if box.startswith("crest"):
        return crest(box, side, x, y, width, height)
    if box.startswith("fin"):
        return fin(side, x, y, width, height)
    if box.startswith("ring"):
        return tarnished_gold(x, y, height, 98)
    if box.startswith("stump"):
        return stump(side, x, y, width, height)
    if box.startswith("trident"):
        return trident(box, side, x, y, width, height)
    if box == "neck":
        return scale_color(x, y, 0.3, 40)
    if box == "shoulder":
        return scale_color(x, y, 0, 31)
    return {"head": head, "face": face, "muzzle": muzzle, "ear": ear, "arm": arm}[box](side, x, y, width, height)


def rainbow_hue(box: str, side: str, x: int, y: int, width: int, height: int) -> float:
    """The rainbow variant's hue: it runs from the neck to the tip of the tail, and along arms, shaft and fin."""
    if box in TORSO:
        along = y + TORSO[box][0] if side not in ("top", "bottom") else TORSO[box][0]
    elif box.startswith(("tail", "ring")):
        toward_tip = x if side == "left" else width - 1 - x if side == "right" else height - 1 - y
        along = TORSO_LENGTH + 11 * int(box[-1]) + (toward_tip if side in ("left", "right", "top", "bottom") else 0)
    elif box.startswith("fin"):
        # Every ray has its own color.
        return x / width
    elif box.startswith("crest"):
        return 0.55 + 0.4 * x / width
    elif box in ("shoulder", "arm"):
        return NECK_HUE + 0.04 * y + (0.3 if box == "arm" else 0)
    elif box == "trident_shaft":
        return y / height
    else:
        # Collar and neck; the head has its own colors.
        return 0.55
    return NECK_HUE + along / (TORSO_LENGTH + TAIL_LENGTH)


def hsv(hue: float, saturation: float, value: float) -> tuple:
    return tuple(round(255 * part) for part in hsv_to_rgb(hue % 1, min(1, saturation), min(1, value)))


def ramp(shades: list, place: float) -> tuple:
    """A color between the shades, dark to light; the place may lie between two of them."""
    place = max(0, min(len(shades) - 1, place))
    lower = min(int(place), len(shades) - 2)
    return mix(shades[lower], shades[lower + 1], place - lower)


def friendly_head(box: str, side: str, x: int, y: int, width: int, height: int) -> tuple:
    """Head, ears, face and muzzle of the rainbow variant: large eyes, rosy cheeks, a pink nose and a smile."""
    column = x if x < width // 2 else width - 1 - x
    # Tufts of fur, so no area is of one flat color.
    fur = 0.7 * (noise(x, y, 110) - 0.5)
    # On the sides, how far a texel lies from the back of the head toward the nose.
    forward = x if side == "left" else width - 1 - x
    if box == "head":
        return ramp(FRIENDLY_SKIN, (2.6 if side == "top" else 2.2 - 1.6 * y / height) + fur)
    if box == "ear":
        inside = side == "front" and 0 < y < height - 1 and x > 0
        return mix(NOSE[1], NOSE[2], x / width) if inside else ramp(FRIENDLY_SKIN, 2.4 - y / height + fur)
    if box == "face":
        return friendly_eyes(side, x, y, width, height, column, forward, fur)
    if side == "front":
        return friendly_mouth(column, y, fur)
    if side == "top":
        # The bridge of the nose catches the light and turns from fur into the pale muzzle.
        light = 1.4 + 0.45 * column + fur
        return mix(ramp(FRIENDLY_SKIN, light + 1), ramp(FRIENDLY_MUZZLE, light + 0.4), min(1, 0.35 + y / height))
    if side in ("left", "right"):
        if (forward, y) in ((7, 4), (6, 4), (5, 3), (4, 3)):
            return SMILE
        light = 2.6 - 2.2 * y / height + fur
        base = mix(ramp(FRIENDLY_SKIN, light + 0.6), ramp(FRIENDLY_MUZZLE, light), min(1, 0.3 + forward / width))
        # A dimple behind the corner of the mouth.
        return mix(base, BLUSH, 0.6 if (forward, y) == (3, 2) else 0.3 if forward < 4 and 1 <= y < 4 else 0)
    return FRIENDLY_MUZZLE[0]


def friendly_eyes(side: str, x: int, y: int, width: int, height: int, column: int, forward: int,
                  fur: float) -> tuple:
    if side == "top":
        eye_row = y - EYE_START + 1
        if column < 3 and 0 <= eye_row < 4:
            if (column, eye_row) == (1, 1):
                return SPARKLE
            # The corner toward the nose is rounded off.
            if (column, eye_row) != (2, 3):
                return FRIENDLY_EYE[eye_row]
        # Raised brows, a light bridge, and the shadow of the crown over the forehead.
        light = 1.5 + 0.5 * column + 0.08 * y + fur - (1.1 if y == 0 else 0)
        if y == EYE_START - 2 and column in (1, 2):
            light = 0.8
        base = mix(ramp(FRIENDLY_SKIN, light), FRIENDLY_MUZZLE[2], 0.25 * y / height)
        return mix(base, BLUSH, max(0, 0.75 - 0.22 * (column + abs(y - EYE_START - 4))) if y > EYE_START + 2 else 0)
    if side in ("left", "right"):
        if y < 2 and EYE_START - 1 <= forward < EYE_START + 3:
            return FRIENDLY_EYE[max(0, forward - EYE_START + 1 - y)]
        base = ramp(FRIENDLY_SKIN, 2.9 - 2.4 * y / height + fur)
        distance = abs(forward - EYE_START - 4) + abs(y - 2)
        return mix(base, BLUSH, max(0, 0.75 - 0.18 * distance))
    if side == "front":
        # The rim around the muzzle continues the shades of both, so the step does not look like a strap.
        return mix(ramp(FRIENDLY_SKIN, 3.6 - 2 * y / height + fur), FRIENDLY_MUZZLE[2], 0.4 - 0.2 * y / height)
    return ramp(FRIENDLY_SKIN, 0.5 + fur)


def friendly_mouth(column: int, y: int, fur: float) -> tuple:
    """The muzzle's front: a pink nose above a mouth that curves up on both sides of its cleft."""
    if column >= 2 and y < 2:
        return NOSE[0] if (column, y) == (2, 1) else NOSE[2 if y == 0 else 1]
    if (column, y) in ((3, 2), (3, 3)):
        return mix(NOSE[0], FRIENDLY_MUZZLE[1], 0.5)
    if (column, y) in ((0, 4), (1, 5), (2, 5), (3, 4)):
        return SMILE
    # Round cheeks beside the nose, a light lower lip and the chin's shadow.
    light = {0: 2.3, 1: 2.7, 2: 3, 3: 2.7, 4: 2.3, 5: 1.5, 6: 2.1, 7: 0.7}[y]
    return ramp(FRIENDLY_MUZZLE, light - (0.6 if column == 0 else 0) + fur)


def recolor(look: str, box: str, side: str, x: int, y: int, width: int, height: int, normal: tuple) -> tuple:
    """Turns a texel of the normal texture into the look's."""
    if look == "rainbow" and box in ("head", "ear", "face", "muzzle"):
        return friendly_head(box, side, x, y, width, height)
    hue, saturation, value = rgb_to_hsv(*(part / 255 for part in normal))
    gold = box.startswith(("crown", "guard", "ring", "trident"))
    if look == "rainbow" and gold and (saturation < 0.3 or hue > 0.2) and box != "trident_shaft":
        # Polished: no patina.
        return GOLD[2]
    if look == "void" and normal == EYE:
        return VOID_EYE
    if saturation < 0.08 or not WATER_HUES[0] <= hue <= WATER_HUES[1]:
        return normal
    if look == "void":
        return hsv(0.76 + (hue - 0.5) * 0.25, saturation, value * 1.05)
    if box.startswith("collar"):
        return hsv(rainbow_hue(box, side, x, y, width, height) + 0.35, 0.34 - 0.55 * value, 0.6 + 0.8 * value)
    # Brightens dark scales most and keeps the steps between the pale belly plates.
    return hsv(rainbow_hue(box, side, x, y, width, height), saturation * (1.4 if saturation < 0.4 else 0.95),
               1 - (1 - value) ** 2.6)


def glow_colors(look: str, hue: float) -> tuple:
    """Core and halo of a luminous spot; in the rainbow variant they are paler than the scales around."""
    if look == "void":
        return VOID_GLOW_CORE, VOID_GLOW_HALO
    if look == "rainbow":
        return hsv(hue + 0.06, 0.3, 1), hsv(hue + 0.06, 0.75, 0.4)
    return GLOW_CORE, GLOW_HALO


def glow_spots(box: str, side: str, width: int, height: int) -> list:
    """Upper left texels of the 2 x 2 luminous spots on a face."""
    if box == "ribs":
        return [(3, 3), (width - 5, 3)] if side == "back" else []
    if box == "belly":
        return {"left": [(3, 4)], "right": [(width - 5, 4)],
                "back": [(2, 3), (width - 4, 3)]}.get(side, [])
    if box.startswith("tail") and side in ("left", "right"):
        return [(width // 2 - 1, max(0, height // 2 - 2))]
    if box == "arm" and side in ("left", "right"):
        return [(width // 2 - 1, 3)]
    return []


def draw(look: str) -> tuple:
    """Draws a look's body and glow texture as {(x, y): (r, g, b, a)}; the normal look's name is empty."""
    body, glow = {}, {}
    for box in BOXES:
        for side, (left, top, width, height) in faces(box).items():
            for y in range(height):
                for x in range(width):
                    assert (left + x, top + y) not in body, f"{box} overlaps another cube"
                    texel = color(box, side, x, y, width, height)
                    if look:
                        texel = recolor(look, box, side, x, y, width, height, texel)
                    body[(left + x, top + y)] = texel + (255,)
            for spot_x, spot_y in glow_spots(box, side, width, height):
                core, halo = glow_colors(look, rainbow_hue(box, side, spot_x, spot_y, width, height))
                around = recolor(look, box, side, spot_x, spot_y, width, height, SCALES[3]) if look else SCALES[3]
                for y in range(max(0, spot_y - 1), min(height, spot_y + 3)):
                    for x in range(max(0, spot_x - 1), min(width, spot_x + 3)):
                        core_x, core_y = spot_x <= x < spot_x + 2, spot_y <= y < spot_y + 2
                        place = (left + x, top + y)
                        if core_x and core_y:
                            glow[place] = core + (255,)
                            body[place] = mix(core, around, 0.35) + (255,)
                        elif core_x or core_y:
                            glow[place] = halo + (255,)
    return pad(body), glow


def pad(image: dict) -> dict:
    """Continues every face by one texel into the unused area around it.

    A pixel on a cube's edge may read the texel beyond the face. A transparent one would leave a hole there, which shows
    as a thin line of background between two cubes.
    """
    padded = dict(image)
    for x, y in image:
        for beside in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if 0 <= beside[0] < SIZE and 0 <= beside[1] < SIZE:
                padded.setdefault(beside, image[(x, y)])
    return padded


def main() -> None:
    DESTINATION.mkdir(parents=True, exist_ok=True)
    for look in ("", "void", "rainbow"):
        name = f"leviaram_{look}" if look else "leviaram"
        for file, image in zip((name, f"{name}_glow"), draw(look)):
            destination = DESTINATION / f"{file}.png"
            pixels = [image.get((x, y), TRANSPARENT) for y in range(SIZE) for x in range(SIZE)]
            destination.write_bytes(encode_png(SIZE, SIZE, pixels))
            print(f"Wrote {destination.relative_to(PROJECT_ROOT)}")


if __name__ == "__main__":
    main()
