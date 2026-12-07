# -*- coding: utf-8 -*-
"""report36.py -- turn classify.json into the markdown the review asked for.

  python tools/icons/engine16/report36.py
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'out', 'r36')
GROUPS = ['装备', '消耗品', '杂物', '强化部件']


def main():
    rows = json.load(open(os.path.join(OUT, 'classify.json'), encoding='utf-8'))
    stats = json.load(open(os.path.join(OUT, 'stats.json'), encoding='utf-8'))

    lines = []
    lines.append('| 品类 | 总数 | 直用 | 需手修 | 不可用 | 手修像素 |')
    lines.append('| --- | ---: | ---: | ---: | ---: | ---: |')
    for g in GROUPS:
        s = stats[g]
        lines.append('| %s | %d | %d | %d | %d | %d |'
                     % (g, s['total'], s['直用'], s['需手修'], s['不可用'], s['manual_px']))
    tot = {k: sum(stats[g][k] for g in GROUPS) for k in ('total', '直用', '需手修', '不可用')}
    manual = sum(stats[g]['manual_px'] for g in GROUPS)
    lines.append('| **合计** | **%d** | **%d** | **%d** | **%d** | **%d** |'
                 % (tot['total'], tot['直用'], tot['需手修'], tot['不可用'], manual))

    lines.append('')
    lines.append('| ID | 品类 | 难例轴 | 判定 | 依据 | 选中的候选 | IoU | 手修像素 | 名称 |')
    lines.append('| ---: | --- | --- | --- | --- | ---: | ---: | ---: | --- |')
    for r in sorted(rows, key=lambda r: (GROUPS.index(r['group']), r['id'])):
        b = r.get('best') or {}
        lines.append('| %d | %s | %s | **%s** | %s | %s | %.2f | %d | %s |'
                     % (r['id'], r['group'], r['axis'], r['grade'], r['reason'] or '—',
                        r.get('best_index'), (b.get('iou') or 0), b.get('stray', 0), r['name']))

    # reason histogram, so the failure modes are countable rather than anecdotal
    hist = {}
    for r in rows:
        if r['grade'] == '直用':
            continue
        key = (r['reason'] or '').split('(')[0].strip()
        key = ''.join(ch for ch in key if not ch.isdigit()).strip() or 'other'
        hist.setdefault(r['grade'], {}).setdefault(key, 0)
        hist[r['grade']][key] += 1
    lines.append('')
    lines.append('失败原因分布：')
    lines.append('')
    for g in ('不可用', '需手修'):
        if g in hist:
            lines.append('- **%s**：%s' % (g, '，'.join('%s ×%d' % (k, v)
                                                    for k, v in sorted(hist[g].items()))))

    text = '\n'.join(lines)
    path = os.path.join(OUT, 'report.md')
    with open(path, 'w', encoding='utf-8') as fh:
        fh.write(text + '\n')
    print(text)
    print()
    print('-> %s' % path)
    return 0


if __name__ == '__main__':
    sys.exit(main())
