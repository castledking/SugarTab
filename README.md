# SugarTab

The command completion of modern Minecraft for old versions: a list of suggestions while you type, ghost text, colors for commands and their arguments, and names of players in chat.

It works on every server through the Tab completion that the server already has. On a [Sugarcane](https://github.com/castledking/Sugarcane) server it also knows all commands that you may use, what they need, and what is wrong with the one that you type.

Early work. [docs/compatibility.md](docs/compatibility.md) says what has been tested, and in which way. Nothing else is supported yet.

## Using it

Open the chat and type. A command shows its suggestions by itself, a normal message only on Tab.

| Key | |
| --- | --- |
| Tab, Shift+Tab | Take the suggestion, then the next or the one before |
| Up, Down | Choose. Without a list they go through the history, as always |
| Mouse | Click or scroll |
| Escape | Close the list, then the chat |

`/sugartab` lists all settings, `/sugartab <setting> <value>` changes one, and `/sugartab enabled false` gives you the normal chat back. The command never reaches the server. Everything is also in `config/sugartab.properties`.

## How it is made

| Folder | |
| --- | --- |
| [core](core) | Everything that no version of Minecraft is needed for: suggestions, the list, keys, colors, settings, and the [protocol](docs/protocol.md). Java 8, no dependencies |
| [client](client) | The few lines that are different for each version and each loader |
| [buildSrc](buildSrc) | Gets the game and its names, and turns the same code into a mod for every loader in [targets.json](targets.json) |
| [lab](lab) | Starts the real game against a real server, types, and looks at what happens |

`./gradlew build` makes all mods in `build/mods` and runs the tests of the core. It needs Java 21 or later, and downloads each file only once and only with the checksum in [gradle/downloads.txt](gradle/downloads.txt).

The lab needs Linux with `bwrap`, `Xvfb`, `xdotool` and Java 8:

```
python3 lab/play.py <file with eula=true> <new folder> 1.8.9 forge --server vanilla
```

## License

[GPL-3.0-only](LICENSE)
