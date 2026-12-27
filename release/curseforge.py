#!/usr/bin/env python3
"""Puts the jars of build/mods on CurseForge, one file for each loader.

    python3 release/curseforge.py <token file>                          shows what it would do
    python3 release/curseforge.py <token file> --publish <loader>...    does it for these loaders

CurseForge has no way to ask what is there already, so name only loaders that are missing. Tokens are made at
https://legacy.curseforge.com/account/api-tokens
"""
import json
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
API, PROJECT = "https://minecraft.curseforge.com/api", 1907543
# How people write the loaders. Those that CurseForge doesn't have run on Fabric Loader, which is how it shows other mods for them.
# The plugin for servers is missing, as mods and plugins are different kinds of projects there.
NAMES = {"ornithe": "Ornithe", "quilt": "Quilt", "legacy-fabric": "Legacy Fabric", "babric": "Babric", "forge": "Forge"}


def ask(path, token, body=None, kind=None):
    headers = {"User-Agent": "SugarTab-release", "X-Api-Token": token, **({"Content-Type": kind} if kind else {})}
    try:
        with urllib.request.urlopen(urllib.request.Request(API + path, data=body, headers=headers), timeout=300) as answer:
            return json.load(answer)
    except urllib.error.HTTPError as e:
        raise SystemExit(f"CurseForge refused {path}: {e.code} {e.read().decode(errors='replace')[:500]}")


def main():
    if len(sys.argv) < 2 or sys.argv[2:3] not in ([], ["--publish"]):
        raise SystemExit(__doc__)
    token, publish = Path(sys.argv[1]).read_text().strip(), sys.argv[3:]
    if set(publish) - set(NAMES):
        raise SystemExit(f"Loaders are {', '.join(NAMES)}")
    kinds = {kind["id"]: kind["slug"] for kind in ask("/game/version-types", token)}
    games, others = {}, {}
    for version in ask("/game/versions", token):
        kind = kinds.get(version["gameVersionTypeID"], "")  # Bukkit has its own 1.8.9
        (games if kind.startswith("minecraft") else others if kind in ("modloader", "environment") else {})[version["name"].lower()] = version["id"]
    for entry in json.loads((ROOT / "build/release.json").read_text()):
        if entry["loader"] not in NAMES:
            continue
        jar, name = ROOT / "build/mods" / entry["file"], NAMES[entry["loader"]]
        ids, unknown = [], []
        for version in entry["game_versions"]:
            found = games.get(version.lower()) or games.get("beta " + version[1:].lower() if version.startswith("b") else version + ".0")
            ids.append(found) if found else unknown.append(version)
        loader = name if name.lower() in others else "Fabric"
        ids += [others[loader.lower()], *([others["client"]] if "client" in others else [])]
        print(f"{entry['version']}: {jar.name}, {jar.stat().st_size // 1024} KB, as {loader}, {len(entry['game_versions']) - len(unknown)} versions" + (f", CurseForge doesn't have {', '.join(unknown)}" if unknown else ""))
        if entry["loader"] not in publish:
            continue
        number = entry["version"].split("+")[0]
        changes = ROOT / "release" / f"{number}.md"
        data = {"displayName": f"SugarTab {number} for {name}", "changelog": changes.read_text() if changes.exists() else "", "changelogType": "markdown", "gameVersions": ids, "releaseType": "release"}
        line = uuid.uuid4().hex
        body = (f'--{line}\r\nContent-Disposition: form-data; name="metadata"\r\nContent-Type: application/json\r\n\r\n{json.dumps(data)}\r\n'
                f'--{line}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\nContent-Type: application/java-archive\r\n\r\n').encode() + jar.read_bytes() + f"\r\n--{line}--\r\n".encode()
        print("  uploaded as", ask(f"/projects/{PROJECT}/upload-file", token, body, f"multipart/form-data; boundary={line}")["id"])


if __name__ == "__main__":
    main()
