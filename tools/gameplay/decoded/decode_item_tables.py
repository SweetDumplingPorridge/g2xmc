#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""decode_item_tables.py -- decode every original G2 Depart item table that the
catalogue export needs, straight from the shipping pak.

Why this exists
---------------
`decode_equipment.py` decodes `table_EQ_info`, the *runtime* equipment row
table. That table is a dead end for descriptions, suit ownership and prices:

  item_text_13      null on all 1516 rows
  item_suit_type_162 -1  on all 1516 rows
  item_price_*     0    on all rows

The *build* tables under `item_sys/01_equipment/build_data` and
`item_sys/02_use`, `03_Misc` carry the real values. This script decodes those,
plus the suit/affix/price tables, into one JSON so the export step never has to
touch the pak again.

Sources (read-only, from the pak below):
  item_sys/01_equipment/table_EQ_info/table_EQ_info            runtime rows (1516)
  item_sys/01_equipment/build_data/table_equipment_info        real equipment rows (666)
  item_sys/01_equipment/build_data/table_equipment_random_step affix grant rules (6)
  item_sys/02_use/build_data/table_use_info                    consumables (105)
  item_sys/03_Misc/build_data/table_Misc_info                  misc items (669)
  item_sys/03_Misc/EQ_equip_upgrade_mod/table_UG_mod           upgrade mods (76)
  item_sys/00_suit_sys/table_EQ_suit_info                      suit definitions (75)
  item_sys/00_suit_sys/table_EQ_suit_info_show                 suit display text (75)
  item_sys/0A_price/table_price_info                           price per rarity tier (6)
  item_sys/01_equipment/data/table_gain_type_data              affix dictionary (55)
  item_sys/01_equipment/data/table_gain_type_random            affix roll ranges (220)

Output: tools/gameplay/decoded/item_tables.json  (committed; no pak needed later)

Tools required (paths configurable, see --help):
  repak 0.2.3        https://github.com/trumank/repak
  UAssetGUI 1.1.0    (tojson VER_UE4_27)

Usage:
  python tools/gameplay/decoded/decode_item_tables.py \
      --pak  "D:/G2Depart_ModVersion/G2Depart_v1.0.52/G2_depart/Content/Paks/G2_depart-WindowsNoEditor.pak" \
      --repak "D:/G2Depart_ModVersion/tools/repak-v0.2.3/repak.exe" \
      --uassetgui "D:/G2Depart_ModVersion/tools/UAssetGUI-v1.1.0/UAssetGUI.exe"

If every path is already in G2_PAK / G2_REPAK / G2_UASSETGUI, no arguments are
needed. Standard library only.
"""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_OUT = os.path.join(HERE, 'item_tables.json')

BASE = 'G2_depart/Content/player_character_BP/00_char_bp/item_sys'
ASSETS = [
    ('eq_runtime',    f'{BASE}/01_equipment/table_EQ_info/table_EQ_info'),
    ('equipment',     f'{BASE}/01_equipment/build_data/table_equipment_info'),
    ('random_step',   f'{BASE}/01_equipment/build_data/table_equipment_random_step'),
    ('use',           f'{BASE}/02_use/build_data/table_use_info'),
    ('misc',          f'{BASE}/03_Misc/build_data/table_Misc_info'),
    ('ug',            f'{BASE}/03_Misc/EQ_equip_upgrade_mod/table_UG_mod'),
    ('suits',         f'{BASE}/00_suit_sys/table_EQ_suit_info'),
    ('suits_show',    f'{BASE}/00_suit_sys/table_EQ_suit_info_show'),
    ('price',         f'{BASE}/0A_price/table_price_info'),
    ('gain_types',    f'{BASE}/01_equipment/data/table_gain_type_data'),
    ('gain_random',   f'{BASE}/01_equipment/data/table_gain_type_random'),
]

HASH32 = re.compile(r'_[0-9A-F]{32}$')


def strip_hash(name):
    return HASH32.sub('', name)


def run(cmd):
    proc = subprocess.run(cmd, capture_output=True)
    if proc.returncode != 0:
        raise RuntimeError('command failed (%d): %s\n%s' % (
            proc.returncode, ' '.join(cmd), proc.stderr.decode('utf-8', 'replace')[:800]))
    return proc.stdout


def extract(pak, repak, workdir):
    """Pull every needed .uasset/.uexp out of the pak into workdir."""
    for key, path in ASSETS:
        for ext in ('.uasset', '.uexp'):
            dest = os.path.join(workdir, key + ext)
            data = run([repak, 'get', pak, path + ext])
            with open(dest, 'wb') as fh:
                fh.write(data)
    return workdir


def to_json(uassetgui, workdir):
    out = {}
    for key, _ in ASSETS:
        src = os.path.join(workdir, key + '.uasset')
        dst = os.path.join(workdir, key + '.json')
        run([uassetgui, 'tojson', src, dst, 'VER_UE4_27'])
        with open(dst, encoding='utf-8') as fh:
            out[key] = json.load(fh)
    return out


# ---------------------------------------------------------------- row helpers
def rows(asset):
    return asset['Exports'][0]['Table']['Data']


def prop(row, name):
    for p in row['Value']:
        if strip_hash(p['Name']) == name:
            return p
    return None


def val(row, name):
    p = prop(row, name)
    return p.get('Value') if p else None


def enum_suffix(row, name):
    p = prop(row, name)
    if not p:
        return None
    ev = p.get('EnumValue') or ''
    return ev.split('::')[-1] if ev else None


def enum_value(row, name):
    """Enum stored value (ordinal) — the ground truth; the NewEnumeratorN suffix is not."""
    p = prop(row, name)
    return p.get('Value') if p else None


def map_pairs(node):
    """MapPropertyData.Value is a list of [keyProperty, valueProperty] pairs."""
    out = []
    for pair in ((node or {}).get('Value') or []):
        if isinstance(pair, list) and len(pair) == 2:
            out.append((pair[0], pair[1]))
    return out


def text(row, name):
    v = val(row, name)
    if not v:
        return ''
    return str(v).replace('\r\n', '\n').replace('\r', '\n').strip()


# ---------------------------------------------------------------- decoders
def decode_equipment(asset):
    out = []
    for r in rows(asset):
        out.append(dict(
            global_id=val(r, 'item_ID_state_103'),
            name=text(r, 'item_name_5'),
            slot_enum=enum_suffix(r, 'item_class_self_EQ_12'),
            rarity_enum=enum_suffix(r, 'item_LV_24'),
            level_need=val(r, 'item_LV_need_15'),
            money_rate=val(r, 'item_price_money_rate_19'),
            bullet_rate=val(r, 'item_price_bullet_rate_21'),
            type_text=text(r, 'item_text_30'),
            flavour=text(r, 'item_chat_31'),
            suit_id=val(r, 'item_suit_type_104'),
            icon=val(r, 'item_icon_92'),
        ))
    return out


def decode_use(asset, kind):
    out = []
    for r in rows(asset):
        out.append(dict(
            global_id=val(r, 'item_index_state_2'),
            name=text(r, 'item_name_14'),
            kind_enum=enum_suffix(r, kind),
            rarity_enum=enum_suffix(r, 'item_LV_24'),
            price_money=val(r, 'item_price_money_34'),
            price_bullet=val(r, 'item_price_bullet_35'),
            type_text=text(r, 'item_text_19'),
            flavour=text(r, 'item_chat_22'),
            icon=val(r, 'item_icon_27'),
        ))
    return out


def decode_ug(asset):
    out = []
    for r in rows(asset):
        out.append(dict(
            global_id=val(r, 'item_ID_state_28'),
            name=text(r, 'item_name_36'),
            rarity_enum=enum_suffix(r, 'item_LV_31'),
            price_money=val(r, 'item_price_money_40'),
            price_bullet=val(r, 'item_price_bullet_42'),
            type_text=text(r, 'item_text_35'),
            flavour=text(r, 'item_chat_34'),
            usage_enum=enum_suffix(r, 'EQ_UG_mod_enable_use_equip_class_55'),
            icon=val(r, 'item_icon_46'),
        ))
    return out


def decode_random_step(asset):
    out = []
    for r in rows(asset):
        out.append(dict(
            rarity_enum=enum_suffix(r, 'item_LV_4'),
            level_need_min=val(r, 'item_LV_need_min_19'),
            level_need_max=val(r, 'item_LV_need_max_10'),
            gain_class_min=val(r, 'random_state_gain_class_min_30'),
            gain_class_max=val(r, 'random_state_gain_class_max_31'),
            gain_value_min=val(r, 'random_state_gain_value_min_26'),
            gain_value_max=val(r, 'random_state_gain_value_max_27'),
            type_class_min=val(r, 'random_state_type_class_min_34'),
            type_class_max=val(r, 'random_state_type_class_max_35'),
            upgrade_max=val(r, 'item_upgrade_max_37'),
        ))
    return out


def decode_suits(asset, show_asset):
    show_by_id = {val(r, 'suit_index_5'): r for r in rows(show_asset)}
    out = []
    for r in rows(asset):
        sid = val(r, 'suit_index_5')
        tier_map = {}
        for k, vv in map_pairs(prop(r, 'suit_LV_map_22')):
            tier_map[k.get('Value')] = vv.get('Value')
        tiers = []
        max_tier = max(tier_map.values()) if tier_map else 0
        suffix = {1: '29', 2: '36', 3: '39', 4: '41', 5: '43', 6: '45'}
        for lv in range(1, max_tier + 1):
            node = prop(r, 'suit_gain_map_LV_%d_%s' % (lv, suffix[lv]))
            gains = {}
            for k, vv in map_pairs(node):
                gains[k.get('EnumValue', '').split('::')[-1]] = vv.get('Value')
            pieces = sorted(p for p, t in tier_map.items() if t == lv)
            sr = show_by_id.get(sid)
            tiers.append(dict(
                tier=lv,
                pieces=pieces[0] if pieces else None,
                gains=gains,
                show_text=(val(sr, 'suit_gain_info_%d_%s' % (lv, {1: '50', 2: '52', 3: '54'}[lv]))
                           if sr else None),
            ))
        out.append(dict(id=sid, name=text(r, 'suit_name_6'), flavour=text(r, 'suit_chat_8'),
                        tier_map=tier_map, tiers=tiers))
    return out


def decode_price(asset):
    out = []
    for r in rows(asset):
        out.append(dict(
            rarity_enum=enum_suffix(r, 'item_LV_4'),
            money=val(r, 'item_price_money_5'),
            bullet=val(r, 'item_price_bullet_7'),
        ))
    return out


def decode_gain_types(asset):
    """table_gain_type_data: one row per affix, with Chinese name, gain/loss sign and unit.

    Note: on this asset the enum properties carry only `EnumValue` (the entry name),
    not a raw `Value`, so the readable suffix is what we can read here.
    """
    out = []
    for r in rows(asset):
        key = zh = plus = unit = None
        for p in r['Value']:
            name = strip_hash(p['Name'])
            if name == 'id':
                continue
            t = p.get('$type', '').split(',')[0].rsplit('.', 1)[-1]
            if p.get('EnumType') == 'EQ_gain_type_ENUM':
                key = (p.get('EnumValue') or '').split('::')[-1]
            elif t == 'StrPropertyData':
                zh = p.get('Value')
            elif t == 'BoolPropertyData':
                plus = p.get('Value')
            elif p.get('EnumType') == 'EQ_gain_unit_ENUM':
                unit = (p.get('EnumValue') or '').split('::')[-1]
        out.append(dict(key=key, zh=zh, plus=plus, unit=unit))
    return out


def decode_gain_random(asset):
    out = []
    for r in rows(asset):
        out.append(dict(
            gain_type=enum_suffix(r, 'random_gain_type_5'),
            size=enum_suffix(r, 'random_gain_size_8'),
            value_min=val(r, 'random_value_min_11'),
            value_max=val(r, 'random_value_max_13'),
        ))
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--pak', default=os.environ.get('G2_PAK'))
    ap.add_argument('--repak', default=os.environ.get('G2_REPAK'))
    ap.add_argument('--uassetgui', default=os.environ.get('G2_UASSETGUI'))
    ap.add_argument('--out', default=DEFAULT_OUT)
    args = ap.parse_args()

    missing = [n for n, v in (('--pak', args.pak), ('--repak', args.repak),
                              ('--uassetgui', args.uassetgui)) if not v]
    if missing:
        ap.error('missing %s (pass the flag or set G2_PAK / G2_REPAK / G2_UASSETGUI)'
                 % ', '.join(missing))
    for label, path in (('pak', args.pak), ('repak', args.repak), ('UAssetGUI', args.uassetgui)):
        if not os.path.exists(path):
            ap.error('%s not found: %s' % (label, path))

    work = tempfile.mkdtemp(prefix='g2item-')
    try:
        print('extracting %d assets from the pak ...' % len(ASSETS))
        extract(args.pak, args.repak, work)
        print('converting with UAssetGUI ...')
        assets = to_json(args.uassetgui, work)
    finally:
        shutil.rmtree(work, ignore_errors=True)

    data = dict(
        schema=1,
        source=dict(
            pak=os.path.basename(args.pak),
            note='Regenerate with tools/gameplay/decoded/decode_item_tables.py; do not hand-edit.',
            provenance={
                'equipment_text_suit_price': 'table_equipment_info (build table) — NOT table_EQ_info',
                'runtime_table_eq_info': 'item_text_13 / item_suit_type_162 / item_price_* are empty here',
            },
        ),
        equipment=decode_equipment(assets['equipment']),
        use=decode_use(assets['use'], 'item_class_self_USE_16'),
        misc=decode_use(assets['misc'], 'item_class_self_MISC_17'),
        upgrade_mods=decode_ug(assets['ug']),
        random_step=decode_random_step(assets['random_step']),
        suits=decode_suits(assets['suits'], assets['suits_show']),
        price=decode_price(assets['price']),
        gain_types=decode_gain_types(assets['gain_types']),
        gain_random=decode_gain_random(assets['gain_random']),
        runtime_row_count=len(rows(assets['eq_runtime'])),
    )

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    with open(args.out, 'w', encoding='utf-8') as fh:
        json.dump(data, fh, ensure_ascii=False, indent=1)

    total = (len(data['equipment']) + len(data['use']) + len(data['misc'])
             + len(data['upgrade_mods']))
    print('equipment %d | use %d | misc %d | upgrade %d | total %d (runtime rows %d)'
          % (len(data['equipment']), len(data['use']), len(data['misc']),
             len(data['upgrade_mods']), total, data['runtime_row_count']))
    print('suits %d | gain types %d | roll ranges %d'
          % (len(data['suits']), len(data['gain_types']), len(data['gain_random'])))
    print('written', args.out)


if __name__ == '__main__':
    main()
