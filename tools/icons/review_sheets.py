# -*- coding: utf-8 -*-
"""review_sheets.py -- the sheets the reviewer asked for, in one command.

  python tools/icons/review_sheets.py controls   # the two single-variable pairs
  python tools/icons/review_sheets.py ab         # A/B/C acceptance sheet
  python tools/icons/review_sheets.py all

Outputs land in tools/icons/out/review/ and out/controls/:

  text_sheet.png      1440 vs 1441 (identical source PNG, prompt only differs)
  guide_sheet.png     1247 vs 1248 (same prompt, guide only differs)
  acceptance.png      A faithful / B mc-style / C template-marked, 1x on light
                      and dark + 8x inset
  group_marks.png     all 7 members of the shared-icon family, B vs C
  with_vanilla.png    our sprites beside vanilla 26.2 icons on slot grey
  report.json         per-sprite numbers (colours, luminance span, dark %)

Vanilla icons are read from the local client jar for comparison only; nothing
from them is copied into our output or published.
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
SEED = 20261206
STEPS = 12
CFG = 3.0
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
SLOT = (139, 139, 139, 255)
BIG = 8

TEXT_PAIR = (1440, 1441)
GUIDE_PAIR = (1247, 1248)
# all items sharing 003_Mics/upgrade/E2_1_1_1_
SHARED = [1440, 1441, 1442, 1443, 1444, 1445, 1446]
GLYPHS = ['cross', 'square', 'triangle', 'chevron', 'bar', 'bar2', 'dot']
SHOW = [1440, 1441, 1247, 1248]


def gen(engine, row, path):
    palette, guide = build_input.build(path)
    idx = engine.generate(row['positive'], palette, n=1, seed=SEED, guide=guide,
                          steps=STEPS, cfg=CFG)[0]
    return pixy.to_rgba(idx, palette)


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

    a, b = TEXT_PAIR
    ra, pa = build_input.row_and_path(rows, a, REPO)
    rb, pb = build_input.row_and_path(rows, b, REPO)
    pal_a, guide_a = build_input.build(pa)
    pal_b, guide_b = build_input.build(pb)
    same_guide = np.array_equal(guide_a, guide_b)
    ia = engine.generate(ra['positive'], pal_a, n=1, seed=SEED, guide=guide_a,
                         steps=STEPS, cfg=CFG)[0]
    ib = engine.generate(rb['positive'], pal_b, n=1, seed=SEED, guide=guide_b,
                         steps=STEPS, cfg=CFG)[0]
    d = idx_diff(ia, ib)
    print('[text control] identical guide: %s | cell diff %.1f%% | IoU %.2f'
          % (same_guide, d * 100, iou(ia, ib)))
    report['text_control'] = dict(pair=[a, b], same_guide=bool(same_guide),
                                  cell_diff=round(d * 100, 1), iou=round(iou(ia, ib), 2))
    for uid, idx, pal in ((a, ia, pal_a), (b, ib, pal_b)):
        Image.fromarray(pixy.to_rgba(idx, pal)).save(os.path.join(CTL, 'text_%d.png' % uid))

    a, b = GUIDE_PAIR
    ra, pa = build_input.row_and_path(rows, a, REPO)
    rb, pb = build_input.row_and_path(rows, b, REPO)
    pal_a, guide_a = build_input.build(pa)
    pal_b, guide_b = build_input.build(pb)
    ia = engine.generate(ra['positive'], pal_a, n=1, seed=SEED, guide=guide_a,
                         steps=STEPS, cfg=CFG)[0]
    ib = engine.generate(rb['positive'], pal_b, n=1, seed=SEED, guide=guide_b,
                         steps=STEPS, cfg=CFG)[0]
    d = idx_diff(ia, ib)
    print('[guide control] same prompt: %s | cell diff %.1f%% | IoU %.2f'
          % (ra['positive'] == rb['positive'], d * 100, iou(ia, ib)))
    report['guide_control'] = dict(pair=[a, b], same_prompt=bool(ra['positive'] == rb['positive']),
                                   cell_diff=round(d * 100, 1), iou=round(iou(ia, ib), 2))
    for uid, idx, pal in ((a, ia, pal_a), (b, ib, pal_b)):
        Image.fromarray(pixy.to_rgba(idx, pal)).save(os.path.join(CTL, 'guide_%d.png' % uid))

    for name, uids in (('text', list(TEXT_PAIR)), ('guide', list(GUIDE_PAIR))):
        tiles = []
        for uid in uids:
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


def do_ab(engine, rows):
    os.makedirs(OUT, exist_ok=True)
    A, B, C = {}, {}, {}
    numbers = {}
    for i, uid in enumerate(SHARED):
        row, path = build_input.row_and_path(rows, uid, REPO)
        a = gen(engine, row, path)
        b = style.mc_style(a)
        c = badge.draw_glyph(b, GLYPHS[i])
        A[uid], B[uid], C[uid] = a, b, c
        numbers[uid] = dict(A=style.report(a), B=style.report(b))
        for tag, img in (('A', a), ('B', b), ('C', c)):
            Image.fromarray(img).save(os.path.join(OUT, '%d_%s.png' % (uid, tag)))
    for uid in GUIDE_PAIR:
        row, path = build_input.row_and_path(rows, uid, REPO)
        a = gen(engine, row, path)
        b = style.mc_style(a)
        A[uid], B[uid], C[uid] = a, b, b          # no shared icon, no mark needed
        numbers[uid] = dict(A=style.report(a), B=style.report(b))
        for tag, img in (('A', a), ('B', b), ('C', b)):
            Image.fromarray(img).save(os.path.join(OUT, '%d_%s.png' % (uid, tag)))

    P = 6
    per_item = 16 * 4 + 16 * BIG + P * 6
    W = per_item * len(SHOW) + P
    H = (16 + P * 2) * 3 + 16 * BIG + P * 2
    canvas = Image.new('RGBA', (W, H), (24, 24, 28, 255))
    y = 0
    for table in (A, B, C):
        x = P
        for uid in SHOW:
            for bg in (LIGHT, DARK, LIGHT, DARK):
                canvas.alpha_composite(cell(table[uid], bg, 1), (x, y + P))
                x += 16 + P
            canvas.alpha_composite(cell(table[uid], SLOT, BIG), (x, y + P))
            x += 16 * BIG + P
        y += 16 + P * 2
    x = P
    for uid in SHOW:
        canvas.alpha_composite(cell(C[uid], SLOT, BIG), (x, y + P))
        x += 16 * BIG + P
    canvas.save(os.path.join(OUT, 'acceptance.png'))

    W2 = (16 * BIG + P) * len(SHARED) + P
    c2 = Image.new('RGBA', (W2, 16 * BIG * 2 + P * 3), SLOT)
    for i, uid in enumerate(SHARED):
        c2.alpha_composite(cell(B[uid], SLOT, BIG), (P + i * (16 * BIG + P), P))
        c2.alpha_composite(cell(C[uid], SLOT, BIG), (P + i * (16 * BIG + P), P * 2 + 16 * BIG))
    c2.save(os.path.join(OUT, 'group_marks.png'))

    van_dir = os.environ.get('G2_VANILLA_REF')
    if van_dir and os.path.isdir(van_dir):
        tiles = [Image.open(os.path.join(van_dir, f)).convert('RGBA')
                 for f in sorted(os.listdir(van_dir))
                 if f.endswith('.png') and f != 'contact.png']
        tiles += [Image.fromarray(C[u]) for u in SHOW]
        W3 = (16 * BIG + P) * len(tiles) + P
        c3 = Image.new('RGBA', (W3, 16 * BIG + 2 * P), SLOT)
        for i, t in enumerate(tiles):
            c3.alpha_composite(t.resize((16 * BIG, 16 * BIG), Image.NEAREST),
                               (P + i * (16 * BIG + P), P))
        c3.save(os.path.join(OUT, 'with_vanilla.png'))

    json.dump(numbers, open(os.path.join(OUT, 'report.json'), 'w', encoding='utf-8'),
              ensure_ascii=False, indent=1)
    print('A/B/C sheets ->', OUT)


def main():
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'
    rows = build_input.load_rows(REPO)
    engine = pixy.Pixy()
    if what in ('controls', 'all'):
        do_controls(engine, rows)
    if what in ('ab', 'all'):
        do_ab(engine, rows)


if __name__ == '__main__':
    main()
