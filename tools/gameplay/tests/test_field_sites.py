"""Static regression tests for tools/structures/gen_field_sites.py."""

from __future__ import annotations

import contextlib
import gzip
import importlib.util
import io
import json
import struct
import sys
import unittest
from pathlib import Path
from unittest import mock

_REPO = Path(__file__).resolve().parents[3]
_GENERATOR_PATH = _REPO / "tools/structures/gen_field_sites.py"
_SPEC = importlib.util.spec_from_file_location(
    "_field_sites_generator_under_test", _GENERATOR_PATH
)
if _SPEC is None or _SPEC.loader is None:
    raise RuntimeError(f"cannot load {_GENERATOR_PATH}")
generator = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(generator)

_NBT_VERSION = 4903
_EMPTY = "minecraft:empty"
_AIR = "minecraft:air"

_SITE_PLACEMENTS = {
    "supply_camp": (32, 8, 736451101),
    "infection_nest": (44, 12, 736451102),
    "arena": (64, 20, 736451103),
}

_SIDE_BRANCHES = {
    "supply_camp": ((2, "tent"), (1, "cache")),
    "infection_nest": ((2, "brood"), (1, "cache")),
}

_BIOME_VALUES = {
    "supply_camp_land": [
        "#minecraft:is_forest",
        "#minecraft:is_taiga",
        "minecraft:plains",
        "minecraft:sunflower_plains",
        "minecraft:snowy_plains",
        "minecraft:savanna",
        "minecraft:beach",
        "minecraft:snowy_beach",
        "minecraft:stony_shore",
    ],
    "infection_nest_land": [
        "#minecraft:is_forest",
        "#minecraft:is_taiga",
        "#minecraft:is_jungle",
        "minecraft:swamp",
        "minecraft:mangrove_swamp",
        "#minecraft:is_hill",
    ],
    "arena_land": [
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
    ],
}

_EXPECTED_OUTPUTS = frozenset({
    "structure/field_sites/supply_camp/core.nbt",
    "structure/field_sites/supply_camp/tent.nbt",
    "structure/field_sites/supply_camp/cache.nbt",
    "structure/field_sites/infection_nest/core.nbt",
    "structure/field_sites/infection_nest/brood.nbt",
    "structure/field_sites/infection_nest/cache.nbt",
    "structure/field_sites/arena/core.nbt",
    "worldgen/template_pool/field_sites/supply_camp/start.json",
    "worldgen/template_pool/field_sites/supply_camp/side.json",
    "worldgen/template_pool/field_sites/infection_nest/start.json",
    "worldgen/template_pool/field_sites/infection_nest/side.json",
    "worldgen/template_pool/field_sites/arena/start.json",
    "worldgen/structure/supply_camp.json",
    "worldgen/structure/infection_nest.json",
    "worldgen/structure/arena.json",
    "worldgen/structure_set/supply_camp.json",
    "worldgen/structure_set/infection_nest.json",
    "worldgen/structure_set/arena.json",
    "tags/worldgen/biome/supply_camp_land.json",
    "tags/worldgen/biome/infection_nest_land.json",
    "tags/worldgen/biome/arena_land.json",
})


class _NbtReader:
    def __init__(self, data: bytes) -> None:
        self.data = data
        self.pos = 0

    def at_end(self) -> bool:
        return self.pos == len(self.data)

    def take(self, count: int) -> bytes:
        end = self.pos + count
        if end > len(self.data):
            raise ValueError("truncated NBT payload")
        chunk = self.data[self.pos:end]
        self.pos = end
        return chunk

    def read_u8(self) -> int:
        return self.take(1)[0]

    def read_i8(self) -> int:
        return struct.unpack(">b", self.take(1))[0]

    def read_u16(self) -> int:
        return struct.unpack(">H", self.take(2))[0]

    def read_i32(self) -> int:
        return struct.unpack(">i", self.take(4))[0]

    def read_string(self) -> str:
        return self.take(self.read_u16()).decode("utf-8")

    def read_payload(self, tag: int):
        if tag == 3:
            return self.read_i32()
        if tag == 8:
            return self.read_string()
        if tag == 9:
            element_tag = self.read_i8()
            length = self.read_i32()
            if length < 0:
                raise ValueError("negative NBT list length")
            if element_tag == 0 and length:
                raise ValueError("non-empty list of TAG_End")
            return [self.read_payload(element_tag) for _ in range(length)]
        if tag == 10:
            value = {}
            while True:
                child_tag = self.read_i8()
                if child_tag == 0:
                    return value
                name = self.read_string()
                if name in value:
                    raise ValueError(f"duplicate NBT key: {name}")
                value[name] = self.read_payload(child_tag)
        raise ValueError(f"unsupported NBT tag: {tag}")


def decode_nbt(raw: bytes):
    reader = _NbtReader(gzip.decompress(raw))
    if reader.read_i8() != 10:
        raise ValueError("NBT root is not a compound")
    if reader.read_string() != "":
        raise ValueError("NBT root has a non-empty name")
    root = reader.read_payload(10)
    if not reader.at_end():
        raise ValueError("trailing bytes after NBT root")
    return root


def block_name(template, block):
    return template["palette"][block["state"]]["Name"]


def jigsaw_blocks(template):
    found = []
    for block in template["blocks"]:
        entry = template["palette"][block["state"]]
        if entry["Name"] == "minecraft:jigsaw":
            found.append((
                tuple(block["pos"]),
                entry.get("Properties", {}),
                block.get("nbt", {}),
            ))
    return sorted(found, key=lambda item: item[0])


def all_strings(value):
    if isinstance(value, str):
        yield value
    elif isinstance(value, dict):
        for key, child in value.items():
            yield key
            yield from all_strings(child)
    elif isinstance(value, list):
        for child in value:
            yield from all_strings(child)


class FieldSiteRegressionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.outputs = generator.collect_outputs()
        cls.templates = {
            path.relative_to(generator.DATA).as_posix(): decode_nbt(data)
            for path, data in cls.outputs.items()
            if path.suffix == ".nbt"
        }

    def output_json(self, relative: str):
        return json.loads(self.outputs[generator.DATA / relative].decode("utf-8"))

    def assert_jigsaw(self, jigsaw, *, pos, orientation, name, target, pool,
                      final_state):
        actual_pos, properties, nbt = jigsaw
        self.assertEqual(pos, actual_pos)
        self.assertEqual({"orientation": orientation}, properties)
        self.assertEqual({
            "id": "minecraft:jigsaw",
            "name": name,
            "target": target,
            "pool": pool,
            "joint": "aligned",
            "final_state": final_state,
        }, nbt)

    def test_check_mode_is_clean_and_does_not_write(self):
        stdout = io.StringIO()
        stderr = io.StringIO()
        with mock.patch.object(sys, "argv", [str(_GENERATOR_PATH), "--check"]), \
                mock.patch.object(Path, "write_bytes", side_effect=AssertionError(
                    "--check must not write files")), \
                mock.patch.object(Path, "mkdir", side_effect=AssertionError(
                    "--check must not create directories")):
            with contextlib.redirect_stdout(stdout), \
                    contextlib.redirect_stderr(stderr):
                result = generator.main()
        self.assertEqual(0, result, stderr.getvalue())
        self.assertEqual("", stderr.getvalue())
        self.assertEqual(
            f"ok: {len(self.outputs)} field-site outputs are reproducible\n",
            stdout.getvalue(),
        )

    def test_real_collection_matches_committed_files(self):
        actual = {
            path.relative_to(generator.DATA).as_posix()
            for path in self.outputs
        }
        self.assertEqual(set(_EXPECTED_OUTPUTS), actual)
        for relative in sorted(_EXPECTED_OUTPUTS):
            path = generator.DATA / relative
            self.assertTrue(path.is_file(), relative)
            self.assertTrue(self.outputs[path], relative)
            self.assertEqual(path.read_bytes(), self.outputs[path], relative)

    def test_structures_sets_pools_and_biomes_are_consistent(self):
        for site, (spacing, separation, salt) in _SITE_PLACEMENTS.items():
            with self.subTest(site=site):
                structure = self.output_json(f"worldgen/structure/{site}.json")
                self.assertEqual({
                    "type": "minecraft:jigsaw",
                    "biomes": f"#g2xmc:{site}_land",
                    "step": "surface_structures",
                    "terrain_adaptation": "beard_thin",
                    "spawn_overrides": {},
                    "start_pool": f"g2xmc:field_sites/{site}/start",
                    "size": 2,
                    "start_height": {"absolute": 0},
                    "project_start_to_heightmap": "WORLD_SURFACE_WG",
                    "use_expansion_hack": False,
                    "max_distance_from_center": 80,
                }, structure)

                structure_set = self.output_json(
                    f"worldgen/structure_set/{site}.json"
                )
                self.assertEqual({
                    "structures": [{
                        "structure": f"g2xmc:{site}",
                        "weight": 1,
                    }],
                    "placement": {
                        "type": "minecraft:random_spread",
                        "spacing": spacing,
                        "separation": separation,
                        "salt": salt,
                    },
                }, structure_set)
                self.assertGreater(spacing, separation)
                self.assertGreater(separation, 0)
                self.assertIn(f"worldgen/structure/{site}.json",
                              _EXPECTED_OUTPUTS)

                start_pool = self.output_json(
                    f"worldgen/template_pool/field_sites/{site}/start.json"
                )
                location = f"g2xmc:field_sites/{site}/core"
                self.assertEqual({
                    "fallback": _EMPTY,
                    "elements": [{
                        "weight": 1,
                        "element": {
                            "element_type": "minecraft:single_pool_element",
                            "location": location,
                            "processors": {"processors": []},
                            "projection": "rigid",
                        },
                    }],
                }, start_pool)
                self.assertIn(
                    f"structure/{location.split(':', 1)[1]}.nbt",
                    self.templates,
                )

                biome_file = f"tags/worldgen/biome/{site}_land.json"
                self.assertIn(biome_file, _EXPECTED_OUTPUTS)
                self.assertEqual(f"#g2xmc:{site}_land", structure["biomes"])
                tag = self.output_json(biome_file)
                self.assertEqual({"values": _BIOME_VALUES[f"{site}_land"]}, tag)
                self.assertTrue(tag["values"])
                self.assertEqual(len(tag["values"]),
                                 len(set(tag["values"])))
                for value in tag["values"]:
                    self.assertTrue(
                        value.startswith(("#minecraft:", "minecraft:")),
                        value,
                    )

    def test_side_pools_are_nonempty_and_reference_branches(self):
        for site, branches in _SIDE_BRANCHES.items():
            with self.subTest(site=site):
                pool_file = (
                    f"worldgen/template_pool/field_sites/{site}/side.json"
                )
                self.assertIn(pool_file, _EXPECTED_OUTPUTS)
                pool = self.output_json(pool_file)
                self.assertEqual(_EMPTY, pool["fallback"])
                self.assertTrue(pool["elements"])
                self.assertEqual(len(branches), len(pool["elements"]))

                locations = []
                for entry, (weight, kind) in zip(pool["elements"], branches):
                    self.assertGreater(entry["weight"], 0)
                    self.assertEqual(weight, entry["weight"])
                    location = f"g2xmc:field_sites/{site}/{kind}"
                    self.assertEqual({
                        "element_type": "minecraft:single_pool_element",
                        "location": location,
                        "processors": {"processors": []},
                        "projection": "rigid",
                    }, entry["element"])
                    locations.append(location)
                    self.assertIn(
                        f"structure/field_sites/{site}/{kind}.nbt",
                        self.templates,
                    )
                self.assertNotIn(_EMPTY, locations)
                self.assertEqual(len(locations), len(set(locations)))

    def test_core_connector_geometry_is_stable(self):
        expected = {
            "supply_camp": ("minecraft:coarse_dirt", 4),
            "infection_nest": ("minecraft:netherrack", 5),
        }
        for site, (floor_state, height) in expected.items():
            with self.subTest(site=site):
                root = self.templates[
                    f"structure/field_sites/{site}/core.nbt"
                ]
                size = root["size"]
                self.assertEqual([7, height, 7], size)

                connectors = jigsaw_blocks(root)
                self.assertEqual(3, len(connectors))
                by_pos = {item[0]: item for item in connectors}
                center_z = size[2] // 2
                left = (0, 1, center_z)
                right = (size[0] - 1, 1, center_z)
                anchor = (size[0] // 2, 0, center_z)
                self.assertEqual({left, right, anchor}, set(by_pos))

                side_id = f"g2xmc:field_sites/{site}/side"
                root_id = f"g2xmc:field_sites/{site}/root"
                self.assert_jigsaw(
                    by_pos[left],
                    pos=left,
                    orientation="west_up",
                    name=side_id,
                    target=side_id,
                    pool=side_id,
                    final_state=_AIR,
                )
                self.assert_jigsaw(
                    by_pos[right],
                    pos=right,
                    orientation="east_up",
                    name=side_id,
                    target=side_id,
                    pool=side_id,
                    final_state=_AIR,
                )
                self.assert_jigsaw(
                    by_pos[anchor],
                    pos=anchor,
                    orientation="up_north",
                    name=root_id,
                    target=_EMPTY,
                    pool=_EMPTY,
                    final_state=floor_state,
                )

    def test_supply_canopies_clear_chests_and_standing_players(self):
        for kind in ("core", "tent", "cache"):
            root = self.templates[f"structure/field_sites/supply_camp/{kind}.nbt"]
            blocks = {tuple(b["pos"]): block_name(root, b) for b in root["blocks"]}
            frames = [(0, 0, 2), (4, 4, 6)] if kind == "core" else [(0, 0, 4)]
            for x0, z0, end in frames:
                for x in range(x0, x0 + 3):
                    for z in range(z0, end + 1):
                        with self.subTest(kind=kind, x=x, z=z):
                            self.assertTrue(blocks[x, 3, z].endswith("_wool"))
                            if x != x0 + 1 and z in (z0, end):
                                for y in (1, 2):
                                    self.assertEqual("minecraft:oak_fence", blocks[x, y, z])
                            else:
                                self.assertEqual(_AIR, blocks[x, 2, z])
            for (x, y, z), name in blocks.items():
                if name == "minecraft:chest":
                    self.assertEqual(_AIR, blocks[x, y + 1, z])

    def test_supply_core_has_one_camp_terminal(self):
        root = self.templates["structure/field_sites/supply_camp/core.nbt"]
        terminals = [
            tuple(block["pos"])
            for block in root["blocks"]
            if block_name(root, block) == "g2xmc:camp_terminal"
        ]
        self.assertEqual([(3, 1, 5)], terminals)

    def test_branch_templates_are_valid_and_terminal(self):
        for site, branches in _SIDE_BRANCHES.items():
            for _weight, kind in branches:
                with self.subTest(site=site, branch=kind):
                    root = self.templates[
                        f"structure/field_sites/{site}/{kind}.nbt"
                    ]
                    self.assertEqual([4, 4, 5], root["size"])

                    side_id = f"g2xmc:field_sites/{site}/side"
                    connectors = jigsaw_blocks(root)
                    self.assertEqual(1, len(connectors))
                    self.assert_jigsaw(
                        connectors[0],
                        pos=(3, 1, 2),
                        orientation="east_up",
                        name=side_id,
                        target=_EMPTY,
                        pool=_EMPTY,
                        final_state=_AIR,
                    )

                    floor_state = (
                        "minecraft:coarse_dirt"
                        if site == "supply_camp"
                        else "minecraft:netherrack"
                    )
                    floor = {}
                    for block in root["blocks"]:
                        x, y, z = block["pos"]
                        if y == 0:
                            floor[(x, z)] = block_name(root, block)
                    self.assertEqual({
                        (x, z): floor_state
                        for x in range(4)
                        for z in range(5)
                    }, floor)

                    names = {
                        block_name(root, block) for block in root["blocks"]
                    }
                    chests = [
                        block for block in root["blocks"]
                        if block_name(root, block) == "minecraft:chest"
                    ]
                    spawners = [
                        block for block in root["blocks"]
                        if block_name(root, block) == "g2xmc:necro_spawner"
                    ]

                    if (site, kind) == ("supply_camp", "tent"):
                        self.assertEqual(0, len(chests))
                        self.assertEqual(0, len(spawners))
                        self.assertIn("minecraft:red_wool", names)
                        self.assertIn("minecraft:hay_block", names)
                    elif (site, kind) == ("supply_camp", "cache"):
                        self.assertEqual(1, len(chests))
                        self.assertEqual(0, len(spawners))
                        self.assertIn("minecraft:hay_block", names)
                    elif (site, kind) == ("infection_nest", "brood"):
                        self.assertEqual(0, len(chests))
                        self.assertEqual(1, len(spawners))
                    else:
                        self.assertEqual(("infection_nest", "cache"),
                                         (site, kind))
                        self.assertEqual(1, len(chests))
                        self.assertEqual(0, len(spawners))

                    for chest in chests:
                        self.assertEqual({
                            "id": "minecraft:chest",
                            "LootTable": "g2xmc:chests/field_site",
                        }, chest["nbt"])

        with self.assertRaises(ValueError):
            generator.build_supply_branch("not-a-branch")
        with self.assertRaises(ValueError):
            generator.build_nest_branch("not-a-branch")

    def test_all_templates_are_in_bounds_with_unique_positions(self):
        for relative, root in sorted(self.templates.items()):
            with self.subTest(template=relative):
                self.assertEqual({
                    "DataVersion",
                    "size",
                    "palette",
                    "blocks",
                    "entities",
                }, set(root))
                self.assertEqual(_NBT_VERSION, root["DataVersion"])
                size = root["size"]
                self.assertEqual(3, len(size))
                self.assertTrue(
                    all(type(value) is int and value > 0 for value in size),
                    size,
                )
                self.assertEqual([], root["entities"])

                palette = root["palette"]
                self.assertTrue(palette)
                for entry in palette:
                    self.assertIsInstance(entry, dict)
                    self.assertTrue(set(entry) <= {"Name", "Properties"})
                    self.assertIn("Name", entry)
                    self.assertTrue(
                        entry["Name"].startswith(("minecraft:", "g2xmc:")),
                        entry,
                    )
                    for key, value in entry.get("Properties", {}).items():
                        self.assertIsInstance(key, str)
                        self.assertIsInstance(value, str)

                blocks = root["blocks"]
                self.assertTrue(blocks)
                seen = set()
                for block in blocks:
                    self.assertIsInstance(block, dict)
                    self.assertTrue({"pos", "state"} <= set(block))
                    self.assertTrue(set(block) <= {"pos", "state", "nbt"})
                    pos = block["pos"]
                    self.assertEqual(3, len(pos))
                    self.assertTrue(
                        all(type(value) is int for value in pos), pos
                    )
                    x, y, z = pos
                    self.assertTrue(0 <= x < size[0], pos)
                    self.assertTrue(0 <= y < size[1], pos)
                    self.assertTrue(0 <= z < size[2], pos)
                    cell = (x, y, z)
                    self.assertNotIn(cell, seen)
                    seen.add(cell)

                    state = block["state"]
                    self.assertIs(type(state), int)
                    self.assertTrue(0 <= state < len(palette), state)
                    name = palette[state]["Name"]
                    if name == "minecraft:jigsaw":
                        self.assertIn("nbt", block, cell)
                        self.assertEqual(
                            "minecraft:jigsaw",
                            block["nbt"].get("id"),
                            cell,
                        )
                    elif "nbt" in block:
                        self.assertEqual("minecraft:chest", name, cell)
                        self.assertEqual(
                            "minecraft:chest",
                            block["nbt"].get("id"),
                            cell,
                        )
                self.assertEqual(len(seen), len(blocks))

    def test_arena_has_no_boss_or_spawners(self):
        root = self.templates["structure/field_sites/arena/core.nbt"]
        palette_names = {
            entry["Name"] for entry in root["palette"]
        }
        for name in palette_names:
            lowered = name.lower()
            self.assertNotIn("boss", lowered)
            self.assertNotIn("spawner", lowered)
        self.assertFalse(any(
            name.startswith("g2xmc:") for name in palette_names
        ))
        self.assertEqual([], root["entities"])
        for value in all_strings(root):
            lowered = value.lower()
            self.assertNotIn("boss", lowered)
            self.assertNotIn("spawner", lowered)

        connectors = jigsaw_blocks(root)
        self.assertEqual(1, len(connectors))
        self.assert_jigsaw(
            connectors[0],
            pos=(7, 0, 7),
            orientation="up_north",
            name="g2xmc:field_sites/arena/root",
            target=_EMPTY,
            pool=_EMPTY,
            final_state="minecraft:stone_bricks",
        )

        structure = self.output_json("worldgen/structure/arena.json")
        self.assertEqual({}, structure["spawn_overrides"])
        self.assertNotIn(
            "worldgen/template_pool/field_sites/arena/side.json",
            _EXPECTED_OUTPUTS,
        )


if __name__ == "__main__":
    unittest.main()
