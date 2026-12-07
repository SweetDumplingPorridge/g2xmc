# -*- coding: utf-8 -*-
"""fix_sheet.py -- acceptance sheet for the two cross-category rejects.

For 636 (wood ring) and 587 (tights) the sheet puts the rejected cross-category
sample next to the fixed tile, on both slot colours, at true size and zoomed:

  rejected   the tile the reviewer saw ("多出的斜线" / "太暗")
  fixed      the tile this round produced, with the numeric reason underneath

Every tile is also measured: opaque pixels, colours, border occupancy, holes.
The numbers go to `fix_report.json` so the claim "no plate, hole preserved" is
checkable without trusting the picture.

  python tools/icons/engine16/fix_sheet.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import fix_cross                                    # noqa: E402

CROSS = os.path.join(HERE, 'out', 'cross')
FIXED = os.path.join(HERE, 'out', 'cross_fix')
OUT = os.path.join(HERE, 'out', 'cross_fix')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 6
ZOOM = 8

REJECTED = {636: '636_s7_st08.png', 587: '587_s7_st08.png'}
ITEMS = (636, 587)
LABEL = {636: 'wood ring', 587: 'tights'}


def load(path):
    if not os.path.exists(path):
        return None
    return np.asarray(Image.open(path).convert('RGBA'), np.uint8)


def cell(a, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    if a is not None:
        c.alpha_composite(Image.fromarray(a).resize((n, n), Image.NEAREST), (0, 0))
    return c


def measure(a):
    if a is None:
        return dict(missing=True)
    mask = a[..., 3] > 0
    border = np.concatenate([mask[0], mask[-1], mask[:, 0], mask[:, -1]])
    return dict(opaque=int(mask.sum()), colours=len(set(map(tuple, a[mask][:, :3].tolist()))),
                border=int(border.sum()), full_opaque=bool(mask.all()),
                holes=fix_cross.enclosed(mask), stray=int(sum(fix_cross.components(mask)[1:])))


def main():
    os.makedirs(OUT, exist_ok=True)
    report = {}
    # two columns per item (rejected | fixed) x two backgrounds x two scales
    col_w = 16 * ZOOM + PAD
    band_h = PAD + 16 + PAD + 16 * ZOOM + PAD
    W = PAD + 2 * col_w + 4 * (16 + PAD) + PAD
    canvas = Image.new('RGBA', (W, band_h * len(ITEMS)), (24, 24, 28, 255))

    for i, uid in enumerate(ITEMS):
        top = i * band_h
        old = load(os.path.join(CROSS, REJECTED[uid]))
        new = load(os.path.join(FIXED, '%d_fixed.png' % uid))
        report[str(uid)] = dict(category=LABEL[uid],
                                rejected=measure(old), fixed=measure(new))

        for j, a in enumerate((old, new)):
            x = PAD + j * col_w
            y = top + PAD + 16 + PAD
            canvas.alpha_composite(cell(a, DARK, ZOOM), (x, y))
            # true-size chips: light then dark, right of the zoom
            xb = PAD + 2 * col_w + j * 2 * (16 + PAD)
            canvas.alpha_composite(cell(a, LIGHT, 1), (xb, top + PAD))
            canvas.alpha_composite(cell(a, DARK, 1), (xb + 16 + PAD, top + PAD))

    path = os.path.join(OUT, 'fix_sheet.png')
    canvas.save(path)
    with open(os.path.join(OUT, 'fix_report.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)

    for uid in ITEMS:
        r = report[str(uid)]
        print('%4d %-10s rejected %s' % (uid, LABEL[uid],
                                         {k: v for k, v in r['rejected'].items() if k != 'missing'}))
        print('     %-10s fixed    %s' % ('', r['fixed']))
    print('sheet  -> %s' % path)
    return 0


if __name__ == '__main__':
    sys.exit(main())
