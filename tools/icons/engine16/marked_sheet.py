# -*- coding: utf-8 -*-
"""marked_sheet.py -- the unlabeled light/dark acceptance sheet for 1508-1511.

Review (issue #9, this round): "先拿 1508-1511 做一组无标签明暗底验收，不用重跑生成."

So: four marked scrolls, shuffled, no labels, on the light slot and the dark slot at
1x, plus a 4x zoom row for inspection. The key is written to a separate file.

  python tools/icons/engine16/marked_sheet.py
"""
import json
import os
import random
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
MARKED = os.path.join(HERE, 'out', 'r36', 'marked')
OUT = MARKED
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 5
IDS = [1508, 1509, 1510, 1511]
SEED = 20261207


def cell(a, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    c.alpha_composite(Image.fromarray(a).resize((n, n), Image.NEAREST), (0, 0))
    return c


def band(tiles, bg, scale):
    n = 16 * scale
    w = PAD + len(tiles) * (n + PAD)
    c = Image.new('RGBA', (w, n + 2 * PAD), bg)
    for i, a in enumerate(tiles):
        c.alpha_composite(cell(a, bg, scale), (PAD + i * (n + PAD), PAD))
    return c


def main():
    order = list(IDS)
    random.Random(SEED).shuffle(order)          # fixed shuffle, not each run
    tiles = [np.asarray(Image.open(os.path.join(MARKED, '%d.png' % u)).convert('RGBA'),
                        np.uint8) for u in order]

    rows = [band(tiles, LIGHT, 1), band(tiles, DARK, 1),
            band(tiles, LIGHT, 4), band(tiles, DARK, 4)]
    w = max(r.width for r in rows)
    h = sum(r.height for r in rows) + PAD * 3
    canvas = Image.new('RGBA', (w, h), (24, 24, 28, 255))
    y = 0
    for r in rows:
        canvas.alpha_composite(r, (0, y))
        y += r.height + PAD

    path = os.path.join(OUT, 'marked_blind.png')
    canvas.save(path)
    with open(os.path.join(OUT, 'marked_blind_key.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(order=order,
                       rows=['1x light', '1x dark', '4x light', '4x dark'],
                       note='positions left to right; sheet carries no labels'),
                  fh, ensure_ascii=False, indent=1)
    print('sheet -> %s %dx%d' % (path, canvas.width, canvas.height))
    print('order -> %s' % order)
    return 0


if __name__ == '__main__':
    sys.exit(main())
