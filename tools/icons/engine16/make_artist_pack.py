# -*- coding: utf-8 -*-
"""make_artist_pack.py -- everything needed to draw the icons by hand.

Deliberately a plain folder of files, not a database or a script: the point is that
someone opens it and starts drawing. Contents:

    README.md             what this is, how the files relate
    items.csv             one row per item: id, name, slot, rarity, prices, icon path
    refs/<id>_<name>.png  the original G2 icon for that item (the shape reference)
    refs/index.png        all 36 refs on one sheet, with ids, for scrolling
    templates/*.png       the 102 vanilla 16x16 outlines, grouped by kind
    templates/INDEX.md    which template depicts what, and the palette roles
    styles/README.md      what "rare looks refined" means in numbers
    canvas/16x16_grid.png a blank transparent 16x16 with a 1px guide

Whether the reference art may be redistributed is stated in the README: it is G2's
own art, kept for drawing reference, not for shipping inside the mod.
"""
import io
import json
import os
import re
import shutil
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

REPO = r'D:\G2_Depart_Minecraft_Version\.wt\icon'
ENG = os.path.join(REPO, 'tools', 'icons', 'engine16', 'out')
TABLES = os.path.join(REPO, 'tools', 'gameplay', 'decoded', 'item_tables.json')
R36 = os.path.join(ENG, 'r36')
ICONS = os.path.join(REPO, 'export', 'icons')
VANILLA = os.path.join(ENG, 'vanilla_items')
OUT = os.path.join(ENG, 'artist_pack')

RARITY = {
    'NewEnumerator0': ('劣质', 0, 100, 60),
    'NewEnumerator3': ('普通', 1, 130, 90),
    'NewEnumerator4': ('优良', 2, 175, 135),
    'NewEnumerator5': ('精良', 3, 245, 180),
    'NewEnumerator6': ('史诗', 4, 355, 270),
    'NewEnumerator7': ('遗物', 5, 600, 360),
}

GROUPS = {
    'ingot_plate': ['iron_ingot', 'gold_ingot', 'copper_ingot', 'netherite_ingot',
                    'iron_nugget', 'gold_nugget', 'brick', 'nether_brick'],
    'gem_crystal': ['diamond', 'emerald', 'lapis_lazuli', 'quartz', 'amethyst_shard',
                    'prismarine_shard', 'prismarine_crystals', 'echo_shard'],
    'powder_grain': ['gunpowder', 'sugar', 'redstone', 'glowstone_dust',
                     'blaze_powder', 'bone_meal'],
    'bottle_vial': ['glass_bottle', 'potion', 'honey_bottle', 'experience_bottle',
                    'dragon_breath'],
    'food_drink': ['apple', 'bread', 'cooked_beef', 'beef', 'porkchop',
                   'cooked_porkchop', 'cake', 'cookie', 'melon_slice',
                   'golden_apple', 'carrot', 'potato'],
    'blade': ['iron_sword', 'diamond_sword', 'golden_sword', 'stone_sword',
              'wooden_sword', 'netherite_sword'],
    'axe_pick': ['iron_axe', 'diamond_axe', 'stone_axe', 'wooden_axe', 'iron_pickaxe',
                 'diamond_pickaxe', 'stone_pickaxe', 'wooden_pickaxe',
                 'iron_shovel', 'diamond_shovel', 'wooden_shovel', 'stone_shovel',
                 'iron_hoe', 'diamond_hoe'],
    'bow_arrow': ['bow', 'arrow', 'spectral_arrow', 'tipped_arrow'],
    'tool': ['shears', 'flint_and_steel', 'spyglass', 'brush', 'fishing_rod',
             'carrot_on_a_stick'],
    'armour': ['leather_boots', 'iron_boots', 'diamond_boots', 'golden_boots',
               'netherite_boots', 'leather_chestplate', 'iron_chestplate',
               'leather_leggings', 'iron_leggings', 'turtle_helmet', 'iron_helmet',
               'diamond_helmet'],
    'organic': ['rotten_flesh', 'spider_eye', 'fermented_spider_eye', 'slime_ball',
                'bone', 'leather', 'rabbit_hide', 'phantom_membrane', 'kelp'],
    'component': ['comparator', 'repeater', 'piston', 'observer', 'hopper',
                  'minecart', 'iron_door'],
    'document': ['paper', 'book', 'writable_book', 'written_book', 'map',
                 'filled_map', 'name_tag'],
}


def font(sz):
    for n in ('msyhbd.ttc', 'msyh.ttc', 'simhei.ttf', 'arial.ttf'):
        try:
            return ImageFont.truetype(n, sz)
        except Exception:                        # noqa: BLE001
            continue
    return ImageFont.load_default()


def safe(name):
    s = re.sub(r'[\\/:*?"<>|]', '_', name)
    return s[:40]


def main():
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    refs = os.path.join(OUT, 'refs')
    tpls = os.path.join(OUT, 'templates')
    styles = os.path.join(OUT, 'styles')
    canvas = os.path.join(OUT, 'canvas')
    for d in (refs, tpls, styles, canvas):
        os.makedirs(d, exist_ok=True)

    tables = json.load(open(TABLES, encoding='utf-8'))
    by_gid = {}
    for tbl in ('equipment', 'use', 'misc', 'upgrade_mods'):
        for r in tables[tbl]:
            by_gid[r['global_id']] = (tbl, r)
    picks = json.load(open(os.path.join(R36, 'ids36.json'), encoding='utf-8'))['picks']

    rows = []
    for p in picks:
        uid = p['id']
        tbl, r = by_gid[uid]
        tier, ti, money, bullet = RARITY.get(r['rarity_enum'], ('?', 0, 0, 0))
        src = os.path.join(ICONS, *p['icon'].split('/'))
        dst_name = '%04d_%s.png' % (uid, safe(r['name']))
        if os.path.exists(src):
            shutil.copyfile(src, os.path.join(refs, dst_name))
        rows.append(dict(
            id=uid, name=r['name'], slot=str(r.get('slot_enum', r.get('kind_enum', ''))),
            rarity=tier, tier=ti, group=p['group'],
            price_money=money, price_bullet=bullet,
            type_text=str(r.get('type_text', '')).strip(),
            flavour=str(r.get('flavour', '')).strip(),
            ref='refs/' + dst_name, source_table=tbl,
        ))
        print('%4d %-24s %-6s %s' % (uid, r['name'][:24], tier, dst_name))

    # CSV: UTF-8 with BOM so Excel opens it correctly, quoted
    import csv
    csv_path = os.path.join(OUT, 'items.csv')
    with open(csv_path, 'w', encoding='utf-8-sig', newline='') as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0].keys()))
        w.writeheader()
        w.writerows(rows)

    # JSON twin, for scripts
    with open(os.path.join(OUT, 'items.json'), 'w', encoding='utf-8') as fh:
        json.dump(rows, fh, ensure_ascii=False, indent=1)

    # ref sheet: 36 originals at 6x with ids
    Z, PAD = 6, 10
    cols = 9
    pw = 16 * Z
    n = len(rows)
    rws = (n + cols - 1) // cols
    sheet = Image.new('RGBA', (cols * (pw + PAD) + PAD,
                               rws * (pw + 20 + PAD) + PAD + 30), (26, 26, 30, 255))
    d = ImageDraw.Draw(sheet)
    f, fs = font(11), font(14)
    d.text((PAD, 8), 'G2 原始参考图 36 件（6× 最近邻放大）', fill=(230, 230, 236, 255),
           font=fs)
    for i, rec in enumerate(rows):
        c, rw = i % cols, i // cols
        x = PAD + c * (pw + PAD)
        y = 30 + PAD + rw * (pw + 20 + PAD)
        cell = Image.new('RGBA', (pw, pw), (58, 58, 63, 255))
        p = os.path.join(OUT, rec['ref'])
        if os.path.exists(p):
            cell.alpha_composite(Image.open(p).convert('RGBA').resize(
                (pw, pw), Image.NEAREST), (0, 0))
        sheet.alpha_composite(cell, (x, y))
        d.text((x, y + pw + 2), '%d %s' % (rec['id'], rec['rarity']),
               fill=(200, 200, 208, 255), font=f)
    sheet.save(os.path.join(refs, 'index.png'))

    # templates: one folder per group, 4x previews, plus a full-size copy
    tpl_lines = ['# 模板库（原版 16×16 轮廓）', '',
                 '每个 PNG 都是原版 16×16 物品纹理，可直接当轮廓参考或改色基础。',
                 '**授权**：Minecraft 原版素材，仅作内部美术参考，不得进公开发布的 mod。', '',
                 '| 组 | 文件 |', '| --- | --- |']
    for group, names in GROUPS.items():
        gdir = os.path.join(tpls, group)
        os.makedirs(gdir, exist_ok=True)
        got = []
        for nm in names:
            src = os.path.join(VANILLA, nm + '.png')
            if os.path.exists(src):
                shutil.copyfile(src, os.path.join(gdir, nm + '.png'))
                got.append(nm)
        # 4x preview strip for quick eyeballing
        if got:
            Z4 = 4
            w = len(got) * (16 * Z4 + 4) + 4
            strip = Image.new('RGBA', (w, 16 * Z4 + 20), (58, 58, 63, 255))
            ds = ImageDraw.Draw(strip)
            for i, nm in enumerate(got):
                im = Image.open(os.path.join(gdir, nm + '.png')).convert('RGBA')
                x = 4 + i * (16 * Z4 + 4)
                strip.alpha_composite(im.resize((16 * Z4, 16 * Z4), Image.NEAREST), (x, 4))
                ds.text((x, 16 * Z4 + 4), nm[:14], fill=(200, 200, 208, 255), font=font(9))
            strip.save(os.path.join(gdir, '_preview.png'))
        tpl_lines.append('| %s | %s |' % (group, ', '.join('`%s`' % g for g in got)))
        print('template group %-12s %d' % (group, len(got)))
    with open(os.path.join(tpls, 'INDEX.md'), 'w', encoding='utf-8') as fh:
        fh.write('\n'.join(tpl_lines) + '\n')

    # blank canvas with a faint grid
    cs = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    ca = np.asarray(cs).copy()
    ca[..., 3] = 0
    Image.fromarray(ca).save(os.path.join(canvas, 'blank_16x16.png'))
    grid = Image.new('RGBA', (16 * 20, 16 * 20), (0, 0, 0, 0))
    dg = ImageDraw.Draw(grid)
    for i in range(17):
        dg.line([(i * 20, 0), (i * 20, 16 * 20)], fill=(120, 120, 130, 90))
        dg.line([(0, i * 20), (16 * 20, i * 20)], fill=(120, 120, 130, 90))
    grid.save(os.path.join(canvas, 'grid_guide.png'))

    # style notes
    with open(os.path.join(styles, 'README.md'), 'w', encoding='utf-8') as fh:
        fh.write("""# 风格与等级参考

## 原版实测（本机 26.2 客户端，789 张 16×16）

| 指标 | 实测 |
| --- | --- |
| 色数 | 最少 4、中位 **10**、最多 29；8–11 色占 39%，12–16 色占 33% |
| 长边留白 | 0–3 px，中位 1 |
| 打光方向 | 74% 左上，但桶/靴/书/木棍不符合 |
| 描边 | 多数是材质自身的暗色，不是纯黑 |

## 等级 → 精致度（建议，非硬规则）

| 等级 | 色数 | 明暗阶 | 细节 |
| --- | ---: | ---: | --- |
| 劣质 | 4–5 | 2 | 单块主形，无装饰 |
| 普通 | 5–7 | 2–3 | 边缘略磨损 |
| 优良 | 7–9 | 3 | 一处高光 |
| 精良 | 9–11 | 3–4 | 刻纹、明确高光与暗面 |
| 史诗 | 11–14 | 4 | 分层结构、明亮高光 |
| 遗物 | 14–16 | 4–5 | 繁复刻纹、多重高光 |

## 画法要点（Mojang create-item skill 原文，已核对）

1. 16×16、透明背景、单个居中剪影，长边留 1–2 px；
2. 仅凭形状可辨认；剑要有刃、护手、柄，斜向、柄在左下；
3. 深色描边 + 主材质 3–4 阶明暗，左上打光；
4. 刃至少 2 px 宽，柄至少 1 px，不要 1 px 空线；
5. 不要方块贴图、平铺纹理、渐变、棋盘格当图标。
""")

    with open(os.path.join(OUT, 'README.md'), 'w', encoding='utf-8') as fh:
        fh.write("""# 手绘图标素材包

给美术直接作画用。**36 件**是我此前试画过的那批，方便和已有方案对比；
全表 1516 件的清单在 `items.csv` 之外另行提供。

## 文件

| 路径 | 内容 |
| --- | --- |
| `items.csv` | 逐件：ID、名称、槽位、稀有度、价格、原图路径、类型描述、专属简介 |
| `items.json` | 同上，机器可读 |
| `refs/<id>_<name>.png` | **G2 原始图标**，原始尺寸 16×16 或更大 |
| `refs/index.png` | 36 张原图拼版（6×），带 ID |
| `templates/<组>/*.png` | 原版 16×16 轮廓，按 13 类分组 |
| `templates/<组>/_preview.png` | 该组 4× 预览条 |
| `templates/INDEX.md` | 分组清单 |
| `styles/README.md` | 等级→色数/明暗阶的对应，以及官方画法要点 |
| `canvas/blank_16x16.png` | 空白透明画布 |
| `canvas/grid_guide.png` | 16×16 网格参考（20× 放大） |

## 建议流程

1. 在 `items.csv` 里按 ID 找到物品，读 **类型描述** 和 **专属简介**——
   材质、颜色、形制通常写在简介里（例如 771 头盔的「硕大的钢铁头盔，分量很沉」）；
2. 打开 `refs/` 里同 ID 的原图看轮廓；
3. 需要轮廓灵感时，从 `templates/` 里找同类形状；
4. 按 `styles/README.md` 的色数表控制精致度；
5. 画在 `canvas/blank_16x16.png` 上，透明背景，保存为 `<id>.png`。

## 授权（重要）

- `refs/` 里的原图是 **G2 原作美术**，只作绘制参考，**不得**打进模组或公开发布；
- `templates/` 是 **Minecraft 原版素材**，同样只作内部参考，受 Minecraft EULA 约束；
- 画出来的**新图标**是原创资产，可以进模组。
""")

    print('\n-> %s' % OUT)
    return 0


if __name__ == '__main__':
    sys.exit(main())
