# -*- coding: utf-8 -*-
"""list_picks.py -- the candidate table a human needs in order to pick.

The review asked for "ID / candidate number / needs_work / native-size light+dark",
chosen from the images already generated, not from a re-run. This prints the
mechanical facts for every candidate of every item in the batch, and flags the
reviewer's named shortcuts (763 c3, 908 c1, 379 c0/c1) so those can be checked
first.

  python tools/icons/engine16/list_picks.py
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
OUT = os.path.join(HERE, 'out', 'r36')

# items the reviewer singled out as better-shaped drafts to keep working from
HINTS = {(763, 3), (908, 1), (379, 0), (379, 1)}
# items the reviewer reported as defective
BAD = {667: 'leftover fragment on all four', 1100: 'fragments on all four',
       1122: 'cand3 keeps the hole but the outline has a bump'}


def main():
    import classify36 as C
    picks = json.load(open(os.path.join(OUT, 'ids36.json'), encoding='utf-8'))['picks']
    keys = [p['id'] for p in picks]

    rows = []
    for p in picks:
        uid = p['id']
        try:
            ref = C.ref_mask(uid, p['icon'])
        except Exception:                       # noqa: BLE001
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
                              holes=m['holes'], ref_holes=m['ref_holes'],
                              colours=m['colours'], coverage=m['coverage'],
                              hint=(uid, k) in HINTS, tile=a))
        rows.append(dict(uid=uid, name=p['name'], group=p['group'],
                         cands=cands, note=BAD.get(uid, '')))

    # console table
    print('%-5s %-22s %-8s %-4s %-7s %-5s %-4s %-5s %s'
          % ('id', 'name', 'group', 'cand', 'grade', 'iou', 'out', 'col', 'why'))
    for r in rows:
        for c in r['cands']:
            tag = ' <<HINT' if c['hint'] else ''
            print('%-5d %-22s %-8s %-4d %-7s %-5.2f %-4d %-5d %s%s'
                  % (r['uid'], r['name'][:22], r['group'], c['k'], c['grade'],
                     c['iou'], c['outside'], c['colours'], c['why'], tag))
        if r['note']:
            print('      note: %s' % r['note'])

    out = []
    for r in rows:
        out.append(dict(uid=r['uid'], name=r['name'], group=r['group'],
                        note=r['note'],
                        cands=[{k: v for k, v in c.items() if k != 'tile'}
                               for c in r['cands']]))
    with open(os.path.join(OUT, 'picks_table.json'), 'w', encoding='utf-8') as fh:
        json.dump(out, fh, ensure_ascii=False, indent=1)
    print('\n-> %s' % os.path.join(OUT, 'picks_table.json'))
    return 0


if __name__ == '__main__':
    sys.exit(main())
