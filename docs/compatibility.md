# What works where

Each result below describes a real test on Linux. Build checks alone establish only that an artifact compiled.

| Step | Passed when |
| --- | --- |
| compiled | It links against the real game, and every mixin finds its target |
| booted | The game ticked with the mod active |
| connected | It joined a server |
| **works** | The whole play-through in [lab/play.py](../lab/play.py) passed in the real game: the list while typing, Tab and Shift+Tab, arrows, a finished command that reaches the server, mouse and wheel, Escape, names in chat, history, turning it off and on |

## Clients

The build checks 105 loader and game pairs across 55 Minecraft versions. 103 JARs go in `build/mods`. Choose one that matches both the version and the loader. The two blocked builds go in `build/compile-only` and are excluded from the CI download.

| Minecraft | Ornithe | Legacy Fabric | Forge |
| --- | --- | --- | --- |
| 1.12.2 | works | works | works |
| 1.12, 1.12.1 | compiled | — | compiled on 1.12, works on 1.12.1 |
| 1.11, 1.11.1, 1.11.2 | compiled | 1.11.2 works | 1.11 and 1.11.2 compiled |
| 1.10, 1.10.1, 1.10.2 | 1.10.1 works, others compiled | 1.10.2 compiled | 1.10 and 1.10.2 compiled |
| 1.9–1.9.4 | 1.9 works, others compiled | 1.9.4 compiled | 1.9 compiled, 1.9.4 works |
| 1.8–1.8.9 | 1.8 and 1.8.9 work, others compiled | 1.8.1 and 1.8.9 work, others compiled | 1.8, 1.8.8 and 1.8.9 work |
| 1.7.10 | works | works | works |
| 1.7.2–1.7.9 | works | 1.7.2–1.7.8 work, 1.7.9 blocked | 1.7.2 blocked |
| 1.3.1–1.6.4 | works | works | — |
| 1.2.4, 1.2.5 | local UI on a 1.2.5 server | — | — |
| 1.0, 1.1, 1.2.1–1.2.3 | local UI with a test server fixture | — | — |
| Beta 1.8, 1.8.1 | local UI | — | — |
| Beta 1.7.3 | local UI on Ornithe and Babric | — | — |

Ranges cover only the exact releases listed in [targets.json](../targets.json). A dash means no client build. The lab used Fabric Loader 0.20.1 for the Fabric-based loaders and the Forge versions pinned in the target list. Quilt and PandoraLauncher launches remain unverified.

**1.7.10 with GP3D.** All three 1.7.10 clients connected to PaperSpigot `ab9e48b` with GriefPrevention3D 20.0.0. A non-operator browsed `/claim `, selected a suggestion with the arrow keys, accepted `/claimk` and `/claim k` with Tab, and submitted each command. The server delivered a shovel and stick, then reported the remaining cooldown. The same clients passed the vanilla UI lab on matching servers. A server must answer native completion requests for server commands to appear.

**Before 1.3.1.** The local UI checks cover client settings, names, chat and history. There is no native server command list. Beta 1.7.3 uses nearby players. Both Babric and Ornithe connected to Poseidon 1.1.12 and imported aliases with the optional [companion](../beta-server). Newer clients use the player list. The [early lab](../lab/README.md) used real clients with a synthetic loopback peer on 1.0 through 1.2.3. Original server interoperability, mouse and disabled-mode behavior still need separate verification for these early versions.

**Blocked targets.** Stock Legacy Fabric 1.7.9 fails game remapping before mod discovery even with an empty mods folder. Forge 1.7.2 build 1161 has launch issues on the tested Java 8 runtime. Its ASM 4.1 reader also rejected every SugarTab Java 8 class. Use Ornithe on either version.

**Enhanced protocol.** Ornithe 1.3.1 and Legacy Fabric 1.6.4 passed negotiation, a tooltip, Tab selection and native fallback with a test peer. The six 1.8.9 and 1.12.2 clients passed a separate Sugarcane 26.4.1 test through Via for negotiation, live op/deop, hidden arguments, item and player suggestions, command execution and numeric errors.

## Servers

| What the server has | Since | SugarTab uses |
| --- | --- | --- |
| Nothing | Beta 1.7.3 to 1.2.5 | Names of players and earlier commands |
| Tab completion packets | 1.3.1 | The server's answers, one request at a time with a typing delay |
| [SugarTab protocol](protocol.md) | | The player's commands with their arguments, tooltips, errors |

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
python3 -B lab/play.py "$EULA" lab/run/legacy 1.7.10 legacy-fabric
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
