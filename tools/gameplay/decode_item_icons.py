#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""decode_item_icons.py -- decode every G2 Depart item icon from the pak into PNG.

Pixels come from the packaging pak's Texture2D assets. The shipping game stores
icons in two formats, both handled here:

    PF_DXT1       block-compressed, 8 bytes per 4x4 block
    PF_B8G8R8A8   uncompressed BGRA, w*h*4 bytes

Both use an inline mip0 in the .uexp, laid out as
    ... int32 width, int32 height, int32 depth(=1), int32 fmt_len, 'PF_xxx\\0' + pixels

Item -> icon mapping (verified, see DECISIONS D61)
--------------------------------------------------
Equipment icons live in `001_equip/equipment_all` as `<A|B|C><n>_<m>__<k>_`, and the
groups line up with the 12 equipment slots by count:

    A1_1 52 -> 手部      A2_1 59 -> 腰部      A3_1 56 -> 匕首
    A4_* 66 -> 主武器    B1_1 62 -> 上装      B2_1  6 -> 护盾
    B3_1 52 -> 护甲      B4_* 68 -> 下装      C1_1 46 -> 背包
    C2_1 119 -> 涂装     C3_1 11 -> 袜子      C4_* 69 -> 饰品

Within a slot, items ordered by global id map onto that slot's files in natural
order (zero-padded numeric sort). Spot-checked on pixels for several slots.

Misc/consumables: folder row counts equal the table row counts; rows in id order
map onto naturally sorted filenames.

Upgrade mods: 76 rows share 16 icons laid out as a 4x4 matrix
(family = 普通强化部件 / 精良强化部件 / 低阶附魔卷轴 / 高阶附魔卷轴,
 usage  = 通用 / 武器类 / 防具类 / 饰品类).

IMPORTANT: these PNGs are reference art only. `docs/PLAN.md` §7 decision 8 keeps
the mod on placeholder icons and forbids reusing original pixels — redraw, never
copy. Files stay under `export/` and are never loaded at runtime.

Usage:
  python tools/gameplay/decode_item_icons.py \
      --pak "D:/.../G2_depart-WindowsNoEditor.pak" \
      --repak "D:/.../repak.exe" \
      [--out export/icons] [--skip-png]

Requires Pillow. Standard library otherwise.
"""
import argparse
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))
ICON_ROOT = 'G2_depart/Content/player_character_BP/00_char_bp/item_sys/0A_item_icon'

LV_ORDER = ['NewEnumerator0', 'NewEnumerator3', 'NewEnumerator4',
            'NewEnumerator5', 'NewEnumerator6', 'NewEnumerator7']
SLOT_ORDER = ['NewEnumerator0', 'NewEnumerator3', 'NewEnumerator4', 'NewEnumerator5',
              'NewEnumerator6', 'NewEnumerator7', 'NewEnumerator8', 'NewEnumerator9',
              'NewEnumerator10', 'NewEnumerator11', 'NewEnumerator12', 'NewEnumerator13']
SLOT_PREFIXES = {
    'NewEnumerator0': ['A1_1'], 'NewEnumerator3': ['A2_1'], 'NewEnumerator5': ['A3_1'],
    'NewEnumerator4': ['A4_1', 'A4_2', 'A4_3', 'A4_4', 'A4_5'],
    'NewEnumerator6': ['B1_1'], 'NewEnumerator8': ['B2_1'], 'NewEnumerator9': ['B3_1'],
    'NewEnumerator7': ['B4_1', 'B4_2', 'B4_3', 'B4_4', 'B4_5'],
    'NewEnumerator10': ['C1_1'], 'NewEnumerator11': ['C2_1'], 'NewEnumerator12': ['C3_1'],
    'NewEnumerator13': ['C4_1', 'C4_2', 'C4_4'],
}
SLOT_CN = {'NewEnumerator0': '手部', 'NewEnumerator3': '腰部', 'NewEnumerator4': '主武器',
           'NewEnumerator5': '匕首', 'NewEnumerator6': '上装', 'NewEnumerator7': '下装',
           'NewEnumerator8': '护盾', 'NewEnumerator9': '护甲', 'NewEnumerator10': '背包',
           'NewEnumerator11': '涂装', 'NewEnumerator12': '袜子', 'NewEnumerator13': '饰品'}
MISC_FOLDERS = [('003_Mics/M_001_armor', ['NewEnumerator0'], '杂物_金属弹药'),
                ('003_Mics/M_002_sweet', ['NewEnumerator15'], '杂物_甜味弹药'),
                ('003_Mics/M_003_prop', ['NewEnumerator16'], '杂物_货币材料'),
                ('003_Mics/M_004_tech', ['NewEnumerator17', 'NewEnumerator18'], '杂物_科技数据')]
USE_CN = {'NewEnumerator0': '消耗品_绷带', 'NewEnumerator3': '消耗品_食物',
          'NewEnumerator15': '消耗品_道具'}
UG_FAMILY = {'普通强化部件': 0, '精良强化部件': 1, '低阶附魔卷轴': 2, '高阶附魔卷轴': 3}
UG_USAGE = {'通用': 0, '武器类': 1, '防具类': 2, '饰品类': 3}

FORMATS = {b'PF_DXT1': 8, b'PF_B8G8R8A8': 4}


def nkey(s):
    """Natural sort key: zero-pad every digit run so `__2_` sorts before `__10_`."""
    return ''.join(('%06d' % int(p)) if p.isdigit() else p for p in re.split(r'(\d+)', s))


def parse_icon(uexp_path):
    buf = open(uexp_path, 'rb').read()
    for tag, bpp in FORMATS.items():
        i = buf.find(tag)
        if i < 0:
            continue
        n = struct.unpack_from('<i', buf, i - 4)[0]
        if n != len(tag) + 1:
            continue
        w, h, d = struct.unpack_from('<iii', buf, i - 16)
        if not (8 <= w <= 2048 and 8 <= h <= 2048 and d == 1):
            continue
        data = buf[i + len(tag) + 1:]
        need = (((w + 3) // 4) * ((h + 3) // 4) * 8) if tag == b'PF_DXT1' else w * h * bpp
        if len(data) < need:
            continue
        return dict(w=w, h=h, fmt=tag.decode(), raw=data[:need])
    return None


def decode_dxt1(raw, w, h):
    out = bytearray(w * h * 4)
    p = 0
    for by in range((h + 3) // 4):
        for bx in range((w + 3) // 4):
            c0, c1 = struct.unpack_from('<HH', raw, p)
            bits = struct.unpack_from('<I', raw, p + 4)[0]
            p += 8

            def rgb(c):
                r = (c >> 11) & 0x1F
                g = (c >> 5) & 0x3F
                b = c & 0x1F
                return ((r << 3) | (r >> 2), (g << 2) | (g >> 4), (b << 3) | (b >> 2))

            a, b = rgb(c0), rgb(c1)
            pal = [a + (255,), b + (255,)]
            if c0 > c1:
                pal.append(tuple((a[k] * 2 + b[k]) // 3 for k in range(3)) + (255,))
                pal.append(tuple((a[k] + b[k] * 2) // 3 for k in range(3)) + (255,))
            else:
                pal.append(tuple((a[k] + b[k]) // 2 for k in range(3)) + (255,))
                pal.append((0, 0, 0, 0))
            for cy in range(4):
                for cx in range(4):
                    idx = (bits >> (2 * (cy * 4 + cx))) & 3
                    px, py = bx * 4 + cx, by * 4 + cy
                    if px < w and py < h:
                        o = (py * w + px) * 4
                        out[o:o + 4] = bytes(pal[idx])
    return bytes(out)


def to_image(info):
    from PIL import Image
    w, h, raw = info['w'], info['h'], info['raw']
    if info['fmt'] == 'PF_DXT1':
        rgba = decode_dxt1(raw, w, h)
    else:
        ba = bytearray(raw)
        ba[0::4], ba[2::4] = raw[2::4], raw[0::4]   # BGRA -> RGBA
        rgba = bytes(ba)
    return Image.frombytes('RGBA', (w, h), rgba)


def run(cmd):
    proc = subprocess.run(cmd, capture_output=True)
    if proc.returncode != 0:
        raise RuntimeError('command failed (%d): %s\n%s'
                           % (proc.returncode, ' '.join(cmd),
                              proc.stderr.decode('utf-8', 'replace')[:600]))
    return proc.stdout


def unpack(pak, repak, workdir):
    outdir = os.path.join(workdir, 'icons')
    run([repak, 'unpack', pak, '--output', outdir, '--include', ICON_ROOT + '/*'])
    return os.path.join(outdir, *ICON_ROOT.split('/'))


def list_icons(root, sub):
    p = os.path.join(root, *sub.split('/'))
    if not os.path.isdir(p):
        return []
    return sorted([f[:-7] for f in os.listdir(p) if f.endswith('.uasset')], key=nkey)


def build_mapping(tables, icon_root):
    """Return list of dicts: uid / name / category / sub / file (path under icon_root)."""
    eq_files = list_icons(icon_root, '001_equip/equipment_all')
    by_prefix = {}
    for f in eq_files:
        m = re.match(r'^([A-C]\d+_\d+)_', f)
        if m:
            by_prefix.setdefault(m.group(1), []).append(f)

    out = []
    for r in tables['equipment']:
        out.append(dict(uid=r['global_id'], name=r['name'], cat='装备',
                        sub=SLOT_CN.get(r['slot_enum'], ''), _slot=r['slot_enum']))
    for r in tables['use']:
        out.append(dict(uid=r['global_id'], name=r['name'], cat='消耗品',
                        sub=USE_CN.get(r['kind_enum'], ''), _kind=r['kind_enum']))
    for r in tables['misc']:
        out.append(dict(uid=r['global_id'], name=r['name'], cat='杂物',
                        sub=r['kind_enum'], _kind=r['kind_enum']))
    for r in tables['upgrade_mods']:
        out.append(dict(uid=r['global_id'], name=r['name'], cat='杂物',
                        sub='强化部件', _ug=True))

    # equipment: slot -> ordered file list
    slot_files = {}
    for slot in SLOT_ORDER:
        files = []
        for pref in SLOT_PREFIXES[slot]:
            files += by_prefix.get(pref, [])
        slot_files[slot] = ['001_equip/equipment_all/' + f for f in files]

    eq_items = [x for x in out if x['cat'] == '装备']
    for slot in SLOT_ORDER:
        items = sorted([x for x in eq_items if x['_slot'] == slot], key=lambda x: x['uid'])
        files = slot_files[slot]
        assert len(items) == len(files), '%s: %d items vs %d icons' % (slot, len(items), len(files))
        for it, f in zip(items, files):
            it['file'] = f

    # misc folders
    for folder, subs, label in MISC_FOLDERS:
        items = sorted([x for x in out if x['cat'] == '杂物' and x.get('_kind') in subs],
                       key=lambda x: x['uid'])
        files = [folder + '/' + f for f in list_icons(icon_root, folder)]
        assert len(items) == len(files), '%s: %d rows vs %d icons' % (folder, len(items), len(files))
        for it, f in zip(items, files):
            it['file'] = f

    # consumables
    use_items = sorted([x for x in out if x['cat'] == '消耗品'], key=lambda x: x['uid'])
    use_files = ([('002_use/' + f) for f in list_icons(icon_root, '002_use')] +
                 [('002_use_and_misc/' + f) for f in list_icons(icon_root, '002_use_and_misc')])
    use_files.sort(key=nkey)
    assert len(use_items) == len(use_files), 'use: %d rows vs %d icons' % (len(use_items), len(use_files))
    for it, f in zip(use_items, use_files):
        it['file'] = f

    # upgrade mods: 4x4 matrix
    ug_files = ['003_Mics/upgrade/' + f for f in list_icons(icon_root, '003_Mics/upgrade')]
    for it in [x for x in out if x.get('_ug')]:
        name = it['name']
        fam = UG_FAMILY.get(name.split('：')[0])
        use = UG_USAGE.get(name.split('（')[-1].rstrip('）'))
        idx = fam * 4 + use if fam is not None and use is not None else 0
        it['file'] = ug_files[idx]

    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--pak', default=os.environ.get('G2_PAK'))
    ap.add_argument('--repak', default=os.environ.get('G2_REPAK'))
    ap.add_argument('--tables', default=os.path.join(HERE, 'decoded', 'item_tables.json'))
    ap.add_argument('--out', default=os.path.join(REPO, 'export', 'icons'))
    ap.add_argument('--skip-png', action='store_true', help='only rewrite icon_map.json')
    args = ap.parse_args()

    with open(args.tables, encoding='utf-8') as fh:
        tables = json.load(fh)

    work = None
    if args.skip_png:
        icon_root = os.environ.get('G2_ICON_ROOT')
        if not icon_root:
            ap.error('--skip-png needs G2_ICON_ROOT pointing at the unpacked 0A_item_icon folder')
    else:
        if not args.pak or not args.repak:
            ap.error('missing --pak / --repak (or set G2_PAK / G2_REPAK)')
        work = tempfile.mkdtemp(prefix='g2icons-')
        print('unpacking icons from the pak ...')
        icon_root = unpack(args.pak, args.repak, work)

    try:
        mapping = build_mapping(tables, icon_root)
        assert len(mapping) == 1516, len(mapping)
        mapping.sort(key=lambda x: x['uid'])

        os.makedirs(args.out, exist_ok=True)
        if not args.skip_png:
            # wipe stale PNGs from an earlier naming scheme so the export stays exact
            for name in os.listdir(args.out):
                sub = os.path.join(args.out, name)
                if os.path.isdir(sub):
                    shutil.rmtree(sub, ignore_errors=True)
        written = 0
        for m in mapping:
            src = os.path.join(icon_root, *m['file'].split('/'))
            info = parse_icon(src + '.uexp')
            if info is None:
                raise RuntimeError('cannot parse %s' % m['file'])
            m['fmt'], m['w'], m['h'] = info['fmt'], info['w'], info['h']
            if args.skip_png:
                continue
            img = to_image(info)
            safe = re.sub(r'[\\/:*?"<>|]', '_', m['name'])[:40]
            rel = '%s/%04d_%s.png' % (m['cat'].replace('/', '_'), int(m['uid']), safe)
            dst = os.path.join(args.out, *rel.split('/'))
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            img.save(dst)
            m['png'] = rel
            written += 1
        for m in mapping:
            for k in ('_slot', '_kind', '_ug'):
                m.pop(k, None)

        with open(os.path.join(args.out, 'icon_map.json'), 'w', encoding='utf-8') as fh:
            json.dump({str(m['uid']): m for m in mapping}, fh, ensure_ascii=False, indent=1)

        # human-facing index: one row per item, plus every icon file found in the pak
        import csv
        idx_path = os.path.join(args.out, '图标索引.csv')
        with open(idx_path, 'w', newline='', encoding='utf-8-sig') as fh:
            w = csv.writer(fh)
            w.writerow(['物品ID', '名称', '大类', '子类', '原资源名', 'PNG', '像素格式', '宽', '高'])
            for m in mapping:
                w.writerow([m['uid'], m['name'], m['cat'], m['sub'], m['file'],
                            m.get('png', ''), m['fmt'], m['w'], m['h']])
        all_path = os.path.join(args.out, '全部图标文件清单.csv')
        with open(all_path, 'w', newline='', encoding='utf-8-sig') as fh:
            w = csv.writer(fh)
            w.writerow(['资源名', '像素格式', '宽', '高', '已映射物品数'])
            used = {}
            for m in mapping:
                used[m['file']] = used.get(m['file'], 0) + 1
            for root_dir, _, files in os.walk(icon_root):
                for f in files:
                    if not f.endswith('.uasset'):
                        continue
                    rel = os.path.relpath(os.path.join(root_dir, f[:-7]), icon_root).replace('\\', '/')
                    info = parse_icon(os.path.join(root_dir, f[:-7] + '.uexp'))
                    w.writerow([rel, info['fmt'] if info else '', info['w'] if info else '',
                                info['h'] if info else '', used.get(rel, 0)])
        print('mapped %d items | png written %d | -> %s'
              % (len(mapping), written, os.path.join(args.out, 'icon_map.json')))
    finally:
        if work:
            shutil.rmtree(work, ignore_errors=True)
    return 0


if __name__ == '__main__':
    sys.exit(main())
