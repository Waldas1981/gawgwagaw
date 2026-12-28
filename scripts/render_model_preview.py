#!/usr/bin/env python3
"""Render isometric previews of the bundled Minecraft item models.

This is an offline inspection tool (not a runtime dependency). It resolves the
packed model JSON (including parent inheritance for the Overcharged/Admin
variants), applies element rotations, maps each face's UV rectangle onto the
projected quad with the canonical Minecraft face orientation, and draws the
visible faces back-to-front. The result approximates what the game client
shows; hand/display transforms, lighting models, and other clients' rendering
are not reproduced.

Requires Pillow:  python3 -m pip install pillow
"""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "src/main/resources/resource-pack"
MODELS = {
    "Universal Hammer": "universal_hammer",
    "Overcharged": "universal_hammer_overcharged",
    "Admin / OP": "universal_hammer_admin",
    "Storm Hammer": "storm_hammer",
}
LIGHT_DIR = (-0.42, 0.78, 0.46)  # in model space, normalised below
_l = math.sqrt(sum(c * c for c in LIGHT_DIR))
LIGHT_DIR = tuple(c / _l for c in LIGHT_DIR)


# --------------------------------------------------------------------------
# Model loading (parent inheritance, textures, elements)
# --------------------------------------------------------------------------

def load_json(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


def resolve_model(name: str) -> tuple[list[dict], dict[str, Path]]:
    """Return (elements, texture-variable -> PNG path) following parents."""
    path = PACK / "assets/universalhammer/models/item" / f"{name}.json"
    model = load_json(path)
    textures: dict[str, Path] = {}
    elements: list[dict] = []
    parent = model.get("parent", "")
    if parent.startswith("universalhammer:"):
        elements, textures = resolve_model(parent.split(":", 1)[1].rsplit("/", 1)[-1])
    for variable, location in model.get("textures", {}).items():
        if isinstance(location, dict):
            location = location.get("sprite", "")
        if isinstance(location, str) and ":" in location:
            namespace, rel = location.split(":", 1)
            if namespace == "universalhammer":
                textures[variable] = PACK / "assets/universalhammer/textures" / f"{rel}.png"
    if model.get("elements"):
        elements = model["elements"]
    return elements, textures


# --------------------------------------------------------------------------
# Geometry helpers
# --------------------------------------------------------------------------

def rotate_point(point, rotation) -> tuple[float, float, float]:
    origin = rotation.get("origin", [8.0, 8.0, 8.0])
    ox, oy, oz = (float(origin[0]), float(origin[1]), float(origin[2]))
    x, y, z = point[0] - ox, point[1] - oy, point[2] - oz
    if "axis" in rotation and "angle" in rotation:  # legacy single-axis form
        axis = {"x": (1, 0, 0), "y": (0, 1, 0), "z": (0, 0, 1)}[rotation["axis"]]
        a = math.radians(float(rotation["angle"]))
        c, s = math.cos(a), math.sin(a)
        dot = x * axis[0] + y * axis[1] + z * axis[2]
        cross = (y * axis[2] - z * axis[1], z * axis[0] - x * axis[2], x * axis[1] - y * axis[0])
        x, y, z = (x * c + cross[0] * s + axis[0] * dot * (1 - c),
                   y * c + cross[1] * s + axis[1] * dot * (1 - c),
                   z * c + cross[2] * s + axis[2] * dot * (1 - c))
    else:  # multi-axis form: apply X, then Y, then Z (converter convention)
        for angle_deg, axis in ((rotation.get("x", 0.0), "x"),
                                (rotation.get("y", 0.0), "y"),
                                (rotation.get("z", 0.0), "z")):
            a = math.radians(float(angle_deg))
            if a == 0.0:
                continue
            c, s = math.cos(a), math.sin(a)
            if axis == "x":
                y, z = y * c - z * s, y * s + z * c
            elif axis == "y":
                x, z = x * c + z * s, -x * s + z * c
            else:
                x, y = x * c - y * s, x * s + y * c
    return (x + ox, y + oy, z + oz)


def face_corners(name: str, lo, hi) -> list[tuple[float, float, float]]:
    """Corners in (u1,v1),(u2,v1),(u2,v2),(u1,v2) order (canonical MC)."""
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    table = {
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }
    return [tuple(float(c) for c in corner) for corner in table[name]]


def corner_uvs(name: str, lo, hi, uv) -> list[tuple[float, float]]:
    """UV (model units 0..16) per corner, using the converter's orientation."""
    u0, v0, u1, v1 = (float(uv[0]), float(uv[1]), float(uv[2]), float(uv[3]))
    umin, umax = min(u0, u1), max(u0, u1)
    vmin, vmax = min(v0, v1), max(v0, v1)
    result = []
    for corner in face_corners(name, lo, hi):
        xn = 0.0 if hi[0] == lo[0] else (corner[0] - lo[0]) / (hi[0] - lo[0])
        yn = 0.0 if hi[1] == lo[1] else (corner[1] - lo[1]) / (hi[1] - lo[1])
        zn = 0.0 if hi[2] == lo[2] else (corner[2] - lo[2]) / (hi[2] - lo[2])
        if name == "south":
            result.append((umin + xn * (umax - umin), vmax - yn * (vmax - vmin)))
        elif name == "north":
            result.append((umax - xn * (umax - umin), vmax - yn * (vmax - vmin)))
        elif name == "east":
            result.append((umax - zn * (umax - umin), vmax - yn * (vmax - vmin)))
        elif name == "west":
            result.append((umin + zn * (umax - umin), vmax - yn * (vmax - vmin)))
        elif name == "up":
            result.append((umin + xn * (umax - umin), vmin + zn * (vmax - vmin)))
        else:  # down
            result.append((umin + xn * (umax - umin), vmax - zn * (vmax - vmin)))
    return result


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def normalise(v):
    length = math.sqrt(sum(c * c for c in v))
    return tuple(c / length for c in v) if length > 0 else (0.0, 0.0, 0.0)


def view_rotate(p, yaw_cos, yaw_sin, pitch_cos, pitch_sin):
    x, y, z = p
    x1 = yaw_cos * x + yaw_sin * z
    z1 = -yaw_sin * x + yaw_cos * z
    y2 = pitch_cos * y - pitch_sin * z1
    z2 = pitch_sin * y + pitch_cos * z1
    return (x1, y2, z2)


# --------------------------------------------------------------------------
# Affine warp (3-point solve + invert, for PIL's AFFINE transform)
# --------------------------------------------------------------------------

def affine_coeffs(src3, dst3, bbox_min):
    """Coeffs (a,b,c,d,e,f) mapping output-local pixels to source pixels."""
    (x0, y0), (x1, y1), (x2, y2) = src3
    (X0, Y0), (X1, Y1), (X2, Y2) = dst3
    den = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
    if abs(den) < 1e-12:
        return None
    # forward: dst = M * src + t
    m00 = ((X1 - X0) * (y2 - y0) - (X2 - X0) * (y1 - y0)) / den
    m01 = ((x1 - x0) * (X2 - X0) - (x2 - x0) * (X1 - X0)) / den
    m10 = ((Y1 - Y0) * (y2 - y0) - (Y2 - Y0) * (y1 - y0)) / den
    m11 = ((x1 - x0) * (Y2 - Y0) - (x2 - x0) * (Y1 - Y0)) / den
    det = m00 * m11 - m01 * m10
    if abs(det) < 1e-12:
        return None
    inv00, inv01 = m11 / det, -m01 / det
    inv10, inv11 = -m10 / det, m00 / det
    t0 = X0 - (m00 * x0 + m01 * y0)
    t1 = Y0 - (m10 * x0 + m11 * y0)
    # PIL samples output-local (x, y); absolute dst = (x + bbox_min.x, y + bbox_min.y)
    # src = Minv * (dst_abs - t); dst_abs = local + bbox_min
    bx, by = bbox_min
    c = inv00 * (bx - t0) + inv01 * (by - t1)
    f = inv10 * (bx - t0) + inv11 * (by - t1)
    return (inv00, inv01, c, inv10, inv11, f)


def shade_patch(patch: Image.Image, shade: float) -> Image.Image:
    bands = patch.split()
    factor = max(0.0, min(1.25, shade))
    shaded = [bands[0].point(lambda v: int(v * factor)),
              bands[1].point(lambda v: int(v * factor)),
              bands[2].point(lambda v: int(v * factor))]
    if len(bands) > 3:
        shaded.append(bands[3])
    return Image.merge("RGBA" if len(bands) > 3 else "RGB", shaded)


# --------------------------------------------------------------------------
# Tile rendering
# --------------------------------------------------------------------------

def collect_faces(elements, textures, texture_cache):
    faces = []
    warned_rotation = False
    for element in elements:
        lo = [float(v) for v in element["from"]]
        hi = [float(v) for v in element["to"]]
        rotation = element.get("rotation")
        for face_name, face in element.get("faces", {}).items():
            if face_name not in ("north", "south", "east", "west", "up", "down"):
                continue
            if "rotation" in face and not warned_rotation:
                warned_rotation = True
                print("WARNING: face-level UV rotation found; preview ignores it")
            corners = face_corners(face_name, lo, hi)
            if rotation:
                corners = [rotate_point(c, rotation) for c in corners]
            uvs = corner_uvs(face_name, lo, hi, face.get("uv", [0, 0, 16, 16]))
            edge1 = tuple(corners[1][i] - corners[0][i] for i in range(3))
            edge2 = tuple(corners[3][i] - corners[0][i] for i in range(3))
            # Corner order runs across (+u) then down (+v); cross(v, u) gives
            # the outward normal for Minecraft's canonical face orientation.
            normal = normalise(cross(edge2, edge1))
            variable = str(face.get("texture", "#"))
            texture_path = textures.get(variable[1:]) if variable.startswith("#") else None
            faces.append({"corners": corners, "uvs": uvs, "normal": normal,
                          "texture": texture_path, "cache": texture_cache})
    return faces


def get_texture(path, cache):
    if path is None or not path.is_file():
        return Image.new("RGBA", (16, 16), (255, 0, 255, 255))
    key = str(path)
    if key not in cache:
        cache[key] = Image.open(path).convert("RGBA")
    return cache[key]


def render_tile(model_name: str, size: int, supersample: int, yaw_deg: float, pitch_deg: float) -> Image.Image:
    elements, textures = resolve_model(model_name)
    faces = collect_faces(elements, textures, {})
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    yc, ys, pc, ps = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)

    prepared = []
    for face in faces:
        view_pts = [view_rotate(c, yc, ys, pc, ps) for c in face["corners"]]
        view_normal = view_rotate(face["normal"], yc, ys, pc, ps)
        if view_normal[2] <= 0.0:
            continue  # back face
        depth = sum(p[2] for p in view_pts) / 4.0
        shade = 0.42 + 0.58 * max(0.0, sum(n * l for n, l in zip(face["normal"], LIGHT_DIR)))
        prepared.append((depth, view_pts, face, shade))
    prepared.sort(key=lambda item: item[0])  # far first (painter's algorithm)

    big = size * supersample
    projected = [[(p[0], -p[1]) for p in view_pts] for _, view_pts, _, _ in prepared]
    xs = [pt[0] for poly in projected for pt in poly]
    ys2 = [pt[1] for poly in projected for pt in poly]
    minx, maxx = min(xs), max(xs)
    miny, maxy = min(ys2), max(ys2)
    span_x = max(maxx - minx, 1e-6)
    span_y = max(maxy - miny, 1e-6)
    margin = 0.09
    scale = min(big * (1 - 2 * margin) / span_x, big * (1 - 2 * margin) / span_y)
    offx = (big - span_x * scale) / 2 - minx * scale
    offy = (big - span_y * scale) / 2 - miny * scale

    canvas = gradient_background(big)
    for _, view_pts, face, shade in prepared:
        texture = get_texture(face["texture"], face["cache"])
        tw, th = texture.size
        src_px = [(u / 16.0 * tw, v / 16.0 * th) for u, v in face["uvs"]]
        box = (int(math.floor(min(p[0] for p in src_px))), int(math.floor(min(p[1] for p in src_px))),
               int(math.ceil(max(p[0] for p in src_px))), int(math.ceil(max(p[1] for p in src_px))))
        box = (max(0, box[0]), max(0, box[1]), min(tw, box[2]), min(th, box[3]))
        if box[2] <= box[0] or box[3] <= box[1]:
            continue
        patch = shade_patch(texture.crop(box), shade)
        patch_px = [(u - box[0], v - box[1]) for u, v in src_px]
        screen = [(p[0] * scale + offx, -p[1] * scale + offy) for p in view_pts]
        bx = int(math.floor(min(p[0] for p in screen)))
        by = int(math.floor(min(p[1] for p in screen)))
        bw = int(math.ceil(max(p[0] for p in screen))) - bx
        bh = int(math.ceil(max(p[1] for p in screen))) - by
        if bw <= 0 or bh <= 0 or bw * bh < 4:
            continue
        coeffs = affine_coeffs([patch_px[0], patch_px[1], patch_px[3]],
                                 [screen[0], screen[1], screen[3]], (bx, by))
        if coeffs is None:
            continue
        warped = patch.transform((bw, bh), Image.AFFINE, coeffs, resample=Image.NEAREST)
        mask = Image.new("L", (bw, bh), 0)
        ImageDraw.Draw(mask).polygon([(x - bx, y - by) for x, y in screen], fill=255)
        mask = ImageChops.multiply(mask, warped.getchannel("A"))
        canvas.paste(warped, (bx, by), mask)
    return canvas.resize((size, size), Image.LANCZOS)


def gradient_background(size: int) -> Image.Image:
    gray = Image.linear_gradient("L").resize((size, size))
    return ImageOps.colorize(gray, black="#0c0c12", white="#262633", mid="#15151d").convert("RGBA")


def load_font(size: int):
    for candidate in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                      "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        if Path(candidate).is_file():
            return ImageFont.truetype(candidate, size)
    return ImageFont.load_default()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT / "preview-hammer.png")
    parser.add_argument("--tile", type=int, default=760)
    parser.add_argument("--supersample", type=int, default=2)
    parser.add_argument("--yaw", type=float, default=32.0)
    parser.add_argument("--pitch", type=float, default=18.0)
    args = parser.parse_args()

    tiles = []
    for label, model in MODELS.items():
        print(f"rendering {label} ({model}) ...")
        tiles.append((label, render_tile(model, args.tile, args.supersample, args.yaw, args.pitch)))

    label_h = 64
    gap = 28
    sheet_w = args.tile * 2 + gap * 3
    sheet_h = (args.tile + label_h) * 2 + gap * 3
    sheet = Image.new("RGBA", (sheet_w, sheet_h), (10, 10, 14, 255))
    font = load_font(36)
    draw = ImageDraw.Draw(sheet)
    for index, (label, tile) in enumerate(tiles):
        col, row = index % 2, index // 2
        x = gap + col * (args.tile + gap)
        y = gap + row * (args.tile + label_h + gap)
        sheet.alpha_composite(tile, (x, y))
        text_w = draw.textlength(label, font=font)
        draw.text(((x + (args.tile - text_w) / 2 + 1, y + args.tile + 14 + 1)), label, font=font, fill=(0, 0, 0, 255))
        draw.text(((x + (args.tile - text_w) / 2, y + args.tile + 14)), label, font=font, fill=(238, 238, 244, 255))
    sheet.convert("RGB").save(args.output, optimize=True)
    print(f"wrote {args.output} ({sheet_w}x{sheet_h})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
