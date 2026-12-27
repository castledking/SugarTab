"""Gets everything that a client or a server of an old version needs. Runs outside of the sandbox, and starts nothing."""
import hashlib
import json
import os
import shutil
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / ".cache"
TARGETS = json.loads((ROOT / "targets.json").read_text())
LOADER = "0.20.1"


def get(url, sha1=None):
    """The same folders as in the build, so nothing is downloaded twice."""
    file = CACHE / url.split("//", 1)[1].replace(":", "_").replace("?", "_")
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        part = file.with_name(f"{file.name}.{os.getpid()}.part")
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "generic-client"}), timeout=120) as answer:
            part.write_bytes(answer.read())
        part.rename(file)
    if sha1 and hashlib.sha1(file.read_bytes()).hexdigest() != sha1:
        raise SystemExit(f"{file} is not the right file")
    return file


def read(url):
    return json.loads(get(url).read_text())


def maven(name, base):
    group, artifact, version, *more = name.split(":")
    return f"{base.rstrip('/')}/{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}{'-' + more[0] if more else ''}.jar"


def key(name):
    return ":".join(name.split(":")[:2])


def allowed(library):
    result = "rules" not in library
    for rule in library.get("rules", []):
        if rule.get("os", {}).get("name", "linux") == "linux":
            result = rule["action"] == "allow"
    return result


def client(version, loader, out, launcher="fabric-loader", launcher_version=LOADER):
    """What to put behind java. Everything in it is below the cache or the folder that it gets."""
    game = read(TARGETS[version]["json"])
    libraries, natives = {}, out / "natives"
    natives.mkdir()
    for library in filter(allowed, game["libraries"]):
        downloads = library["downloads"]
        if "artifact" in downloads:
            libraries[key(library["name"])] = get(downloads["artifact"]["url"], downloads["artifact"]["sha1"])
        native = library.get("natives", {}).get("linux")
        if native:
            entry = downloads["classifiers"][native.replace("${arch}", "64")]
            with zipfile.ZipFile(get(entry["url"], entry["sha1"])) as file:
                for name in file.namelist():
                    if name.endswith(".so") and "/" not in name:
                        (natives / name).write_bytes(file.read(name))
    jar = get(game["downloads"]["client"]["url"], game["downloads"]["client"]["sha1"])
    arguments, jvm = game.get("minecraftArguments", ""), []
    if loader == "forge":
        forge = TARGETS[version]["loaders"]["forge"]["api"]
        installer = get(forge.replace("-universal.jar", "-installer.jar"))
        with zipfile.ZipFile(installer) as file:
            names = file.namelist()
            profile = json.loads(file.read("version.json" if "version.json" in names else "install_profile.json"))
            profile = profile.get("versionInfo", profile)
            inner = next(name for name in names if name.endswith(".jar") and "/forge-" in "/" + name)
            own = installer.with_name(Path(inner).name)
            if not own.exists():
                own.write_bytes(file.read(inner))
        for library in profile["libraries"]:
            if library["name"].startswith("net.minecraftforge:forge:"):
                libraries[key(library["name"])] = own
            # The 1.7.2 installer repeats the vanilla native classifiers already extracted above.
            elif library.get("clientreq", True) and allowed(library) and "natives" not in library:
                artifact = library.get("downloads", {}).get("artifact")
                libraries[key(library["name"])] = get(artifact["url"], artifact["sha1"]) if artifact else forge_library(library)
        main, arguments = profile["mainClass"], profile["minecraftArguments"]
    else:
        # Mojang calls the initial release 1.0, Ornithe publishes its mappings as 1.0.0.
        ornithe = TARGETS[version]["feather"].split("+")[0]
        base = f"https://meta.ornithemc.net/v3/versions/gen2/{launcher}/{ornithe}/{launcher_version}/profile/json" if loader == "ornithe" else f"https://meta.legacyfabric.net/v2/versions/loader/{version}/{launcher_version}/profile/json"
        if loader == "babric":
            base = f"https://meta.babric.glass-launcher.net/v2/versions/loader/{version}/{launcher_version}/profile/json"
        profile = read(base)
        if version.startswith("b") or game["assets"] == "pre-1.6":
            # The obsolete LaunchWrapper came with its own ASM. Knot brings both already.
            for name in ("org.ow2.asm:asm-all", "net.minecraft:launchwrapper"):
                libraries.pop(name, None)
            arguments = "--username ${auth_player_name} --session ${auth_session} --gameDir ${game_directory} --assetsDir ${game_assets}"
        for library in profile["libraries"]:
            if "natives" in library:
                entry = library["downloads"]["classifiers"]["natives-linux"]
                with zipfile.ZipFile(get(entry["url"], entry["sha1"])) as file:
                    for name in file.namelist():
                        if name.endswith(".so") and "/" not in name:
                            (natives / name).write_bytes(file.read(name))
                continue
            if library.get("name", "").count(":") >= 2 and "url" in library and allowed(library):
                libraries[key(library["name"])] = get(maven(library["name"], library["url"]), library.get("sha1"))
        main, jvm = profile["mainClass"], profile.get("arguments", {}).get("jvm", [])
        if loader == "babric":
            jvm = ["-Dfabric.gameVersion=" + version, "-Dfabric.fixPackageAccess=true"]
            libraries["failureaccess"] = get(maven("com.google.guava:failureaccess:1.0.1", "https://libraries.minecraft.net"))
    return dict(main=main, arguments=arguments, jvm=jvm, natives=str(natives), assets=game["assets"], version=version,
                classpath=[str(path) for path in [*libraries.values(), jar]])


def forge_library(library):
    """Old installers know several places."""
    for base in (library.get("url", "https://libraries.minecraft.net/"), "https://maven.minecraftforge.net/", "https://repo1.maven.org/maven2/"):
        try:
            return get(maven(library["name"], base.replace("http://", "https://")))
        except urllib.error.HTTPError:
            continue
    raise SystemExit("Nobody has " + library["name"])


def vanilla_server(version):
    """From Mojang, or the original from an archive when they don't offer it anymore. A few were never archived, so servers.json has one that speaks the same protocol."""
    server = read(TARGETS[version]["json"])["downloads"].get("server") or json.loads((ROOT / "lab/servers.json").read_text())[version]
    return get(server["url"], server["sha1"])


def java8():
    """A copy, as the original belongs to a launcher that may be running."""
    java = CACHE / "java8"
    if not java.exists():
        found = sorted(Path.home().glob(".local/share/betacraft2/java/1.8.0*linux")) or sorted(Path("/usr/lib/jvm").glob("java-8-*"))
        if not found:
            raise SystemExit("Put a Java 8 into " + str(java))
        shutil.copytree(found[0], java, symlinks=True)
    return java
