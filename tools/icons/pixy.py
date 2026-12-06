# -*- coding: utf-8 -*-
"""pixy.py -- drive harryfrz/pixy (MIT) from this repo.

Why this model instead of SDXL+LoRA
-----------------------------------
pixy outputs 16x16 *natively*, and only in the palette you hand it: every pixel is
either transparent or one of your colours. That removes the whole
"downsample the big picture" problem -- the earlier SDXL route drew ~384 cells of
detail and no resampling turned that into clean pixels.

The published numbers also matter here: **image -> sprite is 95.7% pixel-exact**
on held-out subjects, versus 69.9% for text-only. We always have the original
icon, so we take the image-guided path and use text only as a nudge.

Weights live outside the repo (see docs / tools registry). Expected layout:
    D:\\G2AI\\pixy\\pytorch\\model.safetensors  (+ model.py, config.json)
    D:\\G2AI\\pixy\\config.json                (text_encoder section)
"""
import io
import json
import os
import sys

import numpy as np
import torch

PIXY_HOME = os.environ.get('G2_PIXY_HOME', r'D:\G2AI\pixy')
N_PIX = 256
MASK = -1


def _add_path():
    p = os.path.join(PIXY_HOME, 'pytorch')
    if p not in sys.path:
        sys.path.insert(0, p)


_add_path()

_M1 = torch.tensor([[0.4122214708, 0.5363325363, 0.0514459929],
                    [0.2119034982, 0.6806995451, 0.1073969566],
                    [0.0883024619, 0.2817188376, 0.6299787005]])
_M2 = torch.tensor([[0.2104542553, 0.7936177850, -0.0040720468],
                    [1.9779984951, -2.4285922050, 0.4505937099],
                    [0.0259040371, 0.7827717662, -0.8086757660]])


def srgb_to_oklab(rgb):
    lin = torch.where(rgb <= 0.04045, rgb / 12.92, ((rgb + 0.055) / 1.055) ** 2.4)
    lms = lin @ _M1.T
    lms = torch.sign(lms) * lms.abs().pow(1.0 / 3.0)
    return lms @ _M2.T


class Pixy(object):
    """Loaded model + CLIP text tower. Reuse one instance for a whole batch."""

    def __init__(self, device='cuda'):
        self.device = torch.device(device if torch.cuda.is_available() else 'cpu')
        self.model, self.cfg = self._load()
        from transformers import AutoTokenizer, CLIPTextModel
        te = self.cfg['text_encoder']
        self.tok = AutoTokenizer.from_pretrained(te['name'])
        self.text_model = CLIPTextModel.from_pretrained(te['name']).to(self.device).eval()
        self.max_len = te['max_length']
        self.p_max = self.cfg['model_cfg']['p_max']

    def _load(self):
        from model import ModelConfig, PaletteSpriteModel
        from safetensors.torch import load_file
        cfg = json.load(open(os.path.join(PIXY_HOME, 'pytorch', 'config.json'),
                             encoding='utf-8'))
        model = PaletteSpriteModel(ModelConfig(**cfg['model_cfg']))
        model.load_state_dict(load_file(os.path.join(PIXY_HOME, 'pytorch',
                                                     'model.safetensors')))
        return model.to(self.device).eval(), cfg

    # ---------------------------------------------------------------- text
    @torch.no_grad()
    def _text(self, prompt, n):
        enc = self.tok([prompt] * n, padding='max_length', max_length=self.max_len,
                       truncation=True, return_tensors='pt')
        out = self.text_model(input_ids=enc['input_ids'].to(self.device),
                              attention_mask=enc['attention_mask'].to(self.device))
        feats = torch.cat([out.pooler_output[:, None], out.last_hidden_state], 1).float()
        mask = torch.cat([torch.ones_like(enc['attention_mask'][:, :1]),
                          enc['attention_mask']], 1).bool()
        return feats, mask

    # -------------------------------------------------------------- sample
    def _gumbel(self, shape, gen):
        u = torch.rand(shape, device='cpu', generator=gen).to(self.device)
        return -torch.log(-torch.log(u.clamp(1e-9, 1 - 1e-9)))

    @torch.no_grad()
    def sample(self, text, text_mask, pal_lab, pal_valid, guide=None, has_guide=None,
               steps=12, cfg=3.0, temperature=1.0, choice_noise=2.0, seed=0):
        import math
        B, dev = pal_lab.shape[0], pal_lab.device
        gen = torch.Generator().manual_seed(seed)
        pix = torch.full((B, N_PIX), MASK, dtype=torch.long, device=dev)
        n0 = (pix == MASK).sum(1)
        text_mask = text_mask.to(dev)
        T, M = torch.cat([text, text]), torch.cat([text_mask, text_mask])
        D = torch.cat([torch.zeros(B, dtype=torch.bool, device=dev),
                       torch.ones(B, dtype=torch.bool, device=dev)])
        L, V = pal_lab.repeat(2, 1, 1), pal_valid.repeat(2, 1)
        # guide/has_guide are per-sample: broadcast one guide to the whole batch,
        # then duplicate for the unconditional branch like the official script does
        G = guide.expand(2 * B, N_PIX, 4).contiguous() if guide is not None else None
        H = has_guide.repeat(2).to(dev) if has_guide is not None else None
        for s in range(steps):
            masked = pix == MASK
            if not masked.any():
                break
            c, u = self.model(T, M, D, L, V, pix.repeat(2, 1), G, H).split(B)
            logits = (u + cfg * (c - u)) / max(temperature, 1e-4)
            logp = logits.log_softmax(-1)
            x = (logp + self._gumbel(logp.shape, gen)).argmax(-1)
            conf = logp.gather(-1, x[..., None])[..., 0]
            anneal = choice_noise * (1.0 - (s + 1) / steps)
            if anneal > 0:
                conf = conf + anneal * self._gumbel(conf.shape, gen)
            conf = torch.where(masked, conf, torch.full_like(conf, float('inf')))
            n_keep = (n0.float() * math.cos(0.5 * math.pi * (s + 1) / steps)).floor().long()
            if s == steps - 1:
                n_keep = torch.zeros_like(n_keep)
            rank = conf.argsort(1).argsort(1)
            new = torch.where(masked, x, pix)
            pix = torch.where(masked & (rank < n_keep[:, None]),
                              torch.full_like(pix, MASK), new)
        return pix

    # ------------------------------------------------------------ public
    def generate(self, prompt, palette, n=4, seed=0, guide=None, steps=12, cfg=3.0,
                 temperature=1.0):
        """guide: optional (n, 16, 16, 4) uint8 RGBA array. Returns (n,16,16) indices."""
        k = len(palette)
        if not 1 <= k <= self.p_max:
            raise ValueError('palette needs 1..%d colours, got %d' % (self.p_max, k))
        text, mask = self._text(prompt, n)
        lab = torch.zeros(n, self.p_max, 3)
        lab[:, :k] = srgb_to_oklab(torch.from_numpy(np.asarray(palette)).float() / 255)
        valid = (torch.arange(self.p_max)[None] < k).expand(n, -1).contiguous()

        g = h = None
        if guide is not None:
            a = np.asarray(guide)
            if a.ndim == 4:                      # (n,16,16,4) -> first sample drives the batch
                a = a[0]
            a = a.astype(np.float32)
            rgb = torch.from_numpy(a[..., :3] / 255.0)
            alpha = torch.from_numpy((a[..., 3:4] > 127).astype(np.float32))
            lab_pix = srgb_to_oklab(rgb.reshape(-1, 3)).reshape(1, N_PIX, 3)
            g = torch.cat([lab_pix, alpha.reshape(1, N_PIX, 1)], -1).to(self.device)
            h = torch.ones(n, dtype=torch.bool, device=self.device)

        pix = self.sample(text, mask, lab.to(self.device), valid.to(self.device),
                          guide=g, has_guide=h, seed=seed, steps=steps, cfg=cfg,
                          temperature=temperature)
        return pix.view(n, 16, 16).cpu().numpy()


def to_rgba(indices, palette):
    """indices (16,16) -> RGBA uint8; 0 is transparent, k is palette[k-1]."""
    pal = np.vstack([np.zeros((1, 3), np.uint8), np.asarray(palette, np.uint8)])
    idx = np.asarray(indices)
    out = np.zeros(idx.shape + (4,), np.uint8)
    out[..., :3] = pal[idx]
    out[..., 3] = (idx > 0) * 255
    return out


def palette_from_image(img, max_colours=32, mask=None):
    """Median-cut palette taken from the subject pixels only.

    Two reasons the background must be excluded:

      * the exported icons are fully opaque (the decoder kept DXT1's 1-bit alpha
        as 255), so the near-black vignette is ordinary pixels to a naive palette;
      * including it wasted up to 40% of the 32 slots on shades of black
        (measured: 6 slots on 1440, 13 on 1247, 15 on 168) and the model then
        painted the sprite with those.

    `mask` is an optional boolean array selecting subject pixels (16x16 or the
    image's own size).
    """
    from PIL import Image
    a = np.asarray(img.convert('RGBA'))
    px = a[..., :3].reshape(-1, 3)
    if mask is not None:
        m = np.asarray(mask)
        if m.shape != a.shape[:2]:
            m = np.asarray(Image.fromarray((m > 0).astype(np.uint8) * 255)
                           .resize((a.shape[1], a.shape[0]), Image.NEAREST)) > 127
        sel = px[m.reshape(-1)]
        if len(sel):
            px = sel
    strip = Image.fromarray(np.repeat(px[None, :, :], 4, axis=0))
    q = strip.quantize(colors=max_colours, method=Image.MEDIANCUT, dither=Image.NONE)
    raw = q.getpalette()[:max_colours * 3]
    pal = np.array(raw, np.uint8).reshape(-1, 3)
    counts = q.getcolors() or []
    counts.sort(reverse=True)
    keep = [pal[i] for _, i in counts if i < len(pal)]
    return np.array(keep[:max_colours], np.uint8)
