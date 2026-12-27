#!/usr/bin/env python3
"""Tests for the offline GLB-to-Fabric mesh asset pipeline."""

from __future__ import annotations

import copy
import json
import tempfile
import unittest
from pathlib import Path

import prepare_fabric_assets as fabric_assets
from convert_hammer_glb import read_glb


ROOT = Path(__file__).resolve().parents[1]


class FabricAssetPipelineTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.document, cls.binary = read_glb(ROOT / "hammer.glb")
        cls.tempdir = tempfile.TemporaryDirectory()
        cls.output = Path(cls.tempdir.name)
        cls.report = fabric_assets.prepare(cls.document, cls.binary, ROOT / "hammer.glb", cls.output)
        cls.mesh = json.loads((cls.output / "models" / "hammer_mesh.json").read_text())

    @classmethod
    def tearDownClass(cls) -> None:
        cls.tempdir.cleanup()

    def test_supplied_glb_preserves_all_triangles(self) -> None:
        self.assertEqual(516, self.report["triangles"])
        self.assertEqual(6, self.report["materials"])
        self.assertEqual(20, len(self.mesh["primitives"]))
        self.assertTrue(self.mesh["staticOnly"])

    def test_mesh_indices_and_vertices_are_valid(self) -> None:
        for primitive in self.mesh["primitives"]:
            self.assertGreater(len(primitive["vertices"]), 0)
            self.assertEqual(0, len(primitive["indices"]) % 3)
            for index in primitive["indices"]:
                self.assertGreaterEqual(index, 0)
                self.assertLess(index, len(primitive["vertices"]))
            for vertex in primitive["vertices"]:
                self.assertEqual(8, len(vertex))
                self.assertTrue(all(isinstance(value, (int, float)) for value in vertex))

    def test_textures_and_variants_are_embedded(self) -> None:
        texture_dir = self.output / "textures" / "entity"
        for name in ("hammer.png", "hammer_overcharged.png", "hammer_admin.png", "white.png"):
            data = (texture_dir / name).read_bytes()
            self.assertTrue(data.startswith(b"\x89PNG\r\n\x1a\n"), name)

    def test_animated_assets_are_rejected_explicitly(self) -> None:
        document = copy.deepcopy(self.document)
        document["animations"] = [{"name": "not-supported"}]
        with self.assertRaisesRegex(ValueError, "Animated or skinned"):
            fabric_assets.prepare(document, self.binary, ROOT / "hammer.glb", self.output / "animated")

    def test_node_transform_math(self) -> None:
        matrix = fabric_assets.multiply(
            fabric_assets.translation_matrix([2.0, 3.0, 4.0]),
            fabric_assets.scale_matrix([2.0, 2.0, 2.0]),
        )
        self.assertEqual((4.0, 5.0, 6.0), fabric_assets.transform_point(matrix, (1.0, 1.0, 1.0)))


if __name__ == "__main__":
    unittest.main()
