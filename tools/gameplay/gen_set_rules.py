#!/usr/bin/env python3
"""Generate the formal 75-set piece-tier bonus table from committed decoded data.

Inputs:
  tools/gameplay/decoded/equipment_sets.json    (75 set definitions, tier gain maps)
  tools/gameplay/decoded/equipment_affixes.json (gain_type raw -> id 1..55)
  tools/gameplay/decoded/item_tables.json       (230 formal equipment suit assignments)

Output:
  src/main/resources/data/g2xmc/gameplay/set_rules.json

Only decoded evidence is emitted: the 2/3/4-piece thresholds from suit_LV_map, the
original cumulative gain map of each tier, the raw->id gain type mapping, and the
formal item -> set membership counted by distinct global id. No 5/6-piece tier is
invented, and cumulative tiers are stored as snapshots, never summed. Use --check
to verify the committed resource without writing anything.
"""

import argparse
import json
import math
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
DEFAULT_SETS = REPO / "tools/gameplay/decoded/equipment_sets.json"
DEFAULT_AFFIXES = REPO / "tools/gameplay/decoded/equipment_affixes.json"
DEFAULT_ITEMS = REPO / "tools/gameplay/decoded/item_tables.json"
DEFAULT_OUT = REPO / "src/main/resources/data/g2xmc/gameplay/set_rules.json"

EXPECTED_SETS = 75
EXPECTED_ITEMS = 230
MIN_GAIN_ID = 1
MAX_GAIN_ID = 55
MIN_SET_ID = 1
MAX_SET_ID = 75
MIN_PIECES = 2
MAX_PIECES = 6
MIN_LEVEL = 1
MAX_LEVEL = 6


def _load_object(path, label):
    try:
        with Path(path).open(encoding="utf-8") as fh:
            data = json.load(fh)
    except FileNotFoundError:
        raise ValueError(f"{label} not found: {path}") from None
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"cannot read {label} {path}: {exc}") from exc
    if not isinstance(data, dict):
        raise ValueError(f"{label} must be a JSON object")
    return data


def _row_id(row):
    key = row.get("id")
    if not isinstance(key, str) or not key.isascii() or not key.isdecimal():
        raise ValueError(f"invalid table row id {key!r}")
    return int(key)


def _integer(value, label, minimum=None, maximum=None):
    if isinstance(value, bool) or not isinstance(value, int):
        raise ValueError(f"{label} must be an integer, got {value!r}")
    if minimum is not None and value < minimum:
        raise ValueError(f"{label} must be >= {minimum}, got {value!r}")
    if maximum is not None and value > maximum:
        raise ValueError(f"{label} must be <= {maximum}, got {value!r}")
    return value


def _number(value, label):
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise ValueError(f"{label} must be a finite number, got {value!r}")
    value = float(value)
    if not math.isfinite(value):
        raise ValueError(f"{label} must be finite, got {value!r}")
    return value


def _prop(row, prefix, label):
    matches = [(key, value) for key, value in row.items() if key.startswith(prefix)]
    if len(matches) != 1:
        raise ValueError(f"{label} must have exactly one {prefix}* property, got {len(matches)}")
    value = matches[0][1]
    if not isinstance(value, dict):
        raise ValueError(f"{label} {prefix}* property must be an object")
    return value


def _map_entries(prop, label):
    if prop.get("t") != "Map":
        raise ValueError(f"{label} must be a Map property")
    entries = prop.get("entries")
    if not isinstance(entries, list):
        raise ValueError(f"{label} must have a list of entries")
    for entry in entries:
        if (not isinstance(entry, list) or len(entry) != 2
                or not isinstance(entry[0], dict) or not isinstance(entry[1], dict)):
            raise ValueError(f"{label} has a malformed entry {entry!r}")
        yield entry


def _gain_types(affixes):
    table = affixes.get("table_gain_type_data")
    if not isinstance(table, dict):
        raise ValueError("equipment_affixes.json is missing table_gain_type_data")
    if table.get("row_count") != MAX_GAIN_ID:
        raise ValueError(
            f"table_gain_type_data row_count {table.get('row_count')!r} != {MAX_GAIN_ID}")
    rows = table.get("rows")
    if not isinstance(rows, list) or len(rows) != MAX_GAIN_ID:
        raise ValueError(f"table_gain_type_data must have {MAX_GAIN_ID} rows")

    mapping = {}
    ids = set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("gain type row must be an object")
        fields = [
            value for value in row.values()
            if isinstance(value, dict) and value.get("enum_type") == "EQ_gain_type_ENUM"
        ]
        if len(fields) != 1:
            raise ValueError(
                f"gain type row {row.get('id')} must have exactly one EQ_gain_type_ENUM field")
        field = fields[0]
        raw = field.get("raw")
        if not isinstance(raw, str) or not raw:
            raise ValueError(f"gain type row {row.get('id')} has no raw name")
        gain_id = _integer(
            field.get("value"), f"gain type {raw} id", MIN_GAIN_ID, MAX_GAIN_ID)
        row_id = _integer(
            _row_id(row), f"gain type row id for {raw}", MIN_GAIN_ID, MAX_GAIN_ID)
        if row_id != gain_id:
            raise ValueError(
                f"gain type row id {row_id} != enum value {gain_id} for {raw}")
        if raw in mapping:
            raise ValueError(f"duplicate gain type raw {raw}")
        if gain_id in ids:
            raise ValueError(f"duplicate gain type id {gain_id}")
        mapping[raw] = gain_id
        ids.add(gain_id)
    if ids != set(range(MIN_GAIN_ID, MAX_GAIN_ID + 1)):
        raise ValueError("gain type ids must cover 1..55 exactly once")
    return mapping


def _set_tiers(row, gain_types, set_id):
    name = _prop(row, "suit_name_", f"set {set_id}").get("v")
    if not isinstance(name, str) or not name.strip():
        raise ValueError(f"set {set_id} has no name")

    piece_prop = _prop(row, "suit_LV_map_", f"set {set_id}")
    piece_to_level = {}
    for key_cell, value_cell in _map_entries(piece_prop, f"set {set_id} suit_LV_map"):
        pieces = _integer(
            key_cell.get("v"), f"set {set_id} piece threshold", MIN_PIECES, MAX_PIECES)
        level = _integer(
            value_cell.get("v"), f"set {set_id} tier level", MIN_LEVEL, MAX_LEVEL)
        if pieces in piece_to_level:
            raise ValueError(f"set {set_id} repeats piece threshold {pieces}")
        piece_to_level[pieces] = level
    if not piece_to_level:
        raise ValueError(f"set {set_id} has no piece threshold")
    if len(set(piece_to_level.values())) != len(piece_to_level):
        raise ValueError(f"set {set_id} maps several thresholds to one tier level")

    gain_maps = {}
    for level in range(MIN_LEVEL, MAX_LEVEL + 1):
        prop = _prop(row, f"suit_gain_map_LV_{level}_", f"set {set_id}")
        gains = {}
        for key_cell, value_cell in _map_entries(prop, f"set {set_id} LV{level}"):
            if key_cell.get("t") != "Byte":
                raise ValueError(f"set {set_id} LV{level} key must be Byte")
            raw = key_cell.get("raw")
            if raw not in gain_types:
                raise ValueError(
                    f"set {set_id} LV{level} uses unmapped gain type {raw!r}")
            gain_id = gain_types[raw]
            value = _number(value_cell.get("v"), f"set {set_id} LV{level} value")
            if gain_id in gains:
                raise ValueError(f"set {set_id} LV{level} repeats gain type {gain_id}")
            gains[gain_id] = value
        gain_maps[level] = gains

    used_levels = set(piece_to_level.values())
    for level, gains in gain_maps.items():
        if gains and level not in used_levels:
            raise ValueError(f"set {set_id} has gains on unused tier LV{level}")

    tiers = []
    for pieces in sorted(piece_to_level):
        level = piece_to_level[pieces]
        gains = gain_maps[level]
        if not gains:
            raise ValueError(f"set {set_id} tier {pieces} refers to empty LV{level}")
        tiers.append({
            "pieces": pieces,
            "level": level,
            "gains": [
                {"id": gain_id, "value": gains[gain_id]} for gain_id in sorted(gains)
            ],
        })

    for lower, higher in zip(tiers, tiers[1:]):
        lower_gains = {item["id"]: item["value"] for item in lower["gains"]}
        higher_gains = {item["id"]: item["value"] for item in higher["gains"]}
        for gain_id, value in lower_gains.items():
            if gain_id not in higher_gains or higher_gains[gain_id] != value:
                raise ValueError(
                    f"set {set_id} tier {higher['pieces']} is not a cumulative snapshot "
                    f"of tier {lower['pieces']} at gain type {gain_id}")
    return name, tiers


def _formal_members(items):
    rows = items.get("equipment")
    if not isinstance(rows, list) or not rows:
        raise ValueError("item_tables.json equipment must be a non-empty list")

    members = {}
    duplicates = []
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("item_tables equipment row must be an object")
        global_id = _integer(row.get("global_id"), "equipment global_id", 1)
        suit_id = _integer(
            row.get("suit_id"), f"equipment {global_id} suit_id", -1, MAX_SET_ID)
        if suit_id == -1:
            continue
        if suit_id < MIN_SET_ID:
            raise ValueError(f"equipment {global_id} has invalid suit_id {suit_id}")

        previous = members.get(global_id)
        if previous is not None:
            if previous != suit_id:
                raise ValueError(
                    f"equipment {global_id} is assigned to both set {previous} and set {suit_id}")
            duplicates.append(global_id)
            continue
        members[global_id] = suit_id
    return members, duplicates


def _tier_distribution(sets):
    distribution = {}
    for item in sets:
        pieces = item["tiers"][-1]["pieces"]
        distribution[str(pieces)] = distribution.get(str(pieces), 0) + 1
    return dict(sorted(distribution.items(), key=lambda pair: int(pair[0])))


def build(sets_path=DEFAULT_SETS, affixes_path=DEFAULT_AFFIXES, items_path=DEFAULT_ITEMS):
    sets_doc = _load_object(sets_path, "equipment sets")
    affixes_doc = _load_object(affixes_path, "equipment affixes")
    items_doc = _load_object(items_path, "item tables")

    gain_types = _gain_types(affixes_doc)

    table = sets_doc.get("table_EQ_suit_info")
    if not isinstance(table, dict):
        raise ValueError("equipment_sets.json is missing table_EQ_suit_info")
    if table.get("row_count") != EXPECTED_SETS:
        raise ValueError(
            f"table_EQ_suit_info row_count {table.get('row_count')!r} != {EXPECTED_SETS}")
    rows = table.get("rows")
    if not isinstance(rows, list) or len(rows) != EXPECTED_SETS:
        raise ValueError(f"table_EQ_suit_info must have {EXPECTED_SETS} rows")

    sets = []
    seen = set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("suit row must be an object")
        set_id = _integer(
            _prop(row, "suit_index_", "suit row").get("v"),
            "suit_index", MIN_SET_ID, MAX_SET_ID)
        row_id = _integer(_row_id(row), "suit row id", MIN_SET_ID, MAX_SET_ID)
        if row_id != set_id:
            raise ValueError(f"suit row id {row_id} != suit_index {set_id}")
        if set_id in seen:
            raise ValueError(f"duplicate suit id {set_id}")
        seen.add(set_id)
        name, tiers = _set_tiers(row, gain_types, set_id)
        sets.append({"id": set_id, "name": name, "tiers": tiers})
    if seen != set(range(MIN_SET_ID, MAX_SET_ID + 1)):
        raise ValueError("suit ids must cover 1..75 exactly once")
    sets.sort(key=lambda item: item["id"])

    members, duplicates = _formal_members(items_doc)
    if len(members) != EXPECTED_ITEMS:
        raise ValueError(
            f"formal suit membership must have {EXPECTED_ITEMS} distinct items, "
            f"got {len(members)}")

    by_set = {item["id"]: [] for item in sets}
    for global_id, suit_id in members.items():
        if suit_id not in by_set:
            raise ValueError(f"equipment {global_id} refers to unknown set {suit_id}")
        by_set[suit_id].append(global_id)

    payload = []
    for rule in sets:
        member_ids = sorted(by_set[rule["id"]])
        max_pieces = rule["tiers"][-1]["pieces"]
        if len(member_ids) != max_pieces:
            raise ValueError(
                f"set {rule['id']} has {len(member_ids)} formal items but its highest tier "
                f"activates at {max_pieces} pieces")
        payload.append({
            "id": rule["id"],
            "name": rule["name"],
            "items": member_ids,
            "tiers": rule["tiers"],
        })

    return {
        "schema": 1,
        "source": {
            "generator": "tools/gameplay/gen_set_rules.py",
            "sets": "tools/gameplay/decoded/equipment_sets.json#table_EQ_suit_info",
            "gain_types": "tools/gameplay/decoded/equipment_affixes.json#table_gain_type_data",
            "items": "tools/gameplay/decoded/item_tables.json#equipment",
        },
        "note": (
            "Decoded 75-set 2/3/4-piece tiers only. Each tier stores the original cumulative "
            "gain map once; tiers are never summed, and the empty LV4-LV6 maps produce no "
            "5/6-piece tier. gain_types maps decoded raw names to ids 1..55. items are the "
            "230 formal build-table assignments counted by distinct global id; the runtime "
            "item_suit_type_162 remains -1 and is not used here."
        ),
        "gain_types": [
            {"raw": raw, "id": gain_id}
            for raw, gain_id in sorted(gain_types.items(), key=lambda pair: pair[1])
        ],
        "sets": payload,
        "counts": {
            "sets": len(payload),
            "items": len(members),
            "assigned_rows": len(members) + len(duplicates),
            "duplicate_global_ids": sorted(set(duplicates)),
            "tier_distribution": _tier_distribution(payload),
        },
    }


def render(rules):
    return json.dumps(rules, ensure_ascii=False, indent=1) + "\n"


def write_rules(rules, out_path=DEFAULT_OUT):
    out_path = Path(out_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with out_path.open("w", encoding="utf-8", newline="\n") as fh:
        fh.write(render(rules))


def check_rules(rules, out_path=DEFAULT_OUT):
    out_path = Path(out_path)
    if not out_path.is_file():
        raise ValueError(f"set rules not found: {out_path}")
    try:
        current = json.loads(out_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"cannot read set rules {out_path}: {exc}") from exc
    if current != rules:
        raise ValueError(f"set rules are out of date: {out_path}")
    return rules


def main(argv=None):
    parser = argparse.ArgumentParser(
        description=__doc__,
        formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--sets", default=str(DEFAULT_SETS))
    parser.add_argument("--affixes", default=str(DEFAULT_AFFIXES))
    parser.add_argument("--items", default=str(DEFAULT_ITEMS))
    parser.add_argument("--out", default=str(DEFAULT_OUT))
    parser.add_argument("--check", action="store_true",
                        help="verify the committed output without writing files")
    args = parser.parse_args(argv)
    try:
        rules = build(args.sets, args.affixes, args.items)
        if args.check:
            check_rules(rules, args.out)
            print(f"checked set rules at {args.out}", file=sys.stderr)
        else:
            write_rules(rules, args.out)
            print(f"wrote {len(rules['sets'])} set rules to {args.out}", file=sys.stderr)
    except (ValueError, OSError) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
