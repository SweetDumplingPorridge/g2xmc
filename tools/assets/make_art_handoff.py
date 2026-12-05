#!/usr/bin/env python3
"""Builds the art handoff bundle for the remaining placeholder textures.

Run from the repository root:

    python tools/assets/make_art_handoff.py

It writes ``tools/assets/source/G2XMC-Art-Handoff-v0.2.zip`` containing only the
textures that are still placeholders, at their exact required dimensions, plus a
manifest. Nothing is written into ``src/main/resources``.

Style rule for every asset in this bundle: take the corresponding original G2
Depart art as the layout/colour reference and redraw it as Minecraft pixel art.
Do not copy original pixels verbatim (see DECISIONS D17 / the content list's
copyright note).
"""
import os
import struct
import zipfile

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "g2xmc")
OUT_DIR = os.path.join(REPO, "tools", "assets", "source")
OUT = os.path.join(OUT_DIR, "G2XMC-Art-Handoff-v0.2.zip")

# rel path under assets/g2xmc -> (width, height, note)
PENDING = {
    # --- items with no art yet (the 13 ammo types from the content list) ---
    # keep every one of these 16x16 so they line up in the inventory
    # --- blocks ---
    "textures/block/ammo_press.png": (16, 16, "弹药铸造机：金属冲压台，原 G2 布局 camp_05_ammo"),
    "textures/block/necro_spawner.png": (16, 16, "尸变体刷怪笼：肉膜+骨刺，紫黑配色，与神印同系"),
    # --- remaining necromorph bodies (vanilla UV layout) ---
    "textures/entity/necromorph_skeleton.png": (64, 32, "骷髅体：骨白+暗紫筋膜；64x32 原版 skeleton UV"),
    "textures/entity/necromorph_spider.png": (64, 32, "蜘蛛体：甲壳+暴露肌肉；64x32 原版 spider UV"),
    "textures/entity/necromorph_creeper.png": (64, 32, "自爆体：膨胀囊袋+裂纹；64x32 原版 creeper UV"),
    "textures/entity/necromorph_enderman.png": (64, 32, "潜行体：细长四肢+发光眼；64x32 原版 enderman UV"),
    # --- worn armour: the field set currently renders as vanilla iron ---
    # 26.2 resolves worn armour through assets/<ns>/equipment/<id>.json ->
    # textures/entity/equipment/<layer>/<id>.png, vanilla humanoid UV, 64x32.
    "textures/entity/equipment/humanoid/field.png": (64, 32, "野战外套+靴（上身层）：胸甲/手臂/靴"),
    "textures/entity/equipment/humanoid_leggings/field.png": (64, 32, "野战长裤（腿部层）：64x32 原版 humanoid_leggings UV"),
}

MANIFEST = """G2XMC 美术需求清单 v0.2（占位贴图交接包）
==============================================

风格铁律
--------
所有美术一律以 G2 Depart 原图为版式与配色参照，重绘为 Minecraft 像素风。
不直接复制原作像素（版权，见 DECISIONS D17 与内容清单第 11 节）。
统一色板：神印/尸变体系 = 紫黑 + 骨白 + 暗红肉体；人类装备 = 军绿 + 钢灰 + 黄铜。

已交付（v0.1，已合并进仓库，无需重画）
--------------------------------------
17 张物品 16x16：light_pistol / pistol_heavy / shotgun / smg / ar / rf / lmg /
  camera / revolve / ammo_light / ammo_scrap / junk_valuable / tech_data /
  field_jacket / field_pants / field_boots / lucky_charm
2 张方块 16x16：marker / marker_base
3 张实体：necromorph 64x64、necromorph_growth 16x16、necromorph_arm 16x32
1 张模组图标：icon.png 128x128

本包待绘制（6 张，均为当前占位图或缺资源）
--------------------------------------------
见下表。每张都按"必需尺寸"导出空白画布，文件名与路径即为最终落盘位置。

其中两张护甲贴图是**缺资源**而非占位：26.2 的穿戴护甲走
assets/<ns>/equipment/<id>.json → textures/entity/equipment/<layer>/<id>.png，
现在野战三件套用的是原版 iron 的 asset，所以身上看起来就是铁甲。
画好后我会加 equipment JSON 并改成自定义 ArmorMaterial（代码侧，P4）。
humanoid（上身层）与 humanoid_leggings（腿部层）都是 64x32 原版 UV。

后续批次（尚未注册为物品，先把美术催出来再写代码）
--------------------------------------------------
按内容清单第 2 节，原作共 13 行弹种 → 8 个枚举；本 mod 目前只有 ammo_light 一种。
建议每张 16x16、同一底色系、用弹头形状与色带区分：
  ammo_def   标准弹     黄铜弹壳 + 钢灰弹头
  ammo_tracer 曳光弹    亮橙尾焰
  ammo_hp    空尖弹     黄铜 + 开口弹头
  ammo_dam   达姆弹     暗红底 + 凹槽
  ammo_fire  燃烧弹     橙红 + 火星
  ammo_ap    穿甲弹     深蓝钢芯
  ammo_ns    无壳弹     短粗、无壳
  ammo_bad   劣质弹     锈棕 + 斑驳
以及弹药原料的分级变体、4 档战利品箱（if 掉落系统落地）。

README.txt 里提到的检查项（尺寸/透明度/PNG 解码）在合并前都要复查一遍。
"""


def blank_canvas(width, height):
    """A transparent RGBA PNG, no dependencies beyond the standard library."""
    raw = b"".join(b"\x00" + b"\x00\x00\x00\x00" * width for _ in range(height))

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", __import__("zlib").crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", __import__("zlib").compress(raw, 9))
    png += chunk(b"IEND", b"")
    return png


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    rows = []
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("assets/g2xmc/README.txt", MANIFEST)
        for rel, (w, h, note) in sorted(PENDING.items()):
            arc = "assets/g2xmc/" + rel
            z.writestr(arc, blank_canvas(w, h))
            rows.append((rel, w, h, note))
    print("wrote", OUT)
    for rel, w, h, note in rows:
        print("  %-46s %2dx%-2d  %s" % (rel, w, h, note))


if __name__ == "__main__":
    main()
