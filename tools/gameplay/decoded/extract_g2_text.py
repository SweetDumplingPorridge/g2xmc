# -*- coding: utf-8 -*-
"""extract_g2_text.py -- pull every displayed string out of the G2 pak.

Scope: only assets whose job is to hold text, not the whole 12 万-path pak:

  dialogue    AA_actor_show/**/table_DLG_*            speaker + line per row
  show        AA_actor_show/**/table_show_*           scripted show text
  npc         AA_actor_1/**/00_actor_05_NPC/STR/**    NPC name / state / talk
  quest       player_character_BP/02_Quest_System/**  quest strings and tables
  item        item_sys/**                             item/system text tables
  weapon      weapon_table/**                         weapon UI strings
  map         Z_map/**                                map labels
  ui          Localization/Game/**                    UI string table (locres)

Each asset is read as: repak `get` the .uasset and its .uexp, UAssetGUI tojson,
then every string that contains a CJK character is collected with its property
path. Text-free assets yield nothing and are counted, not treated as errors.

Output layout (all under out/g2_text/):

  raw/<category>/<asset>.json      the converted asset, for re-parsing later
  strings.jsonl                    one record per string, with provenance
  by_category/<category>.jsonl     same records, split
  SUMMARY.md                       counts per category, and what was skipped

Resumable: an asset whose raw JSON already exists is not re-extracted.

  python tools/gameplay/decoded/extract_g2_text.py --categories dialogue quest
  python tools/gameplay/decoded/extract_g2_text.py            # everything
"""
import argparse
import io
import json
import os
import re
import subprocess
import sys
import time

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
OUT = os.path.join(HERE, 'g2_text')
PAK_LIST = os.path.join(HERE, 'pak_list.txt')

DEFAULT_PAK = (r'D:\G2Depart_ModVersion\G2Depart_v1.0.52\G2_depart\Content\Paks'
               r'\G2_depart-WindowsNoEditor.pak')
DEFAULT_REPAK = r'D:\G2Depart_ModVersion\tools\repak-v0.2.3\repak.exe'
DEFAULT_UAG = r'D:\G2Depart_ModVersion\tools\UAssetGUI-v1.1.0\UAssetGUI.exe'

CATEGORIES = {
    'dialogue': r'/00_show_table_DLG',
    'show': r'/00_show_table_SHOW',
    'npc': r'/00_actor_05_NPC/STR/',
    'quest': r'/02_Quest_System/',
    'item': r'/item_sys/',
    'weapon': r'/weapon_table/',
    # anchored at the start: the first version wrote '/^G2_depart', where the
    # leading slash sits before ^, so it matched nothing and the map category came
    # out empty. Verified against the same pak listing.
    'map': r'^G2_depart/Content/Z_map/',
    'ui': r'/Content/Localization/Game/',
}

# Only these sub-paths actually hold text; the rest of item_sys is blueprints and
# textures. Restricting here keeps the run to minutes instead of hours.
TEXT_PATH_HINT = re.compile(
    r'(STR_|Table_|table_|text|Text|loca|Loca|DLG|show_|Quest|quest|'
    r'item_text|ItemText|UI_|ui_)')

CJK = re.compile(r'[\u4e00-\u9fff]')


def cjk(s):
    return bool(CJK.search(s or ''))


def select_targets(patterns, repak=None, pak=None):
    """Read the pak listing, generating it first if it is not on disk.

    `pak_list.txt` is ~10 MB and gitignored, so a fresh checkout will not have it.
    It is trivially regenerable (`repak list`), so build it on demand instead of
    making the caller hunt for it.
    """
    if not os.path.exists(PAK_LIST):
        if not (repak and pak and os.path.exists(repak) and os.path.exists(pak)):
            raise SystemExit('pak_list.txt missing and repak/pak unavailable; '
                             'run `repak list <pak> > tools/gameplay/decoded/'
                             'pak_list.txt` once, or pass --pak/--repak')
        print('pak_list.txt missing; generating with repak list...')
        with open(PAK_LIST, 'w', encoding='utf-8', errors='replace') as fh:
            subprocess.run([repak, 'list', pak], stdout=fh,
                           stderr=subprocess.STDOUT, timeout=3600, check=False)

    lines = [l.strip() for l in open(PAK_LIST, encoding='utf-8', errors='replace')
             if l.strip()]
    out = []
    for p in lines:
        if not p.endswith('.uasset') or not p.startswith('G2_depart/'):
            continue
        for cat, pat in patterns.items():
            if re.search(pat, p):
                if cat == 'item' and not TEXT_PATH_HINT.search(os.path.basename(p)):
                    continue
                out.append((cat, p))
                break
    return out


def lang_of(path):
    """The game ships the same table under Content/ and Content/L10N/en/.

    Verified on table_show_main_M_022: the zh copy holds 202 Chinese strings, the
    L10N/en copy holds 1 (i.e. it is genuinely English). So they are two languages
    of one asset, not duplicate data, and both are worth keeping -- but they must be
    labelled, and their raw caches must not collide.
    """
    return 'en' if '/L10N/en/' in path else 'zh'


def asset_key(path):
    """A unique, filesystem-safe cache name.

    Using the basename alone collided for 174 assets: the zh and en copies share a
    name, so one silently overwrote the other's cached JSON and the counts doubled
    against a single file.
    """
    rel = path.split('G2_depart/Content/', 1)[-1]
    rel = rel[:-len('.uasset')] if rel.endswith('.uasset') else rel
    return rel.replace('/', '__')


def repak_get(repak, pak, path, dst):
    with open(dst, 'wb') as fh:
        r = subprocess.run([repak, 'get', pak, path], stdout=fh,
                           stderr=subprocess.PIPE, timeout=900)
    return r.returncode == 0


def collect_strings(obj):
    """Yield (property_path, string) once per string, path-stable.

    The first version used an explicit stack over dict/list and pushed the same
    child twice when a dict value was itself a container, so every string in a
    nested table came out twice (measured: 61 distinct paths but 122 records for one
    speaker name). Depth-first recursion over the object graph visits each leaf
    exactly once.
    """
    def walk(o, path):
        if isinstance(o, dict):
            for k, v in o.items():
                for item in walk(v, '%s/%s' % (path, k)):
                    yield item
        elif isinstance(o, list):
            for i, v in enumerate(o):
                for item in walk(v, '%s[%d]' % (path, i)):
                    yield item
        elif isinstance(o, str) and cjk(o):
            yield path, o

    return walk(obj, '')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--pak', default=os.environ.get('G2_PAK', DEFAULT_PAK))
    ap.add_argument('--repak', default=os.environ.get('G2_REPAK', DEFAULT_REPAK))
    ap.add_argument('--uassetgui', default=os.environ.get('G2_UASSETGUI', DEFAULT_UAG))
    ap.add_argument('--categories', default=','.join(CATEGORIES))
    ap.add_argument('--limit', type=int, default=0)
    ap.add_argument('--out', default=OUT)
    args = ap.parse_args()

    cats = {k: v for k, v in CATEGORIES.items()
            if k in [x.strip() for x in args.categories.split(',')]}
    targets = select_targets(cats, args.repak, args.pak)
    if args.limit:
        targets = targets[:args.limit]

    for c in cats:
        os.makedirs(os.path.join(args.out, 'raw', c), exist_ok=True)
        os.makedirs(os.path.join(args.out, 'by_category'), exist_ok=True)
    print('assets selected: %d' % len(targets))

    tmp = os.path.join(args.out, '_tmp')
    os.makedirs(tmp, exist_ok=True)

    records = []
    stats = {}
    t0 = time.time()
    for i, (cat, path) in enumerate(targets, 1):
        stem = path[:-len('.uasset')]
        name = os.path.basename(stem)
        key = asset_key(path)
        lang = lang_of(path)
        raw_dir = os.path.join(args.out, 'raw', cat)
        raw_json = os.path.join(raw_dir, key + '.json')

        if os.path.exists(raw_json):
            try:
                d = json.load(open(raw_json, encoding='utf-8'))
            except Exception:                    # noqa: BLE001
                os.remove(raw_json)
                d = None
        else:
            d = None
            # temp names must be unique too, or the en pass would reuse the zh files
            ua = os.path.join(tmp, key + '.uasset')
            ue = os.path.join(tmp, key + '.uexp')
            ok = repak_get(args.repak, args.pak, stem + '.uasset', ua)
            repak_get(args.repak, args.pak, stem + '.uexp', ue)
            if not ok:
                stats.setdefault(cat, {}).setdefault('get_failed', 0)
                stats[cat]['get_failed'] += 1
                continue
            js = os.path.join(tmp, key + '.json')
            if os.path.exists(js):
                os.remove(js)
            subprocess.run([args.uassetgui, 'tojson', ua, js, 'VER_UE4_27'],
                           timeout=300, capture_output=True)
            if not os.path.exists(js):
                stats.setdefault(cat, {}).setdefault('tojson_failed', 0)
                stats[cat]['tojson_failed'] += 1
                continue
            with open(js, encoding='utf-8') as fh:
                d = json.load(fh)
            with open(raw_json, 'w', encoding='utf-8') as fh:
                json.dump(d, fh, ensure_ascii=False)
            for p in (ua, ue, js):
                try:
                    os.remove(p)
                except OSError:
                    pass

        hits = list(collect_strings(d))
        s = stats.setdefault(cat, {'assets': 0, 'with_text': 0, 'strings': 0,
                                   'get_failed': 0, 'tojson_failed': 0})
        s['assets'] += 1
        if hits:
            s['with_text'] += 1
            s['strings'] += len(hits)
        for prop, text in hits:
            records.append(dict(category=cat, asset=name, lang=lang,
                                asset_path=path, property=prop, text=text))

        if i % 25 == 0 or i == len(targets):
            print('  %d/%d  strings=%d  elapsed=%.0fs'
                  % (i, len(targets), len(records), time.time() - t0), flush=True)

    # write string tables
    with open(os.path.join(args.out, 'strings.jsonl'), 'w', encoding='utf-8') as fh:
        for r in records:
            fh.write(json.dumps(r, ensure_ascii=False) + '\n')
    for cat in cats:
        sub = [r for r in records if r['category'] == cat]
        with open(os.path.join(args.out, 'by_category', cat + '.jsonl'), 'w',
                  encoding='utf-8') as fh:
            for r in sub:
                fh.write(json.dumps(r, ensure_ascii=False) + '\n')

    # summary
    lines = ['# G2 文本提取结果', '',
             '来源 pak：`%s`' % os.path.basename(args.pak), '',
             '| 类别 | 资源数 | 含文本 | 字符串数 | 读取失败 | 转换失败 |',
             '| --- | ---: | ---: | ---: | ---: | ---: |']
    tot = {'assets': 0, 'with_text': 0, 'strings': 0, 'get_failed': 0,
           'tojson_failed': 0}
    for cat in cats:
        s = stats.get(cat, {})
        lines.append('| %s | %d | %d | %d | %d | %d |'
                     % (cat, s.get('assets', 0), s.get('with_text', 0),
                        s.get('strings', 0), s.get('get_failed', 0),
                        s.get('tojson_failed', 0)))
        for k in tot:
            tot[k] += s.get(k, 0)
    lines.append('| **合计** | **%d** | **%d** | **%d** | **%d** | **%d** |'
                 % (tot['assets'], tot['with_text'], tot['strings'],
                    tot['get_failed'], tot['tojson_failed']))
    lines.append('')
    lines.append('## 关于 `L10N/en/`')
    lines.append('')
    lines.append('pak 里 174 个资源在 `Content/` 和 `Content/L10N/en/` 各有一份。'
                 '实测 `table_show_main_M_022`：中文版 202 条中文串，'
                 '英文版只有 1 条，即英文副本确实是英文。')
    lines.append('')
    lines.append('所以这是**双语资源**，不是重复数据。本提取只收中文串，'
                 '因此英文副本基本不产生记录；它们的 `lang` 字段标为 `en`，'
                 '需要英文对照时可从 `raw/` 取原始 JSON。')
    with open(os.path.join(args.out, 'SUMMARY.md'), 'w', encoding='utf-8') as fh:
        fh.write('\n'.join(lines) + '\n')
    print('\n%s' % '\n'.join(lines))
    print('\n-> %s' % args.out)
    return 0


if __name__ == '__main__':
    sys.exit(main())
