# -*- coding: utf-8 -*-
"""first_image.py -- prove both inputs (reference + prompt) reach the sampler.

Runs the locked workflow four ways on the same seed:
  A  reference + full prompt
  B  reference + wrong prompt   (does the text matter?)
  C  blank plate + full prompt  (does the reference matter?)
  D  reference + full prompt, higher denoise
and reports the downsampled 16x16 hash of each so similarity is objective.
"""
import hashlib
import io
import json
import os
import sys
import time
import urllib.request

from PIL import Image

BASE = 'http://127.0.0.1:8188'
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))
WORK = os.path.join(HERE, 'comfyui', 'workflow_img2img_api.json')
OUT = os.path.join(HERE, 'out', 'probe')
REF_SRC = os.path.join(REPO, 'export', 'icons', '装备', '0001_重型战斗手铠.png')
PROMPTS = os.path.join(HERE, 'prompts', 'prompts_trial1.jsonl')


def post_prompt(graph, client_id='g2xmc'):
    data = json.dumps({'prompt': graph, 'client_id': client_id}).encode()
    req = urllib.request.Request(BASE + '/prompt', data=data,
                                 headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)['prompt_id']


def upload(path, name):
    """POST /upload/image as multipart, so LoadImage can see the plate."""
    import uuid
    boundary = '----g2xmc' + uuid.uuid4().hex
    body = io.BytesIO()
    body.write(('--%s\r\nContent-Disposition: form-data; name="image"; filename="%s"\r\n'
                'Content-Type: image/png\r\n\r\n' % (boundary, name)).encode())
    body.write(open(path, 'rb').read())
    body.write(('\r\n--%s\r\nContent-Disposition: form-data; name="overwrite"\r\n\r\ntrue'
                '\r\n--%s--\r\n' % (boundary, boundary)).encode())
    req = urllib.request.Request(
        BASE + '/upload/image', data=body.getvalue(),
        headers={'Content-Type': 'multipart/form-data; boundary=%s' % boundary})
    with urllib.request.urlopen(req, timeout=120) as r:
        return json.load(r)


def wait(prompt_id, timeout=900):
    t0 = time.time()
    while time.time() - t0 < timeout:
        with urllib.request.urlopen(BASE + '/history/%s' % prompt_id, timeout=30) as r:
            h = json.load(r)
        if prompt_id in h:
            entry = h[prompt_id]
            status = entry.get('status', {})
            if status.get('completed') or status.get('status_str') in ('success', 'error'):
                return entry
        time.sleep(2)
    raise TimeoutError(prompt_id)


def fetch_image(entry):
    for node in entry.get('outputs', {}).values():
        for img in node.get('images', []):
            q = '?filename=%s&subfolder=%s&type=%s' % (
                urllib.parse.quote(img['filename']), urllib.parse.quote(img['subfolder']),
                img['type'])
            with urllib.request.urlopen(BASE + '/view' + q, timeout=120) as r:
                return img['filename'], r.read()
    raise RuntimeError('no image in outputs')


def sq16(blob):
    im = Image.open(io.BytesIO(blob)).convert('RGBA')
    return im.resize((16, 16), Image.LANCZOS)


def sig(im16):
    return hashlib.sha256(im16.tobytes()).hexdigest()[:16]


def dist(a, b):
    pa, pb = a.tobytes(), b.tobytes()
    return sum(abs(x - y) for x, y in zip(pa, pb)) / len(pa)


def run(graph, label, plate, positive, denoise, seed=20261206):
    g = json.loads(json.dumps(graph))
    g['3']['inputs']['image'] = plate
    g['5']['inputs']['text'] = positive
    g['7']['inputs']['denoise'] = denoise
    g['7']['inputs']['seed'] = seed
    g['9']['inputs']['filename_prefix'] = 'probe_' + label
    pid = post_prompt(g)
    t0 = time.time()
    entry = wait(pid)
    name, blob = fetch_image(entry)
    im16 = sq16(blob)
    os.makedirs(OUT, exist_ok=True)
    im16.save(os.path.join(OUT, '%s_16.png' % label))
    full = Image.open(io.BytesIO(blob))
    full.save(os.path.join(OUT, '%s_full.png' % label))
    print('  %-14s %5.1fs  %s  %dx%d  sig=%s' % (
        label, time.time() - t0, name, full.width, full.height, sig(im16)))
    return im16, time.time() - t0


if __name__ == '__main__':
    import urllib.parse
    graph = json.load(open(WORK, encoding='utf-8'))
    graph.pop('_meta', None)
    rows = [json.loads(l) for l in open(PROMPTS, encoding='utf-8')]
    row = rows[0]
    good = row['positive']

    # reference plate, and a blank plate of the same size
    sys.path.insert(0, HERE)
    from prep_reference import load_subject, plate
    os.makedirs(OUT, exist_ok=True)
    plate(load_subject(REF_SRC), 768).save(os.path.join(OUT, 'ref_plate.png'))
    Image.new('RGBA', (768, 768), (128, 128, 128, 255)).save(os.path.join(OUT, 'blank_plate.png'))
    print('uploading plates ...')
    print(' ', upload(os.path.join(OUT, 'ref_plate.png'), 'g2_ref.png'))
    print(' ', upload(os.path.join(OUT, 'blank_plate.png'), 'g2_blank.png'))
    print()

    a, ta = run(graph, 'A_ref_prompt', 'g2_ref.png', good, 0.62)
    b, tb = run(graph, 'B_ref_other', 'g2_ref.png',
                'pixel art, 16x16, Minecraft item sprite, wooden spoon', 0.62)
    c, tc = run(graph, 'C_blank', 'g2_blank.png', good, 0.62)
    d, td = run(graph, 'D_strong', 'g2_ref.png', good, 0.78)

    print()
    print('16x16 distance (0 = identical):')
    print('  A vs B (prompt effect)   %.1f' % dist(a, b))
    print('  A vs C (reference effect) %.1f' % dist(a, c))
    print('  A vs D (denoise effect)   %.1f' % dist(a, d))
    print('  mean %.1fs/image' % ((ta + tb + tc + td) / 4))
