# -*- coding: utf-8 -*-
"""fix_cross.py -- fix the two cross-category rejects: 636 (wood ring), 587 (tights).

Review (issue #9, this round):
  * 636 "多出的斜线" -- the wood ring kept a stray mark that is not part of the ring;
  * 587 "深色背景下太暗" -- the tights are darker than the dark inventory slot, so
    the silhouette disappears; the review asks for the material's own dark plus a
    small cluster of cool grey reflection, **not** a blanket brightening.

The agent on this round has no image input, so the choice cannot be "looks nicer".
For 636 the pick is made by an explicit structural score:

  stray   opaque pixels outside the largest connected component (a speck or a
          detached mark) -- weighted hardest, because that is the reported defect
  holes   the ring must enclose exactly one hole of sensible size
  tones   distinct colours, kept in the 4..8 band the vanilla icons use

For 587 the score is dark-slot readability: the share of outer-contour pixels whose
luminance is at least 40 away from the dark slot (55), while the body keeps a dark
mass. A blanket brighten would score well but is explicitly ruled out, so the pass
only touches the contour and the shadow side.

Run (this one does use the GPU, ~40 s for both items):
  D:\\G2AI\\venv-mc16\\Scripts\\python.exe tools\\icons\\engine16\\fix_cross.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import clean16                                      # noqa: E402
import sketches                                     # noqa: E402
from engine16 import Engine16                       # noqa: E402

OUT = os.path.join(HERE, 'out', 'cross_fix')
ITEMS = (636, 587)
SEEDS = (3, 5, 7, 11, 13, 17, 21, 29, 31, 41)
DARK_SLOT_LUM = 55.0


def components(mask):
    """4-connected component sizes, largest first."""
    h, w = mask.shape
    seen = np.zeros_like(mask, bool)
    sizes = []
    for y in range(h):
        for x in range(w):
            if mask[y, x] and not seen[y, x]:
                stack = [(y, x)]
                seen[y, x] = True
                n = 0
                while stack:
                    cy, cx = stack.pop()
                    n += 1
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
                sizes.append(n)
    return sorted(sizes, reverse=True)


def enclosed(mask):
    """Transparent regions that do not touch the border -- i.e. holes."""
    h, w = mask.shape
    free = ~mask
    seen = np.zeros_like(free, bool)
    out = []
    for y in range(h):
        for x in range(w):
            if free[y, x] and not seen[y, x]:
                stack = [(y, x)]
                seen[y, x] = True
                n = 0
                touches = False
                while stack:
                    cy, cx = stack.pop()
                    n += 1
                    if cy in (0, h - 1) or cx in (0, w - 1):
                        touches = True
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and free[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
                if not touches:
                    out.append(n)
    return sorted(out, reverse=True)


def largest_only(a):
    """Drop every opaque pixel that is not in the largest component (specks)."""
    mask = np.asarray(a, np.uint8)[..., 3] > 0
    if not mask.any():
        return a, 0
    h, w = mask.shape
    seen = np.zeros_like(mask, bool)
    best = None
    for y in range(h):
        for x in range(w):
            if mask[y, x] and not seen[y, x]:
                stack = [(y, x)]
                seen[y, x] = True
                comp = []
                while stack:
                    cy, cx = stack.pop()
                    comp.append((cy, cx))
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
                if best is None or len(comp) > len(best):
                    best = comp
    keep = np.zeros_like(mask, bool)
    for y, x in best:
        keep[y, x] = True
    out = np.asarray(a, np.uint8).copy()
    removed = int((mask & ~keep).sum())
    out[~keep, 3] = 0
    return out, removed


def lum(c):
    c = np.asarray(c, float)
    return 0.299 * c[..., 0] + 0.587 * c[..., 1] + 0.114 * c[..., 2]


def structure_score(a):
    mask = np.asarray(a, np.uint8)[..., 3] > 0
    comps = components(mask)
    holes = enclosed(mask)
    stray = int(sum(comps[1:]))
    tones = len(set(map(tuple, np.asarray(a)[mask][:, :3].tolist()))) if mask.any() else 0
    alpha_sus = bool(mask.all() or (np.concatenate(
        [mask[0], mask[-1], mask[:, 0], mask[:, -1]]).all()))
    score = -4.0 * stray
    if len(holes) != 1:
        score -= 6.0
    elif holes[0] < 15:
        score -= 3.0
    else:
        score += 2.0
    if 4 <= tones <= 8:
        score += 1.0
    if alpha_sus:
        score -= 20.0
    return dict(stray=stray, holes=holes, tones=tones, opaque=int(mask.sum()),
                alpha_suspicious=alpha_sus, score=round(score, 2))


COOL = np.array([0x6E, 0x76, 0x90], np.uint8)
COOL_HI = np.array([0x98, 0xA0, 0xB4], np.uint8)


def readable_dark(a, bg_lum=DARK_SLOT_LUM):
    """Make a very dark material readable on the dark slot without brightening it.

    The review's note on the second attempt: "亮边解决了完全看不见，但 1× 深底时最显眼
    的仍是一条直亮边；把亮边缩成短反光，给腰线或内侧腿缝留中间色；不要整体提亮。"

    So the rim is now **two pixels**, not a column down the whole left edge, and the
    separation work moves inside the garment:

      * a short cool-grey reflection at the top-left corner (2 px, one brighter);
      * a mid-tone waistline across the last row of the waist block;
      * a mid-tone along both inner-leg seams.

    The mid-tone is taken from the sprite's own palette -- the entry closest to
    mid luminance -- so the palette grows by at most the two rim tones, and nothing
    is brightened globally.
    """
    out = np.asarray(a, np.uint8).copy()
    mask = out[..., 3] > 0
    if not mask.any():
        return out, dict(rim=0, waist=0, seam=0, palette=0)

    h, w = mask.shape
    px = out[mask][:, :3]
    uniq = {}
    for c in map(tuple, px.tolist()):
        uniq[c] = uniq.get(c, 0) + 1
    lums = {c: float(lum(np.array(c, float))) for c in uniq}
    mid = min(uniq, key=lambda c: abs(lums[c] - 70.0))
    mid_c = np.array(mid, np.uint8)

    rows_with = np.where(mask.any(axis=1))[0]
    waist_end = None
    # the waist is the run of fully-wide rows at the top; the first row where the
    # garment splits into two legs bounds it
    prev = None
    for y in rows_with:
        xs = np.where(mask[y])[0]
        if prev is not None and xs[0] > prev:      # left edge stepped in -> legs start
            waist_end = y
            break
        prev = xs[0]
    waist = 0
    if waist_end is not None and waist_end - 1 >= 0:
        y = waist_end - 1
        xs = np.where(mask[y])[0]
        if len(xs):
            out[y, xs[0] + 1:xs[-1], :3] = mid_c
            waist = len(xs) - 2

    seam = 0
    if waist_end is not None:
        for y in range(waist_end, h):
            xs = np.where(mask[y])[0]
            if len(xs) < 2:
                continue
            # two seams: right edge of the left leg, left edge of the right leg
            gap = [i for i in range(len(xs) - 1) if xs[i + 1] - xs[i] > 1]
            if gap:
                i = gap[0]
                out[y, xs[i], :3] = mid_c
                out[y, xs[i + 1], :3] = mid_c
                seam += 2

    rim_pts = []
    for y in rows_with[:2]:
        xs = np.where(mask[y])[0]
        if len(xs):
            rim_pts.append((y, int(xs[0])))
    for i, (y, x) in enumerate(rim_pts):
        out[y, x, :3] = COOL_HI if i == 0 else COOL

    pal = len(set(map(tuple, out[mask][:, :3].tolist())))
    return out, dict(rim=len(rim_pts), waist=waist, seam=seam, palette=pal)


def cool_readability(a):
    """Judge 587 the way the eye does, not the way a distance metric does.

    The first metric rewarded "far from the slot luminance", which near-black
    pixels satisfy while looking invisible -- exactly the defect the review
    named. What actually makes dark cloth read on a dark slot is a small cool
    highlight plus preserved internal banding, so measure those directly:

      cool    opaque pixels that are cool (blue over red) and light enough to
              read as reflection rather than as the fabric itself
      bands   distinct luminance levels inside the dark mass (>= 2 means the
              material still has its own shading)
    """
    arr = np.asarray(a, np.uint8)
    mask = arr[..., 3] > 0
    if not mask.any():
        return dict(cool=0, bands=0, dark=0.0, opaque=0)
    px = arr[mask][:, :3].astype(float)
    l = lum(px)
    is_cool = ((px[:, 2] - px[:, 0]) >= 10) & (l >= 80)
    cool = int(is_cool.sum())
    dark_l = l[l < 70]
    bands = len(set(int(v) // 12 for v in dark_l)) if len(dark_l) else 0
    return dict(cool=cool, bands=bands, dark=round(float((l < 70).mean()), 3),
                opaque=int(mask.sum()))


def main():
    items = ITEMS
    if '--items' in sys.argv:
        spec = sys.argv[sys.argv.index('--items') + 1]
        items = tuple(int(x) for x in spec.split(',') if x.strip())
    os.makedirs(OUT, exist_ok=True)
    eng = Engine16()
    report = {}
    try:
        for uid in items:
            prompt, sketch = sketches.get(uid)
            st = sketches.STRENGTH.get(uid, 0.85)
            cands = []
            for seed in SEEDS:
                raw = eng.img2img(prompt, sketch, seed=seed, strength=st, steps=40)
                clean = clean16.clean(raw, colours=8)
                dedup, removed = largest_only(clean)
                sc = structure_score(dedup)
                if uid == 587:
                    pass_a, info = readable_dark(dedup)
                    rd = cool_readability(pass_a)
                    sc.update(rd)
                    sc['palette'] = info['palette']
                    sc['waist'] = info['waist']
                    sc['seam'] = info['seam']
                    # cool highlight is the point; banding and a small palette keep
                    # it from turning into a brightened blob. `waist`/`seam` are the
                    # review's "腰线或内侧腿缝留中间色", so they are scored too.
                    bonus = 1.0 * min(rd['cool'], 8)
                    bonus += 3.0 if rd['bands'] >= 2 else -3.0
                    bonus += 2.0 if info['palette'] <= 10 else -4.0
                    bonus += 2.0 if 90 <= rd['opaque'] <= 130 else -2.0
                    bonus += 2.0 if rd['dark'] >= 0.6 else -2.0
                    bonus += 1.5 if info['waist'] >= 6 else -1.5
                    bonus += 1.5 if info['seam'] >= 8 else -1.5
                    sc['score'] = round(sc['score'] + bonus, 2)
                    cands.append(dict(seed=seed, tile=pass_a, info=info, **sc))
                else:
                    cands.append(dict(seed=seed, tile=dedup, info=dict(removed=removed), **sc))
            best = max(cands, key=lambda c: c['score'])
            report[str(uid)] = dict(
                prompt=prompt, strength=st, chosen=best['seed'],
                best=dict((k, v) for k, v in best.items() if k != 'tile'),
                candidates=[dict((k, v) for k, v in c.items() if k != 'tile')
                            for c in cands])
            Image.fromarray(best['tile']).save(os.path.join(OUT, '%d_fixed.png' % uid))
            # deliberately no "<id>_alt.png": SEEDS[0] is often the winner, so an
            # "alternative" written from cands[0] was a byte-identical duplicate
            # of the chosen tile and read as if two options had been shipped.
            extra = ('  cool=%d bands=%d pal=%d dark=%.2f'
                     % (best['cool'], best['bands'], best['palette'], best['dark'])
                     if uid == 587 else '  removed=%d' % best['info']['removed'])
            print('%4d chose seed %d  score %.2f  stray=%d holes=%s tones=%d%s'
                  % (uid, best['seed'], best['score'], best['stray'],
                     best['holes'], best['tones'], extra),
                  flush=True)
    finally:
        eng.close()

    path = os.path.join(OUT, 'report.json')
    # a partial run (--items 587) must not drop the entry another run produced
    if os.path.exists(path):
        with open(path, encoding='utf-8') as fh:
            merged = json.load(fh)
        merged.update(report)
        report = merged
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('report -> %s' % path)
    return 0


if __name__ == '__main__':
    sys.exit(main())
