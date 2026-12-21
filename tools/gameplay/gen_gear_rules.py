#!/usr/bin/env python3
"""Generate gear_rules.json from committed decoded equipment evidence."""
import argparse, json, math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DEC = ROOT / "tools/gameplay/decoded"
DEF = {"pools": DEC / "equipment_pools.json", "affixes": DEC / "equipment_affixes.json",
       "items": DEC / "item_tables.json", "enums": DEC / "equipment_enums.json"}
OUT = ROOT / "src/main/resources/data/g2xmc/gameplay/gear_rules.json"
KINDS = {0: "mod_use_all", 1: "mod_use_ATK_class", 2: "mod_use_DEF_class", 3: "mod_use_Spec_class"}
BUDGET_KEYS = {"NewEnumerator0": "0", "NewEnumerator3": "3", "NewEnumerator4": "4",
               "NewEnumerator5": "5", "NewEnumerator6": "6", "NewEnumerator7": "7"}

def load(path): return json.loads(Path(path).read_text(encoding="utf-8"))

def num(value, where):
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value):
        raise ValueError(f"{where}: expected finite number, got {value!r}")
    return value

def get(row, prefix):
    found = [v for k, v in row.items() if k.startswith(prefix) and k[len(prefix):].split("_", 1)[0].isdigit() and isinstance(v, dict)]
    if len(found) != 1: raise ValueError(f"expected one {prefix} field, got {len(found)}")
    return found[0]

def build_channels(aff, items):
    table, rows = aff["table_gain_type_data"], aff["table_gain_type_data"]["rows"]
    if table.get("row_count") != 55 or len(rows) != 55: raise ValueError("channels != 55")
    known = {r["key"]: r for r in items["gain_types"]}
    if len(known) != 55: raise ValueError("item_tables gain_types != 55")
    by_id, raw_id = {}, {}
    for row in rows:
        cid = int(row["id"]); gt = get(row, "gain_type_"); raw = gt.get("raw")
        if gt.get("enum_type") != "EQ_gain_type_ENUM" or raw in raw_id or cid in by_id:
            raise ValueError(f"invalid channel row {cid}: {raw!r}")
        raw_id[raw] = cid
        names = [v.get("v") for v in row.values() if isinstance(v, dict) and v.get("t") == "Str"]
        flags = [v.get("v") for v in row.values() if isinstance(v, dict) and v.get("t") == "Bool"]
        if (len(names) != 1 or not isinstance(names[0], str) or not names[0].strip()
                or len(flags) != 1 or not isinstance(flags[0], bool)):
            raise ValueError(f"channel {cid} has invalid name/positive flag")
        src = known.get(raw)
        if src is None or src.get("zh") != names[0] or src.get("plus") != flags[0]:
            raise ValueError(f"channel {cid} disagrees with item_tables gain_types")
        by_id[cid] = {"id": cid, "name": names[0], "positive": flags[0]}
    if set(by_id) != set(range(1, 56)): raise ValueError("channel ids != 1..55")
    table, rows = aff["table_gain_type_random"], aff["table_gain_type_random"]["rows"]
    if table.get("row_count") != 220 or len(rows) != 220: raise ValueError("random rows != 220")
    ranges = {}
    for row in rows:
        gt, size = get(row, "random_gain_type_"), get(row, "random_gain_size_")
        cid = raw_id.get(gt.get("raw"))
        if gt.get("enum_type") != "EQ_gain_type_ENUM" or cid is None or size.get("enum_type") != "EQ_gain_type_random_ENUM":
            raise ValueError(f"invalid random row {row.get('id')} enum")
        tier = size.get("value")
        if isinstance(tier, bool) or not isinstance(tier, int): raise ValueError(f"invalid tier in random row {row.get('id')}")
        lo = num(get(row, "random_value_min_").get("v"), f"random row {row.get('id')} min")
        hi = num(get(row, "random_value_max_").get("v"), f"random row {row.get('id')} max")
        # The decoded entries for reductions increase in magnitude, e.g. -1% to -4%.
        lo, hi = sorted((lo, hi))
        tiers = ranges.setdefault(cid, {})
        if tier in tiers: raise ValueError(f"duplicate tier {tier} for channel {cid}")
        tiers[tier] = [lo, hi]
    for cid, channel in by_id.items():
        tiers = ranges.get(cid, {})
        if set(tiers) != {0, 1, 2, 3}: raise ValueError(f"channel {cid} lacks four tiers")
        channel["ranges"] = [tiers[tier] for tier in range(4)]
    return [by_id[cid] for cid in sorted(by_id)], raw_id

def build_parts(aff, items, enums, raw_id):
    state = {e["raw"]: e["display_name"] for e in enums["enums"]["EQ_gain_state_ENUM"]["entries"]
             if e.get("raw") and e.get("display_name") not in (None, "0_none")}
    table = aff["table_UG_mod"]; rows = table["rows"]
    expected = {r["global_id"]: r["name"].strip() for r in items["upgrade_mods"]}
    if table.get("row_count") != 76 or len(rows) != 76 or len(expected) != 76: raise ValueError("parts != 76")
    if set(expected) != set(range(1440, 1516)): raise ValueError("upgrade_mods ids != 1440..1515")
    out = []
    for row in rows:
        pid = get(row, "item_ID_state_").get("v")
        name = (get(row, "item_name_").get("v") or "").strip()
        if expected.get(pid) != name: raise ValueError(f"part {pid} name disagrees with item_tables")
        cls = get(row, "EQ_UG_mod_enable_use_equip_class_"); kind = cls.get("value")
        if cls.get("enum_type") != "EQ_UG_mod_use_equip_class" or kind not in KINDS or cls.get("display_name") != KINDS[kind]:
            raise ValueError(f"part {pid} has invalid kind")
        stats = {}
        for key, value in get(row, "EQ_UG_mod_gain_state_").get("entries", []):
            stat = state.get(key.get("raw"))
            if stat is None or stat in stats: raise ValueError(f"part {pid} has invalid/duplicate stat {stat!r}")
            stats[stat] = num(value.get("v"), f"part {pid} stat {stat}")
        gains = {}
        for key, value in get(row, "EQ_UG_mod_gain_type_").get("entries", []):
            cid = raw_id.get(key.get("raw"))
            if cid is None or str(cid) in gains: raise ValueError(f"part {pid} has invalid/duplicate gain {cid!r}")
            gains[str(cid)] = num(value.get("v"), f"part {pid} gain {cid}")
        bag = num(get(row, "EQ_UG_mod_gain_bag_").get("v"), f"part {pid} bag")
        if bag:
            gains["49"] = gains.get("49", 0) + bag
        out.append({"id": pid, "kind": kind,
                    "stats": {k: stats[k] for k in sorted(stats)},
                    "gains": {k: gains[k] for k in sorted(gains, key=int)}})
    out.sort(key=lambda part: part["id"])
    if [part["id"] for part in out] != list(range(1440, 1516)): raise ValueError("part ids != 1440..1515")
    return out

def build_budgets(items):
    out = {}
    for row in items["random_step"]:
        key = BUDGET_KEYS.get(row.get("rarity_enum"))
        if key is None or key in out: raise ValueError(f"bad random_step {row.get('rarity_enum')!r}")
        values = [row.get(name) for name in ("gain_value_min", "gain_value_max", "upgrade_max")]
        if any(isinstance(v, bool) or not isinstance(v, int) for v in values): raise ValueError(f"bad values for {key}")
        out[key] = values
    if set(out) != set(BUDGET_KEYS.values()): raise ValueError("random_step missing budgets")
    return {key: out[key] for key in sorted(out, key=int)}

def copy_pools(pools, channel_ids):
    if not isinstance(pools, dict) or set(pools) != {str(i) for i in range(1, 667)}: raise ValueError("pools != 1..666")
    fields = {"stat", "positive_stats", "negative_stats", "required", "positive", "negative", "fixed"}
    for pid, pool in pools.items():
        if not isinstance(pool, dict) or set(pool) != fields: raise ValueError(f"pool {pid} fields")
        if not isinstance(pool["stat"], str) or not isinstance(pool["positive_stats"], list) or not isinstance(pool["negative_stats"], list):
            raise ValueError(f"pool {pid} stat lists")
        for name in ("required", "positive", "negative", "fixed"):
            refs = pool[name]
            if not isinstance(refs, dict) or any(not isinstance(k, str) or int(k) not in channel_ids for k in refs):
                raise ValueError(f"pool {pid}.{name} channels")
            for channel, value in refs.items(): num(value, f"pool {pid}.{name}.{channel}")
    return pools

def build(pools_path=DEF["pools"], affix_path=DEF["affixes"], items_path=DEF["items"], enums_path=DEF["enums"]):
    pools, affixes, items, enums = load(pools_path), load(affix_path), load(items_path), load(enums_path)
    channels, raw_id = build_channels(affixes, items)
    return {"channels": channels, "parts": build_parts(affixes, items, enums, raw_id),
            "pools": copy_pools(pools, set(raw_id.values())), "budgets": build_budgets(items),
            "statClasses": {BUDGET_KEYS[r["rarity_enum"]]: [r["gain_class_min"], r["gain_class_max"]]
                            for r in items["random_step"]}}

def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="verify committed output without writing")
    for name, path in DEF.items(): parser.add_argument(f"--{name}", default=str(path))
    parser.add_argument("--out", default=str(OUT))
    args = parser.parse_args(argv)
    try:
        rules = build(args.pools, args.affixes, args.items, args.enums)
        text = json.dumps(rules, ensure_ascii=False, indent=1) + "\n"
        out = Path(args.out)
        if args.check:
            if not out.exists(): raise ValueError(f"missing {out}")
            if out.read_text(encoding="utf-8") != text: raise ValueError(f"stale {out}")
            print(f"gear_rules ok: {len(rules['parts'])} parts, {len(rules['pools'])} pools")
            return
        out.parent.mkdir(parents=True, exist_ok=True)
        with out.open("w", encoding="utf-8", newline="\n") as handle: handle.write(text)
        print(f"wrote {out}")
    except (OSError, ValueError, KeyError, TypeError) as exc:
        parser.exit(1, f"gen_gear_rules: {exc}\n")

if __name__ == "__main__":
    raise SystemExit(main())
