# G2 游戏文本集合

从正作 pak 与本仓库既有解码结果整合。全部为 UTF-8，一行一条 JSON。

## 目录

| 路径 | 内容 | 条数 |
| --- | --- | ---: |
| `attachments/attachments.jsonl` | | 109 |
| `dialogue/dialogue.jsonl` | | 5527 |
| `dialogue/speaker_lines.jsonl` | | 3229 |
| `enemies/loot.jsonl` | | 104 |
| `items/affixes.jsonl` | | 275 |
| `items/items.jsonl` | | 1516 |
| `items/suits.jsonl` | | 75 |
| `items/system_text.jsonl` | | 6800 |
| `map/map.jsonl` | | 1404 |
| `narrative/show.jsonl` | | 6768 |
| `npc/npc.jsonl` | | 1094 |
| `quest/quest.jsonl` | | 611 |
| `talents/talents.jsonl` | | 125 |
| `weapons/weapon_text.jsonl` | | 270 |

## 字段

- `items/items.jsonl`：`id`、`table`、`name`、`rarity`、`slot`、`type_text`（槽位共用描述）、
  `flavour`（专属简介）、`suit_id`、`icon`
- `dialogue/dialogue.jsonl`：`asset`、`property`、`text`（原始结构）
- `dialogue/speaker_lines.jsonl`：`asset`、`speaker`、`line`（已配对，最好用）
- 其余文本文件：`category`、`asset`、`asset_path`、`property`、`text`

## 来源

- item_tables.json (1516 item rows, 75 suits, 275 affix rows)
- talents_decoded.json (125 rows)
- attachments_decoded.json (109 rows)
- enemy_loot_decoded.json (104 rows)
- g2_text/strings.jsonl (22474 strings from the pak)

## 未覆盖 / 限制

- **UI 字符串（`Game.locres`）尚未解析**。该文件的头部不是标准 UE4 LocRes 魔数
  （0x0E14E1C5），实测前 16 字节像哈希，且不是 zlib 压缩；按标准格式走读表头
  得不到合理计数，因此没有强行输出，避免产生错位文本。需要单独逆向后补。
- **双语资源**：pak 里 174 个表在 `Content/` 与 `Content/L10N/en/` 各存一份，
  实测英文副本确为英文（`table_show_main_M_022`：中文版 202 条中文串，英文版 1 条）。
  本集合只收中文串，`lang` 字段保留，便于日后补英文对照。
- 对话/演出的 `property` 路径保留原样，便于回溯哪一行取自哪个表。
- 物品文本来自构建表（`table_equipment_info` 等），不是运行时 `table_EQ_info`
  （后者 `item_text_13` 全空，见 DECISIONS D61）。
- 所有文本均为原文转录，未翻译、未改标点。演出表中同一说话人名在多行重复，
  是源数据如此，不是提取重复。
- 已逐文件校验：`(asset_path, property)` 单文件内唯一、无 `U+FFFD`、无控制字符。

## 复现

```bat
python tools\gameplay\decoded\extract_g2_text.py        :: 需要本机 pak + repak + UAssetGUI
python tools\gameplay\decoded\build_text_bundle.py      :: 纯离线整合
```

逐资源原始 JSON 缓存在 `g2_text/`（约 1.9 GB，已 gitignore），本目录是可提交的成果。
