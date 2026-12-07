# -*- coding: utf-8 -*-
"""dossier.py -- one tall sheet per item: prompt, name, flavour text, and sprites.

The review asked to see the input prompt beside the item's own copy and the result,
so a reader can tell whether a bad sprite came from a bad prompt, a bad translation,
or the model. Each block is:

    row 1   the 16x16 candidates at 6x, side by side
    row 2   NAME / rarity / tier
    row 3   the flavour text (the item's own copy, not the prompt)
    row 4   the exact prompt sent to the model
    row 5   the English noun the name resolved to, and where it came from

Chinese is drawn with a real font; if none is found it falls back to ASCII-only
labels rather than rendering boxes.

  python tools/icons/engine16/dossier.py --items 29:pixy,128:pixy,667:pixy --out ...
"""
import argparse
import io
import json
import os
import sys
import textwrap

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, '..'))

import text_only                                     # noqa: E402

TABLES = os.path.join(REPO, 'tools', 'gameplay', 'decoded', 'item_tables.json')
R36 = os.path.join(HERE, 'out', 'r36')
ENG = os.path.join(HERE, 'out')
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')

SOURCES = {
    'pixy': lambda uid, k: os.path.join(BATCH, '%04d' % uid, 'candidate_%d.png' % k),
    'textreal': lambda uid, k: os.path.join(ENG, 'textreal', '%04d' % uid,
                                            'candidate_%d.png' % k),
    'free': lambda uid, k: os.path.join(ENG, 'free_smoke', '%04d' % uid,
                                        'candidate_%d.png' % k),
}

BG = (24, 24, 28, 255)
PANEL = (38, 38, 44, 255)
SLOT = (58, 58, 63, 255)
WHITE = (232, 232, 238, 255)
GREY = (165, 165, 175, 255)
DIM = (125, 125, 138, 255)
ACCENT = (120, 190, 255, 255)
WARN = (240, 180, 90, 255)


def font(sz, bold=False):
    names = ('msyhbd.ttc', 'msyh.ttc', 'simhei.ttf') if bold else ('msyh.ttc',
                                                                  'simhei.ttf')
    for n in names:
        for root in (r'C:\Windows\Fonts', ''):
            p = os.path.join(root, n) if root else n
            try:
                return ImageFont.truetype(p, sz)
            except Exception:                    # noqa: BLE001
                continue
    return ImageFont.load_default()


def wrap(draw, text, fnt, width):
    """Greedy wrap that works for Chinese (no spaces) as well as English.

    Newlines and stray whitespace are normalised first: the source copy contains
    them, and `textlength` raises on anything it considers multiline.
    """
    text = ' '.join(str(text).replace('\r', ' ').replace('\n', ' ').split())
    if not text:
        return ['']
    lines, cur = [], ''
    for ch in text:
        trial = cur + ch
        if draw.textlength(trial, font=fnt) > width and cur:
            lines.append(cur)
            cur = ch
        else:
            cur = trial
    if cur:
        lines.append(cur)
    return lines


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--items', required=True,
                    help='comma list of uid:source, e.g. 29:pixy,128:textreal')
    ap.add_argument('--out', required=True)
    ap.add_argument('--zoom', type=int, default=6)
    ap.add_argument('--width', type=int, default=1180)
    args = ap.parse_args()

    tables = json.load(open(TABLES, encoding='utf-8'))
    by_gid = {}
    for tbl in ('equipment', 'use', 'misc', 'upgrade_mods'):
        for r in tables[tbl]:
            by_gid[r['global_id']] = (tbl, r)

    picks = {p['id']: p for p in json.load(
        open(os.path.join(R36, 'ids36.json'), encoding='utf-8'))['picks']}

    f_name, f_body, f_prompt, f_meta = font(19, True), font(15), font(13), font(12)
    z = args.zoom
    pw = 16 * z
    pad = 14

    blocks = []
    for spec in [s for s in args.items.split(',') if s.strip()]:
        uid_s, _, src = spec.partition(':')
        uid = int(uid_s)
        src = src or 'pixy'
        tbl, r = by_gid[uid]
        group = picks.get(uid, {}).get('group', '杂物')
        prompt, info = text_only.compose(r['name'], tbl, r, group)

        folder = SOURCES[src]
        tiles = []
        for k in range(4):
            p = folder(uid, k)
            if os.path.exists(p):
                tiles.append((k, p))
        blocks.append(dict(uid=uid, src=src, tbl=tbl, r=r, prompt=prompt,
                           info=info, tiles=tiles))

    # measure heights first
    probe = Image.new('RGBA', (args.width, 100), BG)
    dp = ImageDraw.Draw(probe)
    inner = args.width - pad * 4
    for b in blocks:
        b['_flav'] = wrap(dp, str(b['r'].get('flavour', '')).strip(), f_body, inner)
        b['_type'] = wrap(dp, str(b['r'].get('type_text', '')).strip(), f_body, inner)
        b['_prompt'] = wrap(dp, b['prompt'], f_prompt, inner)
        b['_h'] = (pad + pw + pad
                   + 30
                   + len(b['_flav']) * 21 + 8
                   + 6 + len(b['_type']) * 20 + 14
                   + 45 + len(b['_prompt']) * 18 + pad)

    H = pad + sum(b['_h'] for b in blocks) + pad
    img = Image.new('RGBA', (args.width, H), BG)
    d = ImageDraw.Draw(img)

    y = pad
    for b in blocks:
        r, info = b['r'], b['info']
        panel_h = b['_h']
        d.rectangle([pad // 2, y, args.width - pad // 2, y + panel_h - 6], fill=PANEL)

        # row 1: sprites
        x = pad
        for k, p in b['tiles']:
            cell = Image.new('RGBA', (pw, pw), SLOT)
            cell.alpha_composite(Image.open(p).convert('RGBA').resize(
                (pw, pw), Image.NEAREST), (0, 0))
            img.alpha_composite(cell, (x, y + pad))
            d.text((x + 2, y + pad + pw + 1), 'c%d' % k, fill=DIM, font=f_meta)
            x += pw + 8

        # tags to the right of the sprites
        tx = x + 10
        d.text((tx, y + pad), '#%d  %s' % (b['uid'], info['tier']),
               fill=ACCENT, font=f_name)
        d.text((tx, y + pad + 26), '%s / %s   source: %s'
               % (b['tbl'], b['r'].get('rarity_enum', ''), b['src']),
               fill=GREY, font=f_meta)
        d.text((tx, y + pad + 44), 'noun: %s   (%s)'
               % (info['noun'], info['noun_from']), fill=GREY, font=f_meta)

        # row 2: name
        yy = y + pad + pw + 22
        d.text((pad, yy), str(r['name']), fill=WHITE, font=f_name)
        yy += 30

        # row 3: flavour
        d.text((pad, yy), '专属简介', fill=WARN, font=f_meta)
        yy += 20
        for line in b['_flav']:
            d.text((pad, yy), line, fill=GREY, font=f_body)
            yy += 21
        yy += 8

        # row 4: type text
        d.text((pad, yy), '类型描述', fill=WARN, font=f_meta)
        yy += 20
        for line in b['_type']:
            d.text((pad, yy), line, fill=DIM, font=f_body)
            yy += 20
        yy += 12

        # row 5: prompt
        d.text((pad, yy), 'PROMPT', fill=ACCENT, font=f_meta)
        yy += 18
        yy += 4
        d.rectangle([pad, yy - 2, args.width - pad, yy + len(b['_prompt']) * 18 + 4],
                    outline=(70, 70, 80, 255))
        for line in b['_prompt']:
            d.text((pad + 6, yy), line, fill=(200, 205, 215, 255), font=f_prompt)
            yy += 18

        y += panel_h

    img.save(args.out)
    print('%d blocks -> %s %s' % (len(blocks), args.out, img.size))


if __name__ == '__main__':
    main()
