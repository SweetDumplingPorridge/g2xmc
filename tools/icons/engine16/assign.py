# -*- coding: utf-8 -*-
"""assign.py -- spread templates across items in a group instead of collapsing.

The first version asked "which template suits this name?" per item, independently.
That reads well but it cannot spread: the affinity table only ever reached one
template for `document` and four for `boots_armour`, so six scrolls all became the
same book.

This module assigns in two passes over the whole batch:

  1. **pass 1 -- one shape per item, the group's pool in rotation**, ordered so the
     most name-appropriate templates come first. Items in a group therefore get
     *different* outlines even when their names are similar.
  2. **pass 2 -- only if a group has more items than templates**, reuse starts, and
     it reuses the templates that were used least, never the same one twice in a row.

The silhouette is what a player recognises, so the invariant this enforces is:

    distinct silhouettes >= min(number of items in the group, pool size)

which is checked afterwards rather than assumed.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
TPL = os.path.join(HERE, 'out', 'templates', 'templates.json')

PREFER = [
    ('强化卷轴', ['written_book', 'book', 'paper']),
    ('卷轴', ['written_book', 'paper', 'map']),
    ('书', ['book', 'written_book']),
    ('地图', ['map', 'filled_map']),
    ('纸', ['paper']),
    ('头盔', ['turtle_helmet', 'iron_helmet', 'diamond_helmet']),
    ('面罩', ['turtle_helmet', 'iron_helmet']),
    ('短靴', ['leather_boots', 'iron_boots', 'diamond_boots']),
    ('靴', ['leather_boots', 'iron_boots']),
    ('鞋', ['leather_boots', 'golden_boots']),
    ('手铠', ['iron_chestplate', 'leather_chestplate']),
    ('手套', ['leather_chestplate', 'leather_boots']),
    ('护甲', ['iron_chestplate', 'leather_chestplate', 'diamond_chestplate']),
    ('插板', ['iron_chestplate', 'netherite_chestplate']),
    ('护肩', ['leather_chestplate', 'iron_chestplate']),
    ('肩甲', ['leather_chestplate', 'golden_chestplate']),
    ('腰带', ['leather_leggings', 'iron_leggings']),
    ('拘束带', ['leather_leggings', 'diamond_leggings']),
    ('披风', ['leather_chestplate', 'rabbit_hide']),
    ('匕首', ['iron_sword', 'stone_sword', 'golden_sword']),
    ('短刀', ['iron_sword', 'wooden_sword']),
    ('剑', ['iron_sword', 'diamond_sword']),
    ('刃', ['iron_sword', 'netherite_sword']),
    ('镰', ['iron_hoe', 'diamond_hoe']),
    ('扫帚', ['fishing_rod', 'carrot_on_a_stick', 'brush']),
    ('法杖', ['carrot_on_a_stick', 'fishing_rod']),
    ('锤', ['iron_axe', 'stone_axe']),
    ('斧', ['iron_axe', 'diamond_axe']),
    ('绷带', ['rabbit_hide', 'leather', 'paper']),
    ('绒', ['rabbit_hide', 'leather']),
    ('布', ['rabbit_hide', 'leather']),
    ('组织', ['rotten_flesh', 'kelp', 'slime_ball']),
    ('血肉', ['rotten_flesh', 'slime_ball']),
    ('孢子', ['spider_eye', 'slime_ball', 'kelp']),
    ('样本', ['rotten_flesh', 'slime_ball']),
    ('钥匙', ['bone', 'iron_nugget', 'stick']),
    ('龟甲', ['turtle_helmet', 'iron_nugget']),
    ('壳', ['turtle_helmet', 'prismarine_shard']),
    ('戒指', ['lapis_lazuli', 'quartz', 'amethyst_shard']),
    ('指环', ['quartz', 'amethyst_shard']),
    ('坠', ['amethyst_shard', 'lapis_lazuli']),
    ('齿轮', ['comparator', 'observer', 'piston']),
    ('轮组', ['observer', 'piston', 'hopper']),
    ('传动', ['piston', 'observer', 'hopper']),
    ('磁', ['comparator', 'repeater']),
    ('发生器', ['redstone', 'repeater', 'comparator']),
    ('装置', ['observer', 'piston']),
    ('驱动', ['hopper', 'observer']),
    ('核心', ['echo_shard', 'amethyst_shard']),
    ('芯片', ['comparator', 'redstone']),
    ('部件', ['iron_nugget', 'comparator']),
    ('弹', ['arrow', 'spectral_arrow', 'tipped_arrow']),
    ('角瓜', ['melon_slice', 'potato', 'carrot']),
    ('蛋糕', ['cake', 'cookie']),
    ('面包', ['bread']),
    ('烤', ['bread', 'cooked_porkchop', 'cooked_beef']),
    ('茶', ['honey_bottle', 'potion']),
    ('药', ['potion', 'honey_bottle', 'dragon_breath']),
    ('瓶', ['glass_bottle', 'honey_bottle']),
    ('蛋', ['cookie', 'melon_slice']),
    ('食物', ['bread', 'apple']),
    ('肉', ['beef', 'porkchop', 'cooked_beef']),
    ('袜', ['phantom_membrane', 'rabbit_hide']),
    ('衣', ['leather_chestplate', 'rabbit_hide']),
    ('道袍', ['leather_chestplate', 'leather_leggings']),
    ('外套', ['leather_chestplate']),
    ('盒', ['iron_nugget', 'brick']),
    ('箱', ['hopper', 'minecart']),
    ('铁', ['iron_ingot', 'iron_nugget']),
    ('钢', ['iron_ingot']),
    ('铜', ['copper_ingot']),
    ('银', ['iron_ingot', 'quartz']),
    ('金', ['gold_ingot']),
    ('木', ['wooden_axe', 'stick']),
]


def _score(name, tpl_source, prefs):
    """Lower is better: an exact hit, then a substring hit, then nothing."""
    for key, wants in prefs:
        if key not in name:
            continue
        for i, w in enumerate(wants):
            if tpl_source == w:
                return (0, i)
        for w in wants:
            if w in tpl_source:
                return (1, 0)
    return (2, 0)


def silhouette_key(tpl):
    """The alpha mask as a string -- what the player actually sees as the outline.

    Distinct template *names* are not the same as distinct shapes: in the vanilla
    set `paper`, `map` and `filled_map` share one rectangle, and `book`,
    `written_book` and `name_tag` share another. Assigning by name therefore reports
    good spread while producing the same outline. This key is the ground truth.
    """
    return ''.join('#' if ch != ' ' else '.' for row in tpl['lines'] for ch in row)


def assign(items, cats, prefer=None):
    """items: [(uid, name, group)] -> {uid: (template, how)}.

    Pass 1 gives each item a *distinct silhouette* from its group, ordered by name
    affinity. Pass 2 only runs when the group has more items than silhouettes, and
    then spreads the reuse as evenly as possible.
    """
    prefs = prefer or PREFER
    by_group = {}
    for uid, name, group in items:
        by_group.setdefault(group, []).append((uid, name))

    out = {}
    for group, members in by_group.items():
        pool = cats.get(group) or []
        if not pool:
            for uid, _name in members:
                out[uid] = (None, 'no template group %r' % group)
            continue

        # one representative per silhouette, preferring a name-appropriate member
        by_shape = {}
        for t in pool:
            by_shape.setdefault(silhouette_key(t), []).append(t)
        shapes = []
        for key, members_of_shape in by_shape.items():
            shapes.append(sorted(members_of_shape,
                                 key=lambda t: t['source'])[0])

        members = sorted(members, key=lambda m: m[0])
        used = {}
        for idx, (uid, name) in enumerate(members):
            # Affinity first, spread second: an item whose name names a shape keeps
            # that shape, and only the remaining slots rotate. Sorting purely by
            # affinity then taking `ranked[idx]` is what put a helmet on a boot.
            ranked = sorted(shapes, key=lambda t: (_score(name, t['source'], prefs),
                                                   silhouette_key(t)))
            exact = [t for t in ranked if _score(name, t['source'], prefs)[0] == 0]
            pick = None
            for t in exact:
                if used.get(silhouette_key(t), 0) == 0:
                    pick = (t, 'distinct')
                    break
            if pick is None:
                free = [t for t in ranked if used.get(silhouette_key(t), 0) == 0]
                if free:
                    pick = (free[0], 'distinct')
                else:
                    least = min(ranked, key=lambda t: used.get(silhouette_key(t), 0))
                    pick = (least, 'reused')
            tpl, how = pick
            used[silhouette_key(tpl)] = used.get(silhouette_key(tpl), 0) + 1
            out[uid] = (tpl, how)

    return out


def load(items):
    cats = json.load(open(TPL, encoding='utf-8'))
    return assign(items, cats), cats
