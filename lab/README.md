# Early client tests

Build the mod first. From the repository root, pass an existing accepted EULA file and a new output directory.

```sh
python3 -B lab/play.py /path/to/eula.txt lab/run/early-123 1.2.3 ornithe --server fixture
```

For 1.0, 1.1 and 1.2.1–1.2.3 the Mojang manifests omit the server download. The loopback fixture runs inside the lab sandbox. It gives the real client two tab-list entries and enough login data to open chat. The test checks local commands, keyboard selection, names, chat delivery and history. Its `result.json` records `fixture`. This leaves gameplay and compatibility with the original server unverified.

Use `--server /path/to/server.jar` for a native pre-1.3 server or `--boot-only` to record just the client startup. From 1.2.5 onward the default uses the matching vanilla server.
