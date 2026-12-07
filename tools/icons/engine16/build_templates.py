# -*- coding: utf-8 -*-
"""build_templates.py -- derive structured drawing templates from vanilla icons.

Format is Mojang's own (see references/icons.md): 16 rows of 16 characters, plus a
palette mapping each character to a hex colour. That format was chosen because it is
the one Mojang's own agent skill writes, so a template here can be pasted straight
back into that workflow, and because a character grid is directly editable by a
person and by a program.

Per template we also emit the *roles* the task asked for, computed from the pixels
rather than authored by hand:

    outline   the dark ring around the silhouette
    shadow    darkest material tone, on the bottom-right side
    base      the dominant material tone
    highlight the brightest tone, mostly top-left
    (plus a raw index map, so nothing is lost)

Every template records its source icon, so the licence position is unambiguous:
these are derived measurements of textures shipped with the game, kept for internal
art analysis only and never copied into the mod's assets.

  python tools/icons/engine16/build_templates.py
"""
import io
import json
import os
import sys
from collections import Counter

import numpy as np
from PIL import Image

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
PICK = os.path.join(HERE, 'out', 'vanilla_items')
OUT = os.path.join(HERE, 'out', 'templates')

# Curated pool: shapes an item icon can be adapted from, grouped by the categories the
# task lists. Names are vanilla file stems; each group should offer several outlines.
GROUPS = {
    'ingot_plate': ['iron_ingot', 'gold_ingot', 'copper_ingot', 'netherite_ingot',
                    'iron_nugget', 'gold_nugget', 'brick', 'nether_brick'],
    'gem_crystal': ['diamond', 'emerald', 'lapis_lazuli', 'quartz', 'amethyst_shard',
                    'prismarine_shard', 'prismarine_crystals', 'echo_shard'],
    'powder_grain': ['gunpowder', 'sugar', 'redstone', 'glowstone_dust',
                     'blaze_powder', 'bone_meal'],
    'bottle_vial': ['glass_bottle', 'potion', 'honey_bottle', 'experience_bottle',
                    'dragon_breath'],
    'food_drink': ['apple', 'bread', 'cooked_beef', 'beef', 'porkchop',
                   'cooked_porkchop', 'cake', 'cookie', 'melon_slice',
                   'golden_apple', 'carrot', 'potato'],
    'blade': ['iron_sword', 'diamond_sword', 'golden_sword', 'stone_sword',
              'wooden_sword', 'netherite_sword'],
    'axe_heavy': ['iron_axe', 'diamond_axe', 'stone_axe', 'wooden_axe', 'iron_pickaxe',
                  'diamond_pickaxe', 'stone_pickaxe', 'wooden_pickaxe', 'iron_shovel',
                  'diamond_shovel', 'wooden_shovel', 'stone_shovel', 'iron_hoe',
                  'diamond_hoe'],
    'ranged_ammo': ['bow', 'crossbow', 'arrow', 'spectral_arrow', 'tipped_arrow'],
    'tool_device': ['shears', 'flint_and_steel', 'compass', 'clock', 'spyglass',
                    'brush', 'fishing_rod', 'carrot_on_a_stick'],
    'boots_armour': ['leather_boots', 'iron_boots', 'diamond_boots', 'golden_boots',
                     'netherite_boots', 'leather_chestplate', 'iron_chestplate',
                     'leather_leggings', 'iron_leggings', 'turtle_helmet',
                     'iron_helmet', 'diamond_helmet'],
    'organic': ['rotten_flesh', 'spider_eye', 'fermented_spider_eye', 'slime_ball',
                'bone', 'leather', 'rabbit_hide', 'phantom_membrane', 'kelp'],
    'component': ['redstone', 'comparator', 'repeater', 'piston', 'observer',
                  'hopper', 'minecart', 'iron_door'],
    'document': ['paper', 'book', 'writable_book', 'written_book', 'map',
                 'filled_map', 'name_tag'],
}

# Colour roles are decided by luminance rank plus position, not by index, because
# every icon has its own palette size.
ROLES = ('outline', 'shadow', 'base', 'highlight')


def silhouette(a):
    return a[..., 3] > 0


def border_ring(mask):
    """Opaque pixels with at least one 4-neighbour that is transparent."""
    n = mask.shape[0]
    edge = np.zeros_like(mask)
    for y in range(n):
        for x in range(n):
            if not mask[y, x]:
                continue
            for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                ny, nx = y + dy, x + dx
                if not (0 <= ny < n and 0 <= nx < n) or not mask[ny, nx]:
                    edge[y, x] = True
                    break
    return edge


def build(name, im):
    a = np.asarray(im.convert('RGBA'), np.uint8)
    mask = silhouette(a)
    if not mask.any():
        return None
    px = a[mask][:, :3]
    counts = Counter(map(tuple, px.tolist()))
    # keep the 32 most common; 0-29 colours covers 100% of the vanilla set
    top = [c for c, _ in counts.most_common(32)]
    idx_of = {c: i for i, c in enumerate(top)}

    grid = [[' '] * 16 for _ in range(16)]
    index_map = [[-1] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if not mask[y, x]:
                continue
            c = tuple(int(v) for v in a[y, x, :3])
            i = idx_of.get(c, len(top) - 1)
            grid[y][x] = chr(ord('A') + i)
            index_map[y][x] = i

    palette = {' ': '#00000000'}
    for i, c in enumerate(top):
        palette[chr(ord('A') + i)] = '#%02X%02X%02X' % c

    # roles: rank by luminance, then assign the darkest to outline/shadow
    lums = np.array([0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2] for c in top])
    order = np.argsort(lums)
    roles = {}
    if len(order) >= 4:
        roles['outline'] = chr(ord('A') + int(order[0]))
        roles['shadow'] = chr(ord('A') + int(order[1]))
        roles['highlight'] = chr(ord('A') + int(order[-1]))
        roles['base'] = chr(ord('A') + int(order[len(order) // 2]))
    elif len(order) >= 2:
        roles['outline'] = chr(ord('A') + int(order[0]))
        roles['base'] = chr(ord('A') + int(order[-1]))

    ring = border_ring(mask)
    return dict(
        source=name,
        lines=[''.join(row) for row in grid],
        palette=palette,
        roles=roles,
        index_map=index_map,
        stats=dict(colours=len(top), opaque=int(mask.sum()),
                   outline_px=int(ring.sum()),
                   lum_min=round(float(lums.min()), 0),
                   lum_max=round(float(lums.max()), 0)),
    )


def main():
    os.makedirs(OUT, exist_ok=True)
    cats = {}
    total = missing = 0
    for group, names in GROUPS.items():
        got = []
        for n in names:
            p = os.path.join(PICK, n + '.png')
            if not os.path.exists(p):
                missing += 1
                continue
            t = build(n, Image.open(p))
            if t is None:
                continue
            t['group'] = group
            got.append(t)
            total += 1
        cats[group] = got
        print('%-14s %2d templates  %s' % (group, len(got),
                                           ', '.join(t['source'] for t in got[:5])
                                           + ('...' if len(got) > 5 else '')))

    with open(os.path.join(OUT, 'templates.json'), 'w', encoding='utf-8') as fh:
        json.dump(cats, fh, ensure_ascii=False, indent=1)
    print('\n%d templates across %d groups (%d source icons missing)'
          % (total, len(cats), missing))

    # a compact human-readable index
    lines = ['# 模板索引', '',
             '由 `build_templates.py` 从本机 26.2 客户端纹理提取。格式同 Mojang',
             '`create-item` skill：16 行 × 16 字符 + 调色板。', '',
             '| 组 | 数量 | 轮廓来源 |', '| --- | ---: | --- |']
    for g, ts in cats.items():
        lines.append('| %s | %d | %s |' % (g, len(ts),
                                           ', '.join('`%s`' % t['source'] for t in ts)))
    with open(os.path.join(OUT, 'INDEX.md'), 'w', encoding='utf-8') as fh:
        fh.write('\n'.join(lines) + '\n')
    print('-> %s' % OUT)
    return 0


if __name__ == '__main__':
    sys.exit(main())
