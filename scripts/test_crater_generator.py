#!/usr/bin/env python3
"""Server-independent checks for the procedural crater generator."""

from __future__ import annotations

import importlib.util
import json
import math
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).with_name("generate_crater.py")
SPEC = importlib.util.spec_from_file_location("crater_generator", SCRIPT)
assert SPEC is not None and SPEC.loader is not None
generator = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(generator)


class CraterProfileTest(unittest.TestCase):
    def test_bowl_floor_rim_and_apron_shape(self) -> None:
        centre = generator.profile_height(0.25, 0.25)
        self.assertTrue(-2.6 < centre < -2.1, centre)  # breccia-flattened floor

        rim_samples = [
            generator.profile_height(math.cos(a) * 3.0, math.sin(a) * 3.0)
            for a in (0.0, 0.7, 1.9, 3.3, 5.1)
        ]
        self.assertGreater(max(rim_samples), 0.2)  # raised rim crest

        edge = generator.profile_height(3.25, 3.25)
        self.assertLess(abs(edge), 0.2)  # ejecta apron fades out

    def test_elements_are_bounded_deterministic_and_sized(self) -> None:
        first = generator.build_elements()
        second = generator.build_elements()
        self.assertEqual(first, second)
        self.assertTrue(600 <= len(first) <= 850, len(first))
        for element in first:
            for key in ("from", "to"):
                for value in element[key]:
                    self.assertTrue(-16.0 <= value <= 32.0, (key, value, element[key]))
            for face in element["faces"].values():
                self.assertIn(face["texture"].lstrip("#"), {"top", "dirt", "scorch", "strata"})

    @unittest.skipUnless(generator.Image is not None, "Pillow not installed")
    def test_generate_writes_valid_pack_assets(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            summary = generator.generate(Path(tmp))
            root = Path(tmp)
            model_path = root / generator.MODEL_RELATIVE
            item_path = root / generator.ITEM_RELATIVE
            self.assertTrue(model_path.is_file())
            self.assertTrue(item_path.is_file())
            model = json.loads(model_path.read_text(encoding="utf-8"))
            self.assertEqual(summary["elements"], len(model["elements"]))
            self.assertEqual(model["display"]["fixed"]["scale"], [4.0, 4.0, 4.0])
            self.assertEqual(set(model["textures"]), {"top", "dirt", "scorch", "strata"})
            expected_sizes = {"top": 512, "dirt": 64, "scorch": 64, "strata": 64}
            for name, size in expected_sizes.items():
                texture = root / generator.TEXTURE_DIR_RELATIVE / f"crater_{name}.png"
                with generator.Image.open(texture) as image:
                    self.assertEqual(image.size, (size, size))


if __name__ == "__main__":
    unittest.main()
