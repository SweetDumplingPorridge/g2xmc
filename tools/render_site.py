#!/usr/bin/env python3
"""Render a Marker site from a saved region file as an isometric PNG.

Visual spot checks used to need a display session, which this machine does not
have. The blocks are already on disk after `forceload` + `save-all`, so the
structure can be inspected offline instead: this script reads the same chunk
data `inspect_chunk.py` reads and draws a coloured isometric view.

It is a *diagnostic* view, not a screenshot: no lighting, no textures, no
entities. It answers the questions a screenshot would answer for geometry --
do the side wings attach, does the platform sit on the ground, did vegetation
survive inside the footprint, is the pillar the right height.

Usage:
    python tools/render_site.py <chunkX:chunkZ> [<chunkX:chunkZ> ...]
Output:
    build/renders/marker_<x>_<z>.png  (git-ignored)
"""

from __future__ import annotations

import os
import struct
import sys
import zlib
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from inspect_chunk import parse_nbt, read_chunk, unpack_indices  # noqa: E402

REGION_DIR = "run/server/world/dimensions/minecraft/overworld/region"
OUT_DIR = "build/renders"

TILE_W = 16
TILE_H = 8
MARGIN_XZ = 4
MARGIN_ABOVE = 7
MARGIN_BELOW = 5

SKY = (238, 240, 246)
# Unmapped blocks still need the (top, left, right) shape every palette entry has.
UNKNOWN = ((204, 68, 204), (163, 54, 163), (134, 45, 134))

# name -> (top, left, right); left/right are shaded so the shape reads as a cube.
PALETTE = {
    "minecraft:diorite": ((210, 210, 212), (180, 180, 182), (153, 153, 155)),
    "minecraft:tuff": ((108, 109, 102), (90, 91, 85), (75, 76, 71)),
    "minecraft:cobblestone": ((122, 122, 122), (100, 100, 100), (83, 83, 83)),
    "minecraft:mossy_cobblestone": ((110, 122, 96), (90, 100, 79), (74, 83, 65)),
    "minecraft:grass_block": ((106, 170, 64), (86, 140, 52), (70, 116, 42)),
    "minecraft:dirt": ((134, 96, 67), (110, 79, 55), (92, 66, 46)),
    "minecraft:coarse_dirt": ((124, 88, 60), (102, 72, 49), (85, 60, 41)),
    "minecraft:podzol": ((110, 84, 46), (90, 69, 38), (75, 57, 31)),
    "minecraft:stone": ((125, 125, 125), (103, 103, 103), (86, 86, 86)),
    "minecraft:andesite": ((132, 132, 134), (109, 109, 111), (91, 91, 93)),
    "minecraft:granite": ((153, 103, 86), (126, 85, 71), (105, 71, 59)),
    "minecraft:gravel": ((136, 126, 122), (112, 104, 100), (93, 87, 84)),
    "minecraft:sand": ((219, 207, 163), (181, 171, 135), (151, 142, 112)),
    "minecraft:sandstone": ((216, 203, 155), (178, 168, 128), (149, 140, 107)),
    "minecraft:snow": ((246, 250, 252), (214, 219, 224), (186, 191, 197)),
    "minecraft:snow_block": ((246, 250, 252), (214, 219, 224), (186, 191, 197)),
    "minecraft:water": ((62, 106, 190), (52, 88, 158), (43, 73, 132)),
    "minecraft:oak_leaves": ((62, 122, 48), (50, 99, 39), (41, 82, 32)),
    "minecraft:birch_leaves": ((104, 142, 68), (85, 116, 56), (70, 96, 46)),
    "minecraft:spruce_leaves": ((62, 96, 60), (50, 78, 49), (41, 64, 40)),
    "minecraft:short_grass": ((112, 172, 74), (91, 140, 60), (75, 115, 49)),
    "minecraft:tall_grass": ((112, 172, 74), (91, 140, 60), (75, 115, 49)),
    "minecraft:fern": ((90, 150, 62), (73, 122, 50), (60, 100, 41)),
    "minecraft:chest": ((150, 110, 52), (122, 89, 42), (100, 73, 34)),
    "g2xmc:marker_base": ((58, 54, 68), (47, 44, 55), (38, 36, 45)),
    "g2xmc:marker": ((96, 48, 128), (78, 39, 104), (63, 32, 85)),
    "g2xmc:necro_spawner": ((40, 40, 44), (32, 32, 36), (26, 26, 30)),
    "minecraft:jigsaw": ((200, 60, 60), (164, 49, 49), (134, 40, 40)),
}
TRANSPARENT = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air",
               "minecraft:structure_void"}

# Hidden by default: tree canopies legitimately overhang a Marker and would
# otherwise bury the platform in the view. Pass --foliage to draw them again.
FOLIAGE = {
    "minecraft:oak_leaves", "minecraft:birch_leaves", "minecraft:spruce_leaves",
    "minecraft:jungle_leaves", "minecraft:acacia_leaves", "minecraft:dark_oak_leaves",
    "minecraft:cherry_leaves", "minecraft:pale_oak_leaves", "minecraft:mangrove_leaves",
    "minecraft:oak_log", "minecraft:birch_log", "minecraft:spruce_log", "minecraft:jungle_log",
    "minecraft:acacia_log", "minecraft:dark_oak_log", "minecraft:cherry_log",
    "minecraft:leaf_litter", "minecraft:short_grass", "minecraft:tall_grass",
    "minecraft:fern", "minecraft:large_fern", "minecraft:wildflowers", "minecraft:dead_bush",
    "minecraft:vine", "minecraft:seagrass", "minecraft:brown_mushroom", "minecraft:red_mushroom",
}


def load(cx: int, cz: int, radius: int, y_lo: int = 32, y_hi: int = 160) -> dict[tuple[int, int, int], str]:
    rx, rz = cx // 32, cz // 32
    path = f"{REGION_DIR}/r.{rx}.{rz}.mca"
    if not os.path.exists(path):
        raise SystemExit(f"region file missing: {path} (forceload and save the chunk first)")
    region = open(path, "rb").read()
    blocks: dict[tuple[int, int, int], str] = {}
    for x in range(cx - radius, cx + radius + 1):
        for z in range(cz - radius, cz + radius + 1):
            raw = read_chunk(region, x & 31, z & 31)
            if raw is None:
                continue
            for section in parse_nbt(raw).get("sections", []):
                section_y = section["Y"] * 16
                # Decoding every section of 25 chunks is ~10M palette lookups per
                # site; the surface window is enough for a Marker and keeps the
                # tool interactive.
                if section_y + 15 < y_lo or section_y > y_hi:
                    continue
                states = section.get("block_states", {})
                palette = [entry["Name"] for entry in states.get("palette", [])]
                if not palette:
                    continue
                data = states.get("data", [])
                bits = max(4, (len(palette) - 1).bit_length())
                indices = unpack_indices(data, bits, 4096) if data else [0] * 4096
                for i, entry in enumerate(indices):
                    name = palette[entry]
                    if name in TRANSPARENT:
                        continue
                    blocks[(x * 16 + i % 16, section_y + i // 256, z * 16 + (i % 256) // 16)] = name
    return blocks


class Image:
    def __init__(self, width: int, height: int, background: tuple[int, int, int]) -> None:
        self.width = width
        self.height = height
        self.pixels = bytearray(background * (width * height))

    def put(self, x: int, y: int, colour: tuple[int, int, int]) -> None:
        if 0 <= x < self.width and 0 <= y < self.height:
            offset = (y * self.width + x) * 3
            self.pixels[offset:offset + 3] = bytes(colour)

    def fill_triangle(self, points: list[tuple[int, int]], colour: tuple[int, int, int]) -> None:
        (x0, y0), (x1, y1), (x2, y2) = points
        min_y = max(0, min(y0, y1, y2))
        max_y = min(self.height - 1, max(y0, y1, y2))
        for y in range(min_y, max_y + 1):
            edges = []
            for (ax, ay), (bx, by) in ((points[0], points[1]), (points[1], points[2]), (points[2], points[0])):
                if ay == by:
                    continue
                if min(ay, by) <= y < max(ay, by):
                    edges.append(ax + (y - ay) * (bx - ax) / (by - ay))
            if len(edges) < 2:
                continue
            start, end = int(min(edges) + 0.5), int(max(edges) + 0.5)
            for x in range(max(0, start), min(self.width - 1, end) + 1):
                self.put(x, y, colour)

    def fill_quad(self, points: list[tuple[int, int]], colour: tuple[int, int, int]) -> None:
        self.fill_triangle([points[0], points[1], points[2]], colour)
        self.fill_triangle([points[0], points[2], points[3]], colour)

    def save(self, path: str) -> None:
        raw = bytearray()
        for y in range(self.height):
            raw.append(0)
            raw += self.pixels[y * self.width * 3:(y + 1) * self.width * 3]

        def chunk(tag: bytes, payload: bytes) -> bytes:
            return (struct.pack(">I", len(payload)) + tag + payload
                    + struct.pack(">I", zlib.crc32(tag + payload) & 0xFFFFFFFF))

        header = struct.pack(">IIBBBBB", self.width, self.height, 8, 2, 0, 0, 0)
        with open(path, "wb") as handle:
            handle.write(b"\x89PNG\r\n\x1a\n")
            handle.write(chunk(b"IHDR", header))
            handle.write(chunk(b"IDAT", zlib.compress(bytes(raw), 9)))
            handle.write(chunk(b"IEND", b""))


def project(x: int, y: int, z: int, y_max: int, x_min: int, z_min: int) -> tuple[int, int, int, int]:
    """Screen position of a block's cube centre plus its depth key."""
    px = (x - z) * (TILE_W // 2)
    py = (x + z) * (TILE_H // 2) - (y_max - y) * TILE_H
    return px, py, 0, 0


def render(blocks: dict[tuple[int, int, int], str], foliage: bool = False) -> Image:
    g2 = {p: n for p, n in blocks.items() if n.startswith("g2xmc:") or n == "minecraft:chest"}
    xs = [p[0] for p in g2]
    zs = [p[2] for p in g2]
    ys = [p[1] for p in g2]
    x_min, x_max = min(xs) - MARGIN_XZ, max(xs) + MARGIN_XZ
    z_min, z_max = min(zs) - MARGIN_XZ, max(zs) + MARGIN_XZ
    y_max, y_min = max(ys) + MARGIN_ABOVE, min(ys) - MARGIN_BELOW

    width = (x_max - x_min + z_max - z_min + 4) * (TILE_W // 2)
    height = (x_max - x_min + z_max - z_min + 4) * (TILE_H // 2) + (y_max - y_min) * TILE_H + TILE_H

    image = Image(width, height, SKY)
    origin_x = (z_max - z_min) * (TILE_W // 2) + TILE_W
    origin_y = TILE_H

    def sprite(x: int, y: int, z: int) -> tuple[int, int]:
        # Screen origin of the cube's top face. Depth grows with x + z, height
        # with y, so both offsets are relative to the far/top corner of the box.
        sx = origin_x + (x - x_min - (z - z_min)) * (TILE_W // 2)
        sy = origin_y + ((x - x_min) + (z - z_min)) * (TILE_H // 2) + (y_max - y) * TILE_H
        return sx, sy

    # Painter's algorithm: the camera looks along (-1, -1, -1), so a block is
    # nearer the viewer the larger x + y + z is. Draw far blocks first. Blocks
    # with a solid neighbour on all three camera-facing sides are skipped: they
    # are hidden anyway and they were what buried the structure under dirt.
    solid = {p for p, n in blocks.items() if n not in TRANSPARENT}

    def exposed(p: tuple[int, int, int]) -> bool:
        x, y, z = p
        return ((x + 1, y, z) not in solid) or ((x, y + 1, z) not in solid) or ((x, y, z + 1) not in solid)

    for (x, y, z) in sorted(blocks, key=lambda p: (p[0] + p[1] + p[2], p[1], p[0])):
        name = blocks[(x, y, z)]
        if name in TRANSPARENT or (not foliage and name in FOLIAGE):
            continue
        if not (x_min <= x <= x_max and z_min <= z <= z_max and y_min <= y <= y_max):
            continue
        if not exposed((x, y, z)):
            continue
        top, left, right = PALETTE.get(name, UNKNOWN)
        sx, sy = sprite(x, y, z)
        half_w, half_h, drop = TILE_W // 2, TILE_H // 2, TILE_H
        image.fill_quad([(sx, sy), (sx + half_w, sy + half_h), (sx, sy + TILE_H), (sx - half_w, sy + half_h)], top)
        image.fill_quad([(sx - half_w, sy + half_h), (sx, sy + TILE_H), (sx, sy + TILE_H + drop),
                         (sx - half_w, sy + half_h + drop)], left)
        image.fill_quad([(sx, sy + TILE_H), (sx + half_w, sy + half_h), (sx + half_w, sy + half_h + drop),
                         (sx, sy + TILE_H + drop)], right)
    return image


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    os.makedirs(OUT_DIR, exist_ok=True)
    args = sys.argv[1:]
    foliage = "--foliage" in args
    sites = [arg for arg in args if not arg.startswith("--")]
    if not sites:
        print(__doc__)
        return 2
    for arg in sites:
        cx, cz = (int(part) for part in arg.split(":"))
        blocks = load(cx, cz, radius=2)
        g2 = Counter(n for n in blocks.values() if n.startswith("g2xmc:"))
        if not g2:
            print(f"{arg}: no g2xmc blocks in the loaded area")
            continue
        image = render(blocks, foliage=foliage)
        path = f"{OUT_DIR}/marker_{cx}_{cz}.png".replace("-", "m")
        image.save(path)
        counts = {k.replace("g2xmc:", ""): v for k, v in sorted(g2.items())}
        chests = sum(1 for n in blocks.values() if n == "minecraft:chest")
        print(f"{arg}: {counts} chests={chests} -> {path} ({image.width}x{image.height})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
