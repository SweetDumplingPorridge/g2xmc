# -*- coding: utf-8 -*-
"""prep_reference.py -- build the reference plate the sampler sees.

The sampler is fed the original icon at its native 16x16 grid, nearest-upscaled
and centred on a flat plate:

  * nearest neighbour keeps every original pixel on a whole grid square, so the
    generated 16 cells map 1:1 back onto the sprite;
  * the flat plate gives the sampler a background it is told to ignore, instead of
    the dark vignette the original art sits on (which it would otherwise copy);
  * a sliver of the neighbouring sprite is removed first, otherwise it survives
    into the output as a stray column (measured on 0001_重型战斗手铠).

Also produces the alpha mask used at post-process time, so the silhouette is a
deliberate choice rather than whatever survives thresholding.
"""
import argparse
import os
import sys
from collections import deque

from PIL import Image

PLATE = (128, 128, 128, 255)


def background_colour(img):
    px = img.convert('RGB')
    w, h = px.size
    edge = [px.getpixel((x, 0)) for x in range(w)]
    edge += [px.getpixel((x, h - 1)) for x in range(w)]
    edge += [px.getpixel((0, y)) for y in range(h)]
    edge += [px.getpixel((w - 1, y)) for y in range(h)]
    return max(set(edge), key=edge.count)


def subject_mask(img, tol=40, dark_floor=34, min_contrast=26):
    """Foreground mask for a sprite drawn on a near-black vignette.

    Three cues, because each alone fails on some icons:

      * colour proximity to the border's dominant colour (handles a flat plate);
      * a luminance floor (handles the vignette, which fades from pure black and
        never matches one exact colour);
      * a *contrast* gate applied after the flood fill: a hazy halo that is
        neither the plate colour nor dark still gets classified as foreground and
        then reads as subject. Measured on 1247, whose left side is a dim
        green-grey wash that leaked a solid block into the guide mask.

    Only the largest connected foreground blob is kept.
    """
    rgb = img.convert('RGB')
    w, h = rgb.size
    bg = background_colour(img)
    px = rgb.load()

    def bgish(x, y):
        r, g, b = px[x, y]
        if abs(r - bg[0]) + abs(g - bg[1]) + abs(b - bg[2]) <= tol:
            return True
        return (0.299 * r + 0.587 * g + 0.114 * b) <= dark_floor

    seen = [[False] * w for _ in range(h)]
    dq = deque()
    for x in range(w):
        for y in (0, h - 1):
            if bgish(x, y) and not seen[y][x]:
                seen[y][x] = True
                dq.append((x, y))
    for y in range(h):
        for x in (0, w - 1):
            if bgish(x, y) and not seen[y][x]:
                seen[y][x] = True
                dq.append((x, y))
    while dq:
        x, y = dq.popleft()
        for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if 0 <= nx < w and 0 <= ny < h and not seen[ny][nx] and bgish(nx, ny):
                seen[ny][nx] = True
                dq.append((nx, ny))

    # Contrast gate, applied only to *weak islands*: regions of foreground that
    # neither touch the main blob nor reach the plate colour. A flat luminance
    # threshold cannot be used -- it also hollows out a ring's dark centre, whose
    # luminance happens to match the plate. So: find connected components, keep
    # the largest, and additionally keep any component that is strongly
    # contrasted; drop the rest (the dim washes).
    best, visited = [], [[False] * w for _ in range(h)]
    bg_lum = 0.299 * bg[0] + 0.587 * bg[1] + 0.114 * bg[2]

    def strong(comp):
        if not comp:
            return False
        vals = []
        for cx, cy in comp:
            r, g, b = px[cx, cy]
            vals.append(abs((0.299 * r + 0.587 * g + 0.114 * b) - bg_lum))
        vals.sort()
        return vals[int(len(vals) * 0.75)] >= min_contrast

    kept = []
    for y in range(h):
        for x in range(w):
            if seen[y][x] or visited[y][x]:
                continue
            comp, dq = [], deque([(x, y)])
            visited[y][x] = True
            while dq:
                cx, cy = dq.popleft()
                comp.append((cx, cy))
                for nx, ny in ((cx - 1, cy), (cx + 1, cy), (cx, cy - 1), (cx, cy + 1)):
                    if 0 <= nx < w and 0 <= ny < h and not seen[ny][nx] and not visited[ny][nx]:
                        visited[ny][nx] = True
                        dq.append((nx, ny))
            if len(comp) > len(best):
                best = comp
    kept.append(best)

    # secondary blobs: keep the sizeable, well-contrasted ones (holes, handles,
    # detached parts), drop faint washes
    visited = [[False] * w for _ in range(h)]
    best_set = set(best)
    for y in range(h):
        for x in range(w):
            if seen[y][x] or visited[y][x]:
                continue
            comp, dq = [], deque([(x, y)])
            visited[y][x] = True
            while dq:
                cx, cy = dq.popleft()
                comp.append((cx, cy))
                for nx, ny in ((cx - 1, cy), (cx + 1, cy), (cx, cy - 1), (cx, cy + 1)):
                    if 0 <= nx < w and 0 <= ny < h and not seen[ny][nx] and not visited[ny][nx]:
                        visited[ny][nx] = True
                        dq.append((nx, ny))
            if comp and comp[0] in best_set:
                continue
            if len(comp) >= max(24, len(best) * 0.02) and strong(comp):
                kept.append(comp)
    best = [c for comp in kept for c in comp]

    mask = [[False] * w for _ in range(h)]
    for x, y in best:
        mask[y][x] = True
    return mask


def cut_out(img):
    mask = subject_mask(img)
    src = img.convert('RGBA')
    out = Image.new('RGBA', src.size, (0, 0, 0, 0))
    sp, dp = src.load(), out.load()
    w, h = src.size
    for y in range(h):
        for x in range(w):
            if mask[y][x]:
                dp[x, y] = sp[x, y]
    return out


def plate_16(cut, work=512, grid=16, pad=1.0):
    """Native 16x16 grid, nearest-upscaled, centred on the flat plate."""
    bbox = cut.getbbox()
    if bbox:
        cut = cut.crop(bbox)
    w, h = cut.size
    side = max(w, h)
    square = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    square.alpha_composite(cut, ((side - w) // 2, (side - h) // 2))

    inner = int(round(grid * pad))
    sprite16 = square.resize((inner, inner), Image.LANCZOS)
    sprite16.putalpha(sprite16.getchannel('A').point(lambda v: 255 if v >= 110 else 0))

    cell = work // grid
    size = inner * cell
    big = sprite16.resize((size, size), Image.NEAREST)
    canvas = Image.new('RGBA', (work, work), PLATE)
    canvas.alpha_composite(big, ((work - size) // 2, (work - size) // 2))
    return canvas, sprite16


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('src')
    ap.add_argument('--out-plate')
    ap.add_argument('--out-sprite16')
    ap.add_argument('--work', type=int, default=512)
    ap.add_argument('--pad', type=float, default=1.0)
    args = ap.parse_args()

    cut = cut_out(Image.open(args.src))
    plate, sprite16 = plate_16(cut, args.work, pad=args.pad)

    if args.out_plate:
        os.makedirs(os.path.dirname(os.path.abspath(args.out_plate)), exist_ok=True)
        plate.save(args.out_plate)
    if args.out_sprite16:
        os.makedirs(os.path.dirname(os.path.abspath(args.out_sprite16)), exist_ok=True)
        sprite16.save(args.out_sprite16)
    print('%s  subject=%s  plate=%dx%d  sprite=%dx%d' % (
        os.path.basename(args.src), cut.getbbox(), args.work, args.work,
        sprite16.width, sprite16.height))


if __name__ == '__main__':
    main()
