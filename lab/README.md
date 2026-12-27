# The lab

[play.py](play.py) starts a real client and a real server in a sandbox and plays through the mod. [Running the lab](../docs/compatibility.md#running-the-lab) has the commands.

Build the mods first. Without `--server` the client joins the vanilla server of its version. [forge.json](forge.json) lists what old versions of Forge need. ModLoader has to be put into `.cache/modloader` by hand, [mcarchive.net](https://mcarchive.net/mods/modloader) knows where it is. Mojang offers no servers before 1.2.5, so [servers.json](servers.json) has originals from the [Omniarchive](https://omniarchive.uk) with their checksums. A few were never archived. Those entries point to another version with the same protocol.

- `--server /path/to/server.jar` uses another server before 1.3.
- `--launcher fabric-loader:0.17.3` or `quilt-loader:0.30.2` uses another loader release.
- `--java /path/to/java` starts the client with another Java than `.cache/java8`.
- `--boot-only` checks only that the game starts with the mod.
- `--server fixture` replaces the server of 1.0 to 1.2.3 with a small [test peer](early.py), for work without the archive.
