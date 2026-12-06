# -*- coding: utf-8 -*-
"""review_sheets.py -- the sheets the review rounds asked for, in one command.

  python tools/icons/review_sheets.py controls   # the two single-variable pairs
  python tools/icons/review_sheets.py ab         # four-item acceptance sheet
  python tools/icons/review_sheets.py scan       # plate-leak sweep over the trial set
  python tools/icons/review_sheets.py all

Outputs land in tools/icons/out/review/ and out/controls/.

  text_sheet.png     1440 vs 1441 (identical source PNG, prompt only differs)
  guide_sheet.png    1247 vs 1248 (same prompt, guide only differs)
  acceptance.png     four items: 1x light, 1x dark, 8x; no overlap
  report.json        per-item alpha occupancy, colour count, luminance span

Any sprite that comes out fully opaque, or opaque on every border cell, is
reported as `suspicious` instead of being silently shipped -- that is exactly the
plate-leak the second review caught.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))
sys.path.insert(0, HERE)

import badge
import build_input
import pixy
import style

OUT = os.path.join(HERE, 'out', 'review')
CTL = os.path.join(HERE, 'out', 'controls')
SCAN = os.path.join(HERE, 'out', 'scan')
SEED = 20261206
STEPS = 12
CFG = 3.0
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
SLOT = (139, 139, 139, 255)
BIG = 8

TEXT_PAIR = (1440, 1441)
GUIDE_PAIR = (1247, 1248)
ACCEPT = [1440, 1441, 1247, 1248]
GLYPH = {'1440': 'cross', '1441': 'square'}
# the 12 trial items, for the leak sweep
TRIAL = [1, 2, 15, 168, 468, 587, 636, 667, 771, 862, 1230, 1440]


def gen(engine, row, path, prompt=None):
    palette, guide, meta = build_input.build(path)
    idx = engine.generate(prompt or row['positive'], palette, n=1, seed=SEED,
                          guide=guide, steps=STEPS, cfg=CFG)[0]
    return pixy.to_rgba(idx, palette), meta, palette


def occupancy(rgba):
    a = np.asarray(rgba)
    n = a.shape[0]
    alpha = a[..., 3]
    border = np.concatenate([alpha[0, :], alpha[n - 1, :], alpha[:, 0], alpha[:, n - 1]])
    op = int((alpha > 0).sum())
    op_px = a[alpha > 0][:, :3]
    lum = op_px @ np.array([0.299, 0.587, 0.114]) if len(op_px) else np.array([0.0])
    return dict(opaque=op, share=round(op / (n * n), 3),
                border=int((border > 0).sum()),
                colours=int(len(np.unique(op_px, axis=0))) if len(op_px) else 0,
                lum_mean=round(float(lum.mean()), 1),
                all_opaque=bool((alpha > 0).all()),
                suspicious=bool((alpha > 0).all() or (border > 0).all()))


def cell(img, bg, scale):
    n = 16 * scale
    c = Image.new('RGBA', (n, n), bg)
    c.alpha_composite(Image.fromarray(np.asarray(img, np.uint8)).resize((n, n),
                                                                       Image.NEAREST), (0, 0))
    return c


def idx_diff(a, b):
    return float((np.asarray(a) != np.asarray(b)).mean())


def iou(a, b):
    x, y = np.asarray(a) > 0, np.asarray(b) > 0
    u = (x | y).sum()
    return float((x & y).sum() / u) if u else 1.0


def do_controls(engine, rows):
    os.makedirs(CTL, exist_ok=True)
    report = {}

    for name, (a, b), field in (('text', TEXT_PAIR, 'guide'),
                                ('guide', GUIDE_PAIR, 'prompt')):
        ra, pa = build_input.row_and_path(rows, a, REPO)
        rb, pb = build_input.row_and_path(rows, b, REPO)
        pal_a, guide_a, _ = build_input.build(pa)
        pal_b, guide_b, _ = build_input.build(pb)
        ia = engine.generate(ra['positive'], pal_a, n=1, seed=SEED, guide=guide_a,
                             steps=STEPS, cfg=CFG)[0]
        ib = engine.generate(rb['positive'], pal_b, n=1, seed=SEED, guide=guide_b,
                             steps=STEPS, cfg=CFG)[0]
        d = idx_diff(ia, ib)
        same_guide = bool(np.array_equal(guide_a, guide_b))
        same_prompt = bool(ra['positive'] == rb['positive'])
        print('[%s control] same guide %s | same prompt %s | cell diff %.1f%% | IoU %.2f'
              % (name, same_guide, same_prompt, d * 100, iou(ia, ib)))
        report[name + '_control'] = dict(pair=[a, b], same_guide=same_guide,
                                         same_prompt=same_prompt,
                                         cell_diff=round(d * 100, 1),
                                         iou=round(iou(ia, ib), 2))
        for uid, idx, pal in ((a, ia, pal_a), (b, ib, pal_b)):
            Image.fromarray(pixy.to_rgba(idx, pal)).save(
                os.path.join(CTL, '%s_%d.png' % (name, uid)))

        tiles = []
        for uid in (a, b):
            _, p = build_input.row_and_path(rows, uid, REPO)
            tiles.append(Image.open(p).convert('RGBA').resize((16, 16), Image.LANCZOS))
            tiles.append(Image.open(os.path.join(CTL, '%s_%d.png' % (name, uid))).convert('RGBA'))
        P = 6
        W = (16 * BIG + P) * len(tiles) + P
        canvas = Image.new('RGBA', (W, 16 * BIG + 2 * P), SLOT)
        for i, t in enumerate(tiles):
            canvas.alpha_composite(t.resize((16 * BIG, 16 * BIG), Image.NEAREST),
                                   (P + i * (16 * BIG + P), P))
        canvas.save(os.path.join(CTL, '%s_sheet.png' % name))

    json.dump(report, open(os.path.join(CTL, 'report.json'), 'w', encoding='utf-8'),
              ensure_ascii=False, indent=1)
    return report


def inset_symbol(rgba, glyph):
    """Set the glyph into the middle of the housing, not a floating corner tag.

    The reviewer asked for the mark on a central inset: pick the 6x6 window
    nearest the centre whose colour is most uniform, so the emblem reads as an
    inlaid plate and the outer silhouette stays untouched.
    """
    a = np.asarray(rgba, np.uint8).copy()
    n = a.shape[0]
    best, best_score = None, 1e9
    for y0 in range(n - 6 + 1):
        for x0 in range(n - 6 + 1):
            win = a[y0:y0 + 6, x0:x0 + 6]
            if win[..., 3].min() == 0:
                continue
            variance = float(win[..., :3].reshape(-1, 3).astype(float).var(0).sum())
            dist = abs((y0 + 3) - n / 2) + abs((x0 + 3) - n / 2)
            score = variance * 0.02 + dist
            if score < best_score:
                best_score, best = score, (x0, y0)
    if best is None:
        return badge.draw_glyph(rgba, glyph, corner='br', size=6)
    x0, y0 = best
    plate = tuple(int(v) for v in
                  a[y0:y0 + 6, x0:x0 + 6, :3].reshape(-1, 3).astype(float).mean(0))
    fg = (242, 242, 242) if sum(plate) / 3 < 120 else (22, 22, 26)
    return badge.draw_glyph(a, glyph, colour=fg, bg=plate, size=6, frame=True,
                            offset=(x0, y0))


def do_ab(engine, rows):
    os.makedirs(OUT, exist_ok=True)
    final = {}
    report = {}
    for uid in ACCEPT:
        row, path = build_input.row_and_path(rows, uid, REPO)
        a, meta, palette = gen(engine, row, path)
        b = style.mc_style(a)
        if str(uid) in GLYPH:
            b = inset_symbol(b, GLYPH[str(uid)])
        final[uid] = b
        report[uid] = dict(guide=meta, native=occupancy(a), final=occupancy(b),
                           palette=int(len(palette)))
        Image.fromarray(a).save(os.path.join(OUT, '%d_A.png' % uid))
        Image.fromarray(b).save(os.path.join(OUT, '%d_B.png' % uid))
        print('%4d  guide %.0f%%  final %s' % (uid, meta['subject_share'] * 100,
                                               report[uid]['final']))

    P = 12
    pair_w = 16 + P + 16
    col_w = pair_w + P + 16 * BIG
    W = (col_w + P) * len(ACCEPT) + P
    H = P + 16 + P + 16 * BIG + P
    canvas = Image.new('RGBA', (W, H), (24, 24, 28, 255))
    x = P
    for uid in ACCEPT:
        img = final[uid]
        canvas.alpha_composite(cell(img, LIGHT, 1), (x, P))
        canvas.alpha_composite(cell(img, DARK, 1), (x + 16 + P, P))
        canvas.alpha_composite(cell(img, DARK, BIG), (x + pair_w + P, P))
        x += col_w + P
    y = P + 16 + P
    x = P
    for uid in ACCEPT:
        canvas.alpha_composite(cell(final[uid], LIGHT, BIG), (x, y))
        x += col_w + P
    canvas.save(os.path.join(OUT, 'acceptance.png'))

    json.dump(report, open(os.path.join(OUT, 'report.json'), 'w', encoding='utf-8'),
              ensure_ascii=False, indent=1)
    print('acceptance ->', os.path.join(OUT, 'acceptance.png'), canvas.size)
    return report


def do_scan(engine, rows):
    """Plate-leak sweep: every sprite must have a transparent border."""
    os.makedirs(SCAN, exist_ok=True)
    bad = []
    report = {}
    for uid in TRIAL:
        row, path = build_input.row_and_path(rows, uid, REPO)
        a, meta, palette = gen(engine, row, path)
        b = style.mc_style(a)
        occ = occupancy(b)
        report[uid] = dict(guide=meta, final=occ)
        Image.fromarray(b).save(os.path.join(SCAN, '%04d.png' % uid))
        mark = 'SUSPICIOUS' if occ['suspicious'] else 'ok'
        print('%4d  share %.2f  border %2d  all_opaque %s  -> %s'
              % (uid, occ['share'], occ['border'], occ['all_opaque'], mark))
        if occ['suspicious']:
            bad.append(uid)
    json.dump(report, open(os.path.join(SCAN, 'report.json'), 'w', encoding='utf-8'),
              ensure_ascii=False, indent=1)
    print('\nsuspicious: %s' % (bad or 'none'))
    return report


def main():
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'
    rows = build_input.load_rows(REPO)
    engine = pixy.Pixy()
    if what in ('controls', 'all'):
        do_controls(engine, rows)
    if what in ('ab', 'all'):
        do_ab(engine, rows)
    if what in ('scan', 'all'):
        do_scan(engine, rows)


if __name__ == '__main__':
    main()
