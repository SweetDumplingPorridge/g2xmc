#!/usr/bin/env python3
"""Generate the formal raw recycle table from committed decoded data.

This reads only ``tools/gameplay/decoded/item_tables.json`` (and the catalogue
ids for cross-reference) and writes the runtime resource. It deliberately keeps
the raw decoded amount fields:

  equipment     bullet_rate
  use           price_bullet
  misc          price_bullet
  upgrade_mods  price_bullet

Rows whose raw field is zero are omitted. No rounding, output derivation,
item registration or component stamping happens here; those remain separate
decisions. Test fixtures must stay separate from this resource.
"""

import argparse
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))

DEFAULT_DECODED = os.path.join(HERE, "decoded", "item_tables.json")
DEFAULT_CATALOGUE = os.path.join(
    ROOT, "src", "main", "resources", "data", "g2xmc", "gameplay", "catalogue.json")
DEFAULT_OUT = os.path.join(
    ROOT, "src", "main", "resources", "data", "g2xmc", "gameplay", "recycle_table.json")

SECTIONS = (
    ("equipment", "bullet_rate"),
    ("use", "price_bullet"),
    ("misc", "price_bullet"),
    ("upgrade_mods", "price_bullet"),
)


def numeric(value):
    """Strictly read a decoded scalar; malformed values must fail loudly."""
    if isinstance(value, bool) or value is None:
        raise ValueError(f"recycle value is not numeric: {value!r}")
    if isinstance(value, (int, float)):
        raw = float(value)
    elif isinstance(value, str):
        text = value.strip().replace("+", "")
        try:
            raw = float(text)
        except ValueError as failure:
            raise ValueError(f"recycle value is not numeric: {value!r}") from failure
    else:
        raise ValueError(f"recycle value is not numeric: {value!r}")
    if not math.isfinite(raw):
        raise ValueError(f"recycle value must be finite: {value!r}")
    if raw < 0.0:
        raise ValueError(f"recycle value must be >= 0: {value!r}")
    return raw


def build(decoded_path, catalogue_path):
    with open(decoded_path, encoding="utf-8") as fh:
        decoded = json.load(fh)
    with open(catalogue_path, encoding="utf-8") as fh:
        catalogue = json.load(fh)
    catalogue_by_row = {item["source_row"]: item["id"] for item in catalogue["items"]}

    entries = []
    counts = {}
    total_rows = 0
    for section, field in SECTIONS:
        rows = decoded.get(section, [])
        total_rows += len(rows)
        positive = []
        for row in rows:
            if field not in row:
                raise ValueError(
                    f"{section} row {row.get('global_id')} is missing {field}")
            raw = numeric(row[field])
            if raw <= 0.0:
                continue
            entry = {
                "key": f"{section}:{row['global_id']}",
                "section": section,
                "global_id": int(row["global_id"]),
                "field": field,
                "raw": raw,
            }
            if section == "equipment":
                catalogue_id = catalogue_by_row.get(int(row["global_id"]))
                if catalogue_id is None:
                    raise ValueError(
                        f"equipment row {row['global_id']} has no catalogue id")
                entry["catalogue_id"] = catalogue_id
                quality_enum = row.get("rarity_enum")
                if not isinstance(quality_enum, str) or not quality_enum.strip():
                    raise ValueError(
                        f"equipment row {row['global_id']} has no original rarity_enum")
                entry["quality_enum"] = quality_enum.strip()
            positive.append(entry)
        positive.sort(key=lambda item: item["global_id"])
        counts[section] = len(positive)
        entries.extend(positive)

    runtime_count = decoded.get("runtime_row_count")
    if runtime_count is not None and runtime_count != total_rows:
        raise ValueError(
            f"decoded runtime_row_count {runtime_count} != section rows {total_rows}")
    equipment_rows = decoded.get("equipment", [])
    for row in equipment_rows:
        if int(row["global_id"]) not in catalogue_by_row:
            raise ValueError(
                f"equipment row {row['global_id']} is missing from the catalogue")
    if len(catalogue_by_row) != len(equipment_rows):
        raise ValueError(
            f"catalogue has {len(catalogue_by_row)} rows for {len(equipment_rows)} equipment rows")
    if sum(counts.values()) != len(entries):
        raise ValueError("recycle section counts do not sum to entries")

    return {
        "schema": 1,
        "source": {
            "decoded": "tools/gameplay/decoded/item_tables.json",
            "catalogue": "src/main/resources/data/g2xmc/gameplay/catalogue.json",
            "fields": {
                "equipment": "bullet_rate",
                "use": "price_bullet",
                "misc": "price_bullet",
                "upgrade_mods": "price_bullet",
            },
        },
        "note": (
            "Raw decoded nonzero ammo-material recycle fields only. No rounding, "
            "derived output, item definition, Item.Properties, registration or "
            "component stamping is implied; test fixtures remain separate."
        ),
        "total_rows": total_rows,
        "counts": counts,
        "entries": entries,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--decoded", default=DEFAULT_DECODED)
    parser.add_argument("--catalogue", default=DEFAULT_CATALOGUE)
    parser.add_argument("--out", default=DEFAULT_OUT)
    args = parser.parse_args()
    table = build(args.decoded, args.catalogue)
    with open(args.out, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(table, fh, ensure_ascii=False, indent=1)
        fh.write("\n")
    print(
        f"wrote {len(table['entries'])} positive entries from {table['total_rows']} rows "
        f"to {args.out}; counts={table['counts']}",
        file=sys.stderr,
    )


if __name__ == "__main__":
    main()
