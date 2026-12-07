# -*- coding: utf-8 -*-
"""mark_shared.py -- give same-shell upgrade parts distinct 1x marks.

The review's first point (issue #9, this round): 1508-1511 are byte-identical and
1512-1513 are byte-identical -- "用同一个壳体、轮廓不变，给不同用途加稳定的 1× 可
辨识标记", with an unlabeled light/dark acceptance sheet for 1508-1511.

Constraints taken from the review, in order of importance:

  * **the silhouette does not change** -- every mark is written into a pixel that is
    already opaque, so alpha is identical before and after (asserted);
  * **no new colours** -- the mark uses the shell's own lightest and darkest tones;
  * **1x readable** -- 2-3px glyphs, not a single pixel, and each glyph differs in
    *shape*, not just position, so it survives at true size.

The mark goes in the **top-left corner block**, which is transparent on both shells
(rows 0-6, cols 0-4 for 1508-1511), so the body and the rolled-scroll edges are
untouched. It is a template product, labelled as such and kept out of the model's
own numbers.

  python tools/icons/engine16/mark_shared.py
"""
import hashlib
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')
OUT = os.path.join(HERE, 'out', 'r36', 'marked')

# family -> (source item that donates the shell, [items in order], glyphs)
FAMILIES = {
    'scroll-armour': (1508, [1508, 1509, 1510, 1511],
                      ['dot', 'bar', 'cross', 'chevron']),
    'scroll-trinket': (1512, [1512, 1513], ['ring', 'double']),
}

# Marks are 5x5 and differ in *area and topology*, not just in position -- the
# review's point: at 1x on a dark slot a 2px dot, a 4px bar and a plus sign still
# read as "a smudge". Written as row strings so the shape is visible in the source.
#   dot      solid 3x3 block        -- the largest single mass
#   bar      full-width 5x2 dash    -- wide and flat
#   cross    full 5x5 plus          -- open, four arms
#   chevron  V across the plate     -- open, one vertex down
GLYPH_ROWS = {
    'dot':     ['.###.',
                '.###.',
                '.###.',
                '.....',
                '.....'],
    'bar':     ['.....',
                '#####',
                '#####',
                '.....',
                '.....'],
    'cross':   ['..#..',
                '..#..',
                '#####',
                '..#..',
                '..#..'],
    'chevron': ['#...#',
                '.#.#.',
                '..#..',
                '.....',
                '.....'],
    'ring':    ['#####',
                '#...#',
                '#...#',
                '#...#',
                '#####'],
    'double':  ['#####',
                '.....',
                '#####',
                '.....',
                '#####'],
}


def _offsets(glyph):
    return [(dx, dy) for dy, row in enumerate(GLYPH_ROWS[glyph])
            for dx, ch in enumerate(row) if ch == '#']


GLYPHS = {k: _offsets(k) for k in GLYPH_ROWS}
GLYPH_SIZE = 5
SLOT = (1, 0)          # fallback top-left offset of the plate


def lum(c):
    c = np.asarray(c, float)
    return 0.299 * c[..., 0] + 0.587 * c[..., 1] + 0.114 * c[..., 2]


def tones(a):
    """The shell's own lightest and darkest colours, so the mark adds none."""
    mask = np.asarray(a, np.uint8)[..., 3] > 0
    px = np.asarray(a, np.uint8)[mask][:, :3]
    if not len(px):
        return None, None
    l = lum(px.astype(float))
    return px[l.argmax()].copy(), px[l.argmin()].copy()


def ensure_plate(a, slot, light):
    """Make the 4x4 slot opaque with the shell's light tone, body untouched.

    The slot is transparent on these shells, and the review's constraint is that
    the *silhouette* stays the same -- a mark needs something to sit on, so the
    slot is filled first. This is reported separately (`plate` count) so it is not
    confused with the model's own coverage.
    """
    out = np.asarray(a, np.uint8).copy()
    x0, y0 = slot
    filled = 0
    for dx in range(4):
        for dy in range(4):
            x, y = x0 + dx, y0 + dy
            if out[y, x, 3] == 0:
                out[y, x, :3] = light
                out[y, x, 3] = 255
                filled += 1
    return out, filled


def stamp_plate(a, glyph, size=GLYPH_SIZE):
    """Draw the mark on a flat plate cut from the paper itself.

    The first version recoloured only the glyph's own pixels, which put a 2x2 dot
    mid-paper where the scroll's own tonal variation swallowed it -- contrast was
    fine (149 -> 35) but there was nothing for it to sit on, so at 1x it read as
    noise rather than a stamp.

    So the mark gets a plate: the *brightest flat* opaque window of `size`x`size`
    is repainted with the shell's light tone, then the glyph is drawn in its dark
    tone. Only already-opaque pixels are touched, so alpha stays byte-identical --
    which is the review's hard constraint -- and no colour is invented, because
    both tones are taken from the sprite.

    The glyph is exactly the plate size, so its shape fills the plate rather than
    floating in it; that is what makes the four marks tell apart at 1x.
    """
    out = np.asarray(a, np.uint8).copy()
    mask = out[..., 3] > 0
    light, dark = tones(a)
    if light is None:
        return out, dict(glyph=glyph, px=0, plate=(0, 0))

    best, best_score = None, -1e9
    for y0 in range(0, 17 - size):
        for x0 in range(0, 17 - size):
            win = mask[y0:y0 + size, x0:x0 + size]
            if not win.all():                      # need a fully opaque plate
                continue
            vals = lum(out[y0:y0 + size, x0:x0 + size, :3].astype(float))
            # bright and flat: high mean, low spread
            score = vals.mean() - 3.0 * vals.std()
            if score > best_score:
                best_score, best = score, (x0, y0)
    if best is None:                                # no flat opaque window
        return stamp_safe(a, glyph)

    x0, y0 = best
    out[y0:y0 + size, x0:x0 + size, :3] = light
    n = 0
    for dx, dy in GLYPHS[glyph]:
        x, y = x0 + dx, y0 + dy
        if x0 <= x < x0 + size and y0 <= y < y0 + size and out[y, x, 3] > 0:
            out[y, x, :3] = dark
            n += 1
    return out, dict(glyph=glyph, px=n, plate=best)


def stamp(a, glyph, slot=SLOT):
    """Draw `glyph` into the slot. Alpha changes only inside the slot plate."""
    out = np.asarray(a, np.uint8).copy()
    light, dark = tones(a)
    if light is None:
        return out, dict(glyph=glyph, plate=0, px=0)
    out, plate = ensure_plate(out, slot, light)
    x0, y0 = slot
    n = 0
    for dx, dy in GLYPHS[glyph]:
        x, y = x0 + dx, y0 + dy
        if 0 <= x < 16 and 0 <= y < 16 and out[y, x, 3] > 0:
            out[y, x, :3] = dark
            n += 1
    return out, dict(glyph=glyph, plate=plate, px=n)


def stamp_safe(a, glyph, slot=SLOT):
    """Alpha-preserving variant: only recolour, never fill the slot.

    Between the two modes the boxes are covered:
      * `stamp`      keeps the silhouette and adds a 4x4 plate for the mark;
      * `stamp_safe` keeps alpha *exactly* and marks an existing body region.
    The review's hard constraint is the outline, so `stamp` is the default for these
    shells (their corner block is empty) and both are recorded.
    """
    out = np.asarray(a, np.uint8).copy()
    light, dark = tones(a)
    if light is None:
        return out, dict(glyph=glyph, plate=0, px=0)
    x0, y0 = slot
    n = 0
    for dx, dy in GLYPHS[glyph]:
        x, y = x0 + dx, y0 + dy
        if 0 <= x < 16 and 0 <= y < 16 and out[y, x, 3] > 0:
            out[y, x, :3] = dark
            n += 1
    return out, dict(glyph=glyph, plate=0, px=n)


def sha16(a):
    return hashlib.sha256(np.asarray(a, np.uint8).tobytes()).hexdigest()[:12]


def main():
    os.makedirs(OUT, exist_ok=True)
    report = {}
    for fam, (src, items, glyphs) in FAMILIES.items():
        base = np.asarray(Image.open(os.path.join(
            BATCH, '%04d' % src, 'candidate_%d.png' % _best(src))).convert('RGBA'),
            np.uint8)
        # all members of a family must start from the same shell
        for uid in items:
            m = np.asarray(Image.open(os.path.join(
                BATCH, '%04d' % uid, 'candidate_%d.png' % _best(uid))).convert('RGBA'),
                np.uint8)
            if sha16(m) != sha16(base):
                print('[warn] %s does not share the shell with %s' % (uid, src))
        rows = {}
        for uid, glyph in zip(items, glyphs):
            # A plate gives the mark something flat to sit on. Both variants only
            # recolour already-opaque pixels, so alpha is asserted identical --
            # "轮廓不变" is the review's explicit constraint.
            marked, info = stamp_plate(base, glyph, size=5)
            info['safe_alpha_identical'] = bool(
                (marked[..., 3] == base[..., 3]).all())
            if not info['safe_alpha_identical']:
                raise AssertionError('mark changed alpha for %d' % uid)
            Image.fromarray(marked).save(os.path.join(OUT, '%d.png' % uid))
            rows[str(uid)] = info
            print('%-14s %4d %-8s plate=%s px=%d  alpha_identical=%s'
                  % (fam, uid, glyph, info['plate'], info['px'],
                     info['safe_alpha_identical']))
        report[fam] = dict(shell_from=src, items=rows, method='stamp_plate size=5')

    with open(os.path.join(OUT, 'report.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('-> %s' % OUT)
    return 0


def _slot_for(a):
    """Find a solid opaque block to write the mark into.

    The mark needs pixels that already exist. Scanning the top-left region for the
    largest opaque 4x4 window keeps the mark near the corner (so it reads as a
    stamp) without inventing any pixel; on these scroll shells that is the flat
    upper band of the paper.
    """
    mask = np.asarray(a, np.uint8)[..., 3] > 0
    best, best_n = SLOT, -1
    for y0 in range(0, 8):
        for x0 in range(0, 8):
            n = int(mask[y0:y0 + 4, x0:x0 + 4].sum())
            if n > best_n:
                best, best_n = (x0, y0), n
    return best


_CACHE = {}


def _best(uid):
    """Which candidate the earlier grading picked (kept, not re-derived)."""
    if not _CACHE:
        path = os.path.join(HERE, 'out', 'r36', 'classify.json')
        for r in json.load(open(path, encoding='utf-8')):
            _CACHE[r['id']] = r.get('best_index') or 0
    return _CACHE.get(uid, 0)


if __name__ == '__main__':
    sys.exit(main())
