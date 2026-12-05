#!/usr/bin/env python3
"""Verifies decoded outputs by re-reading them and cross-checking the source dump.

Asserts row counts, id uniqueness, enum map completeness, that every emitted gain
value matches the source byte-for-byte, and that nothing is null-but-claimed.
Also records the source line number of every row (useful because the dump's lines
are very long) into _stats.json -> evidence.spell_table.row_lines.
"""
import json
import os
import re
import struct as f32
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SPELL = r"D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-stock\merged-readback-b\readback\table_spell_data.json"
GAIN = r"D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-progression-fusion-v2-final\source\stock\spell_gain_type_Enum.uasset.json"
CLASS = r"D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-progression-fusion-v2-final\source\stock\spell_class_Enum.uasset.json"
SUFFIX = re.compile(r"_\d+_[0-9A-Fa-f]{32}$")

fails = []


def check(cond, msg):
    print(("  OK   " if cond else "  FAIL ") + msg)
    if not cond:
        fails.append(msg)


def load(p):
    with open(p, "r", encoding="utf-8-sig") as fh:
        return json.load(fh)


tal = load(os.path.join(HERE, "talents_decoded.json"))
enums = load(os.path.join(HERE, "talent_enums.json"))
src = load(SPELL)["Exports"][0]["Table"]["Data"]

print("### talents_decoded.json")
T = tal["talents"]
S = tal["summary"]
check(len(T) == 125, "row count == 125 (got %d)" % len(T))
check(len(T) == len(src), "row count equals source Table.Data (%d)" % len(src))
ids = [t["row_id"] for t in T]
check(len(set(ids)) == 125, "row ids unique")
check(ids == [str(i) for i in range(1, 126)], "row ids are 1..125 in order")
check(S["row_count"] == len(T), "summary.row_count matches")
check(S["rows_with_gains"] + S["rows_without_gains"] == len(T), "with+without == total")
check(sum(len(t["gains"]) for t in T) == S["total_gain_entries"], "gain entry total matches summary")
check(S["rows_max_level_1"] == 33, "33 rows are max_level 1 (design doc agrees)")
check(sum(1 for t in T if t["max_level"] == 1) == 33, "max_level==1 recount == 33")
for t in T:
    for g in t["gains"]:
        if g["display_key"] is None or g["enum_index"] is None:
            fails.append("row %s gain %s unresolved" % (t["row_id"], g["enum"]))
check(not [f for f in fails if "unresolved" in f], "every gain resolves to enum_index + display_key")
check(all(isinstance(t["missing"], list) for t in T), "every row has a missing list")
check(all(t["class"]["key"] for t in T), "every row has a class display key")
check(all(t["layer"]["value"] in range(1, 12) for t in T), "every layer in 1..11")
fx = S["fixture_rows"]["row_ids"]
check(fx == ["124", "125"], "fixture/SDK probe rows are exactly 124,125 (got %s)" % fx)
check(len(T) - len(fx) == 123, "125 rows minus %d probe rows == 123 game talents (design doc)" % len(fx))
check(S["spell_type_equals_row_id"] is True, "spell_type == row_id for every row")
check(sum(S["rows_effect_kind"].values()) == 125, "effect_kind buckets sum to 125")

print("\n### values match the source dump exactly")
def props(row):
    return {SUFFIX.sub("", p["Name"]): p for p in row["Value"]}

bad = 0
for t, row in zip(T, src):
    pr = props(row)
    src_gains = [(p[0]["EnumValue"], p[1]["Value"]) for p in pr["spell_gain_typevalue_per_LV"]["Value"]]
    got = [(g["enum"], g["value_per_level"]) for g in t["gains"]]
    if len(src_gains) != len(got):
        bad += 1
        continue
    for (se, sv), (ge, gv) in zip(src_gains, got):
        if se != ge or f32.pack("<f", sv) != f32.pack("<f", gv):
            bad += 1
    # scalar cross-checks
    if str(pr["spill_type"]["Value"]) != str(t["spell_type"]):
        bad += 1
    if pr["spell_max_Lv"]["Value"] != t["max_level"]:
        bad += 1
    if pr["spill_floor"]["Value"] != t["layer"]["value"]:
        bad += 1
    if pr["spell_need_point"]["Value"] != t["cost_per_level"]:
        bad += 1
    if pr["spill_name"].get("CultureInvariantString") != t["display"]["name"]:
        bad += 1
check(bad == 0, "all 125 rows agree with source on gains/scalars/text (mismatches=%d)" % bad)

print("\n### talent_enums.json")
g = enums["enums"]["spell_gain_type_Enum"]
c = enums["enums"]["spell_class_Enum"]
ch = enums["enums"]["01_character_type_Enum"]
gsrc = load(GAIN)["Exports"][0]
csrc = load(CLASS)["Exports"][0]
check(g["entry_count"] == len(gsrc["Enum"]["Names"]) == 83, "gain enum 83 entries (got %d)" % g["entry_count"])
check(c["entry_count"] == len(csrc["Enum"]["Names"]) == 7, "class enum 7 entries (got %d)" % c["entry_count"])
check(len(g["index_to_name"]) == 83, "gain index_to_name covers 83")
check(len(g["name_to_display_key"]) == 82, "gain display map has 82 entries")
check(g["display_map_entry_count"] == 82, "recorded display_map_entry_count == 82")
check(g["index_to_name"]["0"] == "NewEnumerator9", "ordinal 0 is NewEnumerator9 (ordinal != suffix)")
check(g["name_to_display_key"]["NewEnumerator9"] == "s00_none", "ordinal 0 -> s00_none")
check(g["name_to_display_key"]["NewEnumerator0"] == "s01_movement_speed_gain%", "task's stated convention reproduced")
check(c["name_to_display_key"]["NewEnumerator0"] == "01_special", "class 0 -> 01_special")
check(c["names_without_display_key"] == ["spell_class_MAX"], "only spell_class_MAX lacks a display key")
check(g["names_without_display_key"] == ["spell_gain_type_MAX"], "only MAX lacks a display key")
chsrc = load(r"D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\runtime-roster-progression-author-0.2.44\fusion\candidate\readback\G2_depart\Content\player_character_BP\00_char_bp\player_Enum\01_character_type_Enum.uasset.json")["Exports"][0]
check(len(ch["index_to_name"]) == len(chsrc["Enum"]["Names"]),
      "character enum matches readback source (%d entries, %d without display key)"
      % (ch["entry_count"], len(ch["names_without_display_key"])))
check(ch["stock_variant"]["entry_count"] == 7, "stock character enum has 7 entries (6 chars + MAX)")
check(all(u["enum_type"] == "UI_back_image_type"
          for u in enums["ui_table_ability_unresolved_enum_values"]),
      "the only unresolved UI enum values belong to UI_back_image_type (%d values)"
      % len(enums["ui_table_ability_unresolved_enum_values"]))
check(enums["enums"]["UI_back_image_type"]["available"] is False, "UI_back_image_type marked unavailable (no dump)")

print("\n### scaling validation: value_per_level x level vs numbers printed in the game text")
ok = tot = 0
misses = []
for t in T:
    if t["max_level"] < 2 or not t["gains"] or t["row_id"] in ("124", "125"):
        continue
    desc = t["display"]["description"] or ""
    for g in t["gains"]:
        v = g["value_per_level"]
        if not isinstance(v, (int, float)) or g["key_unit_hint"] != "percent":
            continue
        tot += 1
        want = ["%g" % (abs(v) * 100), "%g" % (abs(v) * 200), "%g" % (abs(v) * 300)]
        hit = sum(1 for w in want if re.search(r"(?<![\d.])" + re.escape(w) + r"(?![\d])", desc))
        if hit == 3:
            ok += 1
        else:
            misses.append((t["row_id"], g["display_key"], want, hit))
check(tot > 0 and ok == tot,
      "%d/%d percent gains print exactly value*1/value*2/value*3 in their description" % (ok, tot))
if misses:
    print("    misses:", misses[:6])

print("\n### row line numbers (source evidence)")
needle = re.compile(r'^\s*"Name": "(\d+)"')
row_lines = {}
with open(SPELL, "r", encoding="utf-8-sig", errors="replace") as fh:
    for lineno, line in enumerate(fh, 1):
        m = needle.match(line)
        if m and m.group(1) not in row_lines:
            row_lines[m.group(1)] = lineno
print("  resolved %d/%d row start lines; first=%s last=%s" % (
    len(row_lines), len(src), min(row_lines.values()) if row_lines else "-",
    max(row_lines.values()) if row_lines else "-"))
check(len(row_lines) >= 100, "found start lines for most rows")

p = os.path.join(HERE, "talents_stats.json")
stats = load(p)
stats.setdefault("evidence", {}).setdefault("spell_table", {})["row_lines"] = row_lines
stats["verification"] = {
    "verified_at_script": "verify_outputs.py",
    "checks_failed": fails,
    "rows_checked": len(T),
    "scaling_check": {"percent_gains_checked": tot, "all_three_levels_matched": ok},
}
with open(p, "w", encoding="utf-8", newline="\n") as fh:
    json.dump(stats, fh, ensure_ascii=False, indent=2)
    fh.write("\n")

print("\n### script_driven rows: flag evidence")
both = sum(1 for t in T if not t["gains"] and (t["flags"]["have_script"] or t["flags"]["only_script"]))
print("  rows without gains: %d; of those, have_script||only_script: %d" % (S["rows_without_gains"], both))
only = sum(1 for t in T if t["flags"]["only_script"])
print("  only_script true rows: %d" % only)

print("\n%s  (%d checks failed)" % ("ALL CHECKS PASSED" if not fails else "FAILURES PRESENT", len(fails)))
sys.exit(1 if fails else 0)
