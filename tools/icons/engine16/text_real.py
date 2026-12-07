# -*- coding: utf-8 -*-
"""text_real.py -- pure text guidance, but the palette from the original icon.

The A/B/C comparison (out/abctext/abc_sheet.png) settled what was wrong with the
first text-only round: with an invented palette the sprites came out candy-coloured
and shapeless, and swapping in the original icon's palette closed most of the gap
to the image-guided result. So this keeps `guide=None` -- no shape is handed to the
model -- and only takes the colours from the source art.

Tier still governs how many colours are *used*: the palette is cut to the tier size,
so a 劣质 item gets 5 colours and a 遗物 item keeps up to 16, which is what makes a
low-grade piece read coarse without inventing a palette.

  python tools/icons/engine16/text_real.py --ids ... --out out/textreal
"""
import argparse
import io
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, os.path.join(HERE, '..'))
sys.path.insert(0, HERE)

import build_input                                   # noqa: E402
import pixy                                          # noqa: E402
import text_only                                     # noqa: E402

DEFAULT_OUT = os.path.join(HERE, 'out', 'textreal')
ICONS = os.path.join(REPO, 'export', 'icons')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--ids', required=True)
    ap.add_argument('--out', default=DEFAULT_OUT)
    ap.add_argument('--n', type=int, default=2)
    ap.add_argument('--steps', type=int, default=16)
    ap.add_argument('--cfg', type=float, default=4.0)
    ap.add_argument('--seed', type=int, default=20261207)
    args = ap.parse_args()

    by_gid = text_only.load_tables()
    picks = {p['id']: p for p in json.load(
        open(os.path.join(text_only.R36, 'ids36.json'), encoding='utf-8'))['picks']}
    wanted = [int(x) for x in args.ids.split(',') if x.strip()]
    os.makedirs(args.out, exist_ok=True)

    engine = pixy.Pixy()
    print('pixy on', getattr(engine, 'device', '?'))

    rows = []
    for uid in wanted:
        if uid not in by_gid:
            print('[skip] %4d no table row' % uid)
            continue
        tbl, r = by_gid[uid]
        group = picks.get(uid, {}).get('group', '杂物')
        prompt, info = text_only.compose(r['name'], tbl, r, group)

        icon_rel = picks.get(uid, {}).get('icon')
        src = os.path.join(ICONS, *icon_rel.split('/')) if icon_rel else None
        if not src or not os.path.exists(src):
            print('[skip] %4d no source icon' % uid)
            continue

        # palette from the source art, cut to the tier's colour budget
        full, _guide, _meta = build_input.build(src)
        pal = full[:max(2, min(info['colours'], len(full)))]

        # guide=None: the model gets no shape, only the words and these colours
        idx = engine.generate(prompt, pal, n=args.n, seed=args.seed, guide=None,
                              steps=args.steps, cfg=args.cfg)
        outdir = os.path.join(args.out, '%04d' % uid)
        os.makedirs(outdir, exist_ok=True)
        with open(os.path.join(outdir, 'prompt.txt'), 'w', encoding='utf-8') as fh:
            fh.write(prompt + '\n')
        for k, one in enumerate(idx):
            Image.fromarray(pixy.to_rgba(one, pal)).save(
                os.path.join(outdir, 'candidate_%d.png' % k))
        rows.append(dict(id=uid, name=r['name'], group=group, tier=info['tier'],
                         noun=info['noun'], colours=int(len(pal)), prompt=prompt))
        print('[ok] %4d %-22s %-6s pal=%2d %s'
              % (uid, r['name'][:22], info['tier'], len(pal), info['noun']))

    with open(os.path.join(args.out, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(rows, fh, ensure_ascii=False, indent=1)
    print('\n%d items -> %s' % (len(rows), args.out))
    return 0


if __name__ == '__main__':
    sys.exit(main())
