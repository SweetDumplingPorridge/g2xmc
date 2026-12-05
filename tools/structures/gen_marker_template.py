#!/usr/bin/env python3
"""Generate the Marker structure templates used by the Jigsaw worldgen structure.

26.2 only loads templates from data packs as gzip-compressed NBT
(`data/<namespace>/structure/<path>.nbt`); the SNBT reader is reserved for the
dev-only test-structure directory. Keeping the generator in the repo means the
binary asset stays reviewable: this file is the source of truth.

Three templates are emitted, because a Marker is a Jigsaw structure with a core
piece and optional side wings:

    marker/marker.nbt         core, 7 x 4 x 7
        y=0      7x7 Marker base platform
        y=1..3   Marker core pillar at (3, y, 3)
        y=1      two necromorph spawners at (1, 1, 5) and (5, 1, 5)
        y=1      supply chest at (3, 1, 6)
        y=1..3   air everywhere else in the footprint
        y=1      side connectors at (0, 1, 3) facing west and (6, 1, 3) facing east
        y=0      anchor jigsaw at (3, 0, 3), name `g2xmc:marker/root`

    marker/side_spawner.nbt   wing, 4 x 3 x 5, one necromorph spawner
    marker/side_cache.nbt     wing, 4 x 3 x 5, one loot chest

The air volume is not decoration: `StructureTemplate.placeInWorld` writes every
listed block, so air entries are what clear trees, tall grass and terrain that
would otherwise poke through a Marker placed in a forest. Dropping them (the
first version of this template) left leaves hanging inside the pillar.

Jigsaw block format was copied from a vanilla village template
(`plains_accessory_1`): the block is `minecraft:jigsaw` with an `orientation`
property (`<front>_<top>`), and the block entity carries `name`, `target`,
`pool`, `joint` and `final_state`. The anchor uses `final_state:
g2xmc:marker_base` so replacing it does not punch a hole in the platform; every
other connector resolves to air.

Usage:  python tools/structures/gen_marker_template.py
Output: src/main/resources/data/g2xmc/structure/marker/{marker,side_spawner,side_cache}.nbt
"""

from __future__ import annotations

import gzip
import struct
from pathlib import Path

# SharedConstants.getCurrentVersion().dataVersion() for Minecraft 26.2.
DATA_VERSION = 4903

CORE_SIZE = (7, 4, 7)
WING_SIZE = (4, 3, 5)

# Jigsaw ids. `side` is the connector name/target pair; the wing itself points at
# `minecraft:empty` so a wing can never grow another wing (`canAttach` requires
# source.target == target.name), and the depth of the structure stays 2.
SIDE = "g2xmc:marker/side"
ROOT = "g2xmc:marker/root"
WING_CONTENT_XZ = (1, 2)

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


# --- blocks -------------------------------------------------------------------

AIR = "minecraft:air"
BASE = "g2xmc:marker_base"
PILLAR = "g2xmc:marker"
SPAWNER = "g2xmc:necro_spawner"
CHEST = "minecraft:chest"

CHEST_NBT = {"id": "minecraft:chest", "LootTable": "minecraft:chests/simple_dungeon"}
CACHE_CHEST_NBT = {"id": "minecraft:chest", "LootTable": "minecraft:chests/stronghold_corridor"}


class Palette:
    """Stable block palette: index -> (name, properties), deduplicated by key."""

    def __init__(self) -> None:
        self._entries: list[tuple[str, dict[str, str]]] = []
        self._index: dict[tuple[str, tuple[tuple[str, str], ...]], int] = {}

    def add(self, name: str, properties: dict[str, str] | None = None) -> int:
        key = (name, tuple(sorted((properties or {}).items())))
        if key not in self._index:
            self._index[key] = len(self._entries)
            self._entries.append((name, dict(properties or {})))
        return self._index[key]

    def as_list(self) -> ListTag:
        entries = []
        for name, properties in self._entries:
            entry = {"Name": name}
            if properties:
                entry["Properties"] = properties
            entries.append(entry)
        return ListTag(TAG_COMPOUND, entries)

    def __len__(self) -> int:
        return len(self._entries)


class Builder:
    """Collects blocks for one template; one entry per cell, later writes win."""

    def __init__(self, size: tuple[int, int, int]) -> None:
        self.size = size
        self.palette = Palette()
        self.blocks: list[dict] = []
        self.occupied: set[tuple[int, int, int]] = set()
        self._slot: dict[tuple[int, int, int], int] = {}

    def put(self, x: int, y: int, z: int, name: str, nbt: dict | None = None,
            properties: dict[str, str] | None = None) -> None:
        block = {"pos": ListTag(TAG_INT, [x, y, z]), "state": self.palette.add(name, properties)}
        if nbt is not None:
            block["nbt"] = nbt
        cell = (x, y, z)
        if cell in self._slot:
            # A connector replaces whatever occupied the cell (the platform block
            # under the anchor, or the air cell behind a side connector); keeping
            # both entries would make the file order dependent.
            self.blocks[self._slot[cell]] = block
        else:
            self._slot[cell] = len(self.blocks)
            self.blocks.append(block)
        self.occupied.add(cell)

    def jigsaw(self, x: int, y: int, z: int, orientation: str, name: str, target: str,
               pool: str, final_state: str) -> None:
        self.put(x, y, z, "minecraft:jigsaw",
                 nbt={
                     "id": "minecraft:jigsaw",
                     "name": name,
                     "target": target,
                     "pool": pool,
                     "joint": "aligned",
                     "final_state": final_state,
                 },
                 properties={"orientation": orientation})

    def fill_air(self, y_from: int, y_to: int) -> None:
        for y in range(y_from, y_to):
            for x in range(self.size[0]):
                for z in range(self.size[2]):
                    if (x, y, z) not in self.occupied:
                        self.put(x, y, z, AIR)

    def to_nbt(self) -> dict:
        return {
            "DataVersion": DATA_VERSION,
            "size": ListTag(TAG_INT, list(self.size)),
            "palette": self.palette.as_list(),
            "blocks": ListTag(TAG_COMPOUND, self.blocks),
            "entities": ListTag(TAG_COMPOUND, []),
        }


def build_core() -> dict:
    b = Builder(CORE_SIZE)
    for x in range(CORE_SIZE[0]):
        for z in range(CORE_SIZE[2]):
            b.put(x, 0, z, BASE)

    for y in range(1, CORE_SIZE[1]):
        b.put(3, y, 3, PILLAR)

    b.put(1, 1, 5, SPAWNER)
    b.put(5, 1, 5, SPAWNER)
    b.put(3, 1, 6, CHEST, CHEST_NBT)

    # Connectors sit one block above the platform so an attached wing keeps its
    # floor flush with the base layer (`deltaY == 0` for a matching local Y).
    b.jigsaw(0, 1, 3, "west_up", SIDE, SIDE, SIDE, AIR)
    b.jigsaw(6, 1, 3, "east_up", SIDE, SIDE, SIDE, AIR)

    # Anchor used by `/g2 marker` and the dev demo to assemble the same pieces
    # worldgen does; it resolves back to the platform block so no hole is cut.
    b.jigsaw(3, 0, 3, "up_north", ROOT, "minecraft:empty", "minecraft:empty", BASE)

    b.fill_air(1, CORE_SIZE[1])
    return b.to_nbt()


def build_wing(content: str, content_nbt: dict | None) -> dict:
    """A 4x3x5 alcove that opens towards the parent on its +X edge."""
    b = Builder(WING_SIZE)
    width, _, depth = WING_SIZE

    for x in range(width):
        for z in range(depth):
            b.put(x, 0, z, BASE)

    # One-block-high parapet on the three outer sides, open towards the Marker.
    for x in range(width):
        for z in range(depth):
            if x == 0 or z == 0 or z == depth - 1:
                b.put(x, 1, z, BASE)

    cx, cz = WING_CONTENT_XZ
    b.put(cx, 1, cz, content, content_nbt)

    # The wing's own connector: front faces the parent, but its target is empty
    # so the depth-2 structure can never chain another wing onto it.
    b.jigsaw(width - 1, 1, depth // 2, "east_up", SIDE, "minecraft:empty",
             "minecraft:empty", AIR)

    b.fill_air(1, WING_SIZE[1])
    return b.to_nbt()


def main() -> None:
    root = Path(__file__).resolve().parents[2]
    out_dir = root / "src/main/resources/data/g2xmc/structure/marker"
    out_dir.mkdir(parents=True, exist_ok=True)

    targets = {
        "marker.nbt": build_core(),
        "side_spawner.nbt": build_wing(SPAWNER, None),
        "side_cache.nbt": build_wing(CHEST, CACHE_CHEST_NBT),
    }
    for name, tag in targets.items():
        write_nbt(out_dir / name, tag)
        print(f"wrote {(out_dir / name).relative_to(root)} ({(out_dir / name).stat().st_size} bytes)")


if __name__ == "__main__":
    main()
