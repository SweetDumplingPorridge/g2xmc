# -*- coding: utf-8 -*-
"""audit_alpha.py -- does a batch output still carry a background plate?

The cross-category check the review asked for: after the four review items, sample
other categories and look for plate residue. `border_clear` alone cannot answer it,
because `build_input` crops tightly to the subject -- a legitimate sprite touches
the border. A plate has a different signature, so measure three of them:

  full       all 256 pixels opaque          -> the plate came back, hard fail
  frame      all four borders fully opaque  -> the plate is drawn around the subject
  corners    all four corners opaque and within a few RGB of each other
                                            -> the classic opaque backing card

  python tools/icons/engine16/audit_alpha.py tools/icons/out/pixy_cross tools/icons/out/review
"""
import glob
import json
import os
import sys

import numpy as np
from PIL import Image


def audit(a):
    mask = a[..., 3] > 0
    n = mask.shape[0]
    corners = [a[0, 0, :3], a[0, n - 1, :3], a[n - 1, 0, :3], a[n - 1, n - 1, :3]]
    c_opaque = all(c[3] > 0 for c in [a[0, 0], a[0, n - 1], a[n - 1, 0], a[n - 1, n - 1]])
    spread = int(max(int(c.max()) - int(c.min()) for c in np.array(corners, int))) if c_opaque else 999
    edges = [mask[0], mask[-1], mask[:, 0], mask[:, -1]]
    return dict(
        opaque=int(mask.sum()),
        full=bool(mask.all()),
        frame=bool(all(e.all() for e in edges)),
        corners=bool(c_opaque),
        corner_spread=spread,
        border_px=int(sum(int(e.sum()) for e in edges)),
    )


def verdict(r):
    if r['full']:
        return 'PLATE'
    if r['frame']:
        return 'FRAME'
    if r['corners'] and r['corner_spread'] <= 12:
        return 'BACKING-CARD'
    if r['opaque'] >= 250:
        return 'NEAR-FULL'
    return 'ok'


def main():
    roots = sys.argv[1:] or ['tools/icons/out/pixy_cross']
    rows = []
    seen = set()
    for root in roots:
        for p in sorted(glob.glob(os.path.join(root, '**', '*.png'), recursive=True)):
            base = os.path.basename(p)
            if not (base.startswith('candidate_') or base.endswith('_A.png')
                    or base.endswith('_B.png')):
                continue
            key = (root, os.path.dirname(p), base)
            if key in seen:
                continue
            seen.add(key)
            a = np.asarray(Image.open(p).convert('RGBA'), np.uint8)
            if a.shape[:2] != (16, 16):
                continue
            r = audit(a)
            r['file'] = os.path.relpath(p)
            r['verdict'] = verdict(r)
            rows.append(r)

    bad = [r for r in rows if r['verdict'] not in ('ok',)]
    by_file = {}
    for r in rows:
        by_file.setdefault(r['file'], r['verdict'])
    for f, v in sorted(by_file.items()):
        print('%-58s %s' % (f[-58:], v))
    print()
    print('%d tiles audited, %d flagged (%s)'
          % (len(rows), len(bad), ', '.join(sorted({r['verdict'] for r in bad})) or 'none'))
    out = os.path.join(os.path.dirname(roots[0]), 'alpha_audit.json')
    with open(out, 'w', encoding='utf-8') as fh:
        json.dump(rows, fh, ensure_ascii=False, indent=1)
    print('report -> %s' % out)
    return 0 if not bad else 1


if __name__ == '__main__':
    sys.exit(main())
