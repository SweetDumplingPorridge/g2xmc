# -*- coding: utf-8 -*-
"""dump16.py -- render a 16x16 sprite as text so its geometry can be checked.

The agent working this round has no image input, so "look at the tile" has to be
made literal: every sprite is printed as a 16x16 character grid.

  alpha map   '.' transparent, '#' opaque -- shows the silhouette, holes, mouths
  luminance   a 10-step ramp (' '..'@') over the opaque pixels only -- shows
              whether a dark material still separates its own dark and light bands
  palette     the distinct colours with their counts

Usage:
  python dump16.py out/final/636_s7_clean.png [more.png ...]
  python dump16.py --all out/final/636_s7_clean.png      # alpha + lum + palette
"""
import argparse
import collections
import os
import sys

import numpy as np
from PIL import Image

RAMP = ' .:-=+*#%@'


def lum(rgb):
    return 0.299 * rgb[..., 0] + 0.587 * rgb[..., 1] + 0.114 * rgb[..., 2]


def alpha_map(a):
    return [''.join('#' if a[y, x, 3] > 0 else '.' for x in range(a.shape[1]))
            for y in range(a.shape[0])]


def lum_map(a):
    l = lum(a[..., :3].astype(float))
    op = a[..., 3] > 0
    if not op.any():
        return ['.' * a.shape[1]] * a.shape[0]
    lo, hi = l[op].min(), l[op].max()
    span = max(1.0, hi - lo)
    rows = []
    for y in range(a.shape[0]):
        row = []
        for x in range(a.shape[1]):
            if not op[y, x]:
                row.append('.')
            else:
                k = int(round((l[y, x] - lo) / span * (len(RAMP) - 1)))
                row.append(RAMP[k])
        rows.append(''.join(row))
    return rows, (lo, hi)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('paths', nargs='+')
    ap.add_argument('--all', action='store_true', help='alpha + luminance + palette')
    ap.add_argument('--cols', type=int, default=2, help='side-by-side grids')
    args = ap.parse_args()

    items = []
    for p in args.paths:
        if not os.path.exists(p):
            print('MISSING %s' % p)
            continue
        a = np.asarray(Image.open(p).convert('RGBA'), np.uint8)
        if a.shape[:2] != (16, 16):
            print('WARN %s is %s, expected 16x16' % (p, a.shape[:2]))
        items.append((os.path.basename(p), a))

    for i in range(0, len(items), args.cols):
        chunk = items[i:i + args.cols]
        print()
        print('  '.join('%-22s' % it[0][:22] for it in chunk))
        grids = []
        for name, a in chunk:
            am = alpha_map(a)
            lm, rng = lum_map(a)
            grids.append((am, lm, rng))
            print('  '.join('%s' % ('alpha' + ' ' * 17) if j == 0 else '' for j in range(0)))
        for y in range(16):
            cells = []
            for am, lm, rng in grids:
                cells.append('%-22s' % am[y])
            print('  '.join(cells))
        print()
        print('  '.join('%-22s' % 'luminance' for _ in grids))
        for y in range(16):
            cells = []
            for am, lm, rng in grids:
                cells.append('%-22s' % lm[y])
            print('  '.join(cells))
        if args.all:
            print()
            for name, a in chunk:
                op = a[a[..., 3] > 0][:, :3]
                counts = collections.Counter(map(tuple, op.tolist()))
                l = lum(op.astype(float))
                print('%s  opaque=%d colours=%d lum %.0f..%.0f'
                      % (name, len(op), len(counts), l.min(), l.max()))
                for c, n in counts.most_common(8):
                    print('    #%02X%02X%02X x%-3d lum %3.0f'
                          % (c[0], c[1], c[2], n, lum(np.array(c, float))))
    return 0


if __name__ == '__main__':
    sys.exit(main())
