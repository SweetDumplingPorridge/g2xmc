# -*- coding: utf-8 -*-
"""check_outside.py -- show a candidate next to the reference mask it is judged on.

`classify36.py` now fails an item when 3+ of its pixels land where the original
icon has nothing. That claim is only worth reporting if it is visibly true, so this
prints the reference 16x16 subject mask and the chosen candidate side by side, with
the offending pixels marked `X`.

  python tools/icons/engine16/check_outside.py 150 58
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')
OUT = os.path.join(HERE, 'out', 'r36')


def main():
    want = [int(x) for x in sys.argv[1:]] or [150]
    picks = {p['id']: p for p in
             json.load(open(os.path.join(OUT, 'ids36.json'), encoding='utf-8'))['picks']}
    rows = {r['id']: r for r in
            json.load(open(os.path.join(OUT, 'classify.json'), encoding='utf-8'))}

    import build_input
    for uid in want:
        p = picks[uid]
        _pal, guide, _meta = build_input.build(
            os.path.join(REPO, 'export', 'icons', *p['icon'].split('/')))
        ref = guide[..., 3] > 0
        r = rows[uid]
        k = r.get('best_index') or 0
        a = np.asarray(Image.open(os.path.join(
            BATCH, '%04d' % uid, 'candidate_%d.png' % k)).convert('RGBA'), np.uint8)
        mask = a[..., 3] > 0
        outside = mask & ~ref
        print()
        print('%d %s  grade=%s  cand=%d  outside=%d  IoU=%.2f'
              % (uid, p['name'], r['grade'], k, int(outside.sum()),
                 r['best']['iou'] if r.get('best') else 0))
        print('  %-20s %-20s' % ('reference mask', 'candidate (X = outside)'))
        for y in range(16):
            left = ''.join('#' if ref[y, x] else '.' for x in range(16))
            right = ''.join('X' if outside[y, x] else ('#' if mask[y, x] else '.')
                            for x in range(16))
            print('  %-20s %-20s' % (left, right))
    return 0


if __name__ == '__main__':
    sys.exit(main())
