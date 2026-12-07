# -*- coding: utf-8 -*-
"""run_batch.py -- one command for the whole batch (pixy engine).

  python tools/icons/run_batch.py --dry-run
  python tools/icons/run_batch.py --limit 3
  python tools/icons/run_batch.py --ids 1,15,168
  python tools/icons/run_batch.py --manifest trial
  python tools/icons/run_batch.py --out out/pixy_r2      # separate state per dir
  python tools/icons/run_batch.py                        # everything, resumable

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

Resume contract (rewritten after the review of issue #9):
  * the state file lives **inside --out**, so pointing at a fresh directory can
    never inherit another directory's "done" marks;
  * the key digests the **bytes of the PNG**, not the resource name -- two items
    can share a resource name (60 of them do, all upgrade parts) while two
    revisions of the same name must not be treated as the same input;
  * a "done" is only trusted after every candidate file is present, non-empty and
    decodable as 16x16 -- a deleted or truncated candidate forces a re-run;
  * `--dry-run` writes nothing at all, not even a missing-reference record;
  * a re-run never overwrites an approved image.

Bad input is isolated and recorded, and the batch continues. Writes are
temp-then-rename; nothing outside --out is touched.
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

from pixelate import reference_silhouette        # noqa: F401  (kept for parity)
import pixy

PROMPTS = os.path.join(HERE, 'prompts', 'prompts.jsonl')
OUT_ROOT = os.path.join(HERE, 'out', 'pixy')
TRIAL = os.path.join(HERE, 'comfyui', 'trial_manifest.json')
MODEL_TAG = 'harryfrz/pixy@step8000'
SEED = 20261206
N_CANDIDATES = 4
# Bump this whenever `build_input` (palette/guide/mask), the sampler settings or any
# post-processing changes. The review's remaining point on the resume logic was that
# the key covered the model, seed and prompts but not the *input pipeline*, so a
# logic change could hand back old candidates as if they were new results. With the
# version in the key, that cannot happen: every item's key changes and the batch
# redoes it. It also means changing this constant deliberately orphans the previous
# state -- which is the intent, hence the versioned output directory convention
# (`out/pixy_r36_v1`, and the next one gets a new name).
PIPELINE_VERSION = 'pixy-gen2'


def sha(obj, n=12):
    return hashlib.sha256(json.dumps(obj, sort_keys=True, ensure_ascii=False)
                          .encode('utf-8')).hexdigest()[:n]


def file_sha256(path, chunk=1 << 20):
    """Digest the file's bytes. Used instead of the resource name as the input key."""
    h = hashlib.sha256()
    with open(path, 'rb') as fh:
        while True:
            b = fh.read(chunk)
            if not b:
                break
            h.update(b)
    return h.hexdigest()[:16]


def state_path(out_root):
    return os.path.join(out_root, 'state.json')


def load_state(path):
    if os.path.exists(path):
        with open(path, encoding='utf-8') as fh:
            return json.load(fh)
    return {}


def save_state(path, state):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + '.tmp'
    with open(tmp, 'w', encoding='utf-8') as fh:
        json.dump(state, fh, ensure_ascii=False, indent=1, sort_keys=True)
    os.replace(tmp, path)


def write_atomic(path, data, binary=True):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + '.tmp'
    with open(tmp, 'wb' if binary else 'w', **({} if binary else {'encoding': 'utf-8'})) as fh:
        fh.write(data)
    os.replace(tmp, path)


def verify_outputs(outdir, n):
    """A recorded 'done' is only trusted if its candidates are really there.

    Review finding: the old skip path looked at the state key alone, so a run that
    had its output directory wiped (or a candidate deleted) still reported the item
    as finished. Now every candidate must exist, be non-empty and decode as a
    16x16 RGBA sprite; otherwise the item is redone.
    """
    for k in range(n):
        p = os.path.join(outdir, 'candidate_%d.png' % k)
        if not os.path.exists(p):
            return False, 'candidate_%d.png missing' % k
        if os.path.getsize(p) == 0:
            return False, 'candidate_%d.png empty' % k
        try:
            with Image.open(p) as im:
                im.load()
                if im.size != (16, 16):
                    return False, 'candidate_%d.png is %s' % (k, im.size)
                if im.mode not in ('RGBA', 'LA', 'P'):
                    return False, 'candidate_%d.png mode %s' % (k, im.mode)
        except Exception as exc:                     # noqa: BLE001 - any decode error
            return False, 'candidate_%d.png unreadable: %s' % (k, str(exc)[:60])
    return True, ''


def prepare(uid, row, src_path):
    """Palette + guide + mask meta from the original icon, restricted to the subject.

    `b5b09aa` changed `build_input.build()` to return a third value (the mask meta:
    subject share, border occupancy, a plate-suspicion flag) and updated
    `review_sheets.py` but not this caller, so the pixy batch died with
    "too many values to unpack". Found by running it, not by reading it.
    """
    import build_input
    src = Image.open(src_path).convert('RGBA')
    palette, guide, meta = build_input.build(src_path)
    return src, palette, guide, meta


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


def build_argparser(description=__doc__):
    ap = argparse.ArgumentParser(description=description,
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
    ap.add_argument('--prompts', default=PROMPTS)
    # the reference icons normally come from export/icons; the state-machine test
    # points this at a temp tree so it never writes into the repo
    ap.add_argument('--icon-root', default=os.path.join(REPO, 'export', 'icons'))
    return ap


def run(argv=None, prepare_fn=None, engine_factory=None, to_rgba_fn=None):
    """Run the batch. The three hooks exist so the state machine can be tested
    without a GPU or a model: production callers leave them as None."""
    args = build_argparser().parse_args(argv)
    prepare_fn = prepare_fn or prepare
    engine_factory = engine_factory or pixy.Pixy
    to_rgba_fn = to_rgba_fn or pixy.to_rgba

    rows = [json.loads(l) for l in open(args.prompts, encoding='utf-8')]
    by_id = {r['id']: r for r in rows}
    if args.ids:
        wanted = [int(x) for x in args.ids.split(',') if x.strip()]
    elif args.manifest == 'trial':
        wanted = json.load(open(TRIAL, encoding='utf-8'))['ids']
    else:
        wanted = [r['id'] for r in rows]
    if args.limit:
        wanted = wanted[:args.limit]

    spath = state_path(args.out)                 # state is per output directory
    state = load_state(spath) if not args.dry_run else {}
    engine = None
    done = skipped = failed = missing = 0
    t_all = time.time()
    summary = dict(done=0, skipped=0, failed=0, missing=0, dry_run=bool(args.dry_run),
                   out=args.out, state=spath, items=[])

    for uid in wanted:
        row = by_id.get(uid)
        if row is None:
            print('[skip]   %4d has no prompt row' % uid)
            failed += 1
            summary['items'].append(dict(id=uid, result='no-prompt'))
            continue

        src_path = os.path.join(args.icon_root, *row['icon'].split('/'))
        outdir = os.path.join(args.out, '%04d' % uid)

        if not os.path.exists(src_path):
            print('[isolate] %4d  missing reference: %s' % (uid, row['icon']))
            missing += 1
            summary['items'].append(dict(id=uid, result='missing-reference'))
            if not args.dry_run:                 # dry-run must not persist anything
                state[str(uid)] = dict(status='missing-reference', name=row['name'],
                                       icon=row['icon'])
                save_state(spath, state)
            continue

        key = sha({'id': uid, 'icon_sha256': file_sha256(src_path),
                   'pipeline': PIPELINE_VERSION,
                   'prompt': row['positive'], 'model': MODEL_TAG, 'seed': args.seed,
                   'n': args.n, 'steps': args.steps, 'cfg': args.cfg})

        if not args.force and state.get(str(uid), {}).get('key') == key \
                and state[str(uid)].get('status') == 'done':
            ok, why = verify_outputs(outdir, args.n)
            if ok:
                print('[resume] %4d  %s' % (uid, row['name']))
                skipped += 1
                summary['items'].append(dict(id=uid, result='skipped'))
                continue
            print('[redo]   %4d  %s (%s)' % (uid, row['name'], why))

        if args.dry_run:
            print('[dry-run] %4d  %s' % (uid, row['name']))
            summary['items'].append(dict(id=uid, result='dry-run'))
            continue

        if engine is None:
            engine = engine_factory()
            print('pixy loaded on %s' % getattr(engine, 'device', '?'))

        t0 = time.time()
        try:
            src, palette, guide, meta = prepare_fn(uid, row, src_path)
            idx = engine.generate(row['positive'], palette, n=args.n, seed=args.seed,
                                  guide=guide, steps=args.steps, cfg=args.cfg)
        except Exception as exc:                 # noqa: BLE001 - isolate and continue
            print('[fail]   %4d  %s: %s' % (uid, row['name'], str(exc)[:140]))
            state[str(uid)] = dict(key=key, status='failed', name=row['name'],
                                   error=str(exc)[:300])
            save_state(spath, state)
            failed += 1
            summary['items'].append(dict(id=uid, result='failed', error=str(exc)[:140]))
            continue

        sprites = []
        try:
            for k, one in enumerate(idx):
                rgba = to_rgba_fn(one, palette)
                buf = io.BytesIO()
                Image.fromarray(rgba).save(buf, format='PNG')
                write_atomic(os.path.join(outdir, 'candidate_%d.png' % k), buf.getvalue())
                sprites.append(rgba)
            sh = os.path.join(outdir, 'sheet.png')
            sheet(sprites, sh)
            write_atomic(os.path.join(outdir, 'palette.json'),
                         json.dumps([[int(x) for x in c] for c in palette]), binary=False)
        except Exception as exc:                 # noqa: BLE001
            print('[fail]   %4d  %s: write %s' % (uid, row['name'], str(exc)[:140]))
            state[str(uid)] = dict(key=key, status='failed', name=row['name'],
                                   error='write: ' + str(exc)[:280])
            save_state(spath, state)
            failed += 1
            summary['items'].append(dict(id=uid, result='failed', error='write'))
            continue

        ok, why = verify_outputs(outdir, args.n)
        if not ok:                               # do not record a done we cannot back up
            print('[fail]   %4d  %s: %s' % (uid, row['name'], why))
            state[str(uid)] = dict(key=key, status='failed', name=row['name'], error=why)
            save_state(spath, state)
            failed += 1
            summary['items'].append(dict(id=uid, result='failed', error=why))
            continue

        rec = dict(key=key, status='done', name=row['name'], icon=row['icon'],
                   seconds=round(time.time() - t0, 2), palette_size=int(len(palette)),
                   mask=meta if isinstance(meta, dict) else None,
                   sprite=report_sprite(Image.fromarray(sprites[0])))
        state[str(uid)] = rec
        save_state(spath, state)
        print('[ok]     %4d  %-24s %5.2fs  pal=%2d  %s' % (
            uid, row['name'], rec['seconds'], rec['palette_size'],
            ' '.join('%s=%s' % kv for kv in rec['sprite'].items())))
        done += 1
        summary['items'].append(dict(id=uid, result='done', seconds=rec['seconds']))

    elapsed = time.time() - t_all
    print()
    print('done=%d skipped=%d failed=%d missing=%d elapsed=%.1fs'
          % (done, skipped, failed, missing, elapsed))
    if done and not args.dry_run:
        avg = elapsed / done
        print('mean %.2fs per item; 1516 items ~ %.0f min' % (avg, avg * 1516 / 60))

    summary.update(done=done, skipped=skipped, failed=failed, missing=missing,
                   elapsed=round(elapsed, 2))
    return (0 if failed == 0 and missing == 0 else 2), summary


def main():
    code, _ = run()
    return code


if __name__ == '__main__':
    sys.exit(main())
