#!/usr/bin/env python3
"""Generate the formal S08 food candidate list from committed decoded data.

Source list: original v1.0.52 LT_EX_drop_food_S08_random_array (11 global ids:
668, 672, 674, 675, 676, 680, 681, 682, 691, 692, 714; 667 is excluded).
Each row is cross-checked against tools/gameplay/decoded/item_tables.json -> use.
Raw ids, decoded name/kind_enum/rarity_enum, numeric price_money/price_bullet,
and raw type_text/flavour/icon are kept; type_text retains the original literal
{X} placeholder. The original UI_item_hovered update_block_4 branch replaces
{X} with a rounded heal percent for these main/use enum ordinals (previewed by
S08FoodHeal), but no icon mapping, item definition, random selection algorithm
or drop hook is implied here.
"""

import argparse
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))

DEFAULT_DECODED = os.path.join(HERE, "decoded", "item_tables.json")
DEFAULT_OUT = os.path.join(
    ROOT, "src", "main", "resources", "data", "g2xmc", "gameplay", "s08_food_table.json")

ORIGINAL_FOOD_GLOBAL_IDS = (668, 672, 674, 675, 676, 680, 681, 682, 691, 692, 714)


def numeric(value):
    if isinstance(value, bool) or not isinstance(value, (int, float, str)):
        raise ValueError(f"value is not numeric: {value!r}")
    try:
        parsed = float(value)
    except (TypeError, ValueError):
        raise ValueError(f"value is not numeric: {value!r}") from None
    if not math.isfinite(parsed):
        raise ValueError(f"value is not finite: {value!r}")
    return parsed


def build(decoded_path):
    with open(decoded_path, encoding="utf-8") as fh:
        decoded = json.load(fh)
    rows = decoded.get("use")
    if not isinstance(rows, list):
        raise ValueError("decoded data is missing use rows")
    by_id = {}
    for row in rows:
        gid = row.get("global_id")
        if isinstance(gid, bool) or not isinstance(gid, int):
            raise ValueError(f"use row has non-integer global_id {gid!r}")
        if gid in by_id:
            raise ValueError(f"duplicate use row global_id {gid}")
        by_id[gid] = row

    foods = []
    for gid in ORIGINAL_FOOD_GLOBAL_IDS:
        row = by_id.get(gid)
        if row is None:
            raise ValueError(f"S08 food row {gid} is missing from decoded use table")
        name = row.get("name")
        if not isinstance(name, str) or not name.strip():
            raise ValueError(f"S08 food row {gid} has no decoded name")
        kind_enum = row.get("kind_enum")
        if not isinstance(kind_enum, str) or not kind_enum.strip():
            raise ValueError(f"S08 food row {gid} has no decoded kind_enum")
        rarity_enum = row.get("rarity_enum")
        if not isinstance(rarity_enum, str) or not rarity_enum.strip():
            raise ValueError(f"S08 food row {gid} has no decoded rarity_enum")
        try:
            price_money = numeric(row.get("price_money"))
        except ValueError:
            price_money = float("nan")
        if not math.isfinite(price_money) or price_money <= 0.0:
            raise ValueError(f"S08 food row {gid} has invalid price_money {row.get('price_money')!r}")
        try:
            price_bullet = numeric(row.get("price_bullet"))
        except ValueError:
            price_bullet = float("nan")
        if not math.isfinite(price_bullet) or price_bullet < 0.0:
            raise ValueError(f"S08 food row {gid} has invalid price_bullet {row.get('price_bullet')!r}")
        type_text = row.get("type_text")
        if not isinstance(type_text, str) or not type_text.strip():
            raise ValueError(f"S08 food row {gid} has no decoded type_text")
        if "{X}" not in type_text:
            raise ValueError(f"S08 food row {gid} type_text must retain {{X}} placeholder")
        flavour = row.get("flavour")
        if not isinstance(flavour, str) or not flavour.strip():
            raise ValueError(f"S08 food row {gid} has no decoded flavour")
        icon = row.get("icon")
        if isinstance(icon, bool) or not isinstance(icon, int):
            raise ValueError(f"S08 food row {gid} has invalid icon {icon!r}")
        foods.append({
            "global_id": gid,
            "name": name.strip(),
            "kind_enum": kind_enum.strip(),
            "rarity_enum": rarity_enum.strip(),
            "price_money": price_money,
            "price_bullet": price_bullet,
            "type_text": type_text,
            "flavour": flavour,
            "icon": icon,
        })

    if len({item["global_id"] for item in foods}) != len(ORIGINAL_FOOD_GLOBAL_IDS):
        raise ValueError("S08 food list must contain 11 unique global ids")

    return {
        "schema": 1,
        "source": (
            "v1.0.52 LT_EX_drop_food_S08_random_array; decoded via "
            "tools/gameplay/decoded/item_tables.json#use"
        ),
        "note": (
            "Original S08 food candidate global ids with decoded name/kind_enum/rarity_enum, "
            "numeric price_money/price_bullet, and raw type_text/flavour/icon only. type_text "
            "retains the original literal {X} placeholder; the original UI_item_hovered "
            "update_block_4 display branch replaces {X} with a rounded heal percent for these "
            "main/use enum ordinals (previewed by S08FoodHeal). Icon mapping, item definition, "
            "Item.Properties, registration, random selection order or kill-drop wiring is not "
            "implied; test fixtures remain separate. Global id 667 is excluded by the original list."
        ),
        "foods": foods,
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
    print(f"wrote {len(table['foods'])} S08 food candidates to {args.out}", file=sys.stderr)


if __name__ == "__main__":
    main()
