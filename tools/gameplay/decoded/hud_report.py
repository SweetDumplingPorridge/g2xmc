# -*- coding: utf-8 -*-
"""hud_report.py -- turn the extracted widgets into the annotated HUD reference.

Outputs, for the art team working on #35:

  hud_layout.json   every widget: path, class, anchors, offsets, alignment, z-order,
                    resolved display text, and the absolute rect at 1920x1080
  hud_layout.md     the same as readable tables, grouped per widget blueprint
  hud_layout.png    a diagram: each widget drawn as a labelled box over 1920x1080

Facts established from the assets, not assumed:
  * object references are 1-based (see parse_widgets.ref);
  * the design resolution is 1920x1080 -- a full-screen RetainerBox carries
    offsets (0,0,1920,1080);
  * TextBlocks store an FText key, not the literal; the key is '/'+value and the
    display string is in the LocRes table extracted earlier.
"""
import io
import json
import os
import sys

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import parse_widgets as PW               # noqa: E402

EXTRACT = os.path.join(HERE, 'hud_pack')
LOCRES = os.path.join(HERE, 'g2_text', 'locres_zh.jsonl')
OUT = os.path.join(HERE, 'hud_out')
DESIGN_W, DESIGN_H = 1920, 1080


def load_locres():
    m = {}
    if not os.path.exists(LOCRES):
        return m
    for line in open(LOCRES, encoding='utf-8'):
        line = line.strip()
        if not line:
            continue
        r = json.loads(line)
        k = str(r.get('key', '')).lstrip('/')
        if k and r.get('text'):
            m[k] = r['text']
    return m


def absolute(recs):
    """Offsets are relative to the parent's top-left (anchors are all 0,0 here).

    Accumulate down the tree so each record also has an absolute rect at 1920x1080.
    """
    stack = []          # (depth, x, y)
    for r in recs:
        d = r['depth']
        while stack and stack[-1][0] >= d:
            stack.pop()
        px, py = (stack[-1][1], stack[-1][2]) if stack else (0, 0)
        off = r.get('offsets')
        if off:
            x = px + off['l']
            y = py + off['t']
            w = off['r']
            h = off['b']
        else:
            x, y, w, h = px, py, 0, 0
        r['abs'] = dict(x=round(x, 1), y=round(y, 1), w=round(w, 1), h=round(h, 1),
                        nx=round(x / DESIGN_W, 4), ny=round(y / DESIGN_H, 4),
                        nw=round(w / DESIGN_W, 4), nh=round(h / DESIGN_H, 4))
        stack.append((d, x, y))
    return recs


def main():
    os.makedirs(OUT, exist_ok=True)
    locres = load_locres()
    print('locres entries:', len(locres))

    report = {}
    for name in sorted(os.listdir(EXTRACT)):
        p = os.path.join(EXTRACT, name, name + '.json')
        if not os.path.exists(p):
            continue
        d = json.load(open(p, encoding='utf-8'))
        w = PW.Widgets(d)
        recs = w.build()
        if not recs:
            # an actor blueprint (the 3D HUD), not a UMG widget
            report[name] = dict(kind='actor_blueprint', widgets=[])
            print('%-28s actor blueprint (no UMG tree)' % name)
            continue
        absolute(recs)
        for r in recs:
            if r.get('text'):
                r['text_key'] = r['text']
                r['text_display'] = locres.get(r['text'].lstrip('/'), None)
        report[name] = dict(kind='widget', widget_count=len(recs), widgets=recs)
        resolved = sum(1 for r in recs if r.get('text_display'))
        print('%-28s widgets=%-4d text_resolved=%d' % (name, len(recs), resolved))

    with open(os.path.join(OUT, 'hud_layout.json'), 'w', encoding='utf-8') as fh:
        json.dump(report, fh, ensure_ascii=False, indent=1)

    # ---- markdown ----
    lines = ['# 正式版 HUD Widget 结构与测量', '',
             '由 pak 解包得到，**不含贴图、字体、脚本**。设计分辨率 **1920×1080**',
             '（依据：全屏 RetainerBox 的 offsets 为 0,0,1920,1080）。', '',
             '约定：', '',
             '- `anchor` 为 UMG 锚点（min/max）；本 HUD 除少数外为 (0,0)，即相对父级左上角绝对定位。',
             '- `offset(l,t,w,h)` 为原始像素值，`rect` 为按父级累加后的绝对矩形。',
             '- `norm` 为 rect ÷ (1920,1080)。',
             '- `text` 为 FText key，`显示文本` 由已解包的 LocRes 回填；未命中写「未解析」。',
             '']
    for name, rep in report.items():
        lines.append('## %s' % name)
        lines.append('')
        if rep['kind'] != 'widget':
            lines.append('> 这是 **Actor 蓝图**（3D HUD，使用 Plane/HoloVfx 组件），'
                         '不是 UMG Widget，因此没有 2D 布局数据。')
            lines.append('')
            continue
        lines.append('| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |')
        lines.append('| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |')
        for r in rep['widgets']:
            a = r.get('anchors')
            anc = ('(%.0f,%.0f)-(%.0f,%.0f)' % (a['min'][0], a['min'][1],
                                                a['max'][0], a['max'][1])) if a else ''
            o = r.get('offsets') or {}
            off = ('%g,%g,%g,%g' % (o.get('l', 0), o.get('t', 0),
                                    o.get('r', 0), o.get('b', 0)))
            ab = r.get('abs') or {}
            rect = '%g,%g,%g,%g' % (ab.get('x', 0), ab.get('y', 0),
                                    ab.get('w', 0), ab.get('h', 0))
            norm = '%s,%s,%s,%s' % (ab.get('nx', 0), ab.get('ny', 0),
                                    ab.get('nw', 0), ab.get('nh', 0))
            txt = r.get('text_display') or ('未解析' if r.get('text') else '')
            indent = '&nbsp;' * (r['depth'] * 2)
            lines.append('| %d | %s%s | %s | %s | %s | %s | %s | %d | %s |'
                         % (r['depth'], indent, r['name'], r['cls'], anc, off,
                            rect, norm, r.get('z', 0), txt))
        lines.append('')
    with open(os.path.join(OUT, 'hud_layout.md'), 'w', encoding='utf-8') as fh:
        fh.write('\n'.join(lines) + '\n')

    draw_diagram(report)
    print('\n->', OUT)
    return 0


def draw_diagram(report):
    """A labelled box diagram at 1920x1080 so the layout can be eyeballed.

    Only widgets with a non-empty rect are drawn; nested boxes are offset by hue so
    a reader can tell a container from its children. This is a structure sketch, not
    a screenshot -- it carries no textures and no fonts.
    """
    try:
        from PIL import Image, ImageDraw, ImageFont
    except Exception:                            # noqa: BLE001
        return
    targets = [n for n, r in report.items() if r['kind'] == 'widget']
    if not targets:
        return
    scale = 0.5                                  # 960x540 output
    W, H = int(DESIGN_W * scale), int(DESIGN_H * scale)
    rows = len(targets)
    sheet = Image.new('RGB', (W * 2, H * ((rows + 1) // 2)), (18, 18, 22))
    try:
        font = ImageFont.truetype('arial.ttf', 9)
    except Exception:                            # noqa: BLE001
        font = ImageFont.load_default()

    for k, name in enumerate(targets):
        tile = Image.new('RGB', (W, H), (26, 26, 30))
        dr = ImageDraw.Draw(tile)
        for r in report[name]['widgets']:
            ab = r.get('abs') or {}
            x, y, w, h = ab.get('x', 0), ab.get('y', 0), ab.get('w', 0), ab.get('h', 0)
            if w <= 0 or h <= 0:
                continue
            x0, y0 = x * scale, y * scale
            x1, y1 = (x + w) * scale, (y + h) * scale
            if x1 < 0 or y1 < 0 or x0 > W or y0 > H:
                continue
            depth = r['depth']
            col = (90 + (depth * 37) % 130, 120 + (depth * 53) % 110,
                   170 + (depth * 71) % 80)
            dr.rectangle([x0, y0, x1, y1], outline=col)
            if w * scale > 34 and h * scale > 9:
                dr.text((x0 + 1, y0), r['name'][:18], fill=col, font=font)
        dr.text((4, 4), '%s  (%d widgets)' % (name, report[name]['widget_count']),
                fill=(230, 230, 236), font=font)
        sheet.paste(tile, ((k % 2) * W, (k // 2) * H))
    sheet.save(os.path.join(OUT, 'hud_layout.png'))


if __name__ == '__main__':
    sys.exit(main())
