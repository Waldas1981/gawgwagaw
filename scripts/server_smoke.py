#!/usr/bin/env python3
"""Run a disposable Paper 26.3 initialization/reload smoke test.

This script intentionally tests server startup only. It does not claim to prove
player abilities, GUI interaction, rendering, or multiplayer performance.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

API_URL = "https://fill.papermc.io/v3/projects/paper/versions/26.3/builds?channel=STABLE"
USER_AGENT = "UniversalHammer-CI/0.1"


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
    print("SERVER_SMOKE_OK: Paper startup, plugin enablement, and /hammer reload passed")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--server-dir", type=Path, default=Path("server"))
    parser.add_argument("--plugin-jar", type=Path, required=True)
    args = parser.parse_args()
    if not args.plugin_jar.is_file():
        raise RuntimeError(f"Plugin JAR not found: {args.plugin_jar}")
    args.server_dir.mkdir(parents=True, exist_ok=True)
    (args.server_dir / "plugins").mkdir(exist_ok=True)
    download_server(args.server_dir / "paper.jar")
    shutil.copy2(args.plugin_jar, args.server_dir / "plugins" / "UniversalHammer.jar")
    (args.server_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    try:
        run_server(args.server_dir)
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
