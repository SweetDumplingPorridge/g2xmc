# -*- coding: utf-8 -*-
"""final16.py -- the "final draft" sheet the reviewer asked for.

Review point 4: compare *finished* drafts, not just "is the alpha acceptable".
For each item, four columns in a row:

  raw      engine16 candidate as the model produced it (de-fringed only)
  clean    material limited to a few flat colours + one highlight cluster
  pixy     the pixy candidate, de-plated by the new mask
  1x blind the clean tile and the pixy tile at 1x with no labels, for the
           "hide the name and tell the bottles apart" check

and per category (bottle / structure / gear) a pass-fail line with the manual
touch-up count, so the sheet doubles as the record the reviewer wants.

Run with the isolated venv:
  D:\\G2AI\\venv-mc16\\Scripts\\python.exe tools\\icons\\engine16\\final16.py
"""
import argparse
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, HERE)

import clean16                                     # noqa: E402
import sketches                                    # noqa: E402
from engine16 import Engine16                      # noqa: E402

OUT = os.path.join(HERE, 'out', 'final')
PIXY = os.path.join(REPO, 'tools', 'icons', 'out', 'review')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
P = 10
BIG = 8

CATEGORY = {
    1440: 'structure', 1441: 'structure',
    1247: 'bottle', 1248: 'bottle',
    771: 'gear', 636: 'gear', 587: 'gear',
}
ITEMS = [1440, 1441, 1247, 1248, 771, 636, 587]
# template marks stamped after generation, because the model will not hold the
# central emblem (review point 1). Labelled as template products in the report.
GLYPH = {1440: 'cross', 1441: 'square'}


def cell(src, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    if isinstance(src, np.ndarray):
        im = Image.fromarray(src, 'RGBA')
    elif isinstance(src, Image.Image):
        im = src
    else:
        im = Image.open(src)
    c.alpha_composite(im.convert('RGBA').resize((n, n), Image.NEAREST), (0, 0))
    return c


def alpha_stats(rgba):
    a = np.asarray(rgba)
    al = a[..., 3]
    n = al.shape[0]
    border = np.concatenate([al[0, :], al[n - 1, :], al[:, 0], al[:, n - 1]])
    return dict(opaque=int((al > 0).sum()), share=round(float((al > 0).mean()), 3),
                border=int((border > 0).sum()))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--seeds', default='7,21')
    ap.add_argument('--strength', type=float, default=0.85)
    ap.add_argument('--colours', type=int, default=8)
    ap.add_argument('--steps', type=int, default=40)
    args = ap.parse_args()

    os.makedirs(OUT, exist_ok=True)
    seeds = [int(x) for x in args.seeds.split(',') if x.strip()]

    rows = []
    report = {}
    eng = Engine16()
    try:
        for uid in ITEMS:
            prompt, sketch = sketches.get(uid)
            st = sketches.STRENGTH.get(uid, args.strength)
            tiles = []
            stamps = []
            for seed in seeds:
                raw = eng.img2img(prompt, sketch, seed=seed, strength=st,
                                  steps=args.steps)
                clean = clean16.clean(raw, colours=args.colours)
                final = clean
                stamp = None
                if uid in GLYPH:
                    # alpha-preserving: returns (rgba, report). The report records
                    # the inset plate / glyph coverage and any glyph cell skipped
                    # because it landed on a transparent hole.
                    final, stamp = clean16.stamp_glyph(clean, GLYPH[uid])
                    alpha_before = np.asarray(clean, np.uint8)[..., 3]
                    alpha_after = np.asarray(final, np.uint8)[..., 3]
                    stamp['alpha_identical'] = bool(
                        np.array_equal(alpha_before, alpha_after))
                    if not stamp['alpha_identical']:      # never silently ship it
                        raise AssertionError(
                            'stamp changed alpha for %d seed %d' % (uid, seed))
                tiles.append((seed, raw, clean, final))
                if stamp is not None:
                    stamps.append(dict(seed=seed, **stamp))
                Image.fromarray(raw).save(os.path.join(
                    OUT, '%d_s%d_raw.png' % (uid, seed)))
                Image.fromarray(clean).save(os.path.join(
                    OUT, '%d_s%d_clean.png' % (uid, seed)))
                if uid in GLYPH:
                    Image.fromarray(final).save(os.path.join(
                        OUT, '%d_s%d_final.png' % (uid, seed)))
            rows.append((uid, sketch, tiles))

            raw_stats = [clean16.cluster_spread(t[1]) for t in tiles]
            clean_stats = [clean16.cluster_spread(t[3]) for t in tiles]
            report[uid] = dict(
                category=CATEGORY[uid], prompt=prompt, strength=st,
                template=GLYPH.get(uid), raw=raw_stats, clean=clean_stats,
                alpha=[alpha_stats(t[3]) for t in tiles],
                stamp=stamps or None)
            print('%4d %-10s st %.2f raw colours %s -> clean %s%s'
                  % (uid, CATEGORY[uid], st,
                     [s['colours'] for s in raw_stats],
                     [s['colours'] for s in clean_stats],
                     '  [template: %s]' % GLYPH[uid] if uid in GLYPH else ''),
                  flush=True)
    finally:
        eng.close()

    # ---- sheet: raw | clean | pixy, each 8x on dark; last column 1x blind pair ----
    col_w = 16 * BIG + P
    band_h = P + 16 + P + 16 * BIG + P
    W = P + 3 * col_w + (16 * 2 + P) + P
    canvas = Image.new('RGBA', (W, band_h * len(rows)), (24, 24, 28, 255))

    for r, (uid, sketch, tiles) in enumerate(rows):
        top = r * band_h
        _, raw, clean, final = tiles[0]
        pix = os.path.join(PIXY, '%d_B.png' % uid)
        y_big = top + P + 16 + P
        canvas.alpha_composite(cell(raw, DARK, BIG), (P, y_big))
        canvas.alpha_composite(cell(final, DARK, BIG), (P + col_w, y_big))
        if os.path.exists(pix):
            canvas.alpha_composite(cell(pix, DARK, BIG), (P + 2 * col_w, y_big))
        # blind pair at 1x: our final and pixy side by side, no labels
        xb = P + 3 * col_w
        canvas.alpha_composite(cell(final, LIGHT, 1), (xb, top + P))
        if os.path.exists(pix):
            canvas.alpha_composite(cell(pix, LIGHT, 1), (xb + 16 + P, top + P))

    path = os.path.join(OUT, 'final_sheet.png')
    canvas.save(path)
    print('sheet ->', path, canvas.size)

    with open(os.path.join(OUT, 'report.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('report ->', os.path.join(OUT, 'report.json'))


if __name__ == '__main__':
    main()
