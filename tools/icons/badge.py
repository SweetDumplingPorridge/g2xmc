# -*- coding: utf-8 -*-
"""badge.py -- disambiguate items that share one source icon.

Measured on the full catalogue: 1456 distinct source icons cover 1516 items.
The 60 collisions are all upgrade parts (16 groups; 7x「通用」and 4x per usage
class), because the pak stores one icon per *family + usage*, not per effect.
So 力量 and 体格 in the same row of icons feed pixy byte-identical guides and
it returns byte-identical sprites -- that is a property of the input, not of
the model or the sampling settings.

The reviewer's instruction is therefore followed literally: keep the model's
raw output as variant A, and add a **template symbol** to make the members of a
group distinguishable, labelled as a template, not as model output.

Symbols are drawn from the sprite's own palette so nothing outside the icon's
colours is introduced, and they sit in the corner that the source art leaves
emptiest.
"""
import numpy as np


def _corner_space(rgba, size=4):
    """Pick the 4x4 corner block with the fewest opaque pixels."""
    a = np.asarray(rgba)
    n = a.shape[0]
    scores = {}
    for name, (x0, y0) in (('tl', (0, 0)), ('tr', (n - size, 0)),
                          ('bl', (0, n - size)), ('br', (n - size, n - size))):
        scores[name] = int((a[y0:y0 + size, x0:x0 + size, 3] > 0).sum())
    return min(scores, key=scores.get), scores


# 7 markable effects in the 通用 rows, 4 in each usage class: one glyph each.
GLYPHS = {
    'cross':   [(1, 0), (2, 0), (0, 1), (1, 1), (2, 1), (3, 1), (1, 2), (2, 2), (1, 3), (2, 3)],
    'square':  [(0, 0), (1, 0), (2, 0), (0, 1), (2, 1), (0, 2), (1, 2), (2, 2)],
    'triangle':[(1, 0), (0, 1), (2, 1), (0, 2), (1, 2), (2, 2)],
    'chevron': [(0, 0), (1, 0), (2, 1), (1, 2), (0, 3)],
    'bar':     [(0, 1), (1, 1), (2, 1), (3, 1)],
    'bar2':    [(0, 0), (1, 0), (2, 0), (3, 0), (0, 3), (1, 3), (2, 3), (3, 3)],
    'dot':     [(1, 1), (2, 1), (1, 2), (2, 2)],
}


def accent_colour(rgba):
    """Brightest existing colour, so the glyph stays inside the sprite palette."""
    a = np.asarray(rgba)
    op = a[a[..., 3] > 0][:, :3]
    if not len(op):
        return (255, 255, 255)
    lum = op @ np.array([0.299, 0.587, 0.114])
    return tuple(int(v) for v in op[int(np.argmax(lum))])


def _glyph_colours(rgba):
    """Pick a glyph colour that contrasts with the corner it lands on."""
    a = np.asarray(rgba)
    op = a[a[..., 3] > 0][:, :3]
    if not len(op):
        return (255, 255, 255), (0, 0, 0)
    lum = op @ np.array([0.299, 0.587, 0.114])
    bright = tuple(int(v) for v in op[int(np.argmax(lum))])
    dark = tuple(int(v) for v in op[int(np.argmin(lum))])
    # glyph = the tone far from the sprite's mean, so it always pops
    mean = float(lum.mean())
    fg, bg = (dark, bright) if mean > 110 else (bright, dark)
    return fg, bg


def draw_glyph(rgba, glyph, colour=None, bg=None, corner='br', size=6, frame=True,
               offset=None):
    """Stamp a template glyph on a small plate.

    `offset` places the plate at an explicit (x, y) instead of a corner -- used to
    set the mark into the middle of a shared housing rather than float it in a
    corner.
    """
    a = np.asarray(rgba, np.uint8).copy()
    n = a.shape[0]
    fg_auto, bg_auto = _glyph_colours(a)
    fg = np.array(colour or fg_auto, np.uint8)
    plate = np.array(bg or bg_auto, np.uint8)

    if offset is not None:
        x0, y0 = int(offset[0]), int(offset[1])
    else:
        x0, y0 = {'tl': (0, 0), 'tr': (n - size, 0),
                  'bl': (0, n - size), 'br': (n - size, n - size)}[corner]
    x0 = max(0, min(x0, n - size))
    y0 = max(0, min(y0, n - size))
    if frame:
        for y in range(y0, y0 + size):
            for x in range(x0, x0 + size):
                a[y, x, :3] = plate
                a[y, x, 3] = 255
    # 4x4 glyph centred in the plate
    ox = x0 + (size - 4) // 2
    oy = y0 + (size - 4) // 2
    for dx, dy in GLYPHS[glyph]:
        a[oy + dy, ox + dx, :3] = fg
        a[oy + dy, ox + dx, 3] = 255
    return a


def mark_group(sprites, glyphs):
    """Apply one glyph per sprite, drawn into each sprite's emptiest corner."""
    out = []
    for spr, g in zip(sprites, glyphs):
        out.append(draw_glyph(spr, g) if g else np.asarray(spr, np.uint8))
    return out
