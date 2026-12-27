#!/usr/bin/env python3
"""Convert the static storm GLB to a bounded Minecraft 26.3 item model.

The source contains arbitrary triangle ribbons, not a collection of axis-aligned
boxes.  This converter keeps each connected component, preserves the oriented
cuboids whose face normals describe them, and segments swept/curved components
into adjacent oriented pieces.  It deliberately writes cuboids rather than
claiming to execute glTF triangles in a vanilla resource pack.

Only Python's standard library and the existing hammer GLB helpers are used.
The generated model uses the multi-axis element rotation introduced in
Minecraft 1.21.11 and therefore targets the project's Minecraft 26.3 client.
"""

from __future__ import annotations

import argparse
import base64
import collections
import json
import math
import sys
from pathlib import Path

import convert_hammer_glb as hammer

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_INPUT = ROOT / "minecraft-hammer-ability-storm.glb"
DEFAULT_OUTPUT = ROOT / "src" / "main" / "resources" / "resource-pack"
MODEL_RELATIVE = Path("assets/universalhammer/models/item/storm_hammer.json")
ITEM_RELATIVE = Path("assets/universalhammer/items/storm_hammer.json")
TEXTURE_RELATIVE = Path("assets/universalhammer/textures/item")
MINIMUM_THICKNESS = 0.012
PLANARITY_EPSILON = 0.0001
MAX_ELEMENTS = 600


# ---------------------------------------------------------------------------
# glTF scene and geometry input


def identity() -> list[float]:
    return [1.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, 1.0, 0.0,
            0.0, 0.0, 0.0, 1.0]


def multiply(left: list[float], right: list[float]) -> list[float]:
    return [sum(left[row * 4 + k] * right[k * 4 + column] for k in range(4))
            for row in range(4) for column in range(4)]


def node_matrix(node: dict) -> list[float]:
    if "matrix" in node:
        values = [float(value) for value in node["matrix"]]
        if len(values) != 16:
            raise ValueError("A glTF node matrix must contain 16 values")
        # glTF matrices are column-major; the internal representation is row-major.
        return [values[column * 4 + row] for row in range(4) for column in range(4)]
    result = identity()
    if "translation" in node:
        x, y, z = (float(value) for value in node["translation"])
        result[3], result[7], result[11] = x, y, z
    if "rotation" in node:
        x, y, z, w = (float(value) for value in node["rotation"])
        length = math.sqrt(x * x + y * y + z * z + w * w)
        if length < 1.0e-12:
            raise ValueError("A glTF node has a zero-length rotation quaternion")
        x, y, z, w = x / length, y / length, z / length, w / length
        rotation = [
            1.0 - 2.0 * (y * y + z * z), 2.0 * (x * y - z * w), 2.0 * (x * z + y * w), 0.0,
            2.0 * (x * y + z * w), 1.0 - 2.0 * (x * x + z * z), 2.0 * (y * z - x * w), 0.0,
            2.0 * (x * z - y * w), 2.0 * (y * z + x * w), 1.0 - 2.0 * (x * x + y * y), 0.0,
            0.0, 0.0, 0.0, 1.0,
        ]
        result = multiply(result, rotation)
    if "scale" in node:
        x, y, z = (float(value) for value in node["scale"])
        result = multiply(result, [x, 0.0, 0.0, 0.0, 0.0, y, 0.0, 0.0,
                                   0.0, 0.0, z, 0.0, 0.0, 0.0, 0.0, 1.0])
    return result


def transform_point(matrix: list[float], point: tuple) -> tuple[float, float, float]:
    x, y, z = (float(value) for value in point[:3])
    return (
        matrix[0] * x + matrix[1] * y + matrix[2] * z + matrix[3],
        matrix[4] * x + matrix[5] * y + matrix[6] * z + matrix[7],
        matrix[8] * x + matrix[9] * y + matrix[10] * z + matrix[11],
    )


def scene_nodes(document: dict):
    """Yield each node with its world matrix, rejecting hierarchy cycles."""
    scenes = document.get("scenes", [])
    roots = scenes[document.get("scene", 0)].get("nodes", []) if scenes else list(range(len(document.get("nodes", []))))
    nodes = document.get("nodes", [])
    visiting: set[int] = set()

    def visit(index: int, parent: list[float]):
        if index < 0 or index >= len(nodes):
            raise ValueError("A glTF scene references an invalid node")
        if index in visiting:
            raise ValueError("A glTF node hierarchy contains a cycle")
        visiting.add(index)
        world = multiply(parent, node_matrix(nodes[index]))
        yield nodes[index], world
        for child in nodes[index].get("children", []):
            yield from visit(child, world)
        visiting.remove(index)

    for root in roots:
        yield from visit(root, identity())


def triangle_indices(document: dict, binary: bytes, primitive: dict, vertex_count: int) -> list[int]:
    mode = primitive.get("mode", 4)
    if "indices" in primitive:
        indices = [int(value) for value in hammer.accessor(document, binary, primitive["indices"])]
    else:
        indices = list(range(vertex_count))
    if any(index < 0 or index >= vertex_count for index in indices):
        raise ValueError("A glTF primitive index is outside its POSITION accessor")
    if mode == 4:
        if len(indices) % 3:
            raise ValueError("A triangle primitive does not contain complete triangles")
        return indices
    if mode == 5:
        result = []
        for offset in range(len(indices) - 2):
            triangle = indices[offset:offset + 3]
            result.extend(triangle if offset % 2 == 0 else [triangle[0], triangle[2], triangle[1]])
        return result
    if mode == 6:
        result = []
        for offset in range(1, len(indices) - 1):
            result.extend((indices[0], indices[offset], indices[offset + 1]))
        return result
    raise ValueError(f"Unsupported glTF primitive mode {mode}")


def validate_static(document: dict) -> None:
    if document.get("animations") or document.get("skins"):
        raise ValueError("Animated or skinned storm assets are not supported")
    if not document.get("meshes") or not document.get("materials"):
        raise ValueError("The storm GLB must contain meshes and materials")
    for node in document.get("nodes", []):
        if "mesh" in node and node["mesh"] >= len(document["meshes"]):
            raise ValueError("A glTF node references an invalid mesh")


def image_bytes(document: dict, binary: bytes, image_index: int) -> bytes:
    image = document["images"][image_index]
    if "bufferView" in image:
        view = document["bufferViews"][image["bufferView"]]
        start = view.get("byteOffset", 0)
        return binary[start:start + view["byteLength"]]
    uri = image.get("uri", "")
    if uri.startswith("data:"):
        header, encoded = uri.split(",", 1)
        if ";base64" not in header:
            raise ValueError("Only base64 data-URI textures are supported")
        return base64.b64decode(encoded)
    raise ValueError("Storm textures must be embedded in the GLB")


def material_textures(document: dict, binary: bytes) -> list[bytes]:
    textures = document.get("textures", [])
    result = []
    for material_index, material in enumerate(document["materials"]):
        info = material.get("pbrMetallicRoughness", {}).get("baseColorTexture")
        if info is None:
            raise ValueError(f"Material {material_index + 1} has no base-color texture")
        texture_index = info.get("index", -1)
        if texture_index < 0 or texture_index >= len(textures):
            raise ValueError(f"Material {material_index + 1} has an invalid texture reference")
        image_index = textures[texture_index].get("source", -1)
        if image_index < 0 or image_index >= len(document.get("images", [])):
            raise ValueError(f"Material {material_index + 1} has an invalid image reference")
        data = image_bytes(document, binary, image_index)
        # Decode once to reject malformed or unsupported PNGs before writing them.
        width, height, channels, _ = hammer.decode_png(data)
        if width <= 0 or height <= 0 or channels not in (3, 4):
            raise ValueError(f"Material {material_index + 1} has an invalid PNG")
        result.append(data)
    return result


def connected_components(document: dict, binary: bytes):
    """Yield position-welded components in stable accessor order.

    In particular, triangle indices are never used as positions from another
    mesh/component.  Keeping the raw accessor order also makes the sweep-station
    detection deterministic across Python hash seeds.
    """
    for node, world in scene_nodes(document):
        if "mesh" not in node:
            continue
        mesh = document["meshes"][node["mesh"]]
        for primitive in mesh.get("primitives", []):
            attributes = primitive.get("attributes", {})
            if "POSITION" not in attributes:
                raise ValueError("A storm primitive has no POSITION accessor")
            positions = [transform_point(world, point)
                         for point in hammer.accessor(document, binary, attributes["POSITION"])]
            if any(not math.isfinite(value) for point in positions for value in point):
                raise ValueError("A storm primitive contains a non-finite position")
            indices = triangle_indices(document, binary, primitive, len(positions))
            parent = list(range(len(positions)))

            def find(value: int) -> int:
                while parent[value] != value:
                    parent[value] = parent[parent[value]]
                    value = parent[value]
                return value

            def union(left: int, right: int) -> None:
                left, right = find(left), find(right)
                if left != right:
                    parent[right] = left

            by_position: dict[tuple, int] = {}
            for index, point in enumerate(positions):
                key = tuple(round(float(value), 6) for value in point)
                if key in by_position:
                    union(index, by_position[key])
                else:
                    by_position[key] = index
            for offset in range(0, len(indices), 3):
                union(indices[offset], indices[offset + 1])
                union(indices[offset], indices[offset + 2])
            groups: dict[int, list[int]] = collections.defaultdict(list)
            for offset in range(0, len(indices), 3):
                groups[find(indices[offset])].append(offset)
            for offsets in groups.values():
                ids = sorted({index for offset in offsets for index in indices[offset:offset + 3]})
                ordered = []
                seen = set()
                for index in ids:
                    key = tuple(round(float(value), 6) for value in positions[index])
                    if key not in seen:
                        seen.add(key)
                        ordered.append(positions[index])
                yield {
                    "points": ordered,
                    "ordered_points": ordered,
                    "unique": len(ordered),
                    "offsets": offsets,
                    "indices": indices,
                    "positions": positions,
                    "material": primitive.get("material", 0),
                }


# ---------------------------------------------------------------------------
# Oriented bounds and sweep segmentation


def dot(a, b) -> float:
    return sum(x * y for x, y in zip(a, b))


def cross(a, b) -> tuple:
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def length(a) -> float:
    return math.sqrt(max(0.0, dot(a, a)))


def normalize(a) -> tuple:
    size = length(a)
    return tuple(x / size for x in a) if size > 1.0e-12 else (1.0, 0.0, 0.0)


def subtract(a, b) -> tuple:
    return tuple(x - y for x, y in zip(a, b))


def multiply_scalar(a, scalar: float) -> tuple:
    return tuple(x * scalar for x in a)


def canonical_key(normal) -> tuple:
    normal = normalize(normal)
    for value in normal:
        if abs(value) > 1.0e-5:
            if value < 0:
                normal = multiply_scalar(normal, -1.0)
            break
    return tuple(0.0 if abs(value) < 0.0005 else round(value, 3) for value in normal)


def face_normal(a, b, c):
    cross_product = cross(subtract(b, a), subtract(c, a))
    size = length(cross_product)
    return (normalize(cross_product), size / 2.0) if size > 1.0e-12 else ((0.0, 0.0, 0.0), 0.0)


def normal_axes(component: dict):
    areas = collections.Counter()
    for offset in component["offsets"]:
        a, b, c = [component["positions"][index] for index in component["indices"][offset:offset + 3]]
        normal, area = face_normal(a, b, c)
        if area:
            areas[canonical_key(normal)] += area
    candidates = sorted(areas.items(), key=lambda item: (-item[1], item[0]))
    axes = []
    for key, _ in candidates:
        normal = normalize(key)
        if all(abs(dot(normal, old)) < 0.08 for old in axes):
            axes.append(normal)
            if len(axes) == 3:
                break
    if len(axes) != 3:
        return None
    if dot(axes[0], cross(axes[1], axes[2])) < 0:
        axes[2] = multiply_scalar(axes[2], -1.0)
    return axes


def jacobi_eigen(matrix: list[list[float]]):
    """Symmetric 3x3 Jacobi decomposition; eigenvectors are columns."""
    a = [list(row) for row in matrix]
    vectors = [[1.0 if i == j else 0.0 for j in range(3)] for i in range(3)]
    for _ in range(80):
        p, q = max(((0, 1), (0, 2), (1, 2)), key=lambda ij: abs(a[ij[0]][ij[1]]))
        if abs(a[p][q]) < 1.0e-12:
            break
        phi = 0.5 * math.atan2(2.0 * a[p][q], a[q][q] - a[p][p])
        cosine, sine = math.cos(phi), math.sin(phi)
        for k in range(3):
            if k != p and k != q:
                akp, akq = a[k][p], a[k][q]
                a[k][p] = a[p][k] = cosine * akp - sine * akq
                a[k][q] = a[q][k] = sine * akp + cosine * akq
        app, aqq, apq = a[p][p], a[q][q], a[p][q]
        a[p][p] = cosine * cosine * app - 2.0 * sine * cosine * apq + sine * sine * aqq
        a[q][q] = sine * sine * app + 2.0 * sine * cosine * apq + cosine * cosine * aqq
        a[p][q] = a[q][p] = 0.0
        for k in range(3):
            vkp, vkq = vectors[k][p], vectors[k][q]
            vectors[k][p] = cosine * vkp - sine * vkq
            vectors[k][q] = sine * vkp + cosine * vkq
    return [a[i][i] for i in range(3)], vectors


def pca_axes(points: list[tuple]) -> list[tuple]:
    if not points:
        raise ValueError("Cannot calculate axes for an empty point set")
    count = len(points)
    mean = tuple(sum(point[axis] for point in points) / count for axis in range(3))
    covariance = [[0.0] * 3 for _ in range(3)]
    for point in points:
        delta = subtract(point, mean)
        for row in range(3):
            for column in range(3):
                covariance[row][column] += delta[row] * delta[column] / count
    values, vectors = jacobi_eigen(covariance)
    order = sorted(range(3), key=lambda index: -values[index])
    axes = [normalize(tuple(vectors[row][index] for row in range(3))) for index in order]
    if dot(axes[0], cross(axes[1], axes[2])) < 0:
        axes[2] = multiply_scalar(axes[2], -1.0)
    return axes


def make_obb(points: list[tuple], axes: list[tuple]) -> dict:
    projections = [[dot(point, axis) for point in points] for axis in axes]
    minimum = [min(values) for values in projections]
    maximum = [max(values) for values in projections]
    dimensions = [maximum[index] - minimum[index] for index in range(3)]
    for index in range(3):
        if dimensions[index] < MINIMUM_THICKNESS:
            middle = (minimum[index] + maximum[index]) / 2.0
            minimum[index] = middle - MINIMUM_THICKNESS / 2.0
            maximum[index] = middle + MINIMUM_THICKNESS / 2.0
            dimensions[index] = MINIMUM_THICKNESS
    center = tuple(sum(axes[index][axis] * (minimum[index] + maximum[index]) / 2.0
                       for index in range(3)) for axis in range(3))
    return {"center": center, "axes": axes, "dims": dimensions, "points": points}


def world_axes(axes: list[tuple]) -> bool:
    used = []
    for axis in axes:
        dominant = max(range(3), key=lambda index: abs(axis[index]))
        if abs(axis[dominant]) < 0.999 or dominant in used:
            return False
        used.append(dominant)
    return len(used) == 3


def euler_from_axes(axes: list[tuple]):
    """Return a local-axis permutation and X→Y→Z Euler angles.

    A cuboid is unchanged by permuting or reversing its local axes.  Trying the
    six permutations avoids the common gimbal-lock orientation while retaining
    exactly the same oriented bounds.
    """
    best = None
    for permutation in ((0, 1, 2), (0, 2, 1), (1, 0, 2), (1, 2, 0), (2, 0, 1), (2, 1, 0)):
        columns = [axes[index] for index in permutation]
        if dot(columns[0], cross(columns[1], columns[2])) < 0:
            columns[2] = multiply_scalar(columns[2], -1.0)
        matrix = [[columns[column][row] for column in range(3)] for row in range(3)]
        cosine_y = math.sqrt(matrix[0][0] ** 2 + matrix[1][0] ** 2)
        if best is None or cosine_y > best[0]:
            best = (cosine_y, permutation, columns, matrix)
    cosine_y, permutation, columns, matrix = best
    sine_y = max(-1.0, min(1.0, -matrix[2][0]))
    y = math.asin(sine_y)
    if cosine_y > 1.0e-8:
        x = math.atan2(matrix[2][1], matrix[2][2])
        z = math.atan2(matrix[1][0], matrix[0][0])
    else:
        # At gimbal lock only x-z (or x+z) is observable.  Choose z=0.
        z = 0.0
        x = math.atan2(matrix[0][1], matrix[0][2]) if sine_y >= 0 else math.atan2(-matrix[0][1], -matrix[0][2])
    return permutation, columns, [math.degrees(x), math.degrees(y), math.degrees(z)]


def tube_stations(component: dict) -> list[list[tuple]]:
    """Find coplanar eight-point stations in a swept source component.

    The storm sweep stores each station as two four-vertex groups.  End caps
    are intentionally not treated as stations; requiring a planar pair avoids
    turning those caps and interleaved raw groups into thick slabs.
    """
    ordered = component.get("ordered_points", [])
    if len(ordered) % 4:
        return []
    groups = [ordered[index:index + 4] for index in range(0, len(ordered), 4)]
    stations = []
    used_until = -1
    for start in range(len(groups) - 1):
        if start < used_until:
            continue
        points = groups[start] + groups[start + 1]
        axes = pca_axes(points)
        normal = axes[-1]
        center = tuple(sum(point[axis] for point in points) / len(points) for axis in range(3))
        error = max(abs(dot(subtract(point, center), normal)) for point in points)
        if error < PLANARITY_EPSILON:
            stations.append(points)
            used_until = start + 2
    return stations


# ---------------------------------------------------------------------------
# Vanilla model generation


def clean_number(value: float) -> float:
    value = round(float(value), 5)
    return 0.0 if abs(value) < 0.000005 else value


def build_model(document: dict, binary: bytes) -> tuple[dict, dict]:
    validate_static(document)
    components = list(connected_components(document, binary))
    if not components:
        raise ValueError("The storm GLB contains no connected mesh components")
    all_points = [point for component in components for point in component["points"]]
    minimum = [min(point[axis] for point in all_points) for axis in range(3)]
    maximum = [max(point[axis] for point in all_points) for axis in range(3)]
    height = maximum[1] - minimum[1]
    if height <= 0.0:
        raise ValueError("Cannot normalize a storm model with zero height")
    scale = 16.0 / height
    center_x = (minimum[0] + maximum[0]) / 2.0
    center_z = (minimum[2] + maximum[2]) / 2.0

    def transform(point):
        return [8.0 + (point[0] - center_x) * scale,
                (point[1] - minimum[1]) * scale,
                8.0 + (point[2] - center_z) * scale]

    elements = []
    stats = collections.Counter()

    def add_obb(obb: dict, material: int, force: bool = False) -> None:
        if len(elements) >= MAX_ELEMENTS:
            raise ValueError(f"Storm conversion exceeds the {MAX_ELEMENTS}-element safety ceiling")
        points, axes, dimensions = obb["points"], obb["axes"], obb["dims"]
        if not force and world_axes(axes):
            lower = transform([min(point[axis] for point in points) for axis in range(3)])
            upper = transform([max(point[axis] for point in points) for axis in range(3)])
            element = {"from": [clean_number(min(lower[axis], upper[axis])) for axis in range(3)],
                       "to": [clean_number(max(lower[axis], upper[axis])) for axis in range(3)]}
            stats["axis_aligned"] += 1
        else:
            permutation, _, angles = euler_from_axes(axes)
            center = transform(obb["center"])
            local_dimensions = [dimension * scale for dimension in dimensions]
            local_dimensions = [local_dimensions[index] for index in permutation]
            element = {
                "from": [clean_number(center[axis] - local_dimensions[axis] / 2.0) for axis in range(3)],
                "to": [clean_number(center[axis] + local_dimensions[axis] / 2.0) for axis in range(3)],
                "rotation": {"origin": [clean_number(value) for value in center],
                             "x": clean_number(angles[0]), "y": clean_number(angles[1]), "z": clean_number(angles[2])},
            }
            stats["rotated"] += 1
        if any(element["from"][axis] > element["to"][axis] for axis in range(3)):
            raise ValueError("A converted storm cuboid has reversed bounds")
        if any(value < -16.0 or value > 32.0 for value in element["from"] + element["to"]):
            raise ValueError("A converted storm cuboid exceeds Minecraft's model bounds")
        element["faces"] = {
            face: {"uv": [0, 0, 16, 16], "texture": f"#material_{material + 1}"}
            for face in ("down", "up", "north", "south", "west", "east")
        }
        elements.append(element)

    for component in components:
        axes = normal_axes(component) if component["unique"] == 24 else None
        if axes is not None:
            add_obb(make_obb(component["points"], axes), component["material"])
            stats["source_boxes"] += 1
        elif component["unique"] == 48:
            add_obb(make_obb(component["points"], pca_axes(component["points"])), component["material"], True)
            stats["cylinders"] += 1
        else:
            stations = tube_stations(component)
            if len(stations) >= 2:
                for first, second in zip(stations, stations[1:]):
                    add_obb(make_obb(first + second, pca_axes(first + second)), component["material"], True)
                    stats["curve_segments"] += 1
            else:
                # Bounded fallback for a non-sweep curved component.  Chunks
                # are small enough to retain angled/curved detail, never one
                # component-wide solid slab.
                offsets = component["offsets"]
                for start in range(0, len(offsets), 12):
                    part = offsets[start:start + 12]
                    ids = {index for offset in part for index in component["indices"][offset:offset + 3]}
                    points = [component["positions"][index] for index in sorted(ids)]
                    if len(points) >= 3:
                        add_obb(make_obb(points, pca_axes(points)), component["material"], True)
                        stats["curve_segments"] += 1

    if not elements:
        raise ValueError("The storm conversion produced no model elements")
    material_count = len(document["materials"])
    model = {
        "parent": "minecraft:block/block",
        "gui_light": "side",
        "textures": {
            "particle": "universalhammer:item/storm_material_2",
            **{f"material_{index + 1}": f"universalhammer:item/storm_material_{index + 1}"
               for index in range(material_count)},
        },
        "elements": elements,
        "display": {
            "gui": {"rotation": [30, 225, 0], "scale": [0.7, 0.7, 0.7]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.45, 0.45, 0.45]},
            "firstperson_lefthand": {"rotation": [0, -45, 0], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
            "thirdperson_lefthand": {"rotation": [0, -45, 0], "scale": [0.4, 0.4, 0.4]},
            "ground": {"scale": [0.5, 0.5, 0.5]},
            "fixed": {"scale": [0.6, 0.6, 0.6]},
        },
    }
    report = {
        "components": len(components),
        "source_triangles": sum(len(component["offsets"]) for component in components),
        "elements": len(elements),
        "element_cap": MAX_ELEMENTS,
        "rotated_elements": stats["rotated"],
        "axis_aligned_elements": stats["axis_aligned"],
        "source_boxes": stats["source_boxes"],
        "curve_segments": stats["curve_segments"],
        "cylinders": stats["cylinders"],
        "materials": material_count,
        "source_bounds": {"min": minimum, "max": maximum},
        "uniform_scale_to_16_units": scale,
    }
    return model, report


def item_definition() -> dict:
    return {"model": {"type": "minecraft:model", "model": "universalhammer:item/storm_hammer"}}


def write_output(document: dict, binary: bytes, output: Path) -> dict:
    model, report = build_model(document, binary)
    textures = material_textures(document, binary)
    model_path = output / MODEL_RELATIVE
    item_path = output / ITEM_RELATIVE
    texture_directory = output / TEXTURE_RELATIVE
    model_path.parent.mkdir(parents=True, exist_ok=True)
    item_path.parent.mkdir(parents=True, exist_ok=True)
    texture_directory.mkdir(parents=True, exist_ok=True)
    model_path.write_text(json.dumps(model, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    item_path.write_text(json.dumps(item_definition(), indent=2) + "\n", encoding="utf-8")
    for index, data in enumerate(textures, 1):
        (texture_directory / f"storm_material_{index}.png").write_bytes(data)
    report["model"] = str(model_path.relative_to(output))
    report["item_definition"] = str(item_path.relative_to(output))
    report["textures"] = len(textures)
    return report


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=DEFAULT_INPUT)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args(argv)
    document, binary = hammer.read_glb(args.input)
    report = write_output(document, binary, args.output)
    print("STORM_MODEL_VALID: " + json.dumps(report, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
