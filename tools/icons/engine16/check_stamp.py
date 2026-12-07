# -*- coding: utf-8 -*-
"""check_stamp.py -- prove the glyph stamp no longer touches alpha.

The review's second point (issue #9): the first stamp set a whole 6x6 inset
opaque, and on three of the four 1440/1441 images it filled 4, 5 and 6 pixels
that the model had left transparent. The reviewer asked for a re-check against
the *already saved* un-stamped clean PNGs, with alpha identical pixel by pixel,
explicitly without re-running the model.

So this runs no GPU work at all. For every saved `*_clean.png` of a stamped item
it reports:

  * `would_fill`  how many transparent inset pixels the old code painted (the
                  4 / 5 / 6 measurement, reproduced from the saved file);
  * `alpha_diff`  pixels whose alpha differs between clean and stamped -- this
                  must be 0;
  * `rgba_diff`   pixels whose colour changed, i.e. the actual stamping work;
  * `skipped`     glyph cells that fell on a hole and were correctly left alone.

Exit code is non-zero if any alpha_diff is non-zero.

Run with the isolated venv (no torch import, but keep one interpreter):
  D:\\G2AI\\venv-mc16\\Scripts\\python.exe tools\\icons\\engine16\\check_stamp.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import clean16                                      # noqa: E402

OUT = os.path.join(HERE, 'out', 'final')
GLYPH = {1440: 'cross', 1441: 'square'}
SEEDS = (7, 21)


def main():
    report = {}
    bad = []
    for uid, glyph in sorted(GLYPH.items()):
        per = []
        for seed in SEEDS:
            clean_path = os.path.join(OUT, '%d_s%d_clean.png' % (uid, seed))
            if not os.path.exists(clean_path):
                print('[skip] missing %s' % clean_path)
                continue
            before = np.asarray(Image.open(clean_path).convert('RGBA'), np.uint8)
            after, stamp = clean16.stamp_glyph(before, glyph)

            alpha_before = before[..., 3]
            alpha_after = after[..., 3]
            alpha_diff = int((alpha_before != alpha_after).sum())
            rgba_diff = int((before != after).any(-1).sum())
            # what the previous version did: fill the inset unconditionally
            would_fill = clean16.would_fill_alpha(before)

            rec = dict(seed=seed, would_fill=would_fill, alpha_diff=alpha_diff,
                       rgba_diff=rgba_diff, plate=stamp['plate'],
                       glyph=stamp['glyph'], skipped=len(stamp['skipped']))
            per.append(rec)
            print('%4d s%-2d %-6s would_fill(transparent inset px)=%d  '
                  'alpha_diff=%d  rgba_diff=%d  plate=%d glyph=%d skipped=%d'
                  % (uid, seed, glyph, would_fill, alpha_diff, rgba_diff,
                     stamp['plate'], stamp['glyph'], len(stamp['skipped'])))
            if alpha_diff:
                bad.append((uid, seed, alpha_diff))

            # rewrite the final tile so the shipped file matches the fix
            Image.fromarray(after).save(
                os.path.join(OUT, '%d_s%d_final.png' % (uid, seed)))
        report[str(uid)] = dict(glyph=glyph, seeds=per,
                                alpha_identical=all(r['alpha_diff'] == 0 for r in per))

    ok = not bad
    report['all_alpha_identical'] = ok
    path = os.path.join(OUT, 'stamp_check.json')
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)

    filled = [r['would_fill'] for v in report.values() if isinstance(v, dict)
              for r in v.get('seeds', []) if r['would_fill']]
    print()
    print('images the old code would have filled: %d -> %s'
          % (len(filled), filled))
    print('alpha identical on every tile: %s' % ok)
    print('report -> %s' % path)
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
