# -*- coding: utf-8 -*-
"""english_terms.py -- map the catalogue's Chinese nouns to words the model knows.

The probe (out/probe_text/probe.png) showed this matters: with the same seed and
palette, "a sword" produced a thin gray blade while the Chinese item name produced
an ambiguous slab. pixy's text tower is a CLIP model with an English vocabulary,
so an English noun is the only way to steer it.

This is a *lookup*, not a translation: an unknown name falls back to the slot/kind
word and is recorded, so the run can report how many items it could name instead of
silently emitting slabs for all of them.
"""
# longest first: longer keys are more specific ("手铠" before "手")
NOUNS = [
    ('手铠', 'armoured gauntlet'), ('手套', 'glove'), ('护手', 'gauntlet'),
    ('短靴', 'short boot'), ('靴', 'boot'), ('鞋', 'shoe'),
    ('头盔', 'helmet'), ('面罩', 'visor'), ('护甲插板', 'armour plate'),
    ('护肩', 'shoulder pad'), ('肩甲', 'shoulder guard'), ('披风', 'cloak'),
    ('道袍', 'robe'), ('外褂', 'robe'), ('布甲', 'cloth armour'),
    ('护甲', 'armour'), ('腰带', 'belt'), ('拘束带', 'strapped belt'),
    ('裤袜', 'tights'), ('袜', 'sock'), ('裤', 'trousers'),
    ('戒指', 'ring'), ('指环', 'ring'), ('项链', 'necklace'), ('坠饰', 'pendant'),
    ('吊坠', 'pendant'), ('耳环', 'earring'), ('手镯', 'bracelet'),
    ('匕首', 'dagger'), ('短刀', 'short blade'), ('长刀', 'long blade'),
    ('刀刃', 'blade'), ('刃', 'blade'), ('剑', 'sword'), ('扫帚', 'broom'),
    ('镰', 'scythe'), ('锤', 'hammer'), ('斧', 'axe'), ('矛', 'spear'),
    ('枪', 'gun'), ('弓', 'bow'), ('弩', 'crossbow'), ('棍', 'staff'),
    ('法杖', 'staff'), ('卷轴', 'scroll'), ('附魔卷轴', 'enchanted scroll'),
    ('绷带', 'bandage'), ('药', 'potion'), ('药剂', 'potion'), ('药水', 'potion'),
    ('饮料', 'drink'), ('食物', 'food'), ('蛋糕', 'cake'), ('面包', 'bread'),
    ('肉', 'meat'), ('瓜', 'cucumber'), ('茶', 'tea'), ('咖啡', 'coffee'),
    ('钥匙', 'key'), ('盒', 'box'), ('箱', 'chest'), ('包', 'bag'),
    ('绒布', 'cloth roll'), ('布匹', 'cloth roll'), ('布', 'cloth'),
    ('树皮', 'bark'), ('板', 'plank'), ('木材', 'lumber'),
    ('龟甲', 'tortoise shell'), ('壳', 'shell'), ('甲', 'shell'),
    ('轮组', 'gear wheel'), ('齿轮', 'gear'), ('传动', 'transmission'),
    ('组织', 'flesh sample'), ('样本', 'sample'), ('标本', 'specimen'),
    ('弹', 'cartridge'), ('子弹', 'bullet'), ('弹药', 'ammo'),
    ('磁', 'magnet'), ('发生器', 'generator'), ('装置', 'device'),
    ('驱动', 'drive unit'), ('核心', 'core'), ('芯片', 'chip'),
    ('涂装', 'paint swatch'), ('地图', 'map'), ('书', 'book'),
    ('短靴', 'short boot'), ('靴子', 'boot'), ('雪地靴', 'snow boot'),
    ('蛋', 'egg'), ('糕点', 'pastry'), ('饼', 'biscuit'),
    ('震', 'vibration module'), ('星核', 'star core'),
]

# Names that read badly when the noun is dropped in bare: "a equipment piece" is not
# English the text encoder has seen. Bare-noun prompts work better for some words,
# so those are emitted without the article.
NO_ARTICLE = {'equipment piece', 'consumable item', 'miscellaneous object',
              'armour', 'cloth armour', 'armour plate'}

# fallback by category when the name yields nothing
BY_SLOT = {
    '手部': 'glove', '脚部': 'boot', '头部': 'helmet', '腰部': 'belt',
    '身体': 'armour', '腿部': 'trousers', '背部': 'backpack',
    '饰品': 'trinket', '主武器': 'sword', '副武器': 'pistol',
}
BY_GROUP = {
    '消耗品': 'consumable item', '杂物': 'miscellaneous object',
    '强化部件': 'folded paper packet', '装备': 'equipment piece',
}


def noun_for(name, slot='', group=''):
    """-> (english noun, how it was found)."""
    text = name or ''
    # longest keys first so 附魔卷轴 does not resolve as 卷轴
    for key, word in sorted(NOUNS, key=lambda kv: -len(kv[0])):
        if key in text:
            return word, 'name:' + key
    for key, word in BY_SLOT.items():
        if key and key in str(slot):
            return word, 'slot'
    return BY_GROUP.get(group, 'object'), 'group'
