#!/usr/bin/env python3
"""Verify that a plugin JAR contains exactly the current resource-pack ZIP."""

from __future__ import annotations

import argparse
import io
from pathlib import Path
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src" / "main" / "resources" / "resource-pack"
EMBEDDED_NAME = "UniversalHammer-resource-pack.zip"


def validate(plugin_jar: Path, source: Path) -> None:
    if not plugin_jar.is_file():
        raise ValueError(f"Plugin JAR not found: {plugin_jar}")
    with ZipFile(plugin_jar) as plugin:
        names = set(plugin.namelist())
        if EMBEDDED_NAME not in names:
            raise ValueError(f"Plugin JAR does not contain {EMBEDDED_NAME}")
        loose_files = [name for name in names if name.startswith("resource-pack/") and not name.endswith("/")]
        if loose_files:
            raise ValueError(f"Plugin JAR contains loose pack files instead of only the embedded ZIP: {loose_files}")
        payload = plugin.read(EMBEDDED_NAME)

    expected = {path.relative_to(source).as_posix(): path for path in source.rglob("*") if path.is_file()}
    with ZipFile(io.BytesIO(payload)) as pack:
        if pack.testzip() is not None:
            raise ValueError("Embedded resource pack has a CRC failure")
        actual = {name for name in pack.namelist() if not name.endswith("/")}
        if actual != set(expected):
            raise ValueError(
                f"Embedded pack entries differ: missing={set(expected) - actual}, extra={actual - set(expected)}"
            )
        for name, path in expected.items():
            if pack.read(name) != path.read_bytes():
                raise ValueError(f"Embedded pack content differs from source: {name}")
    print(f"PLUGIN_PACK_VALID: {plugin_jar} contains {EMBEDDED_NAME} ({len(expected)} files)")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--plugin-jar", type=Path, required=True)
    parser.add_argument("--source", type=Path, default=SOURCE)
    args = parser.parse_args()
    try:
        validate(args.plugin_jar, args.source)
    except (OSError, ValueError, KeyError, BadZipFile) as error:
        print(f"PLUGIN_PACK_INVALID: {error}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
