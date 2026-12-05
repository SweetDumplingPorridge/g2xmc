"""Emits the markdown tables used by TALENTS-REPORT.md (no hand transcription)."""
import json
import os
from collections import Counter, OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
d = json.load(open(os.path.join(HERE, "talents_decoded.json"), encoding="utf-8"))
e = json.load(open(os.path.join(HERE, "talent_enums.json"), encoding="utf-8"))
T = d["talents"]
S = d["summary"]
out = []

# ---- table 1: layer x class grid
cls = ["01_special", "02_battle", "03_survival", "04_support"]
grid = Counter((t["class"]["key"], t["layer"]["value"]) for t in T)
out.append("| 层 spill_floor | special | battle | survival | support |")
out.append("|---|---|---|---|---|")
for L in range(1, 12):
    out.append("| %d | %s | %s | %s | %s |" % (
        L, *[(("%d" % grid[(c, L)]) if grid[(c, L)] else "—") for c in cls]))
out.append("| **合计** | **%d** | **%d** | **%d** | **%d** |" % tuple(
    sum(grid[(c, L)] for L in range(1, 12)) for c in cls))

# ---- table 2: gain families -> mod concept
FAM = OrderedDict([
    ("s01", "移动速度/瞄准移速/蹲伏移速"), ("s02", "坠落伤害"), ("s03", "生命上限与生命防御"),
    ("s04", "护甲上限/护甲防御/护甲覆盖"), ("s05", "护盾上限/护盾防御/护盾回复延迟"),
    ("s06", "耐力上限/回复/消耗"), ("s07", "忍痛(resistence)与防御"), ("s08", "闪避"),
    ("s09", "换弹时间"), ("s10", "切枪时间"), ("s11", "射击散布/后坐/射速延迟"),
    ("s12", "射程/枪械伤害/暴击/暴击伤害"), ("s13", "近战伤害/消耗/暴击/攻速/翻滚"),
    ("s14", "背刺伤害"), ("s15", "绷带冷却与治疗量"), ("s16", "经济：掉落/商店价格/建材价格/科研点"),
    ("s17", "背包容量"), ("s18", "技能伤害/技能CD(含U技能)"), ("s19", "弹药/食物回复"),
    ("s20", "自制子弹速率"), ("s21", "枪声/蹲伏噪音/隐蔽"),
])
used = Counter(g["display_key"] for t in T for g in t["gains"])
def fam_of(k):
    k = k.strip()
    low = k.lower().replace("s_", "s")
    import re
    m = re.match(r"^s?0?(\d{1,2})", low)
    if k.startswith("04_"):
        return "s04"
    return ("s%02d" % int(m.group(1))) if m else "?"
groups = OrderedDict()
for k, n in used.most_common():
    groups.setdefault(fam_of(k), []).append((k, n))
out.append("")
out.append("| 族 | 游戏内含义(由 key 与中文描述确认) | 用到的 key |")
out.append("|---|---|---|")
for fam, label in FAM.items():
    keys = groups.get(fam, [])
    if not keys:
        continue
    out.append("| %s | %s | %s |" % (fam.upper(), label,
               "<br>".join("`%s`×%d" % (k, n) for k, n in keys)))
leftover = [f for f in groups if f not in FAM]
for fam in leftover:
    out.append("| %s | (未归类) | %s |" % (fam.upper(),
               "<br>".join("`%s`×%d" % (k, n) for k, n in groups[fam])))

# ---- table 3: prereq chains
out.append("")
out.append("| 行 row_id | 名称 | 需要前置 row_id | 前置等级 | 层 | max_Lv |")
out.append("|---|---|---|---|---|---|")
for t in T:
    if t["prerequisite"]:
        pre = next((x for x in T if x["row_id"] == t["prerequisite"]["row_id"]), None)
        out.append("| %s | %s | %s (%s) | %d | %d | %d |" % (
            t["row_id"], t["display"]["name"], t["prerequisite"]["row_id"],
            pre["display"]["name"] if pre else "?", t["prerequisite"]["required_level"],
            t["layer"]["value"], t["max_level"]))

# ---- table 4: enum key summary
out.append("")
out.append("| 枚举 | 条目 | 有 DisplayNameMap | 缺口 |")
out.append("|---|---|---|---|")
for name in ("spell_gain_type_Enum", "spell_class_Enum", "01_character_type_Enum"):
    r = e["enums"][name]
    out.append("| `%s` | %d | %d | %s |" % (
        name, r["entry_count"], len(r["name_to_display_key"]),
        "`" + "`,`".join(r["names_without_display_key"]) + "`" if r["names_without_display_key"] else "无"))

print("\n".join(out))
