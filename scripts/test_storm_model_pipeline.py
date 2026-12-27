#!/usr/bin/env python3
"""Server-independent regression tests for the storm GLB conversion."""

from __future__ import annotations

import copy
import importlib.util
import json
import math
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("convert_storm_glb.py")
SPEC = importlib.util.spec_from_file_location("storm_converter", SCRIPT)
converter = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(converter)


class StormConversionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.document, cls.binary = converter.hammer.read_glb(converter.DEFAULT_INPUT)
        cls.components = list(converter.connected_components(cls.document, cls.binary))
        cls.model, cls.report = converter.build_model(cls.document, cls.binary)

    def test_static_source_is_fully_segmented(self) -> None:
        self.assertEqual(16, len(self.document["meshes"]))
        self.assertEqual(13, len(self.document["materials"]))
        self.assertEqual(34, len(self.document["images"]))
        self.assertEqual(347, len(self.components))
        self.assertEqual(18_388, self.report["source_triangles"])
        self.assertEqual(482, self.report["elements"])
        self.assertEqual(600, self.report["element_cap"])
        self.assertLessEqual(self.report["elements"], self.report["element_cap"])
        self.assertEqual(385, self.report["rotated_elements"])
        self.assertEqual(150, self.report["curve_segments"])
        self.assertEqual(13, self.report["materials"])

    def test_ribbon_stations_are_not_collapsed_into_slabs(self) -> None:
        ribbons = [component for component in self.components if component["unique"] == 288]
        self.assertEqual(3, len(ribbons))
        for ribbon in ribbons:
            stations = converter.tube_stations(ribbon)
            self.assertEqual(33, len(stations))
            self.assertTrue(all(len(station) == 8 for station in stations))
        self.assertGreater(len(self.model["elements"]), len(self.components))

    def test_rotated_elements_use_target_multi_axis_schema(self) -> None:
        rotated = [element for element in self.model["elements"] if "rotation" in element]
        self.assertEqual(385, len(rotated))
        multi_axis = 0
        for element in rotated:
            rotation = element["rotation"]
            self.assertNotIn("axis", rotation)
            self.assertNotIn("angle", rotation)
            self.assertEqual(3, len(rotation["origin"]))
            self.assertTrue(all(math.isfinite(value) for value in rotation["origin"]))
            self.assertTrue(all(math.isfinite(rotation[axis]) for axis in "xyz"))
            multi_axis += sum(abs(rotation[axis]) > 0.0001 for axis in "xyz") >= 2
        self.assertGreater(multi_axis, 300)

    def test_euler_rotation_preserves_oriented_cuboid_corners(self) -> None:
        def rotate_x(point, angle):
            cosine, sine = math.cos(angle), math.sin(angle)
            x, y, z = point
            return x, cosine * y - sine * z, sine * y + cosine * z

        def rotate_y(point, angle):
            cosine, sine = math.cos(angle), math.sin(angle)
            x, y, z = point
            return cosine * x + sine * z, y, -sine * x + cosine * z

        def rotate_z(point, angle):
            cosine, sine = math.cos(angle), math.sin(angle)
            x, y, z = point
            return cosine * x - sine * y, sine * x + cosine * y, z

        axes = [
            converter.normalize((0.2, 0.9, -0.3)),
            converter.normalize((-0.8, 0.1, 0.6)),
            converter.normalize((0.4, -0.2, 0.9)),
        ]
        # Use an orthogonal basis so this tests rotation extraction, not PCA.
        first = axes[0]
        second = converter.normalize(tuple(axes[1][i] - converter.dot(first, axes[1]) * first[i] for i in range(3)))
        axes = [first, second, converter.normalize(converter.cross(first, second))]
        permutation, columns, angles = converter.euler_from_axes(axes)
        dimensions = [0.2, 0.3, 0.4]
        dimensions = [dimensions[index] for index in permutation]
        for signs in ((x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)):
            local = tuple(signs[index] * dimensions[index] / 2.0 for index in range(3))
            actual = rotate_x(local, math.radians(angles[0]))
            actual = rotate_y(actual, math.radians(angles[1]))
            actual = rotate_z(actual, math.radians(angles[2]))
            expected = tuple(sum(columns[index][axis] * local[index] for index in range(3))
                             for axis in range(3))
            self.assertLess(math.dist(actual, expected), 1.0e-8)

    def test_storm_display_sizing_is_explicit_and_bounded(self) -> None:
        expected = {
            "gui": 1.25,
            "firstperson_righthand": 0.9,
            "firstperson_lefthand": 0.9,
            "thirdperson_righthand": 0.8,
            "thirdperson_lefthand": 0.8,
            "ground": 1.0,
            "fixed": 1.0,
        }
        self.assertEqual(set(expected), set(self.model["display"]))
        for context, scale in expected.items():
            self.assertEqual([scale, scale, scale], self.model["display"][context]["scale"])
            self.assertTrue(all(0 < value <= 4 for value in self.model["display"][context]["scale"]))
        self.assertEqual(482, len(self.model["elements"]), "Display sizing must not simplify the storm mesh")

    def test_output_contains_item_definition_and_material_textures(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            report = converter.write_output(self.document, self.binary, output)
            item = json.loads((output / converter.ITEM_RELATIVE).read_text(encoding="utf-8"))
            self.assertEqual("universalhammer:item/storm_hammer", item["model"]["model"])
            self.assertTrue((output / converter.MODEL_RELATIVE).is_file())
            self.assertEqual(13, report["textures"])
            for index in range(1, 14):
                texture = output / converter.TEXTURE_RELATIVE / f"storm_material_{index}.png"
                self.assertTrue(texture.is_file())
                self.assertEqual((16, 16), converter.hammer.decode_png(texture.read_bytes())[:2])

    def test_repeated_conversion_is_deterministic(self) -> None:
        other_model, other_report = converter.build_model(self.document, self.binary)
        self.assertEqual(self.model, other_model)
        self.assertEqual(self.report, other_report)

    def test_element_ceiling_fails_instead_of_growing_without_bound(self) -> None:
        original = converter.MAX_ELEMENTS
        converter.MAX_ELEMENTS = 1
        try:
            with self.assertRaisesRegex(ValueError, "safety ceiling"):
                converter.build_model(self.document, self.binary)
        finally:
            converter.MAX_ELEMENTS = original

    def test_animation_is_not_silently_dropped(self) -> None:
        animated = copy.deepcopy(self.document)
        animated["animations"] = [{"name": "unsupported"}]
        with self.assertRaisesRegex(ValueError, "Animated or skinned"):
            converter.build_model(animated, self.binary)


if __name__ == "__main__":
    unittest.main()
