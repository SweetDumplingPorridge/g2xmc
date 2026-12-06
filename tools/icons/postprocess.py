# -*- coding: utf-8 -*-
"""postprocess.py -- turn a high-res candidate into a real 16x16 item icon.

The issue forbids accepting "the big picture squashed down". A plain resize is
exactly that: the model draws its pixel blocks at ~2 px, which is ~384 cells of
detail -- far more than 16. So the grid has to be *quantised*, not resampled:

  1. reject the flat plate -> alpha;
  2. trim + square padding, preserving silhouette proportions;
  3. median filter at the target cell scale, so each 16x16 cell takes the colour
     of its dominant neighbourhood instead of an average of four neighbours;
  4. downsample to 16x16;
  5. reduce to a small palette, hard-threshold alpha to drop the halo;
  6. report the checks the issue asks for (transparent border, stray pixels,
     colour count) so a bad cell is visible instead of silently shipped.
"""
import argparse
import collections
import os
import sys

from PIL import Image, ImageFilter


def reject_plate(img, tol=26):
    """Make the flat grey plate transparent."""
    rgba = img.convert('RGBA')
    px = rgba.load()
    w, h = rgba.size
    bg = px[0, 0]
    out = Image.new('RGBA', (w, h))
    op = out.load()
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if abs(r - bg[0]) + abs(g - bg[1]) + abs(b - bg[2]) <= tol * 3:
                op[x, y] = (0, 0, 0, 0)
            else:
                op[x, y] = (r, g, b, 255)
    return out


def trim_square(img, pad=0.92):
    bbox = img.getbbox()
    if not bbox:
        return img
    img = img.crop(bbox)
    w, h = img.size
    side = max(w, h)
    canvas = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    canvas.alpha_composite(img, ((side - w) // 2, (side - h) // 2))
    if pad >= 1.0:
        return canvas
    target = max(1, int(round(side * pad)))
    scaled = canvas.resize((target, target), Image.LANCZOS)
    out = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    out.alpha_composite(scaled, ((side - target) // 2, (side - target) // 2))
    return out


def quantise_grid(img, size=16, median_radius=None):
    """Median-filter at cell scale, then sample one colour per cell."""
    side = img.size[0]
    if median_radius is None:
        # a filter window slightly smaller than one cell removes the model's own
        # ~2px pixel blocks without smearing the silhouette
        median_radius = max(1, int(round(side / size / 2)))
    rgb = img.convert('RGB').filter(ImageFilter.MedianFilter(size=median_radius * 2 + 1))
    alpha = img.getchannel('A')
    small_rgb = rgb.resize((size, size), Image.BOX)
    small_a = alpha.resize((size, size), Image.BOX)
    out = small_rgb.convert('RGBA')
    out.putalpha(small_a)
    return out


def reduce_palette(img, colours):
    alpha = img.getchannel('A')
    quant = img.convert('RGB').quantize(colors=colours, method=Image.MEDIANCUT,
                                        dither=Image.NONE)
    out = quant.convert('RGBA')
    out.putalpha(alpha)
    return out


def harden_alpha(img, threshold=110):
    out = img.copy()
    out.putalpha(img.getchannel('A').point(lambda v: 255 if v >= threshold else 0))
    return out


def report(img):
    px = [img.getpixel((x, y)) for y in range(16) for x in range(16)]
    opaque = [p for p in px if p[3] > 0]
    border_clear = (all(img.getpixel((x, 0))[3] == 0 and img.getpixel((x, 15))[3] == 0
                        for x in range(16)) and
                    all(img.getpixel((0, y))[3] == 0 and img.getpixel((15, y))[3] == 0
                        for y in range(16)))
    stray = 0
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3] == 0:
                continue
            n = sum(1 for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))
                    if 0 <= nx < 16 and 0 <= ny < 16 and img.getpixel((nx, ny))[3] > 0)
            if n <= 1:
                stray += 1
    return dict(opaque=len(opaque),
                coverage='%.0f%%' % (len(opaque) / 256 * 100),
                colours=len(set(p[:3] for p in opaque)),
                border_clear=border_clear,
                stray=stray)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('src')
    ap.add_argument('dst')
    ap.add_argument('--colours', type=int, default=24)
    args = ap.parse_args()

    src = Image.open(args.src).convert('RGBA')
    flat = trim_square(reject_plate(src))
    cell = quantise_grid(flat, 16)
    small = harden_alpha(reduce_palette(cell, args.colours), 110)

    os.makedirs(os.path.dirname(os.path.abspath(args.dst)), exist_ok=True)
    small.save(args.dst)
    info = report(small)
    print('%s -> %s  %s' % (os.path.basename(args.src), args.dst,
                            ' '.join('%s=%s' % kv for kv in info.items())))


if __name__ == '__main__':
    main()
