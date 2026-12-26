![SugarTab](https://castled.codes/assets/sugartab-banner.png?v=1)

# SugarTab

SugarTab brings a live command dropdown to older Minecraft clients. Type a slash to see matching commands, preview the rest in gray, and use Tab to accept a suggestion. In ordinary chat, Tab completes player names.

**Development builds** are available from [GitHub Actions](https://github.com/castledking/SugarTab/actions/workflows/build.yml). Pick the jar for your exact game version and loader and place it in the instance's `mods` folder. Install only one SugarTab jar. The optional Beta server plugin belongs in the server's `plugins` folder.

| Minecraft | Client builds | Where the suggestions come from |
| --- | --- | --- |
| 1.7.2–1.12.2 | Ornithe, selected Legacy Fabric and Forge builds | Server Tab responses and optional enhanced suggestions. |
| 1.3.1–1.6.4 | Ornithe, Legacy Fabric | Server Tab responses and optional enhanced suggestions. |
| Beta 1.8–1.2.5 | Ornithe | Local commands, command history and names from the player list. |
| Beta 1.7.3 | Babric, Ornithe | Nearby players and commands you typed. The optional [Beta companion](beta-server) can share plugin command names. |

See [exact versions, test results and limitations](docs/compatibility.md) before choosing a build. On PaperSpigot 1.7.10 with GriefPrevention3D, type `/claim ` to browse the server’s suggestions or `/claim k` and Tab to complete `/claim kit`. Install SugarTab on the client. It leaves ordinary chat and submitted command output unchanged.

## Controls

| Input | Action |
| --- | --- |
| Tab or Shift+Tab | Accept a suggestion and cycle forward or backward |
| Up or Down | Select a row. With the list closed the game handles the key. |
| Click or scroll | Select a suggestion or move through the list |
| Escape | Dismiss the list, then close chat |

Type `/sugartab` to see settings or `/sugartab delay 180` to wait 180 ms after typing. Use `/sugartab enabled false` to return to vanilla input and `/sugartab enabled true` to turn completion back on. These settings commands stay on your client. You can also edit `config/sugartab.properties` and use `/sugartab reload`.

**Privacy.** Automatic completion can send the command up to your cursor to the server before you press Enter. Turn off both `askServer` and `enhanced` for local suggestions only. On Beta, SugarTab sends no automatic requests. Use `/stsync 1` or `/stsync 2` only on a server which supports it, such as one with the companion.

## Build and test

Run `./gradlew build` with JDK 25. The build creates separate Java 8 mods in `build/mods` and runs the shared tests. Game files and mappings are checked against [pinned downloads](gradle/downloads.txt). The build checks the mapped references and mixin targets. It never packages the game.

- [core](core) contains the shared engine, renderer, configuration and [protocol](docs/protocol.md).
- [client](client) contains game adapters, Forge events and Fabric mixins.
- [buildSrc](buildSrc) maps the targets in [targets.json](targets.json) and verifies the resulting jars.
- [lab](lab) drives real clients and servers in an isolated Linux sandbox. See [reproduction instructions](docs/compatibility.md#running-the-lab).

SugarTab is licensed under [GPL-3.0-only](LICENSE).
