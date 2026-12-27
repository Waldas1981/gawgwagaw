#!/usr/bin/env python3
"""Convert the supplied box-based hammer GLB to vanilla Java item models.

The converter deliberately rejects non-cuboid geometry instead of silently
voxelizing it. It uses only the Python standard library and preserves the
source UV rectangles (both glTF and Minecraft use a top-left UV origin).
"""

from __future__ import annotations

import argparse
import itertools
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_INPUT = ROOT / "hammer.glb"
DEFAULT_OUTPUT = ROOT / "src" / "main" / "resources" / "resource-pack"
MODEL_RELATIVE = Path("assets/universalhammer/models/item")
TEXTURE_RELATIVE = Path("assets/universalhammer/textures/item")
FACE_BY_NORMAL = {
    (0.0, 0.0, 1.0): "south",
    (0.0, 0.0, -1.0): "north",
    (1.0, 0.0, 0.0): "east",
    (-1.0, 0.0, 0.0): "west",
    (0.0, 1.0, 0.0): "up",
    (0.0, -1.0, 0.0): "down",
}
COMPONENT_FORMATS = {
    5120: ("b", 1),
    5121: ("B", 1),
    5122: ("h", 2),
    5123: ("H", 2),
    5125: ("I", 4),
    5126: ("f", 4),
}
COMPONENT_COUNTS = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4}


def read_glb(path: Path) -> tuple[dict, bytes]:
    data = path.read_bytes()
    if len(data) < 12 or data[:4] != b"glTF":
        raise ValueError(f"{path} is not a GLB file")
    magic, version, declared_length = struct.unpack_from("<4sII", data, 0)
    if magic != b"glTF" or version != 2 or declared_length != len(data):
        raise ValueError("Invalid GLB header or declared length")
    offset = 12
    document = None
    binary = None
    while offset < len(data):
        length, kind = struct.unpack_from("<II", data, offset)
        offset += 8
        chunk = data[offset : offset + length]
        offset += length
        if kind == 0x4E4F534A:
            document = json.loads(chunk.decode("utf-8").rstrip("\x00 "))
        elif kind == 0x004E4942:
            binary = chunk
    if document is None or binary is None:
        raise ValueError("GLB must contain JSON and BIN chunks")
    if document.get("asset", {}).get("version") != "2.0":
        raise ValueError("Only glTF 2.0 is supported")
    return document, binary


def accessor(document: dict, binary: bytes, index: int) -> list:
    item = document["accessors"][index]
    view = document["bufferViews"][item["bufferView"]]
    fmt, component_size = COMPONENT_FORMATS[item["componentType"]]
    count = COMPONENT_COUNTS[item["type"]]
    start = view.get("byteOffset", 0) + item.get("byteOffset", 0)
    stride = view.get("byteStride", component_size * count)
    values = []
    for row in range(item["count"]):
        unpacked = struct.unpack_from("<" + fmt * count, binary, start + row * stride)
        if item.get("normalized") and item["componentType"] != 5126:
            maximum = {5121: 255, 5123: 65535}[item["componentType"]]
            unpacked = tuple(value / maximum for value in unpacked)
        values.append(unpacked[0] if count == 1 else unpacked)
    return values


def point_key(point) -> tuple:
    return tuple(round(float(value), 7) for value in point)


def validate_scene(document: dict) -> None:
    """This converter intentionally accepts only the flat, identity-node GLB layout."""
    if document.get("animations") or document.get("skins"):
        raise ValueError("The static converter does not carry glTF animations or skins")
    scene = document.get("scenes", [{}])[document.get("scene", 0)]
    nodes = document.get("nodes", [])
    for node_index in scene.get("nodes", []):
        node = nodes[node_index]
        if node.get("children") or any(key in node for key in ("matrix", "translation", "rotation", "scale")):
            raise ValueError("Node transforms/hierarchies are not supported; bake them into the mesh first")
    images = document.get("images", [])
    if len(images) != 1 or "bufferView" not in images[0]:
        raise ValueError("Expected exactly one embedded texture in hammer.glb")
    for material in document.get("materials", []):
        texture = material.get("pbrMetallicRoughness", {}).get("baseColorTexture")
        if texture is None:
            raise ValueError("Every material must use the embedded base-color atlas")
        texture_index = texture.get("index")
        texture_source = document.get("textures", [])[texture_index].get("source")
        if texture_source != 0:
            raise ValueError("The converter requires all materials to share the first embedded atlas")


def validate_face_uv(face_name: str, points: list, uvs: list, minimum: list, maximum: list) -> None:
    """Check the canonical Minecraft orientation, not just the UV rectangle."""
    uv_min = [min(point[axis] for point in uvs) for axis in range(2)]
    uv_max = [max(point[axis] for point in uvs) for axis in range(2)]
    dimensions = [maximum[axis] - minimum[axis] for axis in range(3)]
    for point, uv in zip(points, uvs):
        x = (point[0] - minimum[0]) / dimensions[0]
        y = (point[1] - minimum[1]) / dimensions[1]
        z = (point[2] - minimum[2]) / dimensions[2]
        if face_name == "south":
            expected = (uv_min[0] + x * (uv_max[0] - uv_min[0]),
                        uv_max[1] - y * (uv_max[1] - uv_min[1]))
        elif face_name == "north":
            expected = (uv_max[0] - x * (uv_max[0] - uv_min[0]),
                        uv_max[1] - y * (uv_max[1] - uv_min[1]))
        elif face_name == "east":
            expected = (uv_max[0] - z * (uv_max[0] - uv_min[0]),
                        uv_max[1] - y * (uv_max[1] - uv_min[1]))
        elif face_name == "west":
            expected = (uv_min[0] + z * (uv_max[0] - uv_min[0]),
                        uv_max[1] - y * (uv_max[1] - uv_min[1]))
        elif face_name == "up":
            expected = (uv_min[0] + x * (uv_max[0] - uv_min[0]),
                        uv_min[1] + z * (uv_max[1] - uv_min[1]))
        else:  # down
            expected = (uv_min[0] + x * (uv_max[0] - uv_min[0]),
                        uv_max[1] - z * (uv_max[1] - uv_min[1]))
        if any(abs(actual - wanted) > 0.00002 for actual, wanted in zip(uv, expected)):
            raise ValueError(f"{face_name} face has a mirrored or rotated UV mapping")


def collect_boxes(document: dict, binary: bytes) -> list[dict]:
    validate_scene(document)
    boxes = []
    for mesh_index, mesh in enumerate(document.get("meshes", [])):
        for primitive_index, primitive in enumerate(mesh.get("primitives", [])):
            if primitive.get("mode", 4) != 4 or "indices" not in primitive:
                raise ValueError("Only indexed triangle primitives are supported")
            positions = accessor(document, binary, primitive["attributes"]["POSITION"])
            normals = accessor(document, binary, primitive["attributes"]["NORMAL"])
            texture_coordinates = accessor(document, binary, primitive["attributes"]["TEXCOORD_0"])
            indices = [int(value) for value in accessor(document, binary, primitive["indices"])]
            if len(indices) % 36:
                raise ValueError(
                    f"mesh {mesh_index + 1} primitive {primitive_index + 1} is not a sequence of 12-triangle boxes"
                )
            material_index = primitive.get("material", 0)
            for offset in range(0, len(indices), 36):
                group = indices[offset : offset + 36]
                points = [positions[index] for index in group]
                keys = {point_key(point) for point in points}
                if len(keys) != 8:
                    raise ValueError(f"Box group {len(boxes) + 1} does not have eight corners")
                axis_values = [sorted({key[axis] for key in keys}) for axis in range(3)]
                if any(len(values) != 2 for values in axis_values):
                    raise ValueError(f"Box group {len(boxes) + 1} is not axis-aligned")
                expected = set(itertools.product(*axis_values))
                if keys != expected:
                    raise ValueError(f"Box group {len(boxes) + 1} is missing cuboid corners")
                minimum = [min(point[axis] for point in points) for axis in range(3)]
                maximum = [max(point[axis] for point in points) for axis in range(3)]
                if any(value <= 0 for value in (maximum[axis] - minimum[axis] for axis in range(3))):
                    raise ValueError(f"Box group {len(boxes) + 1} has a zero-length dimension")
                faces: dict[str, list[float]] = {}
                face_indices: dict[tuple, list[int]] = {}
                for triangle in range(0, 36, 3):
                    triangle_indices = group[triangle : triangle + 3]
                    normal = tuple(round(float(value), 3) for value in normals[triangle_indices[0]])
                    if normal not in FACE_BY_NORMAL:
                        raise ValueError(f"Box group {len(boxes) + 1} has a non-axis-aligned normal")
                    if any(tuple(round(float(value), 3) for value in normals[index]) != normal
                           for index in triangle_indices):
                        raise ValueError(f"Box group {len(boxes) + 1} has inconsistent vertex normals")
                    first, second, third = [positions[index] for index in triangle_indices]
                    edge_a = [second[axis] - first[axis] for axis in range(3)]
                    edge_b = [third[axis] - first[axis] for axis in range(3)]
                    cross = (edge_a[1] * edge_b[2] - edge_a[2] * edge_b[1],
                             edge_a[2] * edge_b[0] - edge_a[0] * edge_b[2],
                             edge_a[0] * edge_b[1] - edge_a[1] * edge_b[0])
                    if sum(cross[axis] * normal[axis] for axis in range(3)) <= 0:
                        raise ValueError(f"Box group {len(boxes) + 1} has inconsistent triangle winding")
                    face_indices.setdefault(normal, []).extend(triangle_indices)
                if set(face_indices) != set(FACE_BY_NORMAL) or any(len(ids) != 6 for ids in face_indices.values()):
                    raise ValueError(f"Box group {len(boxes) + 1} does not have six two-triangle faces")
                for normal, face_ids in face_indices.items():
                    face_points = [positions[index] for index in face_ids]
                    uv_points = [texture_coordinates[index] for index in face_ids]
                    uv_min = [min(point[axis] for point in uv_points) for axis in range(2)]
                    uv_max = [max(point[axis] for point in uv_points) for axis in range(2)]
                    uv_keys = {point_key(point) for point in uv_points}
                    expected_uv = set(itertools.product(*[[round(uv_min[0], 7), round(uv_max[0], 7)],
                                                          [round(uv_min[1], 7), round(uv_max[1], 7)]]))
                    if uv_keys != expected_uv:
                        raise ValueError(f"Box group {len(boxes) + 1} has a non-rectangular face UV mapping")
                    face_name = FACE_BY_NORMAL[normal]
                    validate_face_uv(face_name, face_points, uv_points, minimum, maximum)
                    faces[face_name] = [value * 16.0 for value in (*uv_min, *uv_max)]
                boxes.append({
                    "minimum": minimum,
                    "maximum": maximum,
                    "material": material_index,
                    "faces": faces,
                    "source_mesh": mesh_index + 1,
                    "source_primitive": primitive_index + 1,
                    "source_box": offset // 36 + 1,
                })
    if not boxes:
        raise ValueError("The GLB contains no mesh boxes")
    return boxes


def clean_number(value: float) -> float:
    value = round(float(value), 6)
    return 0.0 if abs(value) < 0.0000005 else value


ADMIN_DISPLAY_SCALE = 1.5


def scaled_display(display: dict, factor: float) -> dict:
    """Scale only display transforms; geometry and textures stay unchanged."""
    result = {}
    for name, transform in display.items():
        copied = dict(transform)
        if "scale" in copied:
            copied["scale"] = [clean_number(float(value) * factor) for value in copied["scale"]]
        result[name] = copied
    return result


def make_models(boxes: list[dict], document: dict) -> tuple[dict, dict, dict]:
    minimum = [min(box["minimum"][axis] for box in boxes) for axis in range(3)]
    maximum = [max(box["maximum"][axis] for box in boxes) for axis in range(3)]
    height = maximum[1] - minimum[1]
    if height <= 0:
        raise ValueError("Cannot normalize a model with zero height")
    scale = 16.0 / height
    center_x = (minimum[0] + maximum[0]) / 2.0
    center_z = (minimum[2] + maximum[2]) / 2.0

    def transform(point) -> list[float]:
        return [
            8.0 + (point[0] - center_x) * scale,
            (point[1] - minimum[1]) * scale,
            8.0 + (point[2] - center_z) * scale,
        ]

    elements = []
    material_count = len(document.get("materials", []))
    for box in boxes:
        lower = transform(box["minimum"])
        upper = transform(box["maximum"])
        from_values = [clean_number(min(lower[axis], upper[axis])) for axis in range(3)]
        to_values = [clean_number(max(lower[axis], upper[axis])) for axis in range(3)]
        if any(not (-16.0 <= value <= 32.0) for value in from_values + to_values):
            raise ValueError("Converted model exceeds Minecraft's supported model bounds")
        faces = {}
        for face_name, uv in box["faces"].items():
            faces[face_name] = {
                "uv": [clean_number(value) for value in uv],
                "texture": f"#material_{box['material'] + 1}",
            }
        elements.append({"from": from_values, "to": to_values, "faces": faces})

    texture_name = "universalhammer:item/universal_hammer"
    textures = {"particle": texture_name}
    textures.update({f"material_{index + 1}": texture_name for index in range(material_count)})
    # The geometry is one block tall after normalization.  These display
    # transforms keep held/GUI items readable without shrinking them to slivers.
    display = {
        "gui": {"rotation": [30, 225, 0], "scale": [1.0, 1.0, 1.0]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.75, 0.75, 0.75]},
        "firstperson_lefthand": {"rotation": [0, -45, 0], "scale": [0.75, 0.75, 0.75]},
        "thirdperson_righthand": {"rotation": [0, 45, 0], "scale": [0.65, 0.65, 0.65]},
        "thirdperson_lefthand": {"rotation": [0, -45, 0], "scale": [0.65, 0.65, 0.65]},
        "ground": {"scale": [0.75, 0.75, 0.75]},
        "fixed": {"scale": [0.8, 0.8, 0.8]},
    }
    normal = {
        # item/generated is for flat layer textures and can ignore elements.
        # block/block is the documented parent for cuboid models used as items.
        "parent": "minecraft:block/block",
        "gui_light": "side",
        "textures": textures,
        "elements": elements,
        "display": display,
    }
    overcharged_textures = {"particle": "universalhammer:item/universal_hammer_overcharged"}
    overcharged_textures.update({
        f"material_{index + 1}": "universalhammer:item/universal_hammer_overcharged"
        for index in range(material_count)
    })
    overcharged = {
        "parent": "universalhammer:item/universal_hammer",
        "textures": overcharged_textures,
    }
    report = {
        "source_boxes": len(boxes),
        "source_triangles": len(boxes) * 12,
        "source_bounds": {"min": minimum, "max": maximum},
        "uniform_scale_to_16_units": scale,
        "materials": material_count,
        "animations": len(document.get("animations", [])),
        "skins": len(document.get("skins", [])),
    }
    return normal, overcharged, report


def make_admin_model(normal: dict) -> dict:
    """Create the larger OP/insane appearance with the same geometry."""
    texture_name = "universalhammer:item/universal_hammer_admin"
    textures = {"particle": texture_name}
    textures.update({
        key: texture_name
        for key in normal.get("textures", {})
        if key.startswith("material_")
    })
    return {
        "parent": "universalhammer:item/universal_hammer",
        "textures": textures,
        "display": scaled_display(normal.get("display", {}), ADMIN_DISPLAY_SCALE),
    }


def paeth(left: int, up: int, upper_left: int) -> int:
    estimate = left + up - upper_left
    left_distance = abs(estimate - left)
    up_distance = abs(estimate - up)
    diagonal_distance = abs(estimate - upper_left)
    if left_distance <= up_distance and left_distance <= diagonal_distance:
        return left
    if up_distance <= diagonal_distance:
        return up
    return upper_left


def decode_png(data: bytes) -> tuple[int, int, int, list[bytearray]]:
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("Embedded texture is not a PNG")
    offset = 8
    compressed = bytearray()
    header = None
    while offset < len(data):
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4 : offset + 8]
        payload = data[offset + 8 : offset + 8 + length]
        offset += 12 + length
        if kind == b"IHDR":
            header = struct.unpack(">IIBBBBB", payload)
        elif kind == b"IDAT":
            compressed.extend(payload)
        elif kind == b"IEND":
            break
    if header is None:
        raise ValueError("PNG has no IHDR")
    width, height, depth, color_type, _, _, interlace = header
    if depth != 8 or color_type not in (2, 6) or interlace != 0:
        raise ValueError("Converter currently supports non-interlaced 8-bit RGB/RGBA PNG textures")
    channels = 3 if color_type == 2 else 4
    raw = zlib.decompress(bytes(compressed))
    stride = width * channels
    rows = []
    previous = bytearray(stride)
    cursor = 0
    for _ in range(height):
        filter_type = raw[cursor]
        cursor += 1
        scanline = raw[cursor : cursor + stride]
        cursor += stride
        reconstructed = bytearray(stride)
        for index, value in enumerate(scanline):
            left = reconstructed[index - channels] if index >= channels else 0
            up = previous[index]
            upper_left = previous[index - channels] if index >= channels else 0
            if filter_type == 0:
                predictor = 0
            elif filter_type == 1:
                predictor = left
            elif filter_type == 2:
                predictor = up
            elif filter_type == 3:
                predictor = (left + up) // 2
            elif filter_type == 4:
                predictor = paeth(left, up, upper_left)
            else:
                raise ValueError(f"Unsupported PNG filter {filter_type}")
            reconstructed[index] = (value + predictor) & 255
        rows.append(reconstructed)
        previous = reconstructed
    return width, height, channels, rows


def png_chunk(kind: bytes, payload: bytes) -> bytes:
    return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload) & 0xFFFFFFFF)


def encode_png(width: int, height: int, rows: list[bytearray]) -> bytes:
    raw = b"".join(b"\x00" + bytes(row) for row in rows)
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header) + png_chunk(b"IDAT", zlib.compress(raw, 9)) + png_chunk(b"IEND", b"")


def tint_png(data: bytes) -> bytes:
    width, height, channels, rows = decode_png(data)
    output_rows = []
    for row in rows:
        output = bytearray()
        for index in range(0, len(row), channels):
            red, green, blue = row[index : index + 3]
            alpha = row[index + 3] if channels == 4 else 255
            if alpha == 0:
                output.extend((0, 0, 0, 0))
            else:
                # A deterministic violet/blue Overcharge grade; alpha is preserved.
                output.extend((
                    min(255, round(red * 0.82 + 38)),
                    min(255, round(green * 0.72 + 18)),
                    min(255, round(blue * 0.95 + 58)),
                    alpha,
                ))
        output_rows.append(output)
    return encode_png(width, height, output_rows)


def admin_tint_png(data: bytes) -> bytes:
    """Grade the atlas into a dark crimson/violet OP palette with gold highlights."""
    width, height, channels, rows = decode_png(data)
    output_rows = []
    for row in rows:
        output = bytearray()
        for index in range(0, len(row), channels):
            red, green, blue = row[index : index + 3]
            alpha = row[index + 3] if channels == 4 else 255
            if alpha == 0:
                output.extend((0, 0, 0, 0))
                continue
            luminance = (red * 0.2126 + green * 0.7152 + blue * 0.0722) / 255.0
            if luminance >= 0.72:
                graded = (255, min(255, 180 + round(luminance * 50)), 55)
            elif luminance >= 0.40:
                graded = (
                    min(255, 155 + round(red * 0.25)),
                    min(255, 25 + round(green * 0.15)),
                    min(255, 100 + round(blue * 0.30)),
                )
            else:
                graded = (
                    min(255, 35 + round(red * 0.25)),
                    min(255, 8 + round(green * 0.10)),
                    min(255, 48 + round(blue * 0.35)),
                )
            output.extend((*graded, alpha))
        output_rows.append(output)
    return encode_png(width, height, output_rows)


def embedded_texture(document: dict, binary: bytes) -> bytes:
    images = document.get("images", [])
    if len(images) != 1 or "bufferView" not in images[0]:
        raise ValueError("Expected exactly one embedded texture in hammer.glb")
    view = document["bufferViews"][images[0]["bufferView"]]
    start = view.get("byteOffset", 0)
    return binary[start : start + view["byteLength"]]


def write_json(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", type=Path, default=DEFAULT_INPUT)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args()
    document, binary = read_glb(args.input)
    boxes = collect_boxes(document, binary)
    normal, overcharged, report = make_models(boxes, document)
    admin = make_admin_model(normal)
    texture = embedded_texture(document, binary)
    # Validate the source before writing any output.
    decode_png(texture)
    normal_path = args.output / MODEL_RELATIVE / "universal_hammer.json"
    overcharged_path = args.output / MODEL_RELATIVE / "universal_hammer_overcharged.json"
    admin_path = args.output / MODEL_RELATIVE / "universal_hammer_admin.json"
    texture_path = args.output / TEXTURE_RELATIVE / "universal_hammer.png"
    overcharged_texture_path = args.output / TEXTURE_RELATIVE / "universal_hammer_overcharged.png"
    admin_texture_path = args.output / TEXTURE_RELATIVE / "universal_hammer_admin.png"
    write_json(normal_path, normal)
    write_json(overcharged_path, overcharged)
    write_json(admin_path, admin)
    texture_path.parent.mkdir(parents=True, exist_ok=True)
    texture_path.write_bytes(texture)
    overcharged_texture_path.write_bytes(tint_png(texture))
    admin_texture_path.write_bytes(admin_tint_png(texture))
    print(json.dumps(report, indent=2))
    print(f"Wrote {normal_path}")
    print(f"Wrote {overcharged_path}")
    print(f"Wrote {admin_path}")
    print(f"Wrote {texture_path}, {overcharged_texture_path}, and {admin_texture_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
