#!/usr/bin/env python3
"""Plays an old version of the game with SugarTab, with a real client, a real server and a real keyboard as far as X11 can tell.

    python3 lab/play.py <eula.txt> <new folder> <version> <loader> [--server vanilla]

Versions from 1.19.3 on join an old server with ViaFabricPlus or ViaNeoForgePlus: --server 1.12.2, for example.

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
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
NAME = "Tester"
# How ViaVersion calls them, first the number that the oldest versions of ViaFabricPlus save
VERSIONS = {"1.12.2": (340, "1.12.2"), "1.8.9": (47, "1.8.x"), "1.7.10": (5, "1.7.6-1.7.10"), "1.5.2": (-61 << 2, "1.5.2"), "1.3.2": (-39 << 2, "1.3.1-1.3.2"), "1.2.5": (-29 << 2, "1.2.4-1.2.5"), "b1.7.3": (-14 << 2, "b1.7-b1.7.3")}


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
        self.modern = plan.get("modern")
        # ViaFabricPlus keeps the wheel until the next tick there, but the game has forgotten by then where it went
        self.wheel = not self.modern or not plan["target"] or [int(part) for part in plan["version"].split(".")] < [26, 3]
        if self.modern:
            return self.start_modern(plan, port, name)
        values = {"auth_player_name": NAME, "version_name": plan["version"], "game_directory": self.folder, "assets_root": plan.get("assets_root") or self.folder / "assets", "assets_index_name": plan["assets"], "auth_uuid": "0" * 32,
                  "auth_access_token": "0", "user_properties": "{}", "user_type": "legacy", "version_type": "release", "auth_session": "0", "game_assets": plan.get("assets_root") or self.folder / "assets"}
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

    def start_modern(self, plan, port, name):
        with (self.folder / "options.txt").open("a") as options:
            options.write("version:3218\nonboardAccessibility:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\ngraphicsMode:0\nnarrator:0\nkey_key.modmenu.open_menu:key.keyboard.f9\n")
        if plan["target"]:  # the version of the server, as the oldest and the newer ones of ViaFabricPlus save it
            number, version = plan["target"]
            groups = {name: {} for name in ("general", "visual", "debug", "bedrock", "authentication")}  # version 3 reads nothing if one is missing
            for file in ("ViaFabricPlus/settings.json", "config/viafabricplus/settings.json", "config/vianeoforgeplus/settings.json"):
                (self.folder / file).parent.mkdir(parents=True)
                (self.folder / file).write_text(json.dumps({"protocol": number, "general.viafabricplus.creative": 1, **groups, "selected-protocol-version": version}))
        values = {"auth_player_name": NAME, "version_name": plan["version"], "game_directory": self.folder, "assets_root": plan["assets_root"], "assets_index_name": plan["assets"], "auth_uuid": "0" * 32, "auth_access_token": "0",
                  "user_type": "legacy", "version_type": "release", "natives_directory": "/lab/natives", "classpath": os.pathsep.join(plan["classpath"]), "library_directory": "/lab/libraries"}
        jvm, game = ([re.sub(r"\$\{(\w+)\}", lambda found: str(values.get(found[1], "0")), part) for part in plan[kind]] for kind in ("jvm", "game"))
        connect = [] if not port else ["--server", "127.0.0.1", "--port", str(port)] if plan["version"].startswith("1.19") else ["--quickPlayMultiplayer", f"127.0.0.1:{port}"]
        super().__init__(name, [f"{plan['java']}/bin/java", "-Xmx1500M", f"-Dsugartab.debug={self.state_file}", *jvm, plan["main"], *game, "--width", "854", "--height", "480", *connect], self.folder,
                         {"DISPLAY": ":9", "LIBGL_ALWAYS_SOFTWARE": "1", "ALSOFT_DRIVERS": "null", "LP_NUM_THREADS": "4", "SDL_VIDEO_FORCE_EGL": "1", "SDL_VIDEO_X11_XINPUT2": "0"})  # with it, there is no wheel for xdotool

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
    first_line = len(server.lines)  # the server may already have logged the companion's startup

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
    if client.wheel:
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
    client.keys("Tab", *["Tab"] * bool(client.modern))  # the first one only opens its list there
    client.expect("The game completes on its own", lambda s: s["text"] == "/gamemode")
    client.picture("off")
    client.keys("Escape")
    client.chat("/sugartab enabled true")
    client.keys("Return")
    client.chat("/gamem")
    client.expect("On again", lambda s: s["open"] == "true" and s["list"] == ["gamemode"])
    client.keys("Escape", "Escape")
    if any("sugartab" in line.lower() for line in server.lines[first_line:]):
        raise Wrong("The server saw something about SugarTab")
    step("nothing is left when it is off")


def native(client, server, steps):
    """A modern client on a server of its own version. The chat has to be the game's, with nothing of this mod."""
    off = lambda s: s.get("open") != "true" and not s["list"] and s["chat"] == "closed"
    server.say("op " + NAME)
    time.sleep(1)
    client.keys("t")
    time.sleep(.5)
    client.type("/gamem")
    time.sleep(1)
    client.expect("The chat of the game", off)
    client.picture("list")
    client.keys("Tab")
    client.type(f" creative {NAME[:2]}")
    time.sleep(.5)
    client.keys("Tab")
    client.picture("names")
    before = len(server.lines)
    client.keys("Return")
    server.wait(rf"{NAME}: Set (own|{NAME}'s) game mode", 10, before)
    steps.append("the game completes its own commands")
    client.keys("t")
    time.sleep(.5)
    client.type("/sugartab")
    before = len(server.lines)
    client.keys("Return")
    time.sleep(1)
    client.expect("No settings", lambda s: off(s) and "settings" not in s)
    client.picture("unknown")
    client.keys("t")
    time.sleep(.5)
    client.type(f"hi {NAME[:3]}")
    time.sleep(.5)
    client.keys("Tab", "Tab", "Return")  # the first one only opens the list
    server.wait(f"<{NAME}> hi {NAME}", 10, before)
    client.expect("Nothing of this mod", off)
    steps.append("commands and names stay with the game")


def settings(client, steps):
    client.chat("/sugartab")
    client.keys("Return")
    change(client)
    steps.append("the settings on the screen")


def change(client):
    """Goes through the settings with mouse and keys, and leaves them as they were."""
    state = client.expect("The settings are on the screen", lambda s: s["settings"] == "open" and s["chat"] == "closed" and int(s["settingsPlace"].split(",")[3]) > 0)
    left, top, width, rows, _, buttons = map(int, state["settingsPlace"].split(","))
    names = list(state)[list(state).index("settingsPlace") + 1:]

    def click(x, y, what, test):
        client.x("mousemove", x * 2, y * 2)
        time.sleep(.1)
        client.x("click", 1)
        client.expect(what, test)

    for value in ("false", "true"):
        click(left + 20, top + 6, "A click changes it", lambda s: s["setting"] == "enabled" and s["enabled"] == value)
    client.picture("settings")
    client.keys("Down")
    client.expect("Down selects", lambda s: s["setting"] == names[1])
    for value in ("false", "true"):
        client.keys("space")
        client.expect("Space changes it", lambda s: s[names[1]] == value)
    client.keys(*["Down"] * (names.index("lines") - 1), "Return")
    client.expect("Enter types", lambda s: s["setting"] == "lines" and s["typed"] == "10" and int(s["settingsPlace"].split(",")[4]) >= names.index("lines") - rows + 1)
    client.keys("BackSpace", "BackSpace")
    client.type("99")
    client.keys("Return")
    client.expect("Not 99", lambda s: s["wrong"] == "true" and s["typed"] == "99" and s["lines"] == "10")
    client.picture("settings-wrong")
    client.keys("Escape")
    client.expect("Escape forgets it", lambda s: s["typed"] == "null" and s["settings"] == "open")
    client.keys("Return", "BackSpace", "BackSpace")
    client.type("7")
    client.keys("Return")
    client.expect("7", lambda s: s["lines"] == "7" and s["typed"] == "null")
    if client.wheel:
        for _ in range(4):
            client.x("click", 5)
            time.sleep(.1)
        client.expect("The wheel scrolls", lambda s: int(s["settingsPlace"].split(",")[4]) == min(len(names) - rows, max(0, names.index("lines") - rows + 1) + 4))
    client.picture("settings-scrolled")
    click(left + 20, buttons + 5, "Defaults", lambda s: s["lines"] == "10")
    click(left + width - 20, buttons + 5, "Done", lambda s: "settings" not in s and s["chat"] == "closed")


def menu(client, plan, steps):
    """Through the list of mods. Modern clients open it in the world, the others on their first screen."""
    loader, version = plan["loader"], [int(part) for part in re.findall(r"\d+", plan["version"].replace("b1.", "0."))]

    def press(x, y):
        client.x("mousemove", x, y)
        time.sleep(.3)
        client.x("mousedown", 1)  # the old lists only look now and then
        time.sleep(.3)
        client.x("mouseup", 1)
        time.sleep(.8)

    if loader == "neoforge":
        client.keys("Escape")
        time.sleep(1)
        old = version[:2] == [26, 1]
        press(*(427, 335) if old else (332, 252))
        press(*(113, 90) if old else (127, 207))
        config = (113, 395) if old else (747, 382)
    elif loader == "forge":
        press(530 if version in ([1, 7, 10], [1, 8], [1, 8, 8]) else 427 if version < [1, 8] else 330, 334)
        if version >= [1, 8]:
            press(141, 362)
            client.type("sugartab")
            time.sleep(.5)
        press(140, 190 if version >= [1, 8] else 315)
        config = 140, 402 if version >= [1, 8] else 381
    else:
        if loader == "fabric":
            client.keys("F9")
        elif loader == "babric":
            press(530, 333)
        else:  # some have a button for the Realms or texture packs above it
            press(427, 331 if version[:2] == [1, 5] else 310 if [1, 6] <= version < [1, 7, 10] else 358)
        time.sleep(1)
        if loader == "legacy-fabric":
            press(150, 66)
        client.type("sugartab")
        time.sleep(.5)
        press(150, 266 if version < [1, 8] else 185)  # the lists before 1.8 put a single entry into the middle
        config = 829, 117
    client.picture("mods")
    press(*config)
    change(client)
    time.sleep(.5)
    client.picture("mods-again")
    for _ in range(3):
        client.keys("Escape")
        time.sleep(.3)
    steps.append("the settings through the list of mods")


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
    if client.wheel:
        for _ in range(3):
            client.x("click", 5)
            time.sleep(.1)
        state = client.expect("The wheel scrolls", lambda s: s["selected"] == "3")
    client.picture("scrolled")
    client.x("click", 1)
    client.expect("A click takes the second visible row", lambda s: s["text"] == "/sugartab " + state["list"][4 if client.wheel else 1])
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
    if Path("/lab/server/plugins/SugarTab.jar").exists():
        client.chat("/labp")
        client.expect("Nothing before the list", lambda s: not s["list"])
        client.chat("/stsync 1")
        client.keys("Return")
        time.sleep(1)
        client.chat("/tabc")
        client.expect("Companion alias", lambda s: s["list"] == ["tabcommands"])
        client.picture("companion")
        steps.append("opt-in companion sync")
        if Path("/lab/server/plugins/SugarTabProbe.jar").exists():
            client.chat("/labp")
            time.sleep(.5)
            client.expect("A command without its permission stays hidden", lambda s: not s["list"])
            time.sleep(1)  # the plugin answers once in two seconds
            client.chat("/stsync 2")
            client.keys("Return")
            time.sleep(1)
            client.chat("/labp")
            server.say("op " + NAME)
            client.expect("The open list has it after op", lambda s: s["list"] == ["labprivate"], 10)
            client.picture("companion-op")
            own = [name for name in ("version", "plugins", "give", "gamemode") if known(client, name)]
            if "give" not in own and not json.loads(Path("/lab/plan.json").read_text())["server"].get("companion", "b").startswith("b"):
                raise Wrong(f"The list lacks commands of the game, it has {own}")
            server.say("deop " + NAME)
            client.chat("/labp")
            client.expect("It leaves again", lambda s: not s["list"], 10)
            steps.append("a permission comes and goes, own commands: " + " ".join(own))


def known(client, name):
    client.chat("/" + name[:-1])
    time.sleep(.3)
    return name in client.state()["list"]


def old_probe(jar, out, server):
    classes = out / "probe"
    classes.mkdir()
    with zipfile.ZipFile(jar) as archive:
        names = set(archive.namelist())
    sources = ["OldCommands"]
    if "org/bukkit/command/TabCompleter.class" in names:
        sources.append("OldTab")
    if "com/destroystokyo/paper/event/server/AsyncTabCompleteEvent.class" in names:
        sources.append("OldAsyncTab")
    for missing in {"OldTab", "OldAsyncTab"} - set(sources):  # never called there
        (out / f"{missing}.java").write_text(f"package lab; final class {missing} {{ static void start(org.bukkit.plugin.java.JavaPlugin plugin) {{ }} }}")
    files = [HERE / f"{name}.java" if name in sources else out / f"{name}.java" for name in ("OldCommands", "OldTab", "OldAsyncTab")]
    subprocess.run(["javac", "--release", "8", "-proc:none", "-nowarn", "-Xlint:-options", "-cp", jar, "-d", classes, *files], check=True)
    (classes / "plugin.yml").write_text("""name: SugarTabProbe
version: '1'
main: lab.OldCommands
commands:
  labwarp:
    description: Visit a test warp
    usage: /<command> <name> [player]
    aliases: [labgo]
  labasync:
    description: Answered elsewhere
  labsecret:
    description: Has arguments that a plugin hides
  labprivate:
    description: Only with a permission
    permission: lab.private
permissions:
  lab.private:
    default: op
""")
    (server / "plugins").mkdir(exist_ok=True)
    subprocess.run(["jar", "--create", "--file", server / "plugins/SugarTabProbe.jar", "-C", classes, "."], check=True)
    return "OldTab" in sources


def companion(client, server, steps, version, permissions=False):
    """The companion plugin on a server that can answer to Tab, 1.3.2 to 1.12.2."""
    client.expect("The companion sent its commands", lambda s: s["tree"] == "true", 20)
    client.chat("/labpr")
    client.expect("A command without its permission stays hidden", lambda s: s["server"] == "true" and not s["list"])
    client.chat("/labprivate ")
    client.expect("Its arguments too", lambda s: s["server"] == "true" and not s["list"])
    client.picture("private")
    client.chat("/labwa")
    client.expect("The description", lambda s: s["list"] == ["labwarp"] and s["tooltips"]["labwarp"] == "Visit a test warp" and s["server"] == "true")
    client.picture("description")
    client.keys("Tab")
    client.type(" ")
    client.expect("The usage and the plugin's own arguments", lambda s: s["list"] == ["harbor", "hill"] and any("<name> [player]" in line.replace("[<player>]", "[player]") for line in s["help"]))
    client.picture("arguments")
    client.chat("/labgo hi")
    client.expect("An alias", lambda s: s["list"] == ["hill"])
    client.keys("Tab")
    start = len(server.lines)
    client.keys("Return")
    server.wait(r"\[lab\] labgo \[hill\]", 10, start)
    steps.append("commands of the server, a description, a usage, arguments from a plugin")
    if version == "1.12.2" and Path("/lab/server/cache").exists():
        client.chat("/labasync ")
        client.expect("Paper's own event", lambda s: s["list"] == ["async", "quick"] or s["list"] == ["quick", "async"])
        client.chat("/labsecret ")
        time.sleep(1)
        client.expect("An event that hides", lambda s: not s["list"] and s["server"] == "true")
        steps.append("AsyncTabCompleteEvent answers and hides")
    client.chat("/gamem")
    client.expect("No gamemode before op", lambda s: s["server"] == "true" and not s["list"])
    if permissions:
        for node in ("lab.private",):
            client.chat("/labpr")
            server.say(f"lp user {NAME} permission set {node} true")
            client.expect("Granted", lambda s: s["list"] == ["labprivate"], 15)
            server.say(f"lp user {NAME} permission set {node} false")
            client.expect("Revoked", lambda s: not s["list"] and s["server"] == "true", 15)
        steps.append("LuckPerms grants and revokes while the list is open")
        client.chat("/gamem")
    server.say("op " + NAME)
    client.expect("The open list updates on op", lambda s: "gamemode" in s["list"], 15)
    client.picture("op")
    client.keys("Tab")
    client.expect("Tab takes it", lambda s: s["text"].startswith("/gamemode"))
    client.chat("/gamemode ")
    client.expect("Arguments of a command of the game", lambda s: "creative" in s["list"])
    client.picture("gamemode")
    client.type(f"creative {NAME[:2]}")
    client.expect("Names", lambda s: s["list"] == [NAME])
    client.keys("Tab")
    start = len(server.lines)
    client.keys("Return")
    server.wait(rf"{NAME}.*(gamemode creative|game mode)", 10, start)
    steps.append("op while the list is open, and a finished command")
    client.chat("/")
    state = client.expect("The whole list", lambda s: len(s["list"]) > 12 and s["server"] == "true")
    client.picture("all")
    described = [name for name in state["list"] if state["tooltips"][name]]
    steps.append(f"{len(described)} of the first {len(state['list'])} commands have a description")
    client.chat("/gamem")
    client.expect("Still there", lambda s: "gamemode" in s["list"] and s["server"] == "true")
    server.say("deop " + NAME)
    client.expect("Permission withdrawn while typing", lambda s: not s["list"] and s["server"] == "true", 15)
    client.chat("/gamemode cr")
    client.expect("Arguments hidden", lambda s: s["server"] == "true" and not s["list"])
    client.picture("deop")
    steps.append("deop while the list is open")
    # settings() uses client.chat(), which closes exactly the screens still open.
    # A second Escape after an empty list would open the pause menu on 26.4.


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
    usage: /<command> <name> [player]
    aliases: [labgo]
  labprivate:
    description: Never displayed
  labmasked:
    description: Removed from the Paper command tree
""")
    subprocess.run(["jar", "--create", "--file", server / "plugins/SugarTabProbe.jar", "-C", classes, "."], check=True)


def enhanced(client, server, steps, permissions=False, plugin=False):
    client.expect("The server sent a command tree", lambda s: s["tree"] == "true", 20)
    client.chat("/labpr")
    client.expect("Plugin-hidden command stays hidden", lambda s: s["server"] == "true" and not s["list"])
    client.chat("/labprivate ")
    client.expect("Hidden plugin arguments", lambda s: s["server"] == "true" and not s["list"] and s["errorAt"] == "1")
    client.chat("/labwa")
    client.expect("Bukkit description", lambda s: s["tooltips"].get("labwarp") == "Visit a test warp" and s["server"] == "true")
    client.picture("description")
    client.chat("/labgo h")
    client.expect("Plugin arguments on the player region", lambda s: s["list"] == ["harbor", "hill"])
    if plugin:
        client.expect("Companion usage hint", lambda s: any("<name> [<player>]" in line for line in s["help"]))
        server.say("stsync")
        server.wait(r"SugarTab: 1 of 1 players use it", 10)
        steps.append("companion status and usage hint")
    client.picture("warps")
    steps.append("command hiding, description, Bukkit alias and region-owned provider")
    if plugin:
        client.chat("/labmasked ")
        client.expect("Hidden in the Paper tree", lambda s: s["server"] == "true" and not s["list"] and s["errorAt"] == "1")
        steps.append("Paper command tree filter")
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
    steps.append("item")
    if not plugin:
        client.chat("/give Tester stone 0")
        client.expect("Number error", lambda s: int(s["errorAt"]) == 19 and s["error"])
        client.picture("error")
        steps.append("authoritative error")
    client.chat("/gamem")
    client.expect("Operator command", lambda s: "gamemode" in s["list"] and s["server"] == "true")
    server.say("deop " + NAME)
    client.expect("Permission withdrawn while typing", lambda s: not s["list"] and s["server"] == "true", 15)
    client.chat("/gamemode cr")
    client.expect("Arguments hidden", lambda s: s["server"] == "true" and not s["list"] and s["errorAt"] == "1")
    client.picture("deop")
    steps.append("permission withdrawal and hidden arguments")


def run(script, client, server, steps):
    exec(compile(script.read_text(), script, "exec"), {**globals(), "client": client, "server": server, "steps": steps})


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
        script = Path("/lab/script.py")
        if not plan["server"]:
            client.picture("booted")
            if script.exists():
                run(script, client, None, steps)
            elif plan["client"]["menu"]:
                menu(client, plan["client"], steps)
            print("BOOTED (client only)", flush=True)
            return
        client.expect("The game is on the server", lambda s: s["connected"] == "true", 60)
        result["reached"] = "connected"
        time.sleep(3)
        client.focus()
        if script.exists():
            run(script, client, server, steps)
        elif plan["server"].get("native"):
            native(client, server, steps)
        elif plan["server"].get("no_plugin_tab"):
            server.wait("only completes the commands of Minecraft itself", 1)
            client.expect("Bukkit without plugin Tab support", lambda s: s["tree"] == "false")
            server.say("op " + NAME)
            time.sleep(1)
            play(client, server, {"creative": rf"{NAME}.*(gamemode creative|game mode)"}, steps, "1.3.1")
        elif plan["server"].get("companion") and not plan["server"].get("beta"):
            companion(client, server, steps, plan["server"]["companion"], plan["server"].get("permissions"))
            settings(client, steps)
        elif plan["server"].get("beta"):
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
            if not plan["server"].get("permissions"):
                settings(client, steps)
        elif plan["server"].get("enhanced"):
            enhanced(client, server, steps, plan["server"].get("permissions"), plan["server"].get("modern_companion"))
        else:
            server.say("op " + NAME)
            time.sleep(1)
            play(client, server, {"creative": rf"{NAME}: Set (own|{NAME}'s) game mode"}, steps, plan["server"].get("classic"))
            settings(client, steps)
        if client.modern and plan["client"]["others"] and not script.exists():
            menu(client, plan["client"], steps)
        # NeoForge names every mod that changed a class behind each line of a stack trace, also when it had no part in it
        crashes = [line for line in client.lines if re.search(r"codes\.castled\.sugartab\.|codes/castled/sugartab/|\[SugarTab\]|sugartab\.mixins", re.sub(r"\{\w+:.*", "", line))]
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
    parser.add_argument("--alone", action="store_true", help="a modern client without any other mod")
    parser.add_argument("--server", default="vanilla", help="vanilla, for modern clients an old version, a pre-1.3 server jar, or a directory with a Sugarcane server.jar, cache and Via plugins")
    parser.add_argument("--launcher", help="fabric-loader:<release> or quilt-loader:<release>, instead of the usual one")
    parser.add_argument("--java", type=lambda p: Path(p).resolve(), help="a folder with another Java for the client")
    parser.add_argument("--boot-only", action="store_true", help="check only that the client starts with the mod, without a server or gameplay assertions")
    parser.add_argument("--permissions", nargs="?", const=True, help="exercise /lp grants on a server with LuckPerms installed. With --companion: a plugins folder with SugarPerms and its downloaded libraries")
    parser.add_argument("--companion", type=Path, help="jar of the companion plugin, for --bukkit, a Beta server or a Paper server directory with Via")
    parser.add_argument("--bukkit", type=lambda p: Path(p).resolve(), help="CraftBukkit, Spigot or Paper for this version instead of the vanilla server: a jar, or a folder with paper.jar and its cache")
    parser.add_argument("--plugins", type=lambda p: Path(p).resolve(), help="a folder with more plugins for --bukkit")
    parser.add_argument("--menu", action="store_true", help="with Mod Menu, where it exists for an old version")
    parser.add_argument("--script", type=Path, help="Python that does something else with client and server, instead of the usual test")
    args = parser.parse_args()
    args.out.mkdir(parents=True)
    if args.script:
        shutil.copyfile(args.script, args.out / "script.py")
    manifest = parts.ROOT / "build/release.json"
    if not manifest.is_file():
        raise SystemExit("Build the mods first")
    artifact = next(item for item in json.loads(manifest.read_text()) if item["loader"] == args.loader)
    mod = parts.ROOT / "build/mods" / artifact["file"]
    if not mod.is_file():
        raise SystemExit(f"Missing {mod}. Build the mods first")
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
    elif args.bukkit:
        version = args.version if args.server == "vanilla" else args.server
        if version not in parts.TARGETS or args.loader in parts.MODERN and version not in VERSIONS:
            parser.error("For a modern client with --bukkit, provide an old version with --server")
        if args.bukkit.is_dir():
            shutil.copytree(args.bukkit / "cache", server / "cache")
            shutil.copyfile(args.bukkit / "paper.jar", server / "server.jar")
            api = next((args.bukkit / "cache").glob("patched_*.jar"))
        else:
            shutil.copyfile(args.bukkit, server / "server.jar")
            api = args.bukkit
        if args.plugins:
            shutil.copytree(args.plugins, server / "plugins")
        supports_tab = old_probe(api, args.out, server)
        if args.companion:
            shutil.copyfile(args.companion, server / "plugins/SugarTab.jar")
        with (server / "server.properties").open("a") as settings:
            settings.write("allow-nether=false\n")
        if version == "b1.7.3":  # Project Poseidon asks the internet for players without it
            (server / "poseidon.yml").write_text("config-version: 5\nsettings:\n  uuid-fetcher:\n    always-use-graceful-uuids:\n      enabled: true\n")
        backend = dict(java=["/java8/bin/java", "-Djline.terminal=jline.UnsupportedTerminal", "-DIReallyKnowWhatIAmDoingISwear=true"], jar="server.jar", beta="beta" in parts.TARGETS[version]["layers"],
                       companion=args.companion and version, permissions=bool(args.permissions),
                       no_plugin_tab=bool(args.companion) and version == "1.3.1" and not supports_tab)
        if backend["beta"] and args.permissions:
            backend["command"] = ["tabcommands", "sugartab.command.stsync"]
            backend["java"][0] = os.environ["JAVA_HOME"] + "/bin/java"
        if version.startswith(("1.3", "1.4", "1.5", "1.6", "1.7")):
            backend["classic"] = version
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
    elif args.loader in parts.MODERN:
        if args.server == "vanilla":
            game = parts.read(parts.TARGETS[args.version]["json"])
            backend = dict(java=[f"{parts.java(game['javaVersion']['majorVersion'])}/bin/java"], jar=str(parts.vanilla_server(args.version)), native=True)
            with (server / "server.properties").open("a") as settings:
                settings.write("enforce-secure-profile=false\nwhite-list=false\n")
        else:
            backend = dict(java=["/java8/bin/java"], jar=str(parts.vanilla_server(args.server)), beta="beta" in parts.TARGETS[args.server]["layers"])
            if args.server.startswith(("1.3", "1.4", "1.5", "1.6", "1.7")):
                backend["classic"] = args.server
    elif "beta" in parts.TARGETS[args.version]["layers"] and args.server != "vanilla":
        if not Path(args.server).is_file():
            raise SystemExit("Pass a native server jar with --server")
        shutil.copyfile(args.server, server / "server.jar")
        if args.companion:
            (server / "plugins").mkdir()
            shutil.copyfile(args.companion, server / "plugins/SugarTab.jar")
        if args.permissions:
            shutil.copytree(args.permissions, server / "plugins", dirs_exist_ok=True)
            (server / "plugins/LuckPerms/commands.properties").write_text("synthetic-command-permissions=true\ncommand.stsync=auto\n")
        (server / "poseidon.yml").write_text("config-version: 5\nsettings:\n  uuid-fetcher:\n    always-use-graceful-uuids:\n      enabled: true\n")
        with (server / "server.properties").open("a") as settings:
            settings.write("allow-nether=false\n")
        java = os.environ["JAVA_HOME"] + "/bin/java" if args.permissions else "/java8/bin/java"
        backend = dict(java=[java], jar="server.jar", beta=True, permissions=bool(args.permissions), command=["tabcommands", "sugartab.command.stsync"])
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
        if args.companion:
            shutil.copyfile(args.companion, server / "plugins/SugarTab.jar")
        backend = dict(java=[os.environ.get("JAVA_HOME", "/usr/lib/jvm/java-25-openjdk") + "/bin/java", "-Dterminal.jline=false", "-Dterminal.ansi=false"], jar="server.jar", enhanced=True, modern_companion=bool(args.companion), permissions=bool(args.permissions))
    if args.menu and args.loader == "babric" and not args.java:
        args.java = parts.java(17)  # its Mod Menu needs it
    plan = dict(client=dict(parts.client(args.version, args.loader, args.out, *(args.launcher or parts.LAUNCHER[args.loader == "quilt"]).split(":")), mod=str(mod), loader=args.loader, menu=args.menu, others=parts.other_mods(args.version, args.loader, args.java, args.alone, args.menu),
                            target=VERSIONS[args.server] if args.loader in parts.MODERN and args.server != "vanilla" else None), server=backend)
    text = json.dumps(plan, indent=1).replace(str(args.out), "/lab")
    (args.out / "plan.json").write_text(text)
    box = ["bwrap", "--unshare-all", "--die-with-parent", "--new-session", "--clearenv", "--ro-bind", "/usr", "/usr", "--symlink", "usr/lib", "/lib", "--symlink", "usr/lib", "/lib64", "--symlink", "usr/bin", "/bin",
           "--proc", "/proc", "--dev", "/dev", "--tmpfs", "/tmp", "--setenv", "PATH", "/usr/bin", "--setenv", "LANG", "C.UTF-8", "--setenv", "HOME", "/lab", "--ro-bind", "/etc/hosts", "/etc/hosts",
           *(part for version in (17, 21, 25) for part in ("--ro-bind-try", f"/etc/java{version}-openjdk", f"/etc/java{version}-openjdk")), "--ro-bind", "/etc/fonts", "/etc/fonts", "--ro-bind", "/etc/ImageMagick-7", "/etc/ImageMagick-7", "--hostname", "localhost", "--ro-bind", parts.java8(), "/java8", "--ro-bind", args.java or parts.java8(), "/java", "--ro-bind", parts.CACHE, parts.CACHE, "--ro-bind", mod, mod,
           "--ro-bind", HERE / "play.py", "/play.py", "--bind", args.out, "/lab", "--chdir", "/lab"]
    sys.exit(subprocess.run([*map(str, box), "/usr/bin/python3", "-Bu", "/play.py", "--inside"]).returncode)


begun = time.monotonic()
if __name__ == "__main__":
    main()
