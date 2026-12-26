# What works where

Each result below describes a real test on Linux. Build checks alone establish only that an artifact compiled.

| Step | Passed when |
| --- | --- |
| compiled | It links against the real game, and every mixin finds its target |
| booted | The game ticked with the mod active |
| connected | It joined a server |
| **works** | The whole play-through in [lab/play.py](../lab/play.py) passed in the real game: the list while typing, Tab and Shift+Tab, arrows, a finished command that reaches the server, mouse and wheel, Escape, names in chat, history, turning it off and on |

## Clients

| Minecraft | Ornithe | Legacy Fabric | Forge |
| --- | --- | --- | --- |
| 1.12.2 | works | works | works |
| 1.8.9 | works | works | works |

These six clients passed the ordinary UI play-through against their matching official servers. They also connected to Sugarcane 26.4.1 through Via and passed a separate enhanced test for negotiation, live op/deop, hidden arguments, item and player suggestions, command execution and numeric errors.

**Beta 1.7.3** passed a smaller native test on both Babric and Ornithe. Both clients connected to Project Poseidon 1.1.12, completed local settings, selected a nearby player's name, sent chat, recalled a command and imported an alias with the optional [companion](../beta-server). Beta has no native command completion, global player list or SugarTab custom payload transport. Mouse and disabled-mode behavior on Beta still need the full UI test.

The loader runs used Fabric Loader 0.20.1 with each mapping family, or Forge 11.15.1.2318 and 14.23.5.2864. No Quilt or PandoraLauncher run has been verified.

## Servers

| What the server has | Since | SugarTab uses |
| --- | --- | --- |
| Nothing | Beta 1.7.3 to 1.2.5 | Names of players and earlier commands |
| Tab completion packets | 1.3.1 | The server's answers, one request at a time with a typing delay |
| [SugarTab protocol](protocol.md) | | The player's commands with their arguments, tooltips, errors |

## Loaders that exist

What there is to build on. It says nothing about SugarTab.

| Minecraft | Ornithe | Legacy Fabric | Forge | Other |
| --- | --- | --- | --- | --- |
| 1.12.2 | yes | yes | 14.23.5 | |
| 1.11.2, 1.10.2, 1.9.4 | yes | yes | yes | |
| 1.9 to 1.9.3 | yes | | 1.9 only | |
| 1.8.9 | yes | yes | 11.15.1 | |
| 1.8 to 1.8.8 | yes | yes | 1.8 and 1.8.8 | |
| 1.7.10 | yes | yes | 10.13.4 | |
| 1.7.2 to 1.7.9 | yes | not 1.7.9 | 1.7.2 only | |
| 1.3.1 to 1.6.4 | yes | yes | not 1.3.1 | |
| 1.0 to 1.2.5 | yes | | 1.1, 1.2.3 to 1.2.5 | |
| Beta 1.8, 1.8.1 | yes | | | |
| Beta 1.7.3 | yes | | | Babric |

These are candidate loader families. Ornithe and Legacy Fabric use different mappings. Use only the artifact matching the instance.

## Through a translator

| Client | Route to Sugarcane 26.4.1 | Result |
| --- | --- | --- |
| 1.12.2 | ViaVersion 5.13.3-SNAPSHOT and ViaBackwards 5.13.2 | Enhanced protocol tested |
| 1.8.9 | Same stack with ViaRewind 4.2.2-SNAPSHOT | Enhanced protocol tested |
| Other releases | ViaLegacy or ViaProxy | No end-to-end result |
| Beta 1.7.3 | ViaProxy and Beta2Release | Untested. The Beta chat companion does not translate to Sugarcane. An enhanced bridge would need a separate adapter. |

All three Via plugins were installed together. The lab checks completion independently of terrain rendering. Older clients cannot represent the entire height of a modern world.

## Running the lab

The lab uses Linux, Java 8 in `.cache/java8`, JDK 25 on PATH, bubblewrap, Xvfb, xdotool, ImageMagick and software OpenGL. It starts offline servers inside a network namespace with only loopback. Give each run a new output folder. Set EULA to an existing accepted eula.txt. The Sugarcane folder needs server.jar, the matching cache and libraries from a prepared Paperclip server, and the Via jars under plugins. The lab compiles its Bukkit probe against those libraries.

```sh
python3 -B lab/play.py "$EULA" lab/run/vanilla 1.8.9 forge
python3 -B lab/play.py "$EULA" lab/run/enhanced 1.12.2 ornithe --server "$SUGARCANE"
python3 -B lab/play.py "$EULA" lab/run/beta b1.7.3 babric --server "$POSEIDON"
python3 -B lab/play.py "$EULA" lab/run/companion b1.7.3 ornithe --server "$POSEIDON" --companion beta-server/build/libs/sugartab-beta-server.jar
```

The result.json file records the last stage reached and each completed step. The output folder also contains client and server logs and screenshots. CI only compiles, checks mappings and runs unit tests.

On Babric with SugarPerms and RetroCommands 0.8.4, type `/stsync 2` to request live command labels for one minute. The server checks its current dispatcher and sends replacements when visibility changes. Empty lists clear the old suggestions. The client discards the list on expiry, world changes or disabling enhancements. Only server-generated root names travel over ordinary chat. The server checks execution independently. The original `/stsync 1` remains a one-shot request.

The [Beta Bukkit companion](../beta-server) answers both. The Babric and Ornithe clients followed a live denial and its removal on Project Poseidon 1.1.12 with SugarPerms. Protocol tests on Poseidon V2, UberBukkit and CraftBukkit b1092 covered the same updates, aliases, a second player who must not get them, and the end of updates after a world change. To repeat the client test, pass a plugins folder that has SugarPerms and its downloaded libraries, including H2:

```sh
python3 -B lab/play.py "$EULA" lab/run/live b1.7.3 babric --server "$POSEIDON" --companion beta-server/build/libs/sugartab-beta-server.jar --permissions "$PLUGINS"
```

Add `--permissions` to the enhanced lab command when the template contains SugarPerms or LuckPerms and its downloaded libraries. This checks that a live grant and denial of `minecraft.command.gamemode` update the open list for a non-operator. The 1.12.2 Ornithe client passed this check on Sugarcane 26.4.1 through ViaVersion and ViaBackwards.

**Live Beta command updates.** Both Babric and Ornithe Beta 1.7.3 clients passed the graphical `/stsync 2` check on a Babric server running SugarPerms with RetroCommands 0.8.4. The same open `/who` list lost and regained `whoami` after an explicit denial and its removal. To reproduce, use the disposable directory printed by the SugarPerms RetroCommands lab, copy your stock server jar into it as `BetaServer.jar`, and run the following with JAVA_HOME pointing to JDK 25.

```sh
python3 -B lab/play.py "$EULA" lab/run/sugarperms-babric b1.7.3 babric --permissions --server "$BETA_LAB"
python3 -B lab/play.py "$EULA" lab/run/sugarperms-ornithe b1.7.3 ornithe --permissions --server "$BETA_LAB"
```
