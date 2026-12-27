#!/usr/bin/env python3
"""Prepare the static GLB assets used by the Universal Hammer Fabric client mod.

The Minecraft client does not have a glTF renderer.  This build step therefore
converts the supplied GLB into a small, deterministic triangle mesh and extracts
its PNG textures.  The resulting files are ordinary mod resources; no runtime
GLTF library, network download, or server-supplied asset is needed.

Supported input is glTF 2.0 with triangle primitives, indexed or sequential
vertices, node TRS/matrix transforms, and PNG base-color textures.  Animated and
skinned assets are rejected explicitly.  The converter uses only the Python
standard library plus the existing hammer conversion helpers.
"""

from __future__ import annotations

import argparse
import base64
import hashlib
import json
import math
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))

from convert_hammer_glb import (  # noqa: E402
    admin_tint_png,
    encode_png,
    read_glb,
    tint_png,
)

COMPONENT_FORMATS = {
    5120: ("b", 1),
    5121: ("B", 1),
    5122: ("h", 2),
    5123: ("H", 2),
    5125: ("I", 4),
    5126: ("f", 4),
}
COMPONENT_COUNTS = {
    "SCALAR": 1,
    "VEC2": 2,
    "VEC3": 3,
    "VEC4": 4,
    "MAT2": 4,
    "MAT3": 9,
    "MAT4": 16,
}


def accessor(document: dict, binary: bytes, index: int) -> list:
    """Read a non-sparse glTF accessor, including interleaved buffer views."""
    item = document["accessors"][index]
    if "bufferView" not in item:
        raise ValueError(f"Accessor {index} has no bufferView (sparse accessors are unsupported)")
    if item.get("sparse"):
        raise ValueError(f"Accessor {index} uses sparse storage, which is unsupported")
    view = document["bufferViews"][item["bufferView"]]
    if view.get("buffer", 0) != 0:
        raise ValueError("Only the GLB binary buffer is supported")
    fmt, component_size = COMPONENT_FORMATS[item["componentType"]]
    count = COMPONENT_COUNTS[item["type"]]
    start = view.get("byteOffset", 0) + item.get("byteOffset", 0)
    stride = view.get("byteStride", component_size * count)
    if stride < component_size * count:
        raise ValueError(f"Accessor {index} has an invalid byteStride")
    values = []
    for row in range(item["count"]):
        unpacked = struct.unpack_from("<" + fmt * count, binary, start + row * stride)
        if item.get("normalized") and item["componentType"] != 5126:
            if item["componentType"] == 5121:
                maximum = 255.0
            elif item["componentType"] == 5123:
                maximum = 65535.0
            elif item["componentType"] == 5120:
                maximum = 127.0
            else:
                maximum = 32767.0
            unpacked = tuple(max(-1.0, value / maximum) for value in unpacked)
        values.append(unpacked[0] if count == 1 else tuple(unpacked))
    return values


def identity() -> list[float]:
    return [1.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, 1.0, 0.0,
            0.0, 0.0, 0.0, 1.0]


def multiply(left: list[float], right: list[float]) -> list[float]:
    """Multiply two row-major 4x4 matrices."""
    result = [0.0] * 16
    for row in range(4):
        for column in range(4):
            result[row * 4 + column] = sum(
                left[row * 4 + k] * right[k * 4 + column] for k in range(4)
            )
    return result


def translation_matrix(values: list[float]) -> list[float]:
    result = identity()
    result[3], result[7], result[11] = values
    return result


def scale_matrix(values: list[float]) -> list[float]:
    result = identity()
    result[0], result[5], result[10] = values
    return result


def rotation_matrix(quaternion: list[float]) -> list[float]:
    x, y, z, w = quaternion
    length = math.sqrt(x * x + y * y + z * z + w * w)
    if length == 0.0:
        raise ValueError("A glTF node has a zero-length rotation quaternion")
    x, y, z, w = x / length, y / length, z / length, w / length
    return [
        1.0 - 2.0 * (y * y + z * z), 2.0 * (x * y - z * w), 2.0 * (x * z + y * w), 0.0,
        2.0 * (x * y + z * w), 1.0 - 2.0 * (x * x + z * z), 2.0 * (y * z - x * w), 0.0,
        2.0 * (x * z - y * w), 2.0 * (y * z + x * w), 1.0 - 2.0 * (x * x + y * y), 0.0,
        0.0, 0.0, 0.0, 1.0,
    ]


def node_matrix(node: dict) -> list[float]:
    if "matrix" in node:
        values = [float(value) for value in node["matrix"]]
        if len(values) != 16:
            raise ValueError("A glTF node matrix must contain 16 values")
        # glTF matrices are column-major; internal matrices are row-major.
        return [values[column * 4 + row] for row in range(4) for column in range(4)]
    result = identity()
    if "translation" in node:
        result = multiply(result, translation_matrix([float(v) for v in node["translation"]]))
    if "rotation" in node:
        result = multiply(result, rotation_matrix([float(v) for v in node["rotation"]]))
    if "scale" in node:
        result = multiply(result, scale_matrix([float(v) for v in node["scale"]]))
    return result


def transform_point(matrix: list[float], point: tuple) -> tuple[float, float, float]:
    x, y, z = (float(value) for value in point[:3])
    return (
        matrix[0] * x + matrix[1] * y + matrix[2] * z + matrix[3],
        matrix[4] * x + matrix[5] * y + matrix[6] * z + matrix[7],
        matrix[8] * x + matrix[9] * y + matrix[10] * z + matrix[11],
    )


def inverse3(matrix: list[float]) -> list[float]:
    a, b, c = matrix[0], matrix[1], matrix[2]
    d, e, f = matrix[4], matrix[5], matrix[6]
    g, h, i = matrix[8], matrix[9], matrix[10]
    determinant = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
    if abs(determinant) < 1.0e-12:
        return [1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0]
    inverse = [
        (e * i - f * h) / determinant, (c * h - b * i) / determinant, (b * f - c * e) / determinant,
        (f * g - d * i) / determinant, (a * i - c * g) / determinant, (c * d - a * f) / determinant,
        (d * h - e * g) / determinant, (b * g - a * h) / determinant, (a * e - b * d) / determinant,
    ]
    # Transpose for the inverse-transpose normal matrix.
    return [inverse[column * 3 + row] for row in range(3) for column in range(3)]


def transform_normal(matrix: list[float], normal: tuple) -> tuple[float, float, float]:
    normal_matrix = inverse3(matrix)
    x, y, z = (float(value) for value in normal[:3])
    result = [
        normal_matrix[0] * x + normal_matrix[1] * y + normal_matrix[2] * z,
        normal_matrix[3] * x + normal_matrix[4] * y + normal_matrix[5] * z,
        normal_matrix[6] * x + normal_matrix[7] * y + normal_matrix[8] * z,
    ]
    length = math.sqrt(sum(value * value for value in result))
    if length < 1.0e-12:
        return (0.0, 1.0, 0.0)
    return tuple(value / length for value in result)


def triangle_indices(document: dict, binary: bytes, primitive: dict, vertex_count: int) -> list[int]:
    mode = primitive.get("mode", 4)
    if "indices" in primitive:
        indices = [int(value) for value in accessor(document, binary, primitive["indices"])]
    else:
        indices = list(range(vertex_count))
    if any(index < 0 or index >= vertex_count for index in indices):
        raise ValueError("A glTF primitive index is outside its POSITION accessor")
    if mode == 4:
        if len(indices) % 3:
            raise ValueError("A triangle primitive does not contain complete triangles")
        return indices
    if mode == 5:  # triangle strip
        result = []
        for offset in range(len(indices) - 2):
            triangle = indices[offset : offset + 3]
            result.extend(triangle if offset % 2 == 0 else [triangle[0], triangle[2], triangle[1]])
        return result
    if mode == 6:  # triangle fan
        result = []
        for offset in range(1, len(indices) - 1):
            result.extend((indices[0], indices[offset], indices[offset + 1]))
        return result
    raise ValueError(f"glTF primitive mode {mode} is unsupported; triangles, strips, and fans are supported")


def calculate_normals(positions: list[tuple], indices: list[int]) -> list[tuple[float, float, float]]:
    normals = [[0.0, 0.0, 0.0] for _ in positions]
    for offset in range(0, len(indices), 3):
        a, b, c = (positions[index] for index in indices[offset : offset + 3])
        ab = tuple(b[axis] - a[axis] for axis in range(3))
        ac = tuple(c[axis] - a[axis] for axis in range(3))
        cross = (
            ab[1] * ac[2] - ab[2] * ac[1],
            ab[2] * ac[0] - ab[0] * ac[2],
            ab[0] * ac[1] - ab[1] * ac[0],
        )
        for index in indices[offset : offset + 3]:
            for axis in range(3):
                normals[index][axis] += cross[axis]
    result = []
    for normal in normals:
        length = math.sqrt(sum(value * value for value in normal))
        result.append(tuple(value / length for value in normal) if length > 1.0e-12 else (0.0, 1.0, 0.0))
    return result


def clean(value: float) -> float:
    value = round(float(value), 7)
    return 0.0 if abs(value) < 0.0000005 else value


def image_bytes(document: dict, binary: bytes, image_index: int, input_path: Path) -> bytes:
    image = document["images"][image_index]
    if "bufferView" in image:
        view = document["bufferViews"][image["bufferView"]]
        start = view.get("byteOffset", 0)
        return binary[start : start + view["byteLength"]]
    uri = image.get("uri", "")
    if uri.startswith("data:"):
        header, encoded = uri.split(",", 1)
        if ";base64" not in header:
            raise ValueError("Only base64 data-URI textures are supported")
        return base64.b64decode(encoded)
    if not uri or "://" in uri:
        raise ValueError("Remote glTF textures are not supported; embed the PNG in the GLB")
    texture_path = (input_path.parent / uri).resolve()
    if not texture_path.is_file():
        raise ValueError(f"Referenced glTF texture does not exist: {texture_path}")
    return texture_path.read_bytes()


def white_png() -> bytes:
    return encode_png(1, 1, [bytearray((255, 255, 255, 255))])


def variant_name(base_name: str, variant: str) -> str:
    if base_name == "white.png":
        return base_name
    stem = base_name[:-4] if base_name.endswith(".png") else base_name
    return f"{stem}_{variant}.png"


def prepare(document: dict, binary: bytes, input_path: Path, output: Path) -> dict:
    if document.get("animations") or document.get("skins"):
        raise ValueError("Animated or skinned GLB assets are not supported by this static mesh converter")
    scene_index = document.get("scene", 0)
    scenes = document.get("scenes", [])
    if scenes:
        roots = scenes[scene_index].get("nodes", [])
    else:
        roots = list(range(len(document.get("nodes", []))))
    nodes = document.get("nodes", [])
    meshes = document.get("meshes", [])
    materials = document.get("materials", [])
    if not materials:
        materials = [{"name": "default", "pbrMetallicRoughness": {}}]

    output.mkdir(parents=True, exist_ok=True)
    texture_dir = output / "textures" / "entity"
    texture_dir.mkdir(parents=True, exist_ok=True)
    image_files: dict[str, str] = {}
    image_data: dict[str, bytes] = {}
    material_records = []

    def texture_for_material(material: dict) -> str:
        texture_info = material.get("pbrMetallicRoughness", {}).get("baseColorTexture")
        if texture_info is None:
            return "white.png"
        texture_index = texture_info.get("index", 0)
        textures = document.get("textures", [])
        if texture_index >= len(textures):
            raise ValueError("A material references an invalid base-color texture")
        image_index = textures[texture_index].get("source", 0)
        data = image_bytes(document, binary, image_index, input_path)
        if not data.startswith(b"\x89PNG\r\n\x1a\n"):
            raise ValueError("Only PNG base-color textures are supported by the Fabric asset pipeline")
        digest = hashlib.sha256(data).hexdigest()
        if digest not in image_files:
            name = "hammer.png" if not image_files else f"hammer_{len(image_files)}.png"
            image_files[digest] = name
            image_data[digest] = data
        return image_files[digest]

    for material in materials:
        pbr = material.get("pbrMetallicRoughness", {})
        color = [float(value) for value in pbr.get("baseColorFactor", [1.0, 1.0, 1.0, 1.0])]
        if len(color) != 4:
            raise ValueError("A glTF baseColorFactor must contain four values")
        material_records.append({
            "name": material.get("name", "material"),
            "texture": texture_for_material(material),
            "color": [clean(value) for value in color],
            "doubleSided": bool(material.get("doubleSided", False)),
        })

    primitives = []
    all_positions = []
    visited = set()

    def visit(node_index: int, parent: list[float]) -> None:
        if node_index in visited:
            raise ValueError("A glTF scene contains a node cycle or duplicate root")
        visited.add(node_index)
        node = nodes[node_index]
        world = multiply(parent, node_matrix(node))
        if "mesh" in node:
            mesh = meshes[node["mesh"]]
            for primitive in mesh.get("primitives", []):
                attributes = primitive.get("attributes", {})
                if "POSITION" not in attributes:
                    raise ValueError("A glTF primitive has no POSITION attribute")
                positions = [transform_point(world, point) for point in accessor(document, binary, attributes["POSITION"])]
                indices = triangle_indices(document, binary, primitive, len(positions))
                if "NORMAL" in attributes:
                    normals = [transform_normal(world, normal) for normal in accessor(document, binary, attributes["NORMAL"])]
                else:
                    normals = calculate_normals(positions, indices)
                if "TEXCOORD_0" in attributes:
                    uvs = [tuple(float(value) for value in uv[:2]) for uv in accessor(document, binary, attributes["TEXCOORD_0"])]
                else:
                    uvs = [(0.0, 0.0)] * len(positions)
                if len(normals) != len(positions) or len(uvs) != len(positions):
                    raise ValueError("glTF vertex attributes have different lengths")
                material_index = primitive.get("material", 0)
                if material_index >= len(material_records):
                    raise ValueError("A primitive references an invalid material")
                vertices = [
                    [clean(point[0]), clean(point[1]), clean(point[2]),
                     clean(normal[0]), clean(normal[1]), clean(normal[2]),
                     clean(uv[0]), clean(uv[1])]
                    for point, normal, uv in zip(positions, normals, uvs)
                ]
                primitives.append({"material": material_index, "vertices": vertices, "indices": indices})
                all_positions.extend(positions)
        for child in node.get("children", []):
            visit(child, world)

    for root in roots:
        visit(root, identity())
    if not primitives or not all_positions:
        raise ValueError("The GLB contains no renderable triangle geometry")

    # Write each distinct source image and its deterministic appearance variants.
    for digest, name in image_files.items():
        data = image_data[digest]
        (texture_dir / name).write_bytes(data)
        (texture_dir / variant_name(name, "overcharged")).write_bytes(tint_png(data))
        (texture_dir / variant_name(name, "admin")).write_bytes(admin_tint_png(data))
    (texture_dir / "white.png").write_bytes(white_png())

    minimum = [min(point[axis] for point in all_positions) for axis in range(3)]
    maximum = [max(point[axis] for point in all_positions) for axis in range(3)]
    result = {
        "format": 1,
        "source": input_path.name,
        "bounds": {"min": [clean(value) for value in minimum], "max": [clean(value) for value in maximum]},
        "materials": material_records,
        "primitives": primitives,
        "staticOnly": True,
    }
    model_path = output / "models" / "hammer_mesh.json"
    model_path.parent.mkdir(parents=True, exist_ok=True)
    model_path.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return {
        "source": str(input_path),
        "mesh": str(model_path),
        "primitives": len(primitives),
        "triangles": sum(len(primitive["indices"]) // 3 for primitive in primitives),
        "vertices": sum(len(primitive["vertices"]) for primitive in primitives),
        "materials": len(material_records),
        "textures": len(image_files) + 1,
        "bounds": result["bounds"],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=ROOT / "hammer.glb")
    parser.add_argument("--output", type=Path, default=ROOT / "fabric" / "src" / "main" / "resources" / "assets" / "universalhammer")
    args = parser.parse_args()
    document, binary = read_glb(args.input)
    report = prepare(document, binary, args.input, args.output)
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
