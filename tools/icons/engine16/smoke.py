# -*- coding: utf-8 -*-
"""Smoke test: one text2img at the card's recommended settings.

Verifies the whole chain end to end before touching the four review items:
load fp16 on CUDA, 256x256, 30 steps, guidance 9, empty negative, DPM-Solver++,
fold 16x16 blocks, key magenta out.
"""
import os
import sys
import time

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from engine16 import Engine16, plate_suspicious   # noqa: E402

OUT = os.path.join(HERE, 'out', 'smoke')
PROMPT = 'copper sword'


def main():
    os.makedirs(OUT, exist_ok=True)
    t0 = time.perf_counter()
    eng = Engine16()
    print('load %.1fs' % (time.perf_counter() - t0))
    try:
        t0 = time.perf_counter()
        tile = eng.text2img(PROMPT, seed=7)
        print('first tile %.1fs' % (time.perf_counter() - t0))
        Image.fromarray(tile).save(os.path.join(OUT, 'copper_sword.png'))

        t0 = time.perf_counter()
        for s in (11, 21):
            t = eng.text2img(PROMPT, seed=s)
            Image.fromarray(t).save(os.path.join(OUT, 'copper_sword_%d.png' % s))
        print('hot 2 tiles %.1fs (%.2fs each)'
              % (time.perf_counter() - t0, (time.perf_counter() - t0) / 2))

        tiles = [np.asarray(Image.open(os.path.join(OUT, f)))
                 for f in sorted(os.listdir(OUT)) if f.endswith('.png')]
        S, P = 8, 8
        W = (16 * S + P) * len(tiles) + P
        canvas = Image.new('RGBA', (W, 16 * S + 2 * P), (55, 55, 60, 255))
        for i, t in enumerate(tiles):
            im = Image.fromarray(t).resize((16 * S, 16 * S), Image.NEAREST)
            canvas.alpha_composite(im, (P + i * (16 * S + P), P))
        canvas.save(os.path.join(OUT, 'smoke.png'))

        for f in sorted(os.listdir(OUT)):
            if not f.endswith('.png') or f == 'smoke.png':
                continue
            a = np.asarray(Image.open(os.path.join(OUT, f)))
            al = a[..., 3]
            print('%-22s opaque %3d/%d  colours %2d  suspicious=%s'
                  % (f, int((al > 0).sum()), al.size,
                     len(np.unique(a[al > 0][:, :3], axis=0)),
                     plate_suspicious(a)))
    finally:
        eng.close()


if __name__ == '__main__':
    main()
