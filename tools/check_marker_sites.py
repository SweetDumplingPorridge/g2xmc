#!/usr/bin/env python3
"""Report terrain fit, vegetation inside the footprint and biome for Marker sites.

Reads chunks that are already generated in the dev world (force-load them first
with `tools/dev_rcon.py "forceload add ..."`), so it works without a display.
Not part of the mod.

Usage:
    python tools/check_marker_sites.py                # built-in sample list
    python tools/check_marker_sites.py 2484:2487 ...  # explicit chunkX:chunkZ
"""
import os
import sys
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from inspect_chunk import read_chunk, parse_nbt, unpack_indices

REGION_DIR = "run/server/world/dimensions/minecraft/overworld/region"
DEFAULT_SITES = {
    "[240,96]": (14, 6),
    "[11584,11616]": (723, 725),
    "[-11760,11696]": (-736, 730),
    "[11824,-12096]": (738, -757),
    "[-12368,-12752]": (-774, -798),
    "[39744,39808]": (2484, 2487),
    "[-30576,29744]": (-1911, 1859),
    "[19376,-20176]": (1211, -1261),
}
# Blocks that hide the ground when looking for the terrain surface under a base.
SOFT = {
    "minecraft:air", "minecraft:cave_air", "minecraft:short_grass", "minecraft:tall_grass",
    "minecraft:fern", "minecraft:large_fern", "minecraft:snow", "minecraft:wildflowers",
    "minecraft:leaf_litter", "minecraft:dead_bush", "minecraft:seagrass",
}
LEAVES = {name for name in ("oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry",
                            "pale_oak", "mangrove", "azalea", "flowering_azalea")}
HARD = {f"minecraft:{name}_leaves" for name in LEAVES} | {
    "minecraft:oak_log", "minecraft:birch_log", "minecraft:spruce_log", "minecraft:jungle_log",
    "minecraft:acacia_log", "minecraft:dark_oak_log", "minecraft:cherry_log", "minecraft:mangrove_log",
    "minecraft:stone", "minecraft:dirt", "minecraft:grass_block", "minecraft:andesite",
    "minecraft:water", "minecraft:lava",
}


def load(cx, cz):
    rx, rz = cx // 32, cz // 32
    path = f"{REGION_DIR}/r.{rx}.{rz}.mca"
    if not os.path.exists(path):
        return None
    region = open(path, "rb").read()
    blocks, biome_sections, starts = {}, {}, []
    for x in (cx - 1, cx, cx + 1):
        for z in (cz - 1, cz, cz + 1):
            raw = read_chunk(region, x & 31, z & 31)
            if raw is None:
                continue
            chunk = parse_nbt(raw)
            starts += list(chunk.get("structures", {}).get("starts", {}).keys())
            for section in chunk.get("sections", []):
                states = section.get("block_states", {})
                names = [entry["Name"] for entry in states.get("palette", [])]
                data = states.get("data", [])
                bits = max(4, (len(names) - 1).bit_length())
                indices = unpack_indices(data, bits, 4096) if data else [0] * 4096
                for i, entry in enumerate(indices):
                    key = (x * 16 + i % 16, section["Y"] * 16 + i // 256, z * 16 + (i % 256) // 16)
                    blocks[key] = names[entry]
                biome = section.get("biomes", {})
                palette = [b if isinstance(b, str) else b.get("Name") for b in biome.get("palette", []) if b]
                biome_sections[(x, z, section["Y"])] = (palette, biome.get("data", []))
    return blocks, biome_sections, starts


def biome_at(biome_sections, x, y, z):
    entry = biome_sections.get((x >> 4, z >> 4, y >> 4))
    if entry is None:
        return "?"
    palette, data = entry
    if not palette:
        return "?"
    if len(palette) == 1 or not data:
        return palette[0]
    bits = max(1, (len(palette) - 1).bit_length())
    indices = unpack_indices(data, bits, 64)
    cell = ((y & 15) // 4) * 16 + ((z & 15) // 4) * 4 + ((x & 15) // 4)
    if cell >= len(indices):
        return "?"
    return palette[indices[cell]]


def report(label, cx, cz):
    loaded = load(cx, cz)
    if loaded is None:
        print(f"{label}: region file missing")
        return
    blocks, biome_sections, starts = loaded
    g2 = {p: b for p, b in blocks.items() if b.startswith("g2xmc:")}
    bases = [p for p, b in g2.items() if b == "g2xmc:marker_base"]
    if not bases:
        print(f"{label}: no marker blocks, starts={starts}")
        return
    base_y = min(p[1] for p in bases)
    xs = sorted({p[0] for p in bases})
    zs = sorted({p[2] for p in bases})

    def surface(x, z, start_y):
        y = start_y
        while y > -64 and blocks.get((x, y, z), "minecraft:air") in SOFT:
            y -= 1
        return y, blocks.get((x, y, z), "?")

    tops, under, hard, soft = [], Counter(), 0, 0
    for x in range(min(xs), max(xs) + 1):
        for z in range(min(zs), max(zs) + 1):
            y, name = surface(x, z, base_y - 1)
            tops.append(y)
            under[name.replace("minecraft:", "")] += 1
            # Volume the template clears: one to three blocks above the base layer.
            for dy in range(1, 4):
                cell = blocks.get((x, base_y + dy, z), "minecraft:air")
                if cell.startswith("g2xmc:") or cell == "minecraft:air":
                    continue
                if cell in HARD:
                    hard += 1
                else:
                    soft += 1
    cores = sorted(p for p, b in g2.items() if b == "g2xmc:marker")
    biomes = Counter(biome_at(biome_sections, *p) for p in bases)
    spread = max(tops) - min(tops)

    # Ground profile just outside the footprint. `beard_thin` tapers the terrain
    # up towards the platform over ~12 blocks, so the near ring is already close
    # to the base. `beard_box` would show up as a flat margin with a cliff right
    # after it. Only distances 1/2/4 are reported: the footprint itself is 7
    # wide and usually straddles two chunks, so a ring further out than 4 blocks
    # can leave the force-loaded 3x3 neighbourhood and read as "no chunk data"
    # (surface() then walks down to -64 and the drop becomes meaningless).
    mean_under = sum(tops) / len(tops)
    ring = {}
    for distance in (1, 2, 4):
        samples = []
        for x in range(min(xs) - distance, max(xs) + distance + 1):
            for z in (min(zs) - distance, max(zs) + distance):
                samples.append(surface(x, z, base_y - 1)[0])
        for z in range(min(zs) - distance + 1, max(zs) + distance):
            for x in (min(xs) - distance, max(xs) + distance):
                samples.append(surface(x, z, base_y - 1)[0])
        if samples:
            ring[distance] = round(mean_under - sum(samples) / len(samples), 1)

    print(f"{label}: start={'yes' if starts else 'NO'} base_y={base_y} footprint={len(bases)} "
          f"g2_blocks={len(g2)} cores={len(cores)} core_y={[c[1] for c in cores]} "
          f"terrain_under=[{min(tops)}..{max(tops)}] spread={spread} "
          f"under={dict(under)} volume_hard={hard} volume_soft={soft} "
          f"ring_drop={ring} biome={dict(biomes)}")


def main() -> int:
    if len(sys.argv) > 1:
        sites = {}
        for arg in sys.argv[1:]:
            cx, cz = (int(part) for part in arg.split(":"))
            sites[f"chunk {cx},{cz}"] = (cx, cz)
    else:
        sites = DEFAULT_SITES
    for label, (cx, cz) in sites.items():
        report(label, cx, cz)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
