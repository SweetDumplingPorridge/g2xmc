# -*- coding: utf-8 -*-
"""trial16.py -- the four-item trial on minecraft-item-16px, for side-by-side review.

The issue asks for: clean 16x16 transparent sketches + a short English prompt, a
few candidates per item, recorded seed / strength / hot-run time, 1x on light and
dark inventory backgrounds plus nearest-neighbour enlargement, and the same
treatment applied to a few items from other categories so the result is not only
proven on bottles and metal parts.

Run with the isolated venv, never system Python:
  D:\\G2AI\\venv-mc16\\Scripts\\python.exe tools\\icons\\engine16\\trial16.py
"""
import argparse
import json
import os
import sys
import time

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, '..'))

import sketches                                   # noqa: E402
from engine16 import Engine16, plate_suspicious   # noqa: E402

OUT = os.path.join(HERE, 'out')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
BIG = 8

# four review items, plus a few from other categories (issue: "排除只对药瓶
# 和金属件有效") -- drawn with the same sketch pipeline
CROSS_CATEGORY = {
    771: ('a steel knight helmet with a visor slit', 'helmet'),
    636: ('a plain wooden ring', 'ring'),
    587: ('a pair of sheer dark tights', 'tights'),
}


def cell(img, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    c.alpha_composite(Image.fromarray(np.asarray(img, np.uint8)).resize(
        (n, n), Image.NEAREST), (0, 0))
    return c


def stats(rgba):
    a = np.asarray(rgba)
    alpha = a[..., 3]
    n = alpha.shape[0]
    border = np.concatenate([alpha[0, :], alpha[n - 1, :], alpha[:, 0], alpha[:, n - 1]])
    op = a[alpha > 0][:, :3]
    lum = op @ np.array([0.299, 0.587, 0.114]) if len(op) else np.array([0.0])
    return dict(opaque=int((alpha > 0).sum()),
                share=round(float((alpha > 0).mean()), 3),
                border=int((border > 0).sum()),
                colours=int(len(np.unique(op, axis=0))) if len(op) else 0,
                lum_mean=round(float(lum.mean()), 1),
                suspicious=plate_suspicious(a))


def sheet(rows, outdir, name):
    """rows: list of (uid, prompt, sketch, [tiles]). One column block per item.

    Each block is its own strip, so blocks never overlap and a block that is wide
    cannot push its neighbours off the canvas. Row 1: sketch and every candidate
    at 1x on a light slot then a dark slot. Row 2: the same at 8x on dark.
    """
    P = 10
    GAP = 14

    def strip_width(tiles, scale):
        return 16 * scale + P + sum(16 * scale + P for _ in tiles)

    widths = [max(strip_width(tiles, 1), strip_width(tiles, BIG))
              for _, _, _, tiles in rows]
    W = P + sum(w + GAP for w in widths) + GAP
    H = P + 16 + P + 16 + P + 16 * BIG + P
    canvas = Image.new('RGBA', (max(W, 1), H), (24, 24, 28, 255))

    x = P
    for (uid, prompt, sketch, tiles), w in zip(rows, widths):
        # row 1: sketch + candidates at 1x on a light slot
        cx = x
        canvas.alpha_composite(cell(sketch, LIGHT, 1), (cx, P))
        cx += 16 + P
        for t in tiles:
            canvas.alpha_composite(cell(t, LIGHT, 1), (cx, P))
            cx += 16 + P
        # row 2: the same on a dark slot
        cx = x
        canvas.alpha_composite(cell(sketch, DARK, 1), (cx, P + 16 + P))
        cx += 16 + P
        for t in tiles:
            canvas.alpha_composite(cell(t, DARK, 1), (cx, P + 16 + P))
            cx += 16 + P
        # row 3: nearest-neighbour enlargement
        cx = x
        y3 = P + 16 + P + 16 + P
        canvas.alpha_composite(cell(sketch, DARK, BIG), (cx, y3))
        cx += 16 * BIG + P
        for t in tiles:
            canvas.alpha_composite(cell(t, DARK, BIG), (cx, y3))
            cx += 16 * BIG + P
        x += w + GAP

    # keep height tight: trim trailing rows that were not used
    path = os.path.join(outdir, name)
    canvas.save(path)
    print('sheet ->', path, canvas.size)
    return path


def run(engine, items, seeds, strengths, steps, guidance, outdir):
    os.makedirs(outdir, exist_ok=True)
    report, rows = {}, []
    total = 0.0
    for uid in items:
        prompt, sketch = sketches.get(uid)
        Image.fromarray(sketch).save(os.path.join(outdir, '%d_sketch.png' % uid))
        tiles, meta = [], []
        for seed in seeds:
            for st in strengths:
                t0 = time.perf_counter()
                tile = engine.img2img(prompt, sketch, seed=seed, strength=st,
                                      steps=steps, guidance=guidance)
                dt = time.perf_counter() - t0
                total += dt
                name = '%d_s%d_st%s' % (uid, seed, str(st).replace('.', ''))
                Image.fromarray(tile).save(os.path.join(outdir, name + '.png'))
                s = stats(tile)
                s.update(seed=seed, strength=st, seconds=round(dt, 2))
                meta.append(s)
                tiles.append(tile)
                print('  %4d seed %-3d st %-4s  %5.2fs  share %.2f border %2d %s'
                      % (uid, seed, st, dt, s['share'], s['border'],
                         'SUSPICIOUS' if s['suspicious'] else ''), flush=True)
        report[uid] = dict(prompt=prompt, candidates=meta)
        rows.append((uid, prompt, sketch, tiles))

    report['_timing'] = dict(total_seconds=round(total, 2),
                             per_tile=round(total / max(1, sum(
                                 len(r[3]) for r in rows)), 2))
    sheet(rows, outdir, 'sheet.png')
    return report


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--items', default='1440,1441,1247,1248')
    ap.add_argument('--seeds', default='7,21')
    ap.add_argument('--strengths', default='0.5,0.7')
    ap.add_argument('--steps', type=int, default=40)
    ap.add_argument('--guidance', type=float, default=9.0)
    ap.add_argument('--out', default=OUT)
    ap.add_argument('--cross', action='store_true',
                    help='also run the cross-category set')
    args = ap.parse_args()

    items = [int(x) for x in args.items.split(',') if x.strip()]
    seeds = [int(x) for x in args.seeds.split(',') if x.strip()]
    strengths = [float(x) for x in args.strengths.split(',') if x.strip()]

    engine = Engine16()
    try:
        report = run(engine, items, seeds, strengths, args.steps, args.guidance,
                     args.out)
    finally:
        engine.close()

    with open(os.path.join(args.out, 'report.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('wrote', os.path.join(args.out, 'report.json'))


if __name__ == '__main__':
    main()
