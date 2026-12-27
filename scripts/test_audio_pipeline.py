#!/usr/bin/env python3
"""Server-independent checks for original audio assets and their manifest."""

from __future__ import annotations

import importlib.util
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "src/main/resources/resource-pack"
SCRIPT = Path(__file__).with_name("validate_resource_pack.py")
SPEC = importlib.util.spec_from_file_location("resource_pack_validator_audio", SCRIPT)
validator = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(validator)


class AudioPipelineTest(unittest.TestCase):
    def test_manifest_references_all_original_cues(self) -> None:
        manifest = json.loads((PACK / "assets/universalhammer/sounds.json").read_text(encoding="utf-8"))
        self.assertEqual({"swing", "charge", "impact", "storm", "ultimate", "transform", "cooldown"},
                         set(manifest))
        self.assertEqual(len(manifest), validator.validate_sounds(PACK))
        for event, definition in manifest.items():
            with self.subTest(event=event):
                self.assertEqual("player" if event != "ultimate" else "ambient", definition["category"])
                self.assertEqual(1, len(definition["sounds"]))

    def test_cues_are_nonempty_ogg_vorbis_files(self) -> None:
        for path in sorted((PACK / "assets/universalhammer/sounds").glob("*.ogg")):
            with self.subTest(cue=path.name):
                data = path.read_bytes()
                self.assertGreater(len(data), 1_000)
                self.assertTrue(data.startswith(b"OggS"))
                self.assertIn(b"vorbis", data[:8192])
        self.assertEqual(7, len(list((PACK / "assets/universalhammer/sounds").glob("*.ogg"))))


if __name__ == "__main__":
    unittest.main()
