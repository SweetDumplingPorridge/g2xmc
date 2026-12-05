#!/usr/bin/env python3
"""Minimal RCON client (standard library only) for the local dev server."""
import os
import socket
import struct
import sys

HOST, PORT, PASSWORD = "127.0.0.1", 25575, "g2dev"


def pack(req_id: int, req_type: int, body: str) -> bytes:
    payload = body.encode("utf-8") + b"\x00\x00"
    return struct.pack("<iii", len(payload) + 8, req_id, req_type) + payload


def recv_packet(sock: socket.socket) -> tuple[int, int, str]:
    raw_len = sock.recv(4)
    if len(raw_len) < 4:
        raise RuntimeError("connection closed")
    (length,) = struct.unpack("<i", raw_len)
    data = b""
    while len(data) < length:
        chunk = sock.recv(length - len(data))
        if not chunk:
            raise RuntimeError("connection closed mid-packet")
        data += chunk
    req_id, req_type = struct.unpack("<ii", data[:8])
    return req_id, req_type, data[8:-2].decode("utf-8", "replace")


def main() -> int:
    commands = sys.argv[1:]
    # `/locate structure` can take a minute on a fresh world (it walks outward
    # ring by ring), so the read timeout must be generous; a 20 s cap made the
    # tool report "connection closed" instead of the coordinates.
    timeout = float(os.environ.get("G2_RCON_TIMEOUT", "180"))
    with socket.create_connection((HOST, PORT), timeout=timeout) as sock:
        sock.sendall(pack(1, 3, PASSWORD))
        auth_id, _, _ = recv_packet(sock)
        if auth_id == -1:
            raise SystemExit("rcon authentication failed")
        for index, command in enumerate(commands, start=2):
            sock.sendall(pack(index, 2, command))
            _, _, response = recv_packet(sock)
            print(f"$ {command}\n{response}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
