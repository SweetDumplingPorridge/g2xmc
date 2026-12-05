# G2 Depart 天赋/技能系统解码报告

生成脚本：`tools/gameplay/decoded/decode_talents.py`（产出 JSON）＋ `verify_outputs.py`（独立复核）
产出：`talents_decoded.json`、`talent_enums.json`、`talents_stats.json`（本报告所有数字都出自这三个文件）
数据只读区：`D:\G2Depart_ModVersion`（本次未写入、未修改该目录任何文件）

---

## 0. 一句话结论

天赋表的数值效果**已经完整解码**：125 行里有 61 行的效果是数据驱动的，每个效果 =「增益类型 key → 每级数值」（`spell_gain_typevalue_per_LV`），
**每级数值 × 等级 = 该等级的总加成**（已用游戏内描述文本逐条交叉验证，75/75 命中）。
另外 64 行的效果不在数据表里（`spell_have_script=true`，效果写在蓝图脚本里），这部分数据侧无解。
125 行中的 **124、125 两行是工具链探针行（"SDK talent data probe"），不是真实天赋**，剔除后正好 123 个，与设计文档一致。

---

## 1. 数据来源（绝对路径 + 行证据）

| 用途 | 绝对路径 | 规模 |
|---|---|---|
| 天赋主表 | `D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-stock\merged-readback-b\readback\table_spell_data.json` | 1.75 MB / 125 行 |
| 增益类型枚举 | `D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-progression-fusion-v2-final\source\stock\spell_gain_type_Enum.uasset.json` | 83 条目 |
| 职业(分类)枚举 | `D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-progression-fusion-v2-final\source\stock\spell_class_Enum.uasset.json` | 7 条目 |
| 角色类型枚举 | `D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\runtime-roster-progression-author-0.2.44\fusion\candidate\readback\G2_depart\Content\player_character_BP\00_char_bp\player_Enum\01_character_type_Enum.uasset.json` | 9 条目（stock 版只有 7） |
| 技能 UI 表 | `D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\runtime-roster-progression-author-0.2.44\fusion\candidate\readback\G2_depart\Content\player_character_BP\00_char_bp\skill_table\table\UI_table_ability.uasset.json` | 64 行 |

行号证据（该 dump 每行很长，行号只用于定位；精确位置请用 JSON 指针）：

- `table_spell_data.json:471` = `"spell_update_Struct"`（行结构体名）
- `table_spell_data.json:472` = `"spill_class_…"`，`:473` `"spill_floor_"`，`:474` `"spill_name_"`
- `table_spell_data.json:461` = `"spell_gain_typevalue_per_LV_"`（每级数值 Map，核心字段）
- `table_spell_data.json:464` `"spell_max_Lv_"`，`:466` `"spell_need_spell_type_"`，`:469` `"spell_text_"`，`:385` `"Is_team_spell?_"`
- 行起点：`row "1"` → `:1437`，`row "4"` → `:2229`，`row "64"` → `:19392`，`row "121"` → `:35947`，`row "124"` → `:37022`，`row "125"` → `:37311`
  （全部 125 行的行号已存进 `talents_stats.json` → `evidence.spell_table.row_lines`）
- `spell_gain_type_Enum…json:10` = `"DisplayNameMap"`，`:93` = 第一个枚举项 `"NewEnumerator9"`，`:735` = `"s01_movement_speed_gain%"`，`:840` = `"s00_none"`
- `spell_class_Enum…json:203` `"01_special"`，`:238` `"02_battle"`，`:378` `"07_U_skill"`
- `UI_table_ability…json:92` `"UI_character_ability_Struct"`，`:64~69` 各字段

### 磁盘上找不到的转储（明确缺失）

1. **`table_skill_CD*`：没有任何 UAssetAPI JSON 转储。**
   全盘只有二进制原件：`D:\G2Depart_ModVersion\research\PTRD\core-reference\G2_depart\Content\player_character_BP\00_char_bp\skill_table\table_skill_CD.uasset / .uexp`（以及 `table_skill_CD_AI.*` 和 `character-closure-v5\base-scan\headers\...` 下的同名头文件）。技能 CD 数据无法从现有转储解码。
2. **`UI_back_image_type`：也没有 JSON 转储**（只有 `research\PTRD\core-reference\...\skill_table\UI_back_image_type.uasset/.uexp`）。
   只能从 `UI_table_ability.background_type` 观测到 4 个序数（NewEnumerator0~3），名字/含义未知。

---

## 2. 表结构（逐字段 schema）

### 2.1 `table_spell_data` → `Exports[0].Table.Data[]`，每行 `StructType = spell_update_Struct`

行对象 = `StructPropertyData`，`Name` = 行 id 字符串（"1"~"125"），`Value` = 17 个属性对象。属性名带 `_NN_<32位GUID>` 后缀（解码时已剥离）。17 个字段：

| 属性名 | UAssetAPI 类型 | 含义（解码确认） | 空值情况 |
|---|---|---|---|
| `spill_class` | ByteProperty（`EnumType=spell_class_Enum`） | 职业/分类，`spell_class_Enum::NewEnumeratorN` | 125/125 有值 |
| `spill_type` | Int | 技能序号；**恒等于行 id**（已验证 125/125） | 125/125 |
| `spill_floor` | Int | 层级/层，1~11 | 125/125 |
| `spell_max_Lv` | Int | 最大等级，只有 1 或 3 | 125/125 |
| `spell_need_point` | Int | 每级消耗点数，**全部 = 1** | 125/125 |
| `spell_need_spell_type` | Int | 前置技能的行 id（0/km 表示无） | 7 行非 0 |
| `spell_need_spell_type_LV` | Int | 前置技能所需等级 | 与上一行同 |
| `spell_gain_typevalue_per_LV` | Map<Byte(enum spell_gain_type_Enum), Float> | **每级数值**，本表核心 | 64 行为空 Map |
| `spill_name` | Text | 天赋名（中文） | 无空 |
| `spell_text` | Text | 效果描述（**内含 L1/L2/L3 数值文本**） | 无空 |
| `spell_chat` | Text | 风味台词 | 124/125 空（只有探针行空） |
| `spell_check` | Text | "开放后续技能（需点满）…"提示 | 108 行空 |
| `spell_text_2` | Text | 未使用 | 125/125 全空 |
| `spell_icon` | Object | 图标，值 = **import 索引**（-128 ~ -250） | 有值但无法解析 |
| `spell_only_script` | Bool | 纯脚本实现标记 | **全 false** |
| `spell_have_script` | Bool | 有脚本实现标记 | 83 行为 true |
| `Is_team_spell?` | Bool | 队友天赋标记 | **全 false** |

### 2.2 枚举资产结构（已验证）

```
Exports[0].Enum.Names = [{Item1:"spell_gain_type_Enum::NewEnumeratorN", Item2:<序数>}, ...]
Exports[0].Enum.CppForm = "Namespaced"
Exports[0].Data[0] = MapPropertyData，Value = [[NamePropertyData(Value="NewEnumeratorN"),
                                                TextPropertyData(CultureInvariantString="s01_movement_speed_gain%")], ...]
```

⚠️ **关键陷阱**：`Item2`（序数）**不等于** `NewEnumeratorN` 里的 N。例如序数 0 = `NewEnumerator9` → `s00_none`，序数 1 = `NewEnumerator0` → `s01_movement_speed_gain%`。
任何「按 NewEnumeratorN 的 N 当下标」的写法都是错的，必须走 `Item2`。`talent_enums.json` 里 `index_to_name` 已按 `Item2` 排序。

### 2.3 `UI_table_ability` → `UI_character_ability_Struct`，64 行

字段：`is_left_side`(Bool)、`boder_color`(LinearColor)、`background_type`(Byte→`UI_back_image_type`)、`ability_type_CN/EN`、`ability_name`、`ability_view`、`font_size`(Int)、`ability_character_type`(Byte→`01_character_type_Enum`)、`U_skill_lv_floor`(Int)。

**这不是天赋表**：64 行 = 8 个角色类型 × 8 行，描述的是角色技能/被动的 UI 文案（`RACIAL TRAIT`、`PASSIVE ABILITY` 等）。它**没有 spell/talent id 列**，无法与 `talents_decoded.json` 按 key 关联。它对本任务的贡献只有：角色类型枚举（AYA / MMJ / NUE / YUK / TEN / RES / Expedition scout / Route ranger）和 UI 背景类型序数。

---

## 3. 解码结果统计

| 指标 | 数值 |
|---|---|
| 总行数 | **125** |
| 真实天赋行 | **123**（= 设计文档 123，行 id 1~123） |
| 工具链探针行 | **2**（行 id 124、125，见 §7） |
| 有数值效果的行 | **61**（共 **124** 条「类型→数值」条目） |
| 无数值效果的行 | **64**（全部 `spell_have_script=true`） |
| 效果形态分布 | 纯数据 42 / 数据+脚本 19 / 纯脚本 64 / 完全无 0 |
| 最大等级 | 1 级：**33** 行；3 级：**92** 行（无其他值） |
| 每级消耗 | **恒为 1** |
| 有前置条件的行 | **7** |
| 用到的增益类型 | **63** 种（共 82 种可用） |
| 增益条目单位 | 百分比 109 条 / 绝对值 15 条 |
| 分类行数 | special 30 / battle 33 / survival 31 / support 31 |
| 层级范围 | 1~11（两层以上均有数据） |

### 3.1 枚举条目

| 枚举 | 条目 | 有 DisplayNameMap | 缺口 |
|---|---|---|---|
| `spell_gain_type_Enum` | 83 | 82 | `spell_gain_type_MAX` |
| `spell_class_Enum` | 7 | 6 | `spell_class_MAX` |
| `01_character_type_Enum` | 9 | 8 | `01_character_type_MAX` |
| `UI_back_image_type` | 无转储 | — | 全部未知 |

`spell_class_Enum`：`0=01_special`、`1=02_battle`、`2=03_survival`、`3=04_support`、`4=05_master_effect`、`5=07_U_skill`、`6=MAX`。
注意 **4 和 5 从未被任何行使用**（只存在定义）。

`spell_gain_type_Enum` 的 `NewEnumerator` 编号有 9 个空洞：**1,2,3,4,5,6,55,56,80**（0~90 中不存在对应条目）。说明这些增益类型在开发中被删除了。

---

## 4. 层 × 分类 分布（`spill_floor` × `spill_class`）

| 层 spill_floor | special | battle | survival | support |
|---|---|---|---|---|
| 1 | 3 | 3 | 3 | 3 |
| 2 | 3 | 5 | 3 | 3 |
| 3 | 3 | 3 | 3 | 3 |
| 4 | 3 | 3 | 3 | 3 |
| 5 | 3 | 3 | 3 | 3 |
| 6 | 3 | 3 | 3 | 3 |
| 7 | 3 | 3 | 3 | 3 |
| 8 | 3 | 3 | 3 | 3 |
| 9 | 3 | 3 | 3 | 3 |
| 10 | 3 | 3 | 3 | 3 |
| 11 | — | 1 | 1 | 1 |
| **合计** | **30** | **33** | **31** | **31** |

这张表**独立验证了设计文档 §4 的树形**：每层每类 3 个节点、第 11 层每类 1 个节点、且 special 没有第 11 层节点（与"第 11 层每非特殊分类一个节点"完全吻合）。
battle 第 2 层多出的 2 个 = 探针行 124/125（见 §7）。

---

## 5. 字段 → mod 概念映射

| 解码字段（JSON 路径） | 游戏含义 | mod 侧应该映射到 |
|---|---|---|
| `row_id` / `spell_type` | 天赋编号（两者恒等） | `talents.json` 的 `number`；`id` 建议 `"<category>_<row_id>"` |
| `class.key` | `01_special` 等 | `talents.json` 的 `category`（`category` 字段已去掉数字前缀：special/battle/survival/support） |
| `layer.value`（`spill_floor`） | 树层 | `talents.json` 的 `layer`（1~11） |
| `max_level`（`spell_max_Lv`） | 1 或 3 | `talents.json` 的 `max_level` ← **这是"33 个一级节点"的确切答案** |
| `cost_per_level`（`spell_need_point`） | 恒 1 | `talents.json` 的 `cost_per_level` |
| `prerequisite.row_id` + `.required_level` | 前置技能与所需等级 | 新的 `requires` 字段（点满前置才能解锁后续，`spell_check` 文案亦如此说明） |
| `gains[].display_key` | 增益类型（如 `s12_shooting_DMG_gain%`） | 效果的具体属性键（见 §8 分族表） |
| `gains[].value_per_level` | **每级**增量（0.05 = 每级 +5%） | `talents.json` 的 `effect.value`（**现为 null，应改为此值**） |
| `gains[].key_unit_hint` | `percent` / `absolute`（由 key 是否以 `%` 结尾推导） | 决定显示与叠加方式 |
| `display.name` | 天赋名 | `talents.json` 的 `name`（3 处需修正，见 §10） |
| `display.description` | 效果描述（含 L1/L2/L3 数值） | 悬浮提示 |
| `display.chat` | 风味台词 | 悬浮提示补充 |
| `display.check` | "开放后续技能（需点满）" | 前置解锁提示 |
| `effect_kind` | `stat_gain` / `stat_gain+script` / `script_driven` | 决定该节点是"纯数值"还是"需脚本实现" |
| `flags.have_script` | 有蓝图实现 | 需要脚本的节点标记 |
| `icon.raw_object_index` | 图标 import 索引 | 暂不可用（见 §9） |

---

## 6. 已验证的游戏规则

### 6.1 每级数值 × 等级 = 该等级总加成（决定性证据）

`spell_gain_typevalue_per_LV` 里存的是**每级**增量，浮点值（float32）是系数：`0.05` = 每级 +5%。
游戏内 `spell_text` 描述文本直接写出了 1/2/3 级的累计值，用它反查验证：

| 行 | key | value_per_level | 由 value×1/2/3 推出 | 游戏内描述原文 |
|---|---|---|---|---|
| 4 | `s13_melee_cost_gain%` | -0.05 | -5% / -10% / -15% | 减少近战消耗的耐力5%/10%/15%… |
| 5 | `s12_shooting_range_gain%` | 0.05 | 5% / 10% / 15% | 增加有效射程5%/10%/15% |
| 10 | `s06_stamina_max_gain%` | 0.075 | 7.5% / 15% / 22.5% | 增加耐力和忍痛上限7.5%/15%/22.5% |
| 11 | `s11_shooting_recoil_gain%` | -0.02 | -2% / -4% / -6% | 减少后坐力2%/4%/6% |
| 12 | `S19_ammo_pack_gain%` | 0.04 | 4% / 8% / 12% | 提升备弹量4%/8%/12% |

自动校验：所有 3 级天赋的百分比类增益共 **77** 条，剔除 2 条探针行后 **75/75 全部命中**三个数字（`verify_outputs.py` 的 `scaling` 检查）。
绝对值类同样成立：`S15_bandge_CD_gain = -1.0` ↔ "减少绷带的冷却1秒/2秒/3秒"；`S_17_backpack_gain_bagequip_only = 4` ↔ "背包容量增加4格"；`S16_Tech_get_day_gain = 100` ↔ "科研点100点/200点/300点"。

**结论：mod 端 effect = value_per_level × 当前等级，负值表示减少。** 这条规则此前完全未知。

### 6.2 33 个一级节点 = 30 个 special 节点 + battle/survival/support 的第 11 层节点

`max_level == 1` 的行恰好 33 个：`1,2,3,13,14,15,25,26,27,37,38,39,49,50,51,61,62,63,73,74,75,85,86,87,97,98,99,109,110,111`（全部 special）+ `121,122,123`（第 11 层）。
设计文档只说"33 个节点只有 1 级、未指明是哪些"——现在这 33 个是**逐行确认**的，不是推测。

### 6.3 7 条前置链

| 行 | 名称 | 前置行 | 前置等级 | 层 | max_Lv |
|---|---|---|---|---|---|
| 64 | 进阶格斗训练 | 4（基础格斗训练） | 3 | 6 | 3 |
| 65 | 进阶弹道意识 | 5（基础弹道意识） | 3 | 6 | 3 |
| 67 | 进阶创伤训练 | 7（基础创伤训练） | 3 | 6 | 3 |
| 68 | 进阶求生训练 | 8（基础求生训练） | 3 | 6 | 3 |
| 70 | 进阶体能训练 | 10（基础体能训练） | 3 | 6 | 3 |
| 71 | 进阶射击训练 | 11（基础射击训练） | 3 | 6 | 3 |
| 125 | SDK follow | 124（SDK starter） | 2 | 2 | 3 |

即"基础 → 进阶"的升级链需要前置点满（3 级），与 `spell_check` 文案"开放后续技能（需点满）"一致。

### 6.4 第 11 层解锁条件

表中 121/122/123 与普通节点**没有区别**：`spell_need_spell_type=0`（无前置）、`spell_need_point=1`（1 点）、`spell_max_Lv=1`。
也就是说 **"单分类累计 51 点自动解锁第 11 层"这条规则不在数据表里**，只在蓝图代码里。mod 若要复刻，必须自己实现该阈值。

---

## 7. 行数差异：125 行 vs 设计文档 123 个

差异的 2 行是 **工具链探针行**，证据（全部为字面文本，非推测）：

| 行 id | `spill_name` | `spell_text` | `spell_chat` | 其他 |
|---|---|---|---|---|
| 124 | `SDK starter` | `SDK talent data probe` | **null** | battle / 层 2 / max 3 / 效果 `s01_movement_speed_gain%` ×0.125 |
| 125 | `SDK follow` | `SDK talent data probe` | **null** | 需要 124 达 2 级 / 层 2 / 效果同上 |

- 这 2 行是全部 125 行中**唯二的 ASCII 名字**，也是**唯二 `spell_chat` 为 null** 的行；
- `spell_text` 直白写着 "SDK talent data probe"（SDK 天赋数据探针）；
- 它们位于 `talent-stock/merged-readback-b`（验证构建的回读产物），说明是 SDK 工具链为验证数据通路而注入的测试行。

**结论：真实天赋 = 125 − 2 = 123，与设计文档完全一致。mod 载入时必须过滤 `row_id ∈ {124,125}`，否则战斗分支第 2 层会多出两个幽灵天赋。**
`talents_decoded.json` 的 `summary.fixture_rows` 记录了该判定及其规则；每行仍原样保留，不做删除。

---

## 8. 增益类型族 → 游戏内含义

key 形如 `s<族>_<属性>_gain[%]`。同一族的 key 共享同一个属性域，"%"表示百分比系数，不带 "%" 的是绝对值（秒 / 点 / 格）。下表覆盖"实际被天赋用到"的 63 个 key：

| 族 | 游戏内含义（由 key 名与中文描述确认） | 用到的 key（×出现次数） |
|---|---|---|
| S01 | 移动速度 / 瞄准移速 / 蹲伏移速 | `s01_movement_speed_gain%`×6<br>`s01_movement_speed_aim_gain%`×1 |
| S02 | 坠落伤害 | `s02_fall_DMG_gain%`×1 |
| S03 | 生命上限、生命防御（近战/枪械/魔法/其他） | `s03_HP_DEF_melee_gain%`×2<br>`s03_HP_DEF_gun_gain%`×2<br>`s03_HP_DEF_magic_gain%`×2<br>`s03_HP_DEF_other_gain%`×2<br>`s03_HP_max_gain`×1<br>`s03_HP_max_gain%`×1 |
| S04 | 护甲上限、护甲防御、护甲覆盖 | `S_04_armor_cover_rate_gain%`×3<br>`s04_armor_DEF_melee_gain%`×1<br>`s04_armor_DEF_gun_gain%`×1<br>`s04_armor_DEF_magic_gain%`×1<br>`s04_armor_DEF_other_gain%`×1<br>`04_armor_max_gain%`×1 |
| S05 | 护盾上限、护盾防御、护盾回复延迟 | `s05_shield_DEF_melee_gain%`×3<br>`s05_shield_DEF_gun_gain%`×3<br>`s05_shield_DEF_magic_gain%`×3<br>`s05_shield_DEF_other_gain%`×2<br>`s05_shield_reset_delay_gain`×1<br>`S_05_shield_max_gain_bag_equip_only`×1 |
| S06 | 耐力上限 / 回复 / 消耗 | `s06_stamina_reset_delay`×3<br>`s06_stamina_max_gain%`×2<br>`s06_stamina_cost_gain%`×2<br>`s06_stamina_reset_gain%`×1 |
| S07 | 忍痛(resistence)相关 | `s07_resistence_gain%`×2<br>`s07_resistence_reset_delay_gain`×2<br>`s07_resistence_gain`×1 |
| S08 | 闪避 | `s08_dodge_gain%`×3 |
| S09 | 换弹时间 | `s09_reloading_timer_gain%`×1 |
| S11 | 射击：散布 / 后坐 / 射速延迟 | `s11_shooting_recoil_gain%`×3<br>`s11_shooting_delay_gain%`×2<br>`s11_shooting_spread_gain%`×2<br>`s11_shooting_recoil_crouch_gain%`×1<br>`s11_shooting_spread_movement_gain%`×1 |
| S12 | 射程 / 枪械伤害 / 暴击 / 暴击伤害 | `s12_shooting_DMG_gain%`×7<br>`s12_shooting_range_gain%`×3<br>`s12_shooting_Crit_gain%`×3<br>`s12_shooting_Crit_DMG_gain%`×1 |
| S13 | 近战：伤害 / 消耗 / 暴击 / 攻速 / 翻滚 | `s13_melee_DMG_gain%`×4<br>`S13_melee_anim_rate%`×2<br>`s13_melee_Crit_gain%`×2<br>`s13_melee_cost_gain%`×1<br>`s13_rolling_cost_gain%`×1 |
| S14 | 背刺伤害 | `s14_back_hit_damage_gain%`×1 |
| S15 | 绷带冷却 / 治疗量 | `S15_bandge_CD_gain`×1<br>`S15_bandge_Heal_gain%`×1 |
| S16 | 经济：物品掉落 / 每日科研点 | `S16_item_loot_rate_gain%`×4<br>`S16_Tech_get_day_gain`×1 |
| S17 | 背包容量 | `S_17_backpack_gain_bagequip_only`×3<br>`S_17_backpack_gain`×1 |
| S18 | 技能伤害 / 技能 CD（含 U 技能） | `S_18_skill_damage_gain%`×3<br>`S_18_U_skill_damage_gain%`×1<br>`S_18_U_skill_CD_gain%`×1 |
| S19 | 弹药上限 / 备弹 / 食物回复 / 子弹效果 | `S19_ammo_pack_gain%`×7<br>`S19_ammo_max_gain%`×2<br>`S_19_S_bullet_effect_gain%`×1<br>`S19_food_healing_gain%`×1 |
| S20 | 自制子弹速率 | `S_20_make_bullet_rate%_gain%`×2 |
| S21 | 枪声噪音 / 蹲伏噪音 / 隐蔽 | `S_21_hide_gain%`×2<br>`S_21_noise_crouch_gain%`×1<br>`S_21_noise_gun_gain%`×1<br>`S_21noise_DEF_gain%`×1 |

未被任何天赋用到的 19 个 key（例如 `S16_price_store_gain%`、`S16_price_build_gain%`、`S16_price_weapon_attachment_gain%`、`S12_shooting_range_fall_gain%`、`S21…` 系列等）在 `talent_enums.json` → `spell_gain_type_Enum.name_to_display_key` 里可以查到全量 82 个。

---

## 9. 仍然未知 / 数据无法回答的部分

1. **64 个天赋的数值效果不在数据里**。这 64 行 `spell_gain_typevalue_per_LV` 为空 Map 且 `spell_have_script=true`，效果写在蓝图脚本中，纯数据解码无解。这是"天赋效果为空"最主要的原因（真实 123 行中 64 行，占 52%；有数据的只有 59 行）。
   - 其中 19 行是"数据 + 脚本"并存（有数值同时有脚本），42 行是纯数据（含 2 条探针行），其余 64 行必须是脚本。
2. **`spell_icon` 无法解析**。`spell_icon` 是 import 索引（-128~-250，123 个不同值），但该 dump **没有 Imports 表**（`SoftObjectPathList` 为空），因此无法把索引还原成路径。
   *未经验证的线索*（仅记录，未写入 JSON）：`NameMap` 中恰好有 **123** 个 `/Game/RoboBars/Textures/new/skill_icon/<x>-<nn>` 路径，行 1 的索引是 -128（最大值）且逐行递减，因此存在「图标路径按顺序与行 id 1..123 一一对应」的**假设**。该假设未经证实，需要从带 Imports 的原始 dump 验证后才能使用。
3. **单位没有独立字段**。百分比/秒/点/格的区别只能从 key 的 `%` 后缀与中文描述文本推断（`key_unit_hint` 字段就是这种推导，已标注来源）。
4. **`spell_class` 的 4=`05_master_effect`、5=`07_U_skill` 从未被任何行使用**；第 11 层的"51 点自动解锁"规则也不在表中（见 §6.4）。
5. **`table_skill_CD` / `UI_back_image_type` 无 JSON 转储**（见 §1），技能 CD 与 UI 背景类型无法解码。
6. `spell_check` 有 108 行为空、`spell_text_2` 全部为空——不是解码失败，是源数据本来就空。
7. **`spell_gain_type_Enum` 的 9 个编号空洞**（1-6、55、56、80）对应已被删除的增益类型，其原含义不可知。

---

## 10. 与 mod 现有 `talents.json` 的差异

对比 `src\main\resources\data\g2xmc\gameplay\talents.json`（123 节点，`effect` 全为 null）：

- **结构 100% 吻合**：123 个节点、category、layer 与解码结果**零差异**（脚本 `_check_mod_names.py` 校验）。
- **3 处名称与游戏原文不一致**（应改为右列）：

| 编号 | mod 现状 | 游戏表原文（`spill_name`） |
|---|---|---|
| 21 | 藏好自己 | **藏好自己，做好清理** |
| 107 | 枪载陀螺仪 | **枪载陀螺仪辅助稳定系统** |
| 122 | 河城尖端技术引领者 | **河童尖端技术引领者** |

- **`effect` 可从本报告直接填充**：真实 123 行中 **59 行**的数值现在已知（`talents_decoded.json` 的 `gains`；61 条含 2 条探针行），另外 **64 行**无数据效果、全部 `spell_have_script=true`（效果在蓝图里）。

---

## 11. 复现与自校验

```bat
cd /d D:\G2_Depart_Minecraft_Version\tools\gameplay\decoded
set PYTHONIOENCODING=utf-8
python decode_talents.py     :: 重新生成 talents_decoded.json / talent_enums.json / talents_stats.json
python verify_outputs.py     :: 独立复核，应为 ALL CHECKS PASSED
```

`verify_outputs.py` 的断言（全部通过，0 失败）：

- 行数 125、行 id 唯一且为 "1"~"125" 顺序、与源表行数一致；
- **逐行回源比对**：125 行的 gains（enum + 浮点按 float32 位模式比）、`spill_type`/`spell_max_Lv`/`spill_floor`/`spell_need_point`/`spill_name` 与源 dump **完全一致（0 处不符）**；
- 每一条增益都能解析出枚举序数与 DisplayNameMap key（0 条悬空）；
- 33 个一级节点、探针行为 124/125、`spell_type == row_id`、effect_kind 四类合计 125；
- 枚举条目数 83/7/9 与源资产一致、序数 0 = `NewEnumerator9` → `s00_none`（复现任务给定的格式约定）；
- **缩放校验 75/75**：`value_per_level × 1/2/3` 的三个数字都出现在该行中文描述中；
- UI 表里唯一无法解析的枚举值只属于缺失转储的 `UI_back_image_type`。

---

## 12. 文件清单

| 文件 | 内容 |
|---|---|
| `tools/gameplay/decoded/talents_decoded.json` | 125 个天赋对象（含 gains/前置/层/等级/文案/缺失标注）＋ `summary`、`field_map`、`notes` |
| `tools/gameplay/decoded/talent_enums.json` | 3 个枚举的 `index_to_name`（按序数）、`name_to_index`、`name_to_display_key`，`UI_back_image_type` 缺失说明，UI 表 schema 与其枚举用法 |
| `tools/gameplay/decoded/talents_stats.json` | 全部统计数字、枚举空洞、**证据行号（含 125 行逐行行号）**、校验结果 |
| `tools/gameplay/decoded/decode_talents.py` | 解码脚本（仅标准库） |
| `tools/gameplay/decoded/verify_outputs.py` | 独立复核脚本（仅标准库） |
| `tools/gameplay/decoded/TALENTS-REPORT.md` | 本报告 |
