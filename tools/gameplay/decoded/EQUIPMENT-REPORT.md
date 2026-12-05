# G2 Depart 装备系统解码报告

生成脚本：`tools/gameplay/decoded/decode_equipment.py`（产出 4 个 JSON）＋ `report_equipment.py`（本报告）＋ `verify_equipment.py`（独立复核，26 项全 PASS）

产出文件（全部在 `tools/gameplay/decoded/`）：

| 文件 | 内容 | 规模 |
|---|---|---|
| `equipment_decoded.json` | 装备主表全量 1516 行 + 35 列 schema + 14 个枚举 | 12.6 MB |
| `equipment_enums.json` | 14 个枚举（值→条目名→可读名）+ 13 个结构体 + 品质颜色 | 47.2 KB |
| `equipment_affixes.json` | 55 条词条字典、220 条随机范围、76 个强化部件、价格表、掉落权重表 | 387.2 KB |
| `equipment_sets.json` | 75 套套装（定义 + 逐档加成 + 预渲染中文） | 299.3 KB |
| `equipment_verify.json` | 独立复核结果 + 行号证据 | 3.4 KB |
| `raw/<Asset>/<Asset>.json` | 从游戏 pak 只读取出的原始 UAssetGUI 转储（36 个资产） | 目录 |

数据只读区：`D:\G2Depart_ModVersion`（本次**未写入、未修改**该目录任何文件；pak 只做 `repak get` 取单文件，解包产物全部落在本工具的 `raw/` 目录）

---

## 0. 一句话结论

装备系统的**分类与字典已经完全解码**：1516 行物品里有 **666 件装备**，分成 **12 个槽位类别**、**6 档品质**；词条字典 **55 条**、随机词条范围 **220 条**（55×4）、套装 **75 套**、强化部件 **76 个**，每条词条都带中文名、正负号与单位，可以直接搬进 Mod。

但必须提前讲清楚三条**硬事实**，否则会照着"应该有词条/套装"去做而踩空：

1. **主表里没有任何一行的词条数据。** 6 个词条 Map 字段（`item_gain_state_106`、`item_gain_N_state_107`、`item_gain_type_104`、`item_gain_N_type_105`、`Mics_UG_mod_gain_state_157`、`Misc_UG_mod_gain_type_160`）在 **1516 行 × 6 = 9096 个 Map 里全部是 `"Value": []`**，即"有词条数据的行数 = **0**"。词条不是写在物品上的固定值，只能来自随机表（§6）。
2. **套装没有归属。** `item_suit_type_162` 在 **1516/1516 行都是 `-1`**。75 套的定义（名字、说明、2/3/4 件套分档加成、预渲染中文）完整，但**"哪件装备属于哪一套"在整个数据里查不到**（§7.4）。
3. **35 列里只有 11 列有真实变异数据**，其余 24 列是常量占位（价格全 0、需求等级全 0、实例 ID 全 0、描述全 null、种族全 tengu、镶嵌结构全 none/black）。真正带信息的只有：行序号、大类、槽位、3 个子类、名字、品质、以及 4 个掉落 TAG 字段。

---

## 1. 数据来源（绝对路径 + 行号证据）

### 1.1 主表

| 项 | 值 |
|---|---|
| 路径 | `D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\runtime-daily-author-stages-0.2.37\fusion\source\stock\table_EQ_info.uasset.json` |
| 字节数 | 51,708,174 |
| 行数（文本行） | 1,104,491 |
| SHA-256 | `0f61d6e96b25a96a4f287adcd0a27bd4babfcb01f81650994ac688d6e3780c86` |
| 行结构体 | `STR_equipment_loco` |
| 行数（数据行） | **1516** |
| 列数 | **35**（每行都是 35 个属性，无一缺列） |

**转储可信性（已证明）**：把 pak 里的原件 `G2_depart/Content/player_character_BP/00_char_bp/item_sys/01_equipment/table_EQ_info/table_EQ_info.uasset + .uexp`（25,019 + 2,993,115 字节）取出后用 UAssetGUI 1.1.0 `tojson VER_UE4_27` 重转，得到 **51,708,174 字节、SHA-256 `0f61d6e9…80c86`**，与主表 dump **逐字节相同**。也就是说这份 51 MB 的 dump 就是 v1.0.52 正式版资产本身，不存在"转储被裁剪/清空"的可能。

### 1.2 行号证据（`table_EQ_info.uasset.json`）

| 行号 | 内容 |
|---|---|
| `:1759` | `"Data": [`（第一个数据行开始） |
| `:1762` | `"StructType": "STR_equipment_loco"`（行结构体） |
| `:1802` | `item_class_main_5_…` 物品大类（枚举 item_type_0_main_Enum） |
| `:1815` | `item_class_self_EQ_131_…` 槽位（枚举 item_type_1_Equip_Enum） |
| `:1851` | `item_name_11_…` 中文名（首行值 = 重型战斗手铠，见 :1858） |
| `:1876` | `item_LV_28_…` 品质（枚举 item_type_1_Equip_LV_Enum） |
| `:1930` | `item_suit_type_162_…` 套装归属，`:1937` 值 = `-1` |
| `:1945` | `item_gain_state_106_…` 属性词条 Map，`:1941` 值 = `[]` |
| `:1959` | `item_gain_N_state_107_…`，`:1955` 值 = `[]` |
| `:1973` | `item_gain_type_104_…`，`:1969` 值 = `[]` |
| `:1987` | `item_gain_N_type_105_…`，`:1983` 值 = `[]` |
| `:2024` | `S_item_sock_type_color_95_…` 镶嵌结构体，`:2036/:2049` 全 NewEnumerator15 |
| `:2147` | `Mics_UG_mod_gain_state_157_…` 已装部件属性 Map，`:2143` 值 = `[]` |
| `:2161` | `Misc_UG_mod_gain_type_160_…`，`:2157` 值 = `[]` |
| `:2294` | `TAG_item_loot_map_value_175_…` 按地图掉落权重数组（有数据） |

### 1.3 枚举 / 套装 / 词条表的来源（不在任何 JSON 转储里，从 pak 现取）

全盘扫描 `D:\G2Depart_ModVersion` 的 **114,423 个文件**，`.uasset.json` 转储只有 **111 个不同资产**，其中与装备相关的只有 `item_type_1_Equip_LV_Enum` 和 `STR_EQ_LV_color` 两个。`EQ_gain_type_ENUM`、`item_type_1_Equip_Enum`、`table_EQ_suit_info`、`table_gain_type_data` 等**都没有任何 JSON 转储**，因此改从正式版 pak 取原件：

```
pak  : D:\G2Depart_ModVersion\G2_depart_v1.0.52\G2_depart\Content\Paks\G2_depart-WindowsNoEditor.pak
        (15,052,880,107 字节, 未加密)
工具 : D:\G2Depart_ModVersion\tools\repak-v0.2.3\repak.exe          (get, 单文件取流)
       D:\G2Depart_ModVersion\tools\UAssetGUI-v1.1.0\UAssetGUI.exe  (tojson VER_UE4_27)
产物 : tools/gameplay/decoded/raw/<Asset>/<Asset>.json  （36 个资产，原样保存，可复查）
```

| pak 内路径（`G2_depart/Content/player_character_BP/00_char_bp/item_sys/` 之下） | 作用 |
|---|---|
| `00_main_data/item_type_0_main_Enum` | 物品大类（Class_Equipment/Use/Misc） |
| `00_main_data/item_type_1_Equip_Enum` | **12 个装备槽位**（本报告 §4 的核心） |
| `00_main_data/item_type_1_Equip_LV_Enum` | 品质 6 档 |
| `00_main_data/item_type_1_Equip_Sock_type_Enum / _Sock_color_Enum` | 袜子类型/颜色 |
| `00_main_data/item_type_2_Use_Enum / item_type_3_Misc_Enum` | 消耗/杂物子类 |
| `00_main_data/table_loot_LV_random` | 品质掉落权重（6 行） |
| `01_equipment/data/EQ_gain_type_ENUM` | **55 条词条 + 0_none + MAX** |
| `01_equipment/data/EQ_gain_state_ENUM` | 属性系数 STR/VIT/DEX/AGI/INT/POW |
| `01_equipment/data/EQ_gain_unit_ENUM` | 词条单位 %、S、value、degree、block |
| `01_equipment/data/EQ_gain_type_random_ENUM` | 随机档位 random/small/normal/big |
| `01_equipment/data/table_gain_type_data` | 词条字典 55 行（中文名/正负/单位） |
| `01_equipment/data/table_gain_type_random` | 随机范围 220 行 |
| `01_equipment/data/STR_equipment_loco(_PASS)` | 行结构体（35 / 43 字段） |
| `00_suit_sys/table_EQ_suit_info(_show)` | 75 套套装定义 / 75 套中文展示 |
| `03_Misc/EQ_equip_upgrade_mod/table_UG_mod` | 76 个强化部件 |
| `0A_price/table_price_info` | 按品质的价格表（6 行） |
| `color_data/STR_EQ_LV_color(_dark)` | 品质颜色（6 色 × 亮/暗） |

---

## 2. 表结构：每行 35 列（逐列 schema）

行 = `StructPropertyData`（`StructType = STR_equipment_loco`），`Name` = 行 id（`"1"`…`"1516"`），`Value` = 35 个属性对象。属性名带 `_<编号>_<32位GUID>` 后缀（UAssetAPI 的命名冲突消歧），`equipment_decoded.json` 里 **原样保留**，另外给出 `meta.column_map`（原名→去后缀名）。

| # | 属性名（去后缀） | 类型 | 枚举 / 键值 | 唯一值（1516 行） | 结论 |
|---|---|---|---|---|---|
| 1 | `item_index_2` | Int |  | 1 | 未使用（全为 -1） |
| 2 | `item_index_state_144` | Int |  | 1516 | 行序号（全局物品流水号，恒等于行 id，1516/1516 已验证） |
| 3 | `item_class_main_5` | Byte | `item_type_0_main_Enum` | 3 | 物品大类（3 个值：装备/消耗/杂物） |
| 4 | `item_class_self_EQ_131` | Byte | `item_type_1_Equip_Enum` | 12 | 装备槽位类别（12 个）（只有 main=装备 的行有意义） |
| 5 | `item_class_self_USE_129` | Byte | `item_type_2_Use_Enum` | 3 | 消耗品子类（非消耗行统一填 0 值） |
| 6 | `item_class_self_MISC_130` | Byte | `item_type_3_Misc_Enum` | 6 | 杂物子类（非杂物行统一填 0 值） |
| 7 | `item_name_11` | Str |  | 1461 | 中文名（1461 个唯一名） |
| 8 | `item_text_13` | Str |  | 1 | 描述（**全部为 null**） |
| 9 | `item_LV_28` | Byte | `item_type_1_Equip_LV_Enum` | 6 | 品质（6 档）（6 个值） |
| 10 | `item_LV_need_31` | Int |  | 1 | 等级需求（**全为 0**） |
| 11 | `item_price_money_22` | Float |  | 1 | 信用点价格（**全为 0**（真实价格按品质查 table_price_info）） |
| 12 | `item_price_bullet_23` | Float |  | 1 | 子弹（材料）价格（**全为 0**） |
| 13 | `item_price_tech_point_122` | Float |  | 1 | 科技点价格（**全为 0**） |
| 14 | `item_suit_type_162` | Int |  | 1 | 套装归属（**全为 -1**（75 套无归属，见 §7）） |
| 15 | `item_gain_state_106` | Map | `Map<ByteProperty,FloatProperty>` | 1 | 属性词条 Map&lt;Byte,Float&gt;（**1516/1516 空**） |
| 16 | `item_gain_N_state_107` | Map | `Map<ByteProperty,FloatProperty>` | 1 | 负数/负面属性词条 Map（**1516/1516 空**） |
| 17 | `item_gain_type_104` | Map | `Map<ByteProperty,FloatProperty>` | 1 | 类型词条 Map&lt;Byte,Float&gt;（**1516/1516 空**） |
| 18 | `item_gain_N_type_105` | Map | `Map<ByteProperty,FloatProperty>` | 1 | 负面类型词条 Map（**1516/1516 空**） |
| 19 | `item_upgrade_LV_current_113` | Int |  | 1 | 强化等级（当前）（**全为 0**） |
| 20 | `item_upgrade_LV_max_141` | Int |  | 1 | 强化等级（上限）（**全为 0**） |
| 21 | `S_item_sock_type_color_95` | Struct | `item_type_1_Equip_Sock_type_STR` | 1 | 袜子类型+颜色结构体（**全为 sock_0_none / sock_black**） |
| 22 | `item_ID_111` | Int |  | 1 | 实例 ID（**全为 0**） |
| 23 | `bag_slot_ID_116` | Int |  | 1 | 背包槽位（**全为 -1**） |
| 24 | `bag_gain_119` | Int |  | 1 | 背包增益（**全为 0**） |
| 25 | `item_reset_HP_124` | Float |  | 1 | 重置生命值（**全为 0**） |
| 26 | `item_race_text_135` | Str |  | 1 | 种族文本（**全部为 null**） |
| 27 | `item_race_138` | Byte | `EQ_race_type_ENUM` | 1 | 种族（**全为 tengu(0)**） |
| 28 | `Mics_UG_mod_enable_use_equip_class_154` | Byte | `EQ_UG_mod_use_equip_class` | 1 | 可装强化部件的装备类别（**全为 mod_use_all(0)**） |
| 29 | `Mics_UG_mod_gain_state_157` | Map | `Map<ByteProperty,FloatProperty>` | 1 | 已装部件的属性 Map（**1516/1516 空**） |
| 30 | `Misc_UG_mod_gain_type_160` | Map | `Map<ByteProperty,FloatProperty>` | 1 | 已装部件的类型 Map（**1516/1516 空**） |
| 31 | `Misc_UG_mod_gain_bag_161` | Int |  | 1 | 部件占格（**全为 0**） |
| 32 | `TAG_item_loot_get_value_171` | Struct | `STR_item_loot_TAG_get_value` | 6 | 掉落来源开关（3 个 bool）（6 种组合，有数据） |
| 33 | `TAG_item_loot_4_value_172` | Struct | `STR_item_loot_TAG_value` | 203 | 4 种族掉落权重（4 个 int）（203 种组合，有数据） |
| 34 | `TAG_item_loot_map_value_175` | Array | `Array<Struct>` | 101 | 按地图的掉落权重数组（101 种组合，489 行非空） |
| 35 | `TAG_item_loot_enemy_value_176` | Array | `Array<Struct>` | 32 | 按敌人队伍的掉落权重数组（32 种组合，222 行非空） |

> 说明：唯一值按"去掉 Map 内容只看类型与长度"的方式计数，所以 6 个空 Map 的唯一值是 1（全是空）。

---

## 3. 行数总账

| 大类 | 枚举值 | 行数 |
|---|---|---|
| Class_Equipment | — | 666 |
| Class_Use | — | 105 |
| Class_Misc | — | 745 |
| **合计** | | **1516** |

- 装备（`Class_Equipment`，枚举 value = 0）= **666 件**，与"666 items"完全吻合。
- 消耗（`Class_Use`，value = 1）105 行：食物 103、绷带 1、道具 1。
- 杂物（`Class_Misc`，value = 2）745 行：货币/材料 443、金属弹药 137、强化部件 76、科技数据 43、甜味弹药 36、VIP 科技数据 10。
- 行 id = `1`…`1516` **连续无缺口**；`item_index_state_144` 恒等于行 id（1516/1516 验证通过），可以当"全局物品序号"用。
- `item_name_11` 只有 **1461 个唯一值**：55 行重名（最多的是"魔女的迷之药剂"出现 41 次，属于不同行的消耗品）。

---

## 4. 12 个槽位类别（核心）

`item_class_self_EQ_131` 是 `item_type_1_Equip_Enum` 的 Byte 值。**该枚举只有 12 个有效条目（+ `item_type_1_Equip_MAX`）**，正好是 12 个槽位类别：

| byte 值 | 枚举条目名（asset 原名） | 可读名（DisplayNameMap） | 语义 | 件数 | 中文样例 |
|---|---|---|---|---|---|
| **0** | `NewEnumerator0` | `Class_1_Equip_1_glove` | 手部（手套/手铠） | **52** | 重型战斗手铠、魔法使的战斗手套、红梦的遗传 |
| **1** | `NewEnumerator3` | `Class_1_Equip_2_cloth` | 腰部（腰带/束带） | **59** | 草编竹筒腰带、及风透羽、业力腰带 |
| **2** | `NewEnumerator4` | `Class_1_Equip_3_specal_1_WEP` | 主武器类（特殊 1 / 攻击类） | **66** | 外界人的核导弹、河童改制月兔单兵电池、测试型磁链天球 |
| **3** | `NewEnumerator5` | `Class_1_Equip_4_knife` | 副武器/匕首 | **56** | 黑爪刮胡刀、河童工程队万用改锥、神偷的多功能匕首 |
| **4** | `NewEnumerator6` | `Class_1_Equip_5_jacket` | 上装（外套/罩袍/夹克） | **62** | 阴煞外套、沃兰提斯·幽邃风暴、钢羽皮夹克 |
| **5** | `NewEnumerator7` | `Class_1_Equip_6_specal_2_DEF` | 下装/腿甲（特殊 2 / 防御类） | **68** | 放血尖牙、艾吉斯·星核震荡、大三千 |
| **6** | `NewEnumerator8` | `Class_1_Equip_7_shield` | 护盾发生器（仅 6 件） | **6** | 绝缘式封闭磁流产生器、多极式磁场发生器、单极式磁场发生器 |
| **7** | `NewEnumerator9` | `Class_1_Equip_8_Armor` | 护甲（肩甲/胸甲） | **52** | 镶钉护肩、隐修士的布甲片、征战者的胸甲 |
| **8** | `NewEnumerator10` | `Class_1_Equip_9_backpack` | 背包/挎包 | **46** | 皮质钱夹、湮灭的死士挂包、皮质长钱夹 |
| **9** | `NewEnumerator11` | `Class_1_Equip_10_color` | 涂装（皮肤，全部 LV_1） | **119** | 涂装「梦星琉璃」、涂装「新风幻想」、涂装「轻空」 |
| **10** | `NewEnumerator12` | `Class_1_Equip_11_sock` | 袜子（全部 LV_1） | **11** | 透明裤袜、白色短袜、黑色短袜 |
| **11** | `NewEnumerator13` | `Class_1_Equip_12_specal_3_MAGE` | 饰品类（特殊 3 / 魔法类） | **69** | 高倍率广角取景仪、同步增幅发卡、单兵腰后外骨骼 |
| | | | **合计** | **666** | |

### 4.1 枚举的"值"到底是什么（很重要，别用条目名当索引）

`item_type_1_Equip_Enum` 的条目名是 `NewEnumerator0, NewEnumerator3, NewEnumerator4, … NewEnumerator13`，**中间缺 1、2**；但枚举项在资产里的**序数（= 序列化到字节里的值）是 0..11 连续的**。证据是编辑器里的显示名自带真实编号，且与序数一一对应：`Class_1_Equip_1_glove`（序数 0 = 第 1 槽）…`Class_1_Equip_12_specal_3_MAGE`（序数 11 = 第 12 槽）。

同样的规律在其它枚举上都能复现，因此可以确认"**条目名里的 N ≠ 存储值，存储值 = 条目序数**"：

| 枚举 | 条目名 | 序数（存储值） | 显示名 |
|---|---|---|---|
| `EQ_gain_type_ENUM` | `NewEnumerator52` | **0** | `0_none` |
| `EQ_gain_type_ENUM` | `NewEnumerator0` | **1** | `1_EQ_shooting_DMG` |
| `EQ_gain_type_ENUM` | `NewEnumerator1` | **2** | `1_EQ_shooting_delay` |
| `EQ_gain_type_ENUM` | `NewEnumerator2` | **3** | `1_EQ_shooting_range` |
| `item_type_1_Equip_Sock_type_Enum` | `NewEnumerator15` | **0** | `sock_0_none` |
| `item_type_1_Equip_Sock_type_Enum` | `NewEnumerator0` | **1** | `sock_1_short` |
| `item_type_1_Equip_Sock_type_Enum` | `NewEnumerator3` | **2** | `sock_2_middle` |
| `item_type_1_Equip_Sock_type_Enum` | `NewEnumerator4` | **3** | `sock_3_long` |
| `EQ_gain_state_ENUM` | `NewEnumerator19` | **0** | `0_none` |
| `EQ_gain_state_ENUM` | `NewEnumerator0` | **1** | `STR` |
| `EQ_gain_state_ENUM` | `NewEnumerator15` | **2** | `VIT` |
| `EQ_gain_state_ENUM` | `NewEnumerator16` | **3** | `DEX` |
| `item_type_3_Misc_Enum` | `NewEnumerator0` | **0** | `Class_3_Misc_1_ammo_metal` |
| `item_type_3_Misc_Enum` | `NewEnumerator15` | **1** | `Class_3_Misc_2_ammo_sweet` |
| `item_type_3_Misc_Enum` | `NewEnumerator16` | **2** | `Class_3_Misc_3_money_prop` |
| `item_type_3_Misc_Enum` | `NewEnumerator17` | **3** | `Class_3_Misc_4_tech_data` |

`equipment_decoded.json` 里每个 Byte 枚举都同时给出 `value`（序数 = 存储值）、`raw`（条目名）、`legacy_suffix`（条目名里的 N，仅供对账）三者，Mod 侧应使用 `value`。

---

## 5. 品质（6 档）、颜色、价格、掉落权重

`item_LV_28` = `item_type_1_Equip_LV_Enum`，**6 档**（`LV_6_forget` 应为"忘却/遗物"档，编号在显示名里就是 1..6）：

| value | 显示名 | 颜色（R,G,B,A） | 价格（信用点 / 子弹） | 掉落权重 | 装备件数 |
|---|---|---|---|---|---|
| **0** | `LV_1_bad` | (0.800, 0.800, 0.800, 0.800) | 100 / 60 | 0.3689 | 186 |
| **1** | `LV_2_nomal` | (0.056, 0.800, 0.060, 0.800) | 130 / 90 | 0.3085 | 64 |
| **2** | `LV_3_good` | (0.031, 0.255, 0.800, 0.800) | 175 / 135 | 0.2292 | 67 |
| **3** | `LV_4_very_good` | (0.800, 0.100, 0.489, 0.800) | 245 / 180 | 0.0646 | 107 |
| **4** | `LV_5_epic` | (0.800, 0.380, 0.031, 0.800) | 355 / 270 | 0.0215 | 93 |
| **5** | `LV_6_forget` | (0.800, 0.035, 0.035, 0.800) | 600 / 360 | 0.0072 | 149 |

- 价格在物品行里**全是 0**，真实价格按品质从 `table_price_info` 查（上表"价格"列）；科技点价格 `item_price_tech_point_122` 在物品行里也是 0，`table_price_info` 里没有科技点列 → 科技点价格不可得。
- 掉落权重 6 档合计 ≈ 0.9999，即"先滚品质、再在品质内挑物品"的模型；另外 `00_main_data/table_loot_LV_random_skin_sock_all` 存在（本次未解码，见 §9）。
- 每槽位的品质分布（行=槽位，列=LV_1…LV_6）：

| 槽位 | LV_1_bad | LV_2_nomal | LV_3_good | LV_4_very_good | LV_5_epic | LV_6_forget | 合计 |
|---|---|---|---|---|---|---|---|
| 0 glove | 8 | 6 | 6 | 12 | 12 | 8 | 52 |
| 1 cloth | 7 | 8 | 6 | 13 | 12 | 13 | 59 |
| 2 WEP | 8 | 3 | 5 | 8 | 10 | 32 | 66 |
| 3 knife | 9 | 7 | 12 | 10 | 9 | 9 | 56 |
| 4 jacket | 3 | 8 | 9 | 13 | 9 | 20 | 62 |
| 5 DEF | 4 | 7 | 6 | 16 | 13 | 22 | 68 |
| 6 shield | 1 | 1 | 1 | 1 | 1 | 1 | 6 |
| 7 Armor | 5 | 8 | 3 | 12 | 13 | 11 | 52 |
| 8 backpack | 5 | 9 | 12 | 9 | 6 | 5 | 46 |
| 9 color | 119 | 0 | 0 | 0 | 0 | 0 | 119 |
| 10 sock | 11 | 0 | 0 | 0 | 0 | 0 | 11 |
| 11 MAGE | 6 | 7 | 7 | 13 | 8 | 28 | 69 |
| **合计** | 186 | 64 | 67 | 107 | 93 | 149 | **666** |

---

## 6. 词条（affix）是怎么存的：固定 vs 随机

### 6.1 表内固定词条：**0 行有数据**

主表用 6 个 `Map<ByteProperty, FloatProperty>` 存词条：

| 字段 | 语义（按名字与上下文） | 空行数 |
|---|---|---|
| `item_gain_state_106` | 属性词条：key = EQ_gain_state_ENUM（STR/VIT/DEX/AGI/INT/POW） | **1516 / 1516** |
| `item_gain_N_state_107` | 同上，N = negative/负面 | **1516 / 1516** |
| `item_gain_type_104` | 类型词条：key = EQ_gain_type_ENUM（55 种） | **1516 / 1516** |
| `item_gain_N_type_105` | 同上，负面 | **1516 / 1516** |
| `Mics_UG_mod_gain_state_157` | 已装强化部件提供的属性词条 | **1516 / 1516** |
| `Misc_UG_mod_gain_type_160` | 已装强化部件提供的类型词条 | **1516 / 1516** |

验证脚本用独立第二次遍历确认：**9096 个 Map 全部为空（0 个非空）**，即"有词条数据的行数 = **0**"，对 666 件装备同样是 **0**。所以**不存在"每件装备写死若干词条"的数据**；`item_gain_*` 这 4 列在 v1.0.52 是**只有 schema 没有值的占位列**。

> 同样的空占位还有 `Mics_UG_mod_gain_state_157 / Misc_UG_mod_gain_type_160`（部件槽位缓存），以及 `item_upgrade_LV_current/max`（全 0）——强化/镶嵌系统在这一版数据里没有落下任何运行时状态。

### 6.2 词条字典：55 条（可直接搬进 Mod）

`table_gain_type_data`（行结构 `STR_gain_type_table`）**55 行**，一型一条，四列：`gain_type`（词条枚举）、`gain_type_text`（中文名）、`plus_is_gain?`（是否增益）、`gain_unit`（单位枚举）。字典与 `EQ_gain_type_ENUM`（56 项 = `0_none` + 55 条 + `MAX`）完全对齐。

| value | 显示名 | 中文 | 正/负 | 单位 |
|---|---|---|---|---|
| 1 | `1_EQ_shooting_DMG` | 枪械伤害 | 增益 + | `%` |
| 2 | `1_EQ_shooting_delay` | 武器射速 | 增益 + | `%` |
| 3 | `1_EQ_shooting_range` | 有效射程 | 增益 + | `%` |
| 4 | `1_EQ_shooting_spread` | 子弹散布 | 减益 − | `%` |
| 5 | `1_EQ_reload_timer` | 换弹速度 | 增益 + | `%` |
| 6 | `1_EQ_switch_weapon_timer` | 切枪速度 | 增益 + | `%` |
| 7 | `1_EQ_shooting_recoil` | 后坐力 | 减益 − | `%` |
| 8 | `2_EQ_ammo_mag` | 弹容量 | 增益 + | `%` |
| 9 | `2_EQ_ammo_pack` | 备弹量 | 增益 + | `%` |
| 10 | `3_EQ_melee_DMG` | 近战伤害 | 增益 + | `%` |
| 11 | `3_EQ_melee_speed` | 近战攻速 | 增益 + | `%` |
| 12 | `4_EQ_skill_DMG` | 技能伤害 | 增益 + | `%` |
| 13 | `5_EQ_Crit_rate_p` | 暴击率 | 增益 + | `%` |
| 14 | `5_EQ_Crit_DMG` | 暴击伤害倍率 | 增益 + | `%` |
| 15 | `6_EQ_shield` | 护盾容量 | 增益 + | `value` |
| 16 | `6_EQ_shield_p` | 护盾容量 | 增益 + | `%` |
| 17 | `6_EQ_shield_reset_delay` | 护盾回复延迟 | 减益 − | `S` |
| 18 | `6_EQ_shield_angle` | 护盾角度 | 增益 + | `degree` |
| 19 | `7_EQ_armor` | 护甲容量 | 增益 + | `value` |
| 20 | `7_EQ_armor_p` | 护甲容量 | 增益 + | `%` |
| 21 | `7_EQ_Armor_cover` | 护甲覆盖率 | 增益 + | `%` |
| 22 | `8_EQ_HP` | 生命值 | 增益 + | `value` |
| 23 | `8_EQ_HP_p` | 生命值 | 增益 + | `%` |
| 24 | `9_EQ_bandge_CD` | 绷带冷却 | 减益 − | `S` |
| 25 | `9_EQ_healing_rate` | 受回复量 | 增益 + | `%` |
| 26 | `10_EQ_DEF_shield` | 护盾防御效率 | 增益 + | `%` |
| 27 | `10_EQ_DEF_armor` | 护甲防御效率 | 增益 + | `%` |
| 28 | `10_EQ_DEF_HP` | 血肉防御效率 | 增益 + | `%` |
| 29 | `11_EQ_DEF_other` | 所受环境伤害 | 减益 − | `%` |
| 30 | `12_EQ_back_HIT_DEF` | 受背击伤害 | 减益 − | `%` |
| 31 | `13_EQ_dodge` | 回避率 | 增益 + | `%` |
| 32 | `14_EQ_rolling_GOD_timer` | 翻滚无敌帧长度 | 增益 + | `S` |
| 33 | `15_EQ_noise` | 行动造成声响 | 减益 − | `%` |
| 34 | `15_EQ_hide` | 隐蔽 | 增益 + | `%` |
| 35 | `16_EQ_stamina` | 耐力 | 增益 + | `value` |
| 36 | `16_EQ_stamina_p` | 耐力 | 增益 + | `%` |
| 37 | `16_EQ_stamina_reset_delay` | 耐力回复延迟 | 减益 − | `S` |
| 38 | `16_EQ_stamina_reset` | 耐力回复速度 | 增益 + | `%` |
| 39 | `16_EQ_stamina_cost` | 耐力消耗 | 减益 − | `%` |
| 40 | `17_EQ_resistence` | 忍痛上限 | 增益 + | `value` |
| 41 | `17_EQ_resistence_p` | 忍痛上限 | 增益 + | `%` |
| 42 | `17_EQ_resistence_reset_timer` | 消痛延迟 | 减益 − | `%` |
| 43 | `18_EQ_move_speed` | 移动速度 | 增益 + | `%` |
| 44 | `19_EQ_skill_CD` | 主动技能冷却 | 减益 − | `%` |
| 45 | `19_EQ_U_skill_CD` | 必杀技冷却 | 减益 − | `%` |
| 46 | `20_EQ_item_loot_rate_p` | 物品掉落率 | 增益 + | `%` |
| 47 | `20_EQ_EXP_rate_p` | 经验值获取量 | 增益 + | `%` |
| 48 | `20_EQ_money_loot_rate_p` | 信用点获取量 | 增益 + | `%` |
| 49 | `21_EQ_backpack_slot` | 背包容量 | 增益 + | `block` |
| 50 | `22_EQ_make_bullet_rate_p` | 子弹原料拆解率 | 增益 + | `%` |
| 51 | `23_EQ_death_cost` | 死亡惩罚 | 减益 − | `%` |
| 52 | `6_EQ_shield_reset_p` | 护盾回复速率 | 增益 + | `%` |
| 53 | `10_EQ_DEF_melee` | 对近战防御效率 | 增益 + | `%` |
| 54 | `10_EQ_DEF_gun` | 对枪弹防御效率 | 增益 + | `%` |
| 55 | `10_EQ_DEF_magic` | 对魔法防御效率 | 增益 + | `%` |

- 单位分布：`%` 44 条、`value` 5 条、`S` 4 条、`degree` 1 条、`block` 1 条。
- 正负：增益 42 条、减益 13 条（减益如"子弹散布""后坐力""护盾回复延迟""耐力消耗""死亡惩罚"）。
- 显示名前缀的数字就是分组（1=枪械、2=弹药、3=近战、4=技能、5=暴击、6=护盾、7=护甲、8=生命、9=治疗、10=各类防御效率、11=环境、12=背击、13=回避、14=翻滚、15=潜行、16=耐力、17=忍痛、18=移速、19=技能冷却、20=收益、21=背包、22=拆解、23=死亡惩罚）。

### 6.3 随机词条：220 档范围表

`table_gain_type_random`（`STR_gain_type_random`）**220 行 = 55 词条 × 4 档**：每行 = `random_gain_type`（哪条词条）+ `random_gain_size`（档位：`random/small/normal/big`）+ `random_value_min` / `random_value_max`（浮点范围，直接用原生小数，如 0.01~0.04 表示 1%~4%）。

| 档位（value） | 行数 | 例（枪械伤害 1_EQ_shooting_DMG） |
|---|---|---|
| `random`(0) | 55 | 0.0100 ~ 0.0400 |
| `small`(1) | 55 | 0.0100 ~ 0.0100 |
| `normal`(2) | 55 | 0.0100 ~ 0.0200 |
| `big`(3) | 55 | 0.0200 ~ 0.0400 |

### 6.4 结论：词条是"随机生成"而不是"固定写在物品上"

把三件事放在一起看：

1. 物品行的 4 个词条 Map **全空**（0/1516 行）；
2. 词条字典（55 条，带中文/单位/正负）与随机范围表（220 档）**完整且有值**；
3. `EQ_gain_type_random_ENUM` 提供 `random/small/normal/big` 四档"词条尺寸"，而 `EQ_gain_type_ENUM` 的 `0_none` 明确排在 value = 0（未附词条的默认值）。

因此实现上的正确模型是：**装备本体不带词条值；词条是在掉落/生成时按"品质 → 词条档位 → 随机范围"从字典表里滚出来的**（`item_gain_*` 只是运行时把滚出来的结果缓存回物品存档的字段，所以数据表里是空的）。Mod 侧照抄这张字典表 + 范围表就能复刻出同构的词条系统；不必去物品行里找词条。

---

## 7. 套装：75 套（有定义，无归属）

### 7.1 表结构

`table_EQ_suit_info`（行结构 `STR_EQ_suit`，**75 行**，行 id = `1`…`75`，`suit_index` = 1…75 与行 id 一致）：

| 列 | 类型 | 含义 |
|---|---|---|
| `suit_index_5` | Int | 套装序号 1..75（= 行 id） |
| `suit_name_6` | Str | 套装名 |
| `suit_chat_8` | Str | 一句风味文本 |
| `suit_LV_map_22` | Map | 件数阈值 → 档位（Map&lt;Int,Int&gt;，只有 {2→1} / {+3→2} / {+4→3} 三种） |
| `suit_gain_map_LV_1_29` | Map | 第 1 档加成 Map&lt;EQ_gain_type_ENUM 值, Float&gt;（75/75 有值，各 1 条） |
| `suit_gain_map_LV_2_36` | Map | 第 2 档加成（50/75 有值，各 2 条） |
| `suit_gain_map_LV_3_39` | Map | 第 3 档加成（30/75 有值，各 3 条） |
| `suit_gain_map_LV_4_41` | Map | 第 4 档（75/75 空） |
| `suit_gain_map_LV_5_43` | Map | 第 5 档（75/75 空） |
| `suit_gain_map_LV_6_45` | Map | 第 6 档（75/75 空） |

- `suit_name` 套装名（如「幻想超限书屋」）、`suit_chat` 一句风味文本。
- `suit_LV_map`：`Map<Int,Int>` = **件数阈值 → 档位**，全表只有 3 种形态：`{2→1}`（25 套，2 件套）、`{2→1, 3→2}`（20 套，3 件套）、`{2→1, 3→2, 4→3}`（30 套，4 件套）。
- `suit_gain_map_LV_1..6`：`Map<EQ_gain_type_ENUM 值, Float>` 逐档加成，实际只有 **LV_1 / LV_2 / LV_3** 有内容（分别 1 / 2 / 3 条），**LV_4~LV_6 在 75 套里全空**，即"最多 3 档、每档叠一条词条"。

### 7.2 加成的中文文本（`table_EQ_suit_info_show`，75 行，可直接用于 UI）

`table_EQ_suit_info_show`（`STR_EQ_suit_info`）把三档加成**预渲染成中文**：`suit_gain_info_1/2/3`，例如第 1 套「幻想超限书屋」= 暴击率+6% / 移动速度+7.5% / 回避率+10%。这张表可以当成"套装加成人话对照表"直接搬。

### 7.3 75 套清单

| id | 套装名 | 件数要求 | 第 1 档（中文） |
|---|---|---|---|
| 1 | 幻想超限书屋 | 4 件 | 暴击率+6% |
| 2 | 终盘-敌阵成驹 | 4 件 | 近战攻速+10% |
| 3 | 奇美拉的迷梦 | 4 件 | 必杀技冷却-8% |
| 4 | 视界病毒 | 4 件 | 对枪弹防御效率+10% |
| 5 | 自在意-非想非非想 | 4 件 | 子弹散布-8% |
| 6 | 今夕幻想乡 | 4 件 | 耐力回复速度+10% |
| 7 | 至简之罪 | 4 件 | 护甲覆盖率+5% |
| 8 | 天道幽玄 | 4 件 | 绷带冷却-10% |
| 9 | 飞星的布圣 | 4 件 | 物品掉落率+10% |
| 10 | 咒意焚天 | 4 件 | 受回复量+20% |
| 11 | 冰冻时间 | 4 件 | 消痛延迟-6% |
| 12 | 消光极星 | 4 件 | 对魔法防御效率+15% |
| 13 | 迹灭惧生 | 4 件 | 护盾防御效率+5% |
| 14 | 业轮花 | 4 件 | 耐力+6% |
| 15 | 惑色的人偶剧 | 4 件 | 经验值获取量+14% |
| 16 | 东方年代记 | 4 件 | 护盾容量+8% |
| 17 | 雾夜杀局 | 4 件 | 暴击率+5% |
| 18 | 五气盛神 | 4 件 | 耐力回复速度+10% |
| 19 | 无悔华莲 | 4 件 | 死亡惩罚-10% |
| 20 | 竹之花的弥留 | 4 件 | 经验值获取量+5% |
| 21 | 少女解体 | 4 件 | 暴击率+5% |
| 22 | 梦与现实的终结 | 4 件 | 护盾回复延迟-6% |
| 23 | 永不言语之书 | 4 件 | 所受环境伤害-10% |
| 24 | 恒定的主旋律 | 4 件 | 近战伤害+15% |
| 25 | 红移的休止符 | 4 件 | 换弹速度+10% |
| 26 | 欺诈螺旋 | 4 件 | 回避率+4% |
| 27 | 如却迷津空净 | 4 件 | 必杀技冷却-6% |
| 28 | 醉生梦死 | 4 件 | 受回复量+12% |
| 29 | 镜花水月 | 4 件 | 武器射速+6% |
| 30 | 永远的巫女 | 4 件 | 回避率+6% |
| 31 | 苦难的汇聚 | 3 件 | 消痛延迟-5% |
| 32 | 泉极之息 | 3 件 | 后坐力-4% |
| 33 | 蚀刻之二十三 | 3 件 | 必杀技冷却-5% |
| 34 | 舞袖狂飞雀 | 3 件 | 回避率+3% |
| 35 | 扭动的异触 | 3 件 | 备弹量+8% |
| 36 | 意外事故 | 3 件 | 护盾角度+10度 |
| 37 | 无晴无雨 | 3 件 | 受回复量+8% |
| 38 | 入世箴言 | 3 件 | 主动技能冷却-5% |
| 39 | 静谧间 | 3 件 | 暴击伤害+5% |
| 40 | 追忆本乡的众人 | 3 件 | 经验值获取量+10% |
| 41 | 红手套 | 3 件 | 弹容量+5% |
| 42 | 饥饿之祸 | 3 件 | 绷带冷却-8% |
| 43 | 未知的包裹 | 3 件 | 弹容量+4% |
| 44 | 埃迪卡拉的孤儿 | 3 件 | 受回复量+7% |
| 45 | 日柱临天 | 3 件 | 近战伤害+10% |
| 46 | 趋同的进化 | 3 件 | 切枪速度+10% |
| 47 | 神迹的证明 | 3 件 | 暴击伤害+4% |
| 48 | 捐赠人 | 3 件 | 弹容量+5% |
| 49 | 近轨道突击者 | 3 件 | 武器射速+3% |
| 50 | 玩具工厂 | 3 件 | 护盾容量+4% |
| 51 | 盲动的逃生者 | 2 件 | 回避率+4% |
| 52 | 电弧动力 | 2 件 | 护盾防御效率+5% |
| 53 | 杀阵 | 2 件 | 暴击伤害+4% |
| 54 | 黯鬼克星 | 2 件 | 所受环境伤害-7% |
| 55 | 钝化合金 | 2 件 | 护甲覆盖率+5% |
| 56 | 空头支票 | 2 件 | 移动速度+3% |
| 57 | 嶙峋者的甲壳 | 2 件 | 血肉防御效率+6% |
| 58 | 鬼祟仆从 | 2 件 | 有效射程+5% |
| 59 | 资深顾问 | 2 件 | 技能伤害+5% |
| 60 | 万能钥匙 | 2 件 | 信用点获取量+8% |
| 61 | 至死不渝的感情 | 2 件 | 忍痛上限+12% |
| 62 | 敛尸人 | 2 件 | 受回复量+5% |
| 63 | 取死之道 | 2 件 | 技能伤害+6% |
| 64 | 死炮 | 2 件 | 护甲容量+5% |
| 65 | 碎裂之域 | 2 件 | 主动技能冷却-3% |
| 66 | 寂灭时刻 | 2 件 | 行动造成声响-6% |
| 67 | 尖锐的棘齿 | 2 件 | 近战伤害+12% |
| 68 | Site-12安全员 | 2 件 | 后坐力-5% |
| 69 | 原始心跳 | 2 件 | 耐力回复延迟-8% |
| 70 | 霸主 | 2 件 | 暴击伤害+4% |
| 71 | 风雪之隙 | 2 件 | 生命值+8% |
| 72 | 深渊的监听者 | 2 件 | 切枪速度+8% |
| 73 | 火力威慑 | 2 件 | 枪械伤害+4% |
| 74 | 符文装甲 | 2 件 | 耐力+8% |
| 75 | 星空摄影家 | 2 件 | 子弹散布-7% |

### 7.4 套装归属：**在数据里查不到（必须自己定）**

套装系统唯一可能的归属入口是 `table_EQ_info.item_suit_type_162`，实测：

- **1516/1516 行 = `-1`**（含 666 件装备），即"不属于任何套装"；
- pak 里 `item_sys/00_suit_sys/` 只有 4 个资产（`STR_EQ_suit`、`STR_EQ_suit_info`、`table_EQ_suit_info`、`table_EQ_suit_info_show`），**没有第二张"物品→套装"映射表**；
- 旁证：`03_Misc/build_data/table_Misc_info`（669 行，消耗/杂物展示表）也没有任何 suit 列；全套 pak 里带 `suit` 的只有上面 4 个资产 + 一个 UI 控件 `UI_cuild_L1_suit_gain_text`。

结论：**75 套只有"定义"，没有"归属"**。可能是 1.0.52 版本尚未启用（`item_suit_type` 是预留列），也可能归属由蓝图（如 `item_sys/00_actor/MP_equipment_builder_main`）在运行时赋值。Mod 侧若要实现套装，必须**自己定义归属**（例如按名字前缀、按槽位+品质、或用我们自己的表），增益数值可以照抄 `suit_gain_map_LV_1..3` 与 `suit_gain_info_1..3`。

---

## 8. 强化部件（`table_UG_mod`，76 个）

| 项 | 值 |
|---|---|
| 行数 | 76 |
| 品质分布 | {"LV_2_nomal": 19, "LV_4_very_good": 19, "LV_3_good": 19, "LV_5_epic": 19} |
| 可装配装备类别 | mod_use_all 28 / ATK 16 / DEF 16 / Spec 16 |
| 提供属性词条 | 12 个（`EQ_UG_mod_gain_state` 单条），其余 64 个提供类型词条 |
| 提供类型词条 | 62 个（`EQ_UG_mod_gain_type` 单条），其余 14 个提供属性 |
| 实例 ID 段 | 1440 ~ 1515（`item_ID_state` 连续） |

部件名形如「普通强化部件：力量（通用）」，`EQ_UG_mod_use_equip_class` 决定能装哪类装备（`mod_use_all/ATK_class/DEF_class/Spec_class`）。**注意**：这些部件同样出现在主表的 `Class_Misc_6_upgrade` 子类里（76 行），说明它们既是物品也是强化件。

---

## 9. 仍然不可读 / 缺失的部分（逐项）

| 项 | 状态 | 原因 / 证据 |
|---|---|---|
| 装备的**固定词条值** | **不存在** | 6 个词条 Map 在 9096 个实例里全空（§6.1） |
| 装备的**套装归属** | **不可得** | `item_suit_type` 全 -1，无映射表（§7.4） |
| 装备**价格** | 行内全 0 | 只能按品质查 `table_price_info`；科技点价格无来源 |
| 装备**描述文本** | 全 null | `item_text_13` 1516/1516 null（`table_Misc_info` 里只有消耗/杂物有描述） |
| 装备**图标** | 字段不存在 | `STR_equipment_loco` 无 `item_icon`；只有未使用的 `STR_equipment_loco_PASS` 变体有 |
| 装备**话术/风味文本** | 字段不存在 | 同上（`item_chat` 只在 PASS 变体与 Misc 表里） |
| `enemy_team_class` 枚举 | **未解码** | 定义在 `ES_enemy_team`（pak 内有），本次未取；`TAG_item_loot_enemy_value` 里 32 种组合的该字段目前是裸 `NewEnumeratorN` |
| `table_loot_LV_random_skin_sock_all` | **未解码** | pak 内存在（涂装/袜子专用掉落权重），本次范围外 |
| 强化/镶嵌运行时状态 | 常量 | `item_upgrade_LV_current/max` 全 0、`S_item_sock_type_color` 全 none/black |
| 蓝图逻辑 | **不可读** | 套装归属/词条滚动的实际算法若在蓝图里（`MP_equipment_builder_main` 等），UAssetAPI 的 JSON 只有字节码，不在本次解码范围 |

---

## 10. 给 Minecraft Mod 的落地建议（数据映射）

| Mod 侧需求 | 用哪份数据 | 关键点 |
|---|---|---|
| 装备条目 | `equipment_decoded.json` → `rows[*].resolved.is_equipment` | 只取 666 行 |
| 装备槽位 | `rows[*].resolved.slot_value`（0..11）+ `slot`（可读名） | 12 个类别，见 §4；**用 value 不用 NewEnumeratorN** |
| 品质/稀有度 | `resolved.quality_value`（0..5）+ `equipment_enums.json.other.STR_EQ_LV_color` | 6 档 + 颜色可直接做物品名染色 |
| 名字 | `resolved.item_name` | 1461 唯一；55 行重名（非装备为主） |
| 词条池 | `equipment_affixes.json.table_gain_type_data` | 55 条，含中文/单位/正负 |
| 词条数值 | `equipment_affixes.json.table_gain_type_random` | 55×4 档，min/max 直接用 |
| 属性系数 | `equipment_enums.json.enums.EQ_gain_state_ENUM` | STR/VIT/DEX/AGI/INT/POW 6 属性 |
| 套装 | `equipment_sets.json` | 75 套 + 2/3/4 件阈值 + 3 档加成 + 中文文本；**归属需自定** |
| 强化部件 | `equipment_affixes.json.table_UG_mod` | 76 个，含可装配类别 |
| 价格 | `equipment_affixes.json.table_price_info` | 按品质 6 行 |
| 掉落 | `table_loot_LV_random`（品质权重）+ 每行 4 个 TAG 字段 | TAG = 掉落来源/地图/敌人 权重 |

实现顺序建议：① 用 666 行 + 12 槽位 + 6 品质把装备条目建起来（纯静态数据，风险最低）；② 接词条字典 + 随机范围（数据齐全，可完全复刻）；③ 套装先只做"定义与数值展示"，归属用自研规则；④ 强化部件按 `use_equip_class` 过滤即可。

---

## 11. 复核

`python verify_equipment.py` 独立二次遍历 51 MB 源文件（不复用解码器的内存对象），结果：

```
checks: 26, failed: 0
```

| 检查项 | 结果 | 实测 |
|---|---|---|
| source sha256 matches recorded hash | PASS | 0f61d6e96b25a96a4f287adcd0a27bd4babfcb01f81650994ac688d6e3780c86 |
| source size 51708174 | PASS | 51708174 |
| 1516 rows | PASS | 1516 |
| 666 equipment rows (main=0) | PASS | 666 |
| 12 distinct equipment slot values | PASS | 12 |
| all 6 affix maps empty (9096 maps = 1516 rows x 6 fields, 0 non-empty) | PASS | 9096/9096 |
| item_suit_type == -1 in every row | PASS | {-1: 1516} |
| equipment_decoded.json has all 1516 rows | PASS | 1516 |
| row ids are 1..1516 in order | PASS |  |
| every row keeps 35 original property names | PASS |  |
| decoded equipment count == 666 | PASS | 666 |
| slot histogram of equipment rows sums to 666 | PASS | 12 buckets |
| no row carries affix data in artifact | PASS |  |
| 14 enums decoded | PASS | 14 |
| EQ_gain_type_ENUM = 57 entries (0_none + 55 affixes + MAX) | PASS | 57 |
| EQ_gain_type_ENUM value 0 is 0_none | PASS | {'value': 0, 'raw': 'NewEnumerator52', 'legacy_suffix': 52, 'display_name': '0_none'} |
| item_type_1_Equip_Enum = 12 slot entries + MAX | PASS |  |
| slot display names 1..12 | PASS |  |
| quality enum 6 tiers LV_1..LV_6 | PASS |  |
| 55 affix catalogue rows | PASS |  |
| 220 random roll rows = 55 x 4 sizes | PASS |  |
| 76 upgrade-mod rows | PASS |  |
| 75 sets | PASS |  |
| 75 set display rows | PASS |  |
| _stats total_rows/equipment_rows consistent | PASS |  |
| _stats slot_counts sum 666 | PASS | 666 |

复跑方式：

```
cd tools/gameplay/decoded
python decode_equipment.py      # 重新生成 4 个 JSON（读 51 MB 源 + raw/ 下的 pak 转储）
python report_equipment.py      # 重新生成本报告
python verify_equipment.py      # 独立复核 26 项
```
