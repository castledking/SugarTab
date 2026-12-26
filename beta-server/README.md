# SugarTabBeta

This optional Bukkit plugin lets a Beta 1.7.3 player request a short list of approved plugin commands. It was tested on Project Poseidon 1.1.12, Poseidon V2 2.0.0-rc-5, UberBukkit 2.0.2 and CraftBukkit b1092. CraftBukkit 1060 is unverified.

Build with JDK 25 and an absolute path to a Poseidon jar. The server is a compile-only dependency.

```sh
./gradlew -PposeidonApi=/path/to/poseidon.jar :beta-server:jar
```

Put `beta-server/build/libs/sugartab-beta-server.jar` in the server's plugins folder. After the first boot, edit `plugins/SugarTabBeta/commands.txt` and restart. Each line has a registered command label, the exact plugin name and the permission required to discover the label. Add aliases individually.

```
stsync SugarTabBeta *
tabcommands SugarTabBeta *
warp MyWarps mywarps.use
```

A line with only `auto` lists every plugin command which has a permission of its own, including aliases, to the players who have that permission. Commands without a permission still need their own line, because only their plugin knows who may use them. [SugarPerms](https://github.com/castledking/SugarPerms#poseidon-uberbukkit-and-craftbukkit) can give such commands a permission.

Only use `*` for public commands. The plugin also checks the command's registered permission, its owner and whether the owner is enabled. Leave out commands with additional private execution rules that these checks cannot express. No commands outside this file are listed.

## Asking for the list

- `/stsync 1` sends the list once. The mod offers the commands for one minute or until a world change.
- `/stsync 2` also sends a new list whenever a permission change adds or removes a command, for one minute or until a world change. The plugin compares once per second.

The answer is private, ordinary chat which the mod hides. The plugin accepts one request every two seconds per player and sends at most 16 lines. It supplies names only, no Brigadier tree or argument providers. Beta clients without the companion retain local history and player names.
