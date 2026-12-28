#!/usr/bin/env python3
"""Server-independent regression tests for the supplied GLB conversion pipeline."""

from __future__ import annotations

import copy
import importlib.util
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("convert_hammer_glb.py")
SPEC = importlib.util.spec_from_file_location("hammer_converter", SCRIPT)
converter = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(converter)


class HammerConversionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.document, cls.binary = converter.read_glb(converter.DEFAULT_INPUT)
        cls.boxes = converter.collect_boxes(cls.document, cls.binary)

    def test_supplied_mesh_is_fully_converted(self) -> None:
        self.assertEqual(43, len(self.boxes))
        self.assertEqual(516, len(self.boxes) * 12)
        normal, overcharged, report = converter.make_models(self.boxes, self.document)
        self.assertEqual("minecraft:block/block", normal["parent"])
        self.assertEqual(43, len(normal["elements"]))
        self.assertEqual(258, sum(len(element["faces"]) for element in normal["elements"]))
        self.assertEqual(0, report["animations"])
        self.assertEqual(0, report["skins"])
        self.assertEqual("universalhammer:item/universal_hammer_overcharged",
                         overcharged["textures"]["material_1"])
        admin = converter.make_admin_model(normal)
        self.assertEqual("universalhammer:item/universal_hammer", admin["parent"])
        self.assertEqual("universalhammer:item/universal_hammer_admin", admin["textures"]["material_1"])

    def test_display_sizing_distinguishes_normal_overcharged_and_op(self) -> None:
        normal, overcharged, _ = converter.make_models(self.boxes, self.document)
        original_display = copy.deepcopy(normal["display"])
        admin = converter.make_admin_model(normal)
        expected = {
            "gui": 1.0,
            "firstperson_righthand": 0.75,
            "firstperson_lefthand": 0.75,
            "thirdperson_righthand": 0.65,
            "thirdperson_lefthand": 0.65,
            "ground": 0.75,
            "fixed": 0.8,
        }
        self.assertEqual(set(expected), set(normal["display"]))
        self.assertEqual("universalhammer:item/universal_hammer", overcharged["parent"])
        self.assertNotIn("display", overcharged, "Overcharged should inherit the normal display sizing")
        self.assertEqual(original_display, normal["display"], "OP generation must not mutate its parent")
        self.assertNotIn("elements", admin, "OP should continue to inherit the normal geometry")
        for context, scale in expected.items():
            base = normal["display"][context]["scale"]
            self.assertEqual([scale, scale, scale], base)
            op_scale = admin["display"][context]["scale"]
            self.assertEqual([round(scale * converter.ADMIN_DISPLAY_SCALE, 6)] * 3, op_scale)
            self.assertTrue(all(0 < value <= 4 for value in op_scale))
            self.assertEqual(normal["display"][context].get("rotation"),
                             admin["display"][context].get("rotation"))

    def test_mirrored_uv_is_rejected(self) -> None:
        points = [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)]
        uvs = [(0.1, 0.4), (0.3, 0.4), (0.3, 0.2), (0.1, 0.2)]
        converter.validate_face_uv("south", points, uvs, [0, 0, 0], [1, 1, 1])
        with self.assertRaisesRegex(ValueError, "mirrored or rotated"):
            converter.validate_face_uv("south", points, list(reversed(uvs)), [0, 0, 0], [1, 1, 1])

    def test_animation_is_not_silently_dropped(self) -> None:
        animated = copy.deepcopy(self.document)
        animated["animations"] = [{"name": "unsupported"}]
        with self.assertRaisesRegex(ValueError, "animations or skins"):
            converter.validate_scene(animated)

    def test_overcharge_tint_preserves_alpha_and_dimensions(self) -> None:
        source = converter.embedded_texture(self.document, self.binary)
        width, height, channels, rows = converter.decode_png(source)
        tinted = converter.tint_png(source)
        tinted_width, tinted_height, tinted_channels, tinted_rows = converter.decode_png(tinted)
        self.assertEqual((width, height, channels), (tinted_width, tinted_height, tinted_channels))
        source_alpha = [row[index + 3] for row in rows for index in range(0, len(row), channels)]
        tinted_alpha = [row[index + 3] for row in tinted_rows for index in range(0, len(row), tinted_channels)]
        self.assertEqual(source_alpha, tinted_alpha)
        self.assertNotEqual(rows, tinted_rows)
        admin = converter.admin_tint_png(source)
        admin_width, admin_height, admin_channels, admin_rows = converter.decode_png(admin)
        self.assertEqual((width, height, channels), (admin_width, admin_height, admin_channels))
        admin_alpha = [row[index + 3] for row in admin_rows for index in range(0, len(row), admin_channels)]
        self.assertEqual(source_alpha, admin_alpha)
        self.assertNotEqual(rows, admin_rows)


if __name__ == "__main__":
    unittest.main()
