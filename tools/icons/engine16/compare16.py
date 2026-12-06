# -*- coding: utf-8 -*-
"""compare16.py -- pixy vs minecraft-item-16px on the same four items.

Layout per item (one band, no overlap):

  row 1 (1x, light slot):  [sketch] [pixy] [engine16 x N]
  row 2 (1x, dark slot) :  [sketch] [pixy] [engine16 x N]
  row 3 (8x, dark slot) :  [sketch] [pixy] [engine16 x N]

The 8x row gets its own vertical band because an enlarged 16x16 tile is 128 px
wide -- stacking it in the same column as the 1x cells is what made earlier
attempts overlap.

Run with the isolated venv:
  D:\\G2AI\\venv-mc16\\Scripts\\python.exe tools\\icons\\engine16\\compare16.py
"""
import argparse
import json
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
PIXY = os.path.join(REPO, 'tools', 'icons', 'out', 'review')
OUT = os.path.join(HERE, 'out', 'compare')

LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
BIG = 8
P = 8
ITEMS = [1440, 1441, 1247, 1248]
CROSS = [771, 636, 587]


def cell(src, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    im = (src if isinstance(src, Image.Image) else Image.open(src)).convert('RGBA')
    c.alpha_composite(im.resize((n, n), Image.NEAREST), (0, 0))
    return c


def engine_tiles(uid, root=None):
    root = root or os.path.join(HERE, 'out', 'r2')
    if not os.path.isdir(root):
        return []
    return [os.path.join(root, f) for f in sorted(os.listdir(root))
            if f.startswith('%d_s' % uid) and f.endswith('.png')][:2]


def pixy_tile(uid):
    p = os.path.join(PIXY, '%d_B.png' % uid)
    return p if os.path.exists(p) else None


def sketch_file(uid):
    for d in ('r2', 'cross'):
        p = os.path.join(HERE, 'out', d, '%d_sketch.png' % uid)
        if os.path.exists(p):
            return p
    return None


def render(items, out_name, root=None):
    rows = [(u, pixy_tile(u), engine_tiles(u, root)) for u in items]
    cols = max(1 + (1 if p else 0) + max(1, len(e)) for _, p, e in rows)

    one_w = 16 + P
    big_w = 16 * BIG + P
    band_w = max(P + cols * one_w + P, P + cols * big_w + P)
    band_h = P + 16 + P + 16 + P + P + 16 * BIG + P
    canvas = Image.new('RGBA', (band_w, band_h * len(rows)), (24, 24, 28, 255))

    missing = []
    for r, (uid, pix, eng) in enumerate(rows):
        top = r * band_h
        y_one_l = top + P
        y_one_d = y_one_l + 16 + P
        y_big = y_one_d + 16 + P + P

        sources = []
        sk = sketch_file(uid)
        if sk:
            sources.append(('sketch', sk))
        if pix:
            sources.append(('pixy', pix))
        else:
            missing.append('pixy %d' % uid)
        if eng:
            for e in eng:
                sources.append(('engine16', e))
        else:
            missing.append('engine16 %d' % uid)

        for i, (_, src) in enumerate(sources):
            x1 = P + i * one_w
            canvas.alpha_composite(cell(src, LIGHT, 1), (x1, y_one_l))
            canvas.alpha_composite(cell(src, DARK, 1), (x1, y_one_d))
            xb = P + i * big_w
            canvas.alpha_composite(cell(src, DARK, BIG), (xb, y_big))

    path = os.path.join(OUT, out_name)
    canvas.save(path)
    print('wrote', path, canvas.size)
    if missing:
        print('MISSING:', ', '.join(missing))
    return path, missing


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--cross', action='store_true')
    ap.add_argument('--root', default=None)
    args = ap.parse_args()
    os.makedirs(OUT, exist_ok=True)

    _, missing = render(ITEMS, 'compare.png', args.root)
    rep = dict(items=ITEMS, missing=missing)
    if args.cross:
        _, m2 = render(CROSS, 'compare_cross.png',
                       args.root or os.path.join(HERE, 'out', 'cross'))
        rep['cross'] = dict(items=CROSS, missing=m2)

    src = os.path.join(HERE, 'out', 'r2', 'report.json')
    if os.path.exists(src):
        with open(src, encoding='utf-8') as fh:
            rep['engine16'] = json.load(fh)
    with open(os.path.join(OUT, 'compare.json'), 'w', encoding='utf-8') as fh:
        json.dump(rep, fh, ensure_ascii=False, indent=1)


if __name__ == '__main__':
    main()
