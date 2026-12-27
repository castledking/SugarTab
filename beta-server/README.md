# SugarTabBeta

This optional Bukkit plugin gives Beta 1.7.3 players with SugarTab the names of the commands they may use. It was tested on Project Poseidon 1.1.12, Poseidon V2 2.0.0-rc-5, UberBukkit 2.0.2 and CraftBukkit b1092. CraftBukkit 1060 is unverified.

Build with JDK 25 and an absolute path to a Poseidon jar. The server is a compile-only dependency.

```sh
./gradlew -PposeidonApi=/path/to/poseidon.jar :beta-server:jar
```

Put `build/mods/sugartab-1.0.1+bukkit.jar`, or [the one from Modrinth](https://modrinth.com/mod/sugartab/versions?l=bukkit), in the server's plugins folder. The first start writes `plugins/SugarTabBeta/commands.txt`. Restart the server after you changed it. The version is in `build.gradle`, and it is released separately from the mods.

```
auto
stsync SugarTabBeta *
tabcommands SugarTabBeta *
warp MyWarps mywarps.use
# home MyHomes *
```

`auto` lists every plugin command which has a permission of its own, including aliases, to the players who have that permission. Remove the line to turn this off.

Commands without a permission need their own line, because only their plugin knows who may use them. That is most of them: in 53 plugins of that time, only GroupManager gave its commands one. The first start writes a line for each of them with a `#` in front. Remove it where players may see the command. A line has the name of the command, the exact name of its plugin and the permission a player needs to see it, or `*` for everyone. Add aliases and the commands of later plugins yourself, or delete the file to get a new one. [SugarPerms](https://github.com/castledking/SugarPerms#poseidon-uberbukkit-and-craftbukkit) can give such commands a permission.

Only use `*` for public commands. The plugin also checks the command's registered permission, its owner and whether the owner is enabled. Leave out commands with additional private execution rules that these checks cannot express. Without `auto`, only the commands in this file are listed.

## Asking for the list

- `/stsync 1` sends the list once. The mod offers the commands for one minute or until a world change.
- `/stsync 2` also sends a new list whenever a permission change adds or removes a command, for one minute or until a world change. The plugin compares once per second.

The answer is private, ordinary chat which the mod hides. The plugin accepts one request every two seconds per player and sends at most 256 names, which is what the mod takes. It supplies names only, no Brigadier tree or argument providers. Beta clients without the companion retain local history and player names.
