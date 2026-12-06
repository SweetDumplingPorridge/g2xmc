# -*- coding: utf-8 -*-
"""build_prompts.py -- turn the decoded item catalogue into structured prompts.

Key rules (issue #9 §2):
  * key by the stable original ID, never by the display name (names collide:
    "魔女的迷之药剂" appears 41 times);
  * only send minimal, non-sensitive fields (subject / material / colour /
    silhouette) -- no private reference images, no whole-table dumps;
  * deterministic template by default, no paid API;
  * output JSONL with id, prompts, style bucket and keep/redesign features.

Usage:
  python tools/icons/build_prompts.py                 # all 1516 rows
  python tools/icons/build_prompts.py --ids 1,2,3     # a subset
  python tools/icons/build_prompts.py --trial         # the 12 trial items
"""
import argparse
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))
TABLES = os.path.join(REPO, 'tools', 'gameplay', 'decoded', 'item_tables.json')
ICON_MAP = os.path.join(REPO, 'export', 'icons', 'icon_map.json')
OUT = os.path.join(HERE, 'prompts')
OVERRIDES = os.path.join(HERE, 'prompts', 'prompt_overrides.json')

# 12 trial items covering the categories the issue asks for.
TRIAL_IDS = [1, 2, 15, 168, 468, 587, 636, 667, 771, 862, 1230, 1440]

SLOT_STYLE = {
    '手部': 'worn glove', '腰部': 'belt', '主武器类': 'large weapon', '副武器/匕首': 'small blade',
    '上装（外套/夹克）': 'jacket', '下装/腿甲': 'leg armour', '护盾发生器': 'shield generator',
    '护甲（肩甲/胸甲）': 'armour plate', '背包/挎包': 'bag', '涂装': 'spray pattern',
    '袜子': 'stockings', '饰品类': 'trinket',
}

# Words that describe mood/backstory rather than pixels; never sent to the model.
FLAVOUR_NOISE = re.compile(
    r'(幻想乡|魔力|神|妖怪|人类|据说|传说|故事|历史|传说中|曾经|因为|所以|但是|以及|'
    r'被认为|相传|据传|似乎|或许|大概|可能|当年|如今|过去|未来)')

MATERIALS = [
    ('金属', 'steel'), ('钢', 'steel'), ('铁', 'iron'), ('铜', 'copper'), ('银', 'silver'),
    ('金', 'gold'), ('合金', 'alloy'), ('木', 'wood'), ('竹', 'bamboo'), ('皮', 'leather'),
    ('布', 'cloth'), ('绸', 'silk'), ('丝', 'silk'), ('棉', 'cotton'), ('毛', 'wool'),
    ('骨', 'bone'), ('牙', 'ivory'), ('晶', 'crystal'), ('玉', 'jade'), ('石', 'stone'),
    ('玻璃', 'glass'), ('陶瓷', 'ceramic'), ('塑料', 'plastic'), ('橡胶', 'rubber'),
    ('纸', 'paper'), ('纸艺', 'papercraft'), ('发条', 'clockwork'), ('机械', 'mechanical'),
    ('电子', 'electronic'), ('能量', 'energy'), ('光', 'glowing'), ('磁', 'magnetic'),
]

COLOURS = [
    ('红', 'red'), ('赤', 'crimson'), ('绯', 'scarlet'), ('蓝', 'blue'), ('青', 'cyan'),
    ('绿', 'green'), ('黄', 'yellow'), ('金', 'golden'), ('紫', 'purple'), ('黑', 'black'),
    ('白', 'white'), ('银', 'silver'), ('灰', 'grey'), ('褐', 'brown'), ('棕', 'brown'),
    ('橙', 'orange'), ('粉', 'pink'), ('透明', 'transparent'),
]

NEGATIVE = ('blurry, soft shading, gradient background, photo, 3d render, text, watermark, '
            'signature, jpeg artifacts, anti-aliased edges, high resolution detail, '
            'realistic lighting, depth of field, cropped, multiple objects')


def load():
    tables = json.load(open(TABLES, encoding='utf-8'))
    icons = json.load(open(ICON_MAP, encoding='utf-8'))
    rows = {}
    for key in ('equipment', 'use', 'misc', 'upgrade_mods'):
        for r in tables[key]:
            rows[str(r['global_id'])] = dict(r, _group=key)
    return rows, icons


def extract(text, table):
    hits = []
    for zh, en in table:
        if zh in text and en not in hits:
            hits.append(en)
    return hits[:3]


def silhouette_hint(text):
    """Short, pixel-relevant clause of the description (no lore)."""
    if not text:
        return ''
    m = re.split(r'[。！？\n]', text)[0]
    m = FLAVOUR_NOISE.sub('', m)
    return m.strip()[:48]


def build_row(uid, row, icon, overrides=None):
    """Compose one prompt row. `overrides[uid]['positive']` wins when present."""
    override = (overrides or {}).get(str(uid))
    if override and override.get('positive'):
        text = ' '.join(x for x in (row.get('type_text'), row.get('flavour')) if x)
        return dict(
            id=int(uid), name=row['name'],
            category=icon.get('cat', ''), sub=icon.get('sub', ''),
            icon=icon.get('png', ''), icon_source_hash=icon.get('file', ''),
            positive=override['positive'], negative=NEGATIVE,
            style='pixel-art-16x16',
            keep=['silhouette', 'dominant colour', 'material read'],
            redesign=['outline', 'shading bands', 'proportions for 16x16 legibility'],
            notes='prompt is an explicit override: ' + override.get('why', ''),
            override=True,
        )

    group = row['_group']
    if group == 'equipment':
        style = SLOT_STYLE.get(icon.get('sub', ''), 'equipment')
        kind = icon.get('sub', '')
    elif group == 'use':
        style = 'consumable'
        kind = icon.get('sub', '')
    elif group == 'upgrade_mods':
        style = 'modification part'
        kind = '强化部件'
    else:
        style = 'material item'
        kind = icon.get('sub', '')

    text = ' '.join(x for x in (row.get('type_text'), row.get('flavour')) if x)
    materials = extract(text, MATERIALS)
    colours = extract(text, COLOURS)
    hint = silhouette_hint(row.get('type_text') or '')

    bits = ['pixel art', '16x16', 'Minecraft item sprite', style]
    if materials:
        bits.append(', '.join(materials))
    if colours:
        bits.append(', '.join(colours))
    if hint:
        bits.append('shape: %s' % hint)
    bits.append('single object, centred, plain background')

    positive = ', '.join(bits)
    return dict(
        id=int(uid),
        name=row['name'],
        category=icon.get('cat', ''),
        sub=kind,
        icon=icon.get('png', ''),
        icon_source_hash=icon.get('file', ''),
        positive=positive,
        negative=NEGATIVE,
        style='pixel-art-16x16',
        keep=['silhouette', 'dominant colour', 'material read'],
        redesign=['outline', 'shading bands', 'proportions for 16x16 legibility'],
        notes='display name is not unique; key on id',
    )


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--ids', default='', help='comma separated ids')
    ap.add_argument('--trial', action='store_true', help='the 12 trial items')
    ap.add_argument('--out', default=os.path.join(OUT, 'prompts.jsonl'))
    args = ap.parse_args()

    rows, icons = load()
    overrides = {}
    if os.path.exists(OVERRIDES):
        with open(OVERRIDES, encoding='utf-8') as fh:
            overrides = json.load(fh)
    if args.trial:
        wanted = [str(i) for i in TRIAL_IDS]
    elif args.ids:
        wanted = [x.strip() for x in args.ids.split(',') if x.strip()]
    else:
        wanted = sorted(rows, key=int)

    missing = [i for i in wanted if i not in rows or i not in icons]
    if missing:
        raise SystemExit('no icon/table row for ids: %s' % ', '.join(missing))

    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    tmp = args.out + '.tmp'
    with open(tmp, 'w', encoding='utf-8') as fh:
        for uid in wanted:
            fh.write(json.dumps(build_row(uid, rows[uid], icons[uid], overrides),
                                ensure_ascii=False) + '\n')
    os.replace(tmp, args.out)
    n_override = sum(1 for uid in wanted if str(uid) in overrides)
    print('wrote %d prompts -> %s (%d explicit overrides)'
          % (len(wanted), args.out, n_override))
    return 0


if __name__ == '__main__':
    sys.exit(main())
