"""A tiny loopback peer for the clients whose Mojang manifests lack a server download.

Send only the login, tab list, spawn and position needed to open chat. No world or commands are simulated.
"""
import socket
import struct
import sys

PROTOCOL = {"1.0": 22, "1.1": 23, "1.2.1": 28, "1.2.2": 28, "1.2.3": 28}


def text(value):
    return struct.pack(">H", len(value)) + value.encode("utf-16-be")


def join(version):
    # Login (entity ID, empty name, optional seed and level type, mode, dimension, difficulty, height, slots).
    packets = struct.pack(">Bi", 1, 100) + text("")
    if version in ("1.0", "1.1"):
        packets += struct.pack(">q", 0)
    if version != "1.0":
        packets += text("default")
    if version in ("1.0", "1.1"):
        packets += struct.pack(">iBBBB", 1, 0, 0, 128, 5)
    else:
        packets += struct.pack(">iiBBB", 1, 0, 0, 0, 5)
    for name in ("Tester", "LabPlayer"):
        packets += bytes([201]) + text(name) + struct.pack(">bh", 1, 25)
    packets += struct.pack(">Biii", 6, 0, 64, 0)
    return packets + struct.pack(">BddddffB", 13, 0.0, 65.62, 64.0, 0.0, 0.0, 0.0, 1)


def serve(version):
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 25565))
        listener.listen(1)
        print("Early fixture ready")
        connection, _ = listener.accept()
        with connection, connection.makefile("rb") as incoming:
            if incoming.read(1) != b"\x02":
                raise ValueError("Expected a handshake packet")
            incoming.read(struct.unpack(">H", incoming.read(2))[0] * 2)
            connection.sendall(b"\x02" + text("-"))
            if incoming.read(1) != b"\x01":
                raise ValueError("Expected a login packet")
            protocol, = struct.unpack(">I", incoming.read(4))
            if protocol != PROTOCOL[version]:
                raise ValueError(f"Unexpected protocol {protocol} for {version}")
            print("Login protocol", protocol)
            connection.sendall(join(version))
            # Ignore movement and keep-alives. Match the entire chat packet, including its ID and length.
            expected = b"\x03" + text("hi Tester")
            recent = b""
            while True:
                part = incoming.read(1)
                if not part:
                    break
                recent = (recent + part)[-len(expected):]
                if recent == expected:
                    print("Fixture received hi Tester")


if __name__ == "__main__":
    serve(sys.argv[1])
