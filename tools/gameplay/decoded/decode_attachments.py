#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
decode_attachments.py  --  G2 Depart weapon attachment decoder
================================================================
Reads original G2 Depart UAssetAPI JSON dumps (READ-ONLY) and emits:
    attachments_decoded.json
    ATTACHMENTS-REPORT.md

Standard library only. Never writes to the source tree.

Sources (verified present 2026-xx, R72 verification runs):
  1. Table_attach_data.json            (1.5 MB, 109 rows)  MP_weapon_attach_Struct
  2. Table_attach_select_data.json     (278 KB,  81 rows)  MP_weapon_attach_enable_Struct
  3. Table_attach_backpack_data.json   (919 KB, 109 rows)  MP_backpack_attach_STR
  4. Table_gun_attach_data.json        ( 39 KB,  10 rows)  MP_backpack_gun_STR
  5. Table_attach_grip_location_DEF.json (78 KB, 10 rows)  MP_weapon_grip_location_STR
  6. MP_weapon_attach_type_Enum.json   slot enum (S01..S08)
  7. 00_gun_type.json                  weapon-type enum
  8. MP_weapon_attach_gain_Enum.json   stat-modifier key enum
"""

import json
import os
import re
import sys
import datetime

# --------------------------------------------------------------------------
# Paths
# --------------------------------------------------------------------------
SRC_ROOT = r"D:\G2Depart_ModVersion"
OUT_DIR = r"D:\G2_Depart_Minecraft_Version\tools\gameplay\decoded"

R72 = os.path.join(SRC_ROOT, "build", "ReleaseProbe", "R72")
HEAVY = os.path.join(R72, "goal-heavy-attachment-runtime-v3", "verification", "20261123-160854-859058", "cooked")
STYLES = os.path.join(R72, "goal-research-row-styles-v2", "verification", "20261123-101348-056417", "cooked")

SRC = {
    "Table_attach_data":             os.path.join(HEAVY, "Table_attach_data.json"),
    "Table_attach_select_data":      os.path.join(STYLES, "Table_attach_select_data.json"),
    "Table_attach_backpack_data":    os.path.join(STYLES, "Table_attach_backpack_data.json"),
    "Table_gun_attach_data":         os.path.join(R72, "feedback-v4", "Table_gun_attach_data.json"),
    "Table_attach_grip_location_DEF": os.path.join(SRC_ROOT, "build", "ptrd-patch", "json", "Table_attach_grip_location_DEF.json"),
    "MP_weapon_attach_type_Enum":    os.path.join(SRC_ROOT, "build", "Verification", "SDK-Engineering",
                                                  "attachment-stock", "json", "MP_weapon_attach_type_Enum.json"),
    "00_gun_type":                   os.path.join(SRC_ROOT, "build", "ptrd-patch", "json", "00_gun_type.json"),
    "MP_weapon_attach_gain_Enum":    os.path.join(SRC_ROOT, "research", "PTRD", "json", "MP_weapon_attach_gain_Enum.json"),
}

# --------------------------------------------------------------------------
# Low-level UAssetAPI helpers
# --------------------------------------------------------------------------
_GUID_TAIL = re.compile(r"_\d+_[0-9A-Fa-f]{32}$")


def clean_name(raw):
    """Strip UE property GUID decoration: 'attach_type_4_4CE9...' -> 'attach_type'."""
    return _GUID_TAIL.sub("", raw or "")


def ptype(prop):
    """'UAssetAPI.PropertyTypes.Objects.IntPropertyData, UAssetAPI' -> 'IntPropertyData'."""
    return prop.get("$type", "").split(",")[0].split(".")[-1]


def parse_float(v):
    """UAssetAPI serialises floats as strings like '+0', '-0.07500000298023224'."""
    if v is None:
        return None
    if isinstance(v, (int, float)):
        return float(v)
    try:
        return float(str(v).replace("+", "", 1) if str(v).startswith("+") else v)
    except (TypeError, ValueError):
        return None


def load(path):
    with open(path, "r", encoding="utf-8") as fh:
        return json.load(fh)


def import_name(doc, index):
    """ObjectPropertyData.Value is a package index: negative -> Imports[-i-1]."""
    if not index:
        return None
    imps = doc.get("Imports") or []
    if index < 0:
        i = -index - 1
        if 0 <= i < len(imps):
            return imps[i].get("ObjectName")
        return None
    return None


def soft_path(prop):
    """Unwrap a SoftClassPath/SoftObjectPath StructPropertyData -> asset path string.

    UE serialises an *unset* soft path with the literal sentinel string 'None'
    (17 rows here: camera 85-93, revolver 94-95, placeholder 98/99/104-107).
    That is normalised to None and reported via absent_fields / the report.
    """
    try:
        inner = prop["Value"][0]
        val = inner.get("Value") or {}
        ap = val.get("AssetPath") or {}
        p = ap.get("AssetName") or ap.get("PackageName")
        if p in (None, "", "None"):
            return None
        return p
    except (KeyError, IndexError, TypeError):
        return None


def flatten_struct(prop, doc, depth=0):
    """Recursively decode a StructPropertyData into a plain dict."""
    if depth > 6:
        return "<max-depth>"
    out = {}
    for child in prop.get("Value") or []:
        n = clean_name(child.get("Name"))
        out[n] = decode_prop(child, doc, depth + 1)
    # Unwrap trivial self-named nesting, e.g. {Rotation: {Rotation: {...}}}.
    if len(out) == 1 and clean_name(prop.get("Name")) in out:
        return out[clean_name(prop.get("Name"))]
    return out


def math_struct(val):
    """Normalise an FVector/FQuat/FLinearColor dict, parsing its float strings."""
    if not isinstance(val, dict):
        return val
    return {k: (parse_float(v) if isinstance(v, str) or isinstance(v, (int, float)) else v)
            for k, v in val.items() if k != "$type"}


def decode_prop(prop, doc, depth=0):
    """Decode one PropertyData to a JSON-native value."""
    t = ptype(prop)
    if t == "IntPropertyData":
        return prop.get("Value")
    if t == "Int64PropertyData":
        return prop.get("Value")
    if t == "FloatPropertyData":
        return parse_float(prop.get("Value"))
    if t == "DoublePropertyData":
        return parse_float(prop.get("Value"))
    if t == "BoolPropertyData":
        return bool(prop.get("Value"))
    if t == "StrPropertyData":
        return prop.get("Value")
    if t == "NamePropertyData":
        return prop.get("Value")
    if t == "TextPropertyData":
        return prop.get("CultureInvariantString")
    if t == "BytePropertyData":
        # Enum-valued byte. NOTE: inside MapPropertyData the key's EnumType is
        # null while EnumValue is still 'Enum::Entry', so derive the enum from
        # the qualifier when EnumType is missing.
        raw = prop.get("EnumValue")
        if raw:
            enum_ty = prop.get("EnumType")
            if not enum_ty and "::" in raw:
                enum_ty = raw.rsplit("::", 1)[0]
            return {
                "enum": enum_ty,
                "entry": raw.split("::")[-1] or None,
                "raw": raw,
            }
        return prop.get("Value")
    if t == "ObjectPropertyData":
        idx = prop.get("Value") or 0
        return {"package_index": idx, "object_name": import_name(doc, idx)} if idx else None
    if t == "MapPropertyData":
        rows = []
        for pair in prop.get("Value") or []:
            k, v = pair[0], pair[1]
            rows.append({"key": decode_prop(k, doc, depth + 1), "value": decode_prop(v, doc, depth + 1)})
        return rows
    if t == "ArrayPropertyData":
        return [decode_prop(c, doc, depth + 1) for c in prop.get("Value") or []]
    if t == "StructPropertyData":
        st = prop.get("StructType")
        if st in ("SoftClassPath", "SoftObjectPath"):
            return soft_path(prop)
        return flatten_struct(prop, doc, depth)
    if t in ("FVectorPropertyData", "FVector2DPropertyData", "FQuatPropertyData",
             "FRotatorPropertyData", "FLinearColorPropertyData", "FVector4PropertyData",
             "VectorPropertyData", "Vector2DPropertyData", "QuatPropertyData",
             "RotatorPropertyData", "LinearColorPropertyData", "Vector4PropertyData",
             "FVector", "FVector2D", "FQuat", "FRotator", "FLinearColor", "FVector4"):
        v = prop.get("Value")
        # Some dumps inline the FVector/FQuat fields on the property itself.
        if v is None and "X" in prop:
            v = {k: prop[k] for k in ("X", "Y", "Z", "W") if k in prop}
        return math_struct(v)
    return prop.get("Value")


# --------------------------------------------------------------------------
# Enum loader
# --------------------------------------------------------------------------
def load_enum(path):
    """Return (ordered entries [{index,entry,display}], note)."""
    if not os.path.exists(path):
        return None, "source JSON not found"
    doc = load(path)
    e0 = doc["Exports"][0]
    disp = {}
    for pair in e0["Data"][0]["Value"]:
        disp[pair[0]["Value"]] = pair[1].get("CultureInvariantString")
    entries = []
    for item in e0["Enum"]["Names"]:
        full = item["Item1"]
        e = full.split("::")[-1]
        if e.endswith("_MAX"):
            continue
        entries.append({"index": item["Item2"], "entry": e, "display": disp.get(e), "raw": full})
    return entries, None


def enum_index_map(entries):
    return {e["entry"]: e["index"] for e in (entries or [])}


def enum_display_map(entries):
    return {e["entry"]: e["display"] for e in (entries or [])}


# --------------------------------------------------------------------------
# Table loader
# --------------------------------------------------------------------------
def table_rows(path):
    doc = load(path)
    tbl = doc["Exports"][0]["Table"]
    return doc, tbl["Data"]


def row_dict(row, doc):
    """Return {clean_name: decoded_value} plus {clean_name: raw_name}."""
    vals, raws = {}, {}
    for prop in row["Value"]:
        cn = clean_name(prop.get("Name"))
        vals[cn] = decode_prop(prop, doc)
        raws[cn] = prop.get("Name")
    return vals, raws


# --------------------------------------------------------------------------
# Main
# --------------------------------------------------------------------------
def main():
    os.makedirs(OUT_DIR, exist_ok=True)

    # -- enums ------------------------------------------------------------
    slot_entries, slot_note = load_enum(SRC["MP_weapon_attach_type_Enum"])
    gun_entries, gun_note = load_enum(SRC["00_gun_type"])
    gain_entries, gain_note = load_enum(SRC["MP_weapon_attach_gain_Enum"])

    slot_idx = enum_index_map(slot_entries)
    slot_disp = enum_display_map(slot_entries)
    gun_idx = enum_index_map(gun_entries)
    gun_disp = enum_display_map(gun_entries)
    gain_disp = enum_display_map(gain_entries)

    # -- primary table ----------------------------------------------------
    attach_doc, attach_rows = table_rows(SRC["Table_attach_data"])
    backpack_doc, backpack_rows = table_rows(SRC["Table_attach_backpack_data"])
    select_doc, select_rows = table_rows(SRC["Table_attach_select_data"])
    gunattach_doc, gunattach_rows = table_rows(SRC["Table_gun_attach_data"])
    grip_doc, grip_rows = table_rows(SRC["Table_attach_grip_location_DEF"])

    # backpack rows keyed by identical row id (verified equal sets)
    backpack_by_id = {}
    for r in backpack_rows:
        bv, braw = row_dict(r, backpack_doc)
        backpack_by_id[r["Name"]] = {"decoded": bv, "raw_names": braw}

    # -- decode each attachment -------------------------------------------
    attachments = []
    schema_seen = {}   # clean_name -> {uasset_type, raw_name, enum_or_struct}
    absent_tally = {}

    for row in attach_rows:
        v, raws = row_dict(row, attach_doc)
        rid = row["Name"]

        for cn, val in v.items():
            s = schema_seen.setdefault(cn, {"uasset_type": None, "raw_name": raws[cn], "ref": None, "count": 0})
            s["count"] += 1
        # capture declared types/enums from the raw props
        for prop in row["Value"]:
            cn = clean_name(prop.get("Name"))
            s = schema_seen[cn]
            s["uasset_type"] = ptype(prop)
            if prop.get("EnumType"):
                s["ref"] = prop.get("EnumType")
            elif ptype(prop) == "StructPropertyData" and prop.get("StructType"):
                s["ref"] = prop.get("StructType")
            elif ptype(prop) == "MapPropertyData":
                # KeyType/ValueType are null in some rows; derive from the pair.
                kt, vt = prop.get("KeyType"), prop.get("ValueType")
                pairs = prop.get("Value") or []
                if pairs and not (kt and vt):
                    kt = ptype(pairs[0][0])
                    vt = ptype(pairs[0][1])
                s["ref"] = "%s -> %s" % (kt, vt)

        # -- slot ---------------------------------------------------------
        slot_cell = v.get("attach_type_class") or {}
        slot_entry = slot_cell.get("entry")
        slot_i = slot_idx.get(slot_entry)

        # -- gun type -----------------------------------------------------
        gun_cell = v.get("gun_type_class") or {}
        gun_entry = gun_cell.get("entry")
        gun_i = gun_idx.get(gun_entry)

        # -- stats --------------------------------------------------------
        gains = []
        for pair in v.get("attach_gain_typevalue") or []:
            k = pair["key"] or {}
            gentry = k.get("entry")
            gains.append({
                "stat": gain_disp.get(gentry),
                "stat_enum_entry": gentry,
                "stat_enum_raw": k.get("raw"),
                "value": pair["value"],
            })

        rec = {
            "row_id": rid,
            "attach_id": v.get("attach_type"),
            "slot": slot_disp.get(slot_entry),
            "slot_index": slot_i,
            "slot_enum_entry": slot_entry,
            "gun_type": gun_disp.get(gun_entry),
            "gun_type_index": gun_i,
            "gun_type_enum_entry": gun_entry,
            "name_zh": v.get("attach_name"),
            "desc_zh": v.get("attach_text"),
            "attach_actor_class_path": v.get("attach_actor_class_path"),
            "attach_actor_class_ref": v.get("attach_actor_class"),
            "attach_need_point": v.get("attach_need_point"),
            "attach_gain_typevalue": gains,
            "attach_have_script": v.get("attach_have_script"),
            "attach_only_script": v.get("attach_only_script"),
            "can_change_scope": v.get("can_change_scope?"),
            "is_camera_scope": v.get("is_camera_scope?"),
            "set_Grip_type": v.get("set_Grip_type"),
            "set_specal_mag": v.get("set_specal_mag"),
            "set_specal_muzzle": v.get("set_specal_muzzle"),
            "muzzle_slint_shooting_sound": v.get("muzzle_slint_shooting_sound"),
            "muzzle_slint_shooting_dry_sound": v.get("muzzle_slint_shooting_dry_sound"),
        }

        # -- backpack mount (same row id) ---------------------------------
        bp = backpack_by_id.get(rid)
        if bp:
            bd = bp["decoded"]
            rec["backpack_mesh_path"] = bd.get("attach_mesh_path")
            rec["backpack_mesh_ref"] = bd.get("attach_mesh")
            rec["backpack_transform"] = bd.get("attach_transform")
        else:
            rec["backpack_mesh_path"] = None
            rec["backpack_mesh_ref"] = None
            rec["backpack_transform"] = None

        # -- explicit absent notes ----------------------------------------
        absent = [k for k in ("set_Grip_type", "set_specal_mag", "set_specal_muzzle",
                              "muzzle_slint_shooting_sound", "muzzle_slint_shooting_dry_sound",
                              "attach_actor_class_ref", "attach_actor_class_path", "backpack_mesh_path")
                  if rec.get(k) is None]
        if not gains:
            absent.append("attach_gain_typevalue")
        rec["absent_fields"] = absent
        for a in absent:
            absent_tally[a] = absent_tally.get(a, 0) + 1

        # -- original property names preserved ----------------------------
        rec["raw_properties"] = {raws[cn]: val for cn, val in v.items()}
        rec["raw_property_names"] = dict(raws)

        attachments.append(rec)

    # -- slot summary ------------------------------------------------------
    slots = []
    for e in (slot_entries or [])[:8]:
        members = [a for a in attachments if a["slot_enum_entry"] == e["entry"]]
        slots.append({
            "slot_index": e["index"],
            "display_key": e["display"],
            "enum_entry": e["entry"],
            "enum_raw": e["raw"],
            "row_count": len(members),
            "row_ids": [m["row_id"] for m in members],
            "attach_ids": sorted(m["attach_id"] for m in members if m["attach_id"] is not None),
            "gun_types_present": sorted({m["gun_type"] for m in members if m["gun_type"]}),
        })

    # -- select matrix (gun type x slot -> attach ids) ---------------------
    matrix = []
    for row in select_rows:
        v, _ = row_dict(row, select_doc)
        arr = v.get("attach_number_array") or []
        wt = (v.get("weapon_type") or {})
        at = (v.get("attach_type") or {})
        matrix.append({
            "row_id": row["Name"],
            "weapon_type": gun_disp.get(wt.get("entry")),
            "weapon_type_index": gun_idx.get(wt.get("entry")),
            "weapon_type_enum_entry": wt.get("entry"),
            "slot": slot_disp.get(at.get("entry")),
            "slot_index": slot_idx.get(at.get("entry")),
            "slot_enum_entry": at.get("entry"),
            "attach_ids": arr,
            "option_count": len(arr),
        })

    # -- related tables ----------------------------------------------------
    rel = {}
    rel["Table_gun_attach_data"] = []
    for row in gunattach_rows:
        v, _ = row_dict(row, gunattach_doc)
        rel["Table_gun_attach_data"].append({
            "row_id": row["Name"],
            "gun_actor_path": v.get("gun_actor_path"),
            "gun_actor_class_ref": v.get("gun_actor_class"),
        })
    rel["Table_attach_grip_location_DEF"] = []
    for row in grip_rows:
        v, _ = row_dict(row, grip_doc)
        rel["Table_attach_grip_location_DEF"].append({
            "row_id": row["Name"],
            "gun_name": v.get("gun_name"),
            "attach_row_number": v.get("attach_row_number"),
            "grip_transform": v.get("grip_transform"),
        })

    # -- anomalies (real source-data quirks, documented not hidden) --------
    dup_ids = {}
    seen_id = {}
    for a in attachments:
        seen_id.setdefault(a["attach_id"], []).append(a["row_id"])
    dup_ids = {str(k): v for k, v in seen_id.items() if len(v) > 1}

    reach = set()
    for r in matrix:
        reach.update(v for v in r["attach_ids"] if v != -1)
    unwired = [{"row_id": a["row_id"], "attach_id": a["attach_id"], "slot": a["slot"],
                "gun_type": a["gun_type"], "name_zh": a["name_zh"]}
               for a in attachments if a["attach_id"] not in reach]

    byid = {}
    for a in attachments:
        byid.setdefault(a["attach_id"], a)
    cross = []
    for r in matrix:
        for v in r["attach_ids"]:
            if v == -1:
                continue
            a = byid.get(v)
            if a and a["gun_type_enum_entry"] != r["weapon_type_enum_entry"]:
                cross.append({"select_row": r["row_id"], "select_weapon_type": r["weapon_type"],
                              "slot": r["slot"], "attach_id": v, "attach_row": a["row_id"],
                              "attach_gun_type": a["gun_type"]})

    anomalies = {
        "duplicate_attach_id": {
            "detail": "attach_id (column attach_type) is NOT unique: 4 placeholder rows share id 0.",
            "value": dup_ids,
        },
        "unnamed_placeholder_rows": {
            "detail": "Rows with no attach_name / attach_text / class path; not referenced by the "
                      "select table. Treat as reserved slots.",
            "row_ids": [a["row_id"] for a in attachments if not a["name_zh"]],
        },
        "unwired_rows": {
            "detail": "defined rows whose attach_id never appears in Table_attach_select_data, "
                      "so no gun can currently select them.",
            "value": unwired,
        },
        "cross_weapon_type_reference": {
            "detail": "Table_attach_select_data is authoritative for availability. Select rows for "
                      "weapon_type 11_b list attachments whose own gun_type_class is 03_Pistol_heavy; "
                      "therefore gun_type_class on the attachment row does NOT gate availability.",
            "count": len(cross),
            "value": cross,
        },
        "unset_soft_class_path": {
            "detail": "attach_actor_class_path serialises the UE sentinel string 'None' for these rows "
                      "and was normalised to null.",
            "row_ids": [a["row_id"] for a in attachments if a["attach_actor_class_path"] is None],
        },
        "map_keytype_null": {
            "detail": "MapPropertyData.KeyType/ValueType are null on non-empty maps; key/value types were "
                      "derived from the actual pair elements instead.",
        },
    }

    # -- assemble ----------------------------------------------------------
    out = {
        "meta": {
            "generated_utc": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
            "generator": "tools/gameplay/decoded/decode_attachments.py",
            "source_root": SRC_ROOT,
            "source_root_modified": False,
            "row_count": len(attachments),
            "row_count_source": len(attach_rows),
            "slot_count": len(slots),
            "select_row_count": len(select_rows),
            "backpack_row_count": len(backpack_rows),
            "note": "Values are decoded verbatim from UAssetAPI JSON dumps. "
                    "null means the field was absent or zero-default in the source; "
                    "see absent_fields on each attachment. Nothing was inferred.",
        },
        "sources": {k: {"path": p, "exists": os.path.exists(p),
                        "bytes": os.path.getsize(p) if os.path.exists(p) else None}
                    for k, p in SRC.items()},
        "format_conventions": {
            "table_path": "Exports[0].Table.Data[] -> {Name: row id, Value: [PropertyData]}",
            "property": "PropertyData has $type, Name, typed payload",
            "name_decoration": "property names carry '_{index}_{32-hex GUID}'; decode_attachments strips it "
                               "and preserves the original in raw_property_names / raw_properties",
            "text": "TextPropertyData.CultureInvariantString holds the real UTF-8 string",
            "float": "FloatPropertyData.Value is a string ('+0', '-0.075...') and is parsed to float",
            "enum_byte": "BytePropertyData with ByteType=FName carries EnumType + EnumValue 'Enum::Entry'",
            "object_ref": "ObjectPropertyData.Value is a package index; negative -> Imports[-i-1].ObjectName",
            "soft_path": "StructPropertyData(StructType=SoftClassPath).Value[0].Value.AssetPath.AssetName",
            "map": "MapPropertyData.Value is a list of [keyProperty, valueProperty] pairs",
        },
        "enums": {
            "MP_weapon_attach_type_Enum": {"path": SRC["MP_weapon_attach_type_Enum"],
                                           "note": slot_note or "DisplayNameMap resolved from enum asset",
                                           "entries": slot_entries},
            "00_gun_type": {"path": SRC["00_gun_type"], "note": gun_note or "DisplayNameMap resolved",
                            "entries": gun_entries},
            "MP_weapon_attach_gain_Enum": {"path": SRC["MP_weapon_attach_gain_Enum"],
                                           "note": gain_note or "DisplayNameMap resolved",
                                           "entries": gain_entries},
            "Gun_Anim_Grip_Enum": {"entries": None,
                                   "note": "Only .uasset exists in the dump tree (no UAssetAPI JSON). "
                                           "Raw entry names such as NewEnumerator1 are preserved on rows."},
            "08_specal_mag_type": {"entries": None,
                                   "note": "Only .uasset exists (no JSON dump). Raw entry names preserved."},
            "09_specal_muzzle_type": {"entries": None,
                                      "note": "Only .uasset exists (no JSON dump). Raw entry names preserved."},
        },
        "property_schema": [
            {"clean_name": k,
             "raw_name_example": s["raw_name"],
             "uasset_type": s["uasset_type"],
             "enum_or_struct": s["ref"],
             "present_in_rows": s["count"]}
            for k, s in sorted(schema_seen.items())
        ],
        "slots": slots,
        "attachments": attachments,
        "gun_slot_matrix": matrix,
        "related_tables": rel,
        "absent_field_tally": absent_tally,
        "anomalies": anomalies,
    }

    out_path = os.path.join(OUT_DIR, "attachments_decoded.json")
    with open(out_path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(out, fh, ensure_ascii=False, indent=1)

    print("wrote %s (%d bytes)" % (out_path, os.path.getsize(out_path)))
    print("rows=%d slots=%d matrix=%d" % (len(attachments), len(slots), len(matrix)))
    for s in slots:
        print("  %-12s %-22s rows=%d" % (s["display_key"], s["enum_entry"], s["row_count"]))
    return out, out_path


if __name__ == "__main__":
    main()
