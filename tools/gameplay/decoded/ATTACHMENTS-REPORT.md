# G2 Depart 武器配件（Attachment）系统解码报告

> 本文由 `tools/gameplay/decoded/report_attachments.py` 依据 `attachments_decoded.json` 自动生成，所有数字均从解码结果统计，不手工填写。

| 项目 | 值 |
|---|---|
| 生成时间 (UTC) | `2026-12-05T15:17:32Z` |
| 解码脚本 | `tools/gameplay/decoded/decode_attachments.py` |
| 校验脚本 | `tools/gameplay/decoded/verify_attachments.py`（129 项断言全部通过） |
| 配件主表行数 | **109** |
| 槽位数量 | **8** |
| 选配表行数 | 81 |
| 属性增益条目 | 123 |
| 数据源根目录 | `D:\G2Depart_ModVersion`（**只读，未修改**） |

## 1. 数据源

| 表 | 结构体 | 行数 | 文件大小 |
|---|---|---|---|
| `Table_attach_data` | `MP_weapon_attach_Struct` | 109 | 1532.8 KB |
| `Table_attach_select_data` | `MP_weapon_attach_enable_Struct` | 81 | 271.7 KB |
| `Table_attach_backpack_data` | `MP_backpack_attach_STR` | 109 | 919.4 KB |
| `Table_gun_attach_data` | `MP_backpack_gun_STR` | 10 | 39.0 KB |
| `Table_attach_grip_location_DEF` | `MP_weapon_grip_location_STR` | 10 | 78.5 KB |

枚举资源：

| 枚举 | 用途 | 状态 |
|---|---|---|
| `MP_weapon_attach_type_Enum` | **槽位**枚举，含 DisplayNameMap | 已解码（8 个有效槽 + 9 个保留） |
| `00_gun_type` | 枪械类型枚举 | 已解码 |
| `MP_weapon_attach_gain_Enum` | **属性增益 key** 枚举 | 已解码（17 键） |
| `Gun_Anim_Grip_Enum` | 握把动画/持枪姿态 | 仅 `.uasset`，**无 JSON dump** |
| `08_specal_mag_type` | 特殊弹匣类型 | 仅 `.uasset`，**无 JSON dump** |
| `09_specal_muzzle_type` | 特殊枪口类型 | 仅 `.uasset`，**无 JSON dump** |

## 2. 槽位确认：设计文档的 8 槽是否成立

**结论：成立，但第 3 槽名称与设计文档不符。**

`MP_weapon_attach_type_Enum` 的 `DisplayNameMap` 给出了权威槽位标识。主表中实际被使用的正好是 **8** 个枚举值（其余为保留值），与设计文档的 8 槽一致：

| # | 枚举项 | DisplayNameMap（权威） | 中文（据行名归纳） | 行数 | 语义 |
|---|---|---|---|---|---|
| 1 | `NewEnumerator0` | `S01_Laser` | 镭射 | 16 | 镭射配件（子弹散布） |
| 2 | `NewEnumerator1` | `S02_Grip` | 握把 | 9 | 握把（后坐力 / 切枪 / 特殊脚本） |
| 3 | `NewEnumerator2` | `S03_Knife` | 刺刀 | 8 | 刺刀（近战伤害）；相机枪该槽为镜头 |
| 4 | `NewEnumerator3` | `S04_Butt` | 枪托 | 20 | 枪托（散布 / 后坐力 / 移速 / 换弹） |
| 5 | `NewEnumerator4` | `S05_Mag` | 弹匣 | 19 | 弹匣（弹容量 / 换弹速度） |
| 6 | `NewEnumerator5` | `S06_Scope` | 瞄准器 | 25 | 瞄准器（倍率 / 散布 / 暴击） |
| 7 | `NewEnumerator6` | `S07_Muzzle` | 枪口 | 10 | 枪口（消音器 / 制退器 / 扼流圈） |
| 8 | `NewEnumerator7` | `S08_Tripod` | 两脚架 | 2 | 两脚架（蹲下减散布） |

### 与设计文档的差异

| 设计文档顺序 | 数据实际顺序 | 是否一致 |
|---|---|---|
| 1. laser | 1. `laser` | ✅ |
| 2. mag | 2. `grip` | ❌ |
| 3. grip | 3. `knife` | ❌ |
| 4. butt | 4. `butt` | ✅ |
| 5. charm | 5. `mag` | ❌ |
| 6. scope | 6. `scope` | ✅ |
| 7. muzzle | 7. `muzzle` | ✅ |
| 8. tripod | 8. `tripod` | ✅ |

- 设计文档的第 5 槽写作 **charm（挂件）**，数据中实际是 **`S03_Knife`（刺刀 / 近战刀）**，位置在第 3 槽。数据里**不存在**独立的 charm / 挂件槽位。
- 槽位顺序以数据为准：`S01_Laser → S02_Grip → S03_Knife → S04_Butt → S05_Mag → S06_Scope → S07_Muzzle → S08_Tripod`。
- 该枚举另有 `NewEnumerator8..16`（DisplayNameMap 为 `aya_S02_`… 与 `NewEnumerator12..16` 未命名），主表中**未被任何行使用**，属保留值。`MP_weapon_attach_type_Enum` 共 18 个声明名（含 `_MAX`）。

## 3. 列结构（`MP_weapon_attach_Struct`，18 列）

每行固定 18 个属性，全部 109 行齐全（无缺列）。属性名带 UE 的 `_{序号}_{32位GUID}` 后缀，解码时剥离，原始名保存在每行的 `raw_property_names` / `raw_properties` 中。

| # | 属性名（剥离后） | UAsset 类型 | 枚举/结构 | 中文含义 | 取值分布 |
|---|---|---|---|---|---|
| 1 | `attach_actor_class` | `ObjectPropertyData` | `—` | 配件 Actor 类引用（硬引用，全表为 0/空） | 全部为 0（未使用硬引用） |
| 2 | `attach_actor_class_path` | `StructPropertyData` | `SoftClassPath` | 配件蓝图软类路径 | 92 行有路径 / 17 行为 null |
| 3 | `attach_gain_typevalue` | `MapPropertyData` | `BytePropertyData -> FloatPropertyData` | **属性增益 Map** | 73 行非空，共 123 条 |
| 4 | `attach_have_script` | `BoolPropertyData` | `—` | 是否挂有脚本逻辑 | true 9 行 |
| 5 | `attach_name` | `TextPropertyData` | `—` | 配件显示名 | 103 行有值 / 6 行为空 |
| 6 | `attach_need_point` | `FloatPropertyData` | `—` | 点数（语义未确认，见 §10） | 0 ~ 5000，15 档位 |
| 7 | `attach_only_script` | `BoolPropertyData` | `—` | 是否纯脚本（无模型） | true 2 行 |
| 8 | `attach_text` | `TextPropertyData` | `—` | 配件效果描述 | 103 行有值 |
| 9 | `attach_type` | `IntPropertyData` | `—` | 配件唯一编号（选配表用此 id 连接） | 唯一 id，0 出现 4 次（占位行） |
| 10 | `attach_type_class` | `BytePropertyData` | `MP_weapon_attach_type_Enum` | **槽位** | 8 个值（见 §2） |
| 11 | `can_change_scope?` | `BoolPropertyData` | `—` | 是否可切换倍镜 | true 18 行 |
| 12 | `gun_type_class` | `BytePropertyData` | `00_gun_type` | 所属枪械类型 | 11 个值（见 §4） |
| 13 | `is_camera_scope?` | `BoolPropertyData` | `—` | 是否相机式倍镜 | true 4 行 |
| 14 | `muzzle_slint_shooting_dry_sound` | `ObjectPropertyData` | `—` | 消音后空枪音效 | 5 行有音效 |
| 15 | `muzzle_slint_shooting_sound` | `ObjectPropertyData` | `—` | 消音后开火音效 | 5 行有音效 |
| 16 | `set_Grip_type` | `BytePropertyData` | `Gun_Anim_Grip_Enum` | 覆盖握把动画枚举 | NewEnumerator0×105 NewEnumerator1×4 |
| 17 | `set_specal_mag` | `BytePropertyData` | `08_specal_mag_type` | 特殊弹匣类型 | NewEnumerator0×96 NewEnumerator1×7 NewEnumerator2×1 NewEnumerator3×5 |
| 18 | `set_specal_muzzle` | `BytePropertyData` | `09_specal_muzzle_type` | 特殊枪口类型 | NewEnumerator0×100 NewEnumerator1×5 NewEnumerator2×3 NewEnumerator3×1 |

### 属性增益 Map 的 17 个 key

`attach_gain_typevalue` = `Map<MP_weapon_attach_gain_Enum, float>`，是配件的核心数值。float 为**相对增量**（-0.075 = -7.5%），`mag_max_gain` 为**绝对弹数增量**（+8 = 多 8 发）。

| key | 出现次数 |
|---|---|
| `shooting_spread_gain%` | 41 |
| `shooting_recoil_gain%` | 21 |
| `reloading_timer_weapon_gain%` | 14 |
| `mag_max_gain` | 9 |
| `melee_damage_gain%` | 5 |
| `shooting_sound_fall_range_gain%` | 5 |
| `shooting_range_fall_weapon_gain%` | 5 |
| `shooting_Crit_gain%` | 4 |
| `switch_weapon_last_gain%` | 4 |
| `switch_weapon_gain%` | 4 |
| `move_speed_all_weapon_gain%` | 3 |
| `stamina_cost_gain%` | 3 |
| `shooting_DMG_weapon_gain%` | 3 |
| `shooting_Crit_Damage_gain%` | 1 |
| `shooting_speed_gain%` | 1 |

枚举中已定义但本表**未使用**的 key：`melee_range_gain%`, `rolling_cost_weapon_gain%`

## 4. 枪械类型（`00_gun_type`）

| 枚举项 | DisplayNameMap | 中文 | 主表配件行数 | 选配表行数 |
|---|---|---|---|---|
| `NewEnumerator0` | `01_none` | 无（占位） | 6 | 0 |
| `NewEnumerator1` | `02_RF` | 突击步枪 RF | 17 | 8 |
| `NewEnumerator2` | `03_Pistol_light` | 轻型手枪 | 9 | 8 |
| `NewEnumerator12` | `03_Pistol_heavy` | 重型手枪 | 9 | 8 |
| `NewEnumerator3` | `04_Shot_gun` | 霰弹枪 | 10 | 8 |
| `NewEnumerator4` | `05_SMG` | 冲锋枪 | 16 | 8 |
| `NewEnumerator5` | `06_Sniper` | 狙击枪 | 15 | 8 |
| `NewEnumerator6` | `07_LMG` | 轻机枪 | 13 | 8 |
| `NewEnumerator7` | `08_AYA_camera` | 相机枪 (AYA) | 9 | 8 |
| `NewEnumerator8` | `09_Pistol_revolver` | 左轮手枪 | 4 | 8 |
| `NewEnumerator9` | `10_b` | 10_b（未使用） | 0 | 0 |
| `NewEnumerator10` | `11_b` | 11_b（未使用） | 0 | 8 |
| `NewEnumerator11` | `12_b` | 12_b（未使用） | 1 | 1 |
| `NewEnumerator13` | `PTRD-41` | PTRD-41（反坦克枪） | 0 | 0 |

## 5. 配件如何引用枪械（多对多关系）

关键结论：**配件与枪械不是直接引用，而是通过 `Table_attach_select_data` 这张「选配表」做多对多连接。**

### 连接链路

```
Table_attach_select_data   (MP_weapon_attach_enable_Struct)
   weapon_type   : 00_gun_type              -- 枪械类型
   attach_type   : MP_weapon_attach_type_Enum -- 槽位 (S01..S08)
   attach_number_array : IntArray           -- 该(枪型,槽位)可选的配件 id 列表
                                              index 0 = -1 表示「空/不装」
                                              index 1..N = 配件 id
            |
            | 按 id 连接（不是按行号）
            v
Table_attach_data          (MP_weapon_attach_Struct)
   attach_type   : Int    <-- 被选配表引用的唯一 id
   attach_type_class : MP_weapon_attach_type_Enum  -- 自身槽位
   gun_type_class    : 00_gun_type                 -- 自身标注枪型

Table_attach_backpack_data (MP_backpack_attach_STR)  -- 行 id 与主表 100% 相同 (109/109)
   attach_mesh_path / attach_mesh / attach_transform   -- 背包展示用网格与变换

Table_gun_attach_data      (MP_backpack_gun_STR)     -- 10 行，按枪型给背包挂载点 Actor
Table_attach_grip_location_DEF (MP_weapon_grip_location_STR) -- 10 行，按枪名给握把变换
```

### 三条必须遵守的规则

1. **一个配件可被多把枪共用**：`attach_number_array` 中出现相同 id 即共用。主表 109 行中有 98 行的 id 至少被一条选配行引用。
2. **`gun_type_class` 不是可用性开关**。可用性由选配表决定。例：选配表中 `11_b` 的 8 条记录引用了自身 `gun_type_class = 03_Pistol_heavy` 的配件（见 §7）。
3. **`-1` 是哨兵值**，代表该槽「空」，不是配件 id。选配表共出现 33 个 `-1`。

### 槽位 × 枪型 覆盖矩阵（主表配件行数）

| 枪械类型 | S01 | S02 | S03 | S04 | S05 | S06 | S07 | S08 | 合计 |
|---|---|---|---|---|---|---|---|---|---|
| 突击步枪 RF | 1 | 2 | 1 | 3 | 4 | 4 | 2 | · | 17 |
| 重型手枪 | 1 | · | 1 | · | 3 | 4 | · | · | 9 |
| 轻型手枪 | 1 | · | 1 | · | 3 | 3 | 1 | · | 9 |
| 霰弹枪 | 1 | · | 1 | 3 | · | 3 | 2 | · | 10 |
| 冲锋枪 | 1 | 2 | · | 4 | 4 | 3 | 2 | · | 16 |
| 狙击枪 | 1 | 1 | · | 3 | 3 | 4 | 2 | 1 | 15 |
| 轻机枪 | 1 | 1 | · | 3 | 2 | 4 | 1 | 1 | 13 |
| 相机枪 (AYA) | 1 | 2 | 3 | 3 | · | · | · | · | 9 |
| 左轮手枪 | 1 | 1 | 1 | 1 | · | · | · | · | 4 |
| 12_b（未使用） | 1 | · | · | · | · | · | · | · | 1 |
| 无（占位） | 6 | · | · | · | · | · | · | · | 6 |

（`·` = 该枪型该槽位没有专属配件）

### 5.1 选配数组的三种形态（决定槽位是否可空）

`attach_number_array` 的首元素决定该槽的语义，这是实现配件系统时最容易漏掉的一点：

| 形态 | 数组内容 | 含义 | 行数 |
|---|---|---|---|
| `unavailable` | `[]` 空数组 | **该枪型没有这个槽位** | 27 |
| `optional` | `[-1, id, ...]` | 槽位可选，`-1` = **不装**（可留空） | 33 |
| `mandatory` | `[id, ...]` **无 -1** | 槽位**必须装一个**，没有「不装」选项 | 21 |

> 注意：`optional` + `mandatory` + `unavailable` = 81 行，覆盖全部选配行；`[-1]` 单独成行（只有空选项）的情况**不存在**。

#### 强制装配（无 -1）的槽位清单

这说明弹匣 / 枪托 / 瞄准器 / 握把 在多数枪上是**强制**的——枪械必须带一个，因为标准件本身就是一个配件行（如行 1「轻型手枪弹匣-标准」）。

| 选配行 | 枪械类型 | 槽位 | 必选配件 id |
|---|---|---|---|
| 5 | 03_Pistol_light | S05_Mag | 1, 22, 23 |
| 13 | 03_Pistol_heavy | S05_Mag | 2, 29, 30 |
| 20 | 04_Shot_gun | S04_Butt | 3, 36, 37 |
| 22 | 04_Shot_gun | S06_Scope | 4, 38, 39 |
| 26 | 05_SMG | S02_Grip | 5, 43 |
| 28 | 05_SMG | S04_Butt | 6, 44, 45, 46 |
| 29 | 05_SMG | S05_Mag | 7, 47, 48, 130 |
| 30 | 05_SMG | S06_Scope | 8, 49, 50 |
| 34 | 02_RF | S02_Grip | 9, 54 |
| 36 | 02_RF | S04_Butt | 10, 56, 57 |
| 37 | 02_RF | S05_Mag | 11, 58, 59, 60 |
| 38 | 02_RF | S06_Scope | 12, 61, 62, 63 |
| 42 | 06_Sniper | S02_Grip | 13 |
| 44 | 06_Sniper | S04_Butt | 14, 68, 69 |
| 45 | 06_Sniper | S05_Mag | 15, 70, 71 |
| 46 | 06_Sniper | S06_Scope | 16, 72, 73, 74 |
| 52 | 07_LMG | S04_Butt | 17, 79, 80 |
| 53 | 07_LMG | S05_Mag | 18, 81 |
| 54 | 07_LMG | S06_Scope | 19, 82, 83, 84 |
| 55 | 07_LMG | S07_Muzzle | 102 |
| 85 | 11_b | S05_Mag | 2, 29, 30 |

#### 该枪型不存在的槽位（空数组，27 个）

| 枪械类型 | 不可用槽位 |
|---|---|
| 02_RF | Tripod |
| 03_Pistol_heavy | Grip、Butt、Muzzle、Tripod |
| 03_Pistol_light | Grip、Butt、Tripod |
| 04_Shot_gun | Grip、Mag、Tripod |
| 05_SMG | Knife、Tripod |
| 06_Sniper | Knife |
| 07_LMG | Knife |
| 08_AYA_camera | Mag、Scope、Muzzle、Tripod |
| 09_Pistol_revolver | Mag、Scope、Muzzle、Tripod |
| 11_b | Grip、Butt、Muzzle、Tripod |

## 6. 选配表全景（81 行）

每个 (枪型, 槽位) 一行。`-1` 为首位的空选项。

| 选配行 | 枪械类型 | 槽位 | 可选项数(含-1) | 配件 id 列表 |
|---|---|---|---|---|
| 1 | 03_Pistol_light | S01_Laser | 2 | -1, 20 |
| 2 | 03_Pistol_light | S02_Grip | 0 |  |
| 3 | 03_Pistol_light | S03_Knife | 2 | -1, 21 |
| 4 | 03_Pistol_light | S04_Butt | 0 |  |
| 5 | 03_Pistol_light | S05_Mag | 3 | 1, 22, 23 |
| 6 | 03_Pistol_light | S06_Scope | 3 | -1, 24, 25 |
| 7 | 03_Pistol_light | S07_Muzzle | 2 | -1, 26 |
| 8 | 03_Pistol_light | S08_Tripod | 0 |  |
| 9 | 03_Pistol_heavy | S01_Laser | 2 | -1, 27 |
| 10 | 03_Pistol_heavy | S02_Grip | 0 |  |
| 11 | 03_Pistol_heavy | S03_Knife | 2 | -1, 28 |
| 12 | 03_Pistol_heavy | S04_Butt | 0 |  |
| 13 | 03_Pistol_heavy | S05_Mag | 3 | 2, 29, 30 |
| 14 | 03_Pistol_heavy | S06_Scope | 4 | -1, 31, 32, 33 |
| 15 | 03_Pistol_heavy | S07_Muzzle | 0 |  |
| 16 | 03_Pistol_heavy | S08_Tripod | 0 |  |
| 17 | 04_Shot_gun | S01_Laser | 2 | -1, 34 |
| 18 | 04_Shot_gun | S02_Grip | 0 |  |
| 19 | 04_Shot_gun | S03_Knife | 2 | -1, 35 |
| 20 | 04_Shot_gun | S04_Butt | 3 | 3, 36, 37 |
| 21 | 04_Shot_gun | S05_Mag | 0 |  |
| 22 | 04_Shot_gun | S06_Scope | 3 | 4, 38, 39 |
| 23 | 04_Shot_gun | S07_Muzzle | 3 | -1, 40, 41 |
| 24 | 04_Shot_gun | S08_Tripod | 0 |  |
| 25 | 05_SMG | S01_Laser | 2 | -1, 42 |
| 26 | 05_SMG | S02_Grip | 2 | 5, 43 |
| 27 | 05_SMG | S03_Knife | 0 |  |
| 28 | 05_SMG | S04_Butt | 4 | 6, 44, 45, 46 |
| 29 | 05_SMG | S05_Mag | 4 | 7, 47, 48, 130 |
| 30 | 05_SMG | S06_Scope | 3 | 8, 49, 50 |
| 31 | 05_SMG | S07_Muzzle | 3 | -1, 51, 52 |
| 32 | 05_SMG | S08_Tripod | 0 |  |
| 33 | 02_RF | S01_Laser | 2 | -1, 53 |
| 34 | 02_RF | S02_Grip | 2 | 9, 54 |
| 35 | 02_RF | S03_Knife | 2 | -1, 55 |
| 36 | 02_RF | S04_Butt | 3 | 10, 56, 57 |
| 37 | 02_RF | S05_Mag | 4 | 11, 58, 59, 60 |
| 38 | 02_RF | S06_Scope | 4 | 12, 61, 62, 63 |
| 39 | 02_RF | S07_Muzzle | 3 | -1, 64, 65 |
| 40 | 02_RF | S08_Tripod | 0 |  |
| 41 | 06_Sniper | S01_Laser | 2 | -1, 66 |
| 42 | 06_Sniper | S02_Grip | 1 | 13 |
| 43 | 06_Sniper | S03_Knife | 0 |  |
| 44 | 06_Sniper | S04_Butt | 3 | 14, 68, 69 |
| 45 | 06_Sniper | S05_Mag | 3 | 15, 70, 71 |
| 46 | 06_Sniper | S06_Scope | 4 | 16, 72, 73, 74 |
| 47 | 06_Sniper | S07_Muzzle | 3 | -1, 75, 103 |
| 48 | 06_Sniper | S08_Tripod | 2 | -1, 67 |
| 49 | 07_LMG | S01_Laser | 2 | -1, 76 |
| 50 | 07_LMG | S02_Grip | 2 | -1, 77 |
| 51 | 07_LMG | S03_Knife | 0 |  |
| 52 | 07_LMG | S04_Butt | 3 | 17, 79, 80 |
| 53 | 07_LMG | S05_Mag | 2 | 18, 81 |
| 54 | 07_LMG | S06_Scope | 4 | 19, 82, 83, 84 |
| 55 | 07_LMG | S07_Muzzle | 1 | 102 |
| 56 | 07_LMG | S08_Tripod | 2 | -1, 78 |
| 57 | 08_AYA_camera | S01_Laser | 2 | -1, 85 |
| 58 | 08_AYA_camera | S02_Grip | 3 | -1, 86, 87 |
| 59 | 08_AYA_camera | S03_Knife | 4 | -1, 88, 89, 90 |
| 60 | 08_AYA_camera | S04_Butt | 4 | -1, 91, 92, 93 |
| 61 | 08_AYA_camera | S05_Mag | 0 |  |
| 62 | 08_AYA_camera | S06_Scope | 0 |  |
| 63 | 08_AYA_camera | S07_Muzzle | 0 |  |
| 64 | 08_AYA_camera | S08_Tripod | 0 |  |
| 65 | 09_Pistol_revolver | S01_Laser | 2 | -1, 94 |
| 66 | 09_Pistol_revolver | S02_Grip | 2 | -1, 95 |
| 67 | 09_Pistol_revolver | S03_Knife | 2 | -1, 96 |
| 68 | 09_Pistol_revolver | S04_Butt | 2 | -1, 97 |
| 69 | 09_Pistol_revolver | S05_Mag | 0 |  |
| 70 | 09_Pistol_revolver | S06_Scope | 0 |  |
| 71 | 09_Pistol_revolver | S07_Muzzle | 0 |  |
| 72 | 09_Pistol_revolver | S08_Tripod | 0 |  |
| 81 | 11_b | S01_Laser | 2 | -1, 27 |
| 82 | 11_b | S02_Grip | 0 |  |
| 83 | 11_b | S03_Knife | 2 | -1, 28 |
| 84 | 11_b | S04_Butt | 0 |  |
| 85 | 11_b | S05_Mag | 3 | 2, 29, 30 |
| 86 | 11_b | S06_Scope | 4 | -1, 31, 32, 33 |
| 87 | 11_b | S07_Muzzle | 0 |  |
| 88 | 11_b | S08_Tripod | 0 |  |
| 89 | 12_b | S01_Laser | 2 | -1, 131 |

## 7. 数据异常与注意事项（已在 JSON 的 `anomalies` 中结构化记录）

### 7.1 `attach_type` 不是唯一键

4 行占位行共用 `attach_type = 0`：行 104、105、106、107。共 109 行但只有 106 个不同 id。

### 7.2 未接线的配件（定义了但没有任何枪能选中）

| 行 id | attach id | 槽位 | 枪型 | 名称 |
|---|---|---|---|---|
| 98 | 98 | S01_Laser | 01_none | （无名） |
| 99 | 99 | S01_Laser | 01_none | （无名） |
| 100 | 100 | S06_Scope | 03_Pistol_light | 轻型手枪瞄准器-标准 |
| 101 | 101 | S06_Scope | 03_Pistol_heavy | 重型手枪瞄准器-标准 |
| 104 | 0 | S01_Laser | 01_none | （无名） |
| 105 | 0 | S01_Laser | 01_none | （无名） |
| 106 | 0 | S01_Laser | 01_none | （无名） |
| 107 | 0 | S01_Laser | 01_none | （无名） |

其中行 100 / 101（轻型/重型手枪「瞄准器-标准」）**有完整名称与描述但未接入选配表**，属于弃用残留；行 98/99/104–107 为无名占位行。

### 7.3 跨枪型引用（选配表权威性优先）

共 8 处：选配行 `weapon_type = 11_b` 引用了 `gun_type_class = 03_Pistol_heavy` 的配件。

| 选配行 | 选配枪型 | 槽位 | 配件 id | 主表行 | 主表标注枪型 |
|---|---|---|---|---|---|
| 81 | 11_b | S01_Laser | 27 | 27 | 03_Pistol_heavy |
| 83 | 11_b | S03_Knife | 28 | 28 | 03_Pistol_heavy |
| 85 | 11_b | S05_Mag | 2 | 2 | 03_Pistol_heavy |
| 85 | 11_b | S05_Mag | 29 | 29 | 03_Pistol_heavy |
| 85 | 11_b | S05_Mag | 30 | 30 | 03_Pistol_heavy |
| 86 | 11_b | S06_Scope | 31 | 31 | 03_Pistol_heavy |
| 86 | 11_b | S06_Scope | 32 | 32 | 03_Pistol_heavy |
| 86 | 11_b | S06_Scope | 33 | 33 | 03_Pistol_heavy |

### 7.4 未设置软类路径的行（17 行）

UE 用字面字符串 `"None"` 表示未设置的 SoftClassPath，已归一化为 `null`。涉及行：85、86、87、88、89、90、91、92、93、94、95、98、99、104、105、106、107。其中相机枪（85–93）与左轮（94–95）的配件没有独立网格蓝图，全部或部分靠脚本实现。

### 7.5 其他格式坑（解码时已处理）

- `MapPropertyData.KeyType` / `ValueType` 在非空 Map 上为 `null`，需从实际 pair 元素推断类型。
- Map 的 key `BytePropertyData` 的 `EnumType` 为 `null`，但 `EnumValue` 仍为 `Enum::Entry`，需从 `EnumValue` 前缀还原枚举名。
- `FloatPropertyData.Value` 是字符串（`"+0"`、`"-0.075..."`），需转 float。
- `ObjectPropertyData.Value` 是包索引，负数表示 `Imports[-i-1]`，0 表示空。
- 属性名带 `_{序号}_{GUID}` 后缀，需剥离才能做列名。

## 8. 特殊脚本配件

`attach_have_script` / `attach_only_script` 标记靠蓝图逻辑而非数值实现效果的配件：

| 行 id | 槽位 | 名称 | have_script | only_script |
|---|---|---|---|---|
| 67 | S08_Tripod | 狙击枪两脚架 | True | True |
| 78 | S08_Tripod | 轻机枪两脚架 | True | True |
| 85 | S01_Laser | 自动快门 | True | False |
| 87 | S02_Grip | 腕带 | True | False |
| 89 | S03_Knife | 广角镜头 | True | False |
| 90 | S03_Knife | 折返镜头 | True | False |
| 91 | S04_Butt | 拍立得 | True | False |
| 92 | S04_Butt | 黑白胶卷 | True | False |
| 93 | S04_Butt | 感光胶卷 | True | False |

`only_script = true`（两脚架 67/78）说明**完全没有增益数值**，效果全部写死在蓝图里，Mod 端若只读表无法复现，需要另接逻辑。

## 9. 相关表

### Table_gun_attach_data（10 行，背包挂载点）

| 行 id | gun_actor_path |
|---|---|
| 1 | `null` |
| 2 | `null` |
| 3 | `/Game/WeaponFactory/00_Blueprints_main/Z_GUN_child_attach/MP_bp_Weapon_main_attach_shotgun.MP_bp_Weapon_main_attach_shotgun_C` |
| 4 | `/Game/WeaponFactory/00_Blueprints_main/Z_GUN_child_attach/MP_bp_Weapon_main_attach_SMG.MP_bp_Weapon_main_attach_SMG_C` |
| 5 | `/Game/WeaponFactory/00_Blueprints_main/Z_GUN_child_attach/MP_bp_Weapon_main_attach_AR.MP_bp_Weapon_main_attach_AR_C` |
| 6 | `/Game/WeaponFactory/00_Blueprints_main/Z_GUN_child_attach/MP_bp_Weapon_main_attach_sniper.MP_bp_Weapon_main_attach_sniper_C` |
| 7 | `/Game/WeaponFactory/00_Blueprints_main/Z_GUN_child_attach/MP_bp_Weapon_main_attach_LMG.MP_bp_Weapon_main_attach_LMG_C` |
| 8 | `null` |
| 9 | `null` |
| 11 | `/Game/MCPGenerated/R72/BP_HeavyXL_BackMount.BP_HeavyXL_BackMount_C` |

### Table_attach_grip_location_DEF（10 行，握把变换）

| 行 id | gun_name | attach_row_number |
|---|---|---|
| 1 | `light_hand_gun_DEF` | 0 |
| 2 | `heavy_hand_gun_DEF` | 0 |
| 3 | `shot_gun_DEF` | 0 |
| 4 | `SMG_DEF` | 0 |
| 5 | `AR_DEF` | 0 |
| 6 | `sniper_DEF` | 0 |
| 7 | `LMG_DEF` | 0 |
| 8 | `camera_DEF` | 0 |
| 9 | `Revolve_DEF` | 0 |
| 10 | `sniper_DEF` | 0 |

`attach_row_number` 全为 0，看似为预留字段，**未参与实际连接**。

## 10. 未知 / 未能确定的部分

| # | 项目 | 状态 | 说明 |
|---|---|---|---|
| 1 | `Gun_Anim_Grip_Enum` 的枚举项名称 | **未知** | 只有 `.uasset`，无 UAssetAPI JSON dump。表中仅能读到 `NewEnumerator0/1`，无法得知 0/1 对应的持枪动画语义。 |
| 2 | `08_specal_mag_type` 的枚举项名称 | **未知** | 同上，仅 `NewEnumerator0/1/2/3`。 |
| 3 | `09_specal_muzzle_type` 的枚举项名称 | **未知** | 同上，仅 `NewEnumerator0/1/2/3`。 |
| 4 | `attach_actor_class`（硬引用）为何全为 0 | **未使用** | 全表为 0，实际走 `attach_actor_class_path` 软引用。 |
| 5 | `attach_need_point` 的语义与单位 | **未知** | 取值 0、500、750、1000、1250、1500、1750、2000、2250、2500、2750、3000、3250、3500、5000，均为 250 的整数倍；字段名含 point，但用作解锁消耗、研究点数还是别的，无数据可证。 |
| 6 | `-1` 之外是否存在「锁定/未解锁」语义 | **未知** | 选配表只有 id 与 -1，无锁定字段；解锁状态可能在存档或别处。 |
| 7 | 增益数值的叠加规则（乘算/加算/上限） | **未知** | 表中只是单条增量，多配件如何合并由运行时决定，数据里没有。 |
| 8 | `can_change_scope?` 的运行时行为 | **部分未知** | 18 行为 true，但「可切换」的具体规则无数据。 |
| 9 | 相机枪 / 左轮的配件为何无网格蓝图 | **未知** | 行 85–93、94–95 软路径为 None，可能复用枪体模型或纯脚本。 |
| 10 | `Table_attach_backpack_data` 的 transform 语义 | **已解码未验证** | 已取出 Location/Rotation/Scale，但坐标系（相对枪体/背包槽）无法从数据确认。 |

---

## 附：文件清单

| 文件 | 说明 |
|---|---|
| `attachments_decoded.json` | 完整解码结果（109 行配件 + 8 槽 + 81 行选配矩阵 + 枚举 + 异常） |
| `ATTACHMENTS-REPORT.md` | 本报告 |
| `decode_attachments.py` | 解码脚本（仅标准库，只读源，不修改 `D:\G2Depart_ModVersion`） |
| `verify_attachments.py` | 校验脚本，回读 JSON 并断言 129 项 |
