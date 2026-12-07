# -*- coding: utf-8 -*-
"""text_only.py -- a pure text-to-image run, no reference image at all.

The user asked to try a fully textual route and see one version. Everything the
image-guided runs relied on is removed:

  * no guide        -> pixy gets guide=None, so the sprite comes from the prompt;
  * palette         -> still a fixed palette, because pixy can only emit palette
                       indices, but the palette comes from the rarity tier, not
                       from the original icon.

Prompts follow the user's three rules:

  * upgrade parts share ONE base look -- no per-purpose icon, two base forms only
    (armour-class and trinket-class), told apart by the item's own name in game;
  * same-category misc items may vary by recolour and added detail;
  * low rarity reads coarse, high rarity reads refined: the prompt says which, and
    the palette is wider/lighter for the upper tiers.

  python tools/icons/engine16/text_only.py --ids 58,157,... --out out/text36
"""
import argparse
import hashlib
import io
import json
import os
import sys
import time

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, os.path.join(HERE, '..'))
sys.path.insert(0, HERE)

import pixy                                        # noqa: E402
from english_terms import NO_ARTICLE, noun_for     # noqa: E402

TABLES = os.path.join(REPO, 'tools', 'gameplay', 'decoded', 'item_tables.json')
R36 = os.path.join(HERE, 'out', 'r36')
DEFAULT_OUT = os.path.join(HERE, 'out', 'text36')

# rarity_enum -> (tier name, 0..5, palette size, craft wording)
TIERS = {
    'NewEnumerator0': ('劣质', 0, 5, 'crude, rough, chipped, simple flat shapes, '
                                   'two tone only, no ornament'),
    'NewEnumerator3': ('普通', 1, 6, 'plain, serviceable, few flat colours, '
                                     'slight wear, minimal detail'),
    'NewEnumerator4': ('优良', 2, 7, 'well made, clean edges, three shading steps, '
                                     'one small highlight'),
    'NewEnumerator5': ('精良', 3, 9, 'refined, crisp silhouette, clear highlight '
                                     'and shadow, a little engraved detail'),
    'NewEnumerator6': ('史诗', 4, 12, 'ornate, layered detail, bright highlight, '
                                      'engraved pattern, distinct dark rim'),
    'NewEnumerator7': ('遗物', 5, 16, 'masterwork, intricate engraved detail, '
                                      'multiple highlights, precious accents'),
}

# the two base looks the user wants for upgrade parts, nothing finer
UPGRADE_BASE = {
    '防具类': ('a rolled parchment scroll tied with a cord, warm paper and dark '
               'cord, single object'),
    '武器类': ('a rolled parchment scroll tied with a cord, warm paper and dark '
               'cord, single object'),
    '饰品类': ('a small folded paper packet tied with a thread, cream paper and '
               'dark thread, single object'),
    '通用': ('a small folded paper packet tied with a thread, cream paper and '
             'dark thread, single object'),
}


def load_tables():
    d = json.load(open(TABLES, encoding='utf-8'))
    by_gid = {}
    for tbl in ('equipment', 'use', 'misc', 'upgrade_mods'):
        for r in d[tbl]:
            by_gid[r['global_id']] = (tbl, r)
    return by_gid


# Colour words win over material words: "赤色拘束带" is red cloth, and the earlier
# list matched 布 (hue 0.09, brown) first, so the belt came out orange. Order here
# is priority, not specificity.
MATERIAL_HUE = [
    (('赤', '血', 'red', 'scarlet', 'crimson'), 0.995),
    (('紫', 'purple', 'violet', '魔', 'magic'), 0.78),
    (('金', 'gold', 'brass', '铜', 'copper'), 0.11),
    (('绿', '草', 'leaf', 'green', '苔', '瓜', '茶', 'olive'), 0.33),
    (('蓝', 'blue', 'azure'), 0.62),
    (('玻璃', 'glass', '水晶', 'crystal', '冰', 'ice'), 0.53),
    (('铁', '钢', '银', 'metal', 'steel', 'iron', 'silver'), 0.58),
    (('药', 'potion', '液', 'oil', '毒'), 0.28),
    (('木', 'wood', 'wool', '布', 'cloth', '绒'), 0.09),
    (('皮', 'leather'), 0.07),
]


def material_hue_of(text):
    for keys, hue in MATERIAL_HUE:
        for k in keys:
            if k in text:
                return hue
    return None


def category_words(tbl, r):
    """What the thing is, in plain words -- the model has no image to lean on."""
    slot = str(r.get('slot_enum', '')) if tbl == 'equipment' else ''
    kind = str(r.get('kind_enum', '')) if tbl in ('use', 'misc') else ''
    return (slot + ' ' + kind).strip()


def compose(name, tbl, r, group):
    rarity = r['rarity_enum']
    tier_name, tier_i, n_colours, craft = TIERS.get(rarity, TIERS['NewEnumerator0'])
    hue = material_hue_of(name + ' ' + str(r.get('type_text', ''))[:200])
    noun, how = noun_for(name, r.get('slot_enum', ''), group)

    if group == '强化部件':
        # the user's rule: two base looks only, no per-purpose icon
        body = UPGRADE_BASE.get(str(r.get('usage_enum', '通用')), UPGRADE_BASE['通用'])
        extra = 'no emblem, no lettering'
    else:
        # the noun is English on purpose: the probe showed a Chinese name yields an
        # ambiguous slab while "a sword" yields a blade
        body = noun if noun in NO_ARTICLE else 'a ' + noun
        extra = 'single object'

    prompt = ('pixel art, 16x16, Minecraft item sprite, %s, %s, %s, '
              'flat colours, hard edges, centred, plain background'
              % (body, craft, extra))
    return prompt, dict(tier=tier_name, tier_i=tier_i, colours=n_colours,
                        rarity=rarity, group=group, hue=hue, noun=noun, noun_from=how)


def palette_for(tier_i, n_colours, seed_text, material_hue=None):
    """A tier palette: dull and narrow low, brighter and wider high.

    The first version derived one hue per item from a hash, with nothing but
    lightness varying. Every sprite came out as a single-colour blob -- which is
    what the smoke test showed. A palette has to span more than one hue for the
    model to draw *material*; a grey steel item and an olive potion need different
    hues, not different lightness of the same hue.
    """
    rng = np.random.default_rng(abs(hash(seed_text)) % (2 ** 32))

    if material_hue is not None:
        # spread the palette around the material's own hue: ±40 degrees, plus a
        # neutral ramp, so shading is possible without leaving the material
        hues = [material_hue + (t - 0.5) * 0.22 for t in np.linspace(0, 1, n_colours)]
    else:
        base_h = float(rng.uniform(0, 1))
        hues = [base_h + (t - 0.5) * 0.5 for t in np.linspace(0, 1, n_colours)]

    base_l = 38 + tier_i * 8
    cols = []
    for i, h in enumerate(hues):
        t = i / max(1, n_colours - 1)
        l = base_l + t * (45 + tier_i * 8)
        # Saturation is kept modest on purpose. A palette spanning a wide hue range
        # at full saturation produced flat duotone patchwork in the first attempt --
        # nothing like a vanilla icon, which is mostly a narrow material ramp with
        # a couple of accents. 0.18..0.42 keeps the material readable.
        s = 0.18 + 0.24 * (tier_i / 5.0)
        h = h % 1.0
        i6 = int(h * 6) % 6
        f = h * 6 - int(h * 6)
        v = l / 100.0
        p = v * (1 - s)
        q = v * (1 - f * s)
        tt = v * (1 - (1 - f) * s)
        rgb = [(v, tt, p), (q, v, p), (p, v, tt), (p, q, v), (tt, p, v), (v, p, q)][i6]
        cols.append([int(max(0, min(255, c * 255))) for c in rgb])
    return np.array(cols, np.uint8)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--ids', required=True)
    ap.add_argument('--out', default=DEFAULT_OUT)
    ap.add_argument('--n', type=int, default=2)
    ap.add_argument('--steps', type=int, default=16)
    ap.add_argument('--cfg', type=float, default=4.0)
    ap.add_argument('--seed', type=int, default=20261207)
    args = ap.parse_args()

    by_gid = load_tables()
    picks = {p['id']: p for p in json.load(open(os.path.join(R36, 'ids36.json'),
                                                encoding='utf-8'))['picks']}
    wanted = [int(x) for x in args.ids.split(',') if x.strip()]
    os.makedirs(args.out, exist_ok=True)

    engine = pixy.Pixy()
    print('pixy on', getattr(engine, 'device', '?'))

    rows = []
    t0 = time.time()
    for uid in wanted:
        if uid not in by_gid:
            print('[skip] %4d no table row' % uid)
            continue
        tbl, r = by_gid[uid]
        group = picks.get(uid, {}).get('group', '杂物')
        prompt, info = compose(r['name'], tbl, r, group)
        pal = palette_for(info['tier_i'], info['colours'], str(uid), info['hue'])

        # guide=None: this is the whole point, no image input at all
        idx = engine.generate(prompt, pal, n=args.n, seed=args.seed,
                              guide=None, steps=args.steps, cfg=args.cfg)
        outdir = os.path.join(args.out, '%04d' % uid)
        os.makedirs(outdir, exist_ok=True)
        with open(os.path.join(outdir, 'prompt.txt'), 'w', encoding='utf-8') as fh:
            fh.write(prompt + '\n')
        for k, one in enumerate(idx):
            rgba = pixy.to_rgba(one, pal)
            Image.fromarray(rgba).save(os.path.join(outdir, 'candidate_%d.png' % k))
        rows.append(dict(id=uid, name=r['name'], group=group, tier=info['tier'],
                         prompt=prompt, colours=info['colours']))
        print('[ok] %4d %-24s %-6s colours=%2d  %s'
              % (uid, r['name'][:24], info['tier'], info['colours'], prompt[:60]))

    print('\n%d items in %.1fs' % (len(rows), time.time() - t0))
    with open(os.path.join(args.out, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(rows, fh, ensure_ascii=False, indent=1)
    return 0


if __name__ == '__main__':
    sys.exit(main())
