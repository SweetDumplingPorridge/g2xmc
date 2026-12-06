# -*- coding: utf-8 -*-
"""build_input.py -- the two inputs pixy gets for one item.

Shared by run_batch.py and the review scripts so they cannot drift apart.

Exported icons are fully opaque (the pak decode kept the background), so both
inputs must be built from a subject mask:

  palette : median cut over subject pixels only. Including the vignette burned
            up to 15 of 32 slots on shades of black and the model then painted
            with them.
  guide   : the icon at 16x16 with the background set transparent. Feeding the
            black plate makes pixy reproduce the plate.
"""
import json
import os

import numpy as np
from PIL import Image

import pixy
from pixelate import reference_silhouette


def mask16(icon_path):
    return np.asarray(reference_silhouette(icon_path, 16))


def build(icon_path):
    """-> (palette (<=32,3) uint8, guide (16,16,4) uint8)."""
    from prep_reference import subject_mask

    src = Image.open(icon_path).convert('RGBA')
    w, h = src.size

    # full-resolution subject mask (flood-fill background, largest blob)
    mask = subject_mask(src)
    full = np.zeros((h, w), bool)
    for y in range(h):
        row = mask[y]
        for x in range(w):
            if row[x]:
                full[y, x] = True

    # palette from subject pixels at full resolution
    pal = pixy.palette_from_image(src, 32, mask=full)

    # guide: 16x16 colours, with the downsampled mask as alpha
    m16 = np.asarray(reference_silhouette(icon_path, 16))
    small = np.asarray(src.resize((16, 16), Image.LANCZOS).convert('RGB'))
    guide = np.zeros((16, 16, 4), np.uint8)
    guide[..., :3] = small
    guide[..., 3] = m16
    return pal, guide


def row_and_path(rows, uid, repo):
    row = rows[uid]
    return row, os.path.join(repo, 'export', 'icons', *row['icon'].split('/'))


def load_rows(repo):
    return {r['id']: r for r in
            (json.loads(l) for l in
             open(os.path.join(repo, 'tools', 'icons', 'prompts', 'prompts.jsonl'),
                  encoding='utf-8'))}
