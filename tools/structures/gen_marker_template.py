"""Generate the split Marker, two attachable wings and their dimension palettes.
Run with python tools/structures/gen_marker_template.py. The root jigsaw is at
floor height. /g2 marker therefore uses the same entrance and datum as worldgen.
"""
from __future__ import annotations

import gzip
import json
import struct
from pathlib import Path

# SharedConstants.getCurrentVersion().dataVersion() for Minecraft 26.2.
DATA_VERSION = 4903

CORE_SIZE = (15, 19, 15)
FLOOR = 3
WING_SIZE = (6, 10, 9)

# Jigsaw ids. `side` is the connector name/target pair; the wing itself points at
# `minecraft:empty` so a wing can never grow another wing (`canAttach` requires
# source.target == target.name), and the depth of the structure stays 2.
SIDE = "g2xmc:marker/side"
ROOT = "g2xmc:marker/root"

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
    with gzip.GzipFile(filename=str(path), mode="wb", compresslevel=9, mtime=0) as handle:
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
        assert all(0 <= n < size for n, size in zip((x, y, z), self.size)), (x, y, z)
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


# The two branches turn in opposite directions around a continuous air gap.
# Each row is (left outer, left inner, right inner, right outer, depth offset).
FORK = [
    (-2, -1, 1, 2, 0), (-2, -1, 1, 2, 0), (-2, -1, 1, 2, 0),
    (-2, -1, 1, 2, 0), (-3, -1, 1, 2, 1), (-3, -2, 1, 3, 1),
    (-3, -2, 2, 3, 1), (-4, -2, 2, 3, 1), (-4, -3, 2, 4, 1),
    (-4, -3, 2, 4, 0), (-4, -3, 2, 3, 0), (-4, -3, 1, 2, 0),
    (-3, -2, 1, 1, -1), (-3, -2, None, None, -1), (-2, -1, None, None, -1),
]
# edge masonry, broken face, buttress, signal stripe, dark ribs
PALETTES = {
    "": ("deepslate_tiles", "cracked_deepslate_tiles", "chiseled_deepslate", "red_nether_bricks", "smooth_basalt"),
    "_nether": ("polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "chiseled_nether_bricks",
                "nether_wart_block", "blackstone"),
    "_end": ("end_stone_bricks", "end_stone", "purpur_pillar", "purpur_block", "polished_blackstone"),
}


def mc(name: str) -> str:
    return name if ":" in name else "minecraft:" + name


def plinth(b: Builder, palette: tuple[str, ...]) -> None:
    edge, broken, foot, _, rib = palette
    w, _, d = b.size
    for x in range(w):
        for z in range(d):
            rim = min(x, z, w-1-x, d-1-z)
            # Three courses skirt the slope and keep the wing floors supported.
            for y in range(FLOOR):
                wall = foot if (x + z) % 4 == 0 else rib if y == 0 else edge
                b.put(x, y, z, mc(wall if rim == 0 else "cobbled_deepslate"))
            surface = broken if (x*5 + z*7) % 9 < 2 else edge
            if rim == 0 and (x+z) % 3 == 0:
                surface = foot
            b.put(x, FLOOR, z, mc(surface))


def build_core(suffix: str = "") -> dict:
    b = Builder(CORE_SIZE)
    edge, _, foot, vein, rib = PALETTES[suffix]
    plinth(b, PALETTES[suffix])

    def set_at(x, y, z, name, nbt=None, props=None):
        b.put(7 + x, FLOOR + y, 7 + z, mc(name), nbt, props)

    # Four broken obsidian paths converge on the live eye. Entry faces -Z.
    for i in range(-7, 8):
        set_at(i, 0, 0, "obsidian")
        set_at(0, 0, i, "obsidian")
        for sign in (-1, 1):
            if abs(i) in (2, 3, 6):
                set_at(sign, 0, i, vein)
            set_at(i, 0, sign * (2 + abs(i)//2), "blackstone")
            if abs(i) in (3, 4):
                set_at(i, 0, sign, vein)
    for dx in (-1, 1):
        for dz in (-1, 1):
            # Staggered broken outriggers, with space to run past all four corners.
            for a, h in ((6, 3), (5, 2)):
                for y in range(1, h+1):
                    set_at(dx*a, y, dz*6, foot if y == h else edge)
            set_at(dx*6, 4, dz*6, "polished_blackstone_slab")
            set_at(dx*5, 1, dz*3, foot)
            if dx != dz:
                set_at(dx*4, 1, dz*3, edge)
            set_at(dx*3, 1, dz*5, "polished_blackstone_slab")
            set_at(dx*2, 1, dz*5, edge)
    # Exposed cages at opposite approaches. Cache and firing step remain
    # accessible regardless of the random pair of optional wings.
    set_at(-4, 1, -2, SPAWNER)
    set_at(4, 1, 2, SPAWNER)
    set_at(-5, 1, 2, CHEST, CHEST_NBT, {"facing": "east"})
    for i in range(4, 7):
        set_at(i, 1, -2, edge)
    set_at(6, 1, -1, "polished_blackstone_slab")
    for sign in (-1, 1):
        for d in (-1, 1):
            for i in range(1, 4):
                for y in range(1, 5-i):
                    set_at(sign*i, y, d*2, vein if y == 4-i else rib)
    for y, (left, li, ri, right, twist) in enumerate(FORK, 1):
        for outer, inner, sign in ((left, li, -1), (right, ri, 1)):
            if outer is None:
                continue
            depth = 1 if y <= 11 and outer != inner else 0
            for x in range(min(outer, inner), max(outer, inner)+1):
                for dz in range(-depth, depth+1):
                    mat = "obsidian" if dz == 0 else rib
                    if x == inner and y in (3, 6, 10, 13):
                        mat = "magma_block"
                    elif x == inner and y not in (1, 5, 9, 12, 15):
                        mat = vein
                    elif x == outer and y % 4 == 0:
                        mat = "polished_blackstone"
                    set_at(x, y, sign*twist + dz, mat)
            if y in (4, 7, 10):
                set_at(outer + sign, y, sign*twist, "polished_blackstone_slab")
            if y in (5, 8, 11):
                set_at(outer + sign, y, sign*twist, "blackstone")
            if y == 13:
                set_at(inner, y, 0, "obsidian")
    set_at(0, 1, 0, BASE)
    set_at(0, 2, 0, PILLAR, props={"lit": "true"})
    set_at(0, 3, 0, "chiseled_polished_blackstone")
    for z in (-1, 1):
        set_at(0, 1, z, "polished_blackstone_slab")
    for x, orient in ((0, "west_up"), (14, "east_up")):
        b.jigsaw(x, FLOOR+1, 7, orient, SIDE, SIDE, SIDE, AIR)
    b.jigsaw(7, FLOOR, 7, "up_north", ROOT, "minecraft:empty", "minecraft:empty", BASE)
    b.fill_air(FLOOR + 1, CORE_SIZE[1])
    return b.to_nbt()


def build_wing(content: str, content_nbt: dict | None) -> dict:
    b = Builder(WING_SIZE)
    plinth(b, PALETTES[""])
    for z in (0, 8):
        for x in (0, 1, 4):
            b.put(x, FLOOR+1, z, BASE)
        for y in range(2, 5 if z else 3):
            b.put(0, FLOOR+y, z, mc("blackstone"))
        b.put(2, FLOOR+1, z, mc("polished_blackstone_slab"))
    for z in range(2, 7):
        b.put(0, FLOOR+1, z, BASE)
        b.put(3, FLOOR, z, mc("blackstone"))
    if content == CHEST:
        for z in (2, 6):
            for y in range(1, 4):
                b.put(1, FLOOR+y, z, mc("polished_blackstone_bricks"))
        for z in range(2, 7):
            b.put(1, FLOOR+4, z, mc("deepslate_tile_slab"))
            b.put(2, FLOOR+4, z, mc("deepslate_tile_slab"))
    else:
        for z in (3, 5):
            b.put(1, FLOOR+2, z, mc("red_nether_bricks"))
            b.put(1, FLOOR+1, z, mc("obsidian"))
    b.put(1, FLOOR+1, 4, content, content_nbt, {"facing": "east"} if content == CHEST else None)
    b.jigsaw(5, FLOOR+1, 4, "east_up", SIDE, "minecraft:empty", "minecraft:empty", AIR)
    b.fill_air(FLOOR+1, WING_SIZE[1])
    return b.to_nbt()


def main() -> None:
    data = Path(__file__).resolve().parents[2] / "src/main/resources/data/g2xmc"
    out = data / "structure/marker"
    pool = data / "worldgen/template_pool/marker"
    for suffix in PALETTES:
        name = "marker" + suffix
        write_nbt(out / (name + ".nbt"), build_core(suffix))
        start = json.loads((pool / "start.json").read_text(encoding="utf8"))
        start["elements"][0]["element"]["location"] = "g2xmc:marker/" + name
        if suffix:
            (pool / ("start" + suffix + ".json")).write_text(json.dumps(start, indent=2)+"\n", encoding="utf8", newline="\n")
    write_nbt(out / "side_spawner.nbt", build_wing(SPAWNER, None))
    write_nbt(out / "side_cache.nbt", build_wing(CHEST, CACHE_CHEST_NBT))


if __name__ == "__main__":
    main()
