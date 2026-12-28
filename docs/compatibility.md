# What works where

Each result below describes a real test on Linux. Build checks alone establish only that an artifact compiled.

| Step | Passed when |
| --- | --- |
| compiled | It links against the real game, and every mixin finds its target |
| booted | The game ticked with the mod active |
| connected | It joined a server |
| **works** | The whole play-through in [lab/play.py](../lab/play.py) passed in the real game: the list while typing, Tab and Shift+Tab, arrows, a finished command that reaches the server, mouse and wheel, Escape, names in chat, history, turning it off and on, the settings screen by mouse and keyboard |

## Clients

There is one jar for each loader. It has a separate build for every version below, and the loader starts the one for the running game. All 219 version and loader pairs completed the full client test for 1.0.0 on a vanilla server of the same version unless noted below. The [companion tests](#the-companion-plugin) cover the changes in 1.0.1. So did 34 more where the loader itself has to be repaired first.

| Loader | Versions | |
| --- | --- | --- |
| Ornithe | 78 | Every beta and release in the Minecraft launcher from Beta 1.0 to 1.12.2 |
| Quilt | 45 | Every release from 1.3.1 to 1.12.2, and 33 older ones [with a repair](#quilt-before-131) |
| Legacy Fabric | 34 | 1.3.1, 1.3.2, 1.4.2, 1.4.4–1.4.7, 1.5.1, 1.5.2, 1.6.1, 1.6.2, 1.6.4, 1.7.2–1.7.8, 1.7.10, 1.8–1.8.9, 1.9.4, 1.10.2, 1.11.2, 1.12.2, and 1.7.9 [with a repair](#legacy-fabric-179) |
| Forge | 29 | 1.1, 1.2.3–1.2.5, 1.3.2, 1.4.2, 1.4.4–1.4.7, 1.5.1, 1.5.2, 1.6.1, 1.6.2, 1.6.4, 1.7.2, 1.7.10, 1.8, 1.8.8, 1.8.9, 1.9, 1.9.4, 1.10, 1.10.2, 1.11, 1.11.2, 1.12–1.12.2 |
| Babric | 1 | Beta 1.7.3 |
| Fabric | 28 | Every release from 1.19.3 to 26.4.1, [on older servers](#new-clients-on-old-servers) |
| NeoForge | 4 | 26.1.2, 26.2, 26.3, 26.4.1, [on older servers](#new-clients-on-old-servers) |

The exact list is in [targets.json](../targets.json). Snapshots, and versions that Mojang lists as snapshots such as 1.6.3, are not included. On other versions, tried with Alpha 1.2.6 and 1.13.2, Fabric Loader stops with a message that names a supported one.

**Loader releases.** The full run used Fabric Loader 0.20.1, Quilt Loader 0.30.2 and the Forge versions pinned in the target list. These passed as well:

| Loader release | Tested with |
| --- | --- |
| Fabric Loader 0.17.3, the oldest that Ornithe offers | Beta 1.0, 1.3b, 1.6, 1.8 and 1.8.9 |
| Fabric Loader 0.14.25 on Legacy Fabric | 1.8.9 |
| Fabric Loader 0.16.0, the oldest that Babric offers | Beta 1.7.3 |
| Quilt Loader 0.30.0 | 1.3.1, 1.8.9 and 1.12.2 |
| Quilt Loader 0.30.2 with SugarTab's jar for Ornithe | 1.3.2 and 1.8.9 |

### New clients on old servers

ViaFabricPlus and ViaNeoForgePlus let a new client join servers back to the first versions. Before 1.13 a server doesn't send its commands, so the game's own list stays empty there. SugarTab opens its list on these servers, and leaves the chat to the game on all others.

Each of the 32 clients went through the whole play-through on vanilla servers for 1.12.2, 1.8.9 and Beta 1.7.3, together with the newest release of ViaFabricPlus or ViaNeoForgePlus for that version. The Fabric clients also had Fabric API and Mod Menu. On its own, without any other mod, and on a server of the same version it starts and changes nothing.

- **The mouse wheel** does nothing on servers up to 1.12.2 since Minecraft 26.3, neither in SugarTab's list nor in any other screen, such as the inventory. This comes from ViaFabricPlus and ViaNeoForgePlus and happens without SugarTab ([reported](https://github.com/ViaVersion/ViaFabricPlus/issues/1432)). The arrow keys work.
- **On 1.20.1**, take release 2.8.7 of ViaFabricPlus and not the newer upload that Modrinth lists as 0.0.1. With that one, Beta 1.7.3 servers close the connection as soon as you write something, also without SugarTab.
- **1.19 to 1.19.2 and older** are not included. Use one of the jars above with a client of the server's version instead.

### NeoForge

ViaNeoForgePlus changes parts of NeoForge that move between its builds. Two of its releases don't start with the newest build, with or without SugarTab. These pairs were tested:

| Minecraft | ViaNeoForgePlus | NeoForge | |
| --- | --- | --- | --- |
| 26.1.2 | 4.5.6 | 26.1.2.97 | doesn't start on 26.1.2.130 |
| 26.2 | 5.0.1 | 26.2.0.82 | |
| 26.3 | 5.1.4 | 26.3.0.38-beta | doesn't start on 26.3.0.119 |
| 26.4.1 | 5.2.1 | 26.4.1.7-beta | |

It has no release for 26.4, so SugarTab has none either.

### Lists of mods

The settings open from the list of mods and return to it:

| Loader | List | Tested on |
| --- | --- | --- |
| Fabric | [Mod Menu](https://modrinth.com/mod/modmenu) | all 28 versions |
| Ornithe | [Mod Menu Ornithe](https://modrinth.com/mod/modmenu-ornithe) with [Ornithe Standard Libraries](https://modrinth.com/mod/osl) | 53 versions from Beta 1.7 to 1.12.2. On 1.2.1, 1.2.2, 1.2.3 and 1.4.2 its list of mods crashes, also without SugarTab |
| Babric | [Mod Menu Babric](https://modrinth.com/mod/modmenu-babric) with Glass Config API and Glass Networking, on Java 17 | Beta 1.7.3 |
| Legacy Fabric | [Legacy Mod Menu](https://modrinth.com/mod/legacy-mod-menu) | 1.8.9 |
| Forge | its own | the 14 versions from 1.7.2 on. Older ones have no button for it |
| NeoForge | its own | all 4 versions |

`/sugartab` opens the same screen on every version.

### Old Forge

The jar has everything from 1.1 on, but these versions of Forge need more than the jar:

- **1.1, 1.2.3 and 1.2.4** go on top of Risugami's ModLoader, which Forge did not bring along yet. Add ModLoader to the game's jar first, then Forge. From 1.2.5 on it does.
- **1.6.4 and 1.7.2 on Java 8** stop while they sort their own mods. Add [LegacyJavaFixer](https://maven.minecraftforge.net/net/minecraftforge/lex/legacyjavafixer/1.0/legacyjavafixer-1.0.jar) from the makers of Forge to `mods`, or use Java 7.
- **1.6.1 to 1.7.2 on newer releases of Java 8** no longer trust the signature of the game's jar. If Forge complains about it, add `-Dfml.ignoreInvalidMinecraftCertificates=true -Dfml.ignorePatchDiscrepancies=true` to the Java arguments. Prism Launcher does so by itself.

The full run used Java 8. All versions up to 1.8.9 passed on Java 7 too, without LegacyJavaFixer.

### Quilt before 1.3.1

Quilt only runs these versions with Ornithe's release of it. There it stops before it looks for mods. With the usual generation 2 of Ornithe's names, Quilt Loader 0.30.2 and 0.31.0-beta.9 don't find the names they expect. With generation 1, Ornithe's installer adds the names of the server instead of those of the client.

The easy way is Ornithe with Fabric Loader, which has all versions. If it has to be Quilt, this is the repair for Prism Launcher and MultiMC, here for Beta 1.7.3:

1. Run `java -jar ornithe-installer-0.16.0.jar install client b1.7.3 multimc quilt 0.30.2 --intermediary-generation=1`.
2. In `patches/net.fabricmc.intermediary.json` inside the zip that it makes, change `calamus-intermediary:b1.7.3-server` to `calamus-intermediary:b1.7.3-client`.
3. Import the zip, and add SugarTab's jar for Quilt.

The jar works on all 33 versions with this change, from Beta 1.0 to 1.2.5. The release pages don't list them for Quilt, as nobody gets there without the repair.

### Legacy Fabric 1.7.9

Legacy Fabric calls one method of this version `method_21923` in one class and `confirmResult` in another that inherits it. Its loader finds that conflict and stops before it looks at any mod, even without mods. SugarTab's jar works once the name in Legacy Fabric's `intermediary-1.7.9` is `confirmResult`, as in 1.7.8. Until Legacy Fabric corrects this, use Ornithe or Quilt for 1.7.9.

### More about the tests

**1.7.10 with GP3D.** All three 1.7.10 clients connected to PaperSpigot `ab9e48b` with GriefPrevention3D 20.0.0. A non-operator browsed `/claim `, selected a suggestion with the arrow keys, accepted `/claimk` and `/claim k` with Tab, and submitted each command. The server delivered a shovel and stick, then reported the remaining cooldown. The same clients passed the vanilla UI lab on matching servers. A server must answer native completion requests for server commands to appear.

**GP3D server mods with SugarTab 1.0.1.** On 1.7.10, Forge, Legacy Fabric, Ornithe and Quilt clients each completed `/claim k` to `/claim kit` on their matching GP3D server and saw an online name for `/claim trust T`. Babric joined a Beta 1.7.3 mod server, where there is no Tab request for the game to answer. A Beta server needs a source of command names such as the Bukkit companion on Poseidon.

On Fabric and NeoForge 26.1.2, Minecraft's own menu completed `/claim k` to `/claim kit` and both servers delivered the kit. This worked with GP3D Universal 20.0.0 and with the packaged Fabric and NeoForge releases. The packaged jars worked with SugarTab installed only on the client. The raw 26.1 development jars lacked `alias.yml` and did not offer this completion.

**Before 1.3.1.** These servers have no command list to ask for, so SugarTab offers its own settings, names and the commands you typed. Up to Beta 1.7.3 the names are those of nearby players, later ones use the player list. The tests ran on original servers. Those for Beta 1.0.2, 1.2_02 and 1.3_01 were never archived, so these clients joined another server that speaks the same protocol. On Beta 1.7.3 Babric, Ornithe and Quilt also connected to Poseidon 1.1.12 and imported aliases with the optional [companion](../beta-server).

**Enhanced protocol.** Ornithe 1.3.1 and Legacy Fabric 1.6.4 passed negotiation, a tooltip, Tab selection and native fallback with a test peer. With the released jars, 1.8.9 on Forge, Quilt and Legacy Fabric and 1.12.2 on Forge, Quilt and Ornithe passed a separate Sugarcane 26.4.1 test through Via for negotiation, live op/deop, hidden arguments, item and player suggestions, command execution and numeric errors. On ModLoader up to 1.2.5, use the companion's chat sync instead.

## Servers

| What the server has | Since | SugarTab uses |
| --- | --- | --- |
| Nothing | Beta 1.0 to 1.2.5 | Names of players and earlier commands |
| Tab completion packets | 1.3.1 | The server's answers, one request at a time with a typing delay |
| [SugarTab protocol](protocol.md) | | The player's commands with their arguments, tooltips, errors |

### The companion plugin

[Companion 1.2.0](../beta-server) is a Java 8 plugin. It retains the earlier server versions and adds Bukkit, Spigot and Paper from 1.13 through 26.4.1. The version list below records tests across companion releases. It lists the specific versions exercised, including samples from the new range.

| Server | Versions tested | What the tests check |
| --- | --- | --- |
| CraftBukkit and derivatives | Beta 1.7.3 (b1092, Poseidon 1.x, Poseidon 2.0.0-rc-5 and UberBukkit), Beta 1.8.1, 1.0, 1.1, 1.2.2–1.2.5 | Import with `/stsync 1`, live updates with `/stsync 2`, aliases, built-in commands, operator grants and removal. |
| CraftBukkit | 1.3.2, 1.4.2, 1.4.5–1.4.7, 1.5.1, 1.5.2, 1.6.2, 1.6.4, 1.7.2, 1.7.5, 1.7.9, 1.7.10 | A description and usage, completing and submitting an alias, hidden arguments, player names and permission changes in an open menu. |
| Spigot | 1.8.8 | The same checks with a 1.8.9 Forge client. |
| Paper and PaperSpigot | 1.7.10, 1.8.8, 1.9.4, 1.10.2, 1.11.2, 1.12.2 | The same checks plus asynchronous results and cancellation on Paper 1.12.2. |
| Paper, protocol tests | 1.13, 1.13.1, 1.13.2, 1.14.4, 1.15.2, 1.16.5, 1.17.1, 1.18.2, 1.19.4, 1.20.4, 1.21.11, 26.1.2 | Native commands before negotiation, SugarTab handshake and tree, hidden arguments, `/gamemode cr`, operator grant and removal. |
| Paper with Via | 26.4.1 build 93 | Real 1.12.2 Ornithe and 1.8.9 Forge clients with SugarTab 1.0.1. Checked both Bukkit and Paper command filters, plugin descriptions, usage, aliases, item and player suggestions, command execution and live permission changes. |

For 1.2.0 the regression runs also covered Beta 1.7.3 on Poseidon, CraftBukkit 1.3.2 and Paper 1.12.2. The server itself can require a newer runtime. The Poseidon 2 test used Java 25. Both Poseidon 2 and UberBukkit used a local test profile in the offline lab.

CraftBukkit 1.3.1 R2.0 lacks the plugin Tab API. The companion disables itself there and native completion still works. A 1.3.1 client can join CraftBukkit 1.3.2 for the additional suggestions.

## Through a translator

| Client | Route to Sugarcane 26.4.1 | Result |
| --- | --- | --- |
| 1.12.2 | ViaVersion 5.13.3-SNAPSHOT and ViaBackwards 5.13.2 | Enhanced protocol tested |
| 1.8.9 | Same stack with ViaRewind 4.2.2-SNAPSHOT | Enhanced protocol tested |
| Other releases | ViaLegacy or ViaProxy | No end-to-end result |
| Beta 1.7.3 | ViaProxy and Beta2Release | Untested. The Beta chat companion does not translate to Sugarcane. An enhanced bridge would need a separate adapter. |

All three Via plugins were installed together. The lab checks completion independently of terrain rendering. Older clients cannot represent the entire height of a modern world.

## Running the lab

The lab uses Linux, Java 8 in `.cache/java8`, Risugami's ModLoader in `.cache/modloader` for Forge before 1.2.5, JDK 25 on PATH, Java 17 and 21 in `/usr/lib/jvm` for new clients, bubblewrap, Xvfb, xdotool, ImageMagick and software OpenGL. It starts offline servers inside a network namespace with only loopback. Give each run a new output folder. Set EULA to an existing accepted eula.txt. The modern Paper or Sugarcane folder needs server.jar, the matching cache and libraries from a prepared Paperclip server, and the Via jars under plugins. The lab compiles its Bukkit probe against those libraries.

```sh
python3 -B lab/play.py "$EULA" lab/run/vanilla 1.8.9 forge
python3 -B lab/play.py "$EULA" lab/run/legacy 1.7.10 legacy-fabric
python3 -B lab/play.py "$EULA" lab/run/enhanced 1.12.2 ornithe --server "$SUGARCANE"
python3 -B lab/play.py "$EULA" lab/run/paper-via 1.12.2 ornithe --server "$PAPER_2641_DIR" --companion build/mods/sugartab-1.2.0+bukkit.jar
python3 -B lab/play.py "$EULA" lab/run/beta b1.0 ornithe
python3 -B lab/play.py "$EULA" lab/run/java7 1.6.4 forge --java "$JAVA7"
python3 -B lab/play.py "$EULA" lab/run/old-loader 1.8.9 ornithe --launcher fabric-loader:0.17.3
python3 -B lab/play.py "$EULA" lab/run/new 26.4.1 fabric --server 1.12.2
python3 -B lab/play.py "$EULA" lab/run/menu 1.8.9 ornithe --menu --boot-only
python3 -B lab/play.py "$EULA" lab/run/companion b1.7.3 ornithe --bukkit "$POSEIDON" --companion build/mods/sugartab-1.2.0+bukkit.jar
python3 -B lab/play.py "$EULA" lab/run/cb 1.3.2 ornithe --bukkit "$CRAFTBUKKIT_JAR" --companion build/mods/sugartab-1.2.0+bukkit.jar
python3 -B lab/play.py "$EULA" lab/run/paper 1.21.11 fabric --server 1.12.2 --bukkit "$PAPER_1122_DIR" --companion build/mods/sugartab-1.2.0+bukkit.jar
```

The result.json file records the last stage reached and each completed step. The output folder also contains client and server logs and screenshots. CI only compiles, checks mappings and runs unit tests.

On Babric with SugarPerms and RetroCommands 0.8.4, type `/stsync 2` to request live command labels for one minute. The server checks its current dispatcher and sends replacements when visibility changes. Empty lists clear the old suggestions. The client discards the list on expiry, world changes or disabling enhancements. Only server-generated root names travel over ordinary chat. The server checks execution independently. The original `/stsync 1` remains a one-shot request.

The [Bukkit companion](../beta-server) answers both. The Babric and Ornithe clients followed a live denial and its removal on Project Poseidon 1.1.12 with SugarPerms. Protocol tests on Poseidon V2, UberBukkit and CraftBukkit b1092 covered the same updates, aliases, a second player who must not get them, and the end of updates after a world change. To repeat the client test, pass a plugins folder that has SugarPerms and its downloaded libraries, including H2:

```sh
python3 -B lab/play.py "$EULA" lab/run/live b1.7.3 babric --server "$POSEIDON" --companion build/mods/sugartab-1.2.0+bukkit.jar --permissions "$PLUGINS"
```

Add `--permissions` to the enhanced lab command when the template contains SugarPerms or LuckPerms and its downloaded libraries. This checks that a live grant and denial of `minecraft.command.gamemode` update the open list for a non-operator. The 1.12.2 Ornithe client passed this check on Sugarcane 26.4.1 through ViaVersion and ViaBackwards.

**Live Beta command updates.** Both Babric and Ornithe Beta 1.7.3 clients passed the graphical `/stsync 2` check on a Babric server running SugarPerms with RetroCommands 0.8.4. The same open `/who` list lost and regained `whoami` after an explicit denial and its removal. To reproduce, use the disposable directory printed by the SugarPerms RetroCommands lab, copy your stock server jar into it as `BetaServer.jar`, and run the following with JAVA_HOME pointing to JDK 25.

```sh
python3 -B lab/play.py "$EULA" lab/run/sugarperms-babric b1.7.3 babric --permissions --server "$BETA_LAB"
python3 -B lab/play.py "$EULA" lab/run/sugarperms-ornithe b1.7.3 ornithe --permissions --server "$BETA_LAB"
```
