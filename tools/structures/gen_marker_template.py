#!/usr/bin/env python3
"""Generate the Marker structure template used by the Jigsaw worldgen structure.

26.2 only loads templates from data packs as gzip-compressed NBT
(`data/<namespace>/structure/<path>.nbt`); the SNBT reader is reserved for the
dev-only test-structure directory. Keeping the generator in the repo means the
binary asset stays reviewable: this file is the source of truth.

Layout (template local coordinates, 7 x 4 x 7):

    y=0     7x7 Marker base platform
    y=1..3  Marker core pillar at (3, y, 3)
    y=1     two necromorph spawners at (1, 1, 5) and (5, 1, 5)
    y=1     supply chest at (3, 1, 6)
    y=1..3  air everywhere else in the footprint

The air volume is not decoration: `StructureTemplate.placeInWorld` writes every
listed block, so air entries are what clear trees, tall grass and terrain that
would otherwise poke through a Marker placed in a forest. Dropping them (the
first version of this template) left leaves hanging inside the pillar.

Usage:  python tools/structures/gen_marker_template.py
Output: src/main/resources/data/g2xmc/structure/marker/marker.nbt
"""

from __future__ import annotations

import gzip
import struct
from pathlib import Path

# SharedConstants.getCurrentVersion().dataVersion() for Minecraft 26.2.
DATA_VERSION = 4903

SIZE = (7, 4, 7)

TAG_INT = 3
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10


class ListTag:
    """List payload: NBT lists are homogeneous, so the element tag is explicit."""

    def __init__(self, element_tag: int, items: list) -> None:
        self.element_tag = element_tag
        self.items = items


def _tag_of(value) -> int:
    if isinstance(value, bool):
        raise TypeError("booleans are not needed by structure templates")
    if isinstance(value, int):
        return TAG_INT
    if isinstance(value, str):
        return TAG_STRING
    if isinstance(value, ListTag):
        return TAG_LIST
    if isinstance(value, dict):
        return TAG_COMPOUND
    raise TypeError(f"unsupported NBT value {value!r}")


def _write_payload(out: bytearray, tag: int, value) -> None:
    if tag == TAG_INT:
        out += struct.pack(">i", value)
    elif tag == TAG_STRING:
        encoded = value.encode("utf-8")
        out += struct.pack(">H", len(encoded))
        out += encoded
    elif tag == TAG_LIST:
        out += struct.pack(">b", value.element_tag)
        out += struct.pack(">i", len(value.items))
        for item in value.items:
            _write_payload(out, value.element_tag, item)
    elif tag == TAG_COMPOUND:
        for name, child in value.items():
            child_tag = _tag_of(child)
            out += struct.pack(">b", child_tag)
            _write_payload(out, TAG_STRING, name)
            _write_payload(out, child_tag, child)
        out += struct.pack(">b", 0)
    else:
        raise ValueError(f"unsupported tag id {tag}")


def write_nbt(path: Path, root: dict) -> None:
    # Root tag header: tag id, then the (empty) root name.
    payload = bytearray(struct.pack(">b", TAG_COMPOUND))
    _write_payload(payload, TAG_STRING, "")
    _write_payload(payload, TAG_COMPOUND, root)
    with gzip.open(path, "wb", compresslevel=9) as handle:
        handle.write(bytes(payload))


# --- layout -------------------------------------------------------------------

CHEST_NBT = {
    "id": "minecraft:chest",
    "LootTable": "minecraft:chests/simple_dungeon",
}

PALETTE = [
    "minecraft:air",
    "g2xmc:marker_base",
    "g2xmc:marker",
    "g2xmc:necro_spawner",
    "minecraft:chest",
]


def build_template() -> dict:
    palette_index = {name: index for index, name in enumerate(PALETTE)}
    blocks: list[dict] = []
    occupied: set[tuple[int, int, int]] = set()

    def put(x: int, y: int, z: int, name: str, nbt: dict | None = None) -> None:
        block = {"pos": ListTag(TAG_INT, [x, y, z]), "state": palette_index[name]}
        if nbt is not None:
            block["nbt"] = nbt
        blocks.append(block)
        occupied.add((x, y, z))

    for x in range(SIZE[0]):
        for z in range(SIZE[2]):
            put(x, 0, z, "g2xmc:marker_base")

    for y in range(1, SIZE[1]):
        put(3, y, 3, "g2xmc:marker")

    put(1, 1, 5, "g2xmc:necro_spawner")
    put(5, 1, 5, "g2xmc:necro_spawner")
    put(3, 1, 6, "minecraft:chest", CHEST_NBT)

    # Air fills the rest of the platform volume so placement clears vegetation.
    for y in range(1, SIZE[1]):
        for x in range(SIZE[0]):
            for z in range(SIZE[2]):
                if (x, y, z) not in occupied:
                    put(x, y, z, "minecraft:air")

    return {
        "DataVersion": DATA_VERSION,
        "size": ListTag(TAG_INT, [SIZE[0], SIZE[1], SIZE[2]]),
        "palette": ListTag(TAG_COMPOUND, [{"Name": name} for name in PALETTE]),
        "blocks": ListTag(TAG_COMPOUND, blocks),
        "entities": ListTag(TAG_COMPOUND, []),
    }


def main() -> None:
    root = Path(__file__).resolve().parents[2]
    target = root / "src/main/resources/data/g2xmc/structure/marker/marker.nbt"
    target.parent.mkdir(parents=True, exist_ok=True)
    write_nbt(target, build_template())
    print(f"wrote {target.relative_to(root)} ({target.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
