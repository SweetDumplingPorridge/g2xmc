# -*- coding: utf-8 -*-
"""engine16.py -- drive yuuki14202028/minecraft-item-16px (SD 1.5 full fine-tune).

Why this engine
---------------
Unlike pixy (which paints an arbitrary palette straight at 16x16), this model is
a Stable Diffusion 1.5 UNet fine-tuned on 369k 16x16 Minecraft *item* textures
that were upscaled x16 with nearest-neighbour. The output is a 256x256 image that
only ever varies on a 16px grid, so folding each 16x16 block back to one pixel
recovers the real sprite.

Three hard rules from the model card, all of which are easy to get wrong:

  1. generate at 256x256, then **block-average fold to 16x16** (no resampling);
  2. transparency is **magenta (255,0,255)** in the RGB output -- key it out with
     a generous tolerance, because anti-aliasing bleeds the key colour;
  3. **negative prompt must be empty**. The unconditional path is the empty
     string (10% caption dropout), so a "blurry, watermark..." negative pushes
     the model off its own distribution and injects noise.

Recommended sampling is 256px / guidance 9.0 / 30 steps / DPM-Solver++.

Weights are NOT in the repo. Layout expected:
    D:\\G2AI\\mc-item-16px\\   (diffusers snapshot: unet/, vae/, text_encoder/, ...)

img2img (SDEdit, see `sketch2tex.py` upstream) is the mode the issue asks for: we
supply a clean 16x16 transparent sketch upscaled x16 and let the model add
shading/texture. `strength` decides how much of the sketch survives.
"""
import os

import numpy as np
import torch

MODEL_HOME = os.environ.get('G2_MC16_HOME', r'D:\G2AI\mc-item-16px')
BG = np.array([255, 0, 255], dtype=np.int16)
NEGATIVE = ''            # must stay empty, see rule 3 above
UPSCALE = 16


def fold_to_tile(image, size=16):
    """256px magenta-keyed RGB -> 16x16 RGB, by block averaging.

    Averaging is what the card prescribes: every training pixel was a flat 16x16
    block, so the mean of a block is the original colour. No nearest/box filter
    guessing, no gamma correction.
    """
    a = np.asarray(image.convert('RGB'), dtype=np.float32)
    c = a.shape[0] // size
    rgb = a.reshape(size, c, size, c, 3).mean(axis=(1, 3))
    return np.clip(rgb.round(), 0, 255).astype(np.uint8)


def key_out(rgb, tol=100):
    """16x16 RGB -> RGBA, magenta keyed to alpha 0.

    `tol` is a sum of absolute channel differences and is deliberately large:
    the VAE blurs the key colour, so near-magenta pixels are common. The card's
    reference implementation uses 100 as well.
    """
    a = np.asarray(rgb, np.int16)
    alpha = np.where(np.abs(a - BG).sum(axis=2) <= tol, 0, 255).astype(np.uint8)
    out = np.zeros(a.shape[:2] + (4,), np.uint8)
    out[..., :3] = a.astype(np.uint8)
    out[..., 3] = alpha
    return out


def fill_alpha(rgb, alpha):
    """Composite magenta behind an RGBA sketch, for img2img input."""
    a = np.asarray(rgb, np.uint8).astype(np.float32)
    m = (np.asarray(alpha, np.float32) / 255.0)[..., None]
    return (a * m + BG.astype(np.float32) * (1 - m)).round().clip(0, 255).astype(np.uint8)


class Engine16(object):
    """Loaded SD1.5 pipeline. Build once, reuse for a whole batch.

    Memory note: this is a ~2.1 GB fp16 pipeline. Do **not** keep it resident
    while another GPU model (pixy, ComfyUI) is loaded -- on an 8 GB card the two
    together thrash. `close()` frees it explicitly.
    """

    def __init__(self, device='cuda', dtype=None):
        from diffusers import StableDiffusionPipeline, DPMSolverMultistepScheduler
        from transformers import CLIPTokenizer, CLIPTokenizerFast
        use_cuda = device == 'cuda' and torch.cuda.is_available()
        self.device = 'cuda' if use_cuda else 'cpu'
        self.dtype = dtype or (torch.float16 if self.device == 'cuda' else torch.float32)

        # The repo ships only `tokenizer.json` (the merged fast format), but this
        # transformers build's `CLIPTokenizer` takes *file paths* for vocab and
        # merges. Split the two structures back out of tokenizer.json into the
        # cached tokenizer dir once, then hand those paths over.
        import json as _json
        tdir = os.path.join(MODEL_HOME, 'tokenizer')
        vpath = os.path.join(tdir, 'vocab.json')
        mpath = os.path.join(tdir, 'merges.txt')
        if not (os.path.exists(vpath) and os.path.exists(mpath)):
            with open(os.path.join(tdir, 'tokenizer.json'), encoding='utf-8') as fh:
                spec = _json.load(fh)
            with open(vpath, 'w', encoding='utf-8') as fh:
                _json.dump(spec['model']['vocab'], fh, ensure_ascii=False)
            with open(mpath, 'w', encoding='utf-8') as fh:
                for m in spec['model']['merges']:
                    fh.write(('%s %s\n' % tuple(m)) if isinstance(m, list) else (m + '\n'))
        tok = CLIPTokenizer(vocab_file=vpath, merges_file=mpath, errors='replace')
        # CLIP uses <|endoftext|> as pad/unk/eos. Two things must both be set:
        #   * the special-token attributes, or padding finds no pad id;
        #   * model_max_length, which defaults to a huge sentinel on a raw
        #     constructor and makes `difference` in _pad() overflow.
        eot = '<|endoftext|>'
        tok.add_special_tokens({'bos_token': '<|startoftext|>', 'eos_token': eot,
                                'unk_token': eot, 'pad_token': eot})
        tok.pad_token = eot
        tok.eos_token = eot
        tok.unk_token = eot
        tok.bos_token = '<|startoftext|>'
        tok.model_max_length = 77

        self.pipe = StableDiffusionPipeline.from_pretrained(
            MODEL_HOME, torch_dtype=self.dtype, safety_checker=None,
            requires_safety_checker=False, local_files_only=True, tokenizer=tok)
        self.pipe.scheduler = DPMSolverMultistepScheduler.from_config(
            self.pipe.scheduler.config)
        self.pipe = self.pipe.to(self.device)
        self.pipe.set_progress_bar_config(disable=True)
        self._img2img = None

    # ------------------------------------------------------------ text2img
    def text2img(self, prompt, seed=0, steps=30, guidance=9.0, size=256):
        gen = torch.Generator(device='cpu').manual_seed(int(seed))
        im = self.pipe(prompt=prompt, negative_prompt=NEGATIVE,
                       num_inference_steps=steps, guidance_scale=guidance,
                       height=size, width=size, generator=gen).images[0]
        return key_out(fold_to_tile(im, 16))

    # ------------------------------------------------------------- img2img
    def _ensure_img2img(self):
        if self._img2img is None:
            from diffusers import StableDiffusionImg2ImgPipeline
            self._img2img = StableDiffusionImg2ImgPipeline(
                vae=self.pipe.vae, text_encoder=self.pipe.text_encoder,
                tokenizer=self.pipe.tokenizer, unet=self.pipe.unet,
                scheduler=self.pipe.scheduler, safety_checker=None,
                feature_extractor=None, requires_safety_checker=False)
            self._img2img.set_progress_bar_config(disable=True)
        return self._img2img

    def img2img(self, prompt, sketch16, seed=0, strength=0.6, steps=40, guidance=9.0,
                tol=100):
        """sketch16: (16,16,4) uint8 RGBA. Returns (16,16,4) uint8 RGBA."""
        from PIL import Image
        a = np.asarray(sketch16, np.uint8)
        rgb = fill_alpha(a[..., :3], a[..., 3])
        init = Image.fromarray(rgb).resize((16 * UPSCALE, 16 * UPSCALE), Image.NEAREST)

        gen = torch.Generator(device='cpu').manual_seed(int(seed))
        im = self._ensure_img2img()(
            prompt=prompt, image=init, strength=strength, guidance_scale=guidance,
            negative_prompt=NEGATIVE, num_inference_steps=steps, generator=gen).images[0]
        # one fold, then key by the same tolerance the fold was measured with
        return key_out(fold_to_tile(im, 16), tol=tol)

    def close(self):
        del self._img2img
        self._img2img = None
        del self.pipe
        self.pipe = None
        import gc
        gc.collect()
        if torch.cuda.is_available():
            torch.cuda.empty_cache()
            torch.cuda.ipc_collect()


def plate_suspicious(rgba):
    """True when the fold left the plate in: full coverage or a solid border."""
    a = np.asarray(rgba)
    alpha = a[..., 3]
    n = alpha.shape[0]
    border = np.concatenate([alpha[0, :], alpha[n - 1, :], alpha[:, 0], alpha[:, n - 1]])
    return bool((alpha > 0).all() or (border > 0).all())
