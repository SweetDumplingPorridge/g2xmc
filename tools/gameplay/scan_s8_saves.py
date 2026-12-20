#!/usr/bin/env python3
"""Read-only scanner for S08 kill-count IntProperty fields in original saves.

Parses the GVAS property frame after an ASCII ``S8_kill_count_XXX`` name:
NUL, type FString (``IntProperty\\0``), size 4, array index 0, guid flag 0,
then the 4-byte little-endian integer value. No save file is modified or
copied; only aggregate counts are printed.
"""

import argparse
import collections
import json
import os
import re
import struct
import sys

CHARS = ("AYA", "MMJ", "NUE", "YUK", "TEN", "RES")
NAME_RE = re.compile(rb"S8_kill_count_(AYA|MMJ|NUE|YUK|TEN|RES)")
TYPE = b"IntProperty\x00"


def decode_value(data, match):
    """Return the integer value for a matched property, or None if not a plain IntProperty."""
    pos = match.end()
    if pos + 1 + 4 + len(TYPE) + 4 + 4 + 1 + 4 > len(data):
        return None
    if data[pos] != 0:
        return None
    pos += 1
    type_len = struct.unpack_from("<i", data, pos)[0]
    pos += 4
    if type_len != len(TYPE) or data[pos:pos + type_len] != TYPE:
        return None
    pos += type_len
    size = struct.unpack_from("<i", data, pos)[0]
    pos += 4
    array_index = struct.unpack_from("<i", data, pos)[0]
    pos += 4
    has_guid = data[pos]
    pos += 1
    if size != 4 or array_index != 0 or has_guid != 0:
        return None
    return struct.unpack_from("<i", data, pos)[0]


def scan_file(path):
    with open(path, "rb") as fh:
        data = fh.read()
    found = []
    for match in NAME_RE.finditer(data):
        value = decode_value(data, match)
        if value is not None:
            found.append((match.group(1).decode("ascii"), value))
    return found


def scan(root):
    total_sav = 0
    gg_save_d = 0
    gg_with_s8 = 0
    other_with_s8 = []
    names = collections.Counter()
    values = collections.Counter()
    for base, _dirs, files in os.walk(root):
        for filename in files:
            if not filename.lower().endswith(".sav"):
                continue
            total_sav += 1
            is_gg = filename.lower().startswith("gg_save_d")
            if is_gg:
                gg_save_d += 1
            path = os.path.join(base, filename)
            try:
                found = scan_file(path)
            except OSError:
                continue
            if found:
                if is_gg:
                    gg_with_s8 += 1
                else:
                    other_with_s8.append(path)
                for character, value in found:
                    names[character] += 1
                    values[(character, value)] += 1
    return {
        "root": root,
        "total_sav": total_sav,
        "gg_save_d_files": gg_save_d,
        "gg_save_d_with_s8": gg_with_s8,
        "other_s8_files": other_with_s8,
        "field_counts_by_character": dict(sorted(names.items())),
        "value_counts": {
            f"{character}:{value}": count
            for (character, value), count in sorted(values.items())
        },
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=r"D:\G2Depart_ModVersion")
    args = parser.parse_args()
    if not os.path.isdir(args.root):
        print(f"save root is not a directory: {args.root}", file=sys.stderr)
        return 2
    print(json.dumps(scan(args.root), ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
