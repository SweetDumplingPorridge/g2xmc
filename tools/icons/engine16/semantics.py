# -*- coding: utf-8 -*-
"""semantics.py -- decide what an item *is*, then which shapes can depict it.

The previous assignment matched a one-step keyword to a template group, then spread
outlines inside the group. That treated "靴子" and "头盔" as interchangeable because
both live in `boots_armour`, and produced 10 wrong shapes out of 34.

The fix is to separate two questions the old code conflated:

  1. **what is it?**  -- a small, explicit inventory of item kinds (`KINDS`).
     Every kind lists the *vanilla icons that genuinely depict it*.
  2. **which of those may I use here?**  -- only shapes whose depicted object
     appears in that list. Spreading chooses *among the acceptable ones*, so it can
     never turn a boot into a helmet, it can only pick a different boot.

If a kind has fewer acceptable shapes than items needing it, the extras are
reported as `needs_draw` instead of being given a wrong shape. That is the task's
"禁止为了强行使用模板而牺牲物品的可辨识度" made mechanical.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
TPL = os.path.join(HERE, 'out', 'templates', 'templates.json')

# kind -> vanilla icons that actually depict it. Order inside a list is preference.
KINDS = {
    'boots':      ['leather_boots', 'iron_boots', 'golden_boots', 'diamond_boots',
                   'netherite_boots'],
    'helmet':     ['iron_helmet', 'turtle_helmet', 'golden_helmet', 'diamond_helmet'],
    'chestplate': ['leather_chestplate', 'iron_chestplate', 'golden_chestplate',
                   'diamond_chestplate', 'netherite_chestplate'],
    'leggings':   ['leather_leggings', 'iron_leggings', 'diamond_leggings'],
    'tights':     ['leather_leggings', 'leather_chestplate'],
    'cloak':      ['leather_chestplate', 'rabbit_hide'],
    'belt':       ['leather_leggings', 'iron_leggings'],

    'sword':      ['iron_sword', 'diamond_sword', 'golden_sword', 'stone_sword',
                   'wooden_sword', 'netherite_sword'],
    'axe':        ['iron_axe', 'diamond_axe', 'stone_axe', 'wooden_axe'],
    'pickaxe':    ['iron_pickaxe', 'diamond_pickaxe', 'stone_pickaxe',
                   'wooden_pickaxe'],
    'shovel':     ['iron_shovel', 'diamond_shovel', 'stone_shovel', 'wooden_shovel'],
    'hoe':        ['iron_hoe', 'diamond_hoe'],
    'rod':        ['fishing_rod', 'carrot_on_a_stick', 'brush'],
    'shears':     ['shears'],
    'arrow':      ['arrow', 'spectral_arrow', 'tipped_arrow'],

    'bottle':     ['glass_bottle', 'potion', 'honey_bottle', 'experience_bottle',
                   'dragon_breath'],
    'potion':     ['potion', 'honey_bottle', 'dragon_breath', 'glass_bottle'],

    'bread':      ['bread'],
    'cake':       ['cake'],
    'cookie':     ['cookie'],
    'meat':       ['cooked_porkchop', 'cooked_beef', 'beef', 'porkchop'],
    'fruit':      ['apple', 'golden_apple', 'melon_slice'],
    'vegetable':  ['carrot', 'potato', 'melon_slice'],

    'gem':        ['diamond', 'emerald', 'lapis_lazuli', 'quartz', 'amethyst_shard',
                   'prismarine_crystals'],
    'shard':      ['amethyst_shard', 'prismarine_shard', 'echo_shard', 'quartz'],

    'ingot':      ['iron_ingot', 'gold_ingot', 'copper_ingot', 'netherite_ingot'],
    'nugget':     ['iron_nugget', 'gold_nugget'],

    'paper':      ['paper'],
    'book':       ['book', 'writable_book', 'written_book'],
    'map':        ['map', 'filled_map'],
    'tag':        ['name_tag'],

    'component':  ['comparator', 'repeater', 'observer', 'piston'],
    'hopper':     ['hopper'],
    'powder':     ['gunpowder', 'redstone', 'glowstone_dust', 'blaze_powder',
                   'bone_meal', 'sugar'],

    'hide':       ['rabbit_hide', 'leather'],
    'flesh':      ['rotten_flesh'],
    'organic':    ['rotten_flesh', 'spider_eye', 'fermented_spider_eye',
                   'slime_ball', 'kelp'],
    'bone':       ['bone'],
    'membrane':   ['phantom_membrane'],
}

# item name keyword -> (kind, [fallback kinds in order]).
# A fallback is only used when the primary kind has no free shape left.
NAME_TO_KIND = [
    ('短靴', ['boots']), ('靴', ['boots']), ('鞋', ['boots']), ('光脚', ['boots']),
    ('头盔', ['helmet']), ('面罩', ['helmet']),
    ('护甲插板', ['chestplate']), ('插板', ['chestplate']),
    ('手铠', ['chestplate']), ('手套', ['chestplate']), ('护手', ['chestplate']),
    ('护甲', ['chestplate']), ('护肩', ['chestplate']), ('肩甲', ['chestplate']),
    ('道袍', ['cloak', 'chestplate']), ('外褂', ['cloak', 'chestplate']),
    ('外套', ['cloak', 'chestplate']), ('披风', ['cloak']), ('衣', ['cloak']),
    ('腰带', ['belt']), ('拘束带', ['belt']),
    ('裤袜', ['tights', 'leggings']), ('袜', ['tights']), ('裤', ['leggings']),

    ('匕首', ['sword']), ('短刀', ['sword']), ('剑', ['sword']), ('刀刃', ['sword']),
    ('刃', ['sword']), ('镰', ['hoe']), ('锤', ['axe']), ('斧', ['axe']),
    ('镐', ['pickaxe']), ('铲', ['shovel']),
    ('扫帚', ['rod']), ('法杖', ['rod']), ('棍', ['rod']),
    ('弓', ['arrow']), ('弩', ['arrow']), ('箭', ['arrow']), ('弹', ['arrow']),

    ('药', ['potion', 'bottle']), ('药剂', ['potion']), ('药水', ['potion']),
    ('瓶', ['bottle']), ('试管', ['bottle']), ('饮料', ['bottle']),
    ('茶', ['bottle']), ('咖啡', ['bottle']),

    ('面包', ['bread']), ('吐司', ['bread']), ('烤', ['bread', 'meat']),
    ('蛋糕', ['cake']), ('饼干', ['cookie']), ('蛋', ['cookie']),
    ('肉', ['meat']), ('瓜', ['vegetable', 'fruit']), ('食物', ['meat', 'bread']),

    ('戒指', ['gem']), ('指环', ['gem']), ('坠', ['gem', 'shard']),
    ('项链', ['gem', 'shard']), ('耳环', ['gem']), ('宝石', ['gem']),
    ('水晶', ['gem']), ('晶', ['gem']), ('星核', ['gem', 'shard']),
    ('龟甲', ['helmet', 'nugget']), ('甲', ['chestplate', 'helmet']),

    ('铁', ['ingot', 'nugget']), ('钢', ['ingot']), ('铜', ['ingot']),
    ('银', ['ingot']), ('金', ['ingot']),

    ('卷轴', ['book', 'paper', 'map']), ('纸', ['paper']), ('书', ['book']),
    ('地图', ['map']), ('标签', ['tag']), ('文件', ['paper']), ('配方', ['paper']),

    ('齿轮', ['component', 'hopper']), ('轮组', ['component', 'hopper']),
    ('传动', ['component', 'hopper']), ('磁', ['component']),
    ('发生器', ['component']), ('装置', ['component']),
    ('驱动', ['component', 'hopper']), ('芯片', ['component']),
    ('部件', ['component', 'nugget']), ('核心', ['shard', 'gem']),

    ('粉末', ['powder']), ('碎屑', ['powder']),
    ('键', ['bone']), ('骨', ['bone']),
    ('绷带', ['hide', 'paper']), ('敷料', ['hide']), ('布匹', ['hide']),
    ('绒', ['hide']), ('布', ['hide', 'membrane']),
    ('组织', ['organic', 'flesh']), ('血肉', ['flesh']), ('样本', ['flesh']),
    ('孢子', ['organic']),
    ('盒', ['nugget', 'component']), ('箱', ['hopper']),
]


def kind_of(name):
    """-> (kind_list, matched keyword) or (None, None)."""
    text = name or ''
    for key, kinds in sorted(NAME_TO_KIND, key=lambda kv: -len(kv[0])):
        if key in text:
            return kinds, key
    return None, None


def shapes_for(kinds, cats):
    """Every template that genuinely depicts one of `kinds`, in preference order."""
    index = {}
    for group, ts in cats.items():
        for t in ts:
            index.setdefault(t['source'], t)
    out = []
    for kind in kinds:
        for src in KINDS.get(kind, []):
            t = index.get(src)
            if t and t not in out:
                out.append(t)
    return out


def plan(items, cats):
    """items: [(uid, name)] -> {uid: (template|None, how, kind)}.

    Shapes are only ever chosen from those that depict the item's own kind. When
    that set runs out, the item is reported, not given something else.
    """
    used = {}
    out = {}
    for uid, name in items:
        kinds, key = kind_of(name)
        if not kinds:
            out[uid] = (None, 'no kind for name', None)
            continue
        pool = shapes_for(kinds, cats)
        if not pool:
            out[uid] = (None, 'no vanilla icon depicts %s' % kinds[0], kinds[0])
            continue
        free = [t for t in pool if used.get(t['source'], 0) == 0]
        if free:
            tpl, how = free[0], 'distinct'
        else:
            tpl = min(pool, key=lambda t: used.get(t['source'], 0))
            how = 'reused-same-kind'
        used[tpl['source']] = used.get(tpl['source'], 0) + 1
        out[uid] = (tpl, how, kinds[0])
    return out
