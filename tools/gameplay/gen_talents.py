"""Regenerates src/main/resources/data/g2xmc/gameplay/talents.json from the
decoded original talent table.

Source of truth: `tools/gameplay/decoded/talents_decoded.json`, which an agent
decoded from `table_spell_data` (123 real rows; rows 124/125 are SDK test probes
and are excluded). Everything written here is copied from that dump — no value is
invented. Where the dump has no data (script-driven effects), the row is marked
`script_driven: true` with no effects instead of a fabricated number.

Run: python tools/gameplay/gen_talents.py
"""
import json
import os

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DECODED = os.path.join(REPO, "tools", "gameplay", "decoded", "talents_decoded.json")
OUT = os.path.join(REPO, "src", "main", "resources", "data", "g2xmc", "gameplay", "talents.json")

EXCLUDED_ROWS = {"124", "125"}  # SDK talent-data probes, not gameplay talents


def effect_of(gain):
    key = gain["display_key"] or ""
    unit = "percent" if key.endswith("%") else "value"
    stat = key[:-1] if key.endswith("%") else key
    return {
        "key": key,
        "stat": stat,
        "unit": unit,
        "per_level": gain["value_per_level"],
    }


def main():
    with open(DECODED, encoding="utf-8") as handle:
        decoded = json.load(handle)

    rows = [r for r in decoded["talents"] if r["row_id"] not in EXCLUDED_ROWS]
    rows.sort(key=lambda r: int(r["row_id"]))

    # Canonical id is <category>_<row number>, which keeps the ids already used by
    # existing saves and tests stable.
    id_of_row = {}
    for row in rows:
        id_of_row[row["row_id"]] = "%s_%03d" % (row["class"]["category"], int(row["row_id"]))

    talents = []
    for row in rows:
        gains = row.get("gains") or []
        effects = [effect_of(g) for g in gains]

        prerequisite = None
        raw_prereq = row.get("prerequisite")
        if raw_prereq:
            prerequisite = {
                "talent": id_of_row.get(raw_prereq["row_id"]),
                "level": raw_prereq["required_level"],
            }
            if prerequisite["talent"] is None:
                raise SystemExit("prerequisite points at an unknown row: %s" % raw_prereq)

        effect_kind = row["effect_kind"]
        talents.append({
            "id": id_of_row[row["row_id"]],
            "number": int(row["row_id"]),
            "name": (row["display"]["name"] or "").strip(),
            "description": (row["display"]["description"] or "").strip() or None,
            "category": row["class"]["category"],
            "layer": row["layer"]["value"],
            "max_level": row["max_level"],
            "cost_per_level": row["cost_per_level"],
            "prerequisite": prerequisite,
            "script_driven": "script" in effect_kind,
            "effects": effects,
        })

    nodes_with_effects = sum(1 for t in talents if t["effects"])
    script_only = sum(1 for t in talents if t["script_driven"] and not t["effects"])

    doc = {
        "schema": 2,
        "source": {
            "table": "table_spell_data",
            "enum": "spell_gain_type_Enum",
            "decoded_from": "tools/gameplay/decoded/talents_decoded.json",
            "original_dump": ("UAssetAPI dump, Exports[0].Table.Data, "
                              "build/Verification/SDK-Engineering/talent-stock/"
                              "merged-readback-b/readback/table_spell_data.json"),
            "row_count": len(talents),
            "excluded_rows": sorted(EXCLUDED_ROWS),
            "excluded_reason": "rows 124/125 are SDK talent-data probes (ASCII names, "
                               "'SDK talent data probe' text), not gameplay talents",
            "effect_rule": "value_per_level x level = total bonus at that level; "
                           "a negative value is a reduction. Verified against the "
                           "in-game description text (L1/L2/L3 numbers) by the decoder.",
            "note": "Effects are copied verbatim from the dump. A row with "
                    "script_driven=true has its effect in blueprint bytecode, which is "
                    "not decoded, so its effects list is empty instead of invented.",
        },
        "rules": {
            "categories": 4,
            "layers": 11,
            "nodes_per_layer": 3,
            "cost_per_level": 1,
            "layer_11_auto_unlock_category_points": 51,
            "one_level_node_count": sum(1 for t in talents if t["max_level"] == 1),
        },
        "talents": talents,
    }

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as handle:
        json.dump(doc, handle, ensure_ascii=False, indent=2)
        handle.write("\n")

    print("wrote", OUT)
    print("  talents:", len(talents))
    print("  with decoded effects:", nodes_with_effects)
    print("  script-driven only:", script_only)
    print("  one-level:", doc["rules"]["one_level_node_count"])
    print("  prerequisites:", sum(1 for t in talents if t["prerequisite"]))


if __name__ == "__main__":
    main()
