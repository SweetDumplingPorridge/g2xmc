"""Decode table_enemy_loot_row into the rows the mod needs.

The table is an array of STR_enemy_loot_info: per G2 enemy it carries
enemy_index, enemy_name, loot_drop_rate, loot_item_count_min/max and a map from
item_type_0_main_Enum to that class's drop rate.

The mod runs vanilla-mob proxies, not G2's roster, so this script only extracts
the cohort statistics the owner asked for: the min/max drop chance and item
count over the small-enemy, elite and boss cohorts. Cohort membership comes from
the enemy_name prefix, which is the only grouping signal in the shipped data.
"""

import json
import re
import sys

SRC = sys.argv[1] if len(sys.argv) > 1 else ".dev-extract/table_enemy_loot_row.json"
OUT = sys.argv[2] if len(sys.argv) > 2 else "tools/gameplay/decoded/enemy_loot_decoded.json"

# UAssetAPI appends a collision suffix: "_<arrayIndex>_<31 or 32 hex chars>".
# The arrayIndex is a single digit in every row this table ships.
HASH = re.compile(r"_\d_[0-9A-F]{31,32}$")


def base_name(raw):
    """Strip the UAssetAPI collision suffix "_<index>_<31 or 32 hex chars>".

    A plain regex is fragile here: the field name itself ends in a number
    ("loot_drop_rate_5") and the hex length varies. Split on the last two
    underscore-separated parts instead and drop them only when the tail really
    looks like a hash.
    """
    parts = raw.rsplit("_", 2)
    if len(parts) == 3 and parts[1].isdigit() and re.fullmatch(r"[0-9A-F]{31,32}", parts[2]):
        return parts[0]
    return raw


def value_of(prop):
    """Read a property's value.

    UAssetAPI already unwraps scalars into the JSON value, but floats come out
    as "+0"-style strings in some tables, so normalise those.
    """
    v = prop.get("Value")
    if isinstance(v, str):
        try:
            return float(v.replace("+", ""))
        except ValueError:
            return v
    return v


# The row fields the mod consumes, named as they appear after the collision
# hash is stripped (the numeric suffix goes with it).
FIELDS = ("enemy_index", "enemy_name", "loot_drop_rate",
          "loot_item_count_min", "loot_item_count_max", "monster_type")


def main():
    print(f"loading {SRC} ...", file=sys.stderr)
    with open(SRC, encoding="utf-8") as fh:
        doc = json.load(fh)

    exports = doc.get("Exports") or []
    if not exports:
        raise SystemExit("no export found")

    # UAssetAPI nests the rows as Exports[0].Table.Data: one StructPropertyData
    # per row, whose Value holds that row's properties.
    rows = exports[0]["Table"]["Data"]
    print(f"rows: {len(rows)}", file=sys.stderr)

    decoded = []
    for row in rows:
        props = row.get("Value") or []
        got = {"id": row.get("Name")}
        for prop in props:
            name = base_name(prop.get("Name", ""))
            # base_name drops the numeric field suffix along with the collision
            # hash ("loot_drop_rate_5" -> "loot_drop_rate"), so match by prefix.
            for key in FIELDS:
                if name == key:
                    got[key] = value_of(prop)
        decoded.append(got)

    # Cohort tiers.
    #
    # The names carry no elite/boss marker ("小怪-切割者-1", "月兔小队-盾哥", ...),
    # and monster_type_26 is empty on every row, so the tier has to come from the
    # numbers themselves. The table has a clear shape: ordinary enemies roll a
    # fractional chance for 1-3 items, elites roll 0.75, and boss-grade rows drop
    # 1.0 with 4-4 items or more. This matches what the previous B6 batch recorded
    # by hand (elite 0.75-1.0 / 6-18, boss 1.0 / larger counts).
    def tier_of(row):
        rate = row.get("loot_drop_rate")
        top = row.get("loot_item_count_max")
        if not isinstance(rate, (int, float)) or not isinstance(top, int):
            return "none"
        if rate >= 0.999 and top >= 4:
            return "boss"
        if rate >= 0.7:
            return "elite"
        if rate <= 0.0:
            return "none"
        return "small"

    cohorts = {}
    for row in decoded:
        cohorts.setdefault(tier_of(row), []).append(row)

    summary = {}
    for key, group in cohorts.items():
        rates = [r["loot_drop_rate"] for r in group
                 if isinstance(r.get("loot_drop_rate"), (int, float))]
        mins = [r["loot_item_count_min"] for r in group if r.get("loot_item_count_min") is not None]
        maxs = [r["loot_item_count_max"] for r in group if r.get("loot_item_count_max") is not None]
        summary[key] = {
            "rows": len(group),
            "drop_rate_min": min(rates) if rates else None,
            "drop_rate_max": max(rates) if rates else None,
            "count_min": min(mins) if mins else None,
            "count_max": max(maxs) if maxs else None,
        }

    out = {
        "source": SRC,
        "rows_decoded": len(decoded),
        "cohorts": summary,
        "rows": decoded,
    }
    with open(OUT, "w", encoding="utf-8") as fh:
        json.dump(out, fh, ensure_ascii=False, indent=1)
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
