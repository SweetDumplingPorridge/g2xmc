# -*- coding: utf-8 -*-
"""marked_sheet.py -- blind sheets for 1508-1511, one shuffle per background.

The review's objection to the previous version (issue #9): both backgrounds and the
zoom row reused the *same* column order, so a reader could look at the 4x zoom row
and then infer the 1x sheet without ever judging the 1x tile.

So the four sheets are independent:

  blind_1x_light.png   the four marked scrolls at 1x on the light slot, shuffled
  blind_1x_dark.png    the same at 1x on the dark slot, shuffled with another seed
  zoom_light.png       4x on light, shuffled again (inspection only)
  zoom_dark.png        4x on dark, shuffled again
  answer_key.json      each sheet's order, stored separately

The 1x sheets are the ones the reviewer judges. The zoom sheets exist only to let a
human confirm *after* deciding, and their order deliberately does not match.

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
# one seed per sheet, so two runs give the same sheets but no two sheets agree
SEEDS = {'1x_light': 20261207, '1x_dark': 20261208,
         'zoom_light': 20261209, 'zoom_dark': 20261210}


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


def order_for(name):
    o = list(IDS)
    random.Random(SEEDS[name]).shuffle(o)
    return o


def load(uid):
    return np.asarray(Image.open(os.path.join(MARKED, '%d.png' % uid)).convert('RGBA'),
                      np.uint8)


def main():
    tiles = {u: load(u) for u in IDS}
    key = {}

    for name, bg, scale in (('1x_light', LIGHT, 1), ('1x_dark', DARK, 1),
                            ('zoom_light', LIGHT, 4), ('zoom_dark', DARK, 4)):
        order = order_for(name)
        row = band([tiles[u] for u in order], bg, scale)
        path = os.path.join(OUT, 'blind_%s.png' % name)
        row.save(path)
        key[name] = dict(order=order, background='light' if 'light' in name else 'dark',
                         scale=scale, size=[row.width, row.height])
        print('%-11s -> %s  order=%s' % (name, path, order))

    with open(os.path.join(OUT, 'answer_key.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(note='positions left to right; each sheet shuffled separately, '
                            'zoom order deliberately differs from the 1x order',
                       sheets=key), fh, ensure_ascii=False, indent=1)
    print('key -> %s' % os.path.join(OUT, 'answer_key.json'))
    return 0


if __name__ == '__main__':
    sys.exit(main())
