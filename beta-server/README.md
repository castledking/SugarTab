# SugarTabBeta

This optional Bukkit plugin lets a Beta 1.7.3 player request a short list of approved plugin commands. It has been exercised on Project Poseidon 1.1.12. CB1060, Poseidon V2 and UberBukkit are unverified.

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

Only use `*` for public commands. The plugin also checks the command's registered permission, its owner and whether the owner is enabled. Leave out commands with additional private execution rules that these checks cannot express. No commands outside this file are listed.

Type `/stsync 1` on the server. The response uses private ordinary chat lines. The mod accepts matching lines for five seconds after a manual request, then offers the labels for one minute or until a world change. The plugin accepts one request every two seconds per player. Sync again after a permission change. This is a snapshot of names only. It supplies no Brigadier tree or argument providers. Beta clients without the companion retain local history and player names.
