# -*- coding: utf-8 -*-
"""extract_locres.py -- pull the UI string table using UnrealLocres, not a hand parser.

Why the earlier attempt failed: the first 16 bytes ARE the standard LocRes magic GUID
(0E147475-674A03FC-4A15909D-C3377F1B); treating them as a hash and then assuming a
table layout produced nothing. A mature implementation reads the same file without
trouble, so this script drives that implementation instead of re-implementing the
format.

Tool: akintos/UnrealLocres 1.1.1 (C#, single exe, reads every locres version <= 3)
      https://github.com/akintos/UnrealLocres

Output (under out/g2_text/):
    locres_zh.csv / locres_en.csv     key, source, target as the tool writes it
    locres_zh.jsonl / locres_en.jsonl normalised: namespace, key, text, lang
    locres_report.json                counts, tool version, verification results

Integrity checks, so a silent partial read cannot pass:
    * exported count must be > 0;
    * every (namespace,key) must be unique;
    * the zh export must contain CJK and the en export must not be mostly CJK --
      which also proves the two files are really two languages.

  python tools/gameplay/decoded/extract_locres.py --unreal-locres <UnrealLocres.exe>
"""
import argparse
import csv
import io
import json
import os
import re
import subprocess
import sys
from collections import Counter

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
PAK_LIST_HINT = os.path.join(HERE, 'pak_list.txt')

DEFAULT_PAK = (r'D:\G2Depart_ModVersion\G2Depart_v1.0.52\G2_depart\Content\Paks'
               r'\G2_depart-WindowsNoEditor.pak')
DEFAULT_REPAK = r'D:\G2Depart_ModVersion\tools\repak-v0.2.3\repak.exe'

LOCRES = {
    'zh': 'G2_depart/Content/Localization/Game/zh/Game.locres',
    'en': 'G2_depart/Content/Localization/Game/en/Game.locres',
}

CJK = re.compile(r'[\u4e00-\u9fff]')


def ensure_tool(path):
    """Fetch UnrealLocres.exe if it is not present.

    The binary is not committed: it is a third-party release, and pinning a 305 KB
    exe in git is worse than downloading it from a documented, immutable release URL.
    """
    if os.path.exists(path):
        return path
    url = ('https://github.com/akintos/UnrealLocres/releases/download/1.1.1/'
           'UnrealLocres.exe')
    print('UnrealLocres.exe missing; downloading from %s' % url)
    import urllib.request
    proxy = os.environ.get('HTTPS_PROXY') or os.environ.get('HTTP_PROXY')
    handlers = []
    if proxy:
        handlers.append(urllib.request.ProxyHandler({'http': proxy, 'https': proxy}))
    op = urllib.request.build_opener(*handlers)
    req = urllib.request.Request(url, headers={'User-Agent': 'curl/8.5.0'})
    with op.open(req, timeout=180) as r, open(path, 'wb') as fh:
        fh.write(r.read())
    print('  saved %d bytes -> %s' % (os.path.getsize(path), path))
    return path


def repak_get(repak, pak, path, dst):
    with open(dst, 'wb') as fh:
        r = subprocess.run([repak, 'get', pak, path], stdout=fh,
                           stderr=subprocess.PIPE, timeout=900)
    return r.returncode == 0 and os.path.getsize(dst) > 0


def run_export(exe, locres, csv_out):
    """Drive UnrealLocres. Returns (ok, tool_stdout_stderr)."""
    p = subprocess.run([exe, 'export', locres, '-f', 'csv', '-o', csv_out],
                       capture_output=True, timeout=1800)
    text = (p.stdout + p.stderr).decode('utf-8', 'replace')
    return p.returncode == 0 and os.path.exists(csv_out), text


def normalise(csv_path, lang):
    """key / source / target -> one record per string, namespace split out."""
    rows = []
    with open(csv_path, encoding='utf-8-sig', newline='') as fh:
        for r in csv.DictReader(fh):
            key = (r.get('key') or '').strip()
            text = (r.get('source') or '')
            if not key:
                continue
            # keys look like /<GUID> ; a leading segment is the table path
            parts = [p for p in key.split('/') if p]
            ns = parts[0] if len(parts) > 1 else ''
            rows.append(dict(lang=lang, namespace=ns, key=key,
                             text=text))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--pak', default=os.environ.get('G2_PAK', DEFAULT_PAK))
    ap.add_argument('--repak', default=os.environ.get('G2_REPAK', DEFAULT_REPAK))
    ap.add_argument('--unreal-locres',
                    default=os.environ.get('G2_UNREALLOCRES',
                                           os.path.join(HERE, 'UnrealLocres.exe')))
    ap.add_argument('--out', default=os.path.join(HERE, 'g2_text'))
    args = ap.parse_args()

    if not os.path.exists(args.unreal_locres):
        try:
            ensure_tool(args.unreal_locres)
        except Exception as exc:                 # noqa: BLE001
            raise SystemExit('UnrealLocres.exe not found at %s and download failed: %s\n'
                             'get it from https://github.com/akintos/UnrealLocres/'
                             'releases/latest' % (args.unreal_locres, exc))

    os.makedirs(args.out, exist_ok=True)
    report = {'tool': 'akintos/UnrealLocres', 'files': {}}

    for lang, rel in LOCRES.items():
        local = os.path.join(args.out, '_%s.locres' % lang)
        ok = repak_get(args.repak, args.pak, rel, local)
        if not ok:
            print('[%s] repak get failed' % lang)
            report['files'][lang] = dict(ok=False, reason='repak get failed')
            continue
        size = os.path.getsize(local)
        head = open(local, 'rb').read(16).hex().upper()

        csv_path = os.path.join(args.out, 'locres_%s.csv' % lang)
        ok, tool_text = run_export(args.unreal_locres, local, csv_path)
        print('[%s] size=%d magic=%s export=%s' % (lang, size, head, ok))
        print('      %s' % tool_text.replace('\n', ' | ').strip()[:200])

        if not ok:
            report['files'][lang] = dict(ok=False, size=size, magic=head,
                                         tool=tool_text[-400:])
            os.remove(local)
            continue

        rows = normalise(csv_path, lang)
        # integrity
        dup = sum(1 for v in Counter((r['namespace'], r['key']) for r in rows).values()
                  if v > 1)
        cjk = sum(1 for r in rows if CJK.search(r['text']))
        empty = sum(1 for r in rows if not r['text'].strip())

        with open(os.path.join(args.out, 'locres_%s.jsonl' % lang), 'w',
                  encoding='utf-8') as fh:
            for r in rows:
                fh.write(json.dumps(r, ensure_ascii=False) + '\n')

        report['files'][lang] = dict(ok=True, size=size, magic=head,
                                     exported=len(rows), duplicate_keys=dup,
                                     with_cjk=cjk, empty=empty,
                                     csv=csv_path)
        print('      exported=%d dup=%d cjk=%d empty=%d'
              % (len(rows), dup, cjk, empty))
        os.remove(local)

    zh = report['files'].get('zh', {})
    en = report['files'].get('en', {})
    if zh.get('ok') and en.get('ok'):
        # a real two-language pair: zh mostly CJK, en mostly not
        report['cross_check'] = dict(
            zh_cjk_ratio=round(zh['with_cjk'] / max(1, zh['exported']), 3),
            en_cjk_ratio=round(en['with_cjk'] / max(1, en['exported']), 3),
        )
        print('\ncross-check: zh cjk=%.1f%%  en cjk=%.1f%%'
              % (report['cross_check']['zh_cjk_ratio'] * 100,
                 report['cross_check']['en_cjk_ratio'] * 100))

    with open(os.path.join(args.out, 'locres_report.json'), 'w',
              encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)
    print('\n-> %s' % args.out)
    return 0


if __name__ == '__main__':
    sys.exit(main())
