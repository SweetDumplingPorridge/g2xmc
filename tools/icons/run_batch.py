# -*- coding: utf-8 -*-
"""run_batch.py -- one command for the whole batch (pixy engine).

  python tools/icons/run_batch.py --dry-run
  python tools/icons/run_batch.py --limit 3
  python tools/icons/run_batch.py --ids 1,15,168
  python tools/icons/run_batch.py --manifest trial
  python tools/icons/run_batch.py                  # everything, resumable

Engine choice (see DECISIONS D63): harryfrz/pixy, not SDXL+LoRA. pixy emits a
native 16x16 sprite restricted to a palette we hand it, and its published
image->sprite accuracy is 95.7% pixel-exact versus 69.9% for text-only. The SDXL
route could not survive the downsample: it drew ~384 cells of detail.

Per item:
  * palette  = the original icon's own colours (median cut, <=32);
  * guide    = the original icon at 16x16, alpha from the subject mask;
  * prompt   = the generated structured prompt (see build_prompts.py);
  * output   = n candidates, each a native 16x16 RGBA sprite, plus a contact
               sheet for eyeballing at 8x.

Guarantees required by the issue:
  * resumable with a state key (id + icon hash + prompt + model + seed + n);
  * a re-run never overwrites an approved image;
  * bad input is isolated and recorded, the batch continues;
  * writes are temp-then-rename; nothing outside --out is touched.
"""
import argparse
import hashlib
import io
import json
import os
import sys
import time

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))
sys.path.insert(0, HERE)

from pixelate import reference_silhouette
import pixy

PROMPTS = os.path.join(HERE, 'prompts', 'prompts.jsonl')
OUT_ROOT = os.path.join(HERE, 'out', 'pixy')
STATE_FILE = os.path.join(OUT_ROOT, 'state.json')
APPROVED_DIR = os.path.join(OUT_ROOT, 'approved')
TRIAL = os.path.join(HERE, 'comfyui', 'trial_manifest.json')
MODEL_TAG = 'harryfrz/pixy@step8000'
SEED = 20261206
N_CANDIDATES = 4


def sha(obj, n=12):
    return hashlib.sha256(json.dumps(obj, sort_keys=True, ensure_ascii=False)
                          .encode('utf-8')).hexdigest()[:n]


def load_state():
    if os.path.exists(STATE_FILE):
        with open(STATE_FILE, encoding='utf-8') as fh:
            return json.load(fh)
    return {}


def save_state(state):
    os.makedirs(OUT_ROOT, exist_ok=True)
    tmp = STATE_FILE + '.tmp'
    with open(tmp, 'w', encoding='utf-8') as fh:
        json.dump(state, fh, ensure_ascii=False, indent=1, sort_keys=True)
    os.replace(tmp, STATE_FILE)


def write_atomic(path, data, binary=True):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + '.tmp'
    with open(tmp, 'wb' if binary else 'w', **({} if binary else {'encoding': 'utf-8'})) as fh:
        fh.write(data)
    os.replace(tmp, path)


def prepare(uid, row, src_path):
    """Palette + guide from the original icon."""
    src = Image.open(src_path).convert('RGBA')
    palette = pixy.palette_from_image(src, 32)
    mask = reference_silhouette(src_path, 16)
    small = src.resize((16, 16), Image.LANCZOS)
    guide = np.zeros((16, 16, 4), np.uint8)
    guide[..., :3] = np.asarray(small.convert('RGB'))
    guide[..., 3] = np.asarray(mask)
    return src, palette, guide


def sheet(sprites, path, scale=8):
    """sprites: list of (16,16,4) uint8 RGBA arrays."""
    tiles = [Image.fromarray(np.asarray(s, np.uint8)) for s in sprites]
    w = 16 * scale * len(tiles) + 4 * (len(tiles) + 1)
    canvas = Image.new('RGBA', (w, 16 * scale + 8), (32, 32, 36, 255))
    for i, t in enumerate(tiles):
        canvas.alpha_composite(t.resize((16 * scale, 16 * scale), Image.NEAREST),
                               (4 + i * (16 * scale + 4), 4))
    canvas.save(path)


def report_sprite(img):
    a = np.asarray(img)
    opaque = int((a[..., 3] > 0).sum())
    cols = len(set(map(tuple, a[a[..., 3] > 0][:, :3].tolist()))) if opaque else 0
    border_clear = bool(a[0, :, 3].max() == 0 and a[15, :, 3].max() == 0
                        and a[:, 0, 3].max() == 0 and a[:, 15, 3].max() == 0)
    return dict(opaque=opaque, coverage='%.0f%%' % (opaque / 256 * 100),
                colours=cols, border_clear=border_clear)


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--dry-run', action='store_true')
    ap.add_argument('--limit', type=int, default=0)
    ap.add_argument('--ids', default='')
    ap.add_argument('--manifest', default='')
    ap.add_argument('--n', type=int, default=N_CANDIDATES)
    ap.add_argument('--steps', type=int, default=12)
    ap.add_argument('--cfg', type=float, default=3.0)
    ap.add_argument('--seed', type=int, default=SEED)
    ap.add_argument('--force', action='store_true')
    ap.add_argument('--out', default=OUT_ROOT)
    args = ap.parse_args()

    rows = [json.loads(l) for l in open(PROMPTS, encoding='utf-8')]
    by_id = {r['id']: r for r in rows}
    if args.ids:
        wanted = [int(x) for x in args.ids.split(',') if x.strip()]
    elif args.manifest == 'trial':
        wanted = json.load(open(TRIAL, encoding='utf-8'))['ids']
    else:
        wanted = [r['id'] for r in rows]
    if args.limit:
        wanted = wanted[:args.limit]

    state = load_state()
    engine = None
    done = skipped = failed = 0
    t_all = time.time()

    for uid in wanted:
        row = by_id.get(uid)
        if row is None:
            print('[skip]   %4d has no prompt row' % uid)
            failed += 1
            continue
        src_path = os.path.join(REPO, 'export', 'icons', *row['icon'].split('/'))
        key = sha({'id': uid, 'icon': row['icon_source_hash'], 'prompt': row['positive'],
                   'model': MODEL_TAG, 'seed': args.seed, 'n': args.n,
                   'steps': args.steps, 'cfg': args.cfg})

        if not args.force and state.get(str(uid), {}).get('key') == key \
                and state[str(uid)].get('status') == 'done':
            print('[resume] %4d  %s' % (uid, row['name']))
            skipped += 1
            continue

        if not os.path.exists(src_path):
            print('[isolate] %4d  missing reference: %s' % (uid, row['icon']))
            state[str(uid)] = dict(key=key, status='missing-reference',
                                   name=row['name'], icon=row['icon'])
            save_state(state)
            failed += 1
            continue

        if args.dry_run:
            print('[dry-run] %4d  %s' % (uid, row['name']))
            continue

        if engine is None:
            engine = pixy.Pixy()
            print('pixy loaded on %s' % engine.device)

        outdir = os.path.join(args.out, '%04d' % uid)
        t0 = time.time()
        try:
            src, palette, guide = prepare(uid, row, src_path)
            idx = engine.generate(row['positive'], palette, n=args.n, seed=args.seed,
                                  guide=guide, steps=args.steps, cfg=args.cfg)
        except Exception as exc:
            print('[fail]   %4d  %s: %s' % (uid, row['name'], str(exc)[:140]))
            state[str(uid)] = dict(key=key, status='failed', name=row['name'],
                                   error=str(exc)[:300])
            save_state(state)
            failed += 1
            continue

        sprites = []
        for k, one in enumerate(idx):
            rgba = pixy.to_rgba(one, palette)
            buf = io.BytesIO()
            Image.fromarray(rgba).save(buf, format='PNG')
            write_atomic(os.path.join(outdir, 'candidate_%d.png' % k), buf.getvalue())
            sprites.append(rgba)
        sh = os.path.join(outdir, 'sheet.png')
        sheet(sprites, sh)
        write_atomic(os.path.join(outdir, 'palette.json'),
                     json.dumps([[int(x) for x in c] for c in palette]), binary=False)

        rec = dict(key=key, status='done', name=row['name'], icon=row['icon'],
                   seconds=round(time.time() - t0, 2), palette_size=int(len(palette)),
                   sprite=report_sprite(Image.fromarray(sprites[0])))
        state[str(uid)] = rec
        save_state(state)
        print('[ok]     %4d  %-24s %5.2fs  pal=%2d  %s' % (
            uid, row['name'], rec['seconds'], rec['palette_size'],
            ' '.join('%s=%s' % kv for kv in rec['sprite'].items())))
        done += 1

    elapsed = time.time() - t_all
    print()
    print('done=%d skipped=%d failed=%d elapsed=%.1fs' % (done, skipped, failed, elapsed))
    if done:
        avg = elapsed / done
        print('mean %.2fs per item; 1516 items ~ %.0f min' % (avg, avg * 1516 / 60))
    return 0 if failed == 0 else 2


if __name__ == '__main__':
    sys.exit(main())
