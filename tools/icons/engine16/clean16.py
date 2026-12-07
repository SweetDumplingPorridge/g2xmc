# -*- coding: utf-8 -*-
"""clean16.py -- turn a raw engine16 tile into a Minecraft-legal 16x16 sprite.

The reviewer's fourth point: engine16's raw samples report 120-144 colours, which
on a 16x16 grid is close to one colour per cell. Measurement on the raw 256px
output explains why: **each 16px block contains ~218 distinct colours with a
channel spread of ~155**, so the model is drawing a smooth, photographic image on
the 16px grid rather than flat blocks. Folding averages that detail into in-between
colours -- hence the muddy palette.

So the fold is necessary but not sufficient. This module does what the reviewer
asked for, and nothing more:

  * clean the magenta fringe (the fold leaves near-key pixels at the silhouette);
  * limit the material to a few blocks of colour (median-cut to N);
  * keep one small highlight cluster, not a smooth ramp;
  * preserve holes, mouths and the single-object silhouette -- no global black
    outline, no brightening of the whole sprite.

Deliberately NOT done: edge darkening around the whole silhouette. The reviewer
called that out twice ("涓嶈缁熶竴濂楅粦杈?).
"""
import collections

import numpy as np


def _lum(c):
    return 0.299 * c[..., 0] + 0.587 * c[..., 1] + 0.114 * c[..., 2]


def strip_magenta(rgba, tol=180, key=(255, 0, 255)):
    """Drop near-key pixels left on the silhouette after folding.

    The fold averages the key colour with the subject at the border, producing
    tinted fringe pixels. Measured on the 636 candidate, two pixels survive at
    (200, 30, 173): Manhattan distance 167 from the key, so a tolerance below 180
    lets them through as a visible pink speck on the ring.

    The `green < 90` guard keeps genuine magenta/pink *material* (which is rare in
    this asset set) from being erased along with the fringe.
    """
    a = np.asarray(rgba, np.uint8).copy()
    rgb = a[..., :3].astype(np.int16)
    near = np.abs(rgb - np.array(key, np.int16)).sum(2) <= tol
    fringe = near & (rgb[..., 1] < 90)
    a[fringe, 3] = 0
    return a


def limit_colours(rgba, n=8, protect_highlight=True):
    """Reduce to at most n colours by frequency, keeping the brightest cluster.

    Median cut would smear a highlight into its neighbours. Instead: take the n
    most frequent colours as the material ramp, then remap every pixel to the
    nearest of them -- except a small set of the brightest pixels, which keep a
    single shared highlight colour so the sprite does not lose its glint.
    """
    a = np.asarray(rgba, np.uint8).copy()
    mask = a[..., 3] > 0
    if not mask.any():
        return a
    px = a[mask][:, :3]
    counts = collections.Counter(map(tuple, px.tolist()))

    highlight = None
    keep_n = n
    if protect_highlight:
        lums = _lum(px.astype(float))
        bright = lums >= np.percentile(lums, 96)
        if bright.sum() >= 1:
            highlight = tuple(int(v) for v in px[bright].mean(0))
            keep_n = max(1, n - 1)

    keep = np.array([c for c, _ in counts.most_common(keep_n)], np.float32)
    if highlight is not None:
        keep = np.vstack([keep, np.array(highlight, np.float32)])

    flat = px.astype(np.float32)
    d = ((flat[:, None, :] - keep[None, :, :]) ** 2).sum(-1)
    a[mask, :3] = keep[d.argmin(1)].astype(np.uint8)
    return a


def cluster_spread(rgba):
    """Report how many colours and how far the material ranges -- for the log."""
    a = np.asarray(rgba)
    op = a[a[..., 3] > 0][:, :3]
    if not len(op):
        return dict(colours=0)
    lums = _lum(op.astype(float))
    return dict(colours=int(len(np.unique(op, axis=0))),
                lum_min=int(lums.min()), lum_max=int(lums.max()),
                lum_mean=int(lums.mean()))


def clean(rgba, colours=8, strip=True):
    """The pipeline the review asked for: de-fringe, then limit, nothing global."""
    a = strip_magenta(rgba) if strip else np.asarray(rgba, np.uint8)
    a = limit_colours(a, colours)
    return a


# ------------------------------------------------------------------ templates
# The review's first point: 1440 and 1441 share one housing and differ only by the
# central mark, but the model will not reliably preserve that mark. So the mark is
# stamped deterministically *after* generation, from the sprite's own colours, and
# the result is labelled as a template product -- not as a model output.
GLYPHS = {
    'cross': [(6, 7), (7, 7), (8, 7), (9, 7),
              (7, 6), (7, 8), (8, 6), (8, 8),
              (7, 5), (7, 9), (8, 5), (8, 9)],
    'square': [(6, 6), (7, 6), (8, 6), (9, 6),
               (6, 7), (9, 7), (6, 8), (9, 8),
               (6, 9), (7, 9), (8, 9), (9, 9)],
}


def stamp_glyph(rgba, glyph, box=(5, 5, 10, 10)):
    """Draw the mark into a central inset, using the sprite's own tones.

    The reviewer's fix request (issue #9, this round): the first version set the
    whole 6x6 inset opaque, so on three of the four images it painted 4-6 pixels
    that the model had left transparent -- eating into the shell and its holes.

    Now **alpha is never written**. The plate and the glyph only recolor pixels
    that are already opaque, so the silhouette, the interlocking rings and every
    hole survive untouched, and the result satisfies "盖章前后 alpha 逐像素一致".
    Glyph pixels that fall on a hole are skipped, which is the intended behaviour:
    the mark fills the plate, not the negative space.

    Returns (rgba, report); report['skipped'] lists the glyph cells skipped
    because they were transparent, so the caller can log the trade-off.
    """
    a = np.asarray(rgba, np.uint8).copy()
    mask = a[..., 3] > 0
    if not mask.any():
        return a, dict(plate=0, glyph=0, skipped=[], bumped=0)

    px = a[mask][:, :3].astype(float)
    lums = _lum(px)
    light = px[lums >= np.percentile(lums, 75)].mean(0).round().astype(np.uint8)
    dark = px[lums <= np.percentile(lums, 15)].mean(0).round().astype(np.uint8)

    x0, y0, x1, y1 = box
    plate = a[y0:y1 + 1, x0:x1 + 1]
    pmask = plate[..., 3] > 0                    # colour only where there is matter
    plate[pmask, :3] = light
    n_plate = int(pmask.sum())

    skipped = []
    n_glyph = 0
    for gx, gy in GLYPHS[glyph]:
        if not (x0 <= gx <= x1 and y0 <= gy <= y1):
            continue
        if a[gy, gx, 3] > 0:
            a[gy, gx, :3] = dark
            n_glyph += 1
        else:
            skipped.append((gx, gy))
    return a, dict(plate=n_plate, glyph=n_glyph, skipped=skipped, bumped=0)


def would_fill_alpha(rgba, box=(5, 5, 10, 10)):
    """How many transparent pixels the old all-opaque inset used to fill.

    Kept as the regression probe for the review's "4, 5, 6 pixels" measurement:
    run it on a saved *_clean.png to see exactly what the previous version did
    wrong, without re-running the model.
    """
    a = np.asarray(rgba, np.uint8)
    x0, y0, x1, y1 = box
    return int((a[y0:y1 + 1, x0:x1 + 1, 3] == 0).sum())

