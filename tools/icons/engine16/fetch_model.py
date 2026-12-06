# -*- coding: utf-8 -*-
"""Download the minecraft-item-16px diffusers snapshot into D:\\G2AI\\mc-item-16px.

Uses the hf-mirror endpoint because huggingface.co is blocked on this network
(see docs/ENVIRONMENT.md). Only the diffusers components are pulled -- no
training set, no preview images beyond what the snapshot needs.

The resolved commit hash is written next to the weights so the weight set can be
pinned later (`--revision`), as the issue asks.
"""
import json
import os
import sys
import time

sys.stdout.reconfigure(encoding='utf-8')

REPO_ID = 'yuuki14202028/minecraft-item-16px'
TARGET = os.environ.get('G2_MC16_HOME', r'D:\G2AI\mc-item-16px')
ENDPOINT = 'https://hf-mirror.com'
ALLOW = ['*.json', '*.safetensors', '*.txt', 'tokenizer/*', 'scheduler/*',
         'text_encoder/*', 'unet/*', 'vae/*', 'feature_extractor/*']
IGNORE = ['*.bin', '*.ckpt', '*.pt', 'preview.png', '*.jpg', '*.jpeg']


def main():
    os.environ.setdefault('HF_ENDPOINT', ENDPOINT)
    from huggingface_hub import HfApi, snapshot_download

    api = HfApi(endpoint=ENDPOINT)
    info = api.model_info(REPO_ID)
    print('repo %s @ %s' % (info.modelId, info.sha))

    t0 = time.perf_counter()
    path = snapshot_download(repo_id=REPO_ID, endpoint=ENDPOINT, local_dir=TARGET,
                             allow_patterns=ALLOW, ignore_patterns=IGNORE)
    dt = time.perf_counter() - t0
    print('downloaded in %.1fs -> %s' % (dt, path))

    total = 0
    for root, _, files in os.walk(TARGET):
        for f in files:
            total += os.path.getsize(os.path.join(root, f))
    print('on-disk %.2f GB' % (total / 1073741824))

    with open(os.path.join(TARGET, 'PINNED.json'), 'w', encoding='utf-8') as fh:
        json.dump(dict(repo_id=REPO_ID, revision=info.sha, endpoint=ENDPOINT,
                       bytes=total, allow=ALLOW, ignore=IGNORE),
                  fh, indent=1)
    print('pinned revision ->', info.sha)


if __name__ == '__main__':
    main()
