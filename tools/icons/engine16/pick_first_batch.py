# -*- coding: utf-8 -*-
"""pick_first_batch.py -- choose 8-12 items for the first in-game acceptance round.

The review asks for exactly this, from the candidates that already exist:

  "下一步从现有图里选 8-12 件，给出 ID／候选号／是否要修，以及原尺寸明暗底，
   作为首批游戏内验收候选；这一轮不需要再生 36 张或跑 1,516 件。"

Selection rules, in order:

  * the reviewer's own shortlist (763 c3, 908 c1, 379 c0/c1) starts the list --
    those were named as better-shaped drafts;
  * then the mechanically cleanest candidates (直用 with outside==0 and high IoU),
    spread across groups so the batch is not all one slot;
  * anything the reviewer called defective (667, 1100, 1122) is listed separately
    as *not* first-batch, not quietly dropped.

Output: a table (ID, candidate, needs_work, why) plus a native-resolution sheet
with light and dark slots, which is what goes to the in-game check.
"""
import json
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')
OUT = os.path.join(HERE, 'out', 'first_batch')
LIGHT = (198, 198, 198, 255)
DARK = (55, 55, 60, 255)
PAD = 4
ZOOM = 6

# named by the reviewer as better-shaped drafts to continue from
REVIEWER_HINTS = [(763, 3), (908, 1), (379, 0), (379, 1)]
# named by the reviewer as defective -- listed, not used
DEFECTIVE = {667: '左边留有小残块（四版都有）',
             1100: '四版全碎成色块',
             1122: '候选 3 保住内孔，但外轮廓有凸点'}
TARGET = 10
# One candidate per item in the first batch. The three 771 tiles are not
# byte-identical (108-155 px differ) but they share a silhouette and only vary in
# material, so shipping three would spend three slots on one item and tell the
# reviewer nothing new about the pipeline. 379 keeps two because the reviewer asked
# for both.
PER_ITEM = {379: 2}
PER_ITEM_DEFAULT = 1


def main():
    import classify36 as C
    picks = json.load(open(os.path.join(HERE, 'out', 'r36', 'ids36.json'),
                           encoding='utf-8'))['picks']
    by_id = {p['id']: p for p in picks}

    # grade every candidate of every item, once
    graded = {}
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
            cands.append(dict(k=k, grade=g, why=why, iou=m['iou'] or 0.0,
                              outside=m['outside'], off_main=m['off_main'],
                              colours=m['colours'], tile=a, name=p['name'],
                              group=p['group']))
        graded[uid] = cands

    chosen = []

    def add(uid, k, reason):
        for c in graded.get(uid, []):
            if c['k'] == k:
                chosen.append(dict(uid=uid, k=k, name=c['name'], group=c['group'],
                                   grade=c['grade'], why=c['why'], iou=c['iou'],
                                   outside=c['outside'], colours=c['colours'],
                                   reason=reason, tile=c['tile']))
                return True
        return False

    # 1. the reviewer's shortlist
    for uid, k in REVIEWER_HINTS:
        add(uid, k, 'reviewer shortlist')

    # 2. cleanest remaining, spread across groups and one-per-item
    used_groups, used_items = {}, {}
    for c in chosen:
        used_groups[c['group']] = used_groups.get(c['group'], 0) + 1
        used_items[c['uid']] = used_items.get(c['uid'], 0) + 1
    pool = []
    for uid, cands in graded.items():
        if uid in DEFECTIVE:
            continue
        for c in cands:
            if c['grade'] != '直用':
                continue
            pool.append((uid, c))
    pool.sort(key=lambda uc: (-uc[1]['iou'], uc[1]['outside'], -uc[1]['colours']))
    for uid, c in pool:
        if len(chosen) >= TARGET:
            break
        if any(x['uid'] == uid and x['k'] == c['k'] for x in chosen):
            continue
        cap = PER_ITEM.get(uid, PER_ITEM_DEFAULT)
        if used_items.get(uid, 0) >= cap:
            continue
        g = c['group']
        if used_groups.get(g, 0) >= 4:           # keep the batch varied
            continue
        add(uid, c['k'], 'cleanest (IoU %.2f, outside %d)' % (c['iou'], c['outside']))
        used_groups[g] = used_groups.get(g, 0) + 1
        used_items[uid] = used_items.get(uid, 0) + 1

    # ---- native-resolution sheet: light | dark per pick, no zoom ----
    cols = len(chosen)
    W = PAD + cols * (16 * 2 + PAD * 2) + PAD
    H = PAD + 16 + PAD
    canvas = Image.new('RGBA', (W, H), (24, 24, 28, 255))
    for i, c in enumerate(chosen):
        x = PAD + i * (16 * 2 + PAD * 2)
        for j, bg in ((0, LIGHT), (1, DARK)):
            cell = Image.new('RGBA', (16, 16), bg)
            cell.alpha_composite(Image.fromarray(c['tile']), (0, 0))
            canvas.alpha_composite(cell, (x + j * (16 + PAD), PAD))
    os.makedirs(OUT, exist_ok=True)
    canvas.save(os.path.join(OUT, 'first_batch_1x.png'))

    # same picks, enlarged for inspection
    ZW = PAD + cols * (16 * ZOOM + PAD) + PAD
    ZH = PAD + 16 * ZOOM + PAD
    zoom = Image.new('RGBA', (ZW, ZH), (24, 24, 28, 255))
    for i, c in enumerate(chosen):
        x = PAD + i * (16 * ZOOM + PAD)
        bg = Image.new('RGBA', (16 * ZOOM, 16 * ZOOM), DARK)
        bg.alpha_composite(Image.fromarray(c['tile']).resize(
            (16 * ZOOM, 16 * ZOOM), Image.NEAREST))
        zoom.alpha_composite(bg, (x, PAD))
    zoom.save(os.path.join(OUT, 'first_batch_6x.png'))

    rep = []
    print('%-5s %-4s %-8s %-6s %-4s %-5s %-4s %s'
          % ('id', 'cand', 'group', 'grade', 'iou', 'out', 'col', 'name'))
    for c in chosen:
        needs = '否' if c['grade'] == '直用' and c['outside'] == 0 else '是'
        print('%-5d %-4d %-8s %-6s %-4.2f %-5d %-4d %s  [needs_work=%s]'
              % (c['uid'], c['k'], c['group'], c['grade'], c['iou'],
                 c['outside'], c['colours'], c['name'][:20], needs))
        rep.append({k: v for k, v in c.items() if k != 'tile'} | {'needs_work': needs})
    for uid, why in DEFECTIVE.items():
        print('%-5d %-4s %-8s excluded -- %s' % (uid, '-', by_id[uid]['group'], why))

    with open(os.path.join(OUT, 'first_batch.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(chosen=rep, excluded=DEFECTIVE), fh, ensure_ascii=False,
                  indent=1)
    print('\n%d picks -> %s' % (len(chosen), OUT))
    return 0


if __name__ == '__main__':
    sys.exit(main())
