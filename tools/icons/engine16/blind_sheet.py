# -*- coding: utf-8 -*-
"""blind_sheet.py -- the 1247/1248 blind discrimination sheet the review asked for.

Review (issue #9, this round): "把两只瓶放进同一组、不标 ID，用实际 16x16 在明暗底
各做一遍盲分。现有小图还不是这项验收。"

So this produces a sheet where the two bottles are mixed, nothing is labelled, and
the tiles are the real 16x16 sprites (not resized previews):

  row 1  1x on the light slot   -- true in-game pixel size
  row 2  1x on the dark slot
  row 3  2x on the light slot   -- what the player sees at GUI scale 2
  row 4  2x on the dark slot

The order is a fixed permutation that mixes the two items and the two seeds, and
the key is written to a **separate file** so the sheet itself stays blind.

  python tools/icons/engine16/blind_sheet.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
FINAL = os.path.join(HERE, 'out', 'final')
OUT = os.path.join(HERE, 'out', 'blind')

LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 4

# item, seed -- deliberately interleaved so neighbours differ in both dimensions
ORDER = [(1248, 7), (1247, 21), (1247, 7), (1248, 21)]


def tile(path):
    a = np.asarray(Image.open(path).convert('RGBA'), np.uint8)
    if a.shape[:2] != (16, 16):
        raise SystemExit('%s is %s, expected 16x16' % (path, a.shape[:2]))
    return a


def row(tiles, bg, scale):
    n = 16 * scale
    w = PAD + len(tiles) * (n + PAD)
    canvas = Image.new('RGBA', (w, n + 2 * PAD), bg)
    for i, a in enumerate(tiles):
        im = Image.fromarray(a).resize((n, n), Image.NEAREST)
        canvas.alpha_composite(im, (PAD + i * (n + PAD), PAD))
    return canvas


def main():
    os.makedirs(OUT, exist_ok=True)
    tiles = []
    key = []
    for uid, seed in ORDER:
        path = os.path.join(FINAL, '%d_s%d_clean.png' % (uid, seed))
        if not os.path.exists(path):
            raise SystemExit('missing %s' % path)
        tiles.append(tile(path))
        key.append(dict(position=len(key) + 1, id=uid, seed=seed,
                        source=os.path.basename(path)))
    if len({k['id'] for k in key}) < 2:
        raise SystemExit('blind set must contain both bottles')

    bands = [row(tiles, LIGHT, 1), row(tiles, DARK, 1),
             row(tiles, LIGHT, 2), row(tiles, DARK, 2)]
    w = max(b.width for b in bands)
    h = sum(b.height for b in bands) + PAD * 3
    canvas = Image.new('RGBA', (w, h), (24, 24, 28, 255))
    y = 0
    for b in bands:
        canvas.alpha_composite(b, (0, y))
        y += b.height + PAD

    path = os.path.join(OUT, 'blind_bottles.png')
    canvas.save(path)
    Image.fromarray(np.asarray(canvas)).resize(
        (canvas.width * 4, canvas.height * 4), Image.NEAREST).save(
            os.path.join(OUT, 'blind_bottles_4x.png'))

    with open(os.path.join(OUT, 'blind_bottles_key.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(order=key,
                       rows=['1x light slot', '1x dark slot',
                             '2x light slot (GUI scale 2)', '2x dark slot'],
                       note='positions are left to right; key kept out of the sheet'),
                  fh, ensure_ascii=False, indent=1)
    print('sheet  -> %s  %dx%d' % (path, canvas.width, canvas.height))
    print('key    -> %s' % os.path.join(OUT, 'blind_bottles_key.json'))
    print('order  -> %s' % ' '.join('%d:%d' % (k['id'], k['seed']) for k in key))
    return 0


if __name__ == '__main__':
    sys.exit(main())
