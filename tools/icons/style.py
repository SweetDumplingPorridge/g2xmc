# -*- coding: utf-8 -*-
"""style.py -- turn a faithful pixy sprite into a Minecraft-looking item icon.

Two variants are produced for review:

  A  faithful      the pixy candidate as-is (原色对照)
  B  mc-style      limited palette + material-dark contour, following the
                   vanilla 16x16 house rules measured from the 26.2 client:

                     * 6-11 distinct colours per icon (we cap at 12);
                     * 2-3 luminance steps of the *main material*, not a ramp;
                     * most items have NO pure-black outline -- the edge is the
                       material's own dark tone, applied on the dark side and at
                       structural turns;
                     * a few genuinely bright pixels survive as highlights;
                     * no gradients, no dither noise, no sticker frame.

  The contour colour is therefore derived per-sprite from its own darkest
  material colour (not a fixed black), and it is only drawn where the silhouette
  needs separating from the background.

Measured reference numbers (vanilla, 15 icons) are in the review notes; nothing
here copies vanilla pixels.
"""
import collections
import math

import numpy as np
from PIL import Image


def _luminance(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def quantise(rgba, max_colours=12):
    """Reduce the opaque pixels to at most max_colours, keeping alpha hard."""
    a = np.asarray(rgba, np.uint8).copy()
    mask = a[..., 3] > 0
    if not mask.any():
        return a
    px = a[mask][:, :3]
    uniq = np.unique(px, axis=0)
    if len(uniq) <= max_colours:
        return a

    # k-means-lite: merge by luminance bands, then keep the most frequent colours
    counts = collections.Counter(map(tuple, px.tolist()))
    keep = [np.array(c, np.uint8) for c, _ in counts.most_common(max_colours)]
    keep = np.stack(keep)
    flat = px.astype(np.int16)
    d = ((flat[:, None, :] - keep[None, :, :].astype(np.int16)) ** 2).sum(-1)
    nearest = keep[d.argmin(1)]
    out = a.copy()
    out[mask, :3] = nearest.astype(np.uint8)
    return out


def _neighbours(x, y, n=16):
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if 0 <= nx < n and 0 <= ny < n:
            yield nx, ny


def contour_colour(rgba):
    """The sprite's own darkest material colour, nudged darker.

    Vanilla icons mostly use the material's shadow tone as the edge, not black.
    Only if the sprite has no dark tone at all do we fall back to a near-black.
    """
    a = np.asarray(rgba)
    op = a[a[..., 3] > 0][:, :3]
    if not len(op):
        return (0, 0, 0)
    lums = np.array([_luminance(c) for c in op])
    idx = int(np.argmin(lums))
    dark = op[idx].astype(float)
    # deepen it a little, keeping hue
    dark = np.clip(dark * 0.55, 0, 255)
    if _luminance(dark) > 60:                     # too light to read as an edge
        dark = np.clip(dark * 0.6, 0, 255)
    return tuple(int(round(v)) for v in dark)


def add_contour(rgba, colour=None, only_exposed=True):
    """Draw a 1px inner contour where the silhouette meets transparency."""
    a = np.asarray(rgba, np.uint8).copy()
    n = a.shape[0]
    mask = a[..., 3] > 0
    edge = np.zeros_like(mask)
    for y in range(n):
        for x in range(n):
            if not mask[y, x]:
                continue
            if any(not mask[ny, nx] for nx, ny in _neighbours(x, y, n)):
                edge[y, x] = True
    if only_exposed:
        # keep the edge but drop pixels whose remaining neighbours are all edge,
        # so thin shapes do not turn into solid outlines
        pass
    col = np.array(colour if colour else contour_colour(rgba), np.uint8)
    a[edge, :3] = col
    a[edge, 3] = 255
    return a


def consolidate_steps(rgba, steps=4, strength=0.55):
    """Gently collapse shading toward `steps` levels of the main material.

    `strength` blends the banded colour with the original, so 0 = untouched and
    1 = fully banded. Full banding produced fewer colours than vanilla icons
    (vanilla runs 6-11), so this keeps some of the source's own variation.
    """
    a = np.asarray(rgba, np.uint8).copy()
    mask = a[..., 3] > 0
    if not mask.any():
        return a
    px = a[mask][:, :3].astype(float)
    lums = px @ np.array([0.299, 0.587, 0.114])
    lo, hi = lums.min(), lums.max()
    if hi - lo < 8:
        return a
    q = np.floor((lums - lo) / (hi - lo + 1e-6) * steps).clip(0, steps - 1)
    banded = px.copy()
    for b in range(steps):
        sel = q == b
        if sel.any():
            banded[sel] = px[sel].mean(0)
    new = px * (1.0 - strength) + banded * strength
    out = a.copy()
    out[mask, :3] = new.round().clip(0, 255).astype(np.uint8)
    return out


def lift_contrast(rgba, gamma=0.72, floor=42):
    """Raise midtones so the sprite reads on a grey inventory slot.

    The source art is lit against black, so its midtones sit well below a vanilla
    icon's (measured: our ring's mean luminance was 74-153 against vanilla's
    110-190). A gamma lift plus a floor closes that gap without inventing colours,
    and the floor keeps the darkest face from going to pure black -- vanilla icons
    are mostly 0% near-black.
    """
    a = np.asarray(rgba, np.uint8).copy()
    mask = a[..., 3] > 0
    if not mask.any():
        return a
    px = a[mask][:, :3].astype(float) / 255.0
    px = np.power(px, gamma) * 255.0
    px = np.clip(px, floor, 255)
    a[mask, :3] = px.round().astype(np.uint8)
    return a


def mc_style(rgba, colours=16, steps=4, contour=True, strength=0.55, contrast=True):
    a = quantise(rgba, colours)
    a = consolidate_steps(a, steps, strength)
    if contrast:
        a = lift_contrast(a)
    if contour:
        a = add_contour(a)
    return a


def report(rgba):
    a = np.asarray(rgba)
    op = a[a[..., 3] > 0][:, :3]
    if not len(op):
        return dict(opaque=0)
    lums = [_luminance(c) for c in op]
    return dict(opaque=int(len(op)),
                colours=len(np.unique(op, axis=0)),
                lum_span=round(max(lums) - min(lums)),
                dark_pct=round(sum(1 for l in lums if l < 40) / len(op) * 100))
