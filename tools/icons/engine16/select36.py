# -*- coding: utf-8 -*-
"""select36.py -- pick the 36 items the review asked for, by measuring the icons.

The review (issue #9) asks for "36 个不同 ID、每件 4 张，覆盖装备、消耗品、杂物和强化件，
优先包含复杂轮廓、暗色物件、同图不同义、原本就有独立小部件的难例".

The first version of this script keyed those axes off the catalogue text and the
slot name, which was wrong in two visible ways:

  * "dark" matched the *slot-wide* type description, so every 手部 item looked
    dark -- the axis was really selecting one slot;
  * "complex" matched the slot, so 涂装 counted as complex even though a spray
    icon is a flat colour swatch.

So the axes are measured from the icon itself now, on the same 16x16 grid pixy
sees: subject segmentation against the median border colour, then connected
components, bounding-box fill and mean luminance.

  parts    the subject already has 2+ connected pieces (an item with a separate
           pommel, a box plus its lid) -- the model must keep them, and any
           fragment it adds is hard to tell from a real one
  dark     mean subject luminance below 90/255 -- the failure mode 587 showed
  complex  one piece but a low bounding-box fill, i.e. a thin or branched
           silhouette rather than a blob
  shared   source resource shared with another item (60 upgrade parts, duplicate
           names) -- image guidance cannot separate them
  plain    none of the above, kept so the sample is not all edge cases

Diversity is enforced with a per-slot cap, so the 36 do not collapse into one
slot the way the first attempt did.

  python tools/icons/engine16/select36.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
PROMPTS = os.path.join(REPO, 'tools', 'icons', 'prompts', 'prompts.jsonl')
ICON_MAP = os.path.join(REPO, 'export', 'icons', 'icon_map.json')
ICONS = os.path.join(REPO, 'export', 'icons')
OUT = os.path.join(HERE, 'out', 'r36')

QUOTA = {'装备': 18, '消耗品': 4, '杂物': 8, '强化部件': 6}
WANT = {'shared': 6, 'parts': 6, 'dark': 6, 'complex': 6, 'plain': 6}
SUB_CAP = 3
SUB_CAP_OVERRIDE = {'强化部件': 6}   # one slot, but it is its own group with a quota of 6
FLAT_SUB = {'涂装'}          # a spray icon is a colour swatch; cap it hard
FLAT_CAP = 2


def components(mask):
    h, w = mask.shape
    seen = np.zeros_like(mask, bool)
    sizes = []
    for y in range(h):
        for x in range(w):
            if mask[y, x] and not seen[y, x]:
                stack = [(y, x)]
                seen[y, x] = True
                n = 0
                while stack:
                    cy, cx = stack.pop()
                    n += 1
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
                sizes.append(n)
    return sorted(sizes, reverse=True)


def metrics(path):
    """Cheap 16x16 subject metrics -- for *selection* only, not acceptance."""
    im = Image.open(path).convert('RGB')
    a = np.asarray(im.resize((16, 16), Image.LANCZOS), np.float32)
    border = np.concatenate([a[0], a[15], a[:, 0], a[:, 15]])
    bg = np.median(border, axis=0)
    mask = np.abs(a - bg).sum(-1) > 60
    if mask.sum() < 4:
        mask = np.ones((16, 16), bool)
    comps = components(mask)
    ys, xs = np.where(mask)
    box = (ys.max() - ys.min() + 1) * (xs.max() - xs.min() + 1)
    lum = 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]
    return dict(comps=len(comps),
                big=int(comps[0]) if comps else 0,
                second=int(comps[1]) if len(comps) > 1 else 0,
                fill=round(float(mask.sum()) / max(1, box), 3),
                lum=round(float(lum[mask].mean()), 1),
                opaque=int(mask.sum()))


def group_of(row):
    if row['category'] == '装备':
        return '装备'
    if row['category'] == '消耗品':
        return '消耗品'
    if str(row.get('sub', '')).find('强化部件') >= 0:
        return '强化部件'
    return '杂物'


def main():
    rows = [json.loads(l) for l in open(PROMPTS, encoding='utf-8')]
    icons = json.load(open(ICON_MAP, encoding='utf-8'))

    by_res = {}
    for uid, meta in icons.items():
        by_res.setdefault(meta.get('file', meta.get('png', '')), []).append(int(uid))
    shared = {uid for g in by_res.values() if len(g) > 1 for uid in g}

    for row in rows:
        path = os.path.join(ICONS, *row['icon'].split('/'))
        try:
            row.update(metrics(path))
        except Exception as exc:                    # noqa: BLE001
            print('[warn] %s: %s' % (row['id'], exc))
            row.update(dict(comps=1, big=0, second=0, fill=1.0, lum=128.0,
                            opaque=256))

    def axes(row):
        got = []
        if row['id'] in shared:
            got.append('shared')
        # "parts" means the item really is built from several pieces, so the
        # *second* component has to be a meaningful share of the subject -- the
        # largest one is trivially ~1.0 and would select every icon. The earlier
        # version of this test used `big`, which selected nothing meaningful and
        # did not match what the report claimed.
        if row['comps'] >= 2 and row['second'] / max(1, row['opaque']) >= 0.12:
            got.append('parts')
        if row['lum'] < 90:
            got.append('dark')
        if row['comps'] == 1 and row['fill'] < 0.62:
            got.append('complex')
        return got or ['plain']

    for row in rows:
        row['_axes'] = axes(row)
        row['_group'] = group_of(row)

    picked = []
    seen = set()
    group_used = {g: 0 for g in QUOTA}
    sub_used = {}
    counts = {k: 0 for k in WANT}

    def sub_cap(sub):
        if sub in FLAT_SUB:
            return FLAT_CAP
        return SUB_CAP_OVERRIDE.get(sub, SUB_CAP)

    def take(row, axis):
        g, sub = row['_group'], row.get('sub', '')
        if row['id'] in seen or group_used[g] >= QUOTA[g]:
            return False
        if sub_used.get(sub, 0) >= sub_cap(sub):
            return False
        picked.append(dict(id=row['id'], name=row['name'], category=row['category'],
                           sub=sub, group=g, axis=axis, icon=row['icon'],
                           comps=row['comps'], fill=row['fill'], lum=row['lum']))
        seen.add(row['id'])
        group_used[g] += 1
        sub_used[sub] = sub_used.get(sub, 0) + 1
        counts[axis] += 1
        return True

    # hardest axes first; within an axis prefer the most extreme instance and a
    # slot that has not been used yet, so the 36 stay spread out
    order = {'shared': lambda r: -r['comps'],
             'parts': lambda r: -(r['second'] / max(1, r['opaque'])),
             'dark': lambda r: r['lum'],
             'complex': lambda r: r['fill'],
             'plain': lambda r: 0}
    for axis in ('shared', 'parts', 'dark', 'complex', 'plain'):
        if counts[axis] >= WANT[axis]:
            continue
        pool = [r for r in rows if axis in r['_axes'] and r['id'] not in seen]
        pool.sort(key=lambda r: (sub_used.get(r.get('sub', ''), 0), order[axis](r)))
        for row in pool:
            if counts[axis] >= WANT[axis]:
                break
            take(row, axis)

    # top up to 36 from anything left, still respecting the caps
    for row in rows:
        if len(picked) >= 36:
            break
        take(row, row['_axes'][0])

    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, 'ids36.json')
    with open(path, 'w', encoding='utf-8') as fh:
        json.dump(dict(count=len(picked), picks=picked, axes=counts,
                       groups={g: group_used[g] for g in QUOTA},
                       subs={k: v for k, v in sorted(sub_used.items())}),
                  fh, ensure_ascii=False, indent=1)

    print('picked %d ids -> %s' % (len(picked), path))
    print('groups: %s' % {g: group_used[g] for g in QUOTA})
    print('axes:   %s' % counts)
    print('slots:  %s' % {k: v for k, v in sorted(sub_used.items())})
    for p in picked:
        print('%4d %-6s %-12s %-8s comps=%d fill=%.2f lum=%3.0f %s'
              % (p['id'], p['group'], p['sub'][:12], p['axis'], p['comps'],
                 p['fill'], p['lum'], p['name']))
    return 0 if len(picked) == 36 else 1


if __name__ == '__main__':
    sys.exit(main())
