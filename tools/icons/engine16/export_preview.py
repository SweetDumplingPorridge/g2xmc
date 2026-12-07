# -*- coding: utf-8 -*-
"""export_preview.py -- stage the three baseline icons as importable item assets.

The review froze three tiles as the isolated-inventory baselines:

    379 c1   boots        (boot shaft and toe clearly separated)
    771 c0   helmet       (eye band and visor read at 1x)
    157 c0   sword/blade  (clean diagonal silhouette, useful as a gear control)

    "379 c0 只做对照" -- so 379 c0 is exported too, as the A/B partner.

This writes a drop-in resource set per item under out/preview/:

    assets/g2xmc/textures/item/<name>.png          the 16x16 sprite, copied byte for byte
    assets/g2xmc/models/item/<name>.json           a generated item model
    assets/g2xmc/items/<name>.json                 the 1.21+ item definition
    assets/g2xmc/lang/en_us.json                   a display name
    install.md                                     what to copy where

It deliberately does **not** register anything in Java and does not touch
`src/main/resources`: the reviewer noted an isolated preview namespace would be the
in-game carrier, and that needs a registration decision that belongs to the owner,
not to the art side. These files are ready for whoever makes that call.

  python tools/icons/engine16/export_preview.py
"""
import json
import os
import shutil
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
BATCH = os.path.join(REPO, 'tools', 'icons', 'out', 'pixy_r36_v1')
OUT = os.path.join(HERE, 'out', 'preview')

# (id, candidate, namespace name, display name, role)
BASELINES = [
    (379, 1, 'preview_boots_a', '归一仪式短靴 A', 'baseline'),
    (379, 0, 'preview_boots_b', '归一仪式短靴 B', 'A/B control'),
    (771, 0, 'preview_helmet', '西洋骑士头盔', 'baseline'),
    (157, 0, 'preview_blade', '落幕之刃', 'baseline'),
]


def alpha_stats(a):
    al = np.asarray(a)[..., 3]
    n = al.shape[0]
    border = np.concatenate([al[0, :], al[n - 1, :], al[:, 0], al[:, n - 1]])
    return dict(opaque=int((al > 0).sum()), size=list(al.shape[:2]),
                border=int((border > 0).sum()))


def main():
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    base = os.path.join(OUT, 'assets', 'g2xmc')
    tex = os.path.join(base, 'textures', 'item')
    mod = os.path.join(base, 'models', 'item')
    itm = os.path.join(base, 'items')
    for d in (tex, mod, itm):
        os.makedirs(d, exist_ok=True)

    lang = {}
    report = []
    for uid, k, name, display, role in BASELINES:
        src = os.path.join(BATCH, '%04d' % uid, 'candidate_%d.png' % k)
        if not os.path.exists(src):
            print('[skip] %d c%d -- no candidate file' % (uid, k))
            continue
        im = Image.open(src).convert('RGBA')
        if im.size != (16, 16):
            print('[warn] %d c%d is %s, resizing' % (uid, k, im.size))
            im = im.resize((16, 16), Image.NEAREST)
        dst = os.path.join(tex, name + '.png')
        im.save(dst)

        with open(os.path.join(mod, name + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'parent': 'minecraft:item/generated',
                       'textures': {'layer0': 'g2xmc:item/%s' % name}}, fh, indent=1)

        with open(os.path.join(itm, name + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'model': {'type': 'minecraft:model',
                                 'model': 'g2xmc:item/%s' % name}}, fh, indent=1)

        lang['item.g2xmc.%s' % name] = display
        st = alpha_stats(im)
        report.append(dict(id=uid, candidate=k, name=name, display=display,
                           role=role, alpha=st))
        print('%-18s %4d c%d  opaque %3d  border %2d  %s'
              % (name, uid, k, st['opaque'], st['border'], role))

    lang_dir = os.path.join(base, 'lang')
    os.makedirs(lang_dir, exist_ok=True)
    with open(os.path.join(lang_dir, 'en_us.json'), 'w', encoding='utf-8') as fh:
        json.dump(lang, fh, ensure_ascii=False, indent=1)

    with open(os.path.join(OUT, 'install.md'), 'w', encoding='utf-8') as fh:
        fh.write('# 隔离背包预览资源\n\n')
        fh.write('这些是**美术侧成品**，尚未注册到 mod，也未复制进 `src/main/resources`。\n\n')
        fh.write('## 复制到项目\n\n')
        fh.write('```\nassets/g2xmc/  ->  src/main/resources/assets/g2xmc/\n```\n\n')
        fh.write('## 还需要 Java 侧做的事\n\n')
        fh.write('审查建议用**独立预览命名空间**做人造载体。这需要一次注册决定'
                 '（新增物品 / 或在调试命令里临时显示），属于 mod 本体改动，'
                 '不在美术侧范围内，故此处只提供资源与命名。\n\n')
        fh.write('资源 id 与文件已一一对应，注册时直接用上面的 `name` 即可。\n')
        for r in report:
            fh.write('- `%s` — %s（%s，ID %d 候选 %d）\n'
                     % (r['name'], r['display'], r['role'], r['id'], r['candidate']))

    with open(os.path.join(OUT, 'report.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('\n-> %s' % OUT)
    return 0


if __name__ == '__main__':
    sys.exit(main())
