# What works where

A build that compiles is not a supported build. Each cell names the last step that the build passed:

| Step | Passed when |
| --- | --- |
| compiled | It links against the real game, and every mixin finds its target |
| booted | The game reached its menu with the mod |
| connected | It joined a server |
| **works** | The whole play-through in [lab/play.py](../lab/play.py) passed in the real game: the list while typing, Tab and Shift+Tab, arrows, a finished command that reaches the server, mouse and wheel, Escape, names in chat, history, turning it off and on |

## Clients

| Minecraft | Ornithe | Legacy Fabric | Forge |
| --- | --- | --- | --- |
| 1.12.2 | works | works | works |
| 1.8.9 | works | works | works |

All of this on Linux, against the official server of the same version.

## Servers

| What the server has | Since | SugarTab uses |
| --- | --- | --- |
| Nothing | Beta 1.7.3 to 1.2.5 | Names of players and earlier commands |
| Tab completion packets | 1.3.1 | The server's answers, one request at a time, and never fast enough to be taken for spam |
| [SugarTab protocol](protocol.md) | | The player's commands with their arguments, tooltips, errors |

## Loaders that exist

What there is to build on. It says nothing about SugarTab.

| Minecraft | Ornithe | Legacy Fabric | Forge | Other |
| --- | --- | --- | --- | --- |
| 1.12.2 | yes | yes | 14.23.5 | |
| 1.11.2, 1.10.2, 1.9.4 | yes | yes | yes | |
| 1.9 to 1.9.3 | yes | | 1.9 only | |
| 1.8.9 | yes | yes | 11.15.1 | |
| 1.8 to 1.8.8 | yes | yes | 1.8 and 1.8.8 | |
| 1.7.10 | yes | yes | 10.13.4 | |
| 1.7.2 to 1.7.9 | yes | not 1.7.9 | 1.7.2 only | |
| 1.3.1 to 1.6.4 | yes | yes | not 1.3.1 | |
| 1.0 to 1.2.5 | yes | | 1.1, 1.2.3 to 1.2.5 | |
| Beta 1.8, 1.8.1 | yes | | | |
| Beta 1.7.3 | yes | | | Babric |

Legacy Fabric builds do not load with Ornithe or the other way around, because they use different names for the game. Quilt loads the Ornithe builds where Ornithe supports it, which is not tested yet.

## Through a translator

A server may be behind ViaVersion, or a client behind ViaProxy.

| Client | Translated to a modern server by | Tab completion | SugarTab protocol |
| --- | --- | --- | --- |
| 1.9 to 1.12.2 | ViaBackwards | yes, without tooltips | passes |
| 1.7.2 to 1.8.9 | ViaBackwards and ViaRewind | yes, without tooltips | passes |
| 1.0 to 1.6.4 | nothing. ViaProxy only passes them on to servers of their version | | |
| Beta 1.7.3 | ViaProxy with Beta2Release | the old protocol has none | needs an adapter in the proxy |

This is from their source code. It gets tested before a version is called supported.
