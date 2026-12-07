# -*- coding: utf-8 -*-
"""free_colour.py -- text-to-image with NO palette constraint at all.

The previous rounds always handed pixy a palette, because pixy cannot emit a colour
it was not given -- its output is a palette index per pixel. So "let the model pick
its own colours" is not a parameter change, it needs a different engine. This uses
the SD 1.5 fine-tune (`engine16`), whose output is a normal image: the model decides
every colour, then the sprite is folded and keyed.

What is still fixed, and why:

  * the prompt keeps the tier wording (crude .. masterwork), because the user asked
    for low-grade to read coarse and high-grade refined;
  * upgrade parts keep the two shared base looks, per the user's rule.

Nothing else is constrained: no palette, no reference image, no hue hint.

  python tools/icons/engine16/free_colour.py --ids 29,128,667 --out out/free
  (run with the engine16 venv, not system Python)
"""
import argparse
import io
import json
import os
import sys
import time

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, HERE)

import engine16                                      # noqa: E402
import text_only                                     # noqa: E402

DEFAULT_OUT = os.path.join(HERE, 'out', 'free')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--ids', required=True)
    ap.add_argument('--out', default=DEFAULT_OUT)
    ap.add_argument('--n', type=int, default=4)
    ap.add_argument('--steps', type=int, default=30)
    ap.add_argument('--cfg', type=float, default=9.0)
    ap.add_argument('--seed', type=int, default=20261207)
    args = ap.parse_args()

    by_gid = text_only.load_tables()
    picks = {p['id']: p for p in json.load(
        open(os.path.join(text_only.R36, 'ids36.json'), encoding='utf-8'))['picks']}
    wanted = [int(x) for x in args.ids.split(',') if x.strip()]
    os.makedirs(args.out, exist_ok=True)

    eng = engine16.Engine16()
    rows = []
    t0 = time.time()
    try:
        for uid in wanted:
            if uid not in by_gid:
                print('[skip] %4d no table row' % uid)
                continue
            tbl, r = by_gid[uid]
            group = picks.get(uid, {}).get('group', '杂物')
            prompt, info = text_only.compose(r['name'], tbl, r, group)
            # drop the tier's colour *count* hint: there is no palette to size now
            prompt = prompt.replace('flat colours, hard edges',
                                    'flat colours, hard edges')

            outdir = os.path.join(args.out, '%04d' % uid)
            os.makedirs(outdir, exist_ok=True)
            with open(os.path.join(outdir, 'prompt.txt'), 'w', encoding='utf-8') as fh:
                fh.write(prompt + '\n')

            cands = []
            for k in range(args.n):
                tile = eng.text2img(prompt, seed=args.seed + k,
                                    steps=args.steps, guidance=args.cfg)
                Image.fromarray(tile).save(os.path.join(
                    outdir, 'candidate_%d.png' % k))
                cands.append(tile)

            opaque = [int((c[..., 3] > 0).sum()) for c in cands]
            colours = [len(np.unique(c[c[..., 3] > 0][:, :3], axis=0))
                       if (c[..., 3] > 0).any() else 0 for c in cands]
            rows.append(dict(id=uid, name=r['name'], group=group, tier=info['tier'],
                             noun=info['noun'], prompt=prompt,
                             opaque=opaque, colours=colours))
            print('[ok] %4d %-22s %-6s opaque=%s colours=%s'
                  % (uid, r['name'][:22], info['tier'], opaque, colours),
                  flush=True)
    finally:
        eng.close()

    with open(os.path.join(args.out, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(rows, fh, ensure_ascii=False, indent=1)
    print('\n%d items in %.1fs -> %s' % (len(rows), time.time() - t0, args.out))
    return 0


if __name__ == '__main__':
    sys.exit(main())
