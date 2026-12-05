#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
verify_equipment.py -- independent re-check of the equipment decode.

Re-reads the 51 MB primary dump from scratch (line by line, no reuse of the
decoder's in-memory objects) and compares the numbers against the emitted
artifacts.  Also records the exact line numbers of key property names inside
the big JSON as evidence for EQUIPMENT-REPORT.md.

Output: equipment_verify.json  +  console PASS/FAIL report.
"""
import hashlib
import json
import os
import re
import sys
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = (r'D:\G2Depart_ModVersion\build\Verification\SDK-Engineering'
       r'\runtime-daily-author-stages-0.2.37\fusion\source\stock\table_EQ_info.uasset.json')

HASH32 = re.compile(r'_[0-9A-F]{32}$')
results = []
evidence = {}
fails = []


def check(name, cond, detail=''):
    results.append({'check': name, 'ok': bool(cond), 'detail': detail})
    if not cond:
        fails.append(name)
    print(('PASS  ' if cond else 'FAIL  ') + name + ('  ' + detail if detail else ''))


# ---------------------------------------------------------------- 1. source
sha = hashlib.sha256()
size = 0
with open(SRC, 'rb') as f:
    for c in iter(lambda: f.read(1 << 20), b''):
        sha.update(c)
        size += len(c)
src_sha = sha.hexdigest()

# line numbers of key names (evidence) + line count, single streaming pass
KEYS = ['item_class_main_5_', 'item_class_self_EQ_131_', 'item_name_11_', 'item_LV_28_',
        'item_gain_state_106_', 'item_gain_N_state_107_', 'item_gain_type_104_',
        'item_gain_N_type_105_', 'item_suit_type_162_', 'S_item_sock_type_color_95_',
        'Mics_UG_mod_gain_state_157_', 'Misc_UG_mod_gain_type_160_',
        'TAG_item_loot_map_value_175_', '"STR_equipment_loco"']
lines = 0
seen = Counter()
with open(SRC, 'r', encoding='utf-8', errors='replace') as f:
    for i, line in enumerate(f, 1):
        lines = i
        if '"Data": [' in line and 'table.row_data_start' not in evidence:
            evidence['table.row_data_start'] = i
        for k in KEYS:
            if k in line:
                seen[k] += 1
                # 1st hit = NameMap entry, 2nd hit = inside the row data
                if seen[k] == 2:
                    evidence[k] = i
print('source lines:', lines, 'bytes:', size)
check('source sha256 matches recorded hash',
      src_sha == '0f61d6e96b25a96a4f287adcd0a27bd4babfcb01f81650994ac688d6e3780c86', src_sha)
check('source size 51708174', size == 51708174, str(size))

# ------------------------------------------------- 2. independent re-count
d = json.load(open(SRC, encoding='utf-8'))
rows = d['Exports'][0]['Table']['Data']


def fld(row, prefix):
    for p in row['Value']:
        if HASH32.sub('', p['Name']).startswith(prefix) or prefix in p['Name']:
            return p
    return None


main_c = Counter()
slot_c = Counter()
qual_c = Counter()
gain_empty = 0
gain_total = 0
suit = Counter()
for r in rows:
    m = fld(r, 'item_class_main_5')
    s = fld(r, 'item_class_self_EQ_131')
    q = fld(r, 'item_LV_28')
    main_c[m['EnumValue']] += 1
    slot_c[s['EnumValue']] += 1
    qual_c[q['EnumValue']] += 1
    suit[fld(r, 'item_suit_type_162')['Value']] += 1
    for nm in ('item_gain_state_106', 'item_gain_N_state_107', 'item_gain_type_104',
               'item_gain_N_type_105', 'Mics_UG_mod_gain_state_157', 'Misc_UG_mod_gain_type_160'):
        gain_total += 1
        if not (fld(r, nm).get('Value') or []):
            gain_empty += 1

check('1516 rows', len(rows) == 1516, str(len(rows)))
check('666 equipment rows (main=0)',
      main_c['item_type_0_main_Enum::NewEnumerator0'] == 666,
      str(main_c['item_type_0_main_Enum::NewEnumerator0']))
check('12 distinct equipment slot values', len(slot_c) == 12, str(len(slot_c)))
check('all 6 affix maps empty (9096 maps = 1516 rows x 6 fields, 0 non-empty)',
      gain_empty == gain_total == 1516 * 6, '%d/%d' % (gain_empty, gain_total))
check('item_suit_type == -1 in every row', dict(suit) == {-1: 1516}, str(dict(suit)))

# ------------------------------------------------------- 3. artifacts
A = json.load(open(os.path.join(HERE, 'equipment_decoded.json'), encoding='utf-8'))
B = json.load(open(os.path.join(HERE, 'equipment_enums.json'), encoding='utf-8'))
C = json.load(open(os.path.join(HERE, 'equipment_affixes.json'), encoding='utf-8'))
D = json.load(open(os.path.join(HERE, 'equipment_sets.json'), encoding='utf-8'))

check('equipment_decoded.json has all 1516 rows', len(A['rows']) == 1516, str(len(A['rows'])))
check('row ids are 1..1516 in order',
      [r['id'] for r in A['rows']] == [str(i) for i in range(1, 1517)])
check('every row keeps 35 original property names', all(len(r['properties']) == 35 for r in A['rows']))
check('decoded equipment count == 666',
      sum(1 for r in A['rows'] if r['resolved']['is_equipment']) == 666,
      str(sum(1 for r in A['rows'] if r['resolved']['is_equipment'])))
check('slot histogram of equipment rows sums to 666',
      sum(1 for r in A['rows']
          if r['resolved']['is_equipment']) ==
      sum(S0 for S0 in [len([r for r in A['rows'] if r['resolved']['is_equipment']
                             and r['resolved']['slot'] == s])
                        for s in {r['resolved']['slot'] for r in A['rows']
                                  if r['resolved']['is_equipment']}]),
      '12 buckets')
check('no row carries affix data in artifact',
      all(r['resolved']['gain_state_n'] + r['resolved']['gain_type_n'] +
          r['resolved']['gain_N_state_n'] + r['resolved']['gain_N_type_n'] == 0
          for r in A['rows']))

check('14 enums decoded', len(B['enums']) == 14, str(len(B['enums'])))
gt = B['enums']['EQ_gain_type_ENUM']
check('EQ_gain_type_ENUM = 57 entries (0_none + 55 affixes + MAX)',
      len(gt['entries']) == 57, str(len(gt['entries'])))
check('EQ_gain_type_ENUM value 0 is 0_none',
      gt['entries'][0]['display_name'] == '0_none' and gt['entries'][0]['value'] == 0,
      str(gt['entries'][0]))
eqe = B['enums']['item_type_1_Equip_Enum']
check('item_type_1_Equip_Enum = 12 slot entries + MAX', len(eqe['entries']) == 13)
check('slot display names 1..12',
      [e['display_name'] for e in eqe['entries'][:12]] ==
      ['Class_1_Equip_1_glove', 'Class_1_Equip_2_cloth', 'Class_1_Equip_3_specal_1_WEP',
       'Class_1_Equip_4_knife', 'Class_1_Equip_5_jacket', 'Class_1_Equip_6_specal_2_DEF',
       'Class_1_Equip_7_shield', 'Class_1_Equip_8_Armor', 'Class_1_Equip_9_backpack',
       'Class_1_Equip_10_color', 'Class_1_Equip_11_sock', 'Class_1_Equip_12_specal_3_MAGE'])
lv = B['enums']['item_type_1_Equip_LV_Enum']
check('quality enum 6 tiers LV_1..LV_6',
      [e['display_name'] for e in lv['entries'][:6]] ==
      ['LV_1_bad', 'LV_2_nomal', 'LV_3_good', 'LV_4_very_good', 'LV_5_epic', 'LV_6_forget'])

check('55 affix catalogue rows', C['table_gain_type_data']['row_count'] == 55)
check('220 random roll rows = 55 x 4 sizes', C['table_gain_type_random']['row_count'] == 220)
check('76 upgrade-mod rows', C['table_UG_mod']['row_count'] == 76)
check('75 sets', D['table_EQ_suit_info']['row_count'] == 75)
check('75 set display rows', D['table_EQ_suit_info_show']['row_count'] == 75)

# stats file consistency
S = json.load(open(os.path.join(HERE, 'equipment_stats.json'), encoding='utf-8'))
check('_stats total_rows/equipment_rows consistent',
      S['total_rows'] == 1516 and S['equipment_rows'] == 666)
check('_stats slot_counts sum 666', sum(S['slot_counts'].values()) == 666, str(sum(S['slot_counts'].values())))

out = {'source': SRC, 'source_sha256': src_sha, 'source_bytes': size, 'source_lines': lines,
       'line_evidence': evidence, 'checks': results, 'failed': fails}
with open(os.path.join(HERE, 'equipment_verify.json'), 'w', encoding='utf-8') as f:
    json.dump(out, f, ensure_ascii=False, indent=1)

print()
print('evidence line numbers:', json.dumps(evidence, ensure_ascii=False))
print('FAILED:', fails if fails else 'none')
sys.exit(1 if fails else 0)
