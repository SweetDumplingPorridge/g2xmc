#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
decode_equipment.py -- decode the original G2 Depart equipment system from
UAssetAPI JSON dumps (READ ONLY) into normalized JSON for the Minecraft mod.

Primary source (51 MB, loaded inside this script only, never printed):
  D:\\G2Depart_ModVersion\\build\\Verification\\SDK-Engineering\\
      runtime-daily-author-stages-0.2.37\\fusion\\source\\stock\\table_EQ_info.uasset.json
  (byte-identical to the shipping asset: re-converting the in-pak
   table_EQ_info.uasset/.uexp with UAssetGUI 1.1.0 yields the same 51,708,174
   bytes and the same SHA-256, see _stats.json / the report.)

Secondary sources (enums, set table, affix tables) were extracted read-only
from G2Depart_v1.0.52/G2_depart/Content/Paks/G2_depart-WindowsNoEditor.pak with
repak 0.2.3 + UAssetGUI 1.1.0 and stored verbatim under raw/<Asset>/<Asset>.json

Outputs (all under tools/gameplay/decoded/):
  equipment_decoded.json   all 1516 rows, original property names preserved, id = row name
  equipment_enums.json     every enum used: value -> raw entry name -> readable display name
  equipment_affixes.json   55 affix types, 220 random roll ranges, 76 upgrade mods, price/loot tables
  equipment_sets.json      the 75 equipment sets + per-tier bonuses

Enum value convention (IMPORTANT, verified):
  UUserDefinedEnum entry values are the entry ORDINALS (0..N-1). The asset entry
  names "NewEnumeratorN" are legacy editor names and are NOT the stored value:
  e.g. EQ_gain_type_ENUM 0_none is entry "NewEnumerator52" at value 0, and
  item_type_1_Equip_Sock_type_Enum sock_0_none is "NewEnumerator15" at value 0.
  The readable display names carry the true number ("Class_1_Equip_1_glove" = 1st
  slot ... up to 12, "LV_1_bad".."LV_6_forget", "sock_0_none".."sock_5_Panty").
  So this decoder emits  value = ordinal  and  legacy_suffix = N of NewEnumeratorN.

Standard library only. Run:  python decode_equipment.py
"""
import hashlib
import json
import os
import re
import sys
from collections import Counter, defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(HERE, 'raw')

SRC = (r'D:\G2Depart_ModVersion\build\Verification\SDK-Engineering'
       r'\runtime-daily-author-stages-0.2.37\fusion\source\stock\table_EQ_info.uasset.json')

HASH32 = re.compile(r'_[0-9A-F]{32}$')
NEWENUM = re.compile(r'^NewEnumerator(\d+)$')


def base_name(raw):
    """UAssetAPI appends _<32 hex> to property names on collision; strip it."""
    return HASH32.sub('', raw)


def type_tag(prop):
    return str(prop.get('$type', '')).split(',')[0].rsplit('.', 1)[-1]


# ------------------------------------------------------------ enum registry
def load_enum(asset):
    p = os.path.join(RAW, asset, asset + '.json')
    if not os.path.exists(p):
        return None
    d = json.load(open(p, encoding='utf-8'))
    ex = d['Exports'][0]
    disp = {}

    def walk(node):
        if isinstance(node, list):
            if (len(node) == 2 and isinstance(node[0], dict) and isinstance(node[1], dict)
                    and 'NamePropertyData' in str(node[0].get('$type', ''))):
                k = node[0].get('Value')
                v = node[1].get('CultureInvariantString')
                if v is None:
                    v = node[1].get('Value')
                disp[k] = v
            else:
                for x in node:
                    walk(x)
        elif isinstance(node, dict):
            for v in node.values():
                walk(v)

    walk(ex.get('Data'))
    entries = []
    for it in ex['Enum']['Names']:
        raw = it['Item1'].split('::')[-1]
        ordinal = int(it['Item2'])
        m = NEWENUM.match(raw)
        entries.append({
            'value': ordinal,                       # value stored on disk (entry ordinal)
            'raw': raw,                             # legacy asset entry name
            'legacy_suffix': int(m.group(1)) if m else None,
            'display_name': disp.get(raw),          # readable name (editor DisplayNameMap)
        })
    return {
        'asset': asset,
        'enum_name': ex['Enum']['Names'][0]['Item1'].split('::')[0],
        'entries': entries,
        'has_display_map': bool(disp),
    }


ENUM_ASSETS = [
    'item_type_0_main_Enum', 'item_type_1_Equip_Enum', 'item_type_1_Equip_LV_Enum',
    'item_type_1_Equip_Sock_type_Enum', 'item_type_1_Equip_Sock_color_Enum',
    'item_type_2_Use_Enum', 'item_type_3_Misc_Enum',
    'EQ_gain_type_ENUM', 'EQ_gain_state_ENUM', 'EQ_gain_type_random_ENUM',
    'EQ_gain_unit_ENUM', 'EQ_race_type_ENUM', 'EQ_compare_output_ENUM',
    'EQ_UG_mod_use_equip_class',
]

ENUMS = {}
for _a in ENUM_ASSETS:
    _e = load_enum(_a)
    if _e:
        ENUMS[_e['enum_name']] = _e


def enum_lookup(enum_name, raw_value):
    e = ENUMS.get(enum_name)
    if not e:
        return None
    short = str(raw_value).split('::')[-1]
    for ent in e['entries']:
        if ent['raw'] == short:
            return ent
    return None


def decode_enum_byte(enum_type, raw_value):
    ent = enum_lookup(enum_type, raw_value)
    return {
        't': 'Byte',
        'enum_type': enum_type,
        'value': ent['value'] if ent else None,
        'raw': str(raw_value).split('::')[-1] if raw_value else None,
        'legacy_suffix': ent['legacy_suffix'] if ent else None,
        'display_name': ent['display_name'] if ent else None,
    }


# ------------------------------------------------------------ value decoder
def decode_value(prop):
    t = type_tag(prop)
    if t in ('IntPropertyData', 'FloatPropertyData', 'DoublePropertyData', 'BoolPropertyData',
             'StrPropertyData', 'NamePropertyData'):
        return {'t': t.replace('PropertyData', ''), 'v': prop.get('Value')}
    if t == 'TextPropertyData':
        return {'t': 'Text', 'v': prop.get('CultureInvariantString')}
    if t == 'BytePropertyData':
        if prop.get('ByteType') == 'FName':
            return decode_enum_byte(prop.get('EnumType'), prop.get('EnumValue'))
        return {'t': 'Byte', 'v': prop.get('Value')}
    if t == 'EnumPropertyData':
        return decode_enum_byte(prop.get('EnumType'), prop.get('Value'))
    if t == 'MapPropertyData':
        entries = []
        for pair in prop.get('Value') or []:
            if isinstance(pair, list) and len(pair) == 2:
                entries.append([decode_value(pair[0]), decode_value(pair[1])])
            else:
                entries.append([decode_value(pair), None])
        return {'t': 'Map', 'key_type': prop.get('KeyType'),
                'value_type': prop.get('ValueType'), 'entries': entries}
    if t == 'ArrayPropertyData':
        items = prop.get('Value') or []
        return {'t': 'Array', 'inner_type': prop.get('InnerType'),
                'inner_struct': items[0].get('StructType') if items else None,
                'items': [decode_value(x) for x in items]}
    if t == 'StructPropertyData':
        return {'t': 'Struct', 'struct_type': prop.get('StructType'),
                'fields': {q.get('Name'): decode_value(q) for q in (prop.get('Value') or [])}}
    if t == 'ObjectPropertyData':
        return {'t': 'Object', 'v': prop.get('Value')}
    return {'t': 'Raw', 'type': t, 'raw': prop}          # never silently drop


def load_struct(asset):
    p = os.path.join(RAW, asset, asset + '.json')
    if not os.path.exists(p):
        return None
    d = json.load(open(p, encoding='utf-8'))
    ex = d['Exports'][0]
    out = {'asset': asset, 'fields': []}
    for f in ex.get('StructData') or []:
        out['fields'].append({'name': f.get('Name'),
                              'base_name': base_name(f.get('Name')),
                              'type': type_tag(f),
                              'struct_type': f.get('StructType')})
    return out


def load_table(asset):
    p = os.path.join(RAW, asset, asset + '.json')
    if not os.path.exists(p):
        return None
    d = json.load(open(p, encoding='utf-8'))
    ex = d['Exports'][0]
    rows = ex['Table']['Data']
    out = []
    for r in rows:
        rec = {'id': r['Name']}
        for pr in r['Value']:
            rec[pr['Name']] = decode_value(pr)
        out.append(rec)
    return {'asset': asset,
            'row_struct': rows[0].get('StructType') if rows else None,
            'row_count': len(rows),
            'rows': out}


# ------------------------------------------------------------------- main
def main():
    if not os.path.exists(SRC):
        sys.exit('primary source not found: ' + SRC)

    sha = hashlib.sha256()
    with open(SRC, 'rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            sha.update(chunk)

    data = json.load(open(SRC, encoding='utf-8'))
    rows_raw = data['Exports'][0]['Table']['Data']
    row_struct = rows_raw[0].get('StructType')

    # ---- column inventory (35 columns, identical in every row)
    col_order, col_meta = [], {}
    for r in rows_raw:
        for p in r['Value']:
            b = base_name(p['Name'])
            if b not in col_meta:
                col_order.append(b)
                col_meta[b] = {'base_name': b, 'raw_names': [], 'type': type_tag(p),
                               'enum_type': p.get('EnumType'),
                               'struct_type': p.get('StructType'),
                               'key_type': p.get('KeyType'),
                               'value_type': p.get('ValueType'),
                               'inner_type': p.get('InnerType'),
                               'occurrences': 0}
            cm = col_meta[b]
            cm['occurrences'] += 1
            if p['Name'] not in cm['raw_names']:
                cm['raw_names'].append(p['Name'])

    # ---- rows
    rows_out = []
    for r in rows_raw:
        props = {p['Name']: decode_value(p) for p in r['Value']}
        f = {base_name(k): v for k, v in props.items()}

        def g(name, key='v'):
            v = f.get(name)
            return v.get(key) if isinstance(v, dict) else None

        slot = f.get('item_class_self_EQ_131') or {}
        lv = f.get('item_LV_28') or {}
        main = f.get('item_class_main_5') or {}
        rows_out.append({
            'id': r['Name'],
            'properties': props,          # keyed by ORIGINAL property name (hash kept)
            '_fields': f,                 # internal: stripped names (not serialized)
            'resolved': {
                'item_name': g('item_name_11'),
                'main_class': main.get('display_name'),
                'main_class_value': main.get('value'),
                'main_class_raw': main.get('raw'),
                'is_equipment': main.get('display_name') == 'Class_Equipment',
                'slot': slot.get('display_name'),
                'slot_value': slot.get('value'),
                'slot_raw': slot.get('raw'),
                'quality': lv.get('display_name'),
                'quality_value': lv.get('value'),
                'quality_raw': lv.get('raw'),
                'suit_type': g('item_suit_type_162'),
                'gain_state_n': len((f.get('item_gain_state_106') or {}).get('entries') or []),
                'gain_type_n': len((f.get('item_gain_type_104') or {}).get('entries') or []),
                'gain_N_state_n': len((f.get('item_gain_N_state_107') or {}).get('entries') or []),
                'gain_N_type_n': len((f.get('item_gain_N_type_105') or {}).get('entries') or []),
            },
        })

    doc = {
        'meta': {
            'generator': 'tools/gameplay/decoded/decode_equipment.py',
            'primary_source': SRC,
            'primary_source_sha256': sha.hexdigest(),
            'primary_source_bytes': os.path.getsize(SRC),
            'row_struct': row_struct,
            'total_rows': len(rows_out),
            'equipment_rows': sum(1 for x in rows_out if x['resolved']['is_equipment']),
            'columns_count': len(col_order),
            'property_names': ('preserved verbatim in "properties" (UAssetAPI collision '
                               'suffix _<32 hex> included); use column_map / columns[].base_name '
                               'to get the hash-free name'),
            'column_map': {cm['raw_names'][0]: cm['base_name'] for cm in col_meta.values()},
            'enum_value_convention': ('Byte enums are emitted as value = entry ordinal '
                                      '(the serialized byte); raw = legacy entry name '
                                      'NewEnumeratorN; display_name = readable name'),
        },
        'columns': [col_meta[c] for c in col_order],
        'enums': ENUMS,
        # internal '_fields' helper is dropped here: it duplicated 'properties'
        'rows': [{k: v for k, v in r.items() if not k.startswith('_')} for r in rows_out],
    }

    out_a = os.path.join(HERE, 'equipment_decoded.json')
    with open(out_a, 'w', encoding='utf-8') as f:
        json.dump(doc, f, ensure_ascii=False, indent=1)

    # ---- post-write assertions
    chk = json.load(open(out_a, encoding='utf-8'))
    assert len(chk['rows']) == len(rows_raw) == 1516
    assert [x['id'] for x in chk['rows']] == [r['Name'] for r in rows_raw]
    assert len(chk['columns']) == 35
    for rr in chk['rows']:
        assert len(rr['properties']) == 35
        assert 'fields' not in rr and '_fields' not in rr

    # ---- enums deliverable
    enums_doc = {
        'meta': {
            'generator': 'tools/gameplay/decoded/decode_equipment.py',
            'source': ('enums + structs + tables extracted read-only from '
                       'G2Depart_v1.0.52/G2_depart/Content/Paks/G2_depart-WindowsNoEditor.pak '
                       'with repak 0.2.3 (get) + UAssetGUI 1.1.0 (tojson VER_UE4_27); '
                       'verbatim dumps in raw/'),
            'values': 'entry ordinal = serialized byte value; legacy_suffix is only the editor entry name',
        },
        'enums': ENUMS,
        'structs': {},
        'other': {},
    }
    for a in ('STR_equipment_loco', 'STR_equipment_loco_PASS', 'STR_EQ_suit', 'STR_EQ_suit_info',
              'STR_UG_mod', 'STR_gain_type', 'STR_gain_type_table', 'STR_gain_type_random',
              'STR_gain_type_DKT', 'STR_item_LV_random', 'STR_price_info',
              'item_type_1_Equip_Sock_type_STR', 'item_type_1_Equip_GUN_color_STR'):
        s = load_struct(a)
        if s:
            enums_doc['structs'][a] = s

    def load_colors(asset):
        p = os.path.join(RAW, asset, asset + '.json')
        if not os.path.exists(p):
            return None
        ex = json.load(open(p, encoding='utf-8'))['Exports'][0]
        out = {}
        for f in ex.get('StructData') or []:
            col = None
            for q in f.get('Value') or []:
                v = q.get('Value')
                if isinstance(v, dict):
                    col = {k: v.get(k) for k in ('R', 'G', 'B', 'A')}
            out[base_name(f.get('Name'))] = col
        return out

    for a in ('STR_EQ_LV_color', 'STR_EQ_LV_color_dark'):
        c = load_colors(a)
        if c:
            enums_doc['other'][a] = c

    with open(os.path.join(HERE, 'equipment_enums.json'), 'w', encoding='utf-8') as f:
        json.dump(enums_doc, f, ensure_ascii=False, indent=1)

    # ---- affixes
    affix_doc = {'meta': {'source': 'pak 01_equipment/data + 03_Misc/EQ_equip_upgrade_mod + 0A_price',
                          'note': 'table_gain_type_data = affix catalogue, table_gain_type_random = roll ranges'}}
    for a in ('table_gain_type_data', 'table_gain_type_random', 'table_UG_mod',
              'table_price_info', 'table_loot_LV_random'):
        t = load_table(a)
        if t:
            affix_doc[a] = t
    with open(os.path.join(HERE, 'equipment_affixes.json'), 'w', encoding='utf-8') as f:
        json.dump(affix_doc, f, ensure_ascii=False, indent=1)

    # ---- sets
    sets_doc = {'meta': {'source': 'pak 00_suit_sys (table_EQ_suit_info + table_EQ_suit_info_show)'}}
    for a in ('table_EQ_suit_info', 'table_EQ_suit_info_show'):
        t = load_table(a)
        if t:
            sets_doc[a] = t
    with open(os.path.join(HERE, 'equipment_sets.json'), 'w', encoding='utf-8') as f:
        json.dump(sets_doc, f, ensure_ascii=False, indent=1)

    # ---- statistics
    eq = [r for r in rows_out if r['resolved']['is_equipment']]
    by_slot = defaultdict(list)
    for r in eq:
        by_slot[(r['resolved']['slot_value'], r['resolved']['slot'])].append(r)

    st = {
        'total_rows': len(rows_out),
        'equipment_rows': len(eq),
        'main_class_counts': dict(Counter(r['resolved']['main_class'] for r in rows_out)),
        'slot_counts': {f'{k[0]}|{k[1]}': len(v) for k, v in sorted(by_slot.items())},
        'slot_quality': {f'{k[0]}|{k[1]}': dict(Counter(x['resolved']['quality'] for x in v))
                         for k, v in sorted(by_slot.items())},
        'quality_counts_all_rows': dict(Counter(r['resolved']['quality'] for r in rows_out)),
        'quality_counts_equipment': dict(Counter(r['resolved']['quality'] for r in eq)),
        'rows_with_any_gain_entry': sum(1 for r in rows_out
                                        if r['resolved']['gain_state_n'] + r['resolved']['gain_type_n']
                                        + r['resolved']['gain_N_state_n'] + r['resolved']['gain_N_type_n'] > 0),
        'equipment_rows_with_any_gain_entry': sum(1 for r in eq
                                                  if r['resolved']['gain_state_n'] + r['resolved']['gain_type_n']
                                                  + r['resolved']['gain_N_state_n'] + r['resolved']['gain_N_type_n'] > 0),
        'suit_type_counts': dict(Counter(r['resolved']['suit_type'] for r in rows_out)),
        'distinct_item_names': len(set(r['resolved']['item_name'] for r in rows_out)),
        'empty_item_name_rows': sum(1 for r in rows_out if not r['resolved']['item_name']),
        'item_index_2_values': dict(Counter(r['_fields']['item_index_2'].get('v') for r in rows_out)),
        'index_state_equals_rowid': sum(1 for r in rows_out
                                        if str(r['_fields']['item_index_state_144'].get('v')) == r['id']),
        'item_ID_values': dict(Counter(r['_fields']['item_ID_111'].get('v') for r in rows_out)),
        'bag_slot_ID_values': dict(Counter(r['_fields']['bag_slot_ID_116'].get('v') for r in rows_out)),
        'price_money_values': dict(Counter(r['_fields']['item_price_money_22'].get('v') for r in rows_out)),
        'price_bullet_values': dict(Counter(r['_fields']['item_price_bullet_23'].get('v') for r in rows_out)),
        'price_tech_values': dict(Counter(r['_fields']['item_price_tech_point_122'].get('v') for r in rows_out)),
        'upgrade_pair': {str(k): v for k, v in Counter(
            (r['_fields']['item_upgrade_LV_current_113'].get('v'),
             r['_fields']['item_upgrade_LV_max_141'].get('v')) for r in rows_out).items()},
        'lv_need_values': dict(Counter(r['_fields']['item_LV_need_31'].get('v') for r in rows_out)),
        'reset_HP_values': dict(Counter(r['_fields']['item_reset_HP_124'].get('v') for r in rows_out)),
        'race_values': dict(Counter(r['_fields']['item_race_138'].get('display_name') for r in rows_out)),
        'race_text_distinct': len(set(r['_fields']['item_race_text_135'].get('v') for r in rows_out)),
        'ug_mod_class': dict(Counter(r['_fields']['Mics_UG_mod_enable_use_equip_class_154'].get('display_name')
                                     for r in rows_out)),
        'sock_type': dict(Counter(r['_fields']['S_item_sock_type_color_95']['fields']
                                  ['sock_type_7_EF4ECC5646A027085D88588754998F2D'].get('display_name')
                                  for r in rows_out)),
        'sock_color': dict(Counter(r['_fields']['S_item_sock_type_color_95']['fields']
                                   ['sock_color_9_952224D54B28E1C30A7EC5958323AEAB'].get('display_name')
                                   for r in rows_out)),
        'text_null_rows': sum(1 for r in rows_out if r['_fields']['item_text_13'].get('v') is None),
        'loot_get_value_variants': len(set(json.dumps(r['_fields']['TAG_item_loot_get_value_171'],
                                                      sort_keys=True) for r in rows_out)),
        'loot_map_value_nonempty': sum(1 for r in rows_out
                                       if r['_fields']['TAG_item_loot_map_value_175'].get('items')),
        'loot_enemy_value_nonempty': sum(1 for r in rows_out
                                         if r['_fields']['TAG_item_loot_enemy_value_176'].get('items')),
        'loot_map_value_variants': len(set(json.dumps(r['_fields']['TAG_item_loot_map_value_175'],
                                                     sort_keys=True) for r in rows_out)),
        'loot_enemy_value_variants': len(set(json.dumps(r['_fields']['TAG_item_loot_enemy_value_176'],
                                                       sort_keys=True) for r in rows_out)),
        'affix_table_rows': {k: v['row_count'] for k, v in affix_doc.items()
                             if isinstance(v, dict) and 'row_count' in v},
        'set_table_rows': {k: v['row_count'] for k, v in sets_doc.items()
                           if isinstance(v, dict) and 'row_count' in v},
        'enum_sizes': {k: len(v['entries']) for k, v in ENUMS.items()},
        'primary_source_sha256': sha.hexdigest(),
        'primary_source_bytes': os.path.getsize(SRC),
    }
    with open(os.path.join(HERE, 'equipment_stats.json'), 'w', encoding='utf-8') as f:
        json.dump(st, f, ensure_ascii=False, indent=1)

    print('equipment_decoded.json   rows=%d cols=%d equipment=%d' % (len(rows_out), len(col_order), len(eq)))
    print('equipment_enums.json     enums=%d structs=%d' % (len(ENUMS), len(enums_doc['structs'])))
    print('equipment_affixes.json   %s' % st['affix_table_rows'])
    print('equipment_sets.json      %s' % st['set_table_rows'])
    print('rows with any affix entry %d' % st['rows_with_any_gain_entry'])
    print('stats                    equipment_stats.json')


if __name__ == '__main__':
    main()
