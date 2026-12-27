#!/usr/bin/env python3
"""Build the distributable resource pack without third-party Python packages."""

from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src" / "main" / "resources" / "resource-pack"
OUTPUT = ROOT / "target" / "UniversalHammer-resource-pack.zip"


def main() -> None:
    if not SOURCE.is_dir():
        raise SystemExit(f"Resource-pack source directory not found: {SOURCE}")
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    files = sorted(path for path in SOURCE.rglob("*") if path.is_file())
    with ZipFile(OUTPUT, "w", compression=ZIP_DEFLATED, compresslevel=9) as archive:
        for path in files:
            archive.write(path, path.relative_to(SOURCE).as_posix())
    print(f"Built {OUTPUT} ({len(files)} files)")


if __name__ == "__main__":
    main()
