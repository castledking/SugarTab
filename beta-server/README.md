# The companion plugin

[Installation and first check](https://github.com/castledking/SugarTab/wiki/Server-Plugin) · [Early servers and command permissions](https://github.com/castledking/SugarTab/wiki/Early-Servers) · [Troubleshooting](https://github.com/castledking/SugarTab/wiki/Troubleshooting)

SugarTab 1.2.0 is an optional plugin for CraftBukkit, Spigot and Paper servers from Beta 1.7.3 to 26.4.1. It adds command names to the earliest servers and usage hints to later ones. Players without SugarTab can join as usual.

Put [`sugartab-1.2.0+bukkit.jar`](https://modrinth.com/mod/sugartab/versions?l=bukkit) in the server's `plugins` folder and restart with Java 8 or newer. Players install [SugarTab 1.0.1](../README.md) for their loader. For new clients joining pre-1.13 servers, Fabric clients need [Fabric API](https://modrinth.com/mod/fabric-api) and [ViaFabricPlus](https://modrinth.com/mod/viafabricplus). NeoForge clients need [ViaNeoForgePlus](https://modrinth.com/mod/vianeoforgeplus).

| Server | What players get | Setup |
| --- | --- | --- |
| [1.13–26.4.1](#113-to-2641) | Older clients get the commands the server sends to each player | Use a translator that passes `sugartab:v1` |
| [1.3.2–1.12.2](#132-to-1122) | Descriptions, usage hints and live updates | Automatic |
| [Beta 1.7.3–1.2.5](#beta-173-to-125) | Command names with `/stsync` | Review commands without registered permissions |

Check the [tested server versions](../docs/compatibility.md#the-companion-plugin) before installing. Early CraftBukkit 1.3.1 only completes Minecraft commands, so use 1.3.2 for those players.

## 1.13 to 26.4.1

For example, to play on Paper 26.4.1 from 1.12.2, install ViaVersion and ViaBackwards on the server alongside the companion. Add ViaRewind for a 1.8.9 client. Leave **Enhanced** enabled on the older client. If you use a proxy, it must forward `sugartab:v1`. The companion does not translate game versions itself.

The plugin waits for the mod to connect. It reads the player's filtered command list, adds Bukkit descriptions and usage hints when available, and asks the server for arguments as the player types. Operators can run `/stsync` to check the connection. Modern clients retain the game's built-in menu. On [Sugarcane](https://github.com/castledking/Sugarcane) builds with native SugarTab support, use that integration on its own.

Upgrading from 1.1.0 only requires replacing the old jar and restarting the server.

## 1.3.2 to 1.12.2

SugarTab reads these servers' Tab replies even without a plugin. The companion adds a description beside the list, a usage hint such as `<name> [player]` behind the cursor, and red text for unknown commands. It updates the list when registered permissions change.

The companion asks the server which commands it would suggest to each player. Bukkit and Paper Tab events still apply. When a plugin edits Tab packets through ProtocolLib, the companion leaves completion to the normal Tab replies. Operators can run `/stsync` to check the status. This requires `sugartab.status`.

[The protocol](../docs/protocol.md) is also built into [Sugarcane](https://github.com/castledking/Sugarcane) for older clients connecting to newer servers.

## Beta 1.7.3 to 1.2.5

These servers have no answer to Tab at all. Players choose how long to keep the list.

- `/stsync 1` sends the list once. The mod offers the commands for one minute or until a world change.
- `/stsync 2` also sends a new list whenever a permission change adds or removes a command, for one minute or until a world change. The plugin compares once per second.

The server sends a private chat reply that the mod hides. The plugin accepts one request every two seconds per player and sends at most 256 names, which is what the mod takes. There are no arguments and descriptions.

The first start writes `plugins/SugarTab/commands.txt`. Restart the server after you changed it.

```
auto
stsync SugarTab *
tabcommands SugarTab *
warp MyWarps mywarps.use
# home MyHomes *
```

`auto` lists every command which has a permission of its own, including aliases and those of the server like `/give`, to the players who have that permission. Remove the line to turn this off.

Commands without a permission need their own line, because only their plugin knows who may use them. In a sample of 53 Beta plugins, only GroupManager registered permissions for its commands. The first start writes a line for each of them with a `#` in front. Remove it where players may see the command. A line has the name of the command, the exact name of its plugin and the permission a player needs to see it, or `*` for everyone. Add aliases and the commands of later plugins yourself, or delete the file to get a new one. [SugarPerms](https://github.com/castledking/SugarPerms#poseidon-uberbukkit-and-craftbukkit) can give such commands a permission.

Only use `*` for public commands. The plugin also checks the command's registered permission, its owner and whether the owner is enabled. Leave out commands with additional private execution rules that these checks cannot express. Without `auto`, only the commands in this file are listed.

### Upgrading from 1.0.x

Remove the old SugarTabBeta jar before installing 1.2.0. The first start copies `plugins/SugarTabBeta/commands.txt` to the new folder. If you gave `/stsync` a permission through SugarPerms, it now starts with `sugartab.` instead of `sugartabbeta.`.

## Build

`./gradlew :beta-server:build` with JDK 25 writes the jar to `build/mods`. It compiles against the Paper 1.15.2 API. The server supplies Bukkit and, on 1.13 and newer, Brigadier. The version is in `build.gradle`, and it is released separately from the mods.
