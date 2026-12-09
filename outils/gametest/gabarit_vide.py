#!/usr/bin/env python3
"""Écrit un gabarit de GameTest vide 3x3x3 (NBT gzip, structure vanilla) : fixture de test, pas une structure du monde."""
import gzip
import struct
import sys

TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def name(n: str) -> bytes:
    b = n.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def tag(t: int, n: str, payload: bytes) -> bytes:
    return bytes([t]) + name(n) + payload


def build() -> bytes:
    size = bytes([TAG_INT]) + struct.pack(">i", 3) + struct.pack(">iii", 3, 3, 3)
    size_tag = tag(TAG_LIST, "size", size)
    air = tag(TAG_STRING, "Name", name("minecraft:air")) + bytes([TAG_END])
    palette = tag(TAG_LIST, "palette", bytes([TAG_COMPOUND]) + struct.pack(">i", 1) + air)
    blocks = tag(TAG_LIST, "blocks", bytes([TAG_END]) + struct.pack(">i", 0))
    entities = tag(TAG_LIST, "entities", bytes([TAG_END]) + struct.pack(">i", 0))
    data_version = tag(TAG_INT, "DataVersion", struct.pack(">i", 3465))
    body = data_version + size_tag + palette + blocks + entities + bytes([TAG_END])
    return bytes([TAG_COMPOUND]) + name("") + body


if __name__ == "__main__":
    out = sys.argv[1]
    with gzip.open(out, "wb") as f:
        f.write(build())
