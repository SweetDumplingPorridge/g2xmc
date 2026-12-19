#!/usr/bin/env python3
"""Generate formal raw equipment price bases from committed decoded data.

Source: tools/gameplay/decoded/equipment_affixes.json -> table_price_info.
The six money/bullet bases and original quality enum names are kept raw; no
rounding, formal integer recycle output, item definition, machine pricing or
drop wiring is implied.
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
    ROOT, "src", "main", "resources", "data", "g2xmc", "gameplay", "price_bases.json")


def build(decoded_path):
    with open(decoded_path, encoding="utf-8") as fh:
        decoded = json.load(fh)
    table = decoded.get("table_price_info")
    if not isinstance(table, dict):
        raise ValueError("decoded data is missing table_price_info")
    rows = table.get("rows")
    if not isinstance(rows, list) or len(rows) != 6:
        raise ValueError("table_price_info must have exactly 6 rows")
    if table.get("row_count") != 6:
        raise ValueError(f"table_price_info row_count {table.get('row_count')} != 6")

    tiers = []
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("price base row must be an object")
        code_entry = None
        money_entry = None
        bullet_entry = None
        for key, value in row.items():
            if not isinstance(value, dict):
                continue
            if value.get("t") == "Byte" and "value" in value and "display_name" in value:
                code_entry = value
            if key.startswith("item_price_money") and "v" in value:
                money_entry = value
            if key.startswith("item_price_bullet") and "v" in value:
                bullet_entry = value
        if code_entry is None or money_entry is None or bullet_entry is None:
            raise ValueError(f"price base row {row.get('id')} is incomplete")
        code = code_entry.get("value")
        if isinstance(code, bool) or not isinstance(code, int) or not (0 <= code < 6):
            raise ValueError(f"price base row {row.get('id')} has invalid code {code!r}")
        quality_enum = code_entry.get("raw")
        source_id = code_entry.get("display_name")
        if not isinstance(quality_enum, str) or not quality_enum.strip():
            raise ValueError(f"price base row {row.get('id')} has no raw quality enum")
        if not isinstance(source_id, str) or not source_id.strip():
            raise ValueError(f"price base row {row.get('id')} has no source display name")
        bases = []
        for label, entry in (("money", money_entry), ("bullet", bullet_entry)):
            value = entry.get("v")
            if isinstance(value, bool) or not isinstance(value, (int, float)):
                raise ValueError(f"price base row {row.get('id')} has non-numeric {label} base {value!r}")
            value = float(value)
            if not math.isfinite(value) or value <= 0.0:
                raise ValueError(f"price base row {row.get('id')} has invalid {label} base {value!r}")
            bases.append(value)
        tiers.append({
            "code": code,
            "quality_enum": quality_enum.strip(),
            "source_id": source_id.strip(),
            "money_base": bases[0],
            "bullet_base": bases[1],
        })

    tiers.sort(key=lambda item: item["code"])
    codes = [tier["code"] for tier in tiers]
    if codes != list(range(6)):
        raise ValueError(f"price base codes must be 0..5 once each, got {codes}")
    enums = [tier["quality_enum"] for tier in tiers]
    if len(set(enums)) != 6:
        raise ValueError("price base quality enums must be unique")

    return {
        "schema": 1,
        "source": "tools/gameplay/decoded/equipment_affixes.json#table_price_info",
        "note": (
            "Raw decoded six-tier money/bullet bases and original quality enum names only. "
            "No rounding, formal integer recycle output, machine pricing, item definition "
            "or drop wiring is implied; test fixtures remain separate."
        ),
        "tiers": tiers,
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
    print(f"wrote {len(table['tiers'])} price base tiers to {args.out}", file=sys.stderr)


if __name__ == "__main__":
    main()
