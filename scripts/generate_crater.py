#!/usr/bin/env python3
"""Generate the /hammer summon crater as a bounded Minecraft item model.

The crater is procedural: a voxel heightfield of half-block columns shaped
by simple-impact-crater morphology (parabolic bowl, breccia-flattened
floor, raised rim, hummocky ejecta apron with radial streaks, scattered
rocks), textured with locally synthesized dirt/scorched/grass/strata
tiles. No external assets or code are used; the profile follows the
well-known ratios for simple craters (rim-to-floor depth about a fifth of
the rim diameter, rim height a few percent of diameter, ejecta blanket
fading outward).

Outputs land in the resource pack next to the hammer models:
  assets/universalhammer/models/item/crater.json
  assets/universalhammer/items/crater.json
  assets/universalhammer/textures/item/crater_*.png

Elements are authored at quarter scale (within Minecraft's -16..32
element bounds) and scaled x4 by the model's fixed display transform,
so in-world the crater spans 7 blocks. The surface plane is y=0: the
bowl dips about 1.75 blocks at the centre and the rim crests about
+0.4 above the surrounding ground, so the display sits proud on the
apron and sunk in the dug crater with no coplanar flicker.
"""

from __future__ import annotations

import argparse
import json
import math
import random
from pathlib import Path

try:
    from PIL import Image, ImageDraw
except ImportError:  # profile/model math stays importable for tests without Pillow
    Image = None
    ImageDraw = None

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_OUTPUT = ROOT / "src" / "main" / "resources" / "resource-pack"
MODEL_RELATIVE = Path("assets/universalhammer/models/item/crater.json")
ITEM_RELATIVE = Path("assets/universalhammer/items/crater.json")
TEXTURE_DIR_RELATIVE = Path("assets/universalhammer/textures/item")

SEED = 20261228
CELL = 0.5                 # column size in blocks
CELLS = 14                 # 14x14 columns -> 7x7 block extent
R_RIM = 3.0                # rim crest radius in blocks
DEPTH = 2.3                # parabolic bowl depth before breccia fill
BRECCIA_FILL = 0.55        # floor raised by this much (breccia lens)
RIM_HEIGHT = 0.38
RIM_SIGMA = 0.32
MODEL_SCALE = 4.0          # authored quarter scale; display.fixed multiplies by this
COLUMN_UNITS = 4           # authored column height (1 block at MODEL_SCALE)
TEXTURE_SIZE = 64


def hash01(ix: int, iz: int, salt: int = 0) -> float:
    """Deterministic per-column hash in [0, 1] (stable across runs/platforms)."""
    n = (ix * 374761393 + iz * 668265263 + salt * 974634211) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFFFFFF) / 4294967295.0


def profile_height(cx: float, cz: float, ix: int, iz: int) -> float:
    """Crater surface height in blocks at column centre (cx, cz)."""
    r = math.hypot(cx, cz)
    theta = math.atan2(cz, cx)
    if r < R_RIM:
        bowl = -DEPTH * (1.0 - (r / R_RIM) ** 2)
        floor = -(DEPTH - BRECCIA_FILL) + (hash01(ix, iz, 7) - 0.5) * 0.12
        t = min(1.0, max(0.0, (r - 0.6) / 0.8))
        t = t * t * (3.0 - 2.0 * t)
        base = floor * (1.0 - t) + bowl * t
    else:
        base = 0.0
    rim = RIM_HEIGHT * math.exp(-((r - R_RIM) ** 2) / (2.0 * RIM_SIGMA ** 2))
    apron = 0.0
    streak = 0.0
    if r > R_RIM:
        beyond = r - R_RIM
        apron = 0.14 * math.exp(-beyond * 1.6) * (0.7 + 0.6 * hash01(ix, iz, 3))
        streak = 0.16 * math.exp(-beyond * 1.9) * (max(0.0, math.sin(theta * 7.0 + 1.7)) ** 3)
    noise_amp = 0.16 if r > R_RIM else 0.08
    noise = (hash01(ix, iz, 5) - 0.5) * noise_amp
    height = base + rim + apron + streak + noise
    if r > R_RIM:
        height = max(height, -0.125)
    return height


def top_texture(cx: float, cz: float, ix: int, iz: int, height: float) -> str:
    # Scorch pools in the low bowl; the apron keeps its grassy dirt.
    r = math.hypot(cx, cz)
    if r >= 3.15:
        return "rim"
    if height <= -1.15:
        return "scorch"
    if height <= -0.55:
        return "scorch" if hash01(ix, iz, 11) < 0.55 else "dirt"
    return "dirt"


def _faces(top: str, side: str) -> dict:
    return {
        "up": {"uv": [0, 0, 16, 16], "texture": f"#{top}"},
        "north": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
        "south": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
        "east": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
        "west": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
    }


def build_elements() -> list[dict]:
    elements: list[dict] = []
    half = CELLS // 2
    for j in range(CELLS):
        for i in range(CELLS):
            cx = (i - half + 0.5) * CELL
            cz = (j - half + 0.5) * CELL
            r = math.hypot(cx, cz)
            if r > 3.85:
                continue  # round footprint: no square corner plateaus
            height = profile_height(cx, cz, i, j)
            top_units = round(height * 16 / MODEL_SCALE, 2)
            x0 = round((cx - CELL / 2) * 16 / MODEL_SCALE)
            x1 = round((cx + CELL / 2) * 16 / MODEL_SCALE)
            z0 = round((cz - CELL / 2) * 16 / MODEL_SCALE)
            z1 = round((cz + CELL / 2) * 16 / MODEL_SCALE)
            side = "strata" if r < 2.9 else "dirt"
            elements.append({
                "from": [x0, top_units - COLUMN_UNITS, z0],
                "to": [x1, top_units, z1],
                "faces": _faces(top_texture(cx, cz, i, j, height), side),
            })
    # Scattered ejecta rocks on the apron: small tilted cubes, dirt textured.
    rng = random.Random(SEED + 1)
    for _ in range(14):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(3.05, 3.6)
        x, z = math.cos(angle) * radius, math.sin(angle) * radius
        ix = min(CELLS - 1, max(0, int((x + 3.5) / CELL)))
        iz = min(CELLS - 1, max(0, int((z + 3.5) / CELL)))
        ground_units = profile_height(x, z, ix, iz) * 16 / MODEL_SCALE
        width = rng.uniform(1.2, 2.2)
        height_u = rng.uniform(1.0, 1.8)
        center_y = ground_units + height_u * 0.35
        cxu, czu = x * 16 / MODEL_SCALE, z * 16 / MODEL_SCALE
        element = {
            "from": [round(cxu - width / 2, 2), round(center_y - height_u / 2, 2), round(czu - width / 2, 2)],
            "to": [round(cxu + width / 2, 2), round(center_y + height_u / 2, 2), round(czu + width / 2, 2)],
            "faces": _faces("dirt", "dirt"),
        }
        element["rotation"] = {
            "origin": [round(cxu, 2), round(center_y, 2), round(czu, 2)],
            "axis": rng.choice(["x", "y", "z"]),
            "angle": round(rng.uniform(-35.0, 35.0), 2),
            "rescale": False,
        }
        elements.append(element)
    return elements


def _jittered_pixels(size: int, base: tuple, spread: int, rng: random.Random) -> Image.Image:
    pixels = []
    for _ in range(size * size):
        pixels.append(tuple(max(0, min(255, c + rng.randint(-spread, spread))) for c in base))
    image = Image.new("RGB", (size, size))
    image.putdata(pixels)
    return image


def make_dirt(rng: random.Random) -> Image.Image:
    image = _jittered_pixels(TEXTURE_SIZE, (132, 94, 56), 13, rng)
    draw = ImageDraw.Draw(image)
    for _ in range(80):
        x, y = rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)
        w = rng.randint(1, 3)
        color = (150, 116, 76) if rng.random() < 0.5 else (105, 72, 40)
        draw.rectangle([x, y, x + w - 1, y + w - 1], fill=color)
    for _ in range(50):
        draw.point((rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)), fill=(80, 55, 32))
    return image


def make_scorch(rng: random.Random) -> Image.Image:
    image = _jittered_pixels(TEXTURE_SIZE, (40, 34, 29), 7, rng)
    draw = ImageDraw.Draw(image)
    for _ in range(12):
        x, y = rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)
        r = rng.randint(2, 5)
        draw.ellipse([x - r, y - r, x + r, y + r], fill=(26, 22, 19))
    for _ in range(140):
        draw.point((rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)), fill=(112, 104, 92))
    for _ in range(12):
        color = (214, 110, 48) if rng.random() < 0.6 else (240, 160, 70)
        draw.point((rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)), fill=color)
    for _ in range(7):
        x, y = rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)
        points = [(x, y)]
        for _seg in range(rng.randint(8, 14)):
            x = max(0, min(TEXTURE_SIZE - 1, x + rng.randint(-3, 3)))
            y = max(0, min(TEXTURE_SIZE - 1, y + rng.randint(-3, 3)))
            points.append((x, y))
        draw.line(points, fill=(16, 13, 11), width=2)
    return image


def make_rim(rng: random.Random) -> Image.Image:
    image = _jittered_pixels(TEXTURE_SIZE, (138, 102, 64), 12, rng)
    draw = ImageDraw.Draw(image)
    greens = [(96, 120, 54), (80, 104, 44), (112, 132, 66)]
    for _ in range(26):
        x, y = rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)
        for _step in range(12):
            w = rng.randint(2, 3)
            draw.rectangle([x, y, x + w - 1, y + w - 1], fill=rng.choice(greens))
            x = max(0, min(TEXTURE_SIZE - 1, x + rng.randint(-2, 2)))
            y = max(0, min(TEXTURE_SIZE - 1, y + rng.randint(-2, 2)))
    for _ in range(40):
        draw.point((rng.randrange(TEXTURE_SIZE), rng.randrange(TEXTURE_SIZE)), fill=(178, 158, 96))
    return image


def make_strata(rng: random.Random) -> Image.Image:
    image = Image.new("RGB", (TEXTURE_SIZE, TEXTURE_SIZE))
    bands = [(146, 108, 66), (124, 88, 52), (102, 72, 42)]
    pixels = []
    for y in range(TEXTURE_SIZE):
        base = bands[0] if y < 20 else bands[1] if y < 42 else bands[2]
        for _x in range(TEXTURE_SIZE):
            pixels.append(tuple(max(0, min(255, c + rng.randint(-9, 9))) for c in base))
    image.putdata(pixels)
    draw = ImageDraw.Draw(image)
    for _ in range(18):
        x = rng.randrange(TEXTURE_SIZE)
        y0 = rng.randrange(0, 40)
        draw.line([(x, y0), (x, y0 + rng.randint(4, 12))], fill=(110, 80, 48), width=1)
    return image


def build_textures() -> dict[str, Image.Image]:
    if Image is None or ImageDraw is None:
        raise RuntimeError("Pillow is required to generate crater textures: python3 -m pip install pillow")
    return {
        "dirt": make_dirt(random.Random(SEED + 10)),
        "scorch": make_scorch(random.Random(SEED + 11)),
        "rim": make_rim(random.Random(SEED + 12)),
        "strata": make_strata(random.Random(SEED + 13)),
    }


def generate(root: Path) -> dict:
    elements = build_elements()
    textures = build_textures()
    model = {
        "ambientocclusion": False,
        "textures": {name: f"universalhammer:item/crater_{name}" for name in textures},
        "elements": elements,
        "display": {
            "fixed": {"scale": [MODEL_SCALE, MODEL_SCALE, MODEL_SCALE]},
            "ground": {"scale": [MODEL_SCALE, MODEL_SCALE, MODEL_SCALE]},
        },
    }
    model_path = root / MODEL_RELATIVE
    item_path = root / ITEM_RELATIVE
    texture_dir = root / TEXTURE_DIR_RELATIVE
    for parent in (model_path.parent, item_path.parent, texture_dir):
        parent.mkdir(parents=True, exist_ok=True)
    model_path.write_text(json.dumps(model, indent=1) + "\n", encoding="utf-8")
    item = {"model": {"type": "minecraft:model", "model": "universalhammer:item/crater"}}
    item_path.write_text(json.dumps(item, indent=2) + "\n", encoding="utf-8")
    for name, image in textures.items():
        image.save(texture_dir / f"crater_{name}.png", optimize=True)
    return {"elements": len(elements), "textures": sorted(textures)}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-root", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args()
    summary = generate(args.output_root)
    print(f"CRATER_GENERATED: {summary['elements']} elements, textures={','.join(summary['textures'])}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
