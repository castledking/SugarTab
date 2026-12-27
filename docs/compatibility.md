# What works where

Each result below describes a real test on Linux. Build checks alone establish only that an artifact compiled.

| Step | Passed when |
| --- | --- |
| compiled | It links against the real game, and every mixin finds its target |
| booted | The game ticked with the mod active |
| connected | It joined a server |
| **works** | The whole play-through in [lab/play.py](../lab/play.py) passed in the real game: the list while typing, Tab and Shift+Tab, arrows, a finished command that reaches the server, mouse and wheel, Escape, names in chat, history, turning it off and on |

## Clients

There is one jar for each loader. It has a separate build for every version below, and the loader starts the one for the running game. All 126 pairs of version and loader **work**: each went through the whole play-through with the released jar, on a vanilla server of the same version unless noted below.

| Loader | Versions | |
| --- | --- | --- |
| Ornithe | 78 | Every beta and release in the Minecraft launcher from Beta 1.0 to 1.12.2 |
| Legacy Fabric | 34 | 1.3.1, 1.3.2, 1.4.2, 1.4.4–1.4.7, 1.5.1, 1.5.2, 1.6.1, 1.6.2, 1.6.4, 1.7.2–1.7.8, 1.7.10, 1.8–1.8.9, 1.9.4, 1.10.2, 1.11.2, 1.12.2 |
| Forge | 13 | 1.7.10, 1.8, 1.8.8, 1.8.9, 1.9, 1.9.4, 1.10, 1.10.2, 1.11, 1.11.2, 1.12, 1.12.1, 1.12.2 |
| Babric | 1 | Beta 1.7.3 |

The exact list is in [targets.json](../targets.json). Snapshots, and versions that Mojang lists as snapshots such as 1.6.3, are not included. On other versions, tried with Alpha 1.2.6 and 1.13.2, Fabric Loader stops with a message that names a supported one.

**Loader releases.** The full run used Fabric Loader 0.20.1 and the Forge versions pinned in the target list. These passed as well:

| Loader release | Tested with |
| --- | --- |
| Fabric Loader 0.17.3, the oldest that Ornithe offers | Beta 1.0, 1.3b, 1.6, 1.8 and 1.8.9 |
| Fabric Loader 0.14.25 on Legacy Fabric | 1.8.9 |
| Fabric Loader 0.16.0, the oldest that Babric offers | Beta 1.7.3 |
| Quilt Loader 0.30.2 on Ornithe | 1.3.2 and 1.8.9 |

Quilt Loader 0.30.2 and 0.31.0-beta.9 stopped on Beta 1.7.3 before they looked for mods. Use Fabric Loader there.

**1.7.10 with GP3D.** All three 1.7.10 clients connected to PaperSpigot `ab9e48b` with GriefPrevention3D 20.0.0. A non-operator browsed `/claim `, selected a suggestion with the arrow keys, accepted `/claimk` and `/claim k` with Tab, and submitted each command. The server delivered a shovel and stick, then reported the remaining cooldown. The same clients passed the vanilla UI lab on matching servers. A server must answer native completion requests for server commands to appear.

**Before 1.3.1.** These servers have no command list to ask for, so SugarTab offers its own settings, names and the commands you typed. Up to Beta 1.7.3 the names are those of nearby players, later ones use the player list. The tests ran on original servers. Those for Beta 1.0.2, 1.2_02 and 1.3_01 were never archived, so these clients joined another server that speaks the same protocol. On Beta 1.7.3 both Babric and Ornithe also connected to Poseidon 1.1.12 and imported aliases with the optional [companion](../beta-server).

**Not included.** Stock Legacy Fabric 1.7.9 fails game remapping before mod discovery even with an empty mods folder. Forge 1.7.2 build 1161 has launch issues on the tested Java 8 runtime, and its ASM 4.1 reader rejected every SugarTab Java 8 class. Older Forge needs a separate port. Use Ornithe on these versions.

**Enhanced protocol.** Ornithe 1.3.1 and Legacy Fabric 1.6.4 passed negotiation, a tooltip, Tab selection and native fallback with a test peer. With the released jars, 1.8.9 on Forge and Legacy Fabric and 1.12.2 on Forge and Ornithe passed a separate Sugarcane 26.4.1 test through Via for negotiation, live op/deop, hidden arguments, item and player suggestions, command execution and numeric errors.

## Servers

| What the server has | Since | SugarTab uses |
| --- | --- | --- |
| Nothing | Beta 1.0 to 1.2.5 | Names of players and earlier commands |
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
python3 -B lab/play.py "$EULA" lab/run/beta b1.0 ornithe
python3 -B lab/play.py "$EULA" lab/run/old-loader 1.8.9 ornithe --launcher fabric-loader:0.17.3
python3 -B lab/play.py "$EULA" lab/run/companion b1.7.3 ornithe --server "$POSEIDON" --companion build/mods/sugartab-1.0.0+bukkit.jar
```

The result.json file records the last stage reached and each completed step. The output folder also contains client and server logs and screenshots. CI only compiles, checks mappings and runs unit tests.

On Babric with SugarPerms and RetroCommands 0.8.4, type `/stsync 2` to request live command labels for one minute. The server checks its current dispatcher and sends replacements when visibility changes. Empty lists clear the old suggestions. The client discards the list on expiry, world changes or disabling enhancements. Only server-generated root names travel over ordinary chat. The server checks execution independently. The original `/stsync 1` remains a one-shot request.

The [Beta Bukkit companion](../beta-server) answers both. The Babric and Ornithe clients followed a live denial and its removal on Project Poseidon 1.1.12 with SugarPerms. Protocol tests on Poseidon V2, UberBukkit and CraftBukkit b1092 covered the same updates, aliases, a second player who must not get them, and the end of updates after a world change. To repeat the client test, pass a plugins folder that has SugarPerms and its downloaded libraries, including H2:

```sh
python3 -B lab/play.py "$EULA" lab/run/live b1.7.3 babric --server "$POSEIDON" --companion build/mods/sugartab-1.0.0+bukkit.jar --permissions "$PLUGINS"
```

Add `--permissions` to the enhanced lab command when the template contains SugarPerms or LuckPerms and its downloaded libraries. This checks that a live grant and denial of `minecraft.command.gamemode` update the open list for a non-operator. The 1.12.2 Ornithe client passed this check on Sugarcane 26.4.1 through ViaVersion and ViaBackwards.

**Live Beta command updates.** Both Babric and Ornithe Beta 1.7.3 clients passed the graphical `/stsync 2` check on a Babric server running SugarPerms with RetroCommands 0.8.4. The same open `/who` list lost and regained `whoami` after an explicit denial and its removal. To reproduce, use the disposable directory printed by the SugarPerms RetroCommands lab, copy your stock server jar into it as `BetaServer.jar`, and run the following with JAVA_HOME pointing to JDK 25.

```sh
python3 -B lab/play.py "$EULA" lab/run/sugarperms-babric b1.7.3 babric --permissions --server "$BETA_LAB"
python3 -B lab/play.py "$EULA" lab/run/sugarperms-ornithe b1.7.3 ornithe --permissions --server "$BETA_LAB"
```
