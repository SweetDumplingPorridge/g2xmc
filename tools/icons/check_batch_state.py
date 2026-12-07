# -*- coding: utf-8 -*-
"""check_batch_state.py -- the three resume cases the review asked to be verified.

Review (issue #9, this round), on `run_batch.py`:
  "当前换用空的 --out 仍可能把项目记作完成；输入字段是资源名而不是 PNG 内容摘要；
   缺图时 --dry-run 也会写状态。"
  and the acceptance it wants:
  "用两个临时输出目录、同名改 PNG 内容、缺图 dry-run 三个不跑 GPU 的用例验收：
   状态按输出目录隔离，跳过前确认候选文件存在且可读，输入按字节哈希，dry-run 不落盘。"

Four cases (the fourth is the "候选文件存在且可读" half of the same requirement):

  1. two temp output directories   -> a fresh --out never inherits done marks
  2. same name, changed PNG bytes  -> the key follows the content, so it re-runs
  3. missing reference under        -> nothing is written, not even a record
     --dry-run
  4. candidate deleted             -> the done mark is not trusted, it re-runs

No GPU, no model, no network: the engine, the palette builder and the index->RGBA
conversion are injected as stubs, and the reference icons live in a temp tree
pointed to by --icon-root.

  D:\\G2AI\\venv-mc16\\Scripts\\python.exe tools\\icons\\check_batch_state.py
"""
import contextlib
import io
import json
import os
import shutil
import sys
import tempfile

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import run_batch                                    # noqa: E402

PALETTE = [(200, 60, 60), (60, 120, 200), (60, 180, 90), (220, 200, 70)]
N = 4

RESULTS = []


def check(name, cond, detail=''):
    RESULTS.append((name, bool(cond), detail))
    print('%s %-46s %s' % ('PASS' if cond else 'FAIL', name, detail))
    return bool(cond)


# ---------------------------------------------------------------- stubs
class FakeEngine(object):
    device = 'cpu-stub'
    calls = 0

    def generate(self, prompt, palette, n=4, seed=0, guide=None, steps=12, cfg=3.0,
                 **kw):
        FakeEngine.calls += 1
        return [(seed + k) % len(palette) for k in range(n)]


def fake_prepare(uid, row, src_path):
    return None, PALETTE, np.zeros((16, 16), np.uint8), dict(subject_share=0.5)


def fake_to_rgba(indices, palette):
    a = np.zeros((16, 16, 4), np.uint8)
    a[..., :3] = np.array(palette[int(indices) % len(palette)], np.uint8)
    a[..., 3] = 255
    a[0, :, 3] = 0                       # keep one clear border row, like a real sprite
    return a


def go(argv):
    buf = io.StringIO()
    with contextlib.redirect_stdout(buf):
        code, summary = run_batch.run(argv, prepare_fn=fake_prepare,
                                      engine_factory=FakeEngine,
                                      to_rgba_fn=fake_to_rgba)
    return code, summary, buf.getvalue()


def write_icon(path, colour):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.new('RGBA', (64, 64), colour + (255,)).save(path)


def main():
    tmp = tempfile.mkdtemp(prefix='g2xmc-batch-state-')
    icons = os.path.join(tmp, 'icons')
    prompts = os.path.join(tmp, 'prompts.jsonl')
    try:
        # ---- two items, two reference icons ------------------------------
        rows = [dict(id=101, name='alpha', icon='cat/alpha.png', positive='a sprite'),
                dict(id=102, name='beta', icon='cat/beta.png', positive='a sprite')]
        for r in rows:
            write_icon(os.path.join(icons, *r['icon'].split('/')), (120, 120, 120))
        with open(prompts, 'w', encoding='utf-8') as fh:
            for r in rows:
                fh.write(json.dumps(r, ensure_ascii=False) + '\n')

        base = ['--prompts', prompts, '--icon-root', icons, '--n', str(N)]

        # ---- case 1: two output directories -----------------------------
        d1 = os.path.join(tmp, 'out1')
        d2 = os.path.join(tmp, 'out2')
        _, s1, _ = go(base + ['--out', d1])
        check('case1 first run marks both items done',
              s1['done'] == 2 and s1['skipped'] == 0, 'done=%d skipped=%d'
              % (s1['done'], s1['skipped']))

        _, s2, _ = go(base + ['--out', d2])
        check('case1 a fresh --out does NOT inherit done marks',
              s2['done'] == 2 and s2['skipped'] == 0, 'done=%d skipped=%d'
              % (s2['done'], s2['skipped']))

        _, s3, _ = go(base + ['--out', d1])
        check('case1 re-running the same --out resumes both',
              s3['done'] == 0 and s3['skipped'] == 2, 'done=%d skipped=%d'
              % (s3['done'], s3['skipped']))

        check('case1 each output directory has its own state file',
              os.path.exists(os.path.join(d1, 'state.json'))
              and os.path.exists(os.path.join(d2, 'state.json'))
              and not os.path.exists(os.path.join(run_batch.OUT_ROOT, 'state.json.tmp')))

        st1 = json.load(open(os.path.join(d1, 'state.json'), encoding='utf-8'))
        check('case1 candidates written as 16x16 RGBA',
              Image.open(os.path.join(d1, '0101', 'candidate_0.png')).size == (16, 16))

        # ---- case 2: same name, different bytes -------------------------
        d3 = os.path.join(tmp, 'out3')
        _, s4, _ = go(base + ['--ids', '101', '--out', d3])
        key_before = json.load(open(os.path.join(d3, 'state.json'), encoding='utf-8'))['101']['key']
        write_icon(os.path.join(icons, 'cat', 'alpha.png'), (30, 200, 240))   # same path
        _, s5, _ = go(base + ['--ids', '101', '--out', d3])
        key_after = json.load(open(os.path.join(d3, 'state.json'), encoding='utf-8'))['101']['key']
        check('case2 changed PNG bytes force a re-run, not a skip',
              s5['done'] == 1 and s5['skipped'] == 0, 'done=%d skipped=%d'
              % (s5['done'], s5['skipped']))
        check('case2 the state key follows the content digest',
              key_before != key_after, '%s -> %s' % (key_before, key_after))

        # ---- case 3: missing reference under --dry-run ------------------
        d4 = os.path.join(tmp, 'out4')
        bad = os.path.join(tmp, 'bad.jsonl')
        with open(bad, 'w', encoding='utf-8') as fh:
            fh.write(json.dumps(dict(id=999, name='ghost', icon='cat/ghost.png',
                                     positive='x'), ensure_ascii=False) + '\n')
        _, s6, out6 = go(['--prompts', bad, '--icon-root', icons, '--dry-run',
                          '--out', d4])
        check('case3 missing reference is isolated, not fatal',
              s6['missing'] == 1, 'missing=%d' % s6['missing'])
        check('case3 --dry-run writes no state file at all',
              not os.path.exists(os.path.join(d4, 'state.json')),
              'isolate line: %s' % ('[isolate]' in out6))
        check('case3 --dry-run writes no candidate directory',
              not os.path.exists(os.path.join(d4, '0999')))

        # also: a real (non-dry) run may record the missing reference
        d5 = os.path.join(tmp, 'out5')
        go(['--prompts', bad, '--icon-root', icons, '--out', d5])
        st5 = json.load(open(os.path.join(d5, 'state.json'), encoding='utf-8'))
        check('case3 a real run does record the missing reference',
              st5.get('999', {}).get('status') == 'missing-reference')

        # ---- case 4: candidate deleted ----------------------------------
        d6 = os.path.join(tmp, 'out6')
        _, s7, _ = go(base + ['--ids', '101', '--out', d6])
        victim = os.path.join(d6, '0101', 'candidate_1.png')
        os.remove(victim)
        _, s8, out8 = go(base + ['--ids', '101', '--out', d6])
        check('case4 a missing candidate invalidates the done mark',
              s8['done'] == 1 and s8['skipped'] == 0, 'done=%d skipped=%d'
              % (s8['done'], s8['skipped']))
        check('case4 the re-run reports why',
              '[redo]' in out8 and 'candidate_1.png missing' in out8)
        check('case4 the candidate is restored',
              os.path.exists(victim) and os.path.getsize(victim) > 0)

    finally:
        shutil.rmtree(tmp, ignore_errors=True)

    bad_n = sum(1 for _, ok, _ in RESULTS if not ok)
    print()
    print('%d checks, %d failed' % (len(RESULTS), bad_n))
    return 0 if bad_n == 0 else 1


if __name__ == '__main__':
    sys.exit(main())
