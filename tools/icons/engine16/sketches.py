# -*- coding: utf-8 -*-
"""sketches.py -- clean 16x16 transparent sketches for the four review items.

The issue is explicit that the new engine gets *sketches*, not the original
plates: "干净 16×16 透明草图加短英文描述，不直接把带底板的原图作为输入".

So these are drawn from scratch with PIL, describing the *shape* the reviewer
asked for, and carry no pixels from the exported G2 icons:

  1440  shared metal housing (two interlocked rings, hook/clasp), 'cross' inset
  1441  the same housing, 'square' inset
  1247  short-necked open-mouthed flask, no cork, olive-green body
  1248  round-bellied flask with a cork

Only a few flat colours are used; the model is meant to add shading and texture.
"""
import numpy as np
from PIL import Image, ImageDraw

CLEAR = (0, 0, 0, 0)
STEEL = (168, 170, 176, 255)
STEEL_DARK = (108, 110, 118, 255)
STEEL_LIGHT = (214, 216, 222, 255)
GLASS = (198, 214, 224, 255)
GLASS_LIGHT = (232, 240, 246, 255)
OLIVE = (104, 132, 40, 255)
OLIVE_DARK = (72, 96, 28, 255)
CORK = (176, 132, 76, 255)
CORK_DARK = (132, 96, 52, 255)


def _canvas():
    return Image.new('RGBA', (16, 16), CLEAR)


def housing(glyph):
    """Two interlocked rings sharing one outer shell, symbol on a central inset.

    Drawn with 2-3px strokes: at 16x16 the model needs the shape to survive
    img2img at strength 0.8, so 1px details (an arc highlight, a single-pixel
    inset) are discarded. The emblem is a solid 4x4 block of contrast instead.
    """
    im = _canvas()
    d = ImageDraw.Draw(im)
    # left ring, thick
    d.ellipse([0, 3, 9, 14], outline=STEEL, width=3)
    # right ring, thick, overlapping so the pair reads as one clasped part
    d.ellipse([6, 1, 15, 12], outline=STEEL_DARK, width=3)
    # bridge where they interlock
    d.rectangle([6, 7, 9, 9], fill=STEEL)
    # central inset plate, 7x7 with a dark rim -> survives downsampling
    d.rectangle([4, 4, 11, 11], fill=STEEL_DARK)
    d.rectangle([5, 5, 10, 10], fill=STEEL_LIGHT)
    if glyph == 'cross':
        d.rectangle([7, 5, 8, 10], fill=STEEL_DARK)
        d.rectangle([5, 7, 10, 8], fill=STEEL_DARK)
    else:   # square: a hollow box, visibly different from the cross at 1x
        d.rectangle([6, 6, 9, 9], fill=STEEL_DARK)
        d.rectangle([7, 7, 8, 8], fill=STEEL_LIGHT)
    return np.asarray(im, np.uint8)


def flask_open():
    """1247: short straight neck, wide open mouth, no cork, olive body."""
    im = _canvas()
    d = ImageDraw.Draw(im)
    # mouth: light rim, dark inner so the opening is unambiguous at 1x
    d.rectangle([6, 1, 9, 2], fill=GLASS_LIGHT)
    d.point((7, 2), fill=(52, 64, 76, 255))
    d.point((8, 2), fill=(52, 64, 76, 255))
    # short neck
    d.rectangle([6, 3, 9, 5], fill=GLASS)
    d.rectangle([6, 3, 6, 5], fill=GLASS_LIGHT)
    # shoulders into a round belly
    d.polygon([(6, 5), (9, 5), (12, 9), (13, 12), (12, 14), (3, 14), (2, 12), (3, 9)],
              fill=GLASS)
    # one big olive liquid mass, flat on top
    d.rectangle([4, 9, 11, 13], fill=OLIVE)
    d.rectangle([4, 12, 11, 13], fill=OLIVE_DARK)
    # glass highlight down the left, one bright pixel only
    d.line([(4, 9), (3, 12)], fill=GLASS_LIGHT)
    d.point((4, 10), fill=GLASS_LIGHT)
    return np.asarray(im, np.uint8)


def flask_corked():
    """1248: round-bellied bottle with a cork -- the 'style anchor'."""
    im = _canvas()
    d = ImageDraw.Draw(im)
    # cork, slightly proud of the neck
    d.rectangle([6, 1, 9, 3], fill=CORK)
    d.rectangle([6, 3, 9, 3], fill=CORK_DARK)
    # neck
    d.rectangle([6, 4, 9, 5], fill=GLASS)
    # body: wider shoulders than 1247 so the two read as different vessels
    d.ellipse([2, 5, 13, 15], fill=GLASS)
    d.rectangle([2, 5, 13, 9], fill=GLASS)
    # liquid fills the lower body
    d.ellipse([3, 7, 12, 14], fill=OLIVE)
    d.rectangle([3, 7, 12, 8], fill=OLIVE)
    d.ellipse([3, 11, 12, 14], fill=OLIVE_DARK)
    # glass rim + a single bright glint
    d.arc([2, 5, 13, 15], start=150, end=250, fill=GLASS_LIGHT)
    d.point((5, 8), fill=GLASS_LIGHT)
    return np.asarray(im, np.uint8)


def helmet():
    """771: knight helmet, visor slit -- a different category from bottles/clasps."""
    im = _canvas()
    d = ImageDraw.Draw(im)
    d.ellipse([2, 2, 13, 13], fill=STEEL)
    d.rectangle([2, 8, 13, 10], fill=STEEL)
    d.rectangle([3, 6, 12, 7], fill=STEEL_DARK)      # visor slit
    d.rectangle([7, 1, 8, 4], fill=STEEL_DARK)       # crest ridge
    d.arc([2, 2, 13, 13], start=200, end=290, fill=STEEL_LIGHT)
    d.rectangle([5, 11, 10, 12], fill=STEEL_DARK)
    return np.asarray(im, np.uint8)


def ring_wood():
    """636: plain wooden ring."""
    im = _canvas()
    d = ImageDraw.Draw(im)
    d.ellipse([2, 3, 13, 14], outline=(132, 96, 52, 255), width=2)
    d.arc([2, 3, 13, 14], start=200, end=300, fill=(176, 132, 76, 255), width=1)
    return np.asarray(im, np.uint8)


def tights():
    """587: sheer dark tights -- a soft, non-metallic material."""
    im = _canvas()
    d = ImageDraw.Draw(im)
    d.polygon([(4, 2), (7, 2), (8, 6), (7, 13), (4, 14), (3, 6)], fill=(58, 56, 66, 255))
    d.polygon([(9, 2), (12, 2), (13, 6), (12, 14), (9, 13), (8, 6)],
              fill=(70, 68, 78, 255))
    d.line([(5, 4), (4, 11)], fill=(96, 94, 108, 255))
    return np.asarray(im, np.uint8)


SKETCHES = {
    # Per-item strength matters: at 0.85 this model paints its "potion bottle"
    # prior (an orange cork) over the sketch on every seed, so 1247 needs <=0.6
    # together with an explicit "no cork" in the prompt. Measured: cork pixels in
    # the top 4 rows went from 2-4 (i.e. a drawn cork) to 0 at strength 0.45-0.6.
    1440: ('a pair of interlocked steel rings, metal clasp, engraved cross emblem',
           lambda: housing('cross')),
    1441: ('a pair of interlocked steel rings, metal clasp, engraved square emblem',
           lambda: housing('square')),
    1247: ('an open-mouthed glass flask, short neck, no cork, olive green liquid',
           flask_open),
    1248: ('a round glass bottle with a cork stopper, green potion inside',
           flask_corked),
    771: ('a steel knight helmet with a visor slit', helmet),
    636: ('a plain wooden ring', ring_wood),
    587: ('a pair of sheer dark tights', tights),
}

# strength that each item needs; the default 0.85 overrides the sketch too hard
# on shapes the model has a strong prior about (bottles).
STRENGTH = {1440: 0.85, 1441: 0.85, 1247: 0.55, 1248: 0.85,
            771: 0.85, 636: 0.85, 587: 0.85}


def get(uid):
    """-> (prompt, (16,16,4) uint8 sketch)."""
    prompt, fn = SKETCHES[int(uid)]
    return prompt, _sanitise(fn())


def _sanitise(sketch):
    """Keep the sketch off the model's magenta key.

    The key is (255,0,255), and img2img echoes key-ish pixels from the input
    straight into the output: the 636 candidate kept two (200,30,173) pixels that
    came from the sketch's own anti-aliased edge, and they stayed visible after
    folding. Pulling any key-like input colour toward its grey value removes them
    at the source instead of trying to key them out afterwards.
    """
    a = np.asarray(sketch, np.uint8).copy()
    px = a[..., :3].astype(np.int16)
    keyish = (px[..., 0] > 150) & (px[..., 2] > 150) & (px[..., 1] < 110)
    if keyish.any():
        grey = px[keyish].mean(1)
        a[..., 0][keyish] = grey.astype(np.uint8)
        a[..., 1][keyish] = grey.astype(np.uint8)
        a[..., 2][keyish] = grey.astype(np.uint8)
    return a
