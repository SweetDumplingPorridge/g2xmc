# -*- coding: utf-8 -*-
"""show_candidates.py -- grade all 144 candidates, not just the chosen one.

Review (issue #9, this round): "当前是先按分数选一张再评级。我按当前规则复算了 36 行
实际候选指标：1424 的 0、595 的 0、4 的 3、40 的 0、379 的 0/1/2 均能过脚本门槛，但
脚本没选中它们。请展示每张的机械分级，再由人挑款."

So every candidate gets its own mechanical grade, and the sheet marks which ones are
eligible for a human to pick. "Eligible" is deliberately loose (it passes the
numerical gates); it is not a quality ranking and not a visual pass.

  python tools/icons/engine16/show_candidates.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')
OUT = os.path.join(HERE, 'out', 'r36')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 3
ZOOM = 5


def main():
    import classify36 as C
    picks = json.load(open(os.path.join(OUT, 'ids36.json'), encoding='utf-8'))['picks']
    old = {r['id']: r for r in
           json.load(open(os.path.join(OUT, 'classify.json'), encoding='utf-8'))}

    rows = []
    for p in picks:
        uid = p['id']
        try:
            ref = C.ref_mask(uid, p['icon'])
        except Exception:                        # noqa: BLE001
            ref = None
        cands = []
        for k in range(4):
            fp = os.path.join(BATCH, '%04d' % uid, 'candidate_%d.png' % k)
            if not os.path.exists(fp):
                continue
            a = np.asarray(Image.open(fp).convert('RGBA'), np.uint8)
            m = C.measure(a, ref)
            g, why = C.grade(m, dark_item=bool(p.get('lum', 128) < 90))
            cands.append(dict(k=k, grade=g, reason=why, score=C.score(m),
                              iou=m['iou'], outside=m['outside'], comps=m['comps'],
                              ref_comps=m['ref_comps'], colours=m['colours'],
                              tile=a))
        rows.append(dict(uid=uid, name=p['name'], group=p['group'], cands=cands,
                         old_best=old.get(uid, {}).get('best_index')))

    # sheet: one row per item, four candidates, each tinted by grade
    col = PAD + 16 * ZOOM
    H = len(rows) * (PAD + 16 * ZOOM + PAD)
    W = PAD + 4 * col + PAD
    canvas = Image.new('RGBA', (W, H), (24, 24, 28, 255))
    tint = {'直用': (60, 140, 70, 90), '需手修': (190, 150, 40, 90),
            '不可用': (190, 60, 60, 90)}
    for i, r in enumerate(rows):
        top = i * (PAD + 16 * ZOOM + PAD)
        for k, c in enumerate(r['cands']):
            x = PAD + k * col
            bg = Image.new('RGBA', (16 * ZOOM, 16 * ZOOM), DARK)
            bg.alpha_composite(Image.fromarray(c['tile']).resize(
                (16 * ZOOM, 16 * ZOOM), Image.NEAREST))
            canvas.alpha_composite(bg, (x, top + PAD))
            bar = Image.new('RGBA', (16 * ZOOM, 3), tint[c['grade']])
            canvas.alpha_composite(bar, (x, top + PAD))
            if r['old_best'] is not None and c['k'] == r['old_best']:
                mark = Image.new('RGBA', (4, 4), (255, 255, 255, 230))
                canvas.alpha_composite(mark, (x + 16 * ZOOM - 5, top + PAD + 1))
    path = os.path.join(OUT, 'candidates_all.png')
    canvas.save(path)

    # eligibility table
    out = {}
    for r in rows:
        elig = [c['k'] for c in r['cands'] if c['grade'] == '直用']
        out[str(r['uid'])] = dict(name=r['name'], group=r['group'],
                                  old_best=r['old_best'], eligible=elig,
                                  candidates=[{k: v for k, v in c.items() if k != 'tile'}
                                              for c in r['cands']])
        print('%4d %-24s old_best=%s eligible=%s' % (r['uid'], r['name'],
                                                     r['old_best'], elig))
        for c in r['cands']:
            print('      cand%d %-6s score=%5.2f iou=%.2f outside=%2d comps=%d/%s col=%2d %s'
                  % (c['k'], c['grade'], c['score'], c['iou'] or 0, c['outside'],
                     c['comps'], c['ref_comps'], c['colours'], c['reason']))

    with open(os.path.join(OUT, 'candidates_all.json'), 'w', encoding='utf-8') as fh:
        json.dump(out, fh, ensure_ascii=False, indent=1)
    n_elig = sum(1 for v in out.values() if v['eligible'])
    print()
    print('items with >=1 eligible candidate: %d / %d' % (n_elig, len(out)))
    print('sheet -> %s' % path)
    return 0


if __name__ == '__main__':
    sys.exit(main())
