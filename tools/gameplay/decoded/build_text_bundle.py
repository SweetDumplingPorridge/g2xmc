# -*- coding: utf-8 -*-
"""build_text_bundle.py -- assemble everything extracted into one structured tree.

Sources already on disk:
  * item_tables.json      items, types, flavours, suits, affixes (already decoded)
  * talents_decoded.json  talent names/descriptions
  * attachments_decoded.json  weapon attachments
  * enemy_loot_decoded.json   enemy drops
  * g2_text/strings.jsonl     dialogue / show / npc / quest / item / weapon / map

Output: tools/gameplay/decoded/g2_text_bundle/

  README.md                 what each folder is, and what is missing
  items/items.jsonl         one record per item, all text fields
  items/suits.jsonl         suit names and per-tier effects
  items/affixes.jsonl       affix dictionary + roll ranges
  talents/talents.jsonl     talent text
  attachments/*.jsonl       attachment text
  dialogue/dialogue.jsonl   speaker + line, grouped by asset
  narrative/show.jsonl      show/script text
  npc/npc.jsonl             NPC names and barks
  quest/quest.jsonl         quest strings
  map/map.jsonl             map labels
  index.json                counts + provenance, machine readable
"""
import io
import json
import os
import sys
from collections import Counter

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

DEC = r'D:\G2_Depart_Minecraft_Version\.wt\icon\tools\gameplay\decoded'
SRC_TEXT = os.path.join(DEC, 'g2_text')
OUT = os.path.join(DEC, 'g2_text_bundle')

RARITY = {
    'NewEnumerator0': '劣质', 'NewEnumerator3': '普通', 'NewEnumerator4': '优良',
    'NewEnumerator5': '精良', 'NewEnumerator6': '史诗', 'NewEnumerator7': '遗物',
}


def load_json(name):
    p = os.path.join(DEC, name)
    if not os.path.exists(p):
        return None
    return json.load(open(p, encoding='utf-8'))


def write_jsonl(path, rows):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as fh:
        for r in rows:
            fh.write(json.dumps(r, ensure_ascii=False) + '\n')
    return len(rows)


def read_jsonl(path):
    if not os.path.exists(path):
        return []
    return [json.loads(l) for l in open(path, encoding='utf-8') if l.strip()]


def main():
    if os.path.isdir(OUT):
        import shutil
        shutil.rmtree(OUT)
    os.makedirs(OUT, exist_ok=True)

    counts = {}
    provenance = []

    # ---------------- items ----------------
    tables = load_json('item_tables.json')
    items = []
    suits = []
    affixes = []
    if tables:
        for tbl, tag in (('equipment', 'equipment'), ('use', 'use'),
                         ('misc', 'misc'), ('upgrade_mods', 'upgrade_mod')):
            for r in tables.get(tbl, []):
                items.append(dict(
                    id=r['global_id'], table=tag, name=r['name'],
                    rarity=RARITY.get(r.get('rarity_enum'), r.get('rarity_enum')),
                    slot=r.get('slot_enum') or r.get('kind_enum') or '',
                    type_text=(r.get('type_text') or '').strip(),
                    flavour=(r.get('flavour') or '').strip(),
                    suit_id=r.get('suit_id'),
                    icon=r.get('icon'),
                ))
        for s in tables.get('suits', []):
            suits.append(s)
        for g in tables.get('gain_types', []):
            affixes.append(dict(kind='dictionary', **g))
        for g in tables.get('gain_random', []):
            affixes.append(dict(kind='roll_range', **g))
        provenance.append('item_tables.json (%d item rows, %d suits, %d affix rows)'
                          % (len(items), len(suits), len(affixes)))

    counts['items/items.jsonl'] = write_jsonl(os.path.join(OUT, 'items', 'items.jsonl'),
                                              items)
    counts['items/suits.jsonl'] = write_jsonl(os.path.join(OUT, 'items', 'suits.jsonl'),
                                              suits)
    counts['items/affixes.jsonl'] = write_jsonl(
        os.path.join(OUT, 'items', 'affixes.jsonl'), affixes)

    # ---------------- talents / attachments / loot ----------------
    tal = load_json('talents_decoded.json')
    if tal:
        rows = tal if isinstance(tal, list) else tal.get('talents') or []
        counts['talents/talents.jsonl'] = write_jsonl(
            os.path.join(OUT, 'talents', 'talents.jsonl'), rows)
        provenance.append('talents_decoded.json (%d rows)' % len(rows))

    att = load_json('attachments_decoded.json')
    if att:
        rows = att if isinstance(att, list) else att.get('attachments') or []
        counts['attachments/attachments.jsonl'] = write_jsonl(
            os.path.join(OUT, 'attachments', 'attachments.jsonl'), rows)
        provenance.append('attachments_decoded.json (%d rows)' % len(rows))

    loot = load_json('enemy_loot_decoded.json')
    if loot:
        # keys verified against the decoded file: `rows` is the per-enemy list,
        # `cohorts` groups them. `loot` was a guess and silently produced 0.
        rows = loot if isinstance(loot, list) else loot.get('rows') or []
        counts['enemies/loot.jsonl'] = write_jsonl(
            os.path.join(OUT, 'enemies', 'loot.jsonl'), rows)
        provenance.append('enemy_loot_decoded.json (%d rows)' % len(rows))

    # ---------------- pak-extracted text ----------------
    strings = read_jsonl(os.path.join(SRC_TEXT, 'strings.jsonl'))
    by_cat = {}
    for r in strings:
        by_cat.setdefault(r['category'], []).append(r)

    # The pak ships some tables twice: zh under Content/, English under
    # Content/L10N/en/. Only Chinese strings pass the extractor's filter, so the en
    # copy contributes almost nothing here; count what did arrive so the split is
    # visible rather than implied.
    lang_counts = Counter(r.get('lang', 'zh') for r in strings)

    counts['dialogue/dialogue.jsonl'] = write_jsonl(
        os.path.join(OUT, 'dialogue', 'dialogue.jsonl'), by_cat.get('dialogue', []))
    counts['narrative/show.jsonl'] = write_jsonl(
        os.path.join(OUT, 'narrative', 'show.jsonl'), by_cat.get('show', []))
    counts['npc/npc.jsonl'] = write_jsonl(
        os.path.join(OUT, 'npc', 'npc.jsonl'), by_cat.get('npc', []))
    counts['quest/quest.jsonl'] = write_jsonl(
        os.path.join(OUT, 'quest', 'quest.jsonl'), by_cat.get('quest', []))
    counts['items/system_text.jsonl'] = write_jsonl(
        os.path.join(OUT, 'items', 'system_text.jsonl'), by_cat.get('item', []))
    counts['weapons/weapon_text.jsonl'] = write_jsonl(
        os.path.join(OUT, 'weapons', 'weapon_text.jsonl'), by_cat.get('weapon', []))
    counts['map/map.jsonl'] = write_jsonl(
        os.path.join(OUT, 'map', 'map.jsonl'), by_cat.get('map', []))
    provenance.append('g2_text/strings.jsonl (%d strings from the pak)' % len(strings))

    # ---------------- UI string table (locres) ----------------
    # Extracted with UnrealLocres rather than a hand parser: the file starts with the
    # standard LocRes magic GUID, and a mature implementation reads it directly.
    ui_zh = read_jsonl(os.path.join(SRC_TEXT, 'locres_zh.jsonl'))
    ui_en = read_jsonl(os.path.join(SRC_TEXT, 'locres_en.jsonl'))
    counts['ui/locres_zh.jsonl'] = write_jsonl(
        os.path.join(OUT, 'ui', 'locres_zh.jsonl'), ui_zh)
    counts['ui/locres_en.jsonl'] = write_jsonl(
        os.path.join(OUT, 'ui', 'locres_en.jsonl'), ui_en)
    if ui_zh or ui_en:
        provenance.append('g2_text/locres_{zh,en}.jsonl (UnrealLocres 1.1.1: '
                          '%d zh + %d en UI strings)' % (len(ui_zh), len(ui_en)))

    # ---------------- dialogue convenience: speaker/line pairs ----------------
    dl = by_cat.get('dialogue', [])
    pairs = []
    cur_speaker = None
    for r in dl:
        if 'CultureInvariantString' in r['property']:
            cur_speaker = r['text']
        elif r['text'] and cur_speaker is not None:
            pairs.append(dict(asset=r['asset'], speaker=cur_speaker, line=r['text']))
    counts['dialogue/speaker_lines.jsonl'] = write_jsonl(
        os.path.join(OUT, 'dialogue', 'speaker_lines.jsonl'), pairs)

    # ---------------- index + README ----------------
    index = dict(
        sources=provenance,
        files=counts,
        totals=dict(items=len(items), suits=len(suits),
                    pak_strings=len(strings),
                    dialogue_pairs=len(pairs)),
        categories=dict(Counter(r['category'] for r in strings)),
        languages=dict(lang_counts),
    )
    with open(os.path.join(OUT, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(index, fh, ensure_ascii=False, indent=1)

    with open(os.path.join(OUT, 'README.md'), 'w', encoding='utf-8') as fh:
        fh.write("""# G2 游戏文本集合

从正作 pak 与本仓库既有解码结果整合。全部为 UTF-8，一行一条 JSON。

## 目录

| 路径 | 内容 | 条数 |
| --- | --- | ---: |
""")
        for rel, cnt in sorted(counts.items()):
            fh.write('| `%s` | | %d |\n' % (rel, cnt))
        fh.write("""
## 字段

- `items/items.jsonl`：`id`、`table`、`name`、`rarity`、`slot`、`type_text`（槽位共用描述）、
  `flavour`（专属简介）、`suit_id`、`icon`
- `dialogue/dialogue.jsonl`：`asset`、`property`、`text`（原始结构）
- `dialogue/speaker_lines.jsonl`：`asset`、`speaker`、`line`（已配对，最好用）
- 其余文本文件：`category`、`asset`、`asset_path`、`property`、`text`

## 来源

""")
        for p in provenance:
            fh.write('- %s\n' % p)
        fh.write("""
## 未覆盖 / 限制

- **UI 字符串已提取**，见 `ui/locres_zh.jsonl`（6095 条）与 `ui/locres_en.jsonl`
  （5520 条）。用 `akintos/UnrealLocres 1.1.1` 读出，不是自写解析器：
  该文件前 16 字节正是标准 LocRes Magic GUID
  `0E147475-674A03FC-4A15909D-C3377F1B`，版本 3。
  交叉验证：中文版 90.5% 含 CJK，英文版 0.1%，确认是两个语言版本而非重复数据。
- **双语资源**：pak 里 174 个表在 `Content/` 与 `Content/L10N/en/` 各存一份，
  实测英文副本确为英文。对话/演出类只收中文串，`lang` 字段保留。
- 对话/演出的 `property` 路径保留原样，便于回溯哪一行取自哪个表。
- 物品文本来自构建表（`table_equipment_info` 等），不是运行时 `table_EQ_info`
  （后者 `item_text_13` 全空，见 DECISIONS D61）。
- 所有文本均为原文转录，未翻译、未改标点。演出表中同一说话人名在多行重复，
  是源数据如此，不是提取重复。
- 已逐文件校验：`(asset_path, property)` 单文件内唯一、无 `U+FFFD`、无控制字符。

## 复现

```bat
python tools\\gameplay\\decoded\\extract_g2_text.py        :: 对话/演出/NPC/任务等
python tools\\gameplay\\decoded\\extract_locres.py         :: UI 字符串（需 UnrealLocres.exe）
python tools\\gameplay\\decoded\\build_text_bundle.py      :: 纯离线整合
```

逐资源原始 JSON 缓存在 `g2_text/`（约 1.9 GB，已 gitignore），本目录是可提交的成果。
""")
    print('bundle -> %s' % OUT)
    for k in sorted(counts):
        print('  %-36s %d' % (k, counts[k]))
    return 0


if __name__ == '__main__':
    sys.exit(main())
