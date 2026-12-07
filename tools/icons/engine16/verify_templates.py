# -*- coding: utf-8 -*-
"""verify_templates.py -- prove the templates are lossless and re-render correctly.

A template library is worthless if the character grid does not round-trip. This
rebuilds every template into a 16x16 PNG and compares it pixel-for-pixel with the
vanilla source, then reports any mismatch. It also renders a proof sheet so a human
can see the round trip.
"""
import io
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
TPL = os.path.join(HERE, 'out', 'templates', 'templates.json')
PICK = os.path.join(HERE, 'out', 'vanilla_items')
OUT = os.path.join(HERE, 'out', 'templates')


def render(tpl):
    pal = {}
    for ch, hx in tpl['palette'].items():
        hx = hx.lstrip('#')
        if len(hx) == 8:                          # #RRGGBBAA
            r, g, b, al = (int(hx[i:i + 2], 16) for i in (0, 2, 4, 6))
            pal[ch] = (r, g, b, al)
        else:
            r, g, b = (int(hx[i:i + 2], 16) for i in (0, 2, 4))
            pal[ch] = (r, g, b, 255)
    out = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(tpl['lines']):
        for x, ch in enumerate(row):
            out[y, x] = pal.get(ch, (0, 0, 0, 0))
    return out


def font(sz):
    for n in ('msyh.ttc', 'simhei.ttf', 'arial.ttf'):
        try:
            return ImageFont.truetype(n, sz)
        except Exception:                        # noqa: BLE001
            continue
    return ImageFont.load_default()


def main():
    cats = json.load(open(TPL, encoding='utf-8'))
    bad, good = [], 0
    for group, items in cats.items():
        for t in items:
            src = os.path.join(PICK, t['source'] + '.png')
            if not os.path.exists(src):
                continue
            a = np.asarray(Image.open(src).convert('RGBA'))
            b = render(t)
            # compare only where either is opaque; RGB of transparent pixels is
            # irrelevant and the palette stores 00000000 for them
            m = (a[..., 3] > 0) | (b[..., 3] > 0)
            same_alpha = np.array_equal(a[..., 3], b[..., 3])
            same_rgb = np.array_equal(a[m][:, :3], b[m][:, :3]) if m.any() else True
            if same_alpha and same_rgb:
                good += 1
            else:
                d = int((np.any(a != b, axis=2)).sum())
                bad.append((t['group'], t['source'], d))

    total = sum(len(v) for v in cats.values())
    print('templates: %d   lossless round-trip: %d   mismatched: %d'
          % (total, good, len(bad)))
    for g, n, d in bad[:10]:
        print('   %-14s %-22s %d px differ' % (g, n, d))

    # proof sheet: best template from each group, re-rendered, at 5x
    Z = 5
    pw = 16 * Z
    groups = list(cats)
    W = 10 + len(groups) * (pw + 10)
    H = 10 + pw + 24
    img = Image.new('RGBA', (W, H), (26, 26, 30, 255))
    dr = ImageDraw.Draw(img)
    f = font(11)
    for i, g in enumerate(groups):
        t = cats[g][0]
        cell = Image.new('RGBA', (pw, pw), (58, 58, 63, 255))
        cell.alpha_composite(Image.fromarray(render(t)).resize((pw, pw),
                                                             Image.NEAREST), (0, 0))
        x = 10 + i * (pw + 10)
        img.alpha_composite(cell, (x, 10))
        dr.text((x, 10 + pw + 3), '%s' % g[:10], fill=(200, 200, 208, 255), font=f)
    p = os.path.join(OUT, 'roundtrip.png')
    img.save(p)
    print('proof sheet -> %s' % p)
    return 0 if not bad else 1


if __name__ == '__main__':
    sys.exit(main())
