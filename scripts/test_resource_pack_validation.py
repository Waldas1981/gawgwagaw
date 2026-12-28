#!/usr/bin/env python3
"""Regression tests for resource-pack display-transform validation."""

from __future__ import annotations

import importlib.util
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = Path(__file__).with_name("validate_resource_pack.py")
SPEC = importlib.util.spec_from_file_location("resource_pack_validator", SCRIPT)
validator = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(validator)


class ResourcePackValidationTest(unittest.TestCase):
    def test_generated_display_transforms_pass_validation(self) -> None:
        model_directory = ROOT / "src/main/resources/resource-pack/assets/universalhammer/models/item"
        for name in ("universal_hammer", "universal_hammer_overcharged", "universal_hammer_admin", "storm_hammer"):
            path = model_directory / f"{name}.json"
            with self.subTest(model=name):
                validator.validate_display(json.loads(path.read_text(encoding="utf-8")), path)

    def test_invalid_display_scales_are_rejected(self) -> None:
        for scale in ([1.0, 1.0], [5.0, 1.0, 1.0], [float("nan"), 1.0, 1.0], "large"):
            with self.subTest(scale=scale):
                with self.assertRaises(ValueError):
                    validator.validate_display({"display": {"gui": {"scale": scale}}}, Path("test.json"))


if __name__ == "__main__":
    unittest.main()
