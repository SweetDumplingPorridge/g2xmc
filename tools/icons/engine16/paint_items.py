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

import paint                                         # noqa: E402
import semantics                                     # noqa: E402
import text_only                                     # noqa: E402

sys.stdout, sys.stderr = _stdout, _stderr

TABLES = os.path.join(REPO, 'tools', 'gameplay', 'decoded', 'item_tables.json')
TPL = os.path.join(HERE, 'out', 'templates', 'templates.json')
R36 = os.path.join(HERE, 'out', 'r36')
DEFAULT_OUT = os.path.join(HERE, 'out', 'painted')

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

    # Collect first, then plan as a batch.
    #
    # Two different questions, deliberately answered in two places now:
    #   semantics.kind_of()  -- what the item *is*
    #   semantics.plan()     -- which vanilla icons depict that, and which of those
    #                           are still free
    # An earlier version matched a name straight to a template *group* and then
    # spread outlines inside the group, which treated a boot and a helmet as
    # interchangeable: 10 of 34 items came out with the wrong object entirely.
    wanted = []
    for uid in [int(x) for x in args.ids.split(',') if x.strip()]:
        if uid not in by_gid:
            continue
        tbl, r = by_gid[uid]
        wanted.append((uid, tbl, r))

    plan = semantics.plan([(uid, r['name']) for uid, _t, r in wanted], cats)

    for uid, tbl, r in wanted:
        name = r['name']
        text = name + ' ' + str(r.get('type_text', ''))[:160] + ' ' + \
            str(r.get('flavour', ''))[:160]
        tpl, tpl_how, kind = plan.get(uid, (None, 'not planned', None))
        if tpl is None:
            unmapped.append((uid, name, tpl_how))
            print('[needs_draw] %4d %-22s %s' % (uid, name[:22], tpl_how))
            continue
        roles, meta = roles_for(r['rarity_enum'], text, name)
        arr = paint.draw(tpl, roles)

        d = os.path.join(args.out, '%04d' % uid)
        os.makedirs(d, exist_ok=True)
        Image.fromarray(arr).save(os.path.join(d, 'icon.png'))
        Image.fromarray(arr).resize((16 * args.zoom, 16 * args.zoom),
                                    Image.NEAREST).save(os.path.join(d, 'preview.png'))
        with open(os.path.join(d, 'recipe.json'), 'w', encoding='utf-8') as fh:
            json.dump(dict(id=uid, name=name, kind=kind, template=tpl['source'],
                           assign=tpl_how, roles=roles, **meta,
                           lines=paint.lines_of(tpl, roles)), fh,
                      ensure_ascii=False, indent=1)
        rows.append(dict(id=uid, name=name, kind=kind, template=tpl['source'],
                         assign=tpl_how, **meta))
        print('[ok] %4d %-22s %-11s <- %-20s %-16s %s'
              % (uid, name[:22], kind, tpl['source'], tpl_how, meta['tier']))

    with open(os.path.join(args.out, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(painted=rows, needs_draw=[dict(id=i, name=n, why=w)
                                                 for i, n, w in unmapped]),
                  fh, ensure_ascii=False, indent=1)
    print('\n%d painted, %d need a hand-drawn shape -> %s'
          % (len(rows), len(unmapped), args.out))
    return 0


if __name__ == '__main__':
    sys.exit(main())
