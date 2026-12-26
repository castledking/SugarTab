# The SugarTab protocol, version 1

A server that speaks this gives SugarTab what the old protocol has no place for: the shape of every command, tooltips, and what is wrong with a command. Without it, SugarTab uses the Tab completion of the old protocol.

## Rules

- **The client speaks first.** A server never sends anything before it got a `HELLO`. Players without SugarTab never get a message.
- A server that does not know the channel ignores `HELLO`, as all servers do with channels that they do not know. The client then stays with the old protocol.
- Everything that a server sends is what this player may see. The tree has the commands that the player's own command list has, after permissions and after all plugins that hide commands. Answers have nothing that is not in this tree.
- Both sides drop what they cannot read. Nobody is disconnected for it.

## Transport

Plugin messages on the channel `sugartab:v1`. The name is short enough for versions before 1.13 and has the namespace that later ones want, so it can pass through translators that preserve namespaced plugin messages. See the [tested routes](compatibility.md#through-a-translator). No message is longer than 30,000 bytes.

Minecraft 1.0 and Beta have no plugin messages. See [compatibility.md](compatibility.md) for what this means.

## Types

| Type | Bytes |
| --- | --- |
| number | Variable length, 7 bits per byte, lowest first, highest bit set when more follow |
| fixed | 8 bytes, highest first |
| text | number of bytes, then UTF-8 |
| list | number of entries, then the entries |

Every message starts with a number that says what it is.

## From the client

| Message | Content |
| --- | --- |
| 1 `HELLO` | number: oldest version that it speaks, number: newest version, text: its own version and game, fixed: id of the tree that it still has, or 0 |
| 2 `REQUEST` | number: id, higher than the one before, text: the command up to the cursor, with its slash |
| 3 `STOP` | Nothing. The player turned this off, so the server forgets about it until the next `HELLO` |

The client starts a fresh negotiation with tree id zero on every world change because a proxy can switch backends. A server may get it several times.

## From the server

| Message | Content |
| --- | --- |
| 1 `WELCOME` | number: version that both speak, number: most requests per second, number: longest text in letters |
| 2 `TREE` | fixed: id, number: this part from 0 on, number: how many parts, then the bytes of the part until the end of the message |
| 3 `ANSWER` | number: id of the request, number: start and number: end of what a suggestion replaces, list of suggestions with text: suggestion and text: tooltip or nothing, list of spans, number: position of the error + 1 or 0, text: error or nothing |

Without suggestions, start and end are 0 and mean nothing.

A span is three numbers: start, length, and 0 for a literal or 1 for an argument.

`TREE` comes after the first `WELCOME`, and again when the player's commands change. The id belongs to the content: the same commands have the same id, also on another server. A server does not send a tree that the client has.

A server answers one request at a time. When more come in, only the newest one gets an answer. The client only looks at answers to its last request.

## The tree

The parts together are compressed with zlib. Inside:

1. A list of texts. Everything below names them by their position.
2. A list of nodes. The first one is the root.

| Node | |
| --- | --- |
| number: flags | 0 to 3 together: 0 root, 1 literal, 2 argument. 4: a command can end here. 8: goes on somewhere else. 16: has a description. 32: has a range |
| number: name | For literals and arguments |
| number: type, number: shape | For arguments. The type is what Minecraft calls it, like `minecraft:integer`, or `brigadier:integer` before 26.4. Only the part after the colon counts |
| fixed: least, fixed: most | With flag 32, as doubles |
| number: description | With flag 16 |
| list of numbers: children | Positions of nodes |
| number: where it goes on | With flag 8. The position of a node whose children come next |

The shape says where an argument ends, so the client does not need to know every type:

| Shape | The argument ends |
| --- | --- |
| 0 word | At the next space |
| 1 rest | Never |
| 2 quotable | At the next space, or at the closing quote |
| 3 nested | At the next space outside of brackets and quotes |
| 4 + n | After n words |

## Examples

[protocol-examples.txt](protocol-examples.txt) has one of each message in hexadecimal. The tests of the client and of Sugarcane both read this file.

- `hello`: versions 1 to 1, `0.1.0 1.8.9 forge`, tree `0x1122334455667788`
- `request`: id 300, `/give Zoë `
- `welcome`: version 1, 20 requests per second, 256 letters
- `answer`: to 300, replaces 6 to 8 with `Zoë`, or with `Zorro` and the tooltip `A fox`. A literal from 1 to 5 and an argument from 6 to 8
- `error`: to 301, at position 6: `No player was found`
- `tree`: id 7, the second of two parts, with one byte
