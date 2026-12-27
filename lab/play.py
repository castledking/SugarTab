#!/usr/bin/env python3
"""Plays an old version of the game with SugarTab, with a real client, a real server and a real keyboard as far as X11 can tell.

    python3 lab/play.py <eula.txt> <new folder> <version> <loader> [--server vanilla]

Everything runs in a sandbox without a network. The folder has the pictures and logs afterwards. The last line is PASS, or
FAIL and what was wrong. result.json distinguishes booted, connected, fixture and works.
"""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
NAME = "Tester"


class Child:
    def __init__(self, name, command, folder, env=None):
        self.name, self.lines = name, []
        self.process = subprocess.Popen([str(part) for part in command], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace", cwd=folder, env={**os.environ, **(env or {})})
        threading.Thread(target=self.read, daemon=True).start()

    def read(self):
        with open(f"/lab/{self.name}.log", "w") as log:
            for line in self.process.stdout:
                log.write(line)
                log.flush()
                self.lines.append(line)

    def say(self, line):
        self.process.stdin.write(line + "\n")
        self.process.stdin.flush()

    def wait(self, pattern, seconds, start=0):
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            for line in self.lines[start:]:
                if re.search(pattern, line):
                    return line
            if self.process.poll() is not None:
                break
            time.sleep(.05)
        raise Wrong(f"{self.name} never said {pattern}: " + "".join(self.lines[-12:]))


class Wrong(Exception):
    pass


class Client(Child):
    def __init__(self, plan, port, name="client"):
        self.folder = Path("/lab") / name
        self.folder.mkdir()
        (self.folder / "options.txt").write_text("lang:en_US\nguiScale:2\nfullscreen:false\nmaxFps:60\nrenderDistance:3\nfancyGraphics:false\nao:0\nsoundCategory_master:0.0\ntutorialStep:none\npauseOnLostFocus:false\nsnooperEnabled:false\n")
        (self.folder / "mods").mkdir()
        shutil.copyfile(plan["mod"], self.folder / "mods" / "sugartab.jar")
        for other in plan["others"]:
            shutil.copy(other, self.folder / "mods")
        self.state_file, self.pictures = Path(f"/lab/{name}.state"), 0
        values = {"auth_player_name": NAME, "version_name": plan["version"], "game_directory": self.folder, "assets_root": self.folder / "assets", "assets_index_name": plan["assets"], "auth_uuid": "0" * 32,
                  "auth_access_token": "0", "user_properties": "{}", "user_type": "legacy", "version_type": "release", "auth_session": "0", "game_assets": self.folder / "assets"}
        arguments = [re.sub(r"\$\{(\w+)\}", lambda found: str(values[found[1]]), part) for part in plan["arguments"].split()]
        connect = ["--width", "854", "--height", "480", *(["--server", "127.0.0.1", "--port", str(port)] if port else [])]
        jvm = ["-Djava.util.Arrays.useLegacyMergeSort=true", *plan["jvm"]]  # Beta can crash without it when it sorts chunks. Launchers set it too
        if plan.get("old"):  # knows only the folder of the default launcher
            connect = ["127.0.0.1", str(port)] if port else []
            home = Path(f"/lab/{name}-home")
            home.mkdir()
            (home / ".minecraft").symlink_to(self.folder)
            (self.folder / "lib").symlink_to("/lab/lib")
            jvm.append(f"-Duser.home={home}")
        super().__init__(name, ["/java/bin/java", "-Xmx1200M", f"-Djava.library.path={plan['natives']}", f"-Dsugartab.debug={self.state_file}", *jvm, "-cp", os.pathsep.join(plan["classpath"]), plan["main"],
                                *arguments, *connect], self.folder,
                         {"DISPLAY": ":9", "LIBGL_ALWAYS_SOFTWARE": "1", "ALSOFT_DRIVERS": "null", "LP_NUM_THREADS": "4"})

    def state(self):
        state = {"list": [], "help": []}
        try:
            lines = self.state_file.read_text().splitlines()
        except FileNotFoundError:
            return {}
        for line in lines:
            if line.startswith("- "):
                state["list"].append(line[2:].split(" (")[0])
                state.setdefault("tooltips", {})[state["list"][-1]] = line[2:].partition(" (")[2].rstrip(")")
            else:
                key, _, value = line.partition("=")
                state[key] = [*state["help"], value] if key == "help" else value
        return state

    def expect(self, what, test, seconds=8):
        end = time.monotonic() + seconds
        while True:
            state = self.state()
            try:
                if state and test(state):
                    return state
            except (KeyError, IndexError):
                pass
            if self.process.poll() is not None:
                raise Wrong("The client stopped: " + "".join(self.lines[-25:]))
            if time.monotonic() > end:
                self.picture("wrong")
                raise Wrong(f"{what}, but: {state}")
            time.sleep(.03)

    def x(self, *arguments):
        subprocess.run(["xdotool", *map(str, arguments)], check=True, env={**os.environ, "DISPLAY": ":9"}, stdout=subprocess.DEVNULL)

    def focus(self):
        found = subprocess.run(["xdotool", "search", "--onlyvisible", "--name", "Minecraft"], env={**os.environ, "DISPLAY": ":9"}, capture_output=True, text=True).stdout.split()
        if found:
            self.x("windowfocus", found[-1])
        return bool(found)

    def keys(self, *names):
        for name in names:
            self.x("key", "--delay", 60, name)
            time.sleep(.08)

    def type(self, text):
        self.x("type", "--delay", 60, text)

    def point(self, x, y):
        self.x("mousemove", x * 2, y * 2)
        self.expect(f"The mouse is at {x}, {y}", lambda s: s["place"].split(",")[4:] == [str(x), str(y)])

    def picture(self, what):
        self.pictures += 1
        subprocess.run(["import", "-window", "root", f"/lab/{self.name}-{self.pictures:02}-{what}.png"], env={**os.environ, "DISPLAY": ":9"}, stderr=subprocess.DEVNULL)

    def chat(self, text="", key="t"):
        """Opens a new chat with this text."""
        for _ in range(3):  # the first Escape may only close the list
            before = self.state()
            if before.get("chat") != "open":
                break
            self.keys("Escape")
            self.expect("Escape closes the list or the chat", lambda s: s["chat"] != "open" or s["open"] != before["open"])
        self.keys(key)
        try:
            self.expect("The chat is open", lambda s: s["chat"] == "open", 3)
        except Wrong:  # before 1.3 the game pauses when the window wasn't focused in time
            if not self.focus():
                raise
            self.keys("Escape", key)
            self.expect("The chat is open", lambda s: s["chat"] == "open")
        if text:
            self.type(text)


def play(client, server, say, steps, classic=None):
    """What a player does with it. say has the lines that the server writes."""
    def step(name):
        steps.append(name)
        print(f"{time.monotonic() - begun:4.0f} s {name}", flush=True)

    # Vanilla 1.3 has /give and /gamemode, but /gamerule arrived in 1.4.
    prefix, other = ("/g", "give") if classic and classic.startswith("1.3.") else ("/gam", "gamerule")
    client.chat(prefix)
    state = client.expect("The list has the commands of the server", lambda s: s["open"] == "true" and s["list"][:2] == ["gamemode", other] and s["server"] == "true")
    client.picture("list")
    step("opens a list while typing")
    client.keys("Tab")
    client.expect("Tab completes", lambda s: s["text"] == "/gamemode")
    client.keys("Tab")
    client.expect("Tab goes on", lambda s: s["text"] == "/" + other)
    client.keys("shift+Tab")
    client.expect("Shift and Tab go back", lambda s: s["text"] == "/gamemode" and s["cursor"] == "9")
    step("Tab and Shift+Tab go around")
    client.type(" ")
    client.expect("The list has the arguments", lambda s: s["open"] == "true" and "creative" in s["list"])
    client.keys("Down", "Down")
    client.expect("Down selects", lambda s: s["selected"] == "2")
    client.keys("Up", "Up", "Up")
    state = client.expect("Up goes around", lambda s: int(s["selected"]) == len(s["list"]) - 1)
    client.picture("arguments")
    step("arrows select")
    client.type("cr")
    client.expect("Typing makes the list shorter", lambda s: s["list"] == ["creative"])
    client.keys("Tab")
    client.type(f" {NAME[:2]}")
    client.expect("Names", lambda s: s["list"] == [NAME] and s["text"].startswith("/gamemode creative"))
    client.picture("ghost")
    client.keys("Tab")
    client.expect("The whole command", lambda s: s["text"] == f"/gamemode creative {NAME}")
    before = len(server.lines)
    client.keys("Return")
    server.wait(say["creative"], 10, before)
    step("the server gets the finished command")

    client.chat(prefix)
    state = client.expect("The list is on the screen", lambda s: s["list"] == ["gamemode", other] and s["place"].split(",")[3] == "2")
    left, top, width, lines = map(int, state["place"].split(",")[:4])
    client.point(left + 10, top + 6)
    client.point(left + 10, top + 18)
    client.expect("The mouse selects", lambda s: s["selected"] == "1")
    client.x("click", 1)
    client.expect("A click completes", lambda s: s["text"] == "/" + other)
    step("the mouse selects")
    if classic:
        # Through 1.7 there are fewer rules than visible rows. Scroll the command list instead.
        client.chat("/")
    else:
        client.type(" ")
    state = client.expect("A long list", lambda s: s["open"] == "true" and len(s["list"]) > 12)
    left, top, width, lines = map(int, client.expect("Drawn", lambda s: int(s["place"].split(",")[2]) > 0)["place"].split(",")[:4])
    client.point(left + 5, top + 6)
    for _ in range(3):
        client.x("click", 5)
        time.sleep(.1)
    client.expect("The wheel scrolls", lambda s: int(s["selected"]) >= 3)
    client.picture("scrolled")
    client.keys("Escape")
    client.expect("Escape closes only the list", lambda s: s["open"] == "false" and s["chat"] == "open")
    client.keys("Escape")
    client.expect("Escape closes the chat", lambda s: s["chat"] == "closed")
    step("wheel and Escape")

    client.chat(f"hi {NAME[:3].lower()}")
    client.keys("Tab")
    client.expect("Names in normal chat", lambda s: s["text"] == f"hi {NAME}")
    before = len(server.lines)
    client.keys("Return")
    server.wait(f"<{NAME}> hi {NAME}", 10, before)
    step("names in normal chat")

    client.chat()
    client.keys("Up", "Up")
    client.expect("The history", lambda s: s["text"] == f"/gamemode creative {NAME}" and s["open"] == "false")
    step("the history still works")

    client.chat("/sugartab enabled f")
    client.expect("The settings", lambda s: s["list"] == ["false"])
    client.keys("Tab", "Return")
    client.expect("Closed", lambda s: s["chat"] == "closed")
    client.chat("/gamem")
    time.sleep(1)
    client.expect("No list when it is off", lambda s: s["open"] == "false" and s["text"] == "/gamem")
    client.keys("Tab")
    client.expect("The game completes on its own", lambda s: s["text"] == "/gamemode")
    client.picture("off")
    client.keys("Escape")
    client.chat("/sugartab enabled true")
    client.keys("Return")
    client.chat("/gamem")
    client.expect("On again", lambda s: s["open"] == "true" and s["list"] == ["gamemode"])
    client.keys("Escape", "Escape")
    if any("sugartab" in line.lower() for line in server.lines):
        raise Wrong("The server saw something about SugarTab")
    step("nothing is left when it is off")


def beta(client, server, steps, fixture=False):
    client.chat("/sugar")
    client.expect("Local command", lambda s: s["list"] == ["sugartab"] and s["tree"] == "false")
    client.keys("Tab")
    client.type(" en")
    client.expect("Local option", lambda s: "enabled" in s["list"])
    client.picture("local")
    client.keys("Tab")
    client.type(" ")
    client.keys("Down", "Tab")
    client.expect("Cycling", lambda s: s["text"].startswith("/sugartab enabled ") and s["text"].split()[-1] in ("true", "false"))
    steps.append("local command, arguments and keys")
    if fixture:
        client.chat("hi Lab")
        client.keys("Tab")
        client.expect("Tab list name", lambda s: s["text"] == "hi LabPlayer")
        steps.append("another name from the fixture's tab list")
    client.chat("hi Te")
    client.keys("Tab")
    client.expect("Known player", lambda s: s["text"] == "hi Tester")
    client.picture("name")
    client.keys("Return")
    server.wait("hi Tester", 8)
    steps.append("player name and ordinary chat")
    client.chat("/help")
    client.keys("Return")
    client.chat("/he")
    client.expect("Used command", lambda s: "help" in s["list"])
    client.picture("history")
    steps.append("command history")

    client.chat("/sugartab ")
    state = client.expect("The list is on the screen", lambda s: s["open"] == "true" and len(s["list"]) > 12 and int(s["place"].split(",")[2]) > 0)
    left, top = map(int, state["place"].split(",")[:2])
    client.point(left + 10, top + 6)
    client.point(left + 10, top + 18)
    client.expect("The mouse selects", lambda s: s["selected"] == "1")
    for _ in range(3):
        client.x("click", 5)
        time.sleep(.1)
    state = client.expect("The wheel scrolls", lambda s: s["selected"] == "3")
    client.picture("scrolled")
    client.x("click", 1)
    client.expect("A click takes the second visible row", lambda s: s["text"] == "/sugartab " + state["list"][4])
    steps.append("mouse and wheel")
    client.chat("/sug")
    client.expect("The list before Escape", lambda s: s["open"] == "true")
    client.keys("Escape")
    client.expect("Escape closes only the list", lambda s: s["open"] == "false" and s["chat"] == "open")
    client.keys("Escape")
    client.expect("Escape closes the chat", lambda s: s["chat"] == "closed")
    steps.append("Escape")

    client.chat("/sugartab enabled false")
    client.keys("Return")
    client.expect("Closed", lambda s: s["chat"] == "closed")
    client.chat("/sug")
    time.sleep(1)
    client.expect("No list when it is off", lambda s: s["open"] == "false" and s["text"] == "/sug")
    client.picture("off")
    client.keys("Escape")
    client.chat("/sugartab enabled true")
    client.keys("Return")
    client.chat("/sug")
    client.expect("On again", lambda s: s["list"] == ["sugartab"])
    client.keys("Escape", "Escape")
    steps.append("off and on")
    if Path("/lab/server/plugins/SugarTabBeta.jar").exists():
        client.chat("/stsync 1")
        client.keys("Return")
        server.wait("issued server command: /stsync 1", 8)
        time.sleep(.5)
        client.chat("/tabc")
        client.expect("Companion alias", lambda s: s["list"] == ["tabcommands"])
        client.picture("companion")
        steps.append("opt-in companion sync")


def install_probe(base, out, server):
    classes = out / "probe"
    classes.mkdir()
    libraries = os.pathsep.join(map(str, sorted((base / "libraries").rglob("*.jar"))))
    subprocess.run(["javac", "--release", "25", "-proc:none", "-cp", libraries, "-d", classes, HERE / "Commands.java"], check=True)
    (classes / "plugin.yml").write_text("""name: SugarTabProbe
version: '1'
main: lab.Commands
api-version: '26.4.1'
folia-supported: true
commands:
  labwarp:
    description: Visit a test warp
    aliases: [labgo]
  labprivate:
    description: Never displayed
""")
    subprocess.run(["jar", "--create", "--file", server / "plugins/SugarTabProbe.jar", "-C", classes, "."], check=True)


def enhanced(client, server, steps, permissions=False):
    client.expect("Sugarcane sent a command tree", lambda s: s["tree"] == "true", 20)
    client.chat("/labpr")
    client.expect("Plugin-hidden command stays hidden", lambda s: s["server"] == "true" and not s["list"])
    client.chat("/labprivate ")
    client.expect("Hidden plugin arguments", lambda s: s["server"] == "true" and not s["list"] and s["errorAt"] == "1")
    client.chat("/labwa")
    client.expect("Bukkit description", lambda s: s["tooltips"].get("labwarp") == "Visit a test warp" and s["server"] == "true")
    client.picture("description")
    client.chat("/labgo h")
    client.expect("Plugin arguments on the player region", lambda s: s["list"] == ["harbor", "hill"])
    client.picture("warps")
    steps.append("command hiding, description, Bukkit alias and region-owned provider")
    client.chat("/gamem")
    client.expect("No gamemode before op", lambda s: s["server"] == "true" and not s["list"])
    if permissions:
        node = "lp user " + NAME + " permission set minecraft.command.gamemode "
        server.say(node + "true")
        client.expect("Granted through LuckPerms", lambda s: "gamemode" in s["list"], 15)
        server.say(node + "false")
        client.expect("Revoked through LuckPerms", lambda s: not s["list"] and s["server"] == "true", 15)
        server.say("lp user " + NAME + " permission unset minecraft.command.gamemode")
        server.wait("Unset minecraft.command.gamemode", 10)
        steps.append("live LuckPerms grant and explicit denial")
    server.say("op " + NAME)
    client.expect("The open list updates on op", lambda s: "gamemode" in s["list"], 15)
    client.picture("op")
    steps.append("permission grant")
    client.keys("Tab")
    client.type(" cr")
    client.expect("Mode", lambda s: "creative" in s["list"])
    client.keys("Tab")
    client.type(" Te")
    client.expect("Online player", lambda s: NAME in s["list"] and s["server"] == "true")
    client.picture("player")
    client.keys("Tab")
    client.expect("Command", lambda s: s["text"] == "/gamemode creative " + NAME)
    start = len(server.lines)
    client.keys("Return")
    server.wait("issued server command: /gamemode creative " + NAME, 10, start)
    steps.append("dynamic player and completed command")
    client.chat("/give Tester sto")
    client.expect("Item", lambda s: any(x.split(":")[-1] == "stone" for x in s["list"]))
    client.picture("item")
    client.chat("/give Tester stone 0")
    client.expect("Number error", lambda s: int(s["errorAt"]) == 19 and s["error"])
    client.picture("error")
    steps.append("item and authoritative error")
    client.chat("/gamem")
    client.expect("Operator command", lambda s: "gamemode" in s["list"] and s["server"] == "true")
    server.say("deop " + NAME)
    client.expect("Permission withdrawn while typing", lambda s: not s["list"] and s["server"] == "true", 15)
    client.chat("/gamemode cr")
    client.expect("Arguments hidden", lambda s: s["server"] == "true" and not s["list"] and s["errorAt"] == "1")
    client.picture("deop")
    steps.append("permission withdrawal and hidden arguments")


def inside(plan):
    result, steps = {"reached": "nothing"}, []
    children = []
    try:
        folder = Path("/lab/server")
        fixture = plan["server"] and plan["server"].get("fixture")
        if fixture:
            server = Child("server", ["/usr/bin/python3", "-Bu", "early.py", fixture], folder)
            children.append(server)
            server.wait("Early fixture ready", 5)
        elif plan["server"]:
            launch = plan["server"].get("launch") or ["-jar", plan["server"]["jar"]]
            server = Child("server", [*plan["server"]["java"], "-Xmx2G", *launch, "nogui"], folder)
            children.append(server)
            server.wait(r"Done \(|For help, type", 90)
        children.append(subprocess.Popen(["Xvfb", ":9", "-screen", "0", "854x480x24", "-nolisten", "tcp"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL))
        time.sleep(1)
        client = Client(plan["client"], 25565 if plan["server"] else None)
        children.append(client)
        client.expect("The game started with the mod", lambda s: "level" in s, 120)
        result["reached"] = "booted"
        client.focus()  # without it, versions before 1.3 pause as soon as they are in the world
        print(f"{time.monotonic() - begun:4.0f} s started", flush=True)
        if not plan["server"]:
            client.picture("booted")
            print("BOOTED (client only)", flush=True)
            return
        client.expect("The game is on the server", lambda s: s["connected"] == "true", 60)
        result["reached"] = "connected"
        time.sleep(3)
        client.focus()
        if plan["server"].get("beta"):
            if plan["server"].get("permissions"):
                client.chat("/stsync 2")
                client.keys("Return")
                time.sleep(1)
                name, node = plan["server"]["command"]  # one that was never typed, because the client remembers those
                client.chat("/" + name[:3])
                client.expect("Live command", lambda s: name in s["list"])
                client.picture("allowed")
                server.say(f"lp user Tester permission set {node} false")
                client.expect("Live denial", lambda s: not s["list"] and s["text"] == "/" + name[:3], 12)
                client.picture("denied")
                server.say(f"lp user Tester permission unset {node}")
                client.expect("Fallback restored", lambda s: name in s["list"], 12)
                steps.append("live Beta label import, withdrawal and fallback restoration")
            else:
                beta(client, server, steps, fixture)
        elif plan["server"].get("enhanced"):
            enhanced(client, server, steps, plan["server"].get("permissions"))
        else:
            server.say("op " + NAME)
            time.sleep(1)
            play(client, server, {"creative": rf"{NAME}: Set (own|{NAME}'s) game mode"}, steps, plan["server"].get("classic"))
        crashes = [line for line in client.lines if re.search(r"codes\.castled\.sugartab\.|codes/castled/sugartab/|\[SugarTab\]|sugartab\.mixins", line)]
        if crashes:
            raise Wrong("".join(crashes))
        result["reached"] = "fixture" if fixture else "works"
        print("PASS (client with protocol fixture)" if fixture else "PASS", flush=True)
    except Wrong as e:
        result["wrong"] = str(e)
        print("FAIL", e, flush=True)
    finally:
        for child in children:
            process = child.process if isinstance(child, Child) else child
            process.kill()
        result["steps"] = steps
        Path("/lab/result.json").write_text(json.dumps(result, indent=1))
    sys.exit("wrong" in result)


def main():
    if sys.argv[1] == "--inside":
        return inside(json.loads(Path("/lab/plan.json").read_text()))
    import parts
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("eula", type=lambda p: Path(p).resolve(), help="an accepted eula.txt")
    parser.add_argument("out", type=lambda p: Path(p).resolve())
    parser.add_argument("version", choices=parts.TARGETS)
    parser.add_argument("loader", choices=sorted({loader for target in parts.TARGETS.values() for loader in target["loaders"]}))
    parser.add_argument("--server", default="vanilla", help="vanilla, a pre-1.3 server jar, or a directory with a Sugarcane server.jar, cache and Via plugins")
    parser.add_argument("--launcher", help="fabric-loader:<release> or quilt-loader:<release>, instead of the usual one")
    parser.add_argument("--java", type=lambda p: Path(p).resolve(), help="a folder with another Java for the client")
    parser.add_argument("--boot-only", action="store_true", help="check only that the client starts with the mod, without a server or gameplay assertions")
    parser.add_argument("--permissions", nargs="?", const=True, help="exercise /lp grants on a server with LuckPerms installed. With --companion: a plugins folder with SugarPerms and its downloaded libraries")
    parser.add_argument("--companion", type=Path, help="SugarTabBeta plugin jar for the native Beta test")
    args = parser.parse_args()
    args.out.mkdir(parents=True)
    mod = next(iter(sorted((parts.ROOT / "build/mods").glob(f"*+{args.loader}.jar"))), None)
    if mod is None:
        raise SystemExit("Build the mods first")
    server = args.out / "server"
    server.mkdir()
    shutil.copyfile(args.eula, server / "eula.txt")
    (server / "server.properties").write_text("online-mode=false\nserver-ip=127.0.0.1\nlevel-type=FLAT\nspawn-monsters=false\nspawn-animals=false\nspawn-npcs=false\nview-distance=3\nspawn-protection=0\ngenerate-structures=false\nmax-tick-time=-1\n")
    if args.version == "1.0":  # this server crashes without them
        settings = server / "server.properties"
        settings.write_text(settings.read_text().replace("generate-structures=false\n", "level-seed=1\n"))  # and in some worlds
    if args.boot_only:
        backend = None
    elif args.server == "fixture":
        import early
        if args.version not in early.PROTOCOL or args.permissions or args.companion:
            raise SystemExit("The fixture only tests 1.0–1.2.3 clients without plugins")
        shutil.copyfile(HERE / "early.py", server / "early.py")
        backend = dict(beta=True, fixture=args.version)
    elif args.version.startswith("b") and args.permissions and not args.companion:
        base = Path(args.server)
        for directory in ("mods", "libs"):
            shutil.copytree(base / directory, server / directory)
        config = Path("config/sugarperms")
        shutil.copytree(base / config / "libs", server / config / "libs")
        shutil.copyfile(base / config / "commands.properties", server / config / "commands.properties")
        shutil.copyfile(base / "BetaServer.jar", server / "BetaServer.jar")
        with (server / "server.properties").open("a") as settings:
            settings.write("allow-nether=false\nserver-port=25565\n")
        backend = dict(java=[os.environ["JAVA_HOME"] + "/bin/java"], beta=True, permissions=True,
                       command=["whoami", "retrocommands.command.whoami"], launch=["-cp", "libs/*:BetaServer.jar", "net.fabricmc.loader.impl.launch.knot.KnotServer"])
    elif "beta" in parts.TARGETS[args.version]["layers"] and args.server != "vanilla":
        if not Path(args.server).is_file():
            raise SystemExit("Pass a native server jar with --server")
        shutil.copyfile(args.server, server / "server.jar")
        if args.companion:
            (server / "plugins").mkdir()
            shutil.copyfile(args.companion, server / "plugins/SugarTabBeta.jar")
        if args.permissions:
            shutil.copytree(args.permissions, server / "plugins", dirs_exist_ok=True)
            (server / "plugins/LuckPerms/commands.properties").write_text("synthetic-command-permissions=true\ncommand.stsync=auto\n")
        (server / "poseidon.yml").write_text("config-version: 5\nsettings:\n  uuid-fetcher:\n    always-use-graceful-uuids:\n      enabled: true\n")
        with (server / "server.properties").open("a") as settings:
            settings.write("allow-nether=false\n")
        java = os.environ["JAVA_HOME"] + "/bin/java" if args.permissions else "/java8/bin/java"
        backend = dict(java=[java], jar="server.jar", beta=True, permissions=bool(args.permissions), command=["tabcommands", "sugartabbeta.command.stsync"])
    elif args.server == "vanilla":
        backend = dict(java=["/java8/bin/java"], jar=str(parts.vanilla_server(args.version)))
        if "beta" in parts.TARGETS[args.version]["layers"]:
            backend["beta"] = True
        if "classic" in parts.TARGETS[args.version]["layers"] or args.version.startswith("1.7."):
            backend["classic"] = args.version
    else:
        base = Path(args.server)
        shutil.copyfile(base / "server.jar", server / "server.jar")
        for directory in ("cache", "libraries", "plugins"):
            if (base / directory).exists():
                shutil.copytree(base / directory, server / directory)
        with (server / "server.properties").open("a") as settings:
            settings.write("white-list=false\nenforce-secure-profile=false\nlevel-type=minecraft:flat\nsimulation-distance=3\ngenerator-settings={\"biome\":\"minecraft:plains\",\"layers\":[{\"height\":1,\"block\":\"minecraft:bedrock\"}]}\n")
        install_probe(base, args.out, server)
        backend = dict(java=[os.environ.get("JAVA_HOME", "/usr/lib/jvm/java-25-openjdk") + "/bin/java", "-Dterminal.jline=false", "-Dterminal.ansi=false"], jar="server.jar", enhanced=True, permissions=bool(args.permissions))
    plan = dict(client=dict(parts.client(args.version, args.loader, args.out, *(args.launcher or parts.LAUNCHER[args.loader == "quilt"]).split(":")), mod=str(mod), others=parts.other_mods(args.version, args.loader, args.java)), server=backend)
    text = json.dumps(plan, indent=1).replace(str(args.out), "/lab")
    (args.out / "plan.json").write_text(text)
    box = ["bwrap", "--unshare-all", "--die-with-parent", "--new-session", "--clearenv", "--ro-bind", "/usr", "/usr", "--symlink", "usr/lib", "/lib", "--symlink", "usr/lib", "/lib64", "--symlink", "usr/bin", "/bin",
           "--proc", "/proc", "--dev", "/dev", "--tmpfs", "/tmp", "--setenv", "PATH", "/usr/bin", "--setenv", "LANG", "C.UTF-8", "--setenv", "HOME", "/lab", "--ro-bind", "/etc/hosts", "/etc/hosts",
           "--ro-bind-try", "/etc/java25-openjdk", "/etc/java25-openjdk", "--ro-bind", "/etc/fonts", "/etc/fonts", "--ro-bind", "/etc/ImageMagick-7", "/etc/ImageMagick-7", "--hostname", "localhost", "--ro-bind", parts.java8(), "/java8", "--ro-bind", args.java or parts.java8(), "/java", "--ro-bind", parts.CACHE, parts.CACHE, "--ro-bind", mod, mod,
           "--ro-bind", HERE / "play.py", "/play.py", "--bind", args.out, "/lab", "--chdir", "/lab"]
    sys.exit(subprocess.run([*map(str, box), "/usr/bin/python3", "-Bu", "/play.py", "--inside"]).returncode)


begun = time.monotonic()
if __name__ == "__main__":
    main()
