# -*- coding: utf-8 -*-
"""install_preview.py -- write the generated preview icons into the mod's resources.

The preview stubs (see `dev.g2xmc.registry.PreviewItems`, decision D66) live in the
`preview:` namespace, so their assets go under `assets/preview/`, not
`assets/g2xmc/`. This script is the reproducible bridge from the icon pipeline to
the source tree; running it twice produces the same files.

  python tools/icons/engine16/install_preview.py --dest <repo>/src/main/resources

The files this script writes ARE committed -- the mod needs them to run. The
pipeline that produces them is not part of this repository's runtime, so the
generated source directory is located via `G2_PREVIEW_GEN`, defaulting to
`out/preview/assets/g2xmc` beside this file. Re-running is only necessary when the
icons are regenerated.
"""
import argparse
import json
import os
import shutil
import sys

GEN = os.environ.get(
    'G2_PREVIEW_GEN',
    os.path.join(os.path.dirname(os.path.abspath(__file__)), 'out', 'preview',
                 'assets', 'g2xmc'))

# item name -> (display name, provenance)
ITEMS = {
    'preview_boots_a': ('归一仪式短靴 A', 'baseline 379 c1'),
    'preview_boots_b': ('归一仪式短靴 B', 'A/B control 379 c0'),
    'preview_helmet': ('西洋骑士头盔', 'baseline 771 c0'),
    'preview_blade': ('落幕之刃', 'baseline 157 c0'),
}
NAMESPACE = 'preview'


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--dest', required=True,
                    help='path to src/main/resources of the target checkout')
    ap.add_argument('--dry-run', action='store_true')
    args = ap.parse_args()

    root = os.path.join(args.dest, 'assets', NAMESPACE)
    dirs = {k: os.path.join(root, k) for k in
            ('textures/item', 'models/item', 'items', 'lang')}

    written = []

    def put(path, data=None, copy_from=None):
        if not args.dry_run:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            if copy_from:
                shutil.copyfile(copy_from, path)
            else:
                with open(path, 'w', encoding='utf-8') as fh:
                    json.dump(data, fh, ensure_ascii=False, indent=1)
                    fh.write('\n')
        written.append(path.replace(args.dest, '<resources>'))

    lang = {}
    for name, (display, provenance) in ITEMS.items():
        src = os.path.join(GEN, 'textures', 'item', name + '.png')
        if not os.path.exists(src):
            raise SystemExit('missing generated icon: %s' % src)
        put(os.path.join(dirs['textures/item'], name + '.png'), copy_from=src)
        put(os.path.join(dirs['models/item'], name + '.json'),
            data={'parent': 'minecraft:item/generated',
                  'textures': {'layer0': '%s:item/%s' % (NAMESPACE, name)}})
        put(os.path.join(dirs['items'], name + '.json'),
            data={'model': {'type': 'minecraft:model',
                            'model': '%s:item/%s' % (NAMESPACE, name)}})
        lang['item.%s.%s' % (NAMESPACE, name)] = display
        print('%-18s %-22s %s' % (name, display, provenance))

    put(os.path.join(dirs['lang'], 'en_us.json'), data=lang)

    print('\n%d files %s' % (len(written),
                             'would be written' if args.dry_run else 'written'))
    for path in written:
        print('  %s' % path)
    return 0


if __name__ == '__main__':
    sys.exit(main())
