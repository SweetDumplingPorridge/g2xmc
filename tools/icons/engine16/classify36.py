# -*- coding: utf-8 -*-
"""classify36.py -- grade the 36-item batch into 直用 / 需手修 / 不可用.

The review asks for exactly that split, plus per-category statistics and 1x
sheets, and it warns about two things this script is built around:

  * "别默认选候选 0" -- the representative tile is chosen by score, not by index;
  * "别对所有类别直接删除小连通块（可能是有效部件）" -- a stray fragment is
    **reported as manual work**, never auto-erased, because on an item like a
    clockwork part or a boxed set the detached piece may be the point.

Grades, in order of precedence (first match wins):

  不可用  the tile itself is unusable -- full plate, closed frame, almost empty,
          or the main body is a minority of its own pixels (fragmented)
  需手修  usable after touching it up -- detached fragments, a thin main body,
          an over-large palette, or a dark item with no readable highlight
  直用    none of the above: one clean body, sane coverage, contained palette

The manual-work number is the count of opaque pixels outside the largest
component, i.e. literally the pixels someone would have to look at.

  python tools/icons/engine16/classify36.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))       # build_input lives in tools/icons
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')
OUT = os.path.join(HERE, 'out', 'r36')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 4
ZOOM = 6
GROUP_ORDER = ['装备', '消耗品', '杂物', '强化部件']


def lum(c):
    c = np.asarray(c, float)
    return 0.299 * c[..., 0] + 0.587 * c[..., 1] + 0.114 * c[..., 2]


def components(mask):
    h, w = mask.shape
    seen = np.zeros_like(mask, bool)
    comps = []
    for y in range(h):
        for x in range(w):
            if mask[y, x] and not seen[y, x]:
                stack = [(y, x)]
                seen[y, x] = True
                cur = []
                while stack:
                    cy, cx = stack.pop()
                    cur.append((cy, cx))
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
                comps.append(cur)
    comps.sort(key=len, reverse=True)
    return comps


def enclosed(mask):
    """Transparent regions that do not touch the border -- i.e. holes."""
    h, w = mask.shape
    free = ~mask
    seen = np.zeros_like(free, bool)
    out = []
    for y in range(h):
        for x in range(w):
            if free[y, x] and not seen[y, x]:
                stack = [(y, x)]
                seen[y, x] = True
                n = 0
                touches = False
                while stack:
                    cy, cx = stack.pop()
                    n += 1
                    if cy in (0, h - 1) or cx in (0, w - 1):
                        touches = True
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and free[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
                if not touches and n >= 2:
                    out.append(n)
    return sorted(out, reverse=True)


def ref_mask(uid, icon_rel):
    """The original icon's 16x16 subject mask -- what the sprite is supposed to be.

    Without this the grade can only say "one clean body", which passes a solid
    blob where the item is a ring: 1122 铜戒指 scored the maximum and still had no
    hole. The reference comes from the same `build_input` the generator uses, so
    the comparison is against exactly the guide the model was given.
    """
    import build_input
    src = os.path.join(REPO, 'export', 'icons', *icon_rel.split('/'))
    _pal, guide, _meta = build_input.build(src)
    return guide[..., 3] > 0


def measure(a, ref=None):
    mask = a[..., 3] > 0
    comps = components(mask)
    largest = len(comps[0]) if comps else 0
    edges = [mask[0], mask[-1], mask[:, 0], mask[:, -1]]
    opaque = int(mask.sum())
    px = a[mask][:, :3]
    l = lum(px.astype(float)) if opaque else np.array([0.0])
    holes = enclosed(mask)
    ref_holes = enclosed(ref) if ref is not None else []
    ref_comps = len(components(ref)) if ref is not None else None
    if ref is not None and (mask.any() or ref.any()):
        inter = int((mask & ref).sum())
        union = int((mask | ref).sum())
        iou = round(inter / union, 3) if union else 0.0
        ref_share = round(float(ref.mean()), 3)
        outside = int((mask & ~ref).sum())
    else:
        iou, ref_share, outside = None, None, 0
    return dict(
        opaque=opaque, coverage=round(opaque / 256.0, 3),
        comps=len(comps), largest=largest,
        largest_share=round(largest / opaque, 3) if opaque else 0.0,
        # "off_main" = opaque pixels outside the largest connected component.
        #
        # This is NOT a manual-work estimate, and the earlier reports were wrong to
        # call it one: it counts pieces that are supposed to be separate (a
        # two-piece clasp, a box and its lid), and it does not count a bump that is
        # fused to the main body even though that bump also needs touching up. The
        # `outside` number below is the one that tracks real extra pixels, because
        # it compares against the original silhouette.
        off_main=opaque - largest,
        full=bool(mask.all()), frame=bool(all(e.all() for e in edges)),
        border=int(sum(int(e.sum()) for e in edges)),
        colours=int(len(np.unique(px, axis=0))) if opaque else 0,
        lum_mean=round(float(l.mean()), 1), lum_max=round(float(l.max()), 1),
        holes=len(holes), holes_px=sum(holes),
        ref_holes=len(ref_holes), ref_comps=ref_comps,
        iou=iou, ref_share=ref_share, outside=outside,
    )


def score(m):
    """Prefer a clean body that also still *is* the original silhouette."""
    s = 4.0 * m['largest_share']
    s -= 1.5 * min(m['off_main'], 12) / 12.0
    s += 1.0 if 0.18 <= m['coverage'] <= 0.80 else -1.5
    s += 0.8 if m['colours'] <= 24 else -0.8
    s += 0.6 if m['lum_max'] >= 110 else -0.6
    if m['iou'] is not None:
        s += 4.0 * m['iou']                      # agreement with the original shape
    if m['ref_holes'] and not m['holes']:
        s -= 3.0                                 # a ring drawn as a solid blob
    if m['full'] or m['frame']:
        s -= 8.0
    return round(s, 3)


def grade(m, dark_item):
    """Grades are about mechanical usability, not beauty.

    `直用` means "no measurable defect that this script can see". It is not a
    silhouette acceptance: the review is explicit that "无底板" is necessary but
    not sufficient, so the sheet still has to be looked at.
    """
    if m['full'] or m['frame']:
        return '不可用', 'plate/frame'
    if m['coverage'] < 0.10:
        return '不可用', 'almost empty (%.0f%%)' % (m['coverage'] * 100)
    if m['largest_share'] < 0.55:
        return '不可用', 'main body is %.0f%% of its own pixels' % (m['largest_share'] * 100)
    if m['iou'] is not None and m['iou'] < 0.55:
        return '不可用', 'shape off the original (IoU %.2f)' % m['iou']
    if m['ref_holes'] and not m['holes']:
        return '需手修', 'original has a hole, this has none'
    # Fragment test that is fair to multi-piece items: count the candidate's pixels
    # that land where the *original* has nothing. A seven-piece scroll is fine if
    # its pieces sit where the seven reference pieces sit; an extra piece hanging
    # off the side is not, and comparing piece counts alone could not tell them
    # apart -- the review warned against deleting "小连通块" that may be real parts.
    if m['outside'] >= 3:
        return '需手修', '%d px outside the original silhouette' % m['outside']
    if m['ref_comps'] is not None and m['comps'] < m['ref_comps'] - 1:
        return '需手修', '%d pieces, original has %d' % (m['comps'], m['ref_comps'])
    if m['iou'] is not None and m['iou'] < 0.75:
        return '需手修', 'loose shape (IoU %.2f)' % m['iou']
    if m['colours'] > 24:
        return '需手修', '%d colours' % m['colours']
    if m['ref_share'] and abs(m['coverage'] - m['ref_share']) > 0.25:
        return '需手修', 'coverage %.2f vs original %.2f' % (m['coverage'], m['ref_share'])
    if dark_item and m['lum_max'] < 110:
        return '需手修', 'dark item without a readable highlight'
    return '直用', ''


def sheet(rows, path, title_gap=True):
    """rows: list of (label, [4 candidate arrays], best array)."""
    n = 16
    col = PAD + n * ZOOM
    W = PAD + 4 * col + 2 * (n + PAD) + PAD
    H = len(rows) * (PAD + n * ZOOM + PAD)
    canvas = Image.new('RGBA', (W, H), (24, 24, 28, 255))
    for i, (label, cands, best) in enumerate(rows):
        top = i * (PAD + n * ZOOM + PAD)
        for k, a in enumerate(cands):
            c = Image.new('RGBA', (n * ZOOM, n * ZOOM), DARK)
            c.alpha_composite(Image.fromarray(a).resize((n * ZOOM, n * ZOOM), Image.NEAREST))
            canvas.alpha_composite(c, (PAD + k * col, top + PAD))
        xb = PAD + 4 * col
        for j, bg in ((0, LIGHT), (1, DARK)):
            c = Image.new('RGBA', (n, n), bg)
            c.alpha_composite(Image.fromarray(best), (0, 0))
            canvas.alpha_composite(c, (xb + j * (n + PAD), top + PAD))
    canvas.save(path)
    return canvas.size


def main():
    picks = json.load(open(os.path.join(OUT, 'ids36.json'), encoding='utf-8'))['picks']
    results = []
    all_iou = []
    for p in picks:
        uid = p['id']
        d = os.path.join(BATCH, '%04d' % uid)
        try:
            ref = ref_mask(uid, p['icon'])
        except Exception as exc:                # noqa: BLE001
            print('[warn] %s ref mask: %s' % (uid, exc))
            ref = None
        cands, ms = [], []
        for k in range(4):
            fp = os.path.join(d, 'candidate_%d.png' % k)
            if not os.path.exists(fp):
                continue
            a = np.asarray(Image.open(fp).convert('RGBA'), np.uint8)
            cands.append(a)
            ms.append(measure(a, ref))
        if not cands:
            results.append(dict(**p, grade='不可用', reason='no candidates', best=None))
            continue
        all_iou.extend(m['iou'] for m in ms if m['iou'] is not None)
        scored = [dict(i=i, score=score(m), **m) for i, m in enumerate(ms)]
        best = max(scored, key=lambda r: r['score'])
        g, why = grade(best, dark_item=bool(p.get('lum', 128) < 90))
        results.append(dict(**p, grade=g, reason=why, best_index=best['i'],
                            best_score=best['score'], best=best,
                            candidates=scored))

    if all_iou:
        arr = np.array(all_iou)
        print('IoU vs original guide: n=%d min=%.2f p25=%.2f median=%.2f p75=%.2f max=%.2f'
              % (len(arr), arr.min(), np.percentile(arr, 25), np.median(arr),
                 np.percentile(arr, 75), arr.max()))

    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, 'classify.json'), 'w', encoding='utf-8') as fh:
        json.dump(results, fh, ensure_ascii=False, indent=1)

    # per-group sheets and statistics
    stats = {}
    for g in GROUP_ORDER:
        rows = []
        for r in results:
            if r['group'] != g:
                continue
            d = os.path.join(BATCH, '%04d' % r['id'])
            cands = [np.asarray(Image.open(os.path.join(d, 'candidate_%d.png' % k))
                                .convert('RGBA'), np.uint8) for k in range(4)]
            best = cands[r.get('best_index') or 0]
            rows.append((r['name'], cands, best))
        if rows:
            path = os.path.join(OUT, 'sheet_%s.png' % g)
            size = sheet(rows, path)
            print('sheet %-6s %2d rows -> %s %s' % (g, len(rows), path, size))
        sub = [r for r in results if r['group'] == g]
        stats[g] = {
            'total': len(sub),
            '直用': sum(1 for r in sub if r['grade'] == '直用'),
            '需手修': sum(1 for r in sub if r['grade'] == '需手修'),
            '不可用': sum(1 for r in sub if r['grade'] == '不可用'),
            # Two distinct counts, never merged:
            #   off_main_px -- opaque pixels outside the largest component. Counts
            #                  legitimate separate pieces, so it is NOT work time.
            #   outside_px  -- pixels beyond the original silhouette. This is the
            #                  one that measures genuinely extra pixels.
            'off_main_px': sum(r['best']['off_main'] for r in sub if r.get('best')),
            'outside_px': sum(r['best']['outside'] for r in sub if r.get('best')),
        }

    with open(os.path.join(OUT, 'stats.json'), 'w', encoding='utf-8') as fh:
        json.dump(stats, fh, ensure_ascii=False, indent=1)

    print()
    for g in GROUP_ORDER:
        s = stats[g]
        print('%-6s total=%2d  直用=%2d 需手修=%2d 不可用=%2d  块外像素=%3d  超轮廓像素=%3d'
              % (g, s['total'], s['直用'], s['需手修'], s['不可用'],
                 s['off_main_px'], s['outside_px']))
    tot = {k: sum(stats[g][k] for g in GROUP_ORDER) for k in ('total', '直用', '需手修', '不可用')}
    print('TOTAL  total=%2d  直用=%2d 需手修=%2d 不可用=%2d'
          % (tot['total'], tot['直用'], tot['需手修'], tot['不可用']))
    for r in results:
        print('%4d %-6s %-8s cand=%s score=%5.2f  %s %s'
              % (r['id'], r['group'], r['grade'],
                 r.get('best_index'), r.get('best_score', 0), r['reason'], r['name']))
    return 0


if __name__ == '__main__':
    sys.exit(main())
