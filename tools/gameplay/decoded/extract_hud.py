# -*- coding: utf-8 -*-
"""extract_hud.py -- unpack the HUD widget blueprints from the shipping pak.

Only the widget blueprints are taken, and only their JSON conversion is kept: the
.uasset/.uexp pair is deleted after conversion. No textures, fonts or scripts are
copied anywhere.

  python tools/gameplay/decoded/extract_hud.py
  python tools/gameplay/decoded/hud_report.py      # -> hud_out/

Requires repak 0.2.3 and UAssetGUI 1.1.0 (see docs/ENVIRONMENT.md).
"""
import argparse
import io
import json
import os
import shutil
import subprocess
import sys

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_PAK = (r'D:\G2Depart_ModVersion\G2Depart_v1.0.52\G2_depart\Content\Paks'
               r'\G2_depart-WindowsNoEditor.pak')
DEFAULT_REPAK = r'D:\G2Depart_ModVersion\tools\repak-v0.2.3\repak.exe'
DEFAULT_UAG = r'D:\G2Depart_ModVersion\tools\UAssetGUI-v1.1.0\UAssetGUI.exe'

BASE = 'G2_depart/Content/'
# The HUD and its sibling widgets, as found in the pak listing. Anything not under
# these paths is not part of the HUD.
TARGETS = [
    'TD_Dynamic_Crosshair/HUD/HUD_player_main',
    'TD_Dynamic_Crosshair/UI_HUD/UI_HUD_back_enemy_child',
    'TD_Dynamic_Crosshair/UI_ECO_sys/CD_player_box/UI_CD_player_bar',
    'TD_Dynamic_Crosshair/UI_ECO_sys/CD_player_box/UI_CD_player_main',
    'TD_Dynamic_Crosshair/UI_main_screen/W_overall_UI',
    'TD_Dynamic_Crosshair/UI_main_screen/W_UI_main_right',
    'TD_Dynamic_Crosshair/UI_main_screen/W_Crosshair',
    'TD_Dynamic_Crosshair/W_crosshair_type',
    'TD_Dynamic_Crosshair/HUD_AI/HUD_AI_HP',
    'TD_Dynamic_Crosshair/HUD_AI/HUD_other_player_HP',
    'TD_Dynamic_Crosshair/UI_boss_HP/UI_boss_info',
]


def get(repak, pak, path, dst):
    with open(dst, 'wb') as fh:
        r = subprocess.run([repak, 'get', pak, path], stdout=fh,
                           stderr=subprocess.PIPE, timeout=900)
    return r.returncode == 0 and os.path.getsize(dst) > 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--pak', default=os.environ.get('G2_PAK', DEFAULT_PAK))
    ap.add_argument('--repak', default=os.environ.get('G2_REPAK', DEFAULT_REPAK))
    ap.add_argument('--uassetgui', default=os.environ.get('G2_UASSETGUI', DEFAULT_UAG))
    ap.add_argument('--out', default=os.path.join(HERE, 'hud_pack'))
    args = ap.parse_args()

    ok = 0
    for rel in TARGETS:
        stem = BASE + rel
        name = os.path.basename(rel)
        sub = os.path.join(args.out, name)
        os.makedirs(sub, exist_ok=True)
        js = os.path.join(sub, name + '.json')
        if os.path.exists(js):
            print('%-28s cached' % name)
            ok += 1
            continue
        ua = os.path.join(sub, name + '.uasset')
        ue = os.path.join(sub, name + '.uexp')
        if not get(args.repak, args.pak, stem + '.uasset', ua):
            print('%-28s MISSING in pak' % name)
            continue
        get(args.repak, args.pak, stem + '.uexp', ue)
        subprocess.run([args.uassetgui, 'tojson', ua, js, 'VER_UE4_27'],
                       capture_output=True, timeout=900)
        if not os.path.exists(js):
            print('%-28s tojson failed' % name)
            continue
        d = json.load(open(js, encoding='utf-8'))
        objs = [e.get('ObjectName', '') for e in (d.get('Exports') or [])]
        kind = ('widget' if any('WidgetTree' in o for o in objs)
                else 'actor' if any('SimpleConstructionScript' in o for o in objs)
                else 'other')
        print('%-28s %-7s exports=%d size=%d'
              % (name, kind, len(objs), os.path.getsize(js)))
        for p in (ua, ue):
            try:
                os.remove(p)
            except OSError:
                pass
        ok += 1

    print('\n%d / %d converted -> %s' % (ok, len(TARGETS), args.out))
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
