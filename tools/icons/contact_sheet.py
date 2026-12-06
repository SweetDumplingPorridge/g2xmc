# -*- coding: utf-8 -*-
"""Side-by-side contact sheet: original | candidate 16x16 (x8 nearest)."""
import os
import sys

from PIL import Image, ImageDraw

SCALE = 8
PAD = 12
LABEL = 22


def big(img, scale=SCALE):
    return img.convert('RGBA').resize((16 * scale, 16 * scale), Image.NEAREST)


def sheet(pairs, out, bg=(34, 34, 38, 255), light=True):
    """pairs: list of (label, 16x16 image)."""
    w = len(pairs) * (16 * SCALE + PAD) + PAD
    h = 16 * SCALE + PAD * 2 + LABEL
    canvas = Image.new('RGBA', (w, h), bg)
    draw = ImageDraw.Draw(canvas)
    for i, (label, im) in enumerate(pairs):
        x = PAD + i * (16 * SCALE + PAD)
        checker = Image.new('RGBA', (16 * SCALE, 16 * SCALE), (58, 58, 64, 255))
        d2 = ImageDraw.Draw(checker)
        step = SCALE * 2
        for cy in range(0, 16 * SCALE, step):
            for cx in range(0, 16 * SCALE, step):
                if (cx // step + cy // step) % 2:
                    d2.rectangle([cx, cy, cx + step - 1, cy + step - 1], fill=(74, 74, 80, 255))
        bigim = big(im)
        checker.alpha_composite(bigim)
        canvas.alpha_composite(checker, (x, PAD))
        draw.text((x, PAD + 16 * SCALE + 6), label, fill=(220, 220, 220, 255))
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    canvas.save(out)
    print('sheet -> %s (%dx%d)' % (out, w, h))


def load16(path):
    return Image.open(path).convert('RGBA')


if __name__ == '__main__':
    args = sys.argv[1:]
    out = args[0]
    pairs = []
    for spec in args[1:]:
        label, path = spec.split('=', 1)
        pairs.append((label, load16(path)))
    sheet(pairs, out)
