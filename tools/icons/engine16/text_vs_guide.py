# -*- coding: utf-8 -*-
"""Is the candy palette hurting, or is text-only itself the limit?

Test design -- one variable at a time, same prompts, same seed:

  A  text-only + invented palette   (what the last round shipped)
  B  text-only + palette from the ORIGINAL icon
  C  image-guided + palette from the original icon  (the previous round)

If B looks much closer to C than A does, the palette was the problem and text-only
is viable for shape. If B still looks nothing like C, text-only is the limit.

  python tools/icons/engine16/text_vs_guide.py --ids 29,771,667,58
"""
import argparse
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

DEFAULT_OUT = os.path.join(HERE, 'out', 'abctext')
ICONS = os.path.join(REPO, 'export', 'icons')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--ids', required=True)
    ap.add_argument('--out', default=DEFAULT_OUT)
    ap.add_argument('--seed', type=int, default=20261207)
    ap.add_argument('--steps', type=int, default=16)
    ap.add_argument('--cfg', type=float, default=4.0)
    args = ap.parse_args()

    by_gid = text_only.load_tables()
    picks = {p['id']: p for p in json.load(
        open(os.path.join(text_only.R36, 'ids36.json'), encoding='utf-8'))['picks']}
    prompts = {r['id']: r for r in (json.loads(l) for l in open(
        os.path.join(HERE, '..', 'prompts', 'prompts.jsonl'), encoding='utf-8'))}

    os.makedirs(args.out, exist_ok=True)
    engine = pixy.Pixy()
    print('pixy on', getattr(engine, 'device', '?'))

    report = []
    for uid in [int(x) for x in args.ids.split(',') if x.strip()]:
        tbl, r = by_gid[uid]
        group = picks.get(uid, {}).get('group', '杂物')
        prompt, info = text_only.compose(r['name'], tbl, r, group)

        # palettes
        pal_invented = text_only.palette_for(info['tier_i'], info['colours'],
                                             str(uid), info['hue'])
        icon_rel = picks.get(uid, {}).get('icon') or prompts.get(uid, {}).get('icon')
        src = os.path.join(ICONS, *icon_rel.split('/')) if icon_rel else None
        pal_real, guide, meta = (None, None, None)
        if src and os.path.exists(src):
            pal_real, guide, meta = build_input.build(src)
        else:
            print('[warn] %4d no source icon, B/C skipped' % uid)

        outdir = os.path.join(args.out, '%04d' % uid)
        os.makedirs(outdir, exist_ok=True)
        with open(os.path.join(outdir, 'prompt.txt'), 'w', encoding='utf-8') as fh:
            fh.write(prompt + '\n')

        variants = [('A_text_invented', pal_invented, None),
                    ('B_text_real', pal_real, None),
                    ('C_guide_real', pal_real, guide)]
        rec = dict(id=uid, name=r['name'], tier=info['tier'], prompt=prompt,
                   noun=info['noun'], variants={})
        for tag, pal, g in variants:
            if pal is None:
                continue
            idx = engine.generate(prompt, pal, n=1, seed=args.seed, guide=g,
                                  steps=args.steps, cfg=args.cfg)[0]
            rgba = pixy.to_rgba(idx, pal)
            Image.fromarray(rgba).save(os.path.join(outdir, tag + '.png'))
            rec['variants'][tag] = dict(opaque=int((rgba[..., 3] > 0).sum()),
                                        palette=int(len(pal)),
                                        guided=g is not None)
            print('  %4d %-18s pal=%2d opaque=%3d' % (
                uid, tag, len(pal), rec['variants'][tag]['opaque']), flush=True)
        report.append(rec)

    with open(os.path.join(args.out, 'report.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('\n-> %s' % args.out)
    return 0


if __name__ == '__main__':
    sys.exit(main())
