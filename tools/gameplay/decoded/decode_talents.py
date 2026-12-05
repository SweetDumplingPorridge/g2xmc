#!/usr/bin/env python3
"""Decodes the G2 Depart talent/skill system from UAssetAPI JSON dumps.

Reads (READ ONLY):
  B1 = table_spell_data.json            (125 rows, struct spell_update_Struct)
  B2 = spell_gain_type_Enum.uasset.json (83 enum entries -> s.._gain keys)
  B3 = spell_class_Enum.uasset.json     (7 entries -> 01_special .. 07_U_skill)
  B4 = 01_character_type_Enum.uasset.json (referenced by UI_table_ability)
  B5 = UI_table_ability.uasset.json     (64 rows, character ability UI)

Writes into tools/gameplay/decoded/:
  talents_decoded.json   one object per talent row
  talent_enums.json      full enum maps + index->name order
  _stats.json            machine-readable counts + line-number evidence

Standard library only. Values are taken verbatim from the dumps; anything the
dump does not contain is emitted as null with an entry in "missing".
"""
import json
import os
import re
import struct as f32

BASE = r"D:\G2Depart_ModVersion\build\Verification\SDK-Engineering"
SPELL = BASE + r"\talent-stock\merged-readback-b\readback\table_spell_data.json"
GAIN = BASE + r"\talent-progression-fusion-v2-final\source\stock\spell_gain_type_Enum.uasset.json"
CLASS = BASE + r"\talent-progression-fusion-v2-final\source\stock\spell_class_Enum.uasset.json"
CHAR = (BASE + r"\runtime-roster-progression-author-0.2.44\fusion\candidate\readback\G2_depart"
        r"\Content\player_character_BP\00_char_bp\player_Enum\01_character_type_Enum.uasset.json")
CHAR_STOCK = (BASE + r"\runtime-roster-progression-author-0.2.44\fusion\source\stock\01_character_type_Enum.uasset.json")
UIA = (BASE + r"\runtime-roster-progression-author-0.2.44\fusion\candidate\readback\G2_depart"
       r"\Content\player_character_BP\00_char_bp\skill_table\table\UI_table_ability.uasset.json")

OUT_DIR = os.path.dirname(os.path.abspath(__file__))
SUFFIX = re.compile(r"_\d+_[0-9A-Fa-f]{32}$")
TYPENAME = re.compile(r"^UAssetAPI\.[\w.]*?\.(\w+?PropertyData|UEnum)")


def load(path):
    with open(path, "r", encoding="utf-8-sig") as fh:
        return json.load(fh)


def ptype(prop):
    m = TYPENAME.match(prop.get("$type") or "")
    return m.group(1) if m else (prop.get("$type") or "").split(",")[0]


def rowprops(row):
    """Row -> {base_property_name: PropertyData} (strips the _NN_<guid> suffix)."""
    return {SUFFIX.sub("", p.get("Name") or ""): p for p in row.get("Value") or []}


def f32_clean(v):
    """Round a float32-backed double to the shortest form that is still the same
    float32, so 0.05000000074505806 prints as 0.05 without inventing precision."""
    if v is None:
        return None
    try:
        raw = f32.pack("<f", v)
        cand = float("%.7g" % v)
        if f32.pack("<f", cand) == raw:
            return cand
    except (OverflowError, ValueError):
        pass
    return v


def decode_enum(path):
    """UEnum dump -> ordered index->name list + name->display key map."""
    ex = load(path)["Exports"][0]
    names = [(n["Item1"].split("::")[-1], int(n["Item2"])) for n in ex["Enum"]["Names"]]
    dmap = {}
    for blk in ex["Data"] or []:
        val = blk.get("Value")
        if isinstance(val, list) and val and isinstance(val[0], list):
            for pair in val:
                key = pair[0].get("Value")
                txt = pair[1].get("CultureInvariantString")
                if key is not None:
                    dmap[key] = txt
    index_to_name = {}
    name_to_index = {}
    for nm, idx in names:
        index_to_name[idx] = nm
        name_to_index[nm] = idx
    return {
        "source": path,
        "cpp_form": ex["Enum"].get("CppForm"),
        "entry_count": len(names),
        "names_in_file_order": [nm for nm, _ in names],
        "index_to_name": {str(k): v for k, v in sorted(index_to_name.items())},
        "name_to_index": name_to_index,
        "name_to_display_key": dmap,
        "display_map_entry_count": len(dmap),
        "names_without_display_key": sorted(n for n in name_to_index if n not in dmap),
        "display_keys_without_name": sorted(k for k in dmap if k not in name_to_index),
        "max_index": max(index_to_name) if index_to_name else None,
    }


def evidence_lines(path, needles):
    """Line numbers of the first occurrence of each needle (JSON is line-wrapped)."""
    out = {}
    with open(path, "r", encoding="utf-8-sig", errors="replace") as fh:
        for lineno, line in enumerate(fh, 1):
            for nd in needles:
                if nd not in out and nd in line:
                    out[nd] = lineno
    return out


def main():
    gain_enum = decode_enum(GAIN)
    class_enum = decode_enum(CLASS)
    char_enum = decode_enum(CHAR)
    g_by_name = gain_enum["name_to_display_key"]
    c_by_name = class_enum["name_to_display_key"]

    spell = load(SPELL)
    ex = spell["Exports"][0]
    rows = ex["Table"]["Data"]

    talents = []
    unresolved_gain = set()
    for pos, row in enumerate(rows):
        pr = rowprops(row)
        missing = []

        # ---- class
        cls_prop = pr.get("spill_class") or {}
        cls_full = cls_prop.get("EnumValue")            # "spell_class_Enum::NewEnumerator0"
        cls_name = (cls_full or "").split("::")[-1] or None
        cls_key = c_by_name.get(cls_name)
        cls_index = class_enum["name_to_index"].get(cls_name)
        if cls_key is None:
            missing.append("class.key")

        # ---- gains (per-level values, keyed by spell_gain_type_Enum)
        gains = []
        for pair in ((pr.get("spell_gain_typevalue_per_LV") or {}).get("Value") or []):
            kp, vp = pair[0], pair[1]
            full = kp.get("EnumValue") or ""
            gname = full.split("::")[-1]
            gkey = g_by_name.get(gname)
            if gkey is None:
                unresolved_gain.add(full)
                missing.append("gains[].display_key")
            gains.append({
                "enum": full or None,
                "enum_name": gname or None,
                "enum_index": gain_enum["name_to_index"].get(gname),
                "display_key": gkey,
                "value_per_level": f32_clean(vp.get("Value")),
                "key_unit_hint": ("percent" if (gkey or "").strip().endswith("%") else "absolute"),
            })
        if not gains:
            missing.append("gains")

        # ---- unlock gate
        ns = (pr.get("spell_need_spell_type") or {}).get("Value")
        nl = (pr.get("spell_need_spell_type_LV") or {}).get("Value")
        prereq = None
        if ns:
            prereq = {"row_id": str(ns), "required_level": nl}

        # ---- display text
        def text(name):
            v = (pr.get(name) or {}).get("CultureInvariantString")
            return v if v not in ("",) else None

        disp = {
            "name": text("spill_name"),
            "description": text("spell_text"),
            "chat": text("spell_chat"),
            "check": text("spell_check"),
            "text_2": text("spell_text_2"),
        }
        for key, val in disp.items():
            if val is None and key in ("name", "description"):
                missing.append("display." + key)

        only_script = (pr.get("spell_only_script") or {}).get("Value")
        have_script = (pr.get("spell_have_script") or {}).get("Value")
        if gains and (have_script or only_script):
            kind = "stat_gain+script"
        elif gains:
            kind = "stat_gain"
        elif have_script or only_script:
            kind = "script_driven"
        else:
            kind = "none_decoded"

        icon = (pr.get("spell_icon") or {}).get("Value")

        categories = {
            "spell_icon": icon,
        }
        talents.append({
            "row_id": row.get("Name"),
            "row_position": pos,
            "row_struct": row.get("StructType"),
            "spell_type": (pr.get("spill_type") or {}).get("Value"),
            "class": {
                "enum": cls_full,
                "name": cls_name,
                "index": cls_index,
                "key": cls_key,
                "category": (cls_key.split("_", 1)[1] if cls_key and "_" in cls_key else None),
            },
            "layer": {
                "value": (pr.get("spill_floor") or {}).get("Value"),
                "source_property": "spill_floor",
            },
            "max_level": (pr.get("spell_max_Lv") or {}).get("Value"),
            "cost_per_level": (pr.get("spell_need_point") or {}).get("Value"),
            "prerequisite": prereq,
            "gains": gains,
            "gain_type_enum": [g["enum"] for g in gains] or None,
            "gain_display_keys": [g["display_key"] for g in gains] or None,
            "value_per_level": (gains[0]["value_per_level"] if len(gains) == 1 else None),
            "value_per_level_all": [g["value_per_level"] for g in gains] or None,
            "effect_kind": kind,
            "display": disp,
            "flags": {
                "only_script": only_script,
                "have_script": have_script,
                "is_team_spell": (pr.get("Is_team_spell?") or {}).get("Value"),
            },
            "icon": {
                "raw_object_index": icon,
                "name": None,
                "note": "ObjectPropertyData is an import index; the dump has no Imports table, so the path is not resolvable from this file.",
            },
            "missing": missing,
            "raw": categories,
        })

    # ---------- aggregates
    def count(pred):
        return sum(1 for t in talents if pred(t))

    per_class = {}
    for t in talents:
        per_class.setdefault(t["class"]["key"] or "?", []).append(t["row_id"])
    gap_stats = {}
    for t in talents:
        key = (t["class"]["key"], t["layer"]["value"])
        gap_stats[key] = gap_stats.get(key, 0) + 1

    summary = {
        "row_count": len(talents),
        "row_ids": [t["row_id"] for t in talents],
        "rows_with_gains": count(lambda t: bool(t["gains"])),
        "rows_without_gains": count(lambda t: not t["gains"]),
        "total_gain_entries": sum(len(t["gains"]) for t in talents),
        "rows_max_level_1": count(lambda t: t["max_level"] == 1),
        "rows_max_level_3": count(lambda t: t["max_level"] == 3),
        "rows_with_prerequisite": count(lambda t: t["prerequisite"] is not None),
        "rows_effect_kind": {
            k: count(lambda t, k=k: t["effect_kind"] == k)
            for k in ("stat_gain", "stat_gain+script", "script_driven", "none_decoded")
        },
        "spell_type_equals_row_id": all(str(t["spell_type"]) == t["row_id"] for t in talents),
        "layers_present": sorted({t["layer"]["value"] for t in talents}),
        "cost_per_level_values": sorted({t["cost_per_level"] for t in talents}),
        "class_row_counts": {k: len(v) for k, v in sorted(per_class.items())},
        "class_row_ids": {k: v for k, v in sorted(per_class.items())},
        "layer_x_class_counts": {"%s|L%s" % k: v for k, v in sorted(
            gap_stats.items(), key=lambda x: (str(x[0][0]), x[0][1]))},
        "unresolved_gain_keys": sorted(unresolved_gain),
        "fixture_rows": {
            "row_ids": [t["row_id"] for t in talents
                        if (t["display"]["name"] or "").startswith("SDK")
                        and t["display"]["description"] == "SDK talent data probe"],
            "rule": "display.name starts with 'SDK' AND display.description == 'SDK talent data probe' "
                    "(literal text in the dump; the only ASCII names and the only null 'chat' rows).",
            "note": "These are toolchain probe rows, not game talents. 123 game rows + 2 probe rows = 125.",
        },
        "distinct_gain_types_used": len({g["enum_name"] for t in talents for g in t["gains"]}),
    }

    doc = {
        "schema": 1,
        "generated_by": "tools/gameplay/decoded/decode_talents.py",
        "sources": {
            "spell_table": SPELL,
            "gain_type_enum": GAIN,
            "spell_class_enum": CLASS,
            "ui_ability_table": UIA,
            "character_type_enum": CHAR,
        },
        "field_map": {
            "row_id": "Table.Data[].Name (row id string)",
            "spell_type": "spill_type",
            "class": "spill_class (ByteProperty -> spell_class_Enum)",
            "layer": "spill_floor",
            "max_level": "spell_max_Lv",
            "cost_per_level": "spell_need_point",
            "prerequisite": "spell_need_spell_type + spell_need_spell_type_LV",
            "gains": "spell_gain_typevalue_per_LV (Map<ByteProperty spell_gain_type_Enum, FloatProperty>)",
            "display": "spill_name / spell_text / spell_chat / spell_check / spell_text_2",
            "flags": "spell_only_script / spell_have_script / Is_team_spell?",
            "icon": "spell_icon (unresolvable import index)",
        },
        "notes": {
            "gain_values": "Values are float32 game constants copied verbatim (f32-cleaned). Gains whose display key ends in % are ratios (0.05 = +5%); keys without % look absolute. The unit is implied by the key spelling, not by a table field.",
            "icon_resolution": "spell_icon is an unresolvable import index; no names were invented. See TALENTS-REPORT.md for the unverified icon hypothesis.",
            "missing": "[] fields are null wherever the dump has no data; each row lists what was absent in 'missing'.",
        },
        "summary": summary,
        "talents": talents,
    }

    with open(os.path.join(OUT_DIR, "talents_decoded.json"), "w", encoding="utf-8", newline="\n") as fh:
        json.dump(doc, fh, ensure_ascii=False, indent=2)
        fh.write("\n")

    # ---------- enums
    uia_rows = load(UIA)["Exports"][0]["Table"]["Data"]
    uia_enum_usage = {}
    for r in uia_rows:
        for p in r.get("Value") or []:
            if ptype(p) == "BytePropertyData":
                n = SUFFIX.sub("", p.get("Name") or "")
                uia_enum_usage.setdefault(n, {"enum_type": p.get("EnumType"),
                                              "values": {}})["values"][p.get("EnumValue")] = \
                    uia_enum_usage.get(n, {"values": {}})["values"].get(p.get("EnumValue"), 0) + 1

    enums = {
        "spell_gain_type_Enum": gain_enum,
        "spell_class_Enum": class_enum,
        "01_character_type_Enum": dict(char_enum, stock_variant={
            "source": CHAR_STOCK,
            "entry_count": decode_enum(CHAR_STOCK)["entry_count"],
            "name_to_display_key": decode_enum(CHAR_STOCK)["name_to_display_key"],
            "note": "The readback (patched) asset adds the two mod characters NewEnumerator6/7 "
                    "('Expedition scout', 'Route ranger'); UI_table_ability already references 8 values, "
                    "so this table was authored against the patched enum.",
        }),
        "UI_back_image_type": {
            "source": None,
            "available": False,
            "note": "No UAssetAPI JSON dump of UI_back_image_type exists on disk; only binary .uasset/.uexp "
                    "(D:\\G2Depart_ModVersion\\research\\PTRD\\core-reference\\...\\skill_table\\UI_back_image_type.*). "
                    "Ordinals observed in UI_table_ability.background_type are listed; names/display keys are unknown.",
            "observed_ordinals": sorted(int((v or "::NewEnumerator999").split("NewEnumerator")[-1])
                                        for v in (uia_enum_usage.get("background_type", {}).get("values") or {})),
            "observed_enum_values": sorted((uia_enum_usage.get("background_type", {}).get("values") or {})),
        },
    }
    unresolved_ui = []
    for prop_name, info in uia_enum_usage.items():
        et = info["enum_type"]
        rec = enums.get(et)
        for ev in info["values"]:
            nm = (ev or "").split("::")[-1]
            if rec is None or nm not in rec.get("name_to_index", {}):
                unresolved_ui.append({"property": prop_name, "enum_type": et, "value": ev})

    enum_doc = {
        "schema": 1,
        "generated_by": "tools/gameplay/decoded/decode_talents.py",
        "convention": "Exports[0].Enum.Names = [{Item1:'<Enum>::NewEnumeratorN', Item2:ordinal}]; "
                      "Exports[0].Data[0].Value = [[NamePropertyData(key), TextPropertyData(display key)]] "
                      "(the DisplayNameMap). index_to_name is keyed by the enum ordinal Item2, NOT by the "
                      "N in NewEnumeratorN.",
        "enums": enums,
        "ui_table_ability_enum_usage": uia_enum_usage,
        "ui_table_ability_unresolved_enum_values": unresolved_ui,
        "ui_table_ability_schema": {
            "source": UIA,
            "row_count": len(uia_rows),
            "row_struct": uia_rows[0].get("StructType") if uia_rows else None,
            "properties": ["is_left_side", "boder_color", "background_type", "ability_type_CN",
                           "ability_type_EN", "ability_name", "ability_view", "font_size",
                           "ability_character_type", "U_skill_lv_floor"],
            "note": "Per-character ability presentation rows (8 character types x 8 rows). It has no spell/"
                    "talent id column, so it cannot be joined to talents_decoded.json by key.",
        },
    }
    with open(os.path.join(OUT_DIR, "talent_enums.json"), "w", encoding="utf-8", newline="\n") as fh:
        json.dump(enum_doc, fh, ensure_ascii=False, indent=2)
        fh.write("\n")

    # ---------- evidence
    ev_spell = evidence_lines(SPELL, [
        '"spell_update_Struct"', '"Name": "1"', '"spill_class_', '"spell_gain_typevalue_per_LV_',
        '"s13_melee_cost_gain%"', '"spill_floor_', '"spell_max_Lv_', '"spell_need_spell_type_',
        '"skill_icon/1-01"', '"spill_name_', '"spell_text_', '"Is_team_spell?_',
    ])
    ev_gain = evidence_lines(GAIN, ['"s01_movement_speed_gain%"', '"s00_none"', '"NewEnumerator9"',
                                    '"DisplayNameMap"', '"spell_gain_type_MAX"'])
    ev_class = evidence_lines(CLASS, ['"01_special"', '"02_battle"', '"07_U_skill"', '"spell_class_MAX"'])
    ev_uia = evidence_lines(UIA, ['"UI_character_ability_Struct"', '"ability_name_', '"ability_type_EN_',
                                  '"ability_view_', '"ability_character_type_', '"background_type_'])
    stats = {
        "summary": summary,
        "enum_counts": {k: (v["entry_count"] if "entry_count" in v else None) for k, v in enums.items()},
        "gain_enum_suffix_gaps": sorted(
            set(range(0, 91)) - {int(n[len("NewEnumerator"):]) for n in gain_enum["name_to_index"]
                                 if n.startswith("NewEnumerator")}),
        "evidence": {
            "spell_table": {"path": SPELL, "lines": ev_spell},
            "gain_enum": {"path": GAIN, "lines": ev_gain},
            "class_enum": {"path": CLASS, "lines": ev_class},
            "ui_ability": {"path": UIA, "lines": ev_uia},
            "character_enum": {"path": CHAR, "stock_path": CHAR_STOCK},
        },
        "ui_ability": enum_doc["ui_table_ability_schema"],
    }
    with open(os.path.join(OUT_DIR, "talents_stats.json"), "w", encoding="utf-8", newline="\n") as fh:
        json.dump(stats, fh, ensure_ascii=False, indent=2)
        fh.write("\n")

    print("rows=%d with_gains=%d without=%d gain_entries=%d maxLv1=%d prereq=%d kinds=%s" % (
        summary["row_count"], summary["rows_with_gains"], summary["rows_without_gains"],
        summary["total_gain_entries"], summary["rows_max_level_1"],
        summary["rows_with_prerequisite"], summary["rows_effect_kind"]))
    print("classes:", summary["class_row_counts"], "layers:", summary["layers_present"])
    print("distinct gain types used:", summary["distinct_gain_types_used"])
    print("gain enum suffix gaps:", stats["gain_enum_suffix_gaps"])
    print("unresolved gain keys:", summary["unresolved_gain_keys"])
    print("evidence lines spell:", ev_spell)


if __name__ == "__main__":
    main()
