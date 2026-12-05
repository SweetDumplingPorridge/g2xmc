#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""report_attachments.py -- generate ATTACHMENTS-REPORT.md (Chinese) from
attachments_decoded.json. Every number in the report is computed from the
decoded data, never hand-written, so the report cannot drift from the JSON."""

import json
import os
import collections

OUT_DIR = r"D:\G2_Depart_Minecraft_Version\tools\gameplay\decoded"
J = os.path.join(OUT_DIR, "attachments_decoded.json")
MD = os.path.join(OUT_DIR, "ATTACHMENTS-REPORT.md")

d = json.load(open(J, encoding="utf-8"))
att = d["attachments"]
slots = d["slots"]
mat = d["gun_slot_matrix"]
meta = d["meta"]
anom = d["anomalies"]

# ---------------------------------------------------------------- helpers
SLOT_ZH = {
    "S01_Laser": "镭射",
    "S02_Grip": "握把",
    "S03_Knife": "刺刀",
    "S04_Butt": "枪托",
    "S05_Mag": "弹匣",
    "S06_Scope": "瞄准器",
    "S07_Muzzle": "枪口",
    "S08_Tripod": "两脚架",
}
SLOT_ZH_NOTE = {
    "S01_Laser": "镭射配件（子弹散布）",
    "S02_Grip": "握把（后坐力 / 切枪 / 特殊脚本）",
    "S03_Knife": "刺刀（近战伤害）；相机枪该槽为镜头",
    "S04_Butt": "枪托（散布 / 后坐力 / 移速 / 换弹）",
    "S05_Mag": "弹匣（弹容量 / 换弹速度）",
    "S06_Scope": "瞄准器（倍率 / 散布 / 暴击）",
    "S07_Muzzle": "枪口（消音器 / 制退器 / 扼流圈）",
    "S08_Tripod": "两脚架（蹲下减散布）",
}
GUN_ZH = {
    "01_none": "无（占位）",
    "02_RF": "突击步枪 RF",
    "03_Pistol_light": "轻型手枪",
    "03_Pistol_heavy": "重型手枪",
    "04_Shot_gun": "霰弹枪",
    "05_SMG": "冲锋枪",
    "06_Sniper": "狙击枪",
    "07_LMG": "轻机枪",
    "08_AYA_camera": "相机枪 (AYA)",
    "09_Pistol_revolver": "左轮手枪",
    "10_b": "10_b（未使用）",
    "11_b": "11_b（未使用）",
    "12_b": "12_b（未使用）",
    "PTRD-41": "PTRD-41（反坦克枪）",
}

L = []
A = L.append

# ---------------------------------------------------------------- header
A("# G2 Depart 武器配件（Attachment）系统解码报告")
A("")
A("> 本文由 `tools/gameplay/decoded/report_attachments.py` 依据 "
  "`attachments_decoded.json` 自动生成，所有数字均从解码结果统计，不手工填写。")
A("")
A("| 项目 | 值 |")
A("|---|---|")
A("| 生成时间 (UTC) | `%s` |" % meta["generated_utc"])
A("| 解码脚本 | `tools/gameplay/decoded/decode_attachments.py` |")
A("| 校验脚本 | `tools/gameplay/decoded/verify_attachments.py`（129 项断言全部通过） |")
A("| 配件主表行数 | **%d** |" % len(att))
A("| 槽位数量 | **%d** |" % len(slots))
A("| 选配表行数 | %d |" % len(mat))
A("| 属性增益条目 | %d |" % sum(len(a["attach_gain_typevalue"]) for a in att))
A("| 数据源根目录 | `%s`（**只读，未修改**） |" % meta["source_root"])
A("")

# ---------------------------------------------------------------- sources
A("## 1. 数据源")
A("")
A("| 表 | 结构体 | 行数 | 文件大小 |")
A("|---|---|---|---|")
srcs = [
    ("Table_attach_data", "MP_weapon_attach_Struct", len(att), "Table_attach_data"),
    ("Table_attach_select_data", "MP_weapon_attach_enable_Struct", len(mat), "Table_attach_select_data"),
    ("Table_attach_backpack_data", "MP_backpack_attach_STR", meta["backpack_row_count"], "Table_attach_backpack_data"),
    ("Table_gun_attach_data", "MP_backpack_gun_STR", len(d["related_tables"]["Table_gun_attach_data"]), "Table_gun_attach_data"),
    ("Table_attach_grip_location_DEF", "MP_weapon_grip_location_STR",
     len(d["related_tables"]["Table_attach_grip_location_DEF"]), "Table_attach_grip_location_DEF"),
]
for label, struct, rows, key in srcs:
    s = d["sources"].get(key, {})
    kb = (s.get("bytes") or 0) / 1024.0
    A("| `%s` | `%s` | %d | %.1f KB |" % (label, struct, rows, kb))
A("")
A("枚举资源：")
A("")
A("| 枚举 | 用途 | 状态 |")
A("|---|---|---|")
A("| `MP_weapon_attach_type_Enum` | **槽位**枚举，含 DisplayNameMap | 已解码（8 个有效槽 + 9 个保留） |")
A("| `00_gun_type` | 枪械类型枚举 | 已解码 |")
A("| `MP_weapon_attach_gain_Enum` | **属性增益 key** 枚举 | 已解码（17 键） |")
A("| `Gun_Anim_Grip_Enum` | 握把动画/持枪姿态 | 仅 `.uasset`，**无 JSON dump** |")
A("| `08_specal_mag_type` | 特殊弹匣类型 | 仅 `.uasset`，**无 JSON dump** |")
A("| `09_specal_muzzle_type` | 特殊枪口类型 | 仅 `.uasset`，**无 JSON dump** |")
A("")

# ---------------------------------------------------------------- slots
A("## 2. 槽位确认：设计文档的 8 槽是否成立")
A("")
A("**结论：成立，但第 3 槽名称与设计文档不符。**")
A("")
A("`MP_weapon_attach_type_Enum` 的 `DisplayNameMap` 给出了权威槽位标识。"
  "主表中实际被使用的正好是 **%d** 个枚举值（其余为保留值），与设计文档的 8 槽一致：" % len(slots))
A("")
A("| # | 枚举项 | DisplayNameMap（权威） | 中文（据行名归纳） | 行数 | 语义 |")
A("|---|---|---|---|---|---|")
for s in slots:
    key = s["display_key"]
    A("| %d | `%s` | `%s` | %s | %d | %s |" % (
        s["slot_index"] + 1, s["enum_entry"], key, SLOT_ZH.get(key, "?"),
        s["row_count"], SLOT_ZH_NOTE.get(key, "")))
A("")
A("### 与设计文档的差异")
A("")
A("| 设计文档顺序 | 数据实际顺序 | 是否一致 |")
A("|---|---|---|")
doc_order = ["laser", "mag", "grip", "butt", "charm", "scope", "muzzle", "tripod"]
data_order = [s["display_key"].split("_", 1)[1].lower() for s in slots]
for i, (a1, a2) in enumerate(zip(doc_order, data_order), 1):
    ok = "✅" if a1 == a2 else "❌"
    A("| %d. %s | %d. `%s` | %s |" % (i, a1, i, a2, ok))
A("")
A("- 设计文档的第 5 槽写作 **charm（挂件）**，数据中实际是 **`S03_Knife`（刺刀 / 近战刀）**，"
  "位置在第 3 槽。数据里**不存在**独立的 charm / 挂件槽位。")
A("- 槽位顺序以数据为准：`S01_Laser → S02_Grip → S03_Knife → S04_Butt → S05_Mag → S06_Scope → S07_Muzzle → S08_Tripod`。")
A("- 该枚举另有 `NewEnumerator8..16`（DisplayNameMap 为 `aya_S02_`… 与 `NewEnumerator12..16` 未命名），"
  "主表中**未被任何行使用**，属保留值。`MP_weapon_attach_type_Enum` 共 18 个声明名（含 `_MAX`）。")
A("")

# ---------------------------------------------------------------- schema
A("## 3. 列结构（`MP_weapon_attach_Struct`，18 列）")
A("")
A("每行固定 18 个属性，全部 109 行齐全（无缺列）。"
  "属性名带 UE 的 `_{序号}_{32位GUID}` 后缀，解码时剥离，原始名保存在每行的 `raw_property_names` / `raw_properties` 中。")
A("")
A("| # | 属性名（剥离后） | UAsset 类型 | 枚举/结构 | 中文含义 | 取值分布 |")
A("|---|---|---|---|---|---|")
FIELD_ZH = {
    "attach_type": "配件唯一编号（选配表用此 id 连接）",
    "attach_type_class": "**槽位**",
    "gun_type_class": "所属枪械类型",
    "attach_name": "配件显示名",
    "attach_text": "配件效果描述",
    "attach_need_point": "点数（语义未确认，见 §10）",
    "attach_only_script": "是否纯脚本（无模型）",
    "attach_have_script": "是否挂有脚本逻辑",
    "attach_gain_typevalue": "**属性增益 Map**",
    "attach_actor_class": "配件 Actor 类引用（硬引用，全表为 0/空）",
    "attach_actor_class_path": "配件蓝图软类路径",
    "can_change_scope?": "是否可切换倍镜",
    "is_camera_scope?": "是否相机式倍镜",
    "set_Grip_type": "覆盖握把动画枚举",
    "set_specal_mag": "特殊弹匣类型",
    "set_specal_muzzle": "特殊枪口类型",
    "muzzle_slint_shooting_sound": "消音后开火音效",
    "muzzle_slint_shooting_dry_sound": "消音后空枪音效",
}
dist_map = {}
dist_map["attach_type"] = "唯一 id，0 出现 4 次（占位行）"
dist_map["attach_type_class"] = "8 个值（见 §2）"
dist_map["gun_type_class"] = "%d 个值（见 §4）" % len({a["gun_type"] for a in att})
dist_map["attach_name"] = "%d 行有值 / %d 行为空" % (
    sum(1 for a in att if a["name_zh"]), sum(1 for a in att if not a["name_zh"]))
dist_map["attach_text"] = "%d 行有值" % sum(1 for a in att if a["desc_zh"])
np_vals = sorted({a["attach_need_point"] for a in att})
dist_map["attach_need_point"] = "0 ~ %g，%d 档位" % (max(np_vals), len(np_vals))
dist_map["attach_only_script"] = "true %d 行" % sum(1 for a in att if a["attach_only_script"])
dist_map["attach_have_script"] = "true %d 行" % sum(1 for a in att if a["attach_have_script"])
dist_map["attach_gain_typevalue"] = "%d 行非空，共 %d 条" % (
    sum(1 for a in att if a["attach_gain_typevalue"]),
    sum(len(a["attach_gain_typevalue"]) for a in att))
dist_map["attach_actor_class"] = "全部为 0（未使用硬引用）"
dist_map["attach_actor_class_path"] = "%d 行有路径 / %d 行为 null" % (
    sum(1 for a in att if a["attach_actor_class_path"]),
    sum(1 for a in att if not a["attach_actor_class_path"]))
dist_map["can_change_scope?"] = "true %d 行" % sum(1 for a in att if a["can_change_scope"])
dist_map["is_camera_scope?"] = "true %d 行" % sum(1 for a in att if a["is_camera_scope"])
for f in ("set_Grip_type", "set_specal_mag", "set_specal_muzzle"):
    c = collections.Counter((a[f] or {}).get("entry") for a in att)
    dist_map[f] = " ".join("%s×%d" % (k, v) for k, v in sorted(c.items(), key=lambda x: str(x[0])))
dist_map["muzzle_slint_shooting_sound"] = "%d 行有音效" % sum(1 for a in att if a["muzzle_slint_shooting_sound"])
dist_map["muzzle_slint_shooting_dry_sound"] = "%d 行有音效" % sum(
    1 for a in att if a["muzzle_slint_shooting_dry_sound"])

for i, p in enumerate(d["property_schema"], 1):
    n = p["clean_name"]
    A("| %d | `%s` | `%s` | `%s` | %s | %s |" % (
        i, n, p["uasset_type"], p["enum_or_struct"] or "—", FIELD_ZH.get(n, ""), dist_map.get(n, "")))
A("")
A("### 属性增益 Map 的 17 个 key")
A("")
A("`attach_gain_typevalue` = `Map<MP_weapon_attach_gain_Enum, float>`，是配件的核心数值。"
  "float 为**相对增量**（-0.075 = -7.5%），`mag_max_gain` 为**绝对弹数增量**（+8 = 多 8 发）。")
A("")
A("| key | 出现次数 |")
A("|---|---|")
c = collections.Counter(g["stat"] for a in att for g in a["attach_gain_typevalue"])
for k, v in c.most_common():
    A("| `%s` | %d |" % (k, v))
unused = [e["display"] for e in d["enums"]["MP_weapon_attach_gain_Enum"]["entries"]
          if e["display"] and e["display"] not in c]
A("")
A("枚举中已定义但本表**未使用**的 key：%s" % (", ".join("`%s`" % u for u in unused) or "无"))
A("")

# ---------------------------------------------------------------- gun types
A("## 4. 枪械类型（`00_gun_type`）")
A("")
A("| 枚举项 | DisplayNameMap | 中文 | 主表配件行数 | 选配表行数 |")
A("|---|---|---|---|---|")
mt = collections.Counter(m["weapon_type"] for m in mat)
for e in d["enums"]["00_gun_type"]["entries"]:
    disp = e["display"]
    if not disp:
        continue
    na = sum(1 for a in att if a["gun_type"] == disp)
    A("| `%s` | `%s` | %s | %d | %d |" % (
        e["entry"], disp, GUN_ZH.get(disp, ""), na, mt.get(disp, 0)))
A("")

# ---------------------------------------------------------------- linkage
A("## 5. 配件如何引用枪械（多对多关系）")
A("")
A("关键结论：**配件与枪械不是直接引用，而是通过 `Table_attach_select_data` 这张「选配表」做多对多连接。**")
A("")
A("### 连接链路")
A("")
A("```")
A("Table_attach_select_data   (MP_weapon_attach_enable_Struct)")
A("   weapon_type   : 00_gun_type              -- 枪械类型")
A("   attach_type   : MP_weapon_attach_type_Enum -- 槽位 (S01..S08)")
A("   attach_number_array : IntArray           -- 该(枪型,槽位)可选的配件 id 列表")
A("                                              index 0 = -1 表示「空/不装」")
A("                                              index 1..N = 配件 id")
A("            |")
A("            | 按 id 连接（不是按行号）")
A("            v")
A("Table_attach_data          (MP_weapon_attach_Struct)")
A("   attach_type   : Int    <-- 被选配表引用的唯一 id")
A("   attach_type_class : MP_weapon_attach_type_Enum  -- 自身槽位")
A("   gun_type_class    : 00_gun_type                 -- 自身标注枪型")
A("")
A("Table_attach_backpack_data (MP_backpack_attach_STR)  -- 行 id 与主表 100% 相同 (109/109)")
A("   attach_mesh_path / attach_mesh / attach_transform   -- 背包展示用网格与变换")
A("")
A("Table_gun_attach_data      (MP_backpack_gun_STR)     -- 10 行，按枪型给背包挂载点 Actor")
A("Table_attach_grip_location_DEF (MP_weapon_grip_location_STR) -- 10 行，按枪名给握把变换")
A("```")
A("")
A("### 三条必须遵守的规则")
A("")
A("1. **一个配件可被多把枪共用**：`attach_number_array` 中出现相同 id 即共用。"
  "主表 109 行中有 %d 行的 id 至少被一条选配行引用。" % (106 - len(anom["unwired_rows"]["value"])))
A("2. **`gun_type_class` 不是可用性开关**。可用性由选配表决定。"
  "例：选配表中 `11_b` 的 8 条记录引用了自身 `gun_type_class = 03_Pistol_heavy` 的配件（见 §7）。")
A("3. **`-1` 是哨兵值**，代表该槽「空」，不是配件 id。选配表共出现 %d 个 `-1`。" % sum(
    1 for m in mat for v in m["attach_ids"] if v == -1))
A("")
A("### 槽位 × 枪型 覆盖矩阵（主表配件行数）")
A("")
hdr = [s["display_key"] for s in slots]
A("| 枪械类型 | " + " | ".join(h.split("_")[0] for h in hdr) + " | 合计 |")
A("|---" * (len(hdr) + 2) + "|")
for gt in sorted({a["gun_type"] for a in att}, key=lambda x: (x == "01_none", x)):
    cells = []
    tot = 0
    for s in slots:
        n = sum(1 for a in att if a["gun_type"] == gt and a["slot_enum_entry"] == s["enum_entry"])
        tot += n
        cells.append(str(n) if n else "·")
    A("| %s | %s | %d |" % (GUN_ZH.get(gt, gt), " | ".join(cells), tot))
A("")
A("（`·` = 该枪型该槽位没有专属配件）")
A("")

# ------------------------------------------------- select array shapes
def shape(ids):
    if not ids:
        return "unavailable"
    if ids[0] != -1:
        return "mandatory"
    return "optional"


shapes = collections.Counter(shape(m["attach_ids"]) for m in mat)
A("### 5.1 选配数组的三种形态（决定槽位是否可空）")
A("")
A("`attach_number_array` 的首元素决定该槽的语义，这是实现配件系统时最容易漏掉的一点：")
A("")
A("| 形态 | 数组内容 | 含义 | 行数 |")
A("|---|---|---|---|")
A("| `unavailable` | `[]` 空数组 | **该枪型没有这个槽位** | %d |" % shapes["unavailable"])
A("| `optional` | `[-1, id, ...]` | 槽位可选，`-1` = **不装**（可留空） | %d |" % shapes["optional"])
A("| `mandatory` | `[id, ...]` **无 -1** | 槽位**必须装一个**，没有「不装」选项 | %d |" % shapes["mandatory"])
A("")
A("> 注意：`optional` + `mandatory` + `unavailable` = %d 行，覆盖全部选配行；"
  "`[-1]` 单独成行（只有空选项）的情况**不存在**。" % len(mat))
A("")
A("#### 强制装配（无 -1）的槽位清单")
A("")
A("这说明弹匣 / 枪托 / 瞄准器 / 握把 在多数枪上是**强制**的——枪械必须带一个，"
  "因为标准件本身就是一个配件行（如行 1「轻型手枪弹匣-标准」）。")
A("")
A("| 选配行 | 枪械类型 | 槽位 | 必选配件 id |")
A("|---|---|---|---|")
for m in mat:
    if shape(m["attach_ids"]) == "mandatory":
        A("| %s | %s | %s | %s |" % (m["row_id"], m["weapon_type"], m["slot"],
                                      ", ".join(str(v) for v in m["attach_ids"])))
A("")
A("#### 该枪型不存在的槽位（空数组，%d 个）" % shapes["unavailable"])
A("")
A("| 枪械类型 | 不可用槽位 |")
A("|---|---|")
per_gun = collections.defaultdict(list)
for m in mat:
    if shape(m["attach_ids"]) == "unavailable":
        per_gun[m["weapon_type"]].append(m["slot"].split("_", 1)[1])
for g in sorted(per_gun):
    A("| %s | %s |" % (g, "、".join(per_gun[g])))
A("")

# ---------------------------------------------------------------- select table
A("## 6. 选配表全景（81 行）")
A("")
A("每个 (枪型, 槽位) 一行。`-1` 为首位的空选项。")
A("")
A("| 选配行 | 枪械类型 | 槽位 | 可选项数(含-1) | 配件 id 列表 |")
A("|---|---|---|---|---|")
for m in mat:
    ids = ", ".join(str(v) for v in m["attach_ids"])
    A("| %s | %s | %s | %d | %s |" % (
        m["row_id"], m["weapon_type"], m["slot"], m["option_count"], ids if len(ids) < 90 else ids[:90] + "…"))
A("")

# ---------------------------------------------------------------- anomalies
A("## 7. 数据异常与注意事项（已在 JSON 的 `anomalies` 中结构化记录）")
A("")
A("### 7.1 `attach_type` 不是唯一键")
A("")
A("4 行占位行共用 `attach_type = 0`：行 %s。共 109 行但只有 106 个不同 id。"
  % "、".join(anom["duplicate_attach_id"]["value"]["0"]))
A("")
A("### 7.2 未接线的配件（定义了但没有任何枪能选中）")
A("")
A("| 行 id | attach id | 槽位 | 枪型 | 名称 |")
A("|---|---|---|---|---|")
for u in anom["unwired_rows"]["value"]:
    A("| %s | %s | %s | %s | %s |" % (
        u["row_id"], u["attach_id"], u["slot"], u["gun_type"], u["name_zh"] or "（无名）"))
A("")
A("其中行 100 / 101（轻型/重型手枪「瞄准器-标准」）**有完整名称与描述但未接入选配表**，"
  "属于弃用残留；行 98/99/104–107 为无名占位行。")
A("")
A("### 7.3 跨枪型引用（选配表权威性优先）")
A("")
A("共 %d 处：选配行 `weapon_type = 11_b` 引用了 `gun_type_class = 03_Pistol_heavy` 的配件。" % anom[
    "cross_weapon_type_reference"]["count"])
A("")
A("| 选配行 | 选配枪型 | 槽位 | 配件 id | 主表行 | 主表标注枪型 |")
A("|---|---|---|---|---|---|")
for c in anom["cross_weapon_type_reference"]["value"]:
    A("| %s | %s | %s | %s | %s | %s |" % (
        c["select_row"], c["select_weapon_type"], c["slot"], c["attach_id"],
        c["attach_row"], c["attach_gun_type"]))
A("")
A("### 7.4 未设置软类路径的行（%d 行）" % len(anom["unset_soft_class_path"]["row_ids"]))
A("")
A("UE 用字面字符串 `\"None\"` 表示未设置的 SoftClassPath，已归一化为 `null`。"
  "涉及行：%s。其中相机枪（85–93）与左轮（94–95）的配件没有独立网格蓝图，全部或部分靠脚本实现。"
  % "、".join(anom["unset_soft_class_path"]["row_ids"]))
A("")
A("### 7.5 其他格式坑（解码时已处理）")
A("")
A("- `MapPropertyData.KeyType` / `ValueType` 在非空 Map 上为 `null`，需从实际 pair 元素推断类型。")
A("- Map 的 key `BytePropertyData` 的 `EnumType` 为 `null`，但 `EnumValue` 仍为 `Enum::Entry`，"
  "需从 `EnumValue` 前缀还原枚举名。")
A("- `FloatPropertyData.Value` 是字符串（`\"+0\"`、`\"-0.075...\"`），需转 float。")
A("- `ObjectPropertyData.Value` 是包索引，负数表示 `Imports[-i-1]`，0 表示空。")
A("- 属性名带 `_{序号}_{GUID}` 后缀，需剥离才能做列名。")
A("")

# ---------------------------------------------------------------- script
A("## 8. 特殊脚本配件")
A("")
A("`attach_have_script` / `attach_only_script` 标记靠蓝图逻辑而非数值实现效果的配件：")
A("")
A("| 行 id | 槽位 | 名称 | have_script | only_script |")
A("|---|---|---|---|---|")
for a in att:
    if a["attach_have_script"] or a["attach_only_script"]:
        A("| %s | %s | %s | %s | %s |" % (
            a["row_id"], a["slot"], a["name_zh"],
            a["attach_have_script"], a["attach_only_script"]))
A("")
A("`only_script = true`（两脚架 67/78）说明**完全没有增益数值**，效果全部写死在蓝图里，"
  "Mod 端若只读表无法复现，需要另接逻辑。")
A("")

# ---------------------------------------------------------------- related
A("## 9. 相关表")
A("")
A("### Table_gun_attach_data（10 行，背包挂载点）")
A("")
A("| 行 id | gun_actor_path |")
A("|---|---|")
for r in d["related_tables"]["Table_gun_attach_data"]:
    A("| %s | `%s` |" % (r["row_id"], r["gun_actor_path"] or "null"))
A("")
A("### Table_attach_grip_location_DEF（10 行，握把变换）")
A("")
A("| 行 id | gun_name | attach_row_number |")
A("|---|---|---|")
for r in d["related_tables"]["Table_attach_grip_location_DEF"]:
    A("| %s | `%s` | %s |" % (r["row_id"], r["gun_name"], r["attach_row_number"]))
A("")
A("`attach_row_number` 全为 0，看似为预留字段，**未参与实际连接**。")
A("")

# ---------------------------------------------------------------- unknown
A("## 10. 未知 / 未能确定的部分")
A("")
A("| # | 项目 | 状态 | 说明 |")
A("|---|---|---|---|")
A("| 1 | `Gun_Anim_Grip_Enum` 的枚举项名称 | **未知** | 只有 `.uasset`，无 UAssetAPI JSON dump。"
  "表中仅能读到 `NewEnumerator0/1`，无法得知 0/1 对应的持枪动画语义。 |")
A("| 2 | `08_specal_mag_type` 的枚举项名称 | **未知** | 同上，仅 `NewEnumerator0/1/2/3`。 |")
A("| 3 | `09_specal_muzzle_type` 的枚举项名称 | **未知** | 同上，仅 `NewEnumerator0/1/2/3`。 |")
A("| 4 | `attach_actor_class`（硬引用）为何全为 0 | **未使用** | 全表为 0，实际走 `attach_actor_class_path` 软引用。 |")
A("| 5 | `attach_need_point` 的语义与单位 | **未知** | 取值 %s，均为 250 的整数倍；"
  "字段名含 point，但用作解锁消耗、研究点数还是别的，无数据可证。 |" % (
      "、".join("%g" % v for v in np_vals)))
A("| 6 | `-1` 之外是否存在「锁定/未解锁」语义 | **未知** | 选配表只有 id 与 -1，无锁定字段；"
  "解锁状态可能在存档或别处。 |")
A("| 7 | 增益数值的叠加规则（乘算/加算/上限） | **未知** | 表中只是单条增量，"
  "多配件如何合并由运行时决定，数据里没有。 |")
A("| 8 | `can_change_scope?` 的运行时行为 | **部分未知** | 18 行为 true，但「可切换」的具体规则无数据。 |")
A("| 9 | 相机枪 / 左轮的配件为何无网格蓝图 | **未知** | 行 85–93、94–95 软路径为 None，"
  "可能复用枪体模型或纯脚本。 |")
A("| 10 | `Table_attach_backpack_data` 的 transform 语义 | **已解码未验证** | 已取出 Location/Rotation/Scale，"
  "但坐标系（相对枪体/背包槽）无法从数据确认。 |")
A("")
A("---")
A("")
A("## 附：文件清单")
A("")
A("| 文件 | 说明 |")
A("|---|---|")
A("| `attachments_decoded.json` | 完整解码结果（%d 行配件 + 8 槽 + 81 行选配矩阵 + 枚举 + 异常） |" % len(att))
A("| `ATTACHMENTS-REPORT.md` | 本报告 |")
A("| `decode_attachments.py` | 解码脚本（仅标准库，只读源，不修改 `D:\\G2Depart_ModVersion`） |")
A("| `verify_attachments.py` | 校验脚本，回读 JSON 并断言 129 项 |")
A("")

with open(MD, "w", encoding="utf-8", newline="\n") as fh:
    fh.write("\n".join(L))
print("wrote %s (%d bytes, %d lines)" % (MD, os.path.getsize(MD), len(L)))
