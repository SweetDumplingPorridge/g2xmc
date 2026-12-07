# -*- coding: utf-8 -*-
"""cross_sheet.py -- labelled sheet for the cross-category sample.

Review (issue #9): after the four review items read clearly, sample a few other
categories and check for plate residue. The audit is numeric (`audit_alpha.py`);
this sheet is what a human needs in order to actually look at them.

Per item one row:
  four candidates at 8x on the dark slot, then the first candidate at true size
  on the light slot and on the dark slot.

  python tools/icons/engine16/cross_sheet.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
SRC = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_cross')
OUT = os.path.join(HERE, 'out', 'cross_fix')
PROMPTS = os.path.join(REPO, 'tools', 'icons', 'prompts', 'prompts.jsonl')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 6
ZOOM = 8
IDS = [1, 168, 468, 667, 1230]


def cell(a, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    if a is not None:
        c.alpha_composite(Image.fromarray(a).resize((n, n), Image.NEAREST), (0, 0))
    return c


def main():
    os.makedirs(OUT, exist_ok=True)
    names = {}
    for line in open(PROMPTS, encoding='utf-8'):
        r = json.loads(line)
        names[r['id']] = (r['name'], r['category'], r['sub'])

    col_w = PAD + 16 * ZOOM
    row_h = PAD + 16 * ZOOM + PAD
    W = PAD + 4 * col_w + 2 * (16 + PAD) + PAD
    canvas = Image.new('RGBA', (W, row_h * len(IDS)), (24, 24, 28, 255))

    for i, uid in enumerate(IDS):
        top = i * row_h
        tiles = []
        for k in range(4):
            p = os.path.join(SRC, '%04d' % uid, 'candidate_%d.png' % k)
            tiles.append(np.asarray(Image.open(p).convert('RGBA'), np.uint8)
                         if os.path.exists(p) else None)
        for k, a in enumerate(tiles):
            canvas.alpha_composite(cell(a, DARK, ZOOM), (PAD + k * col_w, top + PAD))
        xb = PAD + 4 * col_w
        canvas.alpha_composite(cell(tiles[0], LIGHT, 1), (xb, top + PAD))
        canvas.alpha_composite(cell(tiles[0], DARK, 1), (xb + 16 + PAD, top + PAD))
        name = names.get(uid, ('?', '?', '?'))
        print('%4d %-14s %s/%s' % (uid, name[0], name[1], name[2]))

    path = os.path.join(OUT, 'cross_sheet.png')
    canvas.save(path)
    print('sheet -> %s  %dx%d' % (path, canvas.width, canvas.height))
    return 0


if __name__ == '__main__':
    sys.exit(main())
