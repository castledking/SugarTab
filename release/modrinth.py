#!/usr/bin/env python3
"""Puts the jars of build/mods on Modrinth, one version for each loader.

    python3 release/modrinth.py                      shows what it would do
    python3 release/modrinth.py --publish <file>     does it, with the token in that file

Versions that are there already are left alone, so it can run again after a problem.
"""
import hashlib
import json
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
API, PROJECT = "https://api.modrinth.com/v2", "PNXpecx6"
# How the loaders are called there, and how people write them
NAMES = {"ornithe": "Ornithe", "quilt": "Quilt", "legacy-fabric": "Legacy Fabric", "babric": "Babric", "forge": "Forge", "bukkit": "Bukkit, server companion"}


def ask(path, token=None, body=None, kind=None):
    headers = {"User-Agent": "SugarTab-release", **({"Authorization": token} if token else {}), **({"Content-Type": kind} if kind else {})}
    with urllib.request.urlopen(urllib.request.Request(API + path, data=body, headers=headers), timeout=300) as answer:
        return json.load(answer)


def main():
    token = Path(sys.argv[2]).read_text().strip() if sys.argv[1:2] == ["--publish"] else None
    known = {version["version"] for version in ask("/tag/game_version")}
    loaders = {loader["name"] for loader in ask("/tag/loader")}
    there = {version["version_number"] for version in ask(f"/project/{PROJECT}/version", token)}
    for entry in json.loads((ROOT / "build/release.json").read_text()):
        jar = ROOT / "build/mods" / entry["file"]
        unknown = [version for version in entry["game_versions"] if version not in known]
        if unknown or entry["loader"] not in loaders:
            raise SystemExit(f"Modrinth doesn't know {unknown or entry['loader']}")
        versions = entry["game_versions"]
        print(f"{entry['version']}: {jar.name}, {jar.stat().st_size // 1024} KB, {entry['loader']}, {len(versions)} versions from {versions[0]} to {versions[-1]}" + (", is there already" if entry["version"] in there else ""))
        if token is None or entry["version"] in there:
            continue
        number = entry["version"].split("+")[0]
        changes = ROOT / "release" / f"{number}.md"
        data = {"project_id": PROJECT, "version_number": entry["version"], "name": f"SugarTab {number} for {NAMES[entry['loader']]}", "changelog": changes.read_text() if changes.exists() else "",
                "loaders": [entry["loader"]], "game_versions": versions, "version_type": "release", "featured": False, "dependencies": [], "file_parts": ["jar"], "primary_file": "jar"}
        line = uuid.uuid4().hex
        body = (f'--{line}\r\nContent-Disposition: form-data; name="data"\r\nContent-Type: application/json\r\n\r\n{json.dumps(data)}\r\n'
                f'--{line}\r\nContent-Disposition: form-data; name="jar"; filename="{jar.name}"\r\nContent-Type: application/java-archive\r\n\r\n').encode() + jar.read_bytes() + f"\r\n--{line}--\r\n".encode()
        try:
            made = ask("/version", token, body, f"multipart/form-data; boundary={line}")
        except urllib.error.HTTPError as e:
            raise SystemExit(f"Modrinth refused {entry['version']}: {e.code} {e.read().decode(errors='replace')[:500]}")
        assert made["files"][0]["hashes"]["sha512"] == hashlib.sha512(jar.read_bytes()).hexdigest(), "another file arrived"
        print("  published as", made["id"])


if __name__ == "__main__":
    main()
