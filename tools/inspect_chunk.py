#!/usr/bin/env python3
"""Offline inspection of a generated chunk: structure starts, g2xmc blocks, biomes.

Throwaway verification tool for the Marker spot check (not shipped in the mod).
Usage: python /tmp/inspect_marker_chunk.py <region.mca> <chunkX> <chunkZ>
"""
import gzip
import io
import struct
import sys
import zlib


def parse_nbt(data: bytes):
    pos = 0

    def read(fmt, size):
        nonlocal pos
        value = struct.unpack_from(fmt, data, pos)[0]
        pos += size
        return value

    def read_string():
        nonlocal pos
        length = struct.unpack_from(">H", data, pos)[0]
        pos += 2
        text = data[pos:pos + length].decode("utf-8", "replace")
        pos += length
        return text

    def read_payload(tag):
        nonlocal pos
        if tag == 1:
            return read(">b", 1)
        if tag == 2:
            return read(">h", 2)
        if tag == 3:
            return read(">i", 4)
        if tag == 4:
            return read(">q", 8)
        if tag == 5:
            return read(">f", 4)
        if tag == 6:
            return read(">d", 8)
        if tag == 7:
            length = read(">i", 4)
            value = data[pos:pos + length]
            pos += length
            return value
        if tag == 8:
            return read_string()
        if tag == 9:
            element = read(">b", 1)
            count = read(">i", 4)
            return [read_payload(element) for _ in range(count)]
        if tag == 10:
            compound = {}
            while True:
                child = read(">b", 1)
                if child == 0:
                    return compound
                name = read_string()
                compound[name] = read_payload(child)
        if tag == 11:
            count = read(">i", 4)
            values = struct.unpack_from(f">{count}i", data, pos)
            pos += 4 * count
            return list(values)
        if tag == 12:
            count = read(">i", 4)
            values = struct.unpack_from(f">{count}q", data, pos)
            pos += 8 * count
            return list(values)
        raise ValueError(f"unknown tag {tag}")

    tag = data[0]
    pos = 1
    assert tag == 10, "root must be a compound"
    read_string()
    return read_payload(10)


def read_chunk(region: bytes, local_x: int, local_z: int):
    index = local_x + local_z * 32
    offset = struct.unpack_from(">I", region, index * 4)[0] >> 8
    if offset == 0:
        return None
    length = struct.unpack_from(">I", region, offset * 4096)[0]
    compression = region[offset * 4096 + 4]
    payload = region[offset * 4096 + 5:offset * 4096 + 4 + length]
    if compression == 1:
        return gzip.decompress(payload)
    if compression == 2:
        return zlib.decompress(payload)
    return payload


def unpack_indices(longs, bits, count):
    mask = (1 << bits) - 1
    out = []
    per_long = 64 // bits
    for value in longs:
        value &= (1 << 64) - 1
        for shift in range(per_long):
            if len(out) >= count:
                return out
            out.append((value >> (shift * bits)) & mask)
    return out


def main() -> int:
    path, chunk_x, chunk_z = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
    with open(path, "rb") as handle:
        region = handle.read()
    raw = read_chunk(region, chunk_x & 31, chunk_z & 31)
    if raw is None:
        print("chunk not present in region file")
        return 1
    chunk = parse_nbt(raw)

    starts = chunk.get("structures", {}).get("starts", {})
    print("structure starts:", list(starts.keys()))
    for name, start in starts.items():
        print(f"  {name}: {start.get('start_pos')} chunk {start.get('ChunkX')},{start.get('ChunkZ')}")

    found = 0
    for section in chunk.get("sections", []):
        palette = section.get("block_states", {}).get("palette", [])
        names = [entry.get("Name") for entry in palette]
        g2_ids = [i for i, name in enumerate(names) if name and name.startswith("g2xmc:")]
        biomes = section.get("biomes", {})
        biome_names = [entry if isinstance(entry, str) else entry.get("Name")
                       for entry in biomes.get("palette", []) if entry]
        if not g2_ids and not biome_names:
            continue
        section_y = section.get("Y")
        states = section.get("block_states", {})
        data = states.get("data", [])
        bits = max(4, (len(names) - 1).bit_length())
        indices = unpack_indices(data, bits, 4096) if data else [0] * 4096
        for index, entry in enumerate(indices):
            if entry in g2_ids:
                y = section_y * 16 + index // 256
                z = (index % 256) // 16
                x = index % 16
                print(f"  {names[entry]} at ({chunk_x * 16 + x}, {y}, {chunk_z * 16 + z})")
                found += 1
        if biome_names:
            print(f"  section Y={section_y} biomes: {biome_names}")
    print(f"g2xmc blocks found: {found}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
