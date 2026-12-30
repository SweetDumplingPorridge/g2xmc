#!/usr/bin/env python3
"""Generate the original supply_camp and infection_nest field-site structures.

Writes gzip-compressed 26.2 structure templates plus their structure, structure
set, template-pool and biome-tag JSON. No Marker file is read or changed.

Usage:
    python tools/structures/gen_field_sites.py
    python tools/structures/gen_field_sites.py --check

--check verifies every generated resource byte-for-byte and never writes files.
"""

from __future__ import annotations

import argparse
import gzip
import io
import json
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "src/main/resources/data/g2xmc"

# SharedConstants.getCurrentVersion().dataVersion() for Minecraft 26.2.
DATA_VERSION = 4903

TAG_INT = 3
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10


class ListTag:
    """NBT list with an explicit homogeneous element tag."""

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


def nbt_bytes(root: dict) -> bytes:
    payload = bytearray(struct.pack(">b", TAG_COMPOUND))
    _write_payload(payload, TAG_STRING, "")
    _write_payload(payload, TAG_COMPOUND, root)

    # mtime=0 and an empty header filename make repeated runs byte-identical.
    buffer = io.BytesIO()
    with gzip.GzipFile(filename="", mode="wb", fileobj=buffer,
                       compresslevel=9, mtime=0) as handle:
        handle.write(bytes(payload))
    return buffer.getvalue()


AIR = "minecraft:air"
EMPTY = "minecraft:empty"

COARSE_DIRT = "minecraft:coarse_dirt"
WHITE_WOOL = "minecraft:white_wool"
RED_WOOL = "minecraft:red_wool"
GRAY_WOOL = "minecraft:gray_wool"
OAK_FENCE = "minecraft:oak_fence"
OAK_LOG = "minecraft:oak_log"
HAY_BLOCK = "minecraft:hay_block"
CAMPFIRE = "minecraft:campfire"
CRAFTING_TABLE = "minecraft:crafting_table"
CHEST = "minecraft:chest"
CAMP_TERMINAL = "g2xmc:camp_terminal"

NETHERRACK = "minecraft:netherrack"
SOUL_SOIL = "minecraft:soul_soil"
NETHER_WART_BLOCK = "minecraft:nether_wart_block"
BONE_BLOCK = "minecraft:bone_block"
MANGROVE_ROOTS = "minecraft:mangrove_roots"
CRIMSON_STEM = "minecraft:crimson_stem"
SHROOMLIGHT = "minecraft:shroomlight"
NECRO_SPAWNER = "g2xmc:necro_spawner"

STONE_BRICKS = "minecraft:stone_bricks"
MOSSY_STONE_BRICKS = "minecraft:mossy_stone_bricks"
CRACKED_STONE_BRICKS = "minecraft:cracked_stone_bricks"
CHISELED_STONE_BRICKS = "minecraft:chiseled_stone_bricks"
POLISHED_ANDESITE = "minecraft:polished_andesite"
SEA_LANTERN = "minecraft:sea_lantern"

CHEST_FIELD_SITE = "g2xmc:chests/field_site"

ARENA = "g2xmc:field_sites/arena"
ARENA_ROOT = ARENA + "/root"

SUPPLY = "g2xmc:field_sites/supply_camp"
SUPPLY_ROOT = SUPPLY + "/root"
SUPPLY_SIDE = SUPPLY + "/side"

NEST = "g2xmc:field_sites/infection_nest"
NEST_ROOT = NEST + "/root"
NEST_SIDE = NEST + "/side"


def chest_nbt(table: str) -> dict:
    return {"id": "minecraft:chest", "LootTable": table}


class Palette:
    """Deduplicated block palette; entries are stable in insertion order."""

    def __init__(self) -> None:
        self._entries: list[tuple[str, dict[str, str]]] = []
        self._index: dict[tuple[str, tuple[tuple[str, str], ...]], int] = {}

    def add(self, name: str, properties: dict[str, str] | None = None) -> int:
        props = dict(sorted((properties or {}).items()))
        key = (name, tuple(props.items()))
        if key not in self._index:
            self._index[key] = len(self._entries)
            self._entries.append((name, props))
        return self._index[key]

    def as_tag(self) -> ListTag:
        entries = []
        for name, properties in self._entries:
            entry = {"Name": name}
            if properties:
                entry["Properties"] = properties
            entries.append(entry)
        return ListTag(TAG_COMPOUND, entries)


class Template:
    """Collects one structure template, writing each cell at most once."""

    def __init__(self, size: tuple[int, int, int]) -> None:
        self.size = size
        self.palette = Palette()
        self.blocks: list[dict] = []
        self._slot: dict[tuple[int, int, int], int] = {}

    def put(self, x: int, y: int, z: int, name: str,
            nbt: dict | None = None,
            properties: dict[str, str] | None = None) -> None:
        block = {
            "pos": ListTag(TAG_INT, [x, y, z]),
            "state": self.palette.add(name, properties),
        }
        if nbt is not None:
            block["nbt"] = nbt

        cell = (x, y, z)
        if cell in self._slot:
            self.blocks[self._slot[cell]] = block
        else:
            self._slot[cell] = len(self.blocks)
            self.blocks.append(block)

    def jigsaw(self, x: int, y: int, z: int, orientation: str,
               name: str, target: str, pool: str, final_state: str) -> None:
        self.put(
            x, y, z, "minecraft:jigsaw",
            nbt={
                "id": "minecraft:jigsaw",
                "name": name,
                "target": target,
                "pool": pool,
                "joint": "aligned",
                "final_state": final_state,
            },
            properties={"orientation": orientation},
        )

    def clear_air(self, y_from: int, y_to: int) -> None:
        for y in range(y_from, y_to):
            for x in range(self.size[0]):
                for z in range(self.size[2]):
                    if (x, y, z) not in self._slot:
                        self.put(x, y, z, AIR)

    def encode(self) -> dict:
        return {
            "DataVersion": DATA_VERSION,
            "size": ListTag(TAG_INT, list(self.size)),
            "palette": self.palette.as_tag(),
            "blocks": ListTag(TAG_COMPOUND, self.blocks),
            "entities": ListTag(TAG_COMPOUND, []),
        }


def build_supply_core() -> dict:
    """7x4x7 camp: workbench, campfire, two cloth shelters, hay, flag, chest."""
    b = Template((7, 4, 7))

    for x in range(7):
        for z in range(7):
            b.put(x, 0, z, COARSE_DIRT)

    # Camp heart and unmistakable workbench.
    b.put(3, 1, 3, CAMPFIRE)
    b.put(3, 1, 1, CRAFTING_TABLE)
    # Shared activation point used by both natural and starter camps.
    b.put(3, 1, 5, CAMP_TERMINAL)

    # South-west white/red canopy, with a bedroll and the guaranteed loot chest.
    for x in range(0, 3):
        for z in range(0, 3):
            b.put(x, 3, z, RED_WOOL if x == 1 else WHITE_WOOL)
    for px, pz in ((0, 0), (2, 0), (0, 2), (2, 2)):
        for height in (1, 2):
            b.put(px, height, pz, OAK_FENCE)
    b.put(1, 1, 1, CHEST, chest_nbt(CHEST_FIELD_SITE))
    b.put(1, 1, 2, WHITE_WOOL)

    # North-east grey/white canopy holding hay and a second bedroll.
    for x in range(4, 7):
        for z in range(4, 7):
            b.put(x, 3, z, WHITE_WOOL if x == 5 else GRAY_WOOL)
    for px, pz in ((4, 4), (6, 4), (4, 6), (6, 6)):
        for height in (1, 2):
            b.put(px, height, pz, OAK_FENCE)
    b.put(5, 1, 5, HAY_BLOCK)
    b.put(5, 1, 4, WHITE_WOOL)

    # Supply stack, perimeter posts and a white scrap flag on a log pole.
    b.put(4, 1, 2, HAY_BLOCK)
    b.put(5, 1, 2, HAY_BLOCK)
    b.put(5, 2, 2, HAY_BLOCK)
    b.put(0, 1, 5, OAK_FENCE)
    b.put(2, 1, 5, OAK_FENCE)
    for y in (1, 2, 3):
        b.put(6, y, 1, OAK_LOG)
    b.put(6, 3, 2, WHITE_WOOL)

    # Side connectors stay above the floor; branches replace their own end.
    b.jigsaw(0, 1, 3, "west_up", SUPPLY_SIDE, SUPPLY_SIDE, SUPPLY_SIDE, AIR)
    b.jigsaw(6, 1, 3, "east_up", SUPPLY_SIDE, SUPPLY_SIDE, SUPPLY_SIDE, AIR)

    # Test/debug anchor resolves back to the floor block.
    b.jigsaw(3, 0, 3, "up_north", SUPPLY_ROOT, EMPTY, EMPTY, COARSE_DIRT)

    b.clear_air(1, 4)
    return b.encode()


def build_supply_branch(kind: str) -> dict:
    """4x4x5 optional canopy wing; never grows a further wing."""
    b = Template((4, 4, 5))

    for x in range(4):
        for z in range(5):
            b.put(x, 0, z, COARSE_DIRT)

    if kind == "tent":
        for x in range(3):
            for z in range(5):
                b.put(x, 3, z, RED_WOOL if x == 1 else WHITE_WOOL)
        for px, pz in ((0, 0), (2, 0), (0, 4), (2, 4)):
            for height in (1, 2):
                b.put(px, height, pz, OAK_FENCE)
        b.put(1, 1, 1, HAY_BLOCK)
        b.put(1, 1, 2, WHITE_WOOL)
    elif kind == "cache":
        for x in range(3):
            for z in range(5):
                b.put(x, 3, z, WHITE_WOOL if x == 1 else GRAY_WOOL)
        for px, pz in ((0, 0), (2, 0), (0, 4), (2, 4)):
            for height in (1, 2):
                b.put(px, height, pz, OAK_FENCE)
        b.put(1, 1, 1, HAY_BLOCK)
        b.put(1, 1, 2, CHEST, chest_nbt(CHEST_FIELD_SITE))
    else:
        raise ValueError(f"unknown supply branch: {kind}")

    b.jigsaw(3, 1, 2, "east_up", SUPPLY_SIDE, EMPTY, EMPTY, AIR)
    b.clear_air(1, 4)
    return b.encode()


def build_nest_core() -> dict:
    """7x5x7 nest: three necromorph spawners, chest, fibrous stalk and ribs."""
    b = Template((7, 5, 7))

    for x in range(7):
        for z in range(7):
            b.put(x, 0, z, NETHERRACK)
    for x, z in ((0, 0), (6, 0), (0, 6), (6, 6), (3, 0), (0, 3), (6, 3), (3, 6)):
        b.put(x, 0, z, SOUL_SOIL)

    # Three ordinary spawners provide real non-boss necromorph pressure.
    b.put(2, 1, 1, NECRO_SPAWNER)
    b.put(1, 1, 5, NECRO_SPAWNER)
    b.put(5, 1, 5, NECRO_SPAWNER)
    b.put(5, 1, 3, CHEST, chest_nbt(CHEST_FIELD_SITE))

    # Asymmetric central stalk, top-lit without forming an arena.
    b.put(3, 1, 3, CRIMSON_STEM)
    b.put(3, 2, 3, CRIMSON_STEM)
    b.put(3, 3, 3, NETHER_WART_BLOCK)
    b.put(3, 4, 3, SHROOMLIGHT)

    # Bone ribs of different heights with a fleshy cap.
    for y in (1, 2, 3):
        b.put(1, y, 1, BONE_BLOCK)
    b.put(1, 4, 1, NETHER_WART_BLOCK)
    for y in (1, 2, 3):
        b.put(4, y, 6, BONE_BLOCK)

    # Wart growth, membranes and roots stay around the perimeter and leave
    # both side connectors and the chest approach open.
    for x, z in (
        (0, 0), (0, 1), (0, 5), (0, 6),
        (6, 0), (6, 1), (6, 5), (6, 6),
        (1, 6), (3, 6), (5, 6),
    ):
        b.put(x, 1, z, NETHER_WART_BLOCK)
    b.put(1, 2, 2, NETHER_WART_BLOCK)
    b.put(4, 2, 5, NETHER_WART_BLOCK)
    b.put(2, 1, 6, MANGROVE_ROOTS)
    b.put(5, 1, 0, MANGROVE_ROOTS)

    b.jigsaw(0, 1, 3, "west_up", NEST_SIDE, NEST_SIDE, NEST_SIDE, AIR)
    b.jigsaw(6, 1, 3, "east_up", NEST_SIDE, NEST_SIDE, NEST_SIDE, AIR)
    b.jigsaw(3, 0, 3, "up_north", NEST_ROOT, EMPTY, EMPTY, NETHERRACK)

    b.clear_air(1, 5)
    return b.encode()


def build_nest_branch(kind: str) -> dict:
    """4x4x5 optional nest wing, either one spawner or one loot chest."""
    b = Template((4, 4, 5))

    for x in range(4):
        for z in range(5):
            b.put(x, 0, z, NETHERRACK)

    if kind == "brood":
        b.put(1, 1, 2, NECRO_SPAWNER)
    elif kind == "cache":
        b.put(1, 1, 2, CHEST, chest_nbt(CHEST_FIELD_SITE))
    else:
        raise ValueError(f"unknown nest branch: {kind}")

    for y in (1, 2, 3):
        b.put(0, y, 0, BONE_BLOCK)
    b.put(1, 1, 0, NETHER_WART_BLOCK)
    b.put(1, 1, 4, NETHER_WART_BLOCK)
    b.put(0, 1, 4, NETHER_WART_BLOCK)
    b.put(2, 1, 1, MANGROVE_ROOTS)

    b.jigsaw(3, 1, 2, "east_up", NEST_SIDE, EMPTY, EMPTY, AIR)
    b.clear_air(1, 4)
    return b.encode()


def build_arena_core() -> dict:
    """15x6x15 open-roof stone arena: four gates, cover, glowing core and chest.

    Standalone jigsaw core with a single root anchor. Everything inside is a
    vanilla block; there is no Boss, spawner, shop block or custom model.
    """
    b = Template((15, 6, 15))

    # Stone court, polished outer border, 5x5 centre ring and four gate thresholds.
    for x in range(15):
        for z in range(15):
            b.put(x, 0, z, STONE_BRICKS)

    for i in range(15):
        b.put(i, 0, 0, POLISHED_ANDESITE)
        b.put(i, 0, 14, POLISHED_ANDESITE)
        b.put(0, 0, i, POLISHED_ANDESITE)
        b.put(14, 0, i, POLISHED_ANDESITE)

    for x in range(5, 10):
        for z in range(5, 10):
            if x in (5, 9) or z in (5, 9):
                b.put(x, 0, z, POLISHED_ANDESITE)

    for gx, gz in ((7, 0), (7, 14), (0, 7), (14, 7)):
        b.put(gx, 0, gz, CHISELED_STONE_BRICKS)

    # Raised 3x3 centre dais; a chiselled stem carries the sea-lantern core so
    # it reads above the two-high walls and lights the whole court.
    for x in range(6, 9):
        for z in range(6, 9):
            b.put(x, 1, z, POLISHED_ANDESITE)
    for cx, cz in ((6, 6), (6, 8), (8, 6), (8, 8)):
        b.put(cx, 1, cz, CHISELED_STONE_BRICKS)
    b.put(7, 1, 7, CHISELED_STONE_BRICKS)
    b.put(7, 2, 7, CHISELED_STONE_BRICKS)
    b.put(7, 3, 7, SEA_LANTERN)

    # Two-high outer wall with one 3-wide gate per side, chiselled gate posts
    # and four taller corner towers. Weathering is deterministic.
    corners = ((0, 0), (0, 14), (14, 0), (14, 14))
    gate_posts = (
        (5, 0), (9, 0), (5, 14), (9, 14),
        (0, 5), (0, 9), (14, 5), (14, 9),
    )
    for x in range(15):
        for z in range(15):
            if x not in (0, 14) and z not in (0, 14):
                continue
            if (x, z) in corners or (x, z) in gate_posts:
                continue
            if (x in (0, 14) and 6 <= z <= 8) or (z in (0, 14) and 6 <= x <= 8):
                continue
            for y in (1, 2):
                if (x * 3 + z * 5 + y) % 13 == 0:
                    block = MOSSY_STONE_BRICKS
                elif (x * 5 + z * 3 + y) % 17 == 0:
                    block = CRACKED_STONE_BRICKS
                else:
                    block = STONE_BRICKS
                b.put(x, y, z, block)

    for px, pz in gate_posts:
        b.put(px, 1, pz, STONE_BRICKS)
        b.put(px, 2, pz, STONE_BRICKS)
        b.put(px, 3, pz, CHISELED_STONE_BRICKS)

    for cx, cz in corners:
        for y in (1, 2, 3):
            b.put(cx, y, cz, STONE_BRICKS)
        b.put(cx, 4, cz, CHISELED_STONE_BRICKS)

    # Four asymmetric cover clusters; the gate lanes and centre approaches stay clear.
    # North-west: 2x2 weathered block.
    for x in (3, 4):
        for z in (3, 4):
            b.put(x, 1, z, STONE_BRICKS)
    b.put(3, 2, 3, MOSSY_STONE_BRICKS)
    b.put(4, 2, 3, CRACKED_STONE_BRICKS)
    b.put(3, 2, 4, CRACKED_STONE_BRICKS)
    b.put(4, 2, 4, STONE_BRICKS)

    # North-east: 2-wide barricade beside the reward approach.
    b.put(9, 1, 4, STONE_BRICKS)
    b.put(10, 1, 4, STONE_BRICKS)
    b.put(9, 2, 4, MOSSY_STONE_BRICKS)
    b.put(10, 2, 4, CRACKED_STONE_BRICKS)

    # South-west: 3-long barricade, one end broken low.
    for z in (10, 11):
        b.put(4, 1, z, STONE_BRICKS)
        b.put(4, 2, z, MOSSY_STONE_BRICKS if z == 10 else CRACKED_STONE_BRICKS)
    b.put(4, 1, 12, CRACKED_STONE_BRICKS)

    # South-east: 3-wide barricade, broken low at the east end.
    for x in (10, 11):
        b.put(x, 1, 11, STONE_BRICKS)
        b.put(x, 2, 11, CRACKED_STONE_BRICKS if x == 10 else MOSSY_STONE_BRICKS)
    b.put(12, 1, 11, MOSSY_STONE_BRICKS)

    # North-east reward pad and the single field-site loot chest.
    for x in range(11, 14):
        for z in range(2, 5):
            if x in (11, 13) or z in (2, 4):
                b.put(x, 0, z, CHISELED_STONE_BRICKS)
    b.put(12, 1, 3, CHEST, chest_nbt(CHEST_FIELD_SITE))

    # Root anchor resolves back to the same floor block as the court.
    b.jigsaw(7, 0, 7, "up_north", ARENA_ROOT, EMPTY, EMPTY, STONE_BRICKS)

    b.clear_air(1, 6)
    return b.encode()


def pool_json(elements: list[tuple[int, str]]) -> dict:
    return {
        "fallback": EMPTY,
        "elements": [
            {
                "weight": weight,
                "element": {
                    "element_type": "minecraft:single_pool_element",
                    "location": location,
                    "processors": {"processors": []},
                    "projection": "rigid",
                },
            }
            for weight, location in elements
        ],
    }


def structure_json(start_pool: str, biome_tag: str) -> dict:
    return {
        "type": "minecraft:jigsaw",
        "biomes": f"#g2xmc:{biome_tag}",
        "step": "surface_structures",
        "terrain_adaptation": "beard_thin",
        "spawn_overrides": {},
        "start_pool": start_pool,
        "size": 2,
        "start_height": {"absolute": 0},
        "project_start_to_heightmap": "WORLD_SURFACE_WG",
        "use_expansion_hack": False,
        "max_distance_from_center": 80,
    }


def structure_set_json(structure: str, spacing: int, separation: int, salt: int) -> dict:
    return {
        "structures": [{"structure": structure, "weight": 1}],
        "placement": {
            "type": "minecraft:random_spread",
            "spacing": spacing,
            "separation": separation,
            "salt": salt,
        },
    }


def biome_tag_json(values: list[str]) -> dict:
    return {"values": values}


# Every biome/tag below already occurs in the verified Marker land tag.
SUPPLY_BIOMES = [
    "#minecraft:is_forest",
    "#minecraft:is_taiga",
    "minecraft:plains",
    "minecraft:sunflower_plains",
    "minecraft:snowy_plains",
    "minecraft:savanna",
    "minecraft:beach",
    "minecraft:snowy_beach",
    "minecraft:stony_shore",
]

NEST_BIOMES = [
    "#minecraft:is_forest",
    "#minecraft:is_taiga",
    "#minecraft:is_jungle",
    "minecraft:swamp",
    "minecraft:mangrove_swamp",
    "#minecraft:is_hill",
]


ARENA_BIOMES = [
    "#minecraft:is_forest",
    "#minecraft:is_taiga",
    "#minecraft:is_hill",
    "minecraft:plains",
    "minecraft:sunflower_plains",
    "minecraft:snowy_plains",
    "minecraft:savanna",
    "minecraft:savanna_plateau",
    "minecraft:windswept_savanna",
    "minecraft:beach",
    "minecraft:snowy_beach",
    "minecraft:stony_shore",
]

def collect_outputs() -> dict[Path, bytes]:
    files: dict[Path, bytes] = {}

    def add_json(relative: str, value: dict) -> None:
        files[DATA / relative] = (
            json.dumps(value, indent=2, ensure_ascii=False) + "\n"
        ).encode("utf-8")

    def add_nbt(relative: str, root: dict) -> None:
        files[DATA / relative] = nbt_bytes(root)

    # Templates.
    add_nbt("structure/field_sites/supply_camp/core.nbt", build_supply_core())
    add_nbt("structure/field_sites/supply_camp/tent.nbt", build_supply_branch("tent"))
    add_nbt("structure/field_sites/supply_camp/cache.nbt", build_supply_branch("cache"))
    add_nbt("structure/field_sites/infection_nest/core.nbt", build_nest_core())
    add_nbt("structure/field_sites/infection_nest/brood.nbt", build_nest_branch("brood"))
    add_nbt("structure/field_sites/infection_nest/cache.nbt", build_nest_branch("cache"))

    # Start and optional side pools.
    add_json(
        "worldgen/template_pool/field_sites/supply_camp/start.json",
        pool_json([(1, SUPPLY + "/core")]),
    )
    add_json(
        "worldgen/template_pool/field_sites/supply_camp/side.json",
        pool_json([(2, SUPPLY + "/tent"), (1, SUPPLY + "/cache")]),
    )
    add_json(
        "worldgen/template_pool/field_sites/infection_nest/start.json",
        pool_json([(1, NEST + "/core")]),
    )
    add_json(
        "worldgen/template_pool/field_sites/infection_nest/side.json",
        pool_json([(2, NEST + "/brood"), (1, NEST + "/cache")]),
    )

    # Worldgen structures and their natural-generation placement sets.
    add_json(
        "worldgen/structure/supply_camp.json",
        structure_json(SUPPLY + "/start", "supply_camp_land"),
    )
    add_json(
        "worldgen/structure/infection_nest.json",
        structure_json(NEST + "/start", "infection_nest_land"),
    )
    add_json(
        "worldgen/structure_set/supply_camp.json",
        structure_set_json("g2xmc:supply_camp", spacing=32, separation=8, salt=736451101),
    )
    add_json(
        "worldgen/structure_set/infection_nest.json",
        structure_set_json("g2xmc:infection_nest", spacing=44, separation=12, salt=736451102),
    )

    # Land-only biome tags, independent from the Marker tag.
    add_json("tags/worldgen/biome/supply_camp_land.json", biome_tag_json(SUPPLY_BIOMES))
    add_json("tags/worldgen/biome/infection_nest_land.json", biome_tag_json(NEST_BIOMES))


    add_nbt("structure/field_sites/arena/core.nbt", build_arena_core())

    add_json(
        "worldgen/template_pool/field_sites/arena/start.json",
        pool_json([(1, ARENA + "/core")]),
    )

    add_json(
        "worldgen/structure/arena.json",
        structure_json(ARENA + "/start", "arena_land"),
    )

    add_json(
        "worldgen/structure_set/arena.json",
        structure_set_json("g2xmc:arena", spacing=64, separation=20, salt=736451103),
    )

    add_json("tags/worldgen/biome/arena_land.json", biome_tag_json(ARENA_BIOMES))

    return files


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Generate the supply_camp and infection_nest field-site resources."
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="verify generated files byte-for-byte without writing anything",
    )
    args = parser.parse_args()

    files = collect_outputs()
    ordered = sorted(files, key=lambda path: path.as_posix())

    if args.check:
        problems: list[str] = []
        for path in ordered:
            relative = path.relative_to(ROOT).as_posix()
            if not path.is_file():
                problems.append(f"missing: {relative}")
            elif path.read_bytes() != files[path]:
                problems.append(f"outdated: {relative}")
        if problems:
            for problem in problems:
                print(problem, file=sys.stderr)
            print(
                f"{len(problems)} field-site output(s) do not match the generator",
                file=sys.stderr,
            )
            return 1
        print(f"ok: {len(ordered)} field-site outputs are reproducible")
        return 0

    written = 0
    unchanged = 0
    for path in ordered:
        if path.is_file() and path.read_bytes() == files[path]:
            unchanged += 1
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(files[path])
        written += 1
    print(f"wrote {written}, kept {unchanged} unchanged ({len(ordered)} total)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
