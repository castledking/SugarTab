![SugarTab](https://castled.codes/assets/sugartab-banner.png?v=1)

# SugarTab

[Wiki](https://github.com/castledking/SugarTab/wiki) · [Installation](https://github.com/castledking/SugarTab/wiki/Installation) · [Controls and settings](https://github.com/castledking/SugarTab/wiki/Controls-and-Settings) · [Server setup](https://github.com/castledking/SugarTab/wiki/Server-Plugin) · [Troubleshooting](https://github.com/castledking/SugarTab/wiki/Troubleshooting)

SugarTab brings a live command dropdown to older Minecraft clients, and to new ones on old servers. Type a slash to see matching commands, preview the rest in gray, and use Tab to accept a suggestion. In ordinary chat, Tab completes player names.

![Typing a command on Minecraft 1.8.9 and picking from the list](docs/images/demo.gif)

Download it from [Modrinth](https://modrinth.com/mod/sugartab/versions) or [GitHub](https://github.com/castledking/SugarTab/releases). **There is one jar for each loader, and it covers every version in its row.** Put it in the instance's `mods` folder.

| Loader | Jar | Minecraft |
| --- | --- | --- |
| [Ornithe](https://ornithemc.net) | `sugartab-1.0.1+ornithe.jar` | Every release from Beta 1.0 to 1.12.2 |
| [Quilt](https://ornithemc.net) through Ornithe | `sugartab-1.0.1+quilt.jar` | Every release from 1.3.1 to 1.12.2. [Older ones](docs/compatibility.md#quilt-before-131) need a repair of the loader |
| [Legacy Fabric](https://legacyfabric.net) | `sugartab-1.0.1+legacy-fabric.jar` | 1.3.1–1.8.9 except 1.7.9, 1.9.4, 1.10.2, 1.11.2, 1.12.2 |
| [Forge](https://files.minecraftforge.net) | `sugartab-1.0.1+forge.jar` | 1.1, 1.2.3–1.2.5, 1.3.2, 1.4.2, 1.4.4–1.4.7, 1.5.1, 1.5.2, 1.6.1, 1.6.2, 1.6.4, 1.7.2, 1.7.10, 1.8, 1.8.8, 1.8.9, 1.9, 1.9.4, 1.10, 1.10.2, 1.11, 1.11.2, 1.12–1.12.2. [Old versions](docs/compatibility.md#old-forge) need a few more things |
| [Babric](https://babric.github.io) | `sugartab-1.0.1+babric.jar` | Beta 1.7.3 |
| [Fabric](https://fabricmc.net) with [Fabric API](https://modrinth.com/mod/fabric-api) and [ViaFabricPlus](https://modrinth.com/mod/viafabricplus) | `sugartab-1.0.1+fabric.jar` | Every release from 1.19.3 to 26.4.1 |
| [NeoForge](https://neoforged.net) with [ViaNeoForgePlus](https://modrinth.com/mod/vianeoforgeplus) | `sugartab-1.0.1+neoforge.jar` | 26.1.2, 26.2, 26.3, 26.4.1. [Which builds](docs/compatibility.md#neoforge) |

The last two are for joining servers before 1.13 with a new client. The game has its own list on newer servers, and SugarTab stays out of the way there.

**Server owners** can add the optional [companion plugin](beta-server) on [supported Bukkit, Spigot and Paper servers](docs/compatibility.md#the-companion-plugin) from Beta 1.7.3 to 26.4.1. Put [`sugartab-1.2.0+bukkit.jar`](https://modrinth.com/mod/sugartab/versions?l=bukkit) in the server's `plugins` folder. Players install only their loader's mod.

| Server | Where the suggestions come from |
| --- | --- |
| 1.13–26.4.1 | Older clients joining through Via can use the companion for command names, usage hints and live permission updates. Modern clients use Minecraft’s menu. |
| 1.3.1–1.12.2 | The server's Tab answers. From 1.3.2 the companion adds descriptions, usage hints and updates when permissions change. |
| Beta 1.8–1.2.5 | Commands you typed and names from the player list. With the companion, type `/stsync 1` to import command names or `/stsync 2` to follow changes for a minute. |
| Beta 1.0–1.7.3 | Commands you typed and nearby players. The companion also supports `/stsync` on Beta 1.7.3. |

**GriefPrevention3D** supplies its own suggestions. On 1.7.10, type `/claim k` and press Tab for `/claim kit` on PaperSpigot, Forge or Legacy Fabric. On modern Fabric and NeoForge servers the game shows the suggestions itself. See [what was tested](docs/compatibility.md#more-about-the-tests).

## Controls

| Input | Action |
| --- | --- |
| Tab or Shift+Tab | Accept a suggestion and cycle forward or backward |
| Up or Down | Select a row. With the list closed the game handles the key. |
| Click or scroll | Select a suggestion or move through the list |
| Escape | Dismiss the list, then close chat |

## Settings

Type `/sugartab` to open the settings, with a preview of the list. Where the game has a list of mods, they are there too: [Mod Menu](https://modrinth.com/mod/modmenu) and its ports for older versions, or the Config button of Forge and NeoForge.

`/sugartab delay 180` changes one setting from the chat, `/sugartab enabled false` returns to vanilla input, and `/sugartab list` writes all of them into the chat. These commands stay on your client. You can also edit `config/sugartab.properties` and use `/sugartab reload`. On servers since 1.13 a new client has only the list of mods and the file.

**Privacy.** Automatic completion can send the command up to your cursor to the server before you press Enter. Turn off both `askServer` and `enhanced` for local suggestions only. On servers before 1.3, SugarTab sends no automatic requests. Use `/stsync 1` or `/stsync 2` only on a server which supports it, such as one with the companion.

## Build and test

Run `./gradlew build` with JDK 25. It writes seven mods and the server plugin to `build/mods` and runs the engine and companion tests. [GitHub Actions](https://github.com/castledking/SugarTab/actions/workflows/build.yml) also builds each commit. Game files and mappings are checked against [pinned downloads](gradle/downloads.txt). The build checks the mapped references and mixin targets. It never packages the game.

- [core](core) contains the shared engine, renderer, configuration and [protocol](docs/protocol.md).
- [client](client) contains game adapters, Forge events, a ModLoader mod for the oldest Forge, and mixins for the other loaders. The folders that start with `modern` are for 1.19.3 and newer.
- [buildSrc](buildSrc) maps the targets in [targets.json](targets.json), verifies them and joins them into one jar per loader.
- [lab](lab) drives real clients and servers in an isolated Linux sandbox. See [reproduction instructions](docs/compatibility.md#running-the-lab).

Releases come from the Release Automation workflow of [CASTLEDCODEX](https://github.com/castledking/CASTLEDCODEX/tree/main/.release-automation#sugartab), which also has the [release notes and page texts](https://github.com/castledking/CASTLEDCODEX/tree/main/docs/SugarTab).

SugarTab is licensed under [GPL-3.0-only](LICENSE).
