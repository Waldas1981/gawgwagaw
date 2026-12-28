#!/usr/bin/env python3
"""Run a disposable Paper 26.3 startup/reload and embedded-pack export smoke test.

This script does not claim to prove player abilities, GUI interaction, rendering,
or multiplayer performance.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import shutil
import subprocess
import sys
import time
import urllib.request
from pathlib import Path
from zipfile import ZipFile

API_URL = "https://fill.papermc.io/v3/projects/paper/versions/26.3/builds?channel=STABLE"
USER_AGENT = "UniversalHammer-CI/0.1"
EMBEDDED_PACK = "UniversalHammer-resource-pack.zip"
REQUIRED_PACK_FILES = {
    "pack.mcmeta",
    "assets/universalhammer/items/universal_hammer.json",
    "assets/universalhammer/items/universal_hammer_overcharged.json",
    "assets/universalhammer/items/universal_hammer_admin.json",
    "assets/universalhammer/items/storm_hammer.json",
    "assets/universalhammer/models/item/universal_hammer.json",
    "assets/universalhammer/models/item/storm_hammer.json",
    "assets/universalhammer/models/item/universal_hammer_overcharged.json",
    "assets/universalhammer/models/item/universal_hammer_admin.json",
    "assets/universalhammer/textures/item/universal_hammer.png",
    "assets/universalhammer/textures/item/universal_hammer_overcharged.png",
    "assets/universalhammer/textures/item/universal_hammer_admin.png",
}
REQUIRED_PACK_FILES.update(
    f"assets/universalhammer/textures/item/storm_material_{index}.png" for index in range(1, 14)
)


def request(url: str) -> urllib.request.Request:
    return urllib.request.Request(url, headers={"User-Agent": USER_AGENT})


def stable_server() -> tuple[str, str]:
    with urllib.request.urlopen(request(API_URL), timeout=30) as response:
        builds = json.load(response)
    candidates = [
        build for build in builds
        if build.get("channel") == "STABLE"
        and build.get("downloads", {}).get("server:default", {}).get("url")
    ]
    if not candidates:
        raise RuntimeError("No stable Paper 26.3 server download was returned")
    build = max(candidates, key=lambda item: int(item["id"]))
    download = build["downloads"]["server:default"]
    checksum = download.get("checksums", {}).get("sha256")
    if not checksum:
        raise RuntimeError("Paper download did not include a SHA-256 checksum")
    return download["url"], checksum


def download_server(destination: Path) -> None:
    url, expected = stable_server()
    digest = hashlib.sha256()
    with urllib.request.urlopen(request(url), timeout=60) as response, destination.open("wb") as output:
        while chunk := response.read(1024 * 1024):
            output.write(chunk)
            digest.update(chunk)
    actual = digest.hexdigest()
    if actual != expected:
        raise RuntimeError(f"Paper checksum mismatch: expected {expected}, got {actual}")
    print(f"Downloaded and verified {destination.name} (SHA-256 {actual})")


def log_text(path: Path) -> str:
    return path.read_text(encoding="utf-8", errors="replace") if path.exists() else ""


def read_embedded_pack(plugin_jar: Path) -> bytes:
    with ZipFile(plugin_jar) as plugin:
        if EMBEDDED_PACK not in plugin.namelist():
            raise RuntimeError(f"Plugin JAR does not contain {EMBEDDED_PACK}")
        payload = plugin.read(EMBEDDED_PACK)
    with ZipFile(io.BytesIO(payload)) as pack:
        if pack.testzip() is not None:
            raise RuntimeError("Embedded resource pack has a CRC failure")
        missing = REQUIRED_PACK_FILES - set(pack.namelist())
        if missing:
            raise RuntimeError(f"Embedded resource pack is missing files: {sorted(missing)}")
    return payload


def verify_export(server_dir: Path, expected_pack: bytes) -> None:
    data_folder = server_dir / "plugins" / "UniversalHammer"
    archive_path = data_folder / EMBEDDED_PACK
    root = data_folder / "resource-pack"
    if not archive_path.is_file():
        raise RuntimeError(f"Plugin did not export {archive_path}")
    if archive_path.read_bytes() != expected_pack:
        raise RuntimeError("Exported resource-pack ZIP differs from the ZIP embedded in the plugin JAR")
    with ZipFile(archive_path) as pack:
        files = {name for name in pack.namelist() if not name.endswith("/")}
        for name in files:
            destination = root / name
            if not destination.is_file():
                raise RuntimeError(f"Plugin did not extract {name}")
            if destination.read_bytes() != pack.read(name):
                raise RuntimeError(f"Extracted resource-pack file differs: {name}")
    print(f"EMBEDDED_PACK_EXPORT_OK: {len(files)} files exported from {EMBEDDED_PACK}")


def run_server(server_dir: Path) -> None:
    log_path = server_dir / "server.log"
    with log_path.open("w", encoding="utf-8") as log:
        process = subprocess.Popen(
            ["java", "-Xmx2G", "-jar", "paper.jar", "--nogui"],
            cwd=server_dir,
            stdin=subprocess.PIPE,
            stdout=log,
            stderr=subprocess.STDOUT,
            text=True,
        )
        try:
            deadline = time.time() + 120
            while time.time() < deadline:
                if process.poll() is not None:
                    raise RuntimeError(f"Paper exited during startup with code {process.returncode}")
                text = log_text(log_path)
                if "Universal Hammer enabled" in text and "Done (" in text:
                    break
                time.sleep(1)
            else:
                raise RuntimeError("Timed out waiting for Paper and Universal Hammer startup")

            if process.stdin is None:
                raise RuntimeError("Paper stdin is unavailable")
            process.stdin.write("hammer reload\n")
            process.stdin.flush()
            time.sleep(3)
            process.stdin.write("stop\n")
            process.stdin.flush()
            process.wait(timeout=45)
        finally:
            if process.poll() is None:
                process.kill()
                process.wait(timeout=10)

    text = log_text(log_path)
    plugin_errors = [
        line for line in text.splitlines()
        if ("SEVERE" in line or "Exception" in line)
        and ("UniversalHammer" in line or "universalhammer" in line.lower())
    ]
    if "Universal Hammer enabled" not in text:
        raise RuntimeError("Universal Hammer did not report successful enablement")
    if plugin_errors:
        raise RuntimeError("Plugin-specific server errors: " + " | ".join(plugin_errors))


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--server-dir", type=Path, default=Path("server"))
    parser.add_argument("--plugin-jar", type=Path, required=True)
    args = parser.parse_args()
    if not args.plugin_jar.is_file():
        raise RuntimeError(f"Plugin JAR not found: {args.plugin_jar}")
    args.server_dir.mkdir(parents=True, exist_ok=True)
    (args.server_dir / "plugins").mkdir(exist_ok=True)
    # Do not let files from an earlier run masquerade as a successful export.
    shutil.rmtree(args.server_dir / "plugins" / "UniversalHammer", ignore_errors=True)
    download_server(args.server_dir / "paper.jar")
    shutil.copy2(args.plugin_jar, args.server_dir / "plugins" / "UniversalHammer.jar")
    (args.server_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    try:
        expected_pack = read_embedded_pack(args.plugin_jar)
        run_server(args.server_dir)
        verify_export(args.server_dir, expected_pack)
        print("SERVER_SMOKE_OK: Paper startup, plugin enablement, /hammer reload, and embedded resource-pack export passed")
    except Exception as error:
        print(f"SERVER_SMOKE_FAILED: {error}", file=sys.stderr)
        log_path = args.server_dir / "server.log"
        if log_path.exists():
            print("--- Paper log tail ---", file=sys.stderr)
            print("\n".join(log_path.read_text(encoding="utf-8", errors="replace").splitlines()[-160:]), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
