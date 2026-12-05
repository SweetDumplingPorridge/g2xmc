#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""verify_attachments.py -- re-read attachments_decoded.json and assert integrity."""
import json, os, sys, collections

OUT = r"D:\G2_Depart_Minecraft_Version\tools\gameplay\decoded\attachments_decoded.json"
d = json.load(open(OUT, encoding="utf-8"))
ok, fail = [], []


def check(cond, msg):
    (ok if cond else fail).append(msg)


att = d["attachments"]
slots = d["slots"]
matrix = d["gun_slot_matrix"]

# --- core counts ---
check(len(att) == 109, "attachment row count == 109 (got %d)" % len(att))
check(d["meta"]["row_count"] == len(att), "meta.row_count matches attachments length")
check(len(slots) == 8, "slot count == 8 (got %d)" % len(slots))
check(sum(s["row_count"] for s in slots) == len(att), "slot row_counts sum to 109")
check(len(matrix) == 81, "select matrix rows == 81 (got %d)" % len(matrix))

# --- uniqueness ---
ids = [a["row_id"] for a in att]
check(len(set(ids)) == len(ids), "row_id unique")
aids = [a["attach_id"] for a in att]
check(len(set(ids)) == 109, "109 distinct row ids")

# attach_id is documented NOT to be unique: 4 placeholder rows share id 0.
dup = {k: v for k, v in collections.Counter(aids).items() if v > 1}
check(dup == {0: 4}, "only duplicate attach_id is the documented placeholder id 0 (got %s)" % dup)
check(len(set(aids)) == 106, "106 distinct attach_id values (got %d)" % len(set(aids)))

# --- every row has a resolved slot ---
check(all(a["slot_index"] is not None for a in att), "every row resolved to a slot index")
check(all(a["slot"] is not None for a in att), "every row has a slot display key")
check(all(a["gun_type"] is not None for a in att), "every row has a resolved gun_type")

# --- slot index matches enum entry order ---
for s in slots:
    for m in s["row_ids"]:
        r = next(a for a in att if a["row_id"] == m)
        check(r["slot_index"] == s["slot_index"], "row %s slot_index consistent" % m)

# --- join: select matrix ids must exist in attach_id set, except -1 sentinel ---
known = set(aids)
missing = set()
neg = collections.Counter()
for r in matrix:
    for v in r["attach_ids"]:
        if v == -1:
            neg[r["row_id"]] += 1
        elif v not in known:
            missing.add((r["row_id"], v))
check(not missing, "all select-matrix attach ids resolve to attach rows (missing=%s)" % sorted(missing)[:5])

# --- every attach id reachable from the matrix? ---
reachable = set()
for r in matrix:
    reachable.update(v for v in r["attach_ids"] if v != -1)
unreach = known - reachable
print("attach ids present in matrix: %d / %d" % (len(known & reachable), len(known)))
print("attach ids NOT referenced by any select row: %d -> %s" % (len(unreach), sorted(unreach)[:20]))

# --- slot agreement between matrix and attach row (cross-table consistency) ---
by_id = {a["attach_id"]: a for a in att}
mismatch = []
for r in matrix:
    for v in r["attach_ids"]:
        if v == -1:
            continue
        a = by_id.get(v)
        if a and a["slot_enum_entry"] != r["slot_enum_entry"]:
            mismatch.append((r["row_id"], v, a["slot"], r["slot"]))
check(not mismatch, "matrix slot matches attach row slot (mismatches=%s)" % mismatch[:5])
# gun type agreement: 8 documented cross-type references (11_b reuses heavy-pistol rows)
gm = []
for r in matrix:
    for v in r["attach_ids"]:
        if v == -1: continue
        a = by_id.get(v)
        if a and a["gun_type_enum_entry"] != r["weapon_type_enum_entry"]:
            gm.append((r["row_id"], v, a["gun_type"], r["weapon_type"]))
check(len(gm) == 8, "exactly 8 documented cross-weapon-type references (got %d)" % len(gm))
check(all(m[3] == "11_b" for m in gm), "all cross-type refs come from weapon_type 11_b")
check(len(d["anomalies"]["cross_weapon_type_reference"]["value"]) == 8,
      "anomalies section records the 8 cross-type references")

# --- raw property name preservation ---
check(all(len(a["raw_properties"]) == 18 for a in att), "every row keeps all 18 raw properties")
check(all(any(k.startswith("attach_type_") for k in a["raw_properties"]) for a in att),
      "raw property names retain original GUID decoration")

# --- text present where expected ---
named = [a for a in att if a["name_zh"]]
print("rows with display name: %d / %d" % (len(named), len(att)))
nul_name = [a["row_id"] for a in att if not a["name_zh"]]
print("rows WITHOUT name_zh: %s" % nul_name)

# --- gain stats ---
withg = [a for a in att if a["attach_gain_typevalue"]]
print("rows with stat modifiers: %d / %d" % (len(withg), len(att)))
unnamed = {g["stat_enum_entry"] for a in att for g in a["attach_gain_typevalue"] if g["stat"] is None}
check(not unnamed, "all gain stats resolved to a name (unresolved=%s)" % sorted(unnamed))
statuse = collections.Counter(g["stat"] for a in att for g in a["attach_gain_typevalue"])
print("distinct stats used: %d" % len(statuse))

print()
for m in ok: print("  PASS  " + m)
for m in fail: print("  FAIL  " + m)
print("\n%d passed, %d failed" % (len(ok), len(fail)))
sys.exit(1 if fail else 0)
