# -*- coding: utf-8 -*-
"""paint.py -- draw a 16x16 icon from a template plus a recolour specification.

This is the programmatic half of the workflow the task asks for. It takes one of the
102 templates (16x16 character grid + palette + role letters), and:

  * remaps the colour roles (outline / shadow / base / highlight) to a new material;
  * optionally recolours individual letters, so a two-material item (blade + grip)
    keeps its parts distinct;
  * keeps every pixel in place -- no resampling, no anti-aliasing, no new geometry.

The grid is the contract: `draw()` emits exactly 16 rows of 16 characters, so the
output is always a legal Minecraft icon and never a scaled-down illustration.

  python tools/icons/engine16/paint.py --demo
"""
import io
import json
import os
import sys

import numpy as np
from PIL import Image

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
TPL = os.path.join(HERE, 'out', 'templates', 'templates.json')


def parse_palette(palette):
    out = {}
    for ch, hx in palette.items():
        hx = hx.lstrip('#')
        if len(hx) == 8:
            out[ch] = tuple(int(hx[i:i + 2], 16) for i in (0, 2, 4, 6))
        else:
            out[ch] = tuple(int(hx[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
    return out


def render(lines, palette):
    pal = parse_palette(palette)
    a = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(lines):
        for x, ch in enumerate(row):
            a[y, x] = pal.get(ch, (0, 0, 0, 0))
    return a


def recolour(tpl, roles, extra=None):
    """-> new palette dict with the role letters repointed at `roles` colours.

    `roles` is {'outline': '#RRGGBB', 'shadow': ..., 'base': ..., 'highlight': ...}.
    `extra` maps any remaining letters to colours, for multi-part items.
    """
    palette = dict(tpl['palette'])
    for role, hexcol in (roles or {}).items():
        letter = tpl['roles'].get(role)
        if letter:
            palette[letter] = hexcol if hexcol.startswith('#') else '#' + hexcol
    for letter, hexcol in (extra or {}).items():
        palette[letter] = hexcol if hexcol.startswith('#') else '#' + hexcol
    return palette


def draw(tpl, roles=None, extra=None):
    """-> (16,16,4) uint8 array."""
    return render(tpl['lines'], recolour(tpl, roles, extra))


def lines_of(tpl, roles=None, extra=None):
    """The editable form: 16 strings, exactly as Mojang's skill expects."""
    pal = recolour(tpl, roles, extra)
    inv = {}
    for ch, hx in pal.items():
        inv.setdefault(hx.upper(), ch)
    out = []
    for row in tpl['lines']:
        out.append(''.join(ch if ch == ' ' else inv.get(pal[ch].upper(), ch)
                           for ch in row))
    return out


def demo():
    cats = json.load(open(TPL, encoding='utf-8'))
    out = os.path.join(HERE, 'out', 'paint_demo')
    os.makedirs(out, exist_ok=True)

    # three materials applied to the same blade template, to show that the geometry
    # is fixed and only the material changes
    t = next(x for x in cats['blade'] if x['source'] == 'iron_sword')
    mats = {
        'steel': {'outline': '#23262B', 'shadow': '#53585F',
                  'base': '#9AA1A8', 'highlight': '#E6ECF2'},
        'copper': {'outline': '#3A2415', 'shadow': '#8A4A21',
                   'base': '#C87A3A', 'highlight': '#F3C08A'},
        'obsidian': {'outline': '#120F1A', 'shadow': '#2A2338',
                     'base': '#4A3E63', 'highlight': '#9C86C4'},
    }
    for name, roles in mats.items():
        a = draw(t, roles)
        Image.fromarray(a).save(os.path.join(out, 'sword_%s.png' % name))
        print('%-10s -> sword_%s.png  colours=%d'
              % (name, name, len(np.unique(a[a[..., 3] > 0][:, :3], axis=0))))

    # the round-trip form is printable, so a human can hand-edit it
    ed = lines_of(t, mats['copper'])
    print('\neditable 16x16 grid (copper):')
    print('    ' + ''.join('0123456789ABCDEF'))
    for i, row in enumerate(ed):
        print('  %2d%s' % (i, row))


if __name__ == '__main__':
    demo()
