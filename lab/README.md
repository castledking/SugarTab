# The lab

[play.py](play.py) starts a real client and a real server in a sandbox and plays through the mod. [Running the lab](../docs/compatibility.md#running-the-lab) has the commands.

Build the mods first. Without `--server` the client joins the vanilla server of its version. [forge.json](forge.json) lists what old versions of Forge need. ModLoader has to be put into `.cache/modloader` by hand, [mcarchive.net](https://mcarchive.net/mods/modloader) knows where it is. Mojang offers no servers before 1.2.5, so [servers.json](servers.json) has originals from the [Omniarchive](https://omniarchive.uk) with their checksums. A few were never archived. Those entries point to another version with the same protocol.

- `--server /path/to/server.jar` uses another server before 1.3.
- `--launcher fabric-loader:0.17.3` or `quilt-loader:0.30.2` uses another loader release.
- `--java /path/to/java` starts the client with another Java than `.cache/java8`.
- `--boot-only` checks only that the game starts with the mod.
- `--server 1.12.2` lets a Fabric or NeoForge client join an old vanilla server through ViaFabricPlus or ViaNeoForgePlus. [play.py](play.py) lists which ones it knows, and [modern.json](modern.json) has the mods.
- `--alone` starts such a client without any other mod.
- `--menu` adds the list of mods for old versions, from [menus.json](menus.json), and opens the settings there. New clients always do that. Together with `--boot-only` it needs no server.
- `--script steps.py` does something else instead. It can use `client` and `server` as the functions in play.py do.
- `--bukkit /path/to/craftbukkit.jar --companion build/mods/sugartab-1.2.0+bukkit.jar` runs the companion checks. Spigot uses the same form. For Paper, give a directory with `paper.jar` and the populated `cache` containing its patched server jar. A modern client also needs the target version, for example `--server 1.12.2`. The lab compiles the test commands against that server's API.
- `--server /path/to/paper-26.4.1 --companion build/mods/sugartab-1.2.0+bukkit.jar` tests an older client on modern Paper. Prepare `server.jar`, `cache` and `libraries` with Paperclip, then put ViaVersion, ViaBackwards and ViaRewind in `plugins`. Use `1.12.2 ornithe` or `1.8.9 forge` as the client.
- `--plugins /path/to/plugins` copies an additional plugin set into the disposable Bukkit server. For a server with LuckPerms, add `--permissions` to test live grants and revocations.
- `--server fixture` replaces the server of 1.0 to 1.2.3 with a small [test peer](early.py), for work without the archive.
