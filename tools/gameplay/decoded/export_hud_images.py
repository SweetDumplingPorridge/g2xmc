# -*- coding: utf-8 -*-
"""export_hud_images.py -- pull the HUD character silhouettes and time icons as PNG.

Resolved from the widget assets rather than guessed:
    Image_player_profile  -> RoboBars/Textures/new/01_aya/Player_profile_aya
    Image_time / _anim    -> RoboBars/Textures/new/Misc/UI_time/T_time_001

Siblings found by the same folder pattern: six character profiles and twelve time
icons. All are PF_B8G8R8A8 and decode with the repo's existing texture code.

Output layout (under out/, local only -- nothing is uploaded):
    original/<name>.png        decoded at native size, alpha preserved
    pixel/<name>_32.png        provisional nearest-neighbour pixelation
    index.json                 source asset path, version, mapping, sizes

The pixelated set is labelled provisional because the target size is a design
decision, not something recoverable from the asset.
"""
import argparse
import io
import json
import os
import struct
import subprocess
import sys

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
sys.path.insert(0, os.path.join(REPO, 'tools', 'gameplay'))
import decode_item_icons as DIC                     # noqa: E402

PAK = (r'D:\G2Depart_ModVersion\G2Depart_v1.0.52\G2_depart\Content\Paks'
       r'\G2_depart-WindowsNoEditor.pak')
REPAK = r'D:\G2Depart_ModVersion\tools\repak-v0.2.3\repak.exe'
BASE = 'G2_depart/Content/'
OUT = os.path.join(HERE, 'hud_images')

PROFILES = {
    'aya': ('01_aya', 'Player_profile_aya'),
    'mmj': ('02_MMJ', 'Player_profile_mmj'),
    'nue': ('03_nue', 'Player_profile_nue'),
    'yuk': ('04_yuk', 'Player_profile_yuk'),
    'ten': ('05_ten', 'Player_profile_ten'),
    'ris': ('06_ris', 'Player_profile_ris'),
}
TIMES = ['T_time_%03d' % i for i in range(1, 13)]
# The 12 time icons are the Earthly Branches, each with a baked label. Read from the
# images (time_labels_zoom.png), not guessed:
TIME_MAP = {
    '001': ('子', '午夜'), '002': ('丑', '深夜'), '003': ('寅', '凌晨'),
    '004': ('卯', '拂晓'), '005': ('辰', '清晨'), '006': ('巳', '晌午'),
    '007': ('午', '正午'), '008': ('未', '下午'), '009': ('申', '傍晚'),
    '010': ('酉', '逢魔'), '011': ('戌', '入夜'), '012': ('亥', '夜晚'),
}
# Fonts referenced by the HUD text, resolved from the widget imports. No font file is
# copied: two are unconfirmed, and the confirmed ones are third-party.
FONTS = {
    'Text-time': dict(font='CORNERSTONE_Font', typeface='Default', size=12,
                      package='/Game/RoboBars/Font/CORNERSTONE_Font',
                      license='unconfirmed', copy=False),
    'Text-time_2': dict(font='Barlow_Condensed', typeface='Barlow_Condensed_Bold',
                        size=12, package='/Game/CompShooterHUD/Fonts/Barlow_Condensed',
                        license='SIL Open Font License 1.1 (Barlow, J. Tribby)',
                        copy=False),
    'Text-shield_angle': dict(font='CORNERSTONE_Font', typeface='Default', size=12,
                              package='/Game/RoboBars/Font/CORNERSTONE_Font',
                              license='unconfirmed', copy=False),
    'Text-shield_angle2': dict(font='Barlow_Condensed',
                               typeface='Barlow_Condensed_Bold', size=10,
                               package='/Game/CompShooterHUD/Fonts/Barlow_Condensed',
                               license='SIL Open Font License 1.1 (Barlow, J. Tribby)',
                               copy=False),
}
# folder for the Misc copies proves these are the HUD variants
PROFILE_SRC = 'RoboBars/Textures/new/{folder}/{name}'
TIME_SRC = 'RoboBars/Textures/new/Misc/UI_time/{name}'

PIXEL_SIZE = 32


def get(rel, dst):
    with open(dst, 'wb') as fh:
        r = subprocess.run([REPAK, 'get', PAK, BASE + rel], stdout=fh,
                           stderr=subprocess.PIPE, timeout=900)
    return r.returncode == 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', default=OUT)
    ap.add_argument('--pixel-size', type=int, default=PIXEL_SIZE)
    args = ap.parse_args()

    for sub in ('original', 'pixel', '_tmp'):
        os.makedirs(os.path.join(args.out, sub), exist_ok=True)

    index = {'pak_version': 'G2Depart v1.0.52 / pak v11',
             'source_widget': 'TD_Dynamic_Crosshair/UI_main_screen/W_UI_main_right',
             'binding': {
                 'Image_player_profile': 'RoboBars/Textures/new/01_aya/Player_profile_aya',
                 'Image_time': 'RoboBars/Textures/new/Misc/UI_time/T_time_001',
                 'Image_time_anim': 'RoboBars/Textures/new/Misc/UI_time/T_time_001',
             },
             'fonts': FONTS,
             'items': [], 'provisional_pixel_size': args.pixel_size}

    jobs = []
    for key, (folder, name) in PROFILES.items():
        jobs.append(('character', key, PROFILE_SRC.format(folder=folder, name=name),
                     name))
    for name in TIMES:
        jobs.append(('time', name.replace('T_time_', ''), TIME_SRC.format(name=name),
                     name))

    for kind, key, rel, name in jobs:
        ua = os.path.join(args.out, '_tmp', name + '.uasset')
        ue = os.path.join(args.out, '_tmp', name + '.uexp')
        if not get(rel + '.uasset', ua):
            print('[miss] %s' % rel)
            continue
        get(rel + '.uexp', ue)

        info = DIC.parse_icon(ue)
        if not info:
            print('[fail] %s: no supported pixel format' % name)
            continue
        im = DIC.to_image(info)

        src_png = os.path.join(args.out, 'original', name + '.png')
        im.save(src_png)
        px = im.resize((args.pixel_size, args.pixel_size), 0)  # 0 = NEAREST
        px.save(os.path.join(args.out, 'pixel',
                             '%s_%d.png' % (name, args.pixel_size)))

        alpha = im.getchannel('A')
        lo, hi = alpha.getextrema()
        rec = dict(
            kind=kind, key=key, asset=name, pak_path=BASE + rel,
            width=info['w'], height=info['h'], format=info['fmt'],
            alpha_range=[lo, hi],
            original='original/%s.png' % name,
            pixel='pixel/%s_%d.png' % (name, args.pixel_size))
        if kind == 'time':
            branch, label = TIME_MAP.get(key, (None, None))
            rec['branch'] = branch
            rec['label'] = label
        index['items'].append(rec)
        extra = ''
        if kind == 'time':
            extra = '  %s / %s' % TIME_MAP.get(key, ('', ''))
        print('[ok] %-8s %-22s %dx%d %-12s alpha=%s%s'
              % (kind, name, info['w'], info['h'], info['fmt'], (lo, hi), extra))
        for p in (ua, ue):
            try:
                os.remove(p)
            except OSError:
                pass

    with open(os.path.join(args.out, 'index.json'), 'w', encoding='utf-8') as fh:
        json.dump(index, fh, ensure_ascii=False, indent=1)
    print('\n%d images -> %s' % (len(index['items']), args.out))
    return 0


if __name__ == '__main__':
    sys.exit(main())
