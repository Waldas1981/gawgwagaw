#!/usr/bin/env python3
"""Generate the /hammer summon crater as a bounded Minecraft item model.

The crater is procedural: a voxel heightfield of quarter-block columns
shaped by simple-impact-crater morphology (parabolic bowl with a
breccia-flattened floor, sharp-crested rim with a gentler outer wall,
hummocky ejecta apron with radial streaks, secondary mini-craters, and
scattered rocks). Column tops share one continuously painted texture
(radial scorch gradient, cracks, ejecta streaks, grassy mottling) so
surface detail flows across columns instead of repeating per tile;
sides use dirt/strata/scorch tiles by slope and zone. No external
assets or code are used; the profile follows the well-known ratios for
simple craters (rim-to-floor depth about a fifth of the rim diameter,
rim height a few percent of diameter, ejecta blanket fading outward).

Outputs land in the resource pack next to the hammer models:
  assets/universalhammer/models/item/crater.json
  assets/universalhammer/items/crater.json
  assets/universalhammer/textures/item/crater_*.png

Elements are authored at quarter scale (within Minecraft's -16..32
element bounds) and scaled x4 by the model's fixed display transform,
so in-world the crater spans 7 blocks. The surface plane is y=0: the
bowl floor sits about 2.35 blocks below it and the rim crests about
+0.5 above, so the display sits proud on the apron and sunk in the dug
crater with no coplanar flicker.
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
CELL = 0.25                # column size in blocks
CELLS = 28                 # 28x28 columns -> 7x7 block extent
EXTENT = 3.5               # half-extent in blocks (texture maps this square)
DROP_RADIUS = 3.6          # columns beyond this are skipped (round footprint)
R_RIM = 3.0                # rim crest radius in blocks
DEPTH = 2.9                # parabolic bowl depth before breccia fill
BRECCIA_FILL = 0.55        # floor raised by this much (breccia lens)
RIM_HEIGHT = 0.5
RIM_SIGMA_IN = 0.22        # sharp inner crest
RIM_SIGMA_OUT = 0.45       # gentler outer wall
MODEL_SCALE = 4.0          # authored quarter scale; display.fixed multiplies by this
COLUMN_UNITS = 4           # authored column height (1 block at MODEL_SCALE)
TOP_TEXTURE_SIZE = 512
TILE_TEXTURE_SIZE = 64


def hash01(ix: int, iz: int, salt: int = 0) -> float:
    """Deterministic per-lattice hash in [0, 1] (stable across runs/platforms)."""
    n = (ix * 374761393 + iz * 668265263 + salt * 974634211) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFFFFFF) / 4294967295.0


def smooth_noise(x: float, z: float, scale: float, salt: int) -> float:
    """Bilinear value noise in [-1, 1], smooth across neighbouring columns."""
    gx, gz = x * scale, z * scale
    ix, iz = math.floor(gx), math.floor(gz)
    fx, fz = gx - ix, gz - iz
    fx = fx * fx * (3.0 - 2.0 * fx)
    fz = fz * fz * (3.0 - 2.0 * fz)
    top = hash01(ix, iz, salt) * (1.0 - fx) + hash01(ix + 1, iz, salt) * fx
    bottom = hash01(ix, iz + 1, salt) * (1.0 - fx) + hash01(ix + 1, iz + 1, salt) * fx
    return (top * (1.0 - fz) + bottom * fz) * 2.0 - 1.0


def _seeded_mini_craters() -> list[tuple[float, float, float, float]]:
    rng = random.Random(SEED + 31)
    craters = []
    for _ in range(6):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(1.2, 3.3)
        craters.append((
            math.cos(angle) * radius,
            math.sin(angle) * radius,
            rng.uniform(0.18, 0.4),
            rng.uniform(0.08, 0.22),
        ))
    return craters


MINI_CRATERS = _seeded_mini_craters()


def profile_height(cx: float, cz: float) -> float:
    """Crater surface height in blocks at point (cx, cz)."""
    r = math.hypot(cx, cz)
    theta = math.atan2(cz, cx)
    if r < R_RIM:
        bowl = -DEPTH * (1.0 - (r / R_RIM) ** 2)
        floor = -(DEPTH - BRECCIA_FILL) + smooth_noise(cx, cz, 2.0, 7) * 0.06
        t = min(1.0, max(0.0, (r - 0.6) / 0.8))
        t = t * t * (3.0 - 2.0 * t)
        base = floor * (1.0 - t) + bowl * t
    else:
        base = 0.0
    sigma = RIM_SIGMA_IN if r < R_RIM else RIM_SIGMA_OUT
    rim = RIM_HEIGHT * math.exp(-((r - R_RIM) ** 2) / (2.0 * sigma ** 2))
    apron = 0.0
    streak = 0.0
    if r > R_RIM:
        beyond = r - R_RIM
        apron = 0.12 * math.exp(-beyond * 1.5) * (0.7 + 0.6 * (smooth_noise(cx, cz, 1.6, 3) * 0.5 + 0.5))
        streak = 0.15 * math.exp(-beyond * 1.9) * (max(0.0, math.sin(theta * 9.0 + 1.3)) ** 3)
    height = base + rim + apron + streak
    height += smooth_noise(cx, cz, 1.3, 21) * (0.09 if r > R_RIM else 0.015)
    height += smooth_noise(cx, cz, 3.1, 22) * 0.012
    for mx, mz, mr, mdepth in MINI_CRATERS:
        d = math.hypot(cx - mx, cz - mz)
        if d < mr:
            height -= mdepth * (0.5 + 0.5 * math.cos(math.pi * d / mr))
    if r > R_RIM:
        height = max(height, -0.1)
    return height


def _top_uv(cx: float, cz: float) -> list[float]:
    """Sub-rectangle of the shared top texture for this column's footprint."""
    half_cell = CELL / 2
    u0 = (cx - half_cell + EXTENT) / (2.0 * EXTENT) * 16.0
    u1 = (cx + half_cell + EXTENT) / (2.0 * EXTENT) * 16.0
    v0 = (cz - half_cell + EXTENT) / (2.0 * EXTENT) * 16.0
    v1 = (cz + half_cell + EXTENT) / (2.0 * EXTENT) * 16.0
    return [round(u0, 3), round(v0, 3), round(u1, 3), round(v1, 3)]


def _side_uv(start_block: float) -> list[float]:
    """One-block tile window for a side face, continuous across columns.

    Quarter-block starts land on exact tile quarters, so windows stay
    within [0, 16] and tile boundaries align every block."""
    frac = (start_block + EXTENT) % 1.0
    u0 = round(frac * 16.0, 3)
    return [round(u0, 3), 0, round(u0 + CELL * 16.0, 3), 16]


def build_elements() -> list[dict]:
    half = CELLS // 2
    heights: dict[tuple[int, int], float] = {}
    for j in range(CELLS):
        for i in range(CELLS):
            cx = (i - half + 0.5) * CELL
            cz = (j - half + 0.5) * CELL
            heights[(i, j)] = profile_height(cx, cz)

    def side_texture(i: int, j: int, height: float) -> str:
        steep = 0.0
        for di, dj in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            neighbour = heights.get((i + di, j + dj))
            if neighbour is not None:
                steep = max(steep, abs(neighbour - height))
        if height < -1.2:
            return "scorch"
        if steep > 0.3 or height < -0.4:
            return "strata"
        return "dirt"

    elements: list[dict] = []
    for j in range(CELLS):
        for i in range(CELLS):
            cx = (i - half + 0.5) * CELL
            cz = (j - half + 0.5) * CELL
            if math.hypot(cx, cz) > DROP_RADIUS:
                continue
            height = heights[(i, j)]
            top_units = round(height * 16 / MODEL_SCALE, 2)
            x0 = round((cx - CELL / 2) * 16 / MODEL_SCALE, 2)
            x1 = round((cx + CELL / 2) * 16 / MODEL_SCALE, 2)
            z0 = round((cz - CELL / 2) * 16 / MODEL_SCALE, 2)
            z1 = round((cz + CELL / 2) * 16 / MODEL_SCALE, 2)
            side = side_texture(i, j, height)
            uv_x = _side_uv(cx - CELL / 2)
            uv_z = _side_uv(cz - CELL / 2)
            elements.append({
                "from": [x0, round(top_units - COLUMN_UNITS, 2), z0],
                "to": [x1, top_units, z1],
                "faces": {
                    "up": {"uv": _top_uv(cx, cz), "texture": "#top"},
                    "north": {"uv": uv_x, "texture": f"#{side}"},
                    "south": {"uv": uv_x, "texture": f"#{side}"},
                    "east": {"uv": uv_z, "texture": f"#{side}"},
                    "west": {"uv": uv_z, "texture": f"#{side}"},
                },
            })
    # Scattered ejecta rocks: a few in the bowl, most on the apron/rim.
    rng = random.Random(SEED + 1)
    for k in range(18):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(1.8, 2.6) if k < 2 else rng.uniform(2.7, 3.5)
        x, z = math.cos(angle) * radius, math.sin(angle) * radius
        ground_units = profile_height(x, z) * 16 / MODEL_SCALE
        width = rng.uniform(0.9, 1.9)
        height_u = rng.uniform(0.8, 1.9)
        center_y = ground_units + height_u * 0.3
        cxu, czu = x * 16 / MODEL_SCALE, z * 16 / MODEL_SCALE
        side = "strata" if k % 3 == 0 else "dirt"
        element = {
            "from": [round(cxu - width / 2, 2), round(center_y - height_u / 2, 2), round(czu - width / 2, 2)],
            "to": [round(cxu + width / 2, 2), round(center_y + height_u / 2, 2), round(czu + width / 2, 2)],
            "faces": {
                "up": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
                "north": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
                "south": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
                "east": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
                "west": {"uv": [0, 0, 16, 16], "texture": f"#{side}"},
            },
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


def make_top_texture(rng: random.Random) -> Image.Image:
    """One continuously painted surface: scorched centre, cracked bowl, dusty rim."""
    size = TOP_TEXTURE_SIZE
    centre = size / 2.0
    px_per_block = size / (2.0 * EXTENT)
    image = _jittered_pixels(size, (134, 96, 58), 10, rng)
    draw = ImageDraw.Draw(image)

    def to_px(x: float, z: float) -> tuple[float, float]:
        return centre + x * px_per_block, centre + z * px_per_block

    # Broad soil variation.
    for _ in range(700):
        x = rng.uniform(-EXTENT, EXTENT)
        z = rng.uniform(-EXTENT, EXTENT)
        r = rng.uniform(3, 10)
        color = rng.choice([(142, 104, 64), (124, 86, 50), (150, 116, 72)])
        px, pz = to_px(x, z)
        draw.ellipse([px - r, pz - r, px + r, pz + r], fill=color)
    # Grassy mottling on the outer annulus.
    greens = [(96, 120, 54), (80, 104, 44), (112, 132, 66)]
    for _ in range(200):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(2.95, 3.55)
        px, pz = to_px(math.cos(angle) * radius, math.sin(angle) * radius)
        r = rng.uniform(3, 7)
        draw.ellipse([px - r, pz - r, px + r, pz + r], fill=rng.choice(greens))
    # Pale ejecta streaks running outward from the rim.
    for _ in range(46):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        r0 = rng.uniform(2.75, 3.05)
        r1 = r0 + rng.uniform(0.3, 0.8)
        bend = rng.uniform(-0.06, 0.06)
        p0 = to_px(math.cos(angle) * r0, math.sin(angle) * r0)
        p1 = to_px(math.cos(angle + bend) * r1, math.sin(angle + bend) * r1)
        draw.line([p0, p1], fill=(172, 138, 96), width=rng.randint(2, 4))
    # Scorch gradient pooled in the bowl (per-pixel radial blend).
    pixels = list(image.get_flattened_data() if hasattr(image, "get_flattened_data") else image.getdata())
    scorched = (30, 24, 20)
    for y in range(size):
        zb = (y - centre) / px_per_block
        row = y * size
        for x in range(size):
            xb = (x - centre) / px_per_block
            r = math.hypot(xb, zb)
            t = min(1.0, max(0.0, (2.6 - r) / 1.1))
            t = t * t * (3.0 - 2.0 * t)
            if t <= 0.0:
                continue
            old = pixels[row + x]
            pixels[row + x] = tuple(round(old[i] * (1.0 - t * 0.85) + scorched[i] * t * 0.85) for i in range(3))
    image.putdata(pixels)
    draw = ImageDraw.Draw(image)
    # Radial cracks from the centre into the bowl walls.
    for c in range(16):
        angle = c / 16.0 * 2.0 * math.pi + rng.uniform(-0.12, 0.12)
        end_radius = rng.uniform(1.9, 2.7)
        points = []
        radius = 0.25
        while radius < end_radius:
            points.append(to_px(math.cos(angle) * radius, math.sin(angle) * radius))
            angle += rng.uniform(-0.07, 0.07)
            radius += rng.uniform(0.1, 0.2)
        draw.line(points, fill=(22, 17, 13), width=2)
        draw.line(points, fill=(10, 8, 6), width=1)
    # Ash and ember specks in the scorched zone, stones across the apron.
    for _ in range(900):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(0.0, 2.2)
        px, pz = to_px(math.cos(angle) * radius, math.sin(angle) * radius)
        draw.point((px, pz), fill=(112, 104, 92))
    for _ in range(110):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(0.0, 1.5)
        px, pz = to_px(math.cos(angle) * radius, math.sin(angle) * radius)
        draw.point((px, pz), fill=rng.choice([(214, 110, 48), (240, 160, 70)]))
    for _ in range(110):
        angle = rng.uniform(0.0, 2.0 * math.pi)
        radius = rng.uniform(0.5, 3.5)
        px, pz = to_px(math.cos(angle) * radius, math.sin(angle) * radius)
        r = rng.uniform(1, 3)
        draw.ellipse([px - r, pz - r, px + r, pz + r], fill=rng.choice([(150, 140, 126), (110, 96, 78)]))
    return image


def make_dirt(rng: random.Random) -> Image.Image:
    image = _jittered_pixels(TILE_TEXTURE_SIZE, (132, 94, 56), 13, rng)
    draw = ImageDraw.Draw(image)
    for _ in range(80):
        x, y = rng.randrange(TILE_TEXTURE_SIZE), rng.randrange(TILE_TEXTURE_SIZE)
        w = rng.randint(1, 3)
        color = (150, 116, 76) if rng.random() < 0.5 else (105, 72, 40)
        draw.rectangle([x, y, x + w - 1, y + w - 1], fill=color)
    for _ in range(50):
        draw.point((rng.randrange(TILE_TEXTURE_SIZE), rng.randrange(TILE_TEXTURE_SIZE)), fill=(80, 55, 32))
    return image


def make_scorch(rng: random.Random) -> Image.Image:
    image = _jittered_pixels(TILE_TEXTURE_SIZE, (40, 34, 29), 7, rng)
    draw = ImageDraw.Draw(image)
    for _ in range(12):
        x, y = rng.randrange(TILE_TEXTURE_SIZE), rng.randrange(TILE_TEXTURE_SIZE)
        r = rng.randint(2, 5)
        draw.ellipse([x - r, y - r, x + r, y + r], fill=(26, 22, 19))
    for _ in range(140):
        draw.point((rng.randrange(TILE_TEXTURE_SIZE), rng.randrange(TILE_TEXTURE_SIZE)), fill=(112, 104, 92))
    for _ in range(12):
        color = (214, 110, 48) if rng.random() < 0.6 else (240, 160, 70)
        draw.point((rng.randrange(TILE_TEXTURE_SIZE), rng.randrange(TILE_TEXTURE_SIZE)), fill=color)
    return image


def make_strata(rng: random.Random) -> Image.Image:
    size = TILE_TEXTURE_SIZE
    image = Image.new("RGB", (size, size))
    bands = [(146, 108, 66), (124, 88, 52), (102, 72, 42)]
    pixels = []
    for y in range(size):
        base = bands[0] if y < 20 else bands[1] if y < 42 else bands[2]
        for _x in range(size):
            pixels.append(tuple(max(0, min(255, c + rng.randint(-9, 9))) for c in base))
    image.putdata(pixels)
    draw = ImageDraw.Draw(image)
    for _ in range(18):
        x = rng.randrange(size)
        y0 = rng.randrange(0, 40)
        draw.line([(x, y0), (x, y0 + rng.randint(4, 12))], fill=(110, 80, 48), width=1)
    return image


def build_textures() -> dict[str, Image.Image]:
    if Image is None or ImageDraw is None:
        raise RuntimeError("Pillow is required to generate crater textures: python3 -m pip install pillow")
    return {
        "top": make_top_texture(random.Random(SEED + 10)),
        "dirt": make_dirt(random.Random(SEED + 11)),
        "scorch": make_scorch(random.Random(SEED + 12)),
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
