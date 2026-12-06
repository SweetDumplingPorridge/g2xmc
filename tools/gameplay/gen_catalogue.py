"""Generate src/main/resources/data/g2xmc/gameplay/catalogue.json.

Inputs (all already in the repo):
  tools/gameplay/decoded/equipment_decoded.json  1516 rows, 666 equipment
  tools/gameplay/decoded/equipment_sets.json     75 suits + staged bonuses
  tools/gameplay/decoded/equipment_stats.json    per-slot stat assignment

What is decoded vs generated, stated once here so the JSON never has to guess:
  decoded   name, slot, quality, suit membership (via the suit table)
  generated description, sell price, dismantle price, stat grants

The original leaves item_text_13 null, every item_price_* at 0 and
item_suit_type_162 at -1 on all 1516 rows. Its real price lives in
table_price_info keyed by quality (100/60 up to 600/360), so the generator uses
that as the distribution mean and draws each item's own value from a normal
distribution inside a window around it.
"""

import argparse
import json
import random
import re
import sys
from pathlib import Path

# tools/gameplay/gen_catalogue.py -> repo root is two levels up.
REPO = Path(__file__).resolve().parents[2]
DECODED = REPO / "tools/gameplay/decoded"
OUT = REPO / "src/main/resources/data/g2xmc/gameplay/catalogue.json"

HASH = re.compile(r"_\d+_[0-9A-F]{31,32}$")

# table_price_info, as recorded in EQUIPMENT-REPORT.md section 5:
# quality enum 0..5 (LV_1..LV_6) -> (sell credits, dismantle material).
TIER_PRICE = {
    0: (100, 60),
    1: (130, 90),
    2: (175, 135),
    3: (245, 180),
    4: (355, 270),
    5: (600, 360),
}

# item_class_main_5 display name -> the mod's slot id.
SLOT_MAP = {
    "glove": "glove",
    "cloth": "cloth",
    "WEP": "weapon",
    "knife": "knife",
    "jacket": "jacket",
    "DEF": "def",
    "shield": "shield",
    "Armor": "armor",
    "backpack": "backpack",
    "color": "color",
    "sock": "sock",
    "MAGE": "mage",
}

# Only armour pieces can actually be worn in this slice; everything else is
# catalogue-only for now (see the "not done" report in PROGRESS.md).
WEARABLE = {"jacket", "def", "armor"}


def base_name(raw):
    parts = raw.rsplit("_", 2)
    if len(parts) == 3 and parts[1].isdigit() and re.fullmatch(r"[0-9A-F]{31,32}", parts[2]):
        return parts[0]
    return raw


def prop(props, key):
    """Find a property by base name and return its unwrapped value."""
    for name, value in props.items():
        if base_name(name) == key:
            if isinstance(value, dict):
                return value.get("v")
            return value
    return None


def load_rows():
    with open(DECODED / "equipment_decoded.json", encoding="utf-8") as fh:
        doc = json.load(fh)
    return doc["rows"]


def load_suits():
    with open(DECODED / "equipment_sets.json", encoding="utf-8") as fh:
        doc = json.load(fh)
    return doc["table_EQ_suit_info"]["rows"], doc["table_EQ_suit_info_show"]["rows"]


def suit_records(info_rows, show_rows):
    """Merge the two suit tables.

    info rows carry the staged numeric maps and the name;
    show rows carry the resolved, human-readable tier text
    (suit_gain_info_1..3) that the tooltip shows.
    """
    by_index = {}
    for row in info_rows:
        idx = prop(row, "suit_index")
        if idx is None:
            continue
        by_index[idx] = {"name": prop(row, "suit_name"),
                         "flavour": prop(row, "suit_chat"),
                         "tiers": []}

    for row in show_rows:
        idx = prop(row, "suit_index")
        if idx is None or idx not in by_index:
            continue
        for n in (1, 2, 3):
            for name, value in row.items():
                if base_name(name).startswith(f"suit_gain_info_{n}"):
                    text = value.get("v") if isinstance(value, dict) else value
                    if text:
                        # A tier's bonus activates at 2/3/4 pieces: the original
                        # maps LV_2..LV_4 to tier 1..3 (suit_LV_map_22).
                        by_index[idx]["tiers"].append(
                            {"pieces": n + 1, "text": text})

    return by_index


def normal_in_window(rng, low, high):
    if low >= high:
        return low
    mean = (low + high) / 2.0
    sigma = max(1e-9, (high - low) / 8.0)
    value = rng.gauss(mean, sigma)
    return int(max(low, min(high, round(value))))


def slot_of(resolved):
    """Map the original slot enum to the mod's slot id.

    The decoded row has both `slot` ("Class_1_Equip_1_glove", the readable class
    path) and `slot_raw` ("NewEnumerator0"). The readable one is what carries the
    name, so parse its trailing segment.
    """
    slot = resolved.get("slot") or ""
    tail = slot.rsplit("_", 1)[-1] if slot else ""
    # Class_1_Equip_1_glove -> glove; the report's table uses WEP/DEF/Armor/MAGE
    # as shorthand, but the class path spells them out.
    return SLOT_MAP.get(tail) or SLOT_MAP.get(tail.lower())


def build(seed, spread_percent):
    rng = random.Random(seed)
    rows = load_rows()
    info_rows, show_rows = load_suits()
    suits_by_index = suit_records(info_rows, show_rows)

    items = []
    unmapped = set()
    for row in rows:
        resolved = row.get("resolved") or {}
        if not resolved.get("is_equipment"):
            continue

        props = row.get("properties") or {}
        name = resolved.get("item_name") or prop(props, "item_name_11")
        slot = slot_of(resolved)
        if slot is None and resolved.get("is_equipment"):
            unmapped.add(resolved.get("slot") or "<none>")
        if not name or slot is None:
            continue

        quality_enum = resolved.get("quality_value", 0) or 0
        sell_base, dismantle_base = TIER_PRICE.get(quality_enum, TIER_PRICE[0])
        sell_spread = max(1, round(sell_base * spread_percent / 100.0))
        dis_spread = max(1, round(dismantle_base * spread_percent / 100.0))
        sell_range = (max(0, sell_base - sell_spread), sell_base + sell_spread)
        dis_range = (max(0, dismantle_base - dis_spread), dismantle_base + dis_spread)

        suit_index = resolved.get("suit_type")
        suit_id = None
        if isinstance(suit_index, int) and suit_index >= 0 and suit_index in suits_by_index:
            suit_id = f"suit_{suit_index:03d}"

        items.append({
            "id": f"eq_{int(row['id']):04d}",
            "source_row": int(row["id"]),
            "name": name,
            "description": "",          # original is null on every row
            "slot": slot,
            "quality": quality_enum + 1,  # enum is 0-based, display names are LV_1..LV_6
            "suit": suit_id,
            "stats": {},                 # filled by the stat pass once P4 lands
            "price": {
                "sell": normal_in_window(rng, *sell_range),
                "dismantle": normal_in_window(rng, *dis_range),
                "sell_range": {"low": sell_range[0], "high": sell_range[1]},
                "dismantle_range": {"low": dis_range[0], "high": dis_range[1]},
            },
            "provenance": "authored",
        })

    suits = []
    for idx, data in sorted(suits_by_index.items()):
        suits.append({
            "id": f"suit_{idx:03d}",
            "name": data.get("name") or f"suit {idx}",
            "flavour": data.get("flavour") or "",
            "tiers": data.get("tiers") or [],
        })

    return {
        "schema": 1,
        "unmapped_slots": sorted(unmapped),
        "source": {
            "decoded": "name/slot/quality from table_EQ_info; suits from table_EQ_suit_info",
            "authored": ("description (original item_text_13 is null on all 1516 rows), "
                         "sell/dismantle (original item_price_* are 0 on all rows; the tier "
                         "mean comes from table_price_info) — drawn from a normal "
                         f"distribution around the tier value, ±{spread_percent}% window, seed {seed}"),
            "note": "Regenerate with tools/gameplay/gen_catalogue.py; do not hand-edit.",
        },
        "pricing": {
            "spread_percent": spread_percent,
            "seed": seed,
            "tier_price": {str(k + 1): {"sell": v[0], "dismantle": v[1]}
                           for k, v in TIER_PRICE.items()},
        },
        "items": items,
        "suits": suits,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--seed", type=int, default=20261206)
    parser.add_argument("--spread", type=float, default=20.0)
    parser.add_argument("--out", default=str(OUT))
    args = parser.parse_args()

    data = build(args.seed, args.spread)
    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=1)

    print(f"items: {len(data['items'])}  suits: {len(data['suits'])}", file=sys.stderr)
    if data["unmapped_slots"]:
        print(f"UNMAPPED SLOTS: {data['unmapped_slots']}", file=sys.stderr)
    t1 = sum(1 for i in data["items"] if i["quality"] == 1)
    print(f"quality 1 count: {t1} (report expects 186 for LV_1)", file=sys.stderr)


if __name__ == "__main__":
    main()
