# -*- coding: utf-8 -*-
"""paint_items.py -- select a template per catalogue item and paint it.

The workflow the task describes, implemented end to end and without a model:

  1. read name / type / flavour / rarity from the catalogue;
  2. choose a template group from the item's nouns (a lookup, so the choice is
     explainable and repeatable);
  3. pick the colour roles from the rarity tier (coarse dull low, refined bright
     high) and from material words in the text;
  4. emit the 16x16 PNG, an 8x preview, and the record of every choice.

The choice function is deliberately dumb and legible. Where no template fits, it
says so rather than forcing a wrong shape -- that is the task's "禁止为了强行使用
模板而牺牲可辨识度".

  python tools/icons/engine16/paint_items.py --ids 128,667,771
"""
import argparse
import io
import json
import os
import sys

import numpy as np
from PIL import Image

# `text_only` rewraps sys.stdout at import time, which leaves the original stream
# closed and makes later writes raise "I/O operation on closed file". Capture the
# real streams first and restore them afterwards.
_stdout, _stderr = sys.stdout, sys.stderr

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, os.path.join(HERE, '..'))
sys.path.insert(0, HERE)

import assign                                        # noqa: E402
import paint                                         # noqa: E402
import text_only                                     # noqa: E402

sys.stdout, sys.stderr = _stdout, _stderr

TABLES = os.path.join(REPO, 'tools', 'gameplay', 'decoded', 'item_tables.json')
TPL = os.path.join(HERE, 'out', 'templates', 'templates.json')
R36 = os.path.join(HERE, 'out', 'r36')
DEFAULT_OUT = os.path.join(HERE, 'out', 'painted')

# item nouns -> template group. Longest key wins. Anything absent is reported,
# never silently mapped to a wrong shape.
NOUN_TO_GROUP = [
    ('匕首', 'blade'), ('短刀', 'blade'), ('剑', 'blade'), ('刀刃', 'blade'),
    ('刃', 'blade'), ('镰', 'blade'),
    ('扫帚', 'tool_device'), ('法杖', 'tool_device'), ('棍', 'tool_device'),
    ('锤', 'axe_heavy'), ('斧', 'axe_heavy'), ('矛', 'ranged_ammo'),
    ('枪', 'tool_device'), ('弓', 'ranged_ammo'), ('弩', 'ranged_ammo'),
    ('弹', 'component'), ('弹匣', 'component'), ('齿轮', 'component'),
    ('轮组', 'component'), ('传动', 'component'), ('磁', 'component'),
    ('发生器', 'component'), ('装置', 'component'), ('驱动', 'component'),
    ('核心', 'component'), ('芯片', 'component'), ('部件', 'component'),
    ('卷轴', 'document'), ('纸', 'document'), ('书', 'document'),
    ('地图', 'document'), ('文件', 'document'), ('配方', 'document'),
    ('头盔', 'boots_armour'), ('面罩', 'boots_armour'), ('护甲', 'boots_armour'),
    ('插板', 'boots_armour'), ('护肩', 'boots_armour'), ('肩甲', 'boots_armour'),
    ('靴', 'boots_armour'), ('鞋', 'boots_armour'),
    ('手铠', 'boots_armour'), ('手套', 'boots_armour'), ('护手', 'boots_armour'),
    ('腰带', 'boots_armour'), ('拘束带', 'boots_armour'), ('裤袜', 'organic'),
    ('袜', 'organic'),
    ('药', 'bottle_vial'), ('药剂', 'bottle_vial'), ('药水', 'bottle_vial'),
    ('瓶', 'bottle_vial'), ('试管', 'bottle_vial'), ('饮料', 'bottle_vial'),
    ('蛋糕', 'food_drink'), ('面包', 'food_drink'), ('肉', 'food_drink'),
    ('瓜', 'food_drink'), ('茶', 'food_drink'), ('食物', 'food_drink'),
    ('蛋', 'food_drink'), ('饭', 'food_drink'),
    ('戒指', 'gem_crystal'), ('指环', 'gem_crystal'), ('宝石', 'gem_crystal'),
    ('水晶', 'gem_crystal'), ('结晶', 'gem_crystal'), ('晶', 'gem_crystal'),
    ('龟甲', 'ingot_plate'), ('壳', 'ingot_plate'), ('铁', 'ingot_plate'),
    ('钢', 'ingot_plate'), ('铜', 'ingot_plate'), ('银', 'ingot_plate'),
    ('组织', 'organic'), ('样本', 'organic'), ('血肉', 'organic'),
    ('绷带', 'organic'), ('布', 'organic'), ('绒', 'organic'),
    ('钥匙', 'organic'), ('盒', 'ingot_plate'), ('箱', 'ingot_plate'),
    # names whose shape is only implied by the flavour text
    ('孢子', 'organic'), ('弥散', 'organic'),
    ('坠', 'gem_crystal'), ('项链', 'gem_crystal'), ('吊坠', 'gem_crystal'),
    ('披风', 'organic'), ('外套', 'organic'), ('外褂', 'organic'),
    ('道袍', 'organic'), ('长袍', 'organic'), ('衣', 'organic'),
    # bare skin / limbs: the name implies a foot or a hand
    ('光脚', 'boots_armour'), ('脚', 'boots_armour'),
    ('吐司', 'food_drink'), ('面包片', 'food_drink'),
    ('星核', 'gem_crystal'), ('震荡', 'component'),
]

# material words -> base colour, and how strong the highlight should be
MATERIAL_HUE = [
    (('铁', '钢', 'steel', 'iron'), 0.58, 0.10),
    (('银', 'silver'), 0.60, 0.14),
    (('金', 'gold', 'brass'), 0.12, 0.55),
    (('铜', 'copper'), 0.07, 0.45),
    (('木', 'wood'), 0.08, 0.35),
    (('皮', 'leather'), 0.06, 0.30),
    (('赤', '红', 'red', 'blood'), 0.99, 0.55),
    (('紫', 'purple'), 0.78, 0.45),
    (('绿', '草', 'green', '苔'), 0.33, 0.35),
    (('蓝', 'blue'), 0.62, 0.40),
    (('玻璃', 'glass'), 0.53, 0.25),
    (('药', 'potion'), 0.28, 0.50),
]

# rarity -> (tier name, luminance base, saturation, contrast between shades)
TIERS = {
    'NewEnumerator0': ('劣质', 46, 0.20, 0.55),
    'NewEnumerator3': ('普通', 52, 0.24, 0.65),
    'NewEnumerator4': ('优良', 58, 0.28, 0.75),
    'NewEnumerator5': ('精良', 64, 0.32, 0.85),
    'NewEnumerator6': ('史诗', 70, 0.36, 0.95),
    'NewEnumerator7': ('遗物', 76, 0.40, 1.05),
}


def hsv_to_hex(h, s, v):
    h = h % 1.0
    i6 = int(h * 6) % 6
    f = h * 6 - int(h * 6)
    p = v * (1 - s)
    q = v * (1 - f * s)
    t = v * (1 - (1 - f) * s)
    rgb = [(v, t, p), (q, v, p), (p, v, t), (p, q, v), (t, p, v), (v, p, q)][i6]
    return '#%02X%02X%02X' % tuple(int(max(0, min(1, c)) * 255) for c in rgb)


# Prefer a template whose own name shares a word with the item, so a boot uses a
# boot and not a chestplate. Used before falling back to a hash pick inside the
# group; this is what stops "短靴 -> leather_chestplate".
PREFER = [
    ('短靴', ['boots']), ('靴', ['boots']), ('鞋', ['boots']),
    ('头盔', ['helmet']), ('面罩', ['helmet']),
    ('手铠', ['chestplate', 'boots']), ('手套', ['chestplate', 'boots']),
    ('护甲', ['chestplate']), ('插板', ['chestplate']),
    ('护肩', ['chestplate']), ('肩甲', ['chestplate']),
    ('腰带', ['leggings', 'chestplate']), ('拘束带', ['leggings']),
    ('匕首', ['iron_sword', 'stone_sword']), ('短刀', ['iron_sword']),
    ('剑', ['iron_sword']), ('刃', ['iron_sword']),
    ('扫帚', ['fishing_rod', 'carrot_on_a_stick']),
    ('卷轴', ['written_book', 'paper']), ('纸', ['paper']),
    ('书', ['book']), ('地图', ['map']),
    ('绷带', ['rabbit_hide', 'leather']), ('布', ['rabbit_hide', 'leather']),
    ('绒', ['rabbit_hide']), ('组织', ['rotten_flesh', 'kelp']),
    ('钥匙', ['bone', 'stick']), ('龟甲', ['turtle_helmet', 'iron_nugget']),
    ('戒指', ['lapis_lazuli', 'quartz']), ('指环', ['quartz']),
    ('齿轮', ['observer', 'comparator']), ('轮组', ['observer', 'piston']),
    ('弹', ['arrow', 'spectral_arrow']),
    ('角瓜', ['melon_slice', 'potato']), ('蛋糕', ['cake', 'cookie']),
    ('面包', ['bread']), ('烤', ['bread', 'cooked_beef']),
    ('茶', ['honey_bottle', 'potion']), ('药', ['potion', 'honey_bottle']),
    ('蛋', ['cookie']),
]


def pick_template(cats, group, name):
    """-> (template, how). Name affinity first, then a stable hash pick."""
    pool = cats.get(group) or []
    if not pool:
        return None, 'empty group'
    for key, wants in sorted(PREFER, key=lambda kv: -len(kv[0])):
        if key not in name:
            continue
        for want in wants:
            for t in pool:
                if t['source'] == want:
                    return t, 'name:' + key + '->' + want
        for t in pool:
            if any(w in t['source'] for w in wants):
                return t, 'name:' + key + '~' + t['source']
    return pool[abs(hash(name)) % len(pool)], 'group-hash'


def group_for(name, slot=''):
    text = name or ''
    for key, g in sorted(NOUN_TO_GROUP, key=lambda kv: -len(kv[0])):
        if key in text:
            return g, 'name:' + key
    return None, 'unmapped'


def material_of(text):
    for keys, hue, hi in MATERIAL_HUE:
        for k in keys:
            if k in text:
                return hue, hi, k
    return None, None, None


def roles_for(rarity, material_text, seed_text):
    tier, base_l, sat, contrast = TIERS.get(rarity, TIERS['NewEnumerator0'])
    hue, hi_boost, mat = material_of(material_text)
    if hue is None:
        # deterministic per item so the same item always gets the same colour
        hue = (abs(hash(seed_text)) % 1000) / 1000.0
        mat = 'derived'
    v_base = base_l / 100.0
    v_sh = max(0.06, v_base - 0.20 * contrast)
    v_hi = min(1.0, v_base + 0.30 * contrast * (hi_boost or 0.6))
    # the outline is the same hue, much darker: vanilla edges are the material's own
    # dark tone, not pure black
    return {
        'outline': hsv_to_hex(hue, min(1.0, sat + 0.10), v_sh * 0.45),
        'shadow': hsv_to_hex(hue, sat, v_sh),
        'base': hsv_to_hex(hue, sat, v_base),
        'highlight': hsv_to_hex(hue, max(0.0, sat - 0.12), v_hi),
    }, dict(tier=tier, hue=round(hue, 3), material=mat)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--ids', required=True)
    ap.add_argument('--out', default=DEFAULT_OUT)
    ap.add_argument('--zoom', type=int, default=8)
    args = ap.parse_args()

    cats = json.load(open(TPL, encoding='utf-8'))
    tables = json.load(open(TABLES, encoding='utf-8'))
    by_gid = {}
    for tbl in ('equipment', 'use', 'misc', 'upgrade_mods'):
        for r in tables[tbl]:
            by_gid[r['global_id']] = (tbl, r)

    os.makedirs(args.out, exist_ok=True)
    rows, unmapped = [], []

    # Collect first, then assign as a batch: template choice needs to know what the
    # siblings in the same group took, otherwise six scrolls all become one book.
    wanted = []
    for uid in [int(x) for x in args.ids.split(',') if x.strip()]:
        if uid not in by_gid:
            continue
        tbl, r = by_gid[uid]
        group, how = group_for(r['name'], r.get('slot_enum', ''))
        wanted.append((uid, tbl, r, group, how))

    assignable = [(uid, r['name'], g) for uid, _t, r, g, _h in wanted if g]
    plan, _cats = assign.load(assignable)

    for uid, tbl, r, group, how in wanted:
        name = r['name']
        text = name + ' ' + str(r.get('type_text', ''))[:160] + ' ' + \
            str(r.get('flavour', ''))[:160]
        if not group:
            unmapped.append((uid, name, how))
            print('[unmapped] %4d %-24s (%s)' % (uid, name[:24], how))
            continue
        tpl, tpl_how = plan.get(uid, (None, 'not planned'))
        if tpl is None:
            unmapped.append((uid, name, tpl_how))
            print('[unmapped] %4d %-24s (%s)' % (uid, name[:24], tpl_how))
            continue
        roles, meta = roles_for(r['rarity_enum'], text, name)
        arr = paint.draw(tpl, roles)

        d = os.path.join(args.out, '%04d' % uid)
        os.makedirs(d, exist_ok=True)
        Image.fromarray(arr).save(os.path.join(d, 'icon.png'))
        Image.fromarray(arr).resize((16 * args.zoom, 16 * args.zoom),
                                    Image.NEAREST).save(os.path.join(d, 'preview.png'))
        with open(os.path.join(d, 'recipe.json'), 'w', encoding='utf-8') as fh:
            json.dump(dict(id=uid, name=name, group=group, matched_by=how,
                           template=tpl['source'], assign=tpl_how,
                           roles=roles, **meta,
                           lines=paint.lines_of(tpl, roles)), fh,
                      ensure_ascii=False, indent=1)
        rows.append(dict(id=uid, name=name, group=group, template=tpl['source'],
                         matched_by=how, assign=tpl_how, **meta))
        print('[ok] %4d %-24s %-13s <- %-20s %-8s %s'
              % (uid, name[:24], group, tpl['source'], tpl_how, meta['tier']))

    with open(os.path.join(args.out, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(painted=rows, unmapped=[dict(id=i, name=n, why=w)
                                               for i, n, w in unmapped]),
                  fh, ensure_ascii=False, indent=1)
    print('\n%d painted, %d unmapped -> %s' % (len(rows), len(unmapped), args.out))
    return 0


if __name__ == '__main__':
    sys.exit(main())
