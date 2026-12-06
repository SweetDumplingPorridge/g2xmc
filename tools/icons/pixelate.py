# -*- coding: utf-8 -*-
"""pixelate.py -- reduce a candidate to a crisp 16x16 sprite.

Why this shape of the algorithm
-------------------------------
Two naive approaches both fail on this data:

* thresholding alpha after a resize keeps the grey plate and smears the edge;
* colour-keying the plate on the candidate also eats the subject, because the
  glove is grey-brown and the plate is mid-grey (coverage fell from 64% to 32%
  and dozens of speckles appeared).

What works: take the **silhouette from the reference** (that is the form
reference the issue tells us to keep) and the **colours from the candidate**
(that is the restyle the model produced). Neither copies pixels: the output
colour of every cell comes from the generated image.

Steps:
  1. reference 16x16 -> alpha mask (form);
  2. candidate -> per-cell colour, sampling the cell's core with a median;
  3. combine, limit the palette, drop cells with no neighbour.
"""
import collections

from PIL import Image


def cut_plate(img, tol=18):
    """Alpha out a flat plate colour. Kept for inputs that really are flat."""
    rgb = img.convert('RGB')
    w, h = rgb.size
    px = rgb.load()
    corner = [px[0, 0], px[w - 1, 0], px[0, h - 1], px[w - 1, h - 1]]
    bg = max(set(corner), key=corner.count)
    out = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    dp = out.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            if abs(r - bg[0]) + abs(g - bg[1]) + abs(b - bg[2]) <= tol * 3:
                continue
            dp[x, y] = (r, g, b, 255)
    return out


def reference_silhouette(ref_path, size=16, alpha_cut=110, bg_tol=40):
    """16x16 subject mask from the original icon.

    The exported icons are **not reliably alpha-cut**: an audit of 127 samples
    found every one of them >=95% opaque (124 have a binary alpha whose 0s are
    only the corners, 3 are graded). Trusting that alpha is exactly how the
    plate leaked into the product -- the mask came out 256/256 opaque, pixy
    faithfully painted the plate, and the delivered PNG was fully opaque.

    So alpha is only used when it plausibly describes a cut-out (coverage
    strictly inside 2%..95%). Otherwise the subject is segmented: flood-fill the
    near-black plate in from the border, keep the largest blob.
    """
    from prep_reference import subject_mask

    img = Image.open(ref_path).convert('RGBA')
    alpha = img.getchannel('A')
    a = np.asarray(alpha)
    coverage = float((a > 0).mean())

    if 0.02 < coverage < 0.95:
        mask_src = alpha.point(lambda v: 255 if v >= alpha_cut else 0)
    else:
        mask = subject_mask(img, tol=bg_tol)
        w, h = img.size
        mask_src = Image.new('L', (w, h), 0)
        px = mask_src.load()
        for y in range(h):
            for x in range(w):
                if mask[y][x]:
                    px[x, y] = 255
    bbox = mask_src.getbbox()
    if bbox:
        mask_src = mask_src.crop(bbox)
    w, h = mask_src.size
    side = max(w, h)
    canvas = Image.new('L', (side, side), 0)
    canvas.paste(mask_src, ((side - w) // 2, (side - h) // 2))
    # nearest keeps a binary mask binary; LANCZOS smears it and every cell then
    # passes the threshold, which is how a 51% mask became 100%
    small = canvas.resize((size, size), Image.NEAREST)
    return small.point(lambda v: 255 if v >= 128 else 0)


def cell_colours(candidate, grid=16, cell_in_grid=16):
    """Median-ish colour per cell of the generated image.

    `cell_in_grid` tells how many grid squares fit across the candidate, so the
    sampling window matches the generated layout (the model draws the 16-cell
    grid across the whole canvas).
    """
    rgb = candidate.convert('RGB')
    side = rgb.size[0]
    px = rgb.load()
    cell = side / cell_in_grid
    out = []
    for cy in range(cell_in_grid):
        row = []
        for cx in range(cell_in_grid):
            x0, y0 = int(round(cx * cell)), int(round(cy * cell))
            x1, y1 = int(round((cx + 1) * cell)), int(round((cy + 1) * cell))
            votes = collections.Counter()
            # sample the core of the cell, away from the seams
            mx = max(1, (x1 - x0) // 4)
            my = max(1, (y1 - y0) // 4)
            for y in range(y0 + my, max(y0 + my, y1 - my)):
                for x in range(x0 + mx, max(x0 + mx, x1 - mx)):
                    votes[px[x, y]] += 1
            row.append(votes.most_common(1)[0][0] if votes else None)
        out.append(row)
    return out


def compose(mask, colours_grid, size=16, grid=16):
    """Paint the candidate colours through the reference silhouette."""
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    scale = grid / size
    for y in range(size):
        for x in range(size):
            if mask.getpixel((x, y)) == 0:
                continue
            gx, gy = int(x * scale), int(y * scale)
            c = colours_grid[gy][gx] if gy < len(colours_grid) and gx < len(colours_grid[gy]) else None
            if c:
                out.putpixel((x, y), c + (255,))
    return out


def limit_palette(img, colours):
    used = set(p[:3] for p in img.getdata() if p[3] > 0)
    if len(used) <= colours:
        return img
    alpha = img.getchannel('A')
    q = img.convert('RGB').quantize(colors=colours, method=Image.MEDIANCUT,
                                    dither=Image.NONE).convert('RGBA')
    q.putalpha(alpha)
    return q


def despeckle(img):
    out = img.copy()
    n = out.size[0]
    for y in range(n):
        for x in range(n):
            if out.getpixel((x, y))[3] == 0:
                continue
            k = sum(1 for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))
                    if 0 <= nx < n and 0 <= ny < n and out.getpixel((nx, ny))[3] > 0)
            if k == 0:
                out.putpixel((x, y), (0, 0, 0, 0))
    return out


def report(img):
    n = img.size[0]
    px = [img.getpixel((x, y)) for y in range(n) for x in range(n)]
    opaque = [p for p in px if p[3] > 0]
    border_clear = all(img.getpixel((x, y))[3] == 0 for x in range(n) for y in (0, n - 1)) \
        and all(img.getpixel((x, y))[3] == 0 for y in range(n) for x in (0, n - 1))
    stray = sum(1 for y in range(n) for x in range(n)
                if img.getpixel((x, y))[3] > 0 and
                sum(1 for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1))
                    if 0 <= nx < n and 0 <= ny < n and img.getpixel((nx, ny))[3] > 0) <= 1)
    return dict(opaque=len(opaque),
                coverage='%.0f%%' % (len(opaque) / (n * n) * 100),
                colours=len(set(p[:3] for p in opaque)),
                border_clear=border_clear, stray=stray)


def whole_pipeline(candidate_path, ref_path, colours=20, grid=16):
    mask = reference_silhouette(ref_path, 16)
    grid_colours = cell_colours(Image.open(candidate_path), grid=16, cell_in_grid=grid)
    spr = compose(mask, grid_colours, 16, grid)
    spr = despeckle(limit_palette(spr, colours))
    return spr
