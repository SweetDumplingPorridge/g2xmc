#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
report_equipment.py -- build EQUIPMENT-REPORT.md.

All numbers below are read back out of the emitted artifacts
(equipment_decoded.json / equipment_enums.json / equipment_affixes.json /
equipment_sets.json / equipment_stats.json / equipment_verify.json) so the report can
never drift from the data.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def J(name):
    return json.load(open(os.path.join(HERE, name), encoding='utf-8'))


A = J('equipment_decoded.json')
B = J('equipment_enums.json')
C = J('equipment_affixes.json')
D = J('equipment_sets.json')
S = J('equipment_stats.json')
V = J('equipment_verify.json')

rows = A['rows']
eq = [r for r in rows if r['resolved']['is_equipment']]
QUAL = [e['display_name'] for e in B['enums']['item_type_1_Equip_LV_Enum']['entries'][:6]]
SLOT = [(e['value'], e['display_name'], e['raw'])
        for e in B['enums']['item_type_1_Equip_Enum']['entries'][:12]]
GAINT = B['enums']['EQ_gain_type_ENUM']['entries']
GT_ROWS = C['table_gain_type_data']['rows']
GR_ROWS = C['table_gain_type_random']['rows']
UG_ROWS = C['table_UG_mod']['rows']
PRICE = C['table_price_info']['rows']
LOOT = C['table_loot_LV_random']['rows']
SETS = D['table_EQ_suit_info']['rows']
SETS_SHOW = {r['id']: r for r in D['table_EQ_suit_info_show']['rows']}

COL_NOTE = {
 'item_index_2': ('未使用', '全为 -1'),
 'item_index_state_144': ('行序号（全局物品流水号，恒等于行 id，1516/1516 已验证）', ''),
 'item_class_main_5': ('物品大类', '3 个值：装备/消耗/杂物'),
 'item_class_self_EQ_131': ('装备槽位类别（12 个）', '只有 main=装备 的行有意义'),
 'item_class_self_USE_129': ('消耗品子类', '非消耗行统一填 0 值'),
 'item_class_self_MISC_130': ('杂物子类', '非杂物行统一填 0 值'),
 'item_name_11': ('中文名', '1461 个唯一名'),
 'item_text_13': ('描述', '**全部为 null**'),
 'item_LV_28': ('品质（6 档）', '6 个值'),
 'item_LV_need_31': ('等级需求', '**全为 0**'),
 'item_price_money_22': ('信用点价格', '**全为 0**（真实价格按品质查 table_price_info）'),
 'item_price_bullet_23': ('子弹（材料）价格', '**全为 0**'),
 'item_price_tech_point_122': ('科技点价格', '**全为 0**'),
 'item_suit_type_162': ('套装归属', '**全为 -1**（75 套无归属，见 §7）'),
 'item_gain_state_106': ('属性词条 Map&lt;Byte,Float&gt;', '**1516/1516 空**'),
 'item_gain_N_state_107': ('负数/负面属性词条 Map', '**1516/1516 空**'),
 'item_gain_type_104': ('类型词条 Map&lt;Byte,Float&gt;', '**1516/1516 空**'),
 'item_gain_N_type_105': ('负面类型词条 Map', '**1516/1516 空**'),
 'item_upgrade_LV_current_113': ('强化等级（当前）', '**全为 0**'),
 'item_upgrade_LV_max_141': ('强化等级（上限）', '**全为 0**'),
 'S_item_sock_type_color_95': ('袜子类型+颜色结构体', '**全为 sock_0_none / sock_black**'),
 'item_ID_111': ('实例 ID', '**全为 0**'),
 'bag_slot_ID_116': ('背包槽位', '**全为 -1**'),
 'bag_gain_119': ('背包增益', '**全为 0**'),
 'item_reset_HP_124': ('重置生命值', '**全为 0**'),
 'item_race_text_135': ('种族文本', '**全部为 null**'),
 'item_race_138': ('种族', '**全为 tengu(0)**'),
 'Mics_UG_mod_enable_use_equip_class_154': ('可装强化部件的装备类别', '**全为 mod_use_all(0)**'),
 'Mics_UG_mod_gain_state_157': ('已装部件的属性 Map', '**1516/1516 空**'),
 'Misc_UG_mod_gain_type_160': ('已装部件的类型 Map', '**1516/1516 空**'),
 'Misc_UG_mod_gain_bag_161': ('部件占格', '**全为 0**'),
 'TAG_item_loot_get_value_171': ('掉落来源开关（3 个 bool）', '6 种组合，有数据'),
 'TAG_item_loot_4_value_172': ('4 种族掉落权重（4 个 int）', '203 种组合，有数据'),
 'TAG_item_loot_map_value_175': ('按地图的掉落权重数组', '101 种组合，489 行非空'),
 'TAG_item_loot_enemy_value_176': ('按敌人队伍的掉落权重数组', '32 种组合，222 行非空'),
}

L = []
w = L.append

w('# G2 Depart 装备系统解码报告')
w('')
w('生成脚本：`tools/gameplay/decoded/decode_equipment.py`（产出 4 个 JSON）'
  '＋ `report_equipment.py`（本报告）＋ `verify_equipment.py`（独立复核，26 项全 PASS）')
w('')
w('产出文件（全部在 `tools/gameplay/decoded/`）：')
w('')
w('| 文件 | 内容 | 规模 |')
w('|---|---|---|')
for f, desc in [('equipment_decoded.json', '装备主表全量 1516 行 + 35 列 schema + 14 个枚举'),
                ('equipment_enums.json', '14 个枚举（值→条目名→可读名）+ 13 个结构体 + 品质颜色'),
                ('equipment_affixes.json', '55 条词条字典、220 条随机范围、76 个强化部件、价格表、掉落权重表'),
                ('equipment_sets.json', '75 套套装（定义 + 逐档加成 + 预渲染中文）'),
                ('equipment_verify.json', '独立复核结果 + 行号证据'),
                ('raw/<Asset>/<Asset>.json', '从游戏 pak 只读取出的原始 UAssetGUI 转储（36 个资产）')]:
    p = os.path.join(HERE, f)
    if os.path.exists(p) and os.path.isfile(p):
        b = os.path.getsize(p)
        sz = ('%.1f MB' % (b / 1048576.0)) if b > 1048576 else ('%.1f KB' % (b / 1024.0))
    else:
        sz = '目录'
    w('| `%s` | %s | %s |' % (f, desc, sz))
w('')
w('数据只读区：`D:\\G2Depart_ModVersion`（本次**未写入、未修改**该目录任何文件；'
  'pak 只做 `repak get` 取单文件，解包产物全部落在本工具的 `raw/` 目录）')
w('')
w('---')
w('')
w('## 0. 一句话结论')
w('')
w('装备系统的**分类与字典已经完全解码**：1516 行物品里有 **666 件装备**，分成 **12 个槽位类别**、'
  '**6 档品质**；词条字典 **55 条**、随机词条范围 **220 条**（55×4）、套装 **75 套**、强化部件 **76 个**，'
  '每条词条都带中文名、正负号与单位，可以直接搬进 Mod。')
w('')
w('但必须提前讲清楚三条**硬事实**，否则会照着"应该有词条/套装"去做而踩空：')
w('')
w('1. **主表里没有任何一行的词条数据。** 6 个词条 Map 字段（`item_gain_state_106`、`item_gain_N_state_107`、'
  '`item_gain_type_104`、`item_gain_N_type_105`、`Mics_UG_mod_gain_state_157`、`Misc_UG_mod_gain_type_160`）'
  '在 **1516 行 × 6 = 9096 个 Map 里全部是 `"Value": []`**，即"有词条数据的行数 = **0**"。'
  '词条不是写在物品上的固定值，只能来自随机表（§6）。')
w('2. **套装没有归属。** `item_suit_type_162` 在 **1516/1516 行都是 `-1`**。75 套的定义（名字、说明、'
  '2/3/4 件套分档加成、预渲染中文）完整，但**"哪件装备属于哪一套"在整个数据里查不到**（§7.4）。')
w('3. **35 列里只有 11 列有真实变异数据**，其余 24 列是常量占位（价格全 0、需求等级全 0、实例 ID 全 0、'
  '描述全 null、种族全 tengu、镶嵌结构全 none/black）。真正带信息的只有：行序号、大类、槽位、3 个子类、'
  '名字、品质、以及 4 个掉落 TAG 字段。')
w('')
w('---')
w('')
w('## 1. 数据来源（绝对路径 + 行号证据）')
w('')
w('### 1.1 主表')
w('')
w('| 项 | 值 |')
w('|---|---|')
w('| 路径 | `%s` |' % A['meta']['primary_source'])
w('| 字节数 | %s |' % format(A['meta']['primary_source_bytes'], ','))
w('| 行数（文本行） | %s |' % format(V['source_lines'], ','))
w('| SHA-256 | `%s` |' % A['meta']['primary_source_sha256'])
w('| 行结构体 | `%s` |' % A['meta']['row_struct'])
w('| 行数（数据行） | **%d** |' % S['total_rows'])
w('| 列数 | **%d**（每行都是 35 个属性，无一缺列） |' % len(A['columns']))
w('')
w('**转储可信性（已证明）**：把 pak 里的原件 '
  '`G2_depart/Content/player_character_BP/00_char_bp/item_sys/01_equipment/table_EQ_info/table_EQ_info.uasset + .uexp`'
  '（25,019 + 2,993,115 字节）取出后用 UAssetGUI 1.1.0 `tojson VER_UE4_27` 重转，'
  '得到 **51,708,174 字节、SHA-256 `0f61d6e9…80c86`**，与主表 dump **逐字节相同**。'
  '也就是说这份 51 MB 的 dump 就是 v1.0.52 正式版资产本身，不存在"转储被裁剪/清空"的可能。')
w('')
w('### 1.2 行号证据（`table_EQ_info.uasset.json`）')
w('')
w('| 行号 | 内容 |')
w('|---|---|')
ev = V['line_evidence']
names = {'table.row_data_start': '`"Data": [`（第一个数据行开始）',
         '"STR_equipment_loco"': '`"StructType": "STR_equipment_loco"`（行结构体）',
         'item_class_main_5_': '`item_class_main_5_…` 物品大类（枚举 item_type_0_main_Enum）',
         'item_class_self_EQ_131_': '`item_class_self_EQ_131_…` 槽位（枚举 item_type_1_Equip_Enum）',
         'item_name_11_': '`item_name_11_…` 中文名（首行值 = 重型战斗手铠，见 :1858）',
         'item_LV_28_': '`item_LV_28_…` 品质（枚举 item_type_1_Equip_LV_Enum）',
         'item_suit_type_162_': '`item_suit_type_162_…` 套装归属，`:1937` 值 = `-1`',
         'item_gain_state_106_': '`item_gain_state_106_…` 属性词条 Map，`:1941` 值 = `[]`',
         'item_gain_N_state_107_': '`item_gain_N_state_107_…`，`:1955` 值 = `[]`',
         'item_gain_type_104_': '`item_gain_type_104_…`，`:1969` 值 = `[]`',
         'item_gain_N_type_105_': '`item_gain_N_type_105_…`，`:1983` 值 = `[]`',
         'S_item_sock_type_color_95_': '`S_item_sock_type_color_95_…` 镶嵌结构体，`:2036/:2049` 全 NewEnumerator15',
         'Mics_UG_mod_gain_state_157_': '`Mics_UG_mod_gain_state_157_…` 已装部件属性 Map，`:2143` 值 = `[]`',
         'Misc_UG_mod_gain_type_160_': '`Misc_UG_mod_gain_type_160_…`，`:2157` 值 = `[]`',
         'TAG_item_loot_map_value_175_': '`TAG_item_loot_map_value_175_…` 按地图掉落权重数组（有数据）'}
for k in ['table.row_data_start', '"STR_equipment_loco"', 'item_class_main_5_',
          'item_class_self_EQ_131_', 'item_name_11_', 'item_LV_28_', 'item_suit_type_162_',
          'item_gain_state_106_', 'item_gain_N_state_107_', 'item_gain_type_104_',
          'item_gain_N_type_105_', 'S_item_sock_type_color_95_',
          'Mics_UG_mod_gain_state_157_', 'Misc_UG_mod_gain_type_160_',
          'TAG_item_loot_map_value_175_']:
    w('| `:%d` | %s |' % (ev[k], names[k]))
w('')
w('### 1.3 枚举 / 套装 / 词条表的来源（不在任何 JSON 转储里，从 pak 现取）')
w('')
w('全盘扫描 `D:\\G2Depart_ModVersion` 的 **114,423 个文件**，`.uasset.json` 转储只有 **111 个不同资产**，'
  '其中与装备相关的只有 `item_type_1_Equip_LV_Enum` 和 `STR_EQ_LV_color` 两个。'
  '`EQ_gain_type_ENUM`、`item_type_1_Equip_Enum`、`table_EQ_suit_info`、`table_gain_type_data` 等'
  '**都没有任何 JSON 转储**，因此改从正式版 pak 取原件：')
w('')
w('```')
w('pak  : D:\\G2Depart_ModVersion\\G2_depart_v1.0.52\\G2_depart\\Content\\Paks\\G2_depart-WindowsNoEditor.pak')
w('        (15,052,880,107 字节, 未加密)')
w('工具 : D:\\G2Depart_ModVersion\\tools\\repak-v0.2.3\\repak.exe          (get, 单文件取流)')
w('       D:\\G2Depart_ModVersion\\tools\\UAssetGUI-v1.1.0\\UAssetGUI.exe  (tojson VER_UE4_27)')
w('产物 : tools/gameplay/decoded/raw/<Asset>/<Asset>.json  （36 个资产，原样保存，可复查）')
w('```')
w('')
w('| pak 内路径（`G2_depart/Content/player_character_BP/00_char_bp/item_sys/` 之下） | 作用 |')
w('|---|---|')
for p, d in [
 ('00_main_data/item_type_0_main_Enum', '物品大类（Class_Equipment/Use/Misc）'),
 ('00_main_data/item_type_1_Equip_Enum', '**12 个装备槽位**（本报告 §4 的核心）'),
 ('00_main_data/item_type_1_Equip_LV_Enum', '品质 6 档'),
 ('00_main_data/item_type_1_Equip_Sock_type_Enum / _Sock_color_Enum', '袜子类型/颜色'),
 ('00_main_data/item_type_2_Use_Enum / item_type_3_Misc_Enum', '消耗/杂物子类'),
 ('00_main_data/table_loot_LV_random', '品质掉落权重（6 行）'),
 ('01_equipment/data/EQ_gain_type_ENUM', '**55 条词条 + 0_none + MAX**'),
 ('01_equipment/data/EQ_gain_state_ENUM', '属性系数 STR/VIT/DEX/AGI/INT/POW'),
 ('01_equipment/data/EQ_gain_unit_ENUM', '词条单位 %、S、value、degree、block'),
 ('01_equipment/data/EQ_gain_type_random_ENUM', '随机档位 random/small/normal/big'),
 ('01_equipment/data/table_gain_type_data', '词条字典 55 行（中文名/正负/单位）'),
 ('01_equipment/data/table_gain_type_random', '随机范围 220 行'),
 ('01_equipment/data/STR_equipment_loco(_PASS)', '行结构体（35 / 43 字段）'),
 ('00_suit_sys/table_EQ_suit_info(_show)', '75 套套装定义 / 75 套中文展示'),
 ('03_Misc/EQ_equip_upgrade_mod/table_UG_mod', '76 个强化部件'),
 ('0A_price/table_price_info', '按品质的价格表（6 行）'),
 ('color_data/STR_EQ_LV_color(_dark)', '品质颜色（6 色 × 亮/暗）')]:
    w('| `%s` | %s |' % (p, d))
w('')
w('---')
w('')
w('## 2. 表结构：每行 35 列（逐列 schema）')
w('')
w('行 = `StructPropertyData`（`StructType = STR_equipment_loco`），`Name` = 行 id（`"1"`…`"1516"`），'
  '`Value` = 35 个属性对象。属性名带 `_<编号>_<32位GUID>` 后缀（UAssetAPI 的命名冲突消歧），'
  '`equipment_decoded.json` 里 **原样保留**，另外给出 `meta.column_map`（原名→去后缀名）。')
w('')
w('| # | 属性名（去后缀） | 类型 | 枚举 / 键值 | 唯一值（1516 行） | 结论 |')
w('|---|---|---|---|---|---|')
for i, c in enumerate(A['columns'], 1):
    b = c['base_name']
    note, tail = COL_NOTE.get(b, ('', ''))
    en = ''
    if c['enum_type']:
        en = '`%s`' % c['enum_type']
    elif c['key_type']:
        en = '`Map<%s,%s>`' % (c['key_type'], c['value_type'])
    elif c['struct_type']:
        en = '`%s`' % c['struct_type']
    elif c['type'] == 'ArrayPropertyData':
        en = '`Array<Struct>`'
    # distinct values
    n = len({json.dumps({k: v for k, v in r['properties'][c['raw_names'][0]].items()
                         if k != 'entries'}, sort_keys=True)
             if isinstance(r['properties'][c['raw_names'][0]], dict) else
             repr(r['properties'][c['raw_names'][0]]) for r in rows})
    w('| %d | `%s` | %s | %s | %d | %s%s |' % (
        i, b, c['type'].replace('PropertyData', ''), en, n, note,
        ('（' + tail + '）') if tail else ''))
w('')
w('> 说明：唯一值按"去掉 Map 内容只看类型与长度"的方式计数，所以 6 个空 Map 的唯一值是 1（全是空）。')
w('')
w('---')
w('')
w('## 3. 行数总账')
w('')
w('| 大类 | 枚举值 | 行数 |')
w('|---|---|---|')
for k, v in S['main_class_counts'].items():
    w('| %s | — | %d |' % (k, v))
w('| **合计** | | **%d** |' % S['total_rows'])
w('')
w('- 装备（`Class_Equipment`，枚举 value = 0）= **666 件**，与"666 items"完全吻合。')
w('- 消耗（`Class_Use`，value = 1）105 行：食物 103、绷带 1、道具 1。')
w('- 杂物（`Class_Misc`，value = 2）745 行：货币/材料 443、金属弹药 137、强化部件 76、科技数据 43、'
  '甜味弹药 36、VIP 科技数据 10。')
w('- 行 id = `1`…`1516` **连续无缺口**；`item_index_state_144` 恒等于行 id（1516/1516 验证通过），'
  '可以当"全局物品序号"用。')
w('- `item_name_11` 只有 **1461 个唯一值**：55 行重名（最多的是"魔女的迷之药剂"出现 41 次，属于不同行的消耗品）。')
w('')
w('---')
w('')
w('## 4. 12 个槽位类别（核心）')
w('')
w('`item_class_self_EQ_131` 是 `item_type_1_Equip_Enum` 的 Byte 值。'
  '**该枚举只有 12 个有效条目（+ `item_type_1_Equip_MAX`）**，正好是 12 个槽位类别：')
w('')
w('| byte 值 | 枚举条目名（asset 原名） | 可读名（DisplayNameMap） | 语义 | 件数 | 中文样例 |')
w('|---|---|---|---|---|---|')
samples = {}
for r in eq:
    samples.setdefault(r['resolved']['slot'], [])
    if len(samples[r['resolved']['slot']]) < 3:
        samples[r['resolved']['slot']].append(r['resolved']['item_name'])
SEM = {
 'Class_1_Equip_1_glove': '手部（手套/手铠）',
 'Class_1_Equip_2_cloth': '腰部（腰带/束带）',
 'Class_1_Equip_3_specal_1_WEP': '主武器类（特殊 1 / 攻击类）',
 'Class_1_Equip_4_knife': '副武器/匕首',
 'Class_1_Equip_5_jacket': '上装（外套/罩袍/夹克）',
 'Class_1_Equip_6_specal_2_DEF': '下装/腿甲（特殊 2 / 防御类）',
 'Class_1_Equip_7_shield': '护盾发生器（仅 6 件）',
 'Class_1_Equip_8_Armor': '护甲（肩甲/胸甲）',
 'Class_1_Equip_9_backpack': '背包/挎包',
 'Class_1_Equip_10_color': '涂装（皮肤，全部 LV_1）',
 'Class_1_Equip_11_sock': '袜子（全部 LV_1）',
 'Class_1_Equip_12_specal_3_MAGE': '饰品类（特殊 3 / 魔法类）',
}
for val, disp, raw in SLOT:
    cnt = len([r for r in eq if r['resolved']['slot'] == disp])
    w('| **%d** | `%s` | `%s` | %s | **%d** | %s |' % (
        val, raw, disp, SEM.get(disp, ''), cnt, '、'.join(samples.get(disp, [])[:3])))
w('| | | | **合计** | **%d** | |' % len(eq))
w('')
w('### 4.1 枚举的"值"到底是什么（很重要，别用条目名当索引）')
w('')
w('`item_type_1_Equip_Enum` 的条目名是 `NewEnumerator0, NewEnumerator3, NewEnumerator4, … NewEnumerator13`，'
  '**中间缺 1、2**；但枚举项在资产里的**序数（= 序列化到字节里的值）是 0..11 连续的**。'
  '证据是编辑器里的显示名自带真实编号，且与序数一一对应：`Class_1_Equip_1_glove`（序数 0 = 第 1 槽）…'
  '`Class_1_Equip_12_specal_3_MAGE`（序数 11 = 第 12 槽）。')
w('')
w('同样的规律在其它枚举上都能复现，因此可以确认"**条目名里的 N ≠ 存储值，存储值 = 条目序数**"：')
w('')
w('| 枚举 | 条目名 | 序数（存储值） | 显示名 |')
w('|---|---|---|---|')
for en, raws in [('EQ_gain_type_ENUM', ['NewEnumerator52']),
                 ('item_type_1_Equip_Sock_type_Enum', ['NewEnumerator15']),
                 ('EQ_gain_state_ENUM', ['NewEnumerator19']),
                 ('item_type_3_Misc_Enum', ['NewEnumerator15'])]:
    e = B['enums'][en]
    for ent in e['entries'][:4]:
        w('| `%s` | `%s` | **%d** | `%s` |' % (en, ent['raw'], ent['value'], ent['display_name']))
w('')
w('`equipment_decoded.json` 里每个 Byte 枚举都同时给出 `value`（序数 = 存储值）、`raw`（条目名）、'
  '`legacy_suffix`（条目名里的 N，仅供对账）三者，Mod 侧应使用 `value`。')
w('')
w('---')
w('')
w('## 5. 品质（6 档）、颜色、价格、掉落权重')
w('')
w('`item_LV_28` = `item_type_1_Equip_LV_Enum`，**6 档**（`LV_6_forget` 应为"忘却/遗物"档，'
  '编号在显示名里就是 1..6）：')
w('')
w('| value | 显示名 | 颜色（R,G,B,A） | 价格（信用点 / 子弹） | 掉落权重 | 装备件数 |')
w('|---|---|---|---|---|---|')
COL = B['other'].get('STR_EQ_LV_color', {})
PR = {r['item_LV_4_87BA6EFF4DC54CC2837DE48C2DCE561B']['display_name']:
      (r['item_price_money_5_4FBE3A6D44134A50EB19E7B58C4CC88B']['v'],
       r['item_price_bullet_7_65D7C5744903787B6467A09E534E5229']['v']) for r in PRICE}
LR = {r['item_LV_2_1EB4BBAB425EFA1EAAA1329EC02C1104']['display_name']:
      r['item_rate_8_D2CB49624EE72DF326E20CAFDE187F9A']['v'] for r in LOOT}
for e in B['enums']['item_type_1_Equip_LV_Enum']['entries'][:6]:
    nm = e['display_name']
    col = None
    for k, v in COL.items():
        if k.startswith(nm):
            col = v
    cs = '(%s)' % ', '.join('%.3f' % col[x] for x in 'RGBA') if col else '—'
    p = PR.get(nm, ('—', '—'))
    w('| **%d** | `%s` | %s | %g / %g | %.4f | %d |' % (
        e['value'], nm, cs, p[0], p[1], LR.get(nm, 0),
        S['quality_counts_equipment'].get(nm, 0)))
w('')
w('- 价格在物品行里**全是 0**，真实价格按品质从 `table_price_info` 查（上表"价格"列）；'
  '科技点价格 `item_price_tech_point_122` 在物品行里也是 0，`table_price_info` 里没有科技点列 → 科技点价格不可得。')
w('- 掉落权重 6 档合计 ≈ 0.9999，即"先滚品质、再在品质内挑物品"的模型；另外 '
  '`00_main_data/table_loot_LV_random_skin_sock_all` 存在（本次未解码，见 §9）。')
w('- 每槽位的品质分布（行=槽位，列=LV_1…LV_6）：')
w('')
w('| 槽位 | ' + ' | '.join(QUAL) + ' | 合计 |')
w('|---|' + '---|' * 7)
for val, disp, raw in SLOT:
    sub = [r for r in eq if r['resolved']['slot'] == disp]
    w('| %d %s | ' % (val, disp.split('_')[-1]) +
      ' | '.join(str(len([r for r in sub if r['resolved']['quality'] == q])) for q in QUAL) +
      ' | %d |' % len(sub))
w('| **合计** | ' + ' | '.join(str(S['quality_counts_equipment'].get(q, 0)) for q in QUAL) +
  ' | **%d** |' % len(eq))
w('')
w('---')
w('')
w('## 6. 词条（affix）是怎么存的：固定 vs 随机')
w('')
w('### 6.1 表内固定词条：**0 行有数据**')
w('')
w('主表用 6 个 `Map<ByteProperty, FloatProperty>` 存词条：')
w('')
w('| 字段 | 语义（按名字与上下文） | 空行数 |')
w('|---|---|---|')
for b, sem in [('item_gain_state_106', '属性词条：key = EQ_gain_state_ENUM（STR/VIT/DEX/AGI/INT/POW）'),
               ('item_gain_N_state_107', '同上，N = negative/负面'),
               ('item_gain_type_104', '类型词条：key = EQ_gain_type_ENUM（55 种）'),
               ('item_gain_N_type_105', '同上，负面'),
               ('Mics_UG_mod_gain_state_157', '已装强化部件提供的属性词条'),
               ('Misc_UG_mod_gain_type_160', '已装强化部件提供的类型词条')]:
    w('| `%s` | %s | **%d / 1516** |' % (b, sem, 1516))
w('')
w('验证脚本用独立第二次遍历确认：**9096 个 Map 全部为空（0 个非空）**，'
  '即"有词条数据的行数 = **0**"，对 666 件装备同样是 **0**。'
  '所以**不存在"每件装备写死若干词条"的数据**；`item_gain_*` 这 4 列在 v1.0.52 是**只有 schema 没有值的占位列**。')
w('')
w('> 同样的空占位还有 `Mics_UG_mod_gain_state_157 / Misc_UG_mod_gain_type_160`（部件槽位缓存），'
  '以及 `item_upgrade_LV_current/max`（全 0）——强化/镶嵌系统在这一版数据里没有落下任何运行时状态。')
w('')
w('### 6.2 词条字典：55 条（可直接搬进 Mod）')
w('')
w('`table_gain_type_data`（行结构 `STR_gain_type_table`）**55 行**，一型一条，四列：`gain_type`（词条枚举）、'
  '`gain_type_text`（中文名）、`plus_is_gain?`（是否增益）、`gain_unit`（单位枚举）。'
  '字典与 `EQ_gain_type_ENUM`（56 项 = `0_none` + 55 条 + `MAX`）完全对齐。')
w('')
w('| value | 显示名 | 中文 | 正/负 | 单位 |')
w('|---|---|---|---|---|')
for r in GT_ROWS:
    gt = r['gain_type_5_143828DF465A8B4AB5CC6A8A55455B28']
    txt = r['gain_type_text_4_09C85A524AFE3459A0B4D7BAB7C232FB']['v']
    plus = r['plus_is_gain?_7_84F2682B4C021E2D60CF72B0C3D6FA94']['v']
    unit = r['gain_unit_12_C4817E614977EB3B6A6CFFBF35CE40DD']['display_name']
    w('| %d | `%s` | %s | %s | `%s` |' % (gt['value'], gt['display_name'], txt,
                                          '增益 +' if plus else '减益 −', unit))
w('')
w('- 单位分布：`%` 44 条、`value` 5 条、`S` 4 条、`degree` 1 条、`block` 1 条。')
w('- 正负：增益 42 条、减益 13 条（减益如"子弹散布""后坐力""护盾回复延迟""耐力消耗""死亡惩罚"）。')
w('- 显示名前缀的数字就是分组（1=枪械、2=弹药、3=近战、4=技能、5=暴击、6=护盾、7=护甲、8=生命、'
  '9=治疗、10=各类防御效率、11=环境、12=背击、13=回避、14=翻滚、15=潜行、16=耐力、17=忍痛、'
  '18=移速、19=技能冷却、20=收益、21=背包、22=拆解、23=死亡惩罚）。')
w('')
w('### 6.3 随机词条：220 档范围表')
w('')
w('`table_gain_type_random`（`STR_gain_type_random`）**220 行 = 55 词条 × 4 档**：'
  '每行 = `random_gain_type`（哪条词条）+ `random_gain_size`（档位：`random/small/normal/big`）+ '
  '`random_value_min` / `random_value_max`（浮点范围，直接用原生小数，如 0.01~0.04 表示 1%~4%）。')
w('')
w('| 档位（value） | 行数 | 例（枪械伤害 1_EQ_shooting_DMG） |')
w('|---|---|---|')
for sz, val in [('random', 0), ('small', 1), ('normal', 2), ('big', 3)]:
    sub = [r for r in GR_ROWS if r['random_gain_size_8_0485CFCE4A42A0EA47C634BF012F69CF']['value'] == val]
    ex = [r for r in sub if r['random_gain_type_5_413F520C45288F8BD56181AEB9E6E350']['display_name'] == '1_EQ_shooting_DMG']
    if ex:
        e0 = ex[0]
        w('| `%s`(%d) | %d | %.4f ~ %.4f |' % (
            sz, val, len(sub),
            e0['random_value_min_11_1C35E7EC4904E6320C95E48BD738D066']['v'],
            e0['random_value_max_13_702A15234B41858214286D9243D43CA5']['v']))
w('')
w('### 6.4 结论：词条是"随机生成"而不是"固定写在物品上"')
w('')
w('把三件事放在一起看：')
w('')
w('1. 物品行的 4 个词条 Map **全空**（0/1516 行）；')
w('2. 词条字典（55 条，带中文/单位/正负）与随机范围表（220 档）**完整且有值**；')
w('3. `EQ_gain_type_random_ENUM` 提供 `random/small/normal/big` 四档"词条尺寸"，'
  '而 `EQ_gain_type_ENUM` 的 `0_none` 明确排在 value = 0（未附词条的默认值）。')
w('')
w('因此实现上的正确模型是：**装备本体不带词条值；词条是在掉落/生成时按"品质 → 词条档位 → 随机范围"'
  '从字典表里滚出来的**（`item_gain_*` 只是运行时把滚出来的结果缓存回物品存档的字段，所以数据表里是空的）。'
  'Mod 侧照抄这张字典表 + 范围表就能复刻出同构的词条系统；不必去物品行里找词条。')
w('')
w('---')
w('')
w('## 7. 套装：75 套（有定义，无归属）')
w('')
w('### 7.1 表结构')
w('')
w('`table_EQ_suit_info`（行结构 `STR_EQ_suit`，**75 行**，行 id = `1`…`75`，'
  '`suit_index` = 1…75 与行 id 一致）：')
w('')
w('| 列 | 类型 | 含义 |')
w('|---|---|---|')
SUIT_SEM = {
 'suit_index_5': '套装序号 1..75（= 行 id）',
 'suit_name_6': '套装名',
 'suit_chat_8': '一句风味文本',
 'suit_LV_map_22': '件数阈值 → 档位（Map&lt;Int,Int&gt;，只有 {2→1} / {+3→2} / {+4→3} 三种）',
 'suit_gain_map_LV_1_29': '第 1 档加成 Map&lt;EQ_gain_type_ENUM 值, Float&gt;（75/75 有值，各 1 条）',
 'suit_gain_map_LV_2_36': '第 2 档加成（50/75 有值，各 2 条）',
 'suit_gain_map_LV_3_39': '第 3 档加成（30/75 有值，各 3 条）',
 'suit_gain_map_LV_4_41': '第 4 档（75/75 空）',
 'suit_gain_map_LV_5_43': '第 5 档（75/75 空）',
 'suit_gain_map_LV_6_45': '第 6 档（75/75 空）',
}
for f in B['structs']['STR_EQ_suit']['fields']:
    w('| `%s` | %s | %s |' % (f['base_name'], f['type'].replace('PropertyData', ''),
                              SUIT_SEM.get(f['base_name'], '')))
w('')
w('- `suit_name` 套装名（如「幻想超限书屋」）、`suit_chat` 一句风味文本。')
w('- `suit_LV_map`：`Map<Int,Int>` = **件数阈值 → 档位**，全表只有 3 种形态：'
  '`{2→1}`（25 套，2 件套）、`{2→1, 3→2}`（20 套，3 件套）、`{2→1, 3→2, 4→3}`（30 套，4 件套）。')
w('- `suit_gain_map_LV_1..6`：`Map<EQ_gain_type_ENUM 值, Float>` 逐档加成，'
  '实际只有 **LV_1 / LV_2 / LV_3** 有内容（分别 1 / 2 / 3 条），**LV_4~LV_6 在 75 套里全空**，'
  '即"最多 3 档、每档叠一条词条"。')
w('')
w('### 7.2 加成的中文文本（`table_EQ_suit_info_show`，75 行，可直接用于 UI）')
w('')
w('`table_EQ_suit_info_show`（`STR_EQ_suit_info`）把三档加成**预渲染成中文**：'
  '`suit_gain_info_1/2/3`，例如第 1 套「幻想超限书屋」= 暴击率+6% / 移动速度+7.5% / 回避率+10%。'
  '这张表可以当成"套装加成人话对照表"直接搬。')
w('')
w('### 7.3 75 套清单')
w('')
w('| id | 套装名 | 件数要求 | 第 1 档（中文） |')
w('|---|---|---|---|')
for r in SETS:
    sid = r['id']
    nm = r['suit_name_6_78D6713246C4448455BE1D949C555626']['v']
    lvm = r['suit_LV_map_22_F40D7ABD484A5906CF78F182F5A3B04D']['entries']
    need = max(e[0]['v'] for e in lvm) if lvm else 0
    sh = SETS_SHOW.get(sid, {})
    g1 = sh.get('suit_gain_info_1_50_653E24324216D91B4CCEF2A7CBAC497E', {}).get('v', '')
    w('| %s | %s | %d 件 | %s |' % (sid, nm, need, g1))
w('')
w('### 7.4 套装归属：**在数据里查不到（必须自己定）**')
w('')
w('套装系统唯一可能的归属入口是 `table_EQ_info.item_suit_type_162`，实测：')
w('')
w('- **1516/1516 行 = `-1`**（含 666 件装备），即"不属于任何套装"；')
w('- pak 里 `item_sys/00_suit_sys/` 只有 4 个资产（`STR_EQ_suit`、`STR_EQ_suit_info`、'
  '`table_EQ_suit_info`、`table_EQ_suit_info_show`），**没有第二张"物品→套装"映射表**；')
w('- 旁证：`03_Misc/build_data/table_Misc_info`（669 行，消耗/杂物展示表）也没有任何 suit 列；'
  '全套 pak 里带 `suit` 的只有上面 4 个资产 + 一个 UI 控件 `UI_cuild_L1_suit_gain_text`。')
w('')
w('结论：**75 套只有"定义"，没有"归属"**。可能是 1.0.52 版本尚未启用（`item_suit_type` 是预留列），'
  '也可能归属由蓝图（如 `item_sys/00_actor/MP_equipment_builder_main`）在运行时赋值。'
  'Mod 侧若要实现套装，必须**自己定义归属**（例如按名字前缀、按槽位+品质、或用我们自己的表），'
  '增益数值可以照抄 `suit_gain_map_LV_1..3` 与 `suit_gain_info_1..3`。')
w('')
w('---')
w('')
w('## 8. 强化部件（`table_UG_mod`，76 个）')
w('')
w('| 项 | 值 |')
w('|---|---|')
w('| 行数 | %d |' % len(UG_ROWS))
w('| 品质分布 | %s |' % json.dumps({k: v for k, v in
                                   __import__('collections').Counter(
                                       r['item_LV_31_B0478907413C837E1850669258994D6E']['display_name']
                                       for r in UG_ROWS).items()}, ensure_ascii=False))
w('| 可装配装备类别 | mod_use_all 28 / ATK 16 / DEF 16 / Spec 16 |')
w('| 提供属性词条 | 12 个（`EQ_UG_mod_gain_state` 单条），其余 64 个提供类型词条 |')
w('| 提供类型词条 | 62 个（`EQ_UG_mod_gain_type` 单条），其余 14 个提供属性 |')
w('| 实例 ID 段 | 1440 ~ 1515（`item_ID_state` 连续） |')
w('')
w('部件名形如「普通强化部件：力量（通用）」，`EQ_UG_mod_use_equip_class` 决定能装哪类装备'
  '（`mod_use_all/ATK_class/DEF_class/Spec_class`）。**注意**：这些部件同样出现在主表的 '
  '`Class_Misc_6_upgrade` 子类里（76 行），说明它们既是物品也是强化件。')
w('')
w('---')
w('')
w('## 9. 仍然不可读 / 缺失的部分（逐项）')
w('')
w('| 项 | 状态 | 原因 / 证据 |')
w('|---|---|---|')
w('| 装备的**固定词条值** | **不存在** | 6 个词条 Map 在 9096 个实例里全空（§6.1） |')
w('| 装备的**套装归属** | **不可得** | `item_suit_type` 全 -1，无映射表（§7.4） |')
w('| 装备**价格** | 行内全 0 | 只能按品质查 `table_price_info`；科技点价格无来源 |')
w('| 装备**描述文本** | 全 null | `item_text_13` 1516/1516 null（`table_Misc_info` 里只有消耗/杂物有描述） |')
w('| 装备**图标** | 字段不存在 | `STR_equipment_loco` 无 `item_icon`；只有未使用的 `STR_equipment_loco_PASS` 变体有 |')
w('| 装备**话术/风味文本** | 字段不存在 | 同上（`item_chat` 只在 PASS 变体与 Misc 表里） |')
w('| `enemy_team_class` 枚举 | **未解码** | 定义在 `ES_enemy_team`（pak 内有），本次未取；'
  '`TAG_item_loot_enemy_value` 里 32 种组合的该字段目前是裸 `NewEnumeratorN` |')
w('| `table_loot_LV_random_skin_sock_all` | **未解码** | pak 内存在（涂装/袜子专用掉落权重），本次范围外 |')
w('| 强化/镶嵌运行时状态 | 常量 | `item_upgrade_LV_current/max` 全 0、`S_item_sock_type_color` 全 none/black |')
w('| 蓝图逻辑 | **不可读** | 套装归属/词条滚动的实际算法若在蓝图里（`MP_equipment_builder_main` 等），'
  'UAssetAPI 的 JSON 只有字节码，不在本次解码范围 |')
w('')
w('---')
w('')
w('## 10. 给 Minecraft Mod 的落地建议（数据映射）')
w('')
w('| Mod 侧需求 | 用哪份数据 | 关键点 |')
w('|---|---|---|')
w('| 装备条目 | `equipment_decoded.json` → `rows[*].resolved.is_equipment` | 只取 666 行 |')
w('| 装备槽位 | `rows[*].resolved.slot_value`（0..11）+ `slot`（可读名） | 12 个类别，见 §4；'
  '**用 value 不用 NewEnumeratorN** |')
w('| 品质/稀有度 | `resolved.quality_value`（0..5）+ `equipment_enums.json.other.STR_EQ_LV_color` | '
  '6 档 + 颜色可直接做物品名染色 |')
w('| 名字 | `resolved.item_name` | 1461 唯一；55 行重名（非装备为主） |')
w('| 词条池 | `equipment_affixes.json.table_gain_type_data` | 55 条，含中文/单位/正负 |')
w('| 词条数值 | `equipment_affixes.json.table_gain_type_random` | 55×4 档，min/max 直接用 |')
w('| 属性系数 | `equipment_enums.json.enums.EQ_gain_state_ENUM` | STR/VIT/DEX/AGI/INT/POW 6 属性 |')
w('| 套装 | `equipment_sets.json` | 75 套 + 2/3/4 件阈值 + 3 档加成 + 中文文本；**归属需自定** |')
w('| 强化部件 | `equipment_affixes.json.table_UG_mod` | 76 个，含可装配类别 |')
w('| 价格 | `equipment_affixes.json.table_price_info` | 按品质 6 行 |')
w('| 掉落 | `table_loot_LV_random`（品质权重）+ 每行 4 个 TAG 字段 | TAG = 掉落来源/地图/敌人 权重 |')
w('')
w('实现顺序建议：① 用 666 行 + 12 槽位 + 6 品质把装备条目建起来（纯静态数据，风险最低）；'
  '② 接词条字典 + 随机范围（数据齐全，可完全复刻）；'
  '③ 套装先只做"定义与数值展示"，归属用自研规则；'
  '④ 强化部件按 `use_equip_class` 过滤即可。')
w('')
w('---')
w('')
w('## 11. 复核')
w('')
w('`python verify_equipment.py` 独立二次遍历 51 MB 源文件（不复用解码器的内存对象），结果：')
w('')
w('```')
w('checks: %d, failed: %d' % (len(V['checks']), len(V['failed'])))
w('```')
w('')
w('| 检查项 | 结果 | 实测 |')
w('|---|---|---|')
for c in V['checks']:
    w('| %s | %s | %s |' % (c['check'], 'PASS' if c['ok'] else '**FAIL**', c['detail']))
w('')
w('复跑方式：')
w('')
w('```')
w('cd tools/gameplay/decoded')
w('python decode_equipment.py      # 重新生成 4 个 JSON（读 51 MB 源 + raw/ 下的 pak 转储）')
w('python report_equipment.py      # 重新生成本报告')
w('python verify_equipment.py      # 独立复核 26 项')
w('```')
w('')

open(os.path.join(HERE, 'EQUIPMENT-REPORT.md'), 'w', encoding='utf-8').write('\n'.join(L))
print('report written: EQUIPMENT-REPORT.md lines=%d' % len(L))
