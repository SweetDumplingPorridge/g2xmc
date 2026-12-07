# -*- coding: utf-8 -*-
"""pick_bottle_final.py -- choose the least glaring bottle tile as the final draft.

The review passed the 1247/1248 blind test but added: "可另挑边沿更克制的一张做最终稿，
避免深底上泛成一圈亮白" -- on the dark slot a pale glass rim can bloom into a white
halo. Both seeds are rendered at 1x over the dark slot in the blind sheet, so this
measures the thing that blooms: the share of **outer-contour** pixels that are near
white, plus how far the pale pixels sit from the slot in luminance.

The chosen file is copied to `out/blind/final_<id>.png`; the numbers for both seeds
are printed and stored, so the pick is reviewable rather than a preference.

  python tools/icons/engine16/pick_bottle_final.py
"""
import json
import os
import shutil
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
FINAL = os.path.join(HERE, 'out', 'final')
OUT = os.path.join(HERE, 'out', 'blind')
IDS = (1247, 1248)
SEEDS = (7, 21)
PALE = 200.0        # a glass highlight is near white above this


def lum(c):
    c = np.asarray(c, float)
    return 0.299 * c[..., 0] + 0.587 * c[..., 1] + 0.114 * c[..., 2]


def contour(mask):
    h, w = mask.shape
    pts = []
    for y in range(h):
        for x in range(w):
            if not mask[y, x]:
                continue
            for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                ny, nx = y + dy, x + dx
                if not (0 <= ny < h and 0 <= nx < w) or not mask[ny, nx]:
                    pts.append((y, x))
                    break
    return pts


def measure(a):
    mask = a[..., 3] > 0
    l = lum(a[..., :3].astype(float))
    pts = contour(mask)
    pale_edge = sum(1 for y, x in pts if l[y, x] >= PALE)
    pale_all = int(((l >= PALE) & mask).sum())
    return dict(pale_edge=pale_edge, contour=len(pts),
                pale_edge_share=round(pale_edge / max(1, len(pts)), 3),
                pale_px=pale_all, opaque=int(mask.sum()),
                lum_max=round(float(l[mask].max()), 0) if mask.any() else 0)


def main():
    os.makedirs(OUT, exist_ok=True)
    report = {}
    for uid in IDS:
        rows = []
        for seed in SEEDS:
            p = os.path.join(FINAL, '%d_s%d_clean.png' % (uid, seed))
            if not os.path.exists(p):
                print('missing %s' % p)
                continue
            a = np.asarray(Image.open(p).convert('RGBA'), np.uint8)
            rows.append(dict(seed=seed, path=p, **measure(a)))
        if not rows:
            continue
        best = min(rows, key=lambda r: (r['pale_edge_share'], r['pale_px']))
        dst = os.path.join(OUT, 'final_%d.png' % uid)
        shutil.copyfile(best['path'], dst)
        report[str(uid)] = dict(chosen=best['seed'], file=dst, seeds=rows)
        print('%4d chosen seed %2d  pale_edge=%d/%d (%.0f%%)  pale_px=%d'
              % (uid, best['seed'], best['pale_edge'], best['contour'],
                 best['pale_edge_share'] * 100, best['pale_px']))
        for r in rows:
            print('      seed %2d  pale_edge=%d/%d (%.0f%%)  pale_px=%2d  lum_max=%.0f'
                  % (r['seed'], r['pale_edge'], r['contour'],
                     r['pale_edge_share'] * 100, r['pale_px'], r['lum_max']))
        print('      -> %s' % dst)

    with open(os.path.join(OUT, 'final_pick.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    return 0


if __name__ == '__main__':
    sys.exit(main())
