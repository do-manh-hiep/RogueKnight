"""Generate RogueKnight UI pixel-art assets (original work of the RogueKnight team).

Run from the repository root:  python tools/art/generate_ui_assets.py
Output: assets/images/ui/** and assets/images/pieces/v2/*.png

Every sprite is drawn here from ASCII art or simple geometry, using the palette of the
existing piece sprites (cream / ink / lavender / red) plus a navy background family and a
gold accent. Shapes are authored without outlines; an ink outline is added automatically.
Re-running the script overwrites the files, so edit the art here, not the PNGs.
"""
from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
UI = ROOT / "assets" / "images" / "ui"
PIECES = ROOT / "assets" / "images" / "pieces"

# Palette (sampled from assets/images/pieces/*.png, plus navy family and gold accent).
INK = (0x18, 0x14, 0x2C, 255)
CREAM = (0xFF, 0xEE, 0xCB, 255)
LAVENDER = (0x96, 0x84, 0xB2, 255)
RED = (0xFF, 0x1F, 0x5A, 255)
GOLD = (0xFF, 0xC8, 0x57, 255)
GOLD_DARK = (0xC9, 0x8A, 0x2E, 255)
NAVY0 = (0x0E, 0x13, 0x28, 255)
NAVY1 = (0x14, 0x1A, 0x3A, 255)
NAVY2 = (0x1F, 0x26, 0x50, 255)
NAVY3 = (0x2B, 0x34, 0x66, 255)
NAVY4 = (0x3B, 0x46, 0x85, 255)
BLUE = (0x45, 0x5C, 0xC4, 255)
BLUE_DARK = (0x2C, 0x3A, 0x8A, 255)
CLEAR = (0, 0, 0, 0)

LEGEND = {
    ".": CLEAR, "k": INK, "c": CREAM, "l": LAVENDER, "r": RED, "g": GOLD, "d": GOLD_DARK,
    "n": NAVY3, "m": NAVY2, "b": BLUE, "B": BLUE_DARK,
}


def sprite(rows: list[str], outline: bool = True) -> Image.Image:
    width = len(rows[0])
    for index, row in enumerate(rows):
        if len(row) != width:
            raise ValueError(f"row {index} has width {len(row)}, expected {width}: {row!r}")
    pad = 1 if outline else 0
    image = Image.new("RGBA", (width + 2 * pad, len(rows) + 2 * pad), CLEAR)
    for y, row in enumerate(rows):
        for x, char in enumerate(row):
            image.putpixel((x + pad, y + pad), LEGEND[char])
    return add_outline(image) if outline else image


def add_outline(image: Image.Image, color=INK) -> Image.Image:
    out = image.copy()
    w, h = image.size
    for y in range(h):
        for x in range(w):
            if image.getpixel((x, y))[3] != 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and image.getpixel((nx, ny))[3] != 0:
                    out.putpixel((x, y), color)
                    break
    return out


def pad(image: Image.Image, amount: int = 1) -> Image.Image:
    out = Image.new("RGBA", (image.width + 2 * amount, image.height + 2 * amount), CLEAR)
    out.alpha_composite(image, (amount, amount))
    return out


def scaled(image: Image.Image, factor: int) -> Image.Image:
    return image.resize((image.width * factor, image.height * factor), Image.NEAREST)


def save(image: Image.Image, path: Path, factor: int = 2) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    scaled(image, factor).save(path)


# --------------------------------------------------------------------------- icons (12x12-ish)
ICONS = {
    "wait": [
        "cccccccccccc",
        "cllllllllllc",
        ".lggggggggl.",
        ".lggggggggl.",
        "..lggggggl..",
        "...lggggl...",
        "....lggl....",
        "....lggl....",
        "...llllll...",
        "..llllllll..",
        ".llggggggll.",
        ".lggggggggl.",
        "cllllllllllc",
        "cccccccccccc",
    ],
    "move": [
        "..ccc.......",
        "..ccc.......",
        "..ccc.......",
        "..ccc...c...",
        "..ccc...cc..",
        "..ccccccccc.",
        "..cccccccccc",
        "..ccccccccc.",
        "........cc..",
        "........c...",
    ],
    "sword": [
        "..........cc",
        ".........clc",
        "........clc.",
        ".......clc..",
        "......clc...",
        ".....clc....",
        "..g.clc.....",
        "..ggcl......",
        "...gg.......",
        "..gdgg......",
        ".gd..gg.....",
        "gd..........",
    ],
    "cannon_move": [
        "...ggggg....",
        "..g.....g...",
        ".g.......g..",
        ".g.......g..",
        ".g.....ggggg",
        ".g......ggg.",
        ".g.......g..",
        "...llll.....",
        "...llll.....",
        "...llll.....",
        "nnnnnnnnnnnn",
    ],
    "cannon_attack": [
        ".....gg.....",
        ".g...gg...g.",
        "..g..gg..g..",
        "...grrrrg...",
        ".ggrrccrrgg.",
        ".ggrrccrrgg.",
        "...grrrrg...",
        "..g..gg..g..",
        ".g...gg...g.",
        ".....gg.....",
    ],
    "skewer": [
        "..........gg",
        ".........ggg",
        "........ggg.",
        ".......lgg..",
        "......ll.r..",
        ".....ll.r...",
        "....ll......",
        "...ll.......",
        "..ll........",
        ".ll.........",
        "ll..........",
    ],
    "gear": [
        "....lll....",
        ".l.lllll.l.",
        "..lllllll..",
        ".lll...lll.",
        "llll...llll",
        ".lll...lll.",
        "..lllllll..",
        ".l.lllll.l.",
        "....lll....",
    ],
    "exit": [
        "....cccccc",
        "....c....c",
        "..c.c....c",
        ".cc.c....c",
        "cccccc...c",
        ".cc.c....c",
        "..c.c....c",
        "....c....c",
        "....cccccc",
    ],
    "restart": [
        "...cccc.c..",
        "..c....cc..",
        ".c....ccc..",
        ".c.........",
        "c.........c",
        "c.........c",
        "c.........c",
        ".c.......c.",
        "..c.....c..",
        "...ccccc...",
    ],
    "back": [
        "...c......",
        "..cc......",
        ".ccccccccc",
        "cccccccccc",
        ".ccccccccc",
        "..cc......",
        "...c......",
    ],
    "play": [
        "c......",
        "ccc....",
        "ccccc..",
        "ccccccc",
        "ccccc..",
        "ccc....",
        "c......",
    ],
    "shield": [
        "lllllllll",
        "llllcllll",
        "llllcllll",
        "lcccccccl",
        "llllcllll",
        ".lllclll.",
        ".lllclll.",
        "..llcll..",
        "...lll...",
        "....l....",
    ],
    "speed": [
        "c...c....",
        "cc..cc...",
        ".cc..cc..",
        "..cc..cc.",
        ".cc..cc..",
        "cc..cc...",
        "c...c....",
    ],
    "grid": [
        "lllllllll",
        "l...l...l",
        "l...l...l",
        "l...l...l",
        "lllllllll",
        "l...l...l",
        "l...l...l",
        "l...l...l",
        "lllllllll",
    ],
    "crown": [
        "g...g...g",
        "gg.ggg.gg",
        "ggggrgggg",
        "ggggggggg",
        "ddddddddd",
    ],
    "skull": [
        "..ccccc..",
        ".ccccccc.",
        "ccccccccc",
        "ckkccckkc",
        "ckkccckkc",
        "cccckcccc",
        ".ccccccc.",
        "..c.c.c..",
        "..ccccc..",
    ],
    "heart": [
        ".rrr.rrr.",
        "rrrrrrccr",
        "rrrrrrrcr",
        "rrrrrrrrr",
        ".rrrrrrr.",
        "..rrrrr..",
        "...rrr...",
        "....r....",
    ],
    "heart_empty": [
        ".mmm.mmm.",
        "mmmmmmmmm",
        "mmmmmmmmm",
        "mmmmmmmmm",
        ".mmmmmmm.",
        "..mmmmm..",
        "...mmm...",
        "....m....",
    ],
    "pip": [
        "..g..",
        ".ggg.",
        "ggcgg",
        ".ggg.",
        "..g..",
    ],
    "pip_empty": [
        "..m..",
        ".mmm.",
        "mmmmm",
        ".mmm.",
        "..m..",
    ],
    "hourglass_small": [
        "ccccccc",
        ".lgggl.",
        "..lgl..",
        "...l...",
        "..lll..",
        ".lgggl.",
        "ccccccc",
    ],
    "cannonball": [
        "..mmm..",
        ".mnnnm.",
        "mnccnnm",
        "mncnnnm",
        "mnnnnmm",
        ".mnmmm.",
        "..mmm..",
    ],
}


# --------------------------------------------------------------------------- title logotype
GLYPHS = {
    "R": ["cccc.", "c...c", "c...c", "cccc.", "c.c..", "c..c.", "c...c"],
    "O": [".ccc.", "c...c", "c...c", "c...c", "c...c", "c...c", ".ccc."],
    "G": [".ccc.", "c...c", "c....", "c.ccc", "c...c", "c...c", ".cccc"],
    "U": ["c...c", "c...c", "c...c", "c...c", "c...c", "c...c", ".ccc."],
    "E": ["ccccc", "c....", "c....", "cccc.", "c....", "c....", "ccccc"],
    "K": ["c...c", "c..c.", "c.c..", "cc...", "c.c..", "c..c.", "c...c"],
    "N": ["c...c", "cc..c", "c.c.c", "c.c.c", "c..cc", "c...c", "c...c"],
    "I": ["ccc", ".c.", ".c.", ".c.", ".c.", ".c.", "ccc"],
    "H": ["c...c", "c...c", "c...c", "ccccc", "c...c", "c...c", "c...c"],
    "T": ["ccccc", "..c..", "..c..", "..c..", "..c..", "..c..", "..c.."],
}


def logotype(text: str, top, bottom, stroke: int = 2) -> Image.Image:
    """Bold 5x7 letters (each pixel drawn as stroke x stroke) with a two-tone vertical gradient."""
    glyph_h = 7 * stroke
    width = sum(len(GLYPHS[ch][0]) * stroke + stroke for ch in text) - stroke
    image = Image.new("RGBA", (width, glyph_h), CLEAR)
    x0 = 0
    for ch in text:
        rows = GLYPHS[ch]
        for gy, row in enumerate(rows):
            for gx, char in enumerate(row):
                if char == ".":
                    continue
                color = top if gy < 4 else bottom
                for sy in range(stroke):
                    for sx in range(stroke):
                        image.putpixel((x0 + gx * stroke + sx, gy * stroke + sy), color)
        x0 += len(rows[0]) * stroke + stroke
    return image


def title_logo() -> Image.Image:
    rogue = logotype("ROGUE", CREAM, LAVENDER)
    knight = logotype("KNIGHT", GOLD, GOLD_DARK)
    gap = 6
    width = rogue.width + gap + knight.width
    height = rogue.height
    word = Image.new("RGBA", (width, height), CLEAR)
    word.alpha_composite(rogue, (0, 0))
    word.alpha_composite(knight, (rogue.width + gap, 0))
    word = add_outline(add_outline(word))  # 2px ink outline
    # Hard drop shadow (2px down) in navy for depth.
    canvas = Image.new("RGBA", (word.width + 2, word.height + 3), CLEAR)
    shadow = Image.new("RGBA", word.size, NAVY2)
    canvas.paste(shadow, (2, 3), word)
    canvas.alpha_composite(word, (0, 0))
    return canvas


# --------------------------------------------------------------------------- nine-patches
def frame(size: int, fill, rim_light, rim_dark, border=INK, studs=None) -> Image.Image:
    image = Image.new("RGBA", (size, size), fill)
    for i in range(size):
        for (x, y) in ((i, 0), (i, size - 1), (0, i), (size - 1, i)):
            image.putpixel((x, y), border)
    for i in range(1, size - 1):
        image.putpixel((i, 1), rim_light)
        image.putpixel((1, i), rim_light)
        image.putpixel((i, size - 2), rim_dark)
        image.putpixel((size - 2, i), rim_dark)
    for (x, y) in ((0, 0), (size - 1, 0), (0, size - 1), (size - 1, size - 1)):
        image.putpixel((x, y), CLEAR)  # rounded corner
    if studs:
        for (x, y) in ((3, 3), (size - 4, 3), (3, size - 4), (size - 4, size - 4)):
            image.putpixel((x, y), studs)
    return image


def panel() -> Image.Image:
    image = frame(12, NAVY1, NAVY3, NAVY0, studs=LAVENDER)
    return image


def button(fill, light, dark) -> Image.Image:
    return frame(10, fill, light, dark)


# --------------------------------------------------------------------------- markers / effects
def corner_marker(color, size: int = 16, length: int = 4, cross=None, dot=None) -> Image.Image:
    """Corner brackets inset by 1px; an ink outline keeps them readable on cream and lavender squares."""
    image = Image.new("RGBA", (size, size), CLEAR)
    first, last = 1, size - 2
    for i in range(length):
        for (x, y) in ((first + i, first), (first, first + i), (last - i, first), (last, first + i),
                       (first + i, last), (first, last - i), (last - i, last), (last, last - i)):
            image.putpixel((x, y), color)
    mid = size // 2
    if cross:
        for d in range(-2, 2):
            image.putpixel((mid + d, mid - 1), cross)
            image.putpixel((mid + d, mid), cross)
            image.putpixel((mid - 1, mid + d), cross)
            image.putpixel((mid, mid + d), cross)
    if dot:
        for (x, y) in ((mid - 1, mid - 1), (mid, mid - 1), (mid - 1, mid), (mid, mid)):
            image.putpixel((x, y), dot)
    return add_outline(image)


SCORCH = [
    "................",
    "......k.........",
    "...k..kk...k....",
    "....kkmmk.kk....",
    "..k.kmmmmkk.....",
    "...kmmkkmmmk.k..",
    ".kkmmkkkkkmmk...",
    "..kmmkkkkkkmkk..",
    "..kmkkkkkkkmmk..",
    "...kmkkkkkmmk.k.",
    ".k.kmmkkkmmk....",
    "....kkmmmmkk....",
    "...k..kkkk..k...",
    "......k..k......",
    "....k...........",
    "................",
]


def slash_strip() -> Image.Image:
    """Three 16x16 frames of a diagonal strike: thin streak, full cut, fading sparks."""
    frames = []
    for index in range(3):
        image = Image.new("RGBA", (16, 16), CLEAR)
        for t in range(2, 14):
            x, y = t, 15 - t
            if index == 0 and 5 <= t <= 10:
                image.putpixel((x, y), CREAM)
            elif index == 1:
                image.putpixel((x, y), CREAM)
                if 3 <= t <= 12:
                    image.putpixel((x, min(15, y + 1)), RED)
                    image.putpixel((max(0, x - 1), y), RED)
            elif index == 2 and t % 3 == 0:
                image.putpixel((x, y), LAVENDER)
                image.putpixel((min(15, x + 1), max(0, y - 2)), CREAM)
        frames.append(image)
    strip = Image.new("RGBA", (48, 16), CLEAR)
    for i, image in enumerate(frames):
        strip.alpha_composite(image, (i * 16, 0))
    return strip


# --------------------------------------------------------------------------- menu background
def menu_background() -> Image.Image:
    w, h = 160, 120
    image = Image.new("RGBA", (w, h), NAVY0)
    rng = random.Random(7)
    horizon = 64
    bayer = ((0, 2), (3, 1))
    for y in range(horizon):
        # Night-sky gradient: NAVY0 at the top, NAVY1 near the horizon, 2x2 ordered dithering between.
        t = y / horizon
        for x in range(w):
            threshold = (bayer[y % 2][x % 2] + 0.5) / 4
            image.putpixel((x, y), NAVY1 if (t - 0.45) * 2.2 > threshold else NAVY0)
    for _ in range(46):
        x, y = rng.randrange(w), rng.randrange(horizon - 8)
        image.putpixel((x, y), LAVENDER if rng.random() < 0.7 else CREAM)
    # Distant castle silhouette on the horizon (original shapes).
    skyline = [0] * w
    for x in range(w):
        base = 3 + int(2 * math.sin(x / 9.0))
        if 18 <= x <= 30 or 128 <= x <= 140:
            base = 14 + (2 if (x // 2) % 2 == 0 else 0)
        if 66 <= x <= 94:
            base = 9 + (2 if (x // 3) % 2 == 0 else 0)
        if 76 <= x <= 84:
            base = 20 + (2 if (x // 2) % 2 == 0 else 0)
        skyline[x] = base
    for x in range(w):
        for y in range(horizon - skyline[x], horizon):
            image.putpixel((x, y), NAVY2)
    for (x, y) in ((22, horizon - 10), (80, horizon - 15), (134, horizon - 9), (88, horizon - 6)):
        image.putpixel((x, y), GOLD)  # lit windows
    # Perspective chessboard floor below the horizon.
    cx = w / 2
    for y in range(horizon, h):
        depth = (y - horizon + 1) / (h - horizon)  # 0 at the horizon, 1 at the bottom edge
        z = 1.0 / depth                               # distance into the scene
        row_index = math.floor(z * 2.2)
        for x in range(w):
            u = (x - cx) * z / 14.0                   # perspective: lines converge at the horizon
            light = (math.floor(u) + row_index) % 2 == 0
            if depth < 0.12:
                color = NAVY1
            elif depth < 0.3:
                # Fade toward the horizon with 2x2 dithering.
                fade = (depth - 0.12) / 0.18
                near = (bayer[y % 2][x % 2] + 0.5) / 4 < fade
                color = (NAVY3 if light else NAVY2) if near else (NAVY2 if light else NAVY1)
            else:
                color = NAVY4 if light else NAVY3
            image.putpixel((x, y), color)
    # Horizon glow line.
    for x in range(w):
        if x % 2 == 0:
            image.putpixel((x, horizon), LAVENDER if abs(x - cx) < 40 else NAVY3)
    # Gentle vignette: darken only the outer corners with a sparse 2x2 pattern.
    for y in range(h):
        for x in range(w):
            dx, dy = (x - cx) / cx, (y - h / 2) / (h / 2)
            if dx * dx + dy * dy > 1.7 and bayer[y % 2][x % 2] < 2:
                image.putpixel((x, y), NAVY0)
    return image


# --------------------------------------------------------------------------- piece sprites (v2)
# Enemies: deep plum stone with glowing red eyes/gems; player Knight: blue armour with gold trim.
ENEMY_LIGHT = (0x8A, 0x76, 0xB8, 255)
ENEMY_MID = (0x4E, 0x41, 0x80, 255)
ENEMY_DARK = (0x2A, 0x23, 0x50, 255)
HERO_LIGHT = (0x9D, 0xB4, 0xFF, 255)
HERO_MID = (0x4F, 0x6A, 0xD6, 255)
HERO_DARK = (0x2C, 0x3A, 0x8A, 255)
def put(image: Image.Image, points, color) -> None:
    for x, y in points:
        image.putpixel((x, y), color)


def rock_boulder() -> Image.Image:
    """Rounded plum boulder with a lavender rim light and a crack."""
    image = Image.new("RGBA", (14, 14), CLEAR)
    cx, cy = 6.5, 7.5
    for y in range(14):
        for x in range(14):
            dx, dy = (x - cx) / 6.6, (y - cy) / 5.8
            if dx * dx + dy * dy <= 1.0 and y >= 2:
                shade = dx * 0.7 + dy * 0.7
                color = ENEMY_LIGHT if shade < -0.45 else ENEMY_DARK if shade > 0.35 else ENEMY_MID
                image.putpixel((x, y), color)
    put(image, [(7, 4), (8, 5), (8, 6), (9, 7)], ENEMY_DARK)          # crack
    put(image, [(4, 4), (5, 3)], CREAM)                                # specular glint
    return image


# --------------------------------------------------------------------------- piece sprites (v3, 18x23)
# Each piece has its own silhouette; symmetric pieces are authored as a left half and mirrored,
# with light (L) turning dark (D) on the right so every piece is lit from the upper left.
STEEL_LIGHT = (0xC9, 0xC3, 0xE6, 255)
STEEL_DARK = (0x7D, 0x74, 0xA8, 255)
RED_DARK = (0xA3, 0x12, 0x3D, 255)
PIECE_LEGEND = {
    ".": CLEAR, "L": ENEMY_LIGHT, "M": ENEMY_MID, "D": ENEMY_DARK, "r": RED, "R": RED_DARK,
    "g": GOLD, "G": GOLD_DARK, "c": CREAM, "k": INK, "s": STEEL_LIGHT, "S": STEEL_DARK,
    "h": HERO_LIGHT, "b": HERO_MID, "B": HERO_DARK, "w": (0xFF, 0xFF, 0xFF, 255),
}
MIRROR_SHADE = {"L": "D", "h": "B"}


def from_rows(rows: list[str]) -> Image.Image:
    width = len(rows[0])
    image = Image.new("RGBA", (width, len(rows)), CLEAR)
    for y, row in enumerate(rows):
        if len(row) != width:
            raise ValueError(f"row {y} has width {len(row)}, expected {width}: {row!r}")
        for x, ch in enumerate(row):
            image.putpixel((x, y), PIECE_LEGEND[ch])
    return image


def mirrored(half: list[str]) -> Image.Image:
    rows = [left + "".join(MIRROR_SHADE.get(ch, ch) for ch in reversed(left)) for left in half]
    return from_rows(rows)


BASE_HALF = [".GGGGGGGG", ".LMMMMMMM", "LMMMMMMMM", "LMMMMMMMM", "DDDDDDDDD", "........."]

PAWN_V3 = [
    "..............r...",
    ".............rrr..",
    "..............s...",
    "......MMM.....S...",
    ".....MLLMM....S...",
    "....MLMMMMD...S...",
    "....MDrDrDD...S...",
    "....MDDDDDD...S...",
    ".....MMMMD....S...",
    "....MLLMMMD..cS...",
    "...MLMMMMMDDDcS...",
    "...MLMMMMMMD..S...",
    "...MLMMMMMMD..S...",
    "....LMMRMMD...S...",
    "....LMMRMMD...S...",
    "...LMMMMMMMD..S...",
    "...LMMMMMMMD..S...",
    "..GGGGGGGGGGG.S...",
    "..LMMMMMMMMMD.....",
    ".LMMMMMMMMMMMD....",
    ".LMMMMMMMMMMMD....",
    ".DDDDDDDDDDDDD....",
    "..................",
]

ROOK_V3 = [
    ".........",
    ".LLL..LLL",
    ".LMM..LMM",
    ".LMMMMMMM",
    ".LMMMMMMM",
    "..DDDDDDD",
    "..LMMMMMM",
    "..LMMMMrr",
    "..LMMMMMR",
    "..LMDMMMD",
    "..LMMMMMM",
    "..LMMMDMM",
    "..LMMMMMM",
    "..LDMMMMD",
    "..LMMMMMM",
    "..LMMMDMM",
    ".LMMMMMMM",
] + BASE_HALF

BISHOP_V3 = [
    "........g",
    ".......LM",
    "......LMM",
    ".....LMMM",
    ".....LMMr",
    ".....LMrr",
    ".....LMMM",
    "......LMM",
    ".....GGGG",
    "......DDD",
    "......DrD",
    ".....LMMM",
    "....LMMMg",
    "....LMMMg",
    "...LMMMMg",
    "...LMMMMg",
    "..LMMMMMg",
] + BASE_HALF

KING_V3 = [
    "........g",
    "......ggg",
    "........g",
    "..g..g..g",
    "..gg.gg.g",
    "..ggggggg",
    "..ggrgggg",
    "..GGGGGGG",
    "...LMMMMM",
    "...LDDrDD",
    "...LMMMMM",
    "....DDDDD",
    "..gLMMMMM",
    ".LMMMMgMM",
    ".LMMMMMgM",
    "LMMMMMMMg",
    "LMMMMMMMM",
] + BASE_HALF

QUEEN_V3 = [
    "...r....r",
    "...g...gg",
    "..gg..ggg",
    "..ggggggg",
    "..GGGGGGG",
    "..LMMMMMM",
    "..LMDDrDD",
    "..LMMMMMM",
    "..LMDDDDD",
    "...LMMMMM",
    "...LMMMMM",
    "...LMMMrr",
    "..LMMMrrc",
    "..LMMMMrr",
    ".LMMMMMMM",
    "LMMMMMMMM",
    "LMMMMMMMM",
] + BASE_HALF

KNIGHT_V3 = [
    "..........ggg.....",
    ".........gGgg.....",
    "........ggG.......",
    ".......hbbb.......",
    "......hbbbbbB.....",
    ".....hbbwkbbbB....",
    "....hbbbbbbbbbB...",
    "...hbbbbbbbbbbbB..",
    "..hbbbbbbbbbbbbB..",
    "..hbbbkbbbbbbbbB..",
    "...BBB.hbbbbbbbB..",
    ".......hbbbbbbB...",
    "......hbbbbbbbB...",
    ".....hbbbbbbbbB...",
    ".....gggggggggg...",
    "....hbbbbbbbbbbB..",
    "...hbbbbbbbbbbbbB.",
    "..gggggggggggggggg",
    "..hbbbbbbbbbbbbbB.",
    ".hbbbbbbbbbbbbbbbB",
    ".hbbbbbbbbbbbbbbbB",
    ".BBBBBBBBBBBBBBBBB",
    "..................",
]


def board_tile(fill, edge) -> Image.Image:
    """16x16 board square: flat fill with a 1px darker bottom/right edge for a subtle bevel."""
    image = Image.new("RGBA", (16, 16), fill)
    for i in range(16):
        image.putpixel((i, 15), edge)
        image.putpixel((15, i), edge)
    return image


def main() -> None:
    save(board_tile(CREAM, (0xF0, 0xDC, 0xB4, 255)), UI / "board_light.png", factor=1)
    save(board_tile(LAVENDER, (0x86, 0x74, 0x9F, 255)), UI / "board_dark.png", factor=1)
    for name, rows in ICONS.items():
        save(sprite(rows), UI / "icons" / f"{name}.png")
    save(title_logo(), UI / "title_logo.png")
    save(panel(), UI / "panel.png")
    save(button(NAVY2, NAVY4, NAVY1), UI / "button.png")
    save(button(NAVY3, BLUE, NAVY2), UI / "button_hover.png")
    save(button((0x4A, 0x3A, 0x22, 255), GOLD, GOLD_DARK), UI / "button_selected.png")
    save(button(NAVY1, NAVY2, NAVY0), UI / "button_disabled.png")
    save(corner_marker(CREAM, dot=GOLD), UI / "marker_move.png", factor=1)
    save(corner_marker(RED, cross=RED), UI / "marker_attack.png", factor=1)
    save(corner_marker(GOLD, length=5), UI / "marker_select.png", factor=1)
    save(slash_strip(), UI / "fx_slash.png", factor=1)
    save(sprite(SCORCH, outline=False), UI / "fx_scorch.png", factor=1)
    save(menu_background(), UI / "menu_bg.png", factor=4)
    v2 = PIECES / "v2"
    pieces = {
        "knight": from_rows(KNIGHT_V3), "pawn": from_rows(PAWN_V3), "rook": mirrored(ROOK_V3),
        "bishop": mirrored(BISHOP_V3), "king": mirrored(KING_V3), "queen": mirrored(QUEEN_V3),
    }
    for name, art in pieces.items():
        save(add_outline(pad(art)), v2 / f"{name}.png", factor=8)  # 20x25 px, drawn 2x in game
    save(add_outline(pad(rock_boulder())), UI / "rock.png", factor=8)
    save(Image.new("RGBA", (1, 1), (255, 255, 255, 255)), UI / "white.png", factor=1)
    save(sprite(["rr", "rr", "rr", "..", "rr"]), UI / "icons" / "warn.png")  # "!" above enemies about to act
    print("UI assets written to", UI)


if __name__ == "__main__":
    main()
