#!/usr/bin/env python3
"""Generate the read-only loot policy from committed decoded evidence.

Inputs:
  tools/gameplay/decoded/enemy_loot_decoded.json
  tools/gameplay/decoded/equipment_quality.json
  tools/gameplay/decoded/item_tables.json
  tools/gameplay/decoded/equipment_affixes.json

Output:
  src/main/resources/data/g2xmc/gameplay/loot_policy.json

Enemy cohort ranges, quality weights, catalog counts and all-zero level_need
are decoded evidence. Chest defaults and player-level gates are explicit
configurable MC adaptations because the decoded sources do not provide those
rules. No pity or guaranteed equipment drop is generated. Use --check to verify
the committed resource without writing anything.
"""

import argparse
import json
import math
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
DEFAULT_ENEMY = REPO / "tools/gameplay/decoded/enemy_loot_decoded.json"
DEFAULT_QUALITY = REPO / "tools/gameplay/decoded/equipment_quality.json"
DEFAULT_TABLES = REPO / "tools/gameplay/decoded/item_tables.json"
DEFAULT_AFFIXES = REPO / "tools/gameplay/decoded/equipment_affixes.json"
DEFAULT_OUT = REPO / "src/main/resources/data/g2xmc/gameplay/loot_policy.json"

QUALITY_IDS = ("bad", "normal", "good", "very_good", "epic", "forget")
COHORT_MAP = (("small", "small"), ("normal", "elite"), ("big", "boss"))
D171_EXCLUDED_ITEM_INDEX_STATES = (40, 168, 197, 216, 225, 256, 266, 625)
MC_CHEST_DEFAULT = {
    "origin": "mc_adaptation_default",
    "evidence": "No chest loot chance/count table exists in committed decoded loot sources.",
    "drop_rate": 0.5,
    "item_count_min": 1,
    "item_count_max": 2,
}
MC_LEVEL_GATES = (
    {"quality": "bad", "code": 0, "design_grade": "LV0", "min_player_level": 0},
    {"quality": "normal", "code": 1, "design_grade": "LV3", "min_player_level": 5},
    {"quality": "good", "code": 2, "design_grade": "LV4", "min_player_level": 10},
    {"quality": "very_good", "code": 3, "design_grade": "LV5", "min_player_level": 20},
    {"quality": "epic", "code": 4, "design_grade": "LV6", "min_player_level": 35},
    {"quality": "forget", "code": 5, "design_grade": "LV7", "min_player_level": 50},
)


def _load_json(path, label):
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


def _finite_number(value, label):
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise ValueError(f"{label} must be a finite number, got {value!r}")
    value = float(value)
    if not math.isfinite(value):
        raise ValueError(f"{label} must be finite, got {value!r}")
    return value


def _integer(value, label, minimum=None):
    if isinstance(value, bool) or not isinstance(value, int):
        raise ValueError(f"{label} must be an integer, got {value!r}")
    if minimum is not None and value < minimum:
        raise ValueError(f"{label} must be >= {minimum}, got {value!r}")
    return value


def _quality_weights(decoded):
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
        weight = _finite_number(weight_entry.get("v"), f"quality row {row.get('id')} weight")
        if weight <= 0.0:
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
    return weights


def _equipment_quality(decoded):
    rows = decoded.get("rows")
    if not isinstance(rows, list) or not rows:
        raise ValueError("equipment_quality rows must be a non-empty list")
    declared = decoded.get("count")
    if isinstance(declared, bool) or not isinstance(declared, int) or declared != len(rows):
        raise ValueError(f"equipment_quality count {declared!r} != {len(rows)} rows")
    counts = {code: 0 for code in range(len(QUALITY_IDS))}
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("equipment_quality row must be an object")
        code = row.get("quality_value")
        if isinstance(code, bool) or not isinstance(code, int):
            raise ValueError(
                f"equipment_quality row {row.get('id')} has non-integer quality_value {code!r}")
        if not (0 <= code < len(QUALITY_IDS)):
            raise ValueError(
                f"equipment_quality row {row.get('id')} has out-of-range quality_value {code!r}")
        counts[code] += 1
    return len(rows), [
        {"quality": QUALITY_IDS[code], "code": code, "count": counts[code]}
        for code in range(len(QUALITY_IDS))
    ]


def _level_needs(decoded):
    rows = decoded.get("equipment")
    if not isinstance(rows, list) or not rows:
        raise ValueError("item_tables equipment rows must be a non-empty list")
    values = []
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError("item_tables equipment row must be an object")
        level = _integer(row.get("level_need"), f"equipment row {row.get('global_id')} level_need", 0)
        values.append(level)
    return len(rows), sorted(set(values))


def _cohort_summary(rows, source_tier):
    if not rows:
        return {
            "origin": "decoded_evidence",
            "source_tier": source_tier,
            "rows": 0,
            "loot_drop_rate_min": None,
            "loot_drop_rate_max": None,
            "item_count_min": None,
            "item_count_max": None,
        }
    rates = [row[0] for row in rows]
    lows = [row[1] for row in rows]
    highs = [row[2] for row in rows]
    return {
        "origin": "decoded_evidence",
        "source_tier": source_tier,
        "rows": len(rows),
        "loot_drop_rate_min": min(rates),
        "loot_drop_rate_max": max(rates),
        "item_count_min": min(lows),
        "item_count_max": max(highs),
    }


def _enemy_groups(decoded):
    rows = decoded.get("rows")
    if not isinstance(rows, list) or not rows:
        raise ValueError("enemy loot rows must be a non-empty list")
    declared = decoded.get("rows_decoded")
    if isinstance(declared, bool) or not isinstance(declared, int) or declared != len(rows):
        raise ValueError(f"enemy rows_decoded {declared!r} != {len(rows)} rows")
    groups = {"small": [], "elite": [], "boss": [], "none": []}
    for index, row in enumerate(rows):
        if not isinstance(row, dict):
            raise ValueError("enemy loot row must be an object")
        label = f"enemy row {row.get('id', index + 1)}"
        rate = _finite_number(row.get("loot_drop_rate"), f"{label} loot_drop_rate")
        if rate < 0.0 or rate > 1.0:
            raise ValueError(f"{label} loot_drop_rate must be within 0..1, got {rate!r}")
        low = _integer(row.get("loot_item_count_min"), f"{label} loot_item_count_min", 0)
        high = _integer(row.get("loot_item_count_max"), f"{label} loot_item_count_max", 0)
        if high < low:
            raise ValueError(f"{label} loot_item_count_max {high} < min {low}")
        tier = row.get("inferred_tier")
        if not isinstance(tier, str) or tier not in groups:
            raise ValueError(f"{label} has invalid inferred_tier: {tier!r}")
        groups[tier].append((rate, low, high))
    # The decoder infers group labels. Never reconstruct them here using a
    # second classifier. Check the independent aggregate in the source too.
    if "cohorts" in decoded:
        totals = {}
        for tier, group in groups.items():
            if group:
                rates, lows, highs = zip(*group)
                totals[tier] = dict(rows=len(group), drop_rate_min=min(rates),
                                    drop_rate_max=max(rates), count_min=min(lows),
                                    count_max=max(highs))
        if totals != decoded["cohorts"]:
            raise ValueError("enemy cohorts disagree with decoded rows")
    return len(rows), groups


def build(enemy_path=DEFAULT_ENEMY, quality_path=DEFAULT_QUALITY,
          tables_path=DEFAULT_TABLES, affixes_path=DEFAULT_AFFIXES):
    enemy_doc = _load_json(enemy_path, "enemy loot data")
    quality_doc = _load_json(quality_path, "equipment quality data")
    tables_doc = _load_json(tables_path, "item tables data")
    affix_doc = _load_json(affixes_path, "equipment affixes data")

    weights = _quality_weights(affix_doc)
    equipment_total, quality_counts = _equipment_quality(quality_doc)
    level_rows, level_values = _level_needs(tables_doc)
    if level_rows != equipment_total:
        raise ValueError(
            f"item_tables equipment rows {level_rows} != equipment_quality rows {equipment_total}")

    # D144: the display table differs from the registered tiers at 144 and 395.
    # Apply gates to the actual item the player receives, retaining both sources.
    tiers = ["NewEnumerator" + str(i) for i in (0, 3, 4, 5, 6, 7)]
    delivered = [tiers.index(row["rarity_enum"]) for row in tables_doc["equipment"]]
    drop_counts = [dict(quality=quality, code=code, count=delivered.count(code))
                   for code, quality in enumerate(QUALITY_IDS)]
    enemy_rows, groups = _enemy_groups(enemy_doc)
    cohorts = {}
    for out_tier, source_tier in COHORT_MAP:
        if not groups[source_tier]:
            raise ValueError(f"enemy data has no {source_tier} rows for cohort {out_tier}")
        cohorts[out_tier] = _cohort_summary(groups[source_tier], source_tier)
        # Preserve the joint distribution. Never pair the rate from one row
        # with the count from another by independently sampling extrema.
        cohorts[out_tier]["samples"] = [list(row) for row in groups[source_tier]]
    disabled = _cohort_summary(groups["none"], "none")

    return {
        "schema": 1,
        "source": {
            "generator": "tools/gameplay/generate_loot_policy.py",
            "enemy_loot": "tools/gameplay/decoded/enemy_loot_decoded.json",
            "equipment_quality": "tools/gameplay/decoded/equipment_quality.json",
            "item_tables": "tools/gameplay/decoded/item_tables.json",
            "equipment_affixes": "tools/gameplay/decoded/equipment_affixes.json#table_loot_LV_random",
        },
        "note": (
            "Decoded evidence keeps the six quality drop weights, equipment quality catalog counts, "
            "enemy loot chance/count ranges by cohort (source labels small/elite/boss mapped to "
            "small/normal/big), and the all-zero decoded equipment level_need. Chest values and "
            "level gates are configurable MC adaptations, not original evidence. Enemy "
            "loot_drop_rate is not split into an equipment-only probability by the decoded table. "
            "No pity or guaranteed equipment rule is defined; D171 exclusions apply only to the "
            "corresponding food backpack candidate pool."
        ),
        "quality_weights": weights,
        "equipment_quality": {
            "origin": "decoded_evidence",
            "original_source": quality_doc.get("source"),
            "total": equipment_total,
            "counts": quality_counts,
            "registered_counts": drop_counts,
        },
        "enemy": {
            "origin": "decoded_evidence",
            "original_source": enemy_doc.get("source"),
            "rows_decoded": enemy_rows,
            "cohort_mapping": {
                "small": "small",
                "normal": "elite",
                "big": "boss",
                "disabled": "none",
            },
            "cohorts": cohorts,
            "disabled": disabled,
        },
        "chest": dict(MC_CHEST_DEFAULT),
        "level_gates": {
            "evidence": {
                "origin": "decoded_evidence",
                "original_source": tables_doc.get("source"),
                "rows": level_rows,
                "unique_values": level_values,
                "all_zero": level_values == [0],
            },
            "mc_adaptation_default": {
                "origin": "mc_adaptation_default",
                "basis": (
                    "docs/详细设计-属性与装备-v0.1.md:109-118 lists six player-level thresholds "
                    "0/5/10/20/35/50; pairing them in ascending order with quality codes 0..5 is an "
                    "authored configurable MC adaptation because decoded item_tables.level_need is 0 on "
                    "every equipment row."
                ),
                "gates": [
                    {
                        "quality": gate["quality"],
                        "code": gate["code"],
                        "design_grade": gate["design_grade"],
                        "min_player_level": gate["min_player_level"],
                    }
                    for gate in MC_LEVEL_GATES
                ],
            },
        },
        "exclusions": {
            "d171": {
                "item_index_states": list(D171_EXCLUDED_ITEM_INDEX_STATES),
                "applies_to": ["s08_food_backpack_candidates"],
                "does_not_apply_to": [
                    "enemy_loot_pool",
                    "chest_loot_pool",
                    "equipment_quality_weights",
                ],
                "note": (
                    "D171 is the explicit eight-state exclusion for the S08 food backpack candidate pool, "
                    "not a quality rule. Equipment row 15 is the same rarity/quality negative control; never "
                    "apply this list to enemy or chest loot pools."
                ),
            },
        },
        "pity": {
            "enabled": False,
            "source": "D134",
            "note": (
                "No pity counter, threshold, or guaranteed equipment reward is defined. The only "
                "confirmed original guaranteed mechanism is the S08 food talent, outside this loot policy."
            ),
        },
    }


def render(policy):
    return json.dumps(policy, ensure_ascii=False, indent=1) + "\n"


def write_policy(policy, out_path=DEFAULT_OUT):
    out_path = Path(out_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with out_path.open("w", encoding="utf-8", newline="\n") as fh:
        fh.write(render(policy))


def check_policy(policy, out_path=DEFAULT_OUT):
    out_path = Path(out_path)
    if not out_path.is_file():
        raise ValueError(f"loot policy not found: {out_path}")
    try:
        current = json.loads(out_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"cannot read loot policy {out_path}: {exc}") from exc
    if current != policy:
        raise ValueError(f"loot policy is out of date: {out_path}")
    return policy


def main(argv=None):
    parser = argparse.ArgumentParser(
        description=__doc__,
        formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--enemy", default=str(DEFAULT_ENEMY))
    parser.add_argument("--quality", default=str(DEFAULT_QUALITY))
    parser.add_argument("--tables", default=str(DEFAULT_TABLES))
    parser.add_argument("--affixes", default=str(DEFAULT_AFFIXES))
    parser.add_argument("--out", default=str(DEFAULT_OUT))
    parser.add_argument("--check", action="store_true",
                        help="verify the committed output without writing files")
    args = parser.parse_args(argv)
    try:
        policy = build(args.enemy, args.quality, args.tables, args.affixes)
        if args.check:
            check_policy(policy, args.out)
            print(f"checked loot policy at {args.out}", file=sys.stderr)
        else:
            write_policy(policy, args.out)
            print(f"wrote loot policy to {args.out}", file=sys.stderr)
    except (ValueError, OSError) as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
