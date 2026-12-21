#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate the 107-row / 8-slot attachment compatibility and numeric table.

Source of truth is tools/gameplay/decoded/attachments_decoded.json. Existing
weapon ids are cross-checked against weapons.json. Unknown or owner-adapted
rules are kept explicit in each row and in adaptation.notes.

Run:
  python tools/gameplay/generate_attachment_rules.py
  python tools/gameplay/generate_attachment_rules.py --check
"""
import argparse
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
DECODED = HERE / "decoded" / "attachments_decoded.json"
WEAPONS = ROOT / "src/main/resources/data/g2xmc/gameplay/weapons.json"
OUTPUT = ROOT / "src/main/resources/data/g2xmc/gameplay/attachment_rules.json"

# Source-slot display keys, in the original enum order.
SLOTS = (
    ("laser", "S01_Laser"),
    ("grip", "S02_Grip"),
    ("knife", "S03_Knife"),
    ("butt", "S04_Butt"),
    ("mag", "S05_Mag"),
    ("scope", "S06_Scope"),
    ("muzzle", "S07_Muzzle"),
    ("tripod", "S08_Tripod"),
)

# decoded source gun_type -> existing gameplay weapon id.
WEAPON_SOURCES = {
    "light_pistol": "03_Pistol_light",
    "pistol_heavy": "03_Pistol_heavy",
    "shotgun": "04_Shot_gun",
    "smg": "05_SMG",
    "ar": "02_RF",
    "rf": "06_Sniper",
    "lmg": "07_LMG",
    "camera": "08_AYA_camera",
    "revolve": "09_Pistol_revolver",
}

UNKNOWN_NOTES = {
    "policy": "原作证据优先；缺失规则按 owner 授权采用可配置 MC 适配。",
    "server_authority": "运行时以服务端校验为准；本表只提供兼容与原始数值。",
    "default_access": "默认仅管理员试验入口；本表不开放普通玩家入口。",
    "numeric_scaling": "百分比键保留为相对增量(ratio)，应用到 MC 基础值；不擅自重标定。",
    "research_cost": "attach_need_point 原样保留；研究点/解锁语义未证实。",
    "ratio_stacking_unknown": "原作只给单配件增量；多配件合并、上下限与叠加方式由 owner 配置。",
    "script_only_effect_unknown": "only_script 配件无增益数值，蓝图效果未解码。",
    "script_effect_unverified": "have_script 配件的脚本效果未解码；数值增益仍原样保留。",
    "grip_enum_unknown": "握把动画枚举无名称；非默认值仅保留原始 NewEnumerator 标记。",
    "special_mag_enum_unknown": "特殊弹匣枚举无名称；非默认值仅保留原始 NewEnumerator 标记。",
    "special_muzzle_enum_unknown": "特殊枪口枚举无名称；非默认值仅保留原始 NewEnumerator 标记。",
    "scope_change_behavior_unverified": "can_change_scope 的具体切换规则未解码。",
    "camera_scope_behavior_unverified": "相机式倍镜的运行时行为未解码。",
    "placeholder_id_zero": "id 0 为重复占位值，不可作为运行时安装 id。",
    "unwired_source_row": "该行未被任何选配行引用，运行时保持禁用。",
    "unnamed_source_row": "该行没有显示名，运行时保持禁用。",
    "no_numeric_gain": "原作该行没有数值增益；不得臆造数值。",
    "unknown_gain_key": "增益键不属于已知百分比或弹匣绝对增量。",
}


def number(value, where):
    if value is None or isinstance(value, bool):
        raise SystemExit("%s is not numeric: %r" % (where, value))
    if isinstance(value, (int, float)):
        result = float(value)
    elif isinstance(value, str):
        try:
            result = float(value.strip().replace("+", ""))
        except ValueError:
            raise SystemExit("%s is not numeric: %r" % (where, value))
    else:
        raise SystemExit("%s is not numeric: %r" % (where, value))
    if not math.isfinite(result):
        raise SystemExit("%s is not finite: %r" % (where, value))
    return result


def enum_token(value):
    if isinstance(value, dict):
        for key in ("entry", "value", "raw", "DisplayName"):
            if value.get(key) not in (None, ""):
                return str(value[key])
        return None
    return None if value in (None, "") else str(value)


def build():
    with DECODED.open(encoding="utf-8-sig") as handle:
        decoded = json.load(handle)
    with WEAPONS.open(encoding="utf-8-sig") as handle:
        weapon_doc = json.load(handle)

    weapon_ids = [str(w["id"]) for w in weapon_doc["weapons"]]
    if set(weapon_ids) != set(WEAPON_SOURCES) or len(weapon_ids) != len(WEAPON_SOURCES):
        raise SystemExit("weapons.json ids do not match the attachment weapon mapping")

    rows = decoded["attachments"]
    if decoded["meta"].get("row_count") != len(rows) or len(rows) != 109:
        raise SystemExit("expected the decoded 109-row attachment table")
    source_slots = tuple(s["display_key"] for s in decoded["slots"])
    if source_slots != tuple(source for _, source in SLOTS):
        raise SystemExit("decoded slot order does not match S01..S08")

    source_to_slot = {source: slot for slot, source in SLOTS}
    source_to_weapon = {source: weapon for weapon, source in WEAPON_SOURCES.items()}
    known_ids = {int(a["attach_id"]) for a in rows}
    reachable = set()
    selection_types = {}
    matrix = decoded["gun_slot_matrix"]

    for selection in matrix:
        weapon_type = str(selection["weapon_type"])
        slot = source_to_slot.get(selection["slot"])
        if slot is None:
            raise SystemExit("unknown select slot: %r" % selection["slot"])
        for raw_id in selection["attach_ids"]:
            attach_id = int(raw_id)
            if attach_id == -1:
                continue
            if attach_id not in known_ids:
                raise SystemExit("select row references unknown id %d" % attach_id)
            reachable.add(attach_id)
            selection_types.setdefault(attach_id, set()).add(weapon_type)

    # The two named-but-never-selectable standard scopes are deprecated residue.
    # Keeping them out leaves the required 107 rows; unnamed and id-0 rows stay
    # as disabled records so no source row is silently lost.
    kept = []
    excluded = []
    for attachment in sorted(rows, key=lambda item: int(item["row_id"])):
        attach_id = int(attachment["attach_id"])
        named = bool((attachment.get("name_zh") or "").strip())
        if named and attach_id != 0 and attach_id not in reachable:
            excluded.append({
                "row_id": int(attachment["row_id"]),
                "attach_id": attach_id,
                "name": attachment.get("name_zh"),
                "reason": "named_unselectable_source_residue",
            })
        else:
            kept.append(attachment)
    if len(kept) != 107 or sum(item["row_id"] in (100, 101) for item in excluded) != 2:
        raise SystemExit("expected 107 kept rows and excluded residue rows 100/101")

    # Full 9 weapon x 8 slot matrix, including unavailable cells.
    compatibility = {
        weapon: {
            slot: {"mode": "unavailable", "empty_allowed": False, "ordered_attach_ids": []}
            for slot, _ in SLOTS
        }
        for weapon in weapon_ids
    }
    unmapped = {}
    for selection in matrix:
        ids = [int(value) for value in selection["attach_ids"]]
        if not ids:
            cell = {"mode": "unavailable", "empty_allowed": False, "ordered_attach_ids": []}
        elif ids[0] == -1:
            cell = {
                "mode": "optional",
                "empty_allowed": True,
                "ordered_attach_ids": [value for value in ids if value != -1],
            }
        else:
            if -1 in ids:
                raise SystemExit("mandatory select row contains -1: %s" % selection["row_id"])
            cell = {"mode": "mandatory", "empty_allowed": False, "ordered_attach_ids": ids}
        source = str(selection["weapon_type"])
        slot = source_to_slot[selection["slot"]]
        weapon = source_to_weapon.get(source)
        if weapon is None:
            unmapped.setdefault(source, {})[slot] = cell
        else:
            compatibility[weapon][slot] = cell

    slot_counts = {slot: 0 for slot, _ in SLOTS}
    entries = []
    for attachment in kept:
        row_id = int(attachment["row_id"])
        attach_id = int(attachment["attach_id"])
        source_slot = str(attachment["slot"])
        slot = source_to_slot[source_slot]
        name = (attachment.get("name_zh") or "").strip() or None
        description = (attachment.get("desc_zh") or "").strip() or None
        active = attach_id != 0 and attach_id in reachable and name is not None
        slot_counts[slot] += 1

        gains = []
        for gain in attachment.get("attach_gain_typevalue") or []:
            key = str(gain.get("stat") or "")
            if not key:
                raise SystemExit("row %d has a gain without a decoded stat key" % row_id)
            value = number(gain.get("value"), "row %d gain %s" % (row_id, key))
            if key == "mag_max_gain":
                unit = "count"
            elif key.endswith("%"):
                unit = "ratio"
            else:
                unit = "unknown"
            gains.append({"source_key": key, "value": value, "unit": unit})
        gains.sort(key=lambda item: item["source_key"])

        grip = enum_token(attachment.get("set_Grip_type"))
        special_mag = enum_token(attachment.get("set_specal_mag"))
        special_muzzle = enum_token(attachment.get("set_specal_muzzle"))
        have_script = bool(attachment.get("attach_have_script"))
        only_script = bool(attachment.get("attach_only_script"))
        can_change_scope = bool(attachment.get("can_change_scope?"))
        is_camera_scope = bool(attachment.get("is_camera_scope?"))

        flags = []
        if attach_id == 0:
            flags.append("placeholder_id_zero")
        if attach_id not in reachable:
            flags.append("unwired_source_row")
        if name is None:
            flags.append("unnamed_source_row")
        if only_script:
            flags.append("script_only_effect_unknown")
        elif have_script:
            flags.append("script_effect_unverified")
        if not gains and not only_script:
            flags.append("no_numeric_gain")
        if any(item["unit"] == "ratio" for item in gains):
            flags.append("ratio_stacking_unknown")
        if any(item["unit"] == "unknown" for item in gains):
            flags.append("unknown_gain_key")
        if grip not in (None, "NewEnumerator0"):
            flags.append("grip_enum_unknown")
        if special_mag not in (None, "NewEnumerator0"):
            flags.append("special_mag_enum_unknown")
        if special_muzzle not in (None, "NewEnumerator0"):
            flags.append("special_muzzle_enum_unknown")
        if can_change_scope:
            flags.append("scope_change_behavior_unverified")
        if is_camera_scope:
            flags.append("camera_scope_behavior_unverified")

        compatible_weapons = [
            weapon for weapon in weapon_ids
            if active and attach_id in compatibility[weapon][slot]["ordered_attach_ids"]
        ]
        entries.append({
            "key": "attach:%d" % row_id,
            "row_id": row_id,
            "attach_id": attach_id,
            "slot": slot,
            "source_slot": source_slot,
            "source_gun_type": attachment.get("gun_type"),
            "name": name,
            "description": description,
            "research_cost_raw": number(
                attachment.get("attach_need_point"), "row %d attach_need_point" % row_id),
            "active": active and bool(compatible_weapons),
            "gains": gains,
            "compatible_weapons": compatible_weapons,
            "source_selection_types": sorted(selection_types.get(attach_id, set())),
            "traits": {
                "can_change_scope": can_change_scope,
                "is_camera_scope": is_camera_scope,
                "have_script": have_script,
                "only_script": only_script,
                "set_grip": grip,
                "set_special_mag": special_mag,
                "set_special_muzzle": special_muzzle,
            },
            "adaptation_flags": sorted(set(flags)),
        })

    if len(entries) != 107 or sum(slot_counts.values()) != 107:
        raise SystemExit("final table is not 107 rows across 8 slots")

    return {
        "schema": 1,
        "source": {
            "decoded": "tools/gameplay/decoded/attachments_decoded.json",
            "weapons": "src/main/resources/data/g2xmc/gameplay/weapons.json",
            "decoded_rows": len(rows),
            "select_rows": len(matrix),
            "excluded_rows": excluded,
        },
        "adaptation": {
            "owner_authorized": True,
            "server_authoritative": True,
            "default_access": "admin_trial",
            "notes": UNKNOWN_NOTES,
        },
        "counts": {
            "attachments": len(entries),
            "active_attachments": sum(1 for entry in entries if entry["active"]),
            "slots": len(SLOTS),
            "weapons": len(weapon_ids),
            "compatibility_cells": sum(
                len(cells) for cells in compatibility.values()),
        },
        "slots": [
            {
                "index": index + 1,
                "id": slot,
                "source_key": source,
                "row_count": slot_counts[slot],
            }
            for index, (slot, source) in enumerate(SLOTS)
        ],
        "mc_field_site_probability": 0.10,
        "compatibility": compatibility,
        "unmapped_source_compatibility": unmapped,
        "attachments": entries,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true",
                        help="verify OUTPUT matches generated content without writing")
    parser.add_argument("--output", type=Path, default=OUTPUT)
    args = parser.parse_args()
    doc = build()
    text = json.dumps(doc, ensure_ascii=False, indent=2) + "\n"
    target = args.output

    if args.check:
        if not target.exists() or target.read_bytes() != text.encode("utf-8"):
            raise SystemExit(
                "attachment rules are missing or out of date: %s (run without --check)" % target)
        print("attachment rules up to date: %d rows / %d slots" % (
            doc["counts"]["attachments"], doc["counts"]["slots"]))
        return

    target.parent.mkdir(parents=True, exist_ok=True)
    with target.open("w", encoding="utf-8", newline="\n") as handle:
        handle.write(text)
    print("wrote %s: %d rows / %d slots (%d active)" % (
        target, doc["counts"]["attachments"], doc["counts"]["slots"],
        doc["counts"]["active_attachments"]))


if __name__ == "__main__":
    main()
