#!/usr/bin/env python3
"""Validate the bundled resource pack without requiring Minecraft or Python packages."""

from __future__ import annotations

import argparse
import json
import math
import struct
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src" / "main" / "resources" / "resource-pack"
FACE_NAMES = {"down", "up", "north", "south", "east", "west"}


def resource_path(location: str, kind: str) -> Path:
    namespace, separator, path = location.partition(":")
    if not separator:
        namespace, path = "minecraft", location
    if not namespace or not path or path.startswith("/") or ".." in Path(path).parts:
        raise ValueError(f"Invalid {kind} resource location: {location}")
    return Path("assets") / namespace / kind / path


def load_json(path: Path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        raise ValueError(f"Cannot parse {path}: {error}") from error


def png_dimensions(path: Path) -> tuple[int, int]:
    data = path.read_bytes()
    if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        raise ValueError(f"Invalid PNG: {path}")
    width, height = struct.unpack_from(">II", data, 16)
    if width <= 0 or height <= 0:
        raise ValueError(f"Empty PNG dimensions: {path}")
    return width, height


def merged_textures(model: dict, models: dict[Path, dict], path: Path, seen: set[Path] | None = None) -> dict:
    seen = set() if seen is None else seen
    if path in seen:
        raise ValueError(f"Cyclic model parent at {path}")
    seen.add(path)
    parent = model.get("parent")
    inherited = {}
    if parent and isinstance(parent, str):
        parent_path = resource_path(parent, "models").with_suffix(".json")
        if parent_path in models:
            inherited = merged_textures(models[parent_path], models, parent_path, seen)
    inherited.update(model.get("textures", {}))
    return inherited


def validate_display(model: dict, path: Path) -> None:
    """Check the per-context transforms used to size item models."""
    display = model.get("display", {})
    if not isinstance(display, dict):
        raise ValueError(f"display must be an object in {path}")
    for context, transform in display.items():
        if not isinstance(transform, dict):
            raise ValueError(f"Display transform {context!r} must be an object in {path}")
        scale = transform.get("scale")
        if scale is None:
            continue
        if (not isinstance(scale, list) or len(scale) != 3
                or any(not isinstance(value, (int, float)) or not math.isfinite(value) for value in scale)):
            raise ValueError(f"Display scale for {context!r} must contain three finite numbers in {path}")
        # Vanilla clamps larger display scales to 4; reject values that would
        # silently produce a different size than the generated asset intends.
        if any(value < -4 or value > 4 for value in scale):
            raise ValueError(f"Display scale for {context!r} is outside the vanilla -4..4 range in {path}")


def validate_model(path: Path, models: dict[Path, dict], source: Path) -> int:
    model = models[path]
    validate_display(model, path)
    textures = merged_textures(model, models, path)
    elements = model.get("elements", [])
    if not isinstance(elements, list):
        raise ValueError(f"elements must be a list in {path}")
    face_count = 0
    for element in elements:
        lower, upper = element.get("from"), element.get("to")
        if not isinstance(lower, list) or not isinstance(upper, list) or len(lower) != 3 or len(upper) != 3:
            raise ValueError(f"Invalid cuboid bounds in {path}")
        if any(not isinstance(value, (int, float)) or not math.isfinite(value) for value in lower + upper):
            raise ValueError(f"Non-numeric or non-finite cuboid bounds in {path}")
        if any(lower[axis] > upper[axis] for axis in range(3)):
            raise ValueError(f"Reversed cuboid bounds in {path}")
        if any(value < -16 or value > 32 for value in lower + upper):
            raise ValueError(f"Cuboid outside Minecraft's supported bounds in {path}: {lower}, {upper}")
        rotation = element.get("rotation")
        if rotation is not None:
            if not isinstance(rotation, dict):
                raise ValueError(f"Element rotation must be an object in {path}")
            origin = rotation.get("origin")
            if (not isinstance(origin, list) or len(origin) != 3
                    or any(not isinstance(value, (int, float)) or not math.isfinite(value) for value in origin)):
                raise ValueError(f"Invalid rotation origin in {path}")
            # As in Minecraft, legacy axis/angle takes precedence if both
            # rotation forms are present; x/y/z values are then ignored.
            if "axis" in rotation or "angle" in rotation:
                if rotation.get("axis") not in ("x", "y", "z") or not isinstance(rotation.get("angle"), (int, float)) \
                        or not math.isfinite(rotation["angle"]):
                    raise ValueError(f"Invalid legacy rotation in {path}")
            elif any(axis in rotation for axis in "xyz"):
                if any(not isinstance(rotation[axis], (int, float)) or not math.isfinite(rotation[axis])
                       for axis in "xyz" if axis in rotation):
                    raise ValueError(f"Invalid multi-axis rotation in {path}")
            else:
                raise ValueError(f"Rotation has no supported angle fields in {path}")
        faces = element.get("faces", {})
        if not isinstance(faces, dict):
            raise ValueError(f"faces must be an object in {path}")
        for face_name, face in faces.items():
            face_count += 1
            if face_name not in FACE_NAMES or not isinstance(face, dict):
                raise ValueError(f"Invalid face {face_name!r} in {path}")
            uv = face.get("uv")
            if not isinstance(uv, list) or len(uv) != 4 or any(
                    not isinstance(value, (int, float)) or not math.isfinite(value) for value in uv):
                raise ValueError(f"Invalid UV in {path} face {face_name}")
            if any(value < 0 or value > 16 for value in uv) or uv[0] == uv[2] or uv[1] == uv[3]:
                raise ValueError(f"UV outside the 0..16 model coordinate space in {path} face {face_name}: {uv}")
            variable = face.get("texture")
            if not isinstance(variable, str) or not variable.startswith("#"):
                raise ValueError(f"Face must use a texture variable in {path} face {face_name}")
            texture = textures.get(variable[1:])
            if isinstance(texture, dict):
                texture = texture.get("sprite")
            if not isinstance(texture, str) or texture.startswith("#"):
                raise ValueError(f"Unresolved texture variable {variable} in {path}")
            texture_path = resource_path(texture, "textures").with_suffix(".png")
            # Vanilla textures are supplied by the client, not by this pack.
            if texture_path.parts[1] != "minecraft" and not (source / texture_path).is_file():
                raise ValueError(f"Missing texture {texture} referenced by {path}")
    return face_count


def validate_sounds(source: Path) -> int:
    """Validate custom sound events and their referenced OGG Vorbis files."""
    manifest_path = source / "assets/universalhammer/sounds.json"
    if not manifest_path.is_file():
        return 0
    manifest = load_json(manifest_path)
    if not isinstance(manifest, dict):
        raise ValueError(f"Sound manifest must be an object: {manifest_path}")
    event_count = 0
    for event, definition in manifest.items():
        if not isinstance(event, str) or not event or not isinstance(definition, dict):
            raise ValueError(f"Invalid sound event definition in {manifest_path}")
        sounds = definition.get("sounds")
        if not isinstance(sounds, list) or not sounds:
            raise ValueError(f"Sound event {event!r} has no sounds in {manifest_path}")
        for entry in sounds:
            name = entry if isinstance(entry, str) else entry.get("name") if isinstance(entry, dict) else None
            if not isinstance(name, str) or not name:
                raise ValueError(f"Sound event {event!r} has an invalid sound name in {manifest_path}")
            namespace, separator, sound_path = name.partition(":")
            if not separator:
                namespace, sound_path = "minecraft", name
            if (not namespace or not sound_path or sound_path.startswith("/")
                    or ".." in Path(sound_path).parts):
                raise ValueError(f"Invalid sound location {name!r} in {manifest_path}")
            ogg_path = source / "assets" / namespace / "sounds" / (sound_path + ".ogg")
            if not ogg_path.is_file():
                raise ValueError(f"Missing sound file {name!r} referenced by {event!r}")
            data = ogg_path.read_bytes()
            if not data.startswith(b"OggS") or b"vorbis" not in data[:8192]:
                raise ValueError(f"Sound file is not OGG Vorbis: {ogg_path}")
        event_count += 1
    return event_count


def validate(source: Path, zip_path: Path | None = None) -> None:
    if not source.is_dir():
        raise ValueError(f"Resource-pack source directory not found: {source}")
    json_paths = sorted(path for path in source.rglob("*") if path.suffix in (".json", ".mcmeta"))
    for path in json_paths:
        load_json(path)
    pack_meta = source / "pack.mcmeta"
    if not pack_meta.is_file() or "pack" not in load_json(pack_meta):
        raise ValueError("pack.mcmeta is missing or has no pack object")
    models = {path.relative_to(source): load_json(path) for path in source.rglob("models/**/*.json")}
    face_count = sum(validate_model(path, models, source) for path in models)
    sound_event_count = validate_sounds(source)
    item_count = 0
    for path in sorted(source.rglob("items/*.json")):
        definition = load_json(path)
        model = definition.get("model", {})
        location = model.get("model") if isinstance(model, dict) else None
        if not isinstance(location, str):
            raise ValueError(f"Item definition has no model location: {path}")
        model_path = resource_path(location, "models").with_suffix(".json")
        if model_path.parts[1] != "minecraft" and not (source / model_path).is_file():
            raise ValueError(f"Missing model {location} referenced by {path}")
        item_count += 1
    png_count = 0
    for path in sorted(source.rglob("*.png")):
        png_dimensions(path)
        png_count += 1
    if zip_path is not None:
        source_files = {path.relative_to(source).as_posix(): path for path in source.rglob("*") if path.is_file()}
        with ZipFile(zip_path) as archive:
            if archive.testzip() is not None:
                raise ValueError(f"ZIP CRC failure in {zip_path}")
            names = set(archive.namelist())
            if names != set(source_files):
                raise ValueError(f"ZIP entries differ from source: missing={set(source_files) - names}, extra={names - set(source_files)}")
            for name, path in source_files.items():
                if archive.read(name) != path.read_bytes():
                    raise ValueError(f"ZIP content differs from source: {name}")
    print(f"RESOURCE_PACK_VALID: {len(models)} models, {face_count} faces, {item_count} item definitions, "
          f"{png_count} PNGs, {sound_event_count} sound events")
    if zip_path is not None:
        print(f"ZIP_VALID: {zip_path} ({len(source_files)} files)")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path, default=SOURCE)
    parser.add_argument("--zip", type=Path)
    args = parser.parse_args()
    try:
        validate(args.source, args.zip)
    except (OSError, ValueError, KeyError, IndexError, TypeError) as error:
        print(f"RESOURCE_PACK_INVALID: {error}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
