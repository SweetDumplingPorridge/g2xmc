# -*- coding: utf-8 -*-
"""build_input.py -- the two inputs pixy gets for one item.

One mask drives everything, so the two inputs cannot drift apart:

  mask    : full-resolution subject segmentation. The exported icons are not
            reliably alpha-cut (an audit of 127 samples found all >=95% opaque),
            so trusting their alpha is what leaked the black plate into the
            product.
  palette : median cut over subject pixels only, <=32 colours.
  guide   : the icon at 16x16 with the background transparent, so pixy does not
            paint the plate back.
"""
import json
import os

import numpy as np
from PIL import Image

import pixy
from prep_reference import subject_mask


def subject_bool(img):
    m = subject_mask(img)
    h, w = len(m), len(m[0])
    out = np.zeros((h, w), bool)
    for y in range(h):
        row = m[y]
        for x in range(w):
            if row[x]:
                out[y, x] = True
    return out


def mask16(full, size=16, keep=0.34):
    """Downsample a boolean mask, keeping a cell if enough of it is subject.

    `keep` is deliberately below 0.5: a majority vote severs thin structures
    (an ingot's rim, a ring's band) because the average inside a cell is pulled
    down by the hole it encloses. 0.34 keeps a band one cell wide while still
    rejecting a cell that is mostly empty.
    """
    h, w = full.shape
    side = max(w, h)
    pad = np.zeros((side, side), bool)
    pad[(side - h) // 2:(side - h) // 2 + h, (side - w) // 2:(side - w) // 2 + w] = full
    out = np.zeros((size, size), bool)
    for cy in range(size):
        for cx in range(size):
            y0, y1 = int(cy * side / size), int((cy + 1) * side / size)
            x0, x1 = int(cx * side / size), int((cx + 1) * side / size)
            block = pad[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)]
            out[cy, cx] = block.mean() >= keep
    return out


def crop_to_subject(full, aspect=1.0):
    """Return the square crop that contains the subject."""
    ys, xs = np.where(full)
    if not len(ys):
        return full
    y0, y1 = ys.min(), ys.max() + 1
    x0, x1 = xs.min(), xs.max() + 1
    h, w = y1 - y0, x1 - x0
    side = int(max(h, w) * 1.0) + 2          # 1px breathing room each side
    cy, cx = (y0 + y1) // 2, (x0 + x1) // 2
    sy0 = max(0, cy - side // 2)
    sx0 = max(0, cx - side // 2)
    return full[sy0:sy0 + side, sx0:sx0 + side], (sx0, sy0, side)


def build(icon_path):
    """-> (palette (<=32,3) uint8, guide (16,16,4) uint8, meta dict)."""
    src = Image.open(icon_path).convert('RGBA')
    rgb = np.asarray(src.convert('RGB'))
    full = subject_bool(src)
    h, w = full.shape

    pal = pixy.palette_from_image(src, 32, mask=full)

    # crop both RGB and mask to the subject square, then downsample
    crop, (sx0, sy0, side) = crop_to_subject(full)
    sq_rgb = np.zeros((side, side, 3), np.uint8)
    sq_mask = np.zeros((side, side), bool)
    y1, x1 = min(sy0 + side, h), min(sx0 + side, w)
    sq_rgb[:y1 - sy0, :x1 - sx0] = rgb[sy0:y1, sx0:x1]
    sq_mask[:y1 - sy0, :x1 - sx0] = full[sy0:y1, sx0:x1]

    m16 = mask16(sq_mask, 16)
    small = np.asarray(Image.fromarray(sq_rgb).resize((16, 16), Image.LANCZOS))
    guide = np.zeros((16, 16, 4), np.uint8)
    guide[..., :3] = small
    guide[..., 3] = m16.astype(np.uint8) * 255

    alpha_share = float(m16.mean())
    border = np.concatenate([m16[0, :], m16[15, :], m16[:, 0], m16[:, 15]])
    meta = dict(subject_share=round(alpha_share, 3),
                border_opaque=int(border.sum()),
                suspicious=bool(alpha_share > 0.95 or border.all()))
    return pal, guide, meta


def row_and_path(rows, uid, repo):
    row = rows[uid]
    return row, os.path.join(repo, 'export', 'icons', *row['icon'].split('/'))


def load_rows(repo):
    return {r['id']: r for r in
            (json.loads(l) for l in
             open(os.path.join(repo, 'tools', 'icons', 'prompts', 'prompts.jsonl'),
                  encoding='utf-8'))}
