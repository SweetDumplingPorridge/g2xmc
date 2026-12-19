#!/usr/bin/env python3
"""Generate the formal quality drop weight table from committed decoded data.

Source: tools/gameplay/decoded/equipment_affixes.json -> table_loot_LV_random.
The six weights are kept as decoded float values; no per-cohort mapping, level
gate, drop-table wiring, pity rule or item generation is implied here. Test
fixtures must remain separate from this resource.
"""

import argparse
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))

DEFAULT_DECODED = os.path.join(HERE, "decoded", "equipment_affixes.json")
DEFAULT_OUT = os.path.join(
    ROOT, "src", "main", "resources", "data", "g2xmc", "gameplay", "quality_weights.json")

QUALITY_IDS = ("bad", "normal", "good", "very_good", "epic", "forget")


def build(decoded_path):
    with open(decoded_path, encoding="utf-8") as fh:
        decoded = json.load(fh)
    table = decoded.get("table_loot_LV_random")
    if not isinstance(table, dict):
        raise ValueError("decoded data is missing table_loot_LV_random")
    rows = table.get("rows")
    if not isinstance(rows, list) or len(rows) != len(QUALITY_IDS):
        raise ValueError("table_loot_LV_random must have exactly 6 rows")
    if table.get("row_count") != len(QUALITY_IDS):
        raise ValueError(
            f"table_loot_LV_random row_count {table.get('row_count')} != {len(QUALITY_IDS)}")

    weights = []
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("quality weight row must be an object")
        code_entry = None
        weight_entry = None
        for value in row.values():
            if not isinstance(value, dict):
                continue
            if value.get("t") == "Byte" and "value" in value and "display_name" in value:
                code_entry = value
            if "v" in value:
                weight_entry = value
        if code_entry is None or weight_entry is None:
            raise ValueError(f"quality weight row {row.get('id')} is incomplete")
        code = code_entry.get("value")
        if isinstance(code, bool) or not isinstance(code, int):
            raise ValueError(f"quality row {row.get('id')} has non-integer code {code!r}")
        if not (0 <= code < len(QUALITY_IDS)):
            raise ValueError(f"quality row {row.get('id')} has out-of-range code {code!r}")
        source_id = code_entry.get("display_name")
        if not isinstance(source_id, str) or not source_id.strip():
            raise ValueError(f"quality row {row.get('id')} has no source display name")
        weight = weight_entry.get("v")
        if isinstance(weight, bool) or not isinstance(weight, (int, float)):
            raise ValueError(f"quality row {row.get('id')} has non-numeric weight {weight!r}")
        weight = float(weight)
        if not math.isfinite(weight) or weight <= 0.0:
            raise ValueError(f"quality row {row.get('id')} has invalid weight {weight!r}")
        weights.append({
            "quality": QUALITY_IDS[code],
            "code": code,
            "source_id": source_id,
            "weight": weight,
        })

    weights.sort(key=lambda item: item["code"])
    codes = [item["code"] for item in weights]
    if codes != list(range(len(QUALITY_IDS))):
        raise ValueError(f"quality weight codes must be 0..5 once each, got {codes}")
    total = sum(item["weight"] for item in weights)
    if abs(total - 1.0) > 1e-5:
        raise ValueError(f"quality weights must sum to 1 within 1e-5, got {total}")

    return {
        "schema": 1,
        "source": "tools/gameplay/decoded/equipment_affixes.json#table_loot_LV_random",
        "note": (
            "Decoded original six-tier quality drop weights only. No small/normal/big "
            "cohort mapping, level gate, drop table, pity rule or item generation is "
            "implied; test fixtures remain separate."
        ),
        "weights": weights,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--decoded", default=DEFAULT_DECODED)
    parser.add_argument("--out", default=DEFAULT_OUT)
    args = parser.parse_args()
    table = build(args.decoded)
    with open(args.out, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(table, fh, ensure_ascii=False, indent=1)
        fh.write("\n")
    print(f"wrote {len(table['weights'])} quality weights to {args.out}", file=sys.stderr)


if __name__ == "__main__":
    main()
