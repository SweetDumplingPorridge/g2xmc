#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""export_item_catalogue.py -- build the owner-facing catalogue workbook from
`tools/gameplay/decoded/item_tables.json`.

Inputs
  tools/gameplay/decoded/item_tables.json     (decode_item_tables.py)
  export/icons/icon_map.json                  (decode_item_icons.py)

Output
  export/G2物品总表.xlsx     9 sheets: items / categories / suits / suit tiers /
                             rarity+price / method notes / pricing detail /
                             affix roll ranges / affix grant rules

The workbook is a *readable, reviewable snapshot* for the owner and for anyone
doing pixel-art or balance work. It is not a runtime resource: the mod reads
`src/main/resources/data/g2xmc/gameplay/catalogue.json`.

Requires openpyxl.
"""
import argparse
import collections
import json
import os
import re
import sys

from openpyxl import Workbook
from openpyxl.styles import Alignment, Border, Font, PatternFill, Side
from openpyxl.utils import get_column_letter

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, '..', '..'))

# Rarity enum suffixes, in ascending quality order (verified: ordinal 0..5).
LV_ORDER = ['NewEnumerator0', 'NewEnumerator3', 'NewEnumerator4',
            'NewEnumerator5', 'NewEnumerator6', 'NewEnumerator7']
LV_CN = ['劣质', '普通', '优良', '精良', '史诗', '遗物']
LV_EN = ['Rough', 'Common', 'Fine', 'Superior', 'Epic', 'Relic']
LV_COLOR = ['9E9E9E', '3FBF52', '2E6FDB', 'C4409A', 'D07A20', 'D03232']

SLOT_ORDER = ['NewEnumerator0', 'NewEnumerator3', 'NewEnumerator4', 'NewEnumerator5',
              'NewEnumerator6', 'NewEnumerator7', 'NewEnumerator8', 'NewEnumerator9',
              'NewEnumerator10', 'NewEnumerator11', 'NewEnumerator12', 'NewEnumerator13']
SLOT_CN = ['手部（手套/手铠）', '腰部（腰带/束带）', '主武器类', '副武器/匕首',
           '上装（外套/夹克）', '下装/腿甲', '护盾发生器', '护甲（肩甲/胸甲）',
           '背包/挎包', '涂装', '袜子', '饰品类']
USE_CN = {'NewEnumerator0': '绷带', 'NewEnumerator3': '食物', 'NewEnumerator15': '道具'}
MISC_CN = {'NewEnumerator0': '金属弹药', 'NewEnumerator15': '甜味弹药',
           'NewEnumerator16': '货币/材料', 'NewEnumerator17': '科技数据',
           'NewEnumerator18': 'VIP 科技数据'}

# Display conversion (derived by cross-checking every suit tier against the
# game's own table_EQ_suit_info_show text; see DECISIONS D61).
DEGREE_X2 = {'NewEnumerator17'}          # 护盾角度: stored value is half the displayed degrees
SEC_PER_10 = {'NewEnumerator16': 1.0,    # 护盾回复延迟 1S   -> 10%
              'NewEnumerator23': 2.0,    # 绷带冷却     2S   -> 10%
              'NewEnumerator36': 0.5}    # 耐力回复延迟 0.5S -> 10%
ALIAS = {'暴击伤害倍率': '暴击伤害', '护甲防御效率': '护甲效率'}

MAIN_RATE = 1.05                          # constant passed to PE_item_random_value_bullet
RAND_LO, RAND_HI = 0.8, 1.2               # PE_item_random_value_* roll window

HDR_FILL = PatternFill('solid', fgColor='1F3864')
HDR_FONT = Font(color='FFFFFF', bold=True, size=10)
THIN = Side(style='thin', color='D0D0D0')
BORDER = Border(left=THIN, right=THIN, top=THIN, bottom=THIN)


def style_header(ws, ncols, height=30):
    for c in range(1, ncols + 1):
        cell = ws.cell(row=1, column=c)
        cell.fill = HDR_FILL
        cell.font = HDR_FONT
        cell.alignment = Alignment(horizontal='center', vertical='center', wrap_text=True)
    ws.freeze_panes = 'A2'
    ws.row_dimensions[1].height = height


def fnum(x):
    try:
        return float(x)
    except (TypeError, ValueError):
        return None


def band(base, rate):
    b, r = fnum(base), fnum(rate)
    if b is None or r is None or b <= 0 or r <= 0:
        return 0.0, 0.0
    mid = b * r
    return round(mid * RAND_LO, 1), round(mid * RAND_HI, 1)


def dis_band(base, rate):
    lo, hi = band(base, rate)
    return round(lo * MAIN_RATE, 1), round(hi * MAIN_RATE, 1)


class Catalogue(object):
    def __init__(self, data):
        self.d = data
        self.lv_index = {k: i for i, k in enumerate(LV_ORDER)}
        self.price = {}
        for row in data['price']:
            self.price[self.lv_index[row['rarity_enum']]] = (row['money'], row['bullet'])
        self.gain = {g['key']: g for g in data['gain_types']}
        self.gain_zh_by_name = {g['zh']: g for g in data['gain_types']}

    def lv(self, enum):
        return self.lv_index.get(enum)

    # ---- affix display -------------------------------------------------
    def fmt_gain(self, key, num, with_name=True):
        g = self.gain.get(key, {})
        plus = g.get('plus', True)
        sign = '+' if num >= 0 else '-'
        n = abs(num)
        zh = ALIAS.get(g.get('zh'), g.get('zh') or key)
        if key in DEGREE_X2:
            body = '%s%g度' % (sign, round(n * 2, 4))
        elif key in SEC_PER_10:
            body = '%s%g%%' % (sign, round(n / SEC_PER_10[key] * 10, 4))
        else:
            unit = g.get('unit')
            if unit == 'NewEnumerator0':          # %
                shown = '-' if (not plus and num > 0) else sign
                body = '%s%g%%' % (shown, round(n * 100, 4))
            elif unit == 'NewEnumerator3':        # degree
                body = '%s%g度' % (sign, round(n * 2, 4))
            elif unit == 'NewEnumerator4':        # block
                body = '%s%g格' % (sign, round(n, 4))
            elif unit == 'NewEnumerator1':        # S
                body = '%s%gS' % (sign, round(n, 4))
            else:
                body = '%s%g' % (sign, round(n, 4))
        return (zh + body) if with_name else body

    # ---- item rows -----------------------------------------------------
    def items(self):
        out = []
        for r in self.d['equipment']:
            i = self.lv(r['rarity_enum'])
            money, bullet = self.price.get(i, (None, None))
            smin, smax = band(money, r['money_rate'])
            dmin, dmax = dis_band(bullet, r['bullet_rate'])
            out.append(dict(
                uid=r['global_id'], name=r['name'], cat='装备',
                sub=SLOT_CN[SLOT_ORDER.index(r['slot_enum'])] if r['slot_enum'] in SLOT_ORDER else '',
                lv=i, desc=r['type_text'], flavour=r['flavour'],
                smin=smin, smax=smax, dmin=dmin, dmax=dmax,
                base_money=money, money_rate=r['money_rate'],
                base_bullet=bullet, bullet_rate=r['bullet_rate'],
                src='table_equipment_info', row=r['global_id'],
                suit=r['suit_id']))
        for r in self.d['use']:
            i = self.lv(r['rarity_enum'])
            smin, smax = band(r['price_money'], 1.0)
            dmin, dmax = dis_band(r['price_bullet'], 1.0)
            out.append(dict(
                uid=r['global_id'], name=r['name'], cat='消耗品',
                sub=USE_CN.get(r['kind_enum'], r['kind_enum'] or ''),
                lv=i, desc=r['type_text'], flavour=r['flavour'],
                smin=smin, smax=smax, dmin=dmin, dmax=dmax,
                base_money=r['price_money'], money_rate=1.0,
                base_bullet=r['price_bullet'], bullet_rate=1.0,
                src='table_use_info', row=r['global_id'], suit=None))
        for r in self.d['misc']:
            i = self.lv(r['rarity_enum'])
            smin, smax = band(r['price_money'], 1.0)
            dmin, dmax = dis_band(r['price_bullet'], 1.0)
            out.append(dict(
                uid=r['global_id'], name=r['name'],
                cat='杂物', sub=MISC_CN.get(r['kind_enum'], r['kind_enum'] or ''),
                lv=i, desc=r['type_text'], flavour=r['flavour'],
                smin=smin, smax=smax, dmin=dmin, dmax=dmax,
                base_money=r['price_money'], money_rate=1.0,
                base_bullet=r['price_bullet'], bullet_rate=1.0,
                src='table_Misc_info', row=r['global_id'], suit=None))
        for r in self.d['upgrade_mods']:
            i = self.lv(r['rarity_enum'])
            smin, smax = band(r['price_money'], 1.0)
            dmin, dmax = dis_band(r['price_bullet'], 1.0)
            out.append(dict(
                uid=r['global_id'], name=r['name'], cat='杂物', sub='强化部件',
                lv=i, desc=r['type_text'], flavour=r['flavour'],
                smin=smin, smax=smax, dmin=dmin, dmax=dmax,
                base_money=r['price_money'], money_rate=1.0,
                base_bullet=r['price_bullet'], bullet_rate=1.0,
                src='table_UG_mod', row=r['global_id'], suit=None))
        out.sort(key=lambda x: x['uid'])
        return out

    # ---- suits ---------------------------------------------------------
    def suits(self, items):
        members = collections.defaultdict(list)
        for it in items:
            if it['suit'] not in (None, -1):
                members[it['suit']].append(it)
        out = []
        for r in self.d['suits']:
            tiers = []
            for t in r['tiers']:
                prev = {}
                if tiers:
                    for k, v in tiers[-1]['cum'].items():
                        prev[k] = v
                inc = [(k, v - prev.get(k, 0)) for k, v in t['gains'].items()
                       if abs(v - prev.get(k, 0)) > 1e-9]
                tiers.append(dict(tier=t['tier'], pieces=t['pieces'],
                                  inc=inc, cum=dict(t['gains']),
                                  official=t.get('show_text') or ''))
            out.append(dict(id=r['id'], name=r['name'], flavour=r['flavour'],
                            tier_map=r['tier_map'], tiers=tiers,
                            members=sorted(members.get(r['id'], []), key=lambda x: x['uid'])))
        return out


def build(data, icon_map, out_path):
    cat = Catalogue(data)
    items = cat.items()
    suits = cat.suits(items)
    assert len(items) == 1516, len(items)
    assert len(suits) == 75, len(suits)

    wb = Workbook()

    # ---------------- Sheet 1: 物品总表 ----------------
    ws = wb.active
    ws.title = '物品总表'
    cols = ['序号', '物品ID', '名称', '大类', '子类', '稀有度', '类型描述', '专属描述（风味文本）',
            '变卖值下限', '变卖值上限', '拆解值下限', '拆解值上限', '来源表', '行号', '图标PNG']
    ws.append(cols)
    style_header(ws, len(cols))
    for it in items:
        icon = icon_map.get(str(it['uid']), {})
        ws.append([it['uid'], it['uid'], it['name'], it['cat'], it['sub'],
                   LV_CN[it['lv']] if it['lv'] is not None else '',
                   it['desc'], it['flavour'],
                   it['smin'], it['smax'], it['dmin'], it['dmax'],
                   it['src'], it['row'], icon.get('png', '')])
    for i, w in enumerate([7, 9, 34, 8, 20, 8, 55, 70, 12, 12, 12, 12, 22, 7, 46], 1):
        ws.column_dimensions[get_column_letter(i)].width = w
    for rr in range(2, ws.max_row + 1):
        ws.row_dimensions[rr].height = 30
        for cc in range(1, len(cols) + 1):
            cell = ws.cell(row=rr, column=cc)
            cell.border = BORDER
            if cc in (1, 2, 6, 9, 10, 11, 12, 14):
                cell.alignment = Alignment(horizontal='center', vertical='center')
            elif cc in (7, 8):
                cell.alignment = Alignment(vertical='top', wrap_text=True)
            else:
                cell.alignment = Alignment(vertical='center')
        lv = items[rr - 2]['lv']
        if lv is not None:
            ws.cell(row=rr, column=6).font = Font(bold=True, color=LV_COLOR[lv])
    ws.auto_filter.ref = 'A1:%s%d' % (get_column_letter(len(cols)), ws.max_row)

    # ---------------- Sheet 2: 分类统计 ----------------
    ws2 = wb.create_sheet('分类统计')
    ws2.append(['大类', '子类', '数量'])
    style_header(ws2, 3)
    order = {'装备': 0, '消耗品': 1, '杂物': 2}
    cnt = collections.Counter((i['cat'], i['sub']) for i in items)
    for (c, s), n in sorted(cnt.items(), key=lambda x: (order.get(x[0][0], 9), -x[1])):
        ws2.append([c, s, n])
    ws2.append([])
    ws2.append(['合计', '', len(items)])
    ws2.cell(row=ws2.max_row, column=1).font = Font(bold=True)
    ws2.cell(row=ws2.max_row, column=3).font = Font(bold=True)
    for i, w in enumerate([12, 26, 10], 1):
        ws2.column_dimensions[get_column_letter(i)].width = w

    # ---------------- Sheet 3: 套装 ----------------
    ws3 = wb.create_sheet('套装')
    scols = ['套装ID', '套装名称', '套装描述', '件数→档位', '成员件数',
             '档位1 所需件数', '档位1 效果', '档位2 所需件数', '档位2 效果',
             '档位3 所需件数', '档位3 效果', '套装成员（物品ID：名称）']
    ws3.append(scols)
    style_header(ws3, len(scols))
    for s in suits:
        row = [s['id'], s['name'], s['flavour'],
               ' '.join('%s件=第%s档' % (p, t) for p, t in sorted(s['tier_map'].items(), key=lambda x: x[1])),
               len(s['members'])]
        for lv in (1, 2, 3):
            t = next((x for x in s['tiers'] if x['tier'] == lv), None)
            if t:
                row += [t['pieces'], '; '.join(cat.fmt_gain(k, n) for k, n in t['inc'])]
            else:
                row += ['', '']
        row.append('\n'.join('%s：%s' % (m['uid'], m['name']) for m in s['members']))
        ws3.append(row)
    for i, w in enumerate([7, 22, 42, 26, 7, 10, 42, 10, 42, 10, 42, 40], 1):
        ws3.column_dimensions[get_column_letter(i)].width = w
    for rr in range(2, ws3.max_row + 1):
        ws3.row_dimensions[rr].height = 44
        for cc in range(1, len(scols) + 1):
            cell = ws3.cell(row=rr, column=cc)
            cell.border = BORDER
            cell.alignment = Alignment(horizontal='center' if cc in (1, 5, 6, 8, 10) else 'left',
                                       vertical='center', wrap_text=cc not in (1, 5, 6, 8, 10))
        ws3.cell(row=rr, column=2).font = Font(bold=True)
    ws3.auto_filter.ref = 'A1:%s%d' % (get_column_letter(len(scols)), ws3.max_row)

    # ---------------- Sheet 4: 套装效果明细 ----------------
    ws4 = wb.create_sheet('套装效果明细')
    dcols = ['套装ID', '套装名称', '档位', '所需件数', '词条', '原表增量值', '显示效果（增量）',
             '该档累计效果', '官方显示文本', '与官方一致']
    ws4.append(dcols)
    style_header(ws4, len(dcols))
    mismatch = 0
    norm = lambda x: re.sub(r'\s+', '', x or '')
    for s in suits:
        for t in s['tiers']:
            text = '; '.join(cat.fmt_gain(k, n) for k, n in t['inc'])
            cum = '; '.join(cat.fmt_gain(k, n) for k, n in t['cum'].items())
            ok = '是' if norm(text) == norm(t['official']) else '否'
            if ok == '否':
                mismatch += 1
            first = True
            for k, n in t['inc']:
                ws4.append([s['id'] if first else '', s['name'] if first else '',
                            '第%d档' % t['tier'] if first else '', t['pieces'] if first else '',
                            (cat.gain.get(k, {}).get('zh') or k), round(n, 6),
                            cat.fmt_gain(k, n), cum if first else '',
                            t['official'] if first else '', ok if first else ''])
                first = False
    for i, w in enumerate([7, 22, 8, 8, 20, 12, 26, 30, 26, 11], 1):
        ws4.column_dimensions[get_column_letter(i)].width = w
    for rr in range(2, ws4.max_row + 1):
        for cc in range(1, len(dcols) + 1):
            cell = ws4.cell(row=rr, column=cc)
            cell.border = BORDER
            cell.alignment = Alignment(horizontal='center' if cc in (1, 3, 4, 6, 10) else 'left',
                                       vertical='center', wrap_text=cc in (7, 8, 9))
        if ws4.cell(row=rr, column=10).value == '否':
            ws4.cell(row=rr, column=10).font = Font(color='C00000', bold=True)

    # ---------------- Sheet 5: 稀有度与基础价 ----------------
    ws5 = wb.create_sheet('稀有度与基础价')
    ws5.append(['档位', '枚举名', '中文', '英文', '基础变卖价（信用点）', '基础拆解价（弹药材料）', '颜色'])
    style_header(ws5, 7)
    for i in range(6):
        m, b = cat.price.get(i, (None, None))
        ws5.append([i + 1, LV_ORDER[i].replace('NewEnumerator', 'NE'), LV_CN[i], LV_EN[i],
                    m, b, '#' + LV_COLOR[i]])
    for i, w in enumerate([7, 10, 8, 10, 22, 26, 10], 1):
        ws5.column_dimensions[get_column_letter(i)].width = w

    # ---------------- Sheet 6: 词条随机范围 ----------------
    ws6 = wb.create_sheet('词条随机范围')
    rcols = ['词条', '词条名', '方向', '单位', 'small 下限', 'small 上限', 'normal 下限', 'normal 上限',
             'big 下限', 'big 上限', 'random 下限', 'random 上限',
             'small 显示', 'normal 显示', 'big 显示', 'random 显示']
    ws6.append(rcols)
    style_header(ws6, len(rcols))
    roll = collections.defaultdict(dict)
    for r in data['gain_random']:
        roll[r['gain_type']][r['size']] = (r['value_min'], r['value_max'])
    SIZE = ['NewEnumerator1', 'NewEnumerator2', 'NewEnumerator3', 'NewEnumerator0']  # small/normal/big/random
    SIZECN = ['small', 'normal', 'big', 'random']
    UNIT_CN = {'NewEnumerator0': '%', 'NewEnumerator1': 'S', 'NewEnumerator2': 'value',
               'NewEnumerator3': 'degree', 'NewEnumerator4': 'block'}
    for key in sorted(roll, key=lambda k: int(re.sub(r'\D', '', k) or 0)):
        g = cat.gain.get(key, {})
        row = [key.replace('NewEnumerator', 'NE'), g.get('zh', ''),
               '增益 +' if g.get('plus') else '减益 −', UNIT_CN.get(g.get('unit'), '')]
        for s in SIZE:
            lo, hi = roll[key].get(s, (None, None))
            row += [round(lo, 6) if lo is not None else None,
                    round(hi, 6) if hi is not None else None]
        for s in SIZE:
            lo, hi = roll[key].get(s, (None, None))
            row.append('%s ~ %s' % (cat.fmt_gain(key, lo, False) if lo is not None else '',
                                    cat.fmt_gain(key, hi, False) if hi is not None else ''))
        ws6.append(row)
    for i, w in enumerate([7, 20, 8, 7, 11, 11, 11, 11, 11, 11, 11, 11, 15, 15, 15, 15], 1):
        ws6.column_dimensions[get_column_letter(i)].width = w
    for rr in range(2, ws6.max_row + 1):
        for cc in range(1, len(rcols) + 1):
            ws6.cell(row=rr, column=cc).border = BORDER
            ws6.cell(row=rr, column=cc).alignment = Alignment(horizontal='center', vertical='center')
    ws6.auto_filter.ref = 'A1:%s%d' % (get_column_letter(len(rcols)), ws6.max_row)

    # ---------------- Sheet 7: 装备增益赋予规则 ----------------
    ws7 = wb.create_sheet('装备增益赋予规则')
    gcols = ['稀有度', '枚举名', '需求等级', '六维条数 最少', '六维条数 最多',
             '六维总点数 最少', '六维总点数 最多', '类型词条条数 最少', '类型词条条数 最多', '强化上限']
    ws7.append(gcols)
    style_header(ws7, len(gcols))
    for i, r in enumerate(data['random_step']):
        ws7.append([LV_CN[i], r['rarity_enum'].replace('NewEnumerator', 'NE'),
                    '%s 级' % r['level_need_min'],
                    r['gain_class_min'], r['gain_class_max'],
                    r['gain_value_min'], r['gain_value_max'],
                    r['type_class_min'], r['type_class_max'], r['upgrade_max']])
    for i, w in enumerate([8, 8, 9, 14, 14, 15, 15, 16, 16, 10], 1):
        ws7.column_dimensions[get_column_letter(i)].width = w
    for rr in range(2, 2 + len(data['random_step'])):
        for cc in range(1, len(gcols) + 1):
            ws7.cell(row=rr, column=cc).alignment = Alignment(horizontal='center', vertical='center')
            ws7.cell(row=rr, column=cc).border = BORDER

    ws7.append([])
    notes = [
        '说明',
        '· 数据来源：table_equipment_random_step（6 行，按品质一档一行），数值逐列照抄。',
        '· 需求等级：掉落/制作该品质装备时的玩家等级门槛（原表 min = max，为固定值）。',
        '· 六维条数：随机到几条六维属性（STR/VIT/DEX/AGI/INT/POW）。',
        '· 六维总点数：这些属性一共分到多少「点」，点再按权重落到具体某一维。',
        '· 类型词条条数：随机到几条功能性词条（见「词条随机范围」页）。',
        '· 强化上限：该品质装备最多可强化几次。',
        '',
        '抽取流程（反编译 MP_equipment_builder_main.random_EQ_state_gain / set_state_random_gain&type）：',
        '  1) 按 item_LV 命中本页的一行，取出上面 5 个区间。',
        '  2) 六维条数、六维总点数、类型词条条数各自在区间内随机（RandomIntegerInRange，闭区间）。',
        '  3) 总点数按 EQ_state_main_rate% 权重表分配：1 点 = 0.1 … 10 点 = 1.0，',
        '     不足 1 点的余数再按随机权重二次分配，所以实际属性值都是 0.1 的整数倍。',
        '  4) 类型词条从该装备的正/负词条池中抽取，条数取步骤 2 的结果，且不重复。',
        '  5) 词条数值档位（small / normal / big）的区间见「词条随机范围」页；',
        '     random 是整体兜底范围。',
        '',
        '未解码的部分（不要当成已实现）：',
        '  · 具体哪件装备允许哪些词条，存在装备自身的随机池字段里，本次未逐件展开。',
        '  · 词条数值如何叠加到最终属性，属于 P4 装备系统的接线工作。',
    ]
    start = ws7.max_row + 1
    for i, t in enumerate(notes):
        c = ws7.cell(row=start + i, column=1, value=t)
        if i == 0:
            c.font = Font(bold=True, size=11, color='2E6FDB')

    # ---------------- Sheet 8: 计算说明 ----------------
    ws8 = wb.create_sheet('计算说明')
    ws8.column_dimensions['A'].width = 120
    lines = [
        ('G2 Depart 物品数据提取说明', 'title'),
        ('', ''),
        ('数据来源：正式版 G2_depart v1.0.52 的 pak（G2_depart-WindowsNoEditor.pak）。', ''),
        ('由 tools/gameplay/decoded/decode_item_tables.py 解码为 item_tables.json，再由本表生成。', ''),
        ('', ''),
        ('关键点：装备的文本、套装归属、价格倍率来自「构建表」table_equipment_info，', 'h'),
        ('不是运行时主表 table_EQ_info —— 后者这三列全空（item_text_13 全 null、', ''),
        ('item_suit_type_162 全 -1、item_price_* 全 0）。这是 D60 结论的更正，见 D61。', ''),
        ('', ''),
        ('覆盖 1516 行，无缺口无重复（按全局 ID 1..1516 排列）：', 'h'),
        ('　· table_equipment_info  666 行 → 装备（12 个槽位）', ''),
        ('　· table_use_info        105 行 → 消耗品（食物 103 / 绷带 1 / 道具 1）', ''),
        ('　· table_Misc_info       669 行 → 杂物（金属弹药 137 / 甜味弹药 36 / 货币材料 443 /', ''),
        ('　　　　　　　　　　　　　　　　　 科技数据 43 / VIP 科技数据 10）', ''),
        ('　· table_UG_mod           76 行 → 强化部件（同属杂物大类）', ''),
        ('', ''),
        ('稀有度：item_type_1_Equip_LV_Enum 6 档，按序数 0..5 = 劣质/普通/优良/精良/史诗/遗物。', 'h'),
        ('　注意枚举条目名里的 N 不等于存储值（LV_2 的条目名是 NewEnumerator3），本表已按序数校正。', ''),
        ('', ''),
        ('变卖值 = 基础价[稀有度] × item_price_money_rate% × 随机[0.8, 1.2]（反编译 get_EQ_price）。', 'h'),
        ('　消耗品/杂物/强化部件无倍率，用表内自带 item_price_money × 同一随机窗口。', ''),
        ('　自动变卖按 1:1 累加，无折扣。表中上下限是随机区间两端，不是同一件的浮动。', ''),
        ('', ''),
        ('拆解值 = 基础价[稀有度] × item_price_bullet_rate% × 随机[0.8, 1.2] × 1.05。', 'h'),
        ('　1.05 是 main_rate% 常量；拆解盒再乘 make_bullet_rate%（默认 1.0）。单位是弹药材料，不是信用点。', ''),
        ('', ''),
        ('套装：75 套全部有归属（共 230 件），其余 436 件 item_suit_type = -1。', 'h'),
        ('　件数档位：25 套到 2 件、20 套到 3 件、30 套到 4 件。', ''),
        ('　原表 suit_gain_map_LV_N 存的是「穿满 N 件时的累计总加成」，「套装」页给的是逐档新增，', ''),
        ('　「套装效果明细」页同时给出累计值与官方文本。', ''),
        ('　显示换算：百分比 ×100；护盾角度 ×2（转成度）；护盾回复延迟/绷带冷却/耐力回复延迟', ''),
        ('　按 1S→10%、2S→10%、0.5S→10% 折算成百分比。', ''),
        ('', ''),
        ('图标：见 export/icons/（1516 张 PNG + 图标索引.csv），由 decode_item_icons.py 生成。', 'h'),
        ('　**只能作为重绘参考**，不得直接把原作像素并入 mod 资源（PLAN.md §7 决策 #8）。', ''),
    ]
    for i, (t, kind) in enumerate(lines, 1):
        c = ws8.cell(row=i, column=1, value=t)
        if kind == 'title':
            c.font = Font(bold=True, size=14, color='1F3864')
        elif kind == 'h':
            c.font = Font(bold=True, size=11, color='2E6FDB')
        c.alignment = Alignment(vertical='center', wrap_text=True)

    # ---------------- Sheet 9: 计算明细 ----------------
    ws9 = wb.create_sheet('计算明细')
    ws9.append(['序号', '名称', '稀有度', '基础变卖价', '变卖倍率', '变卖区间',
                '基础拆解价', '拆解倍率', '拆解区间（含×1.05）'])
    style_header(ws9, 9)
    for it in items:
        ws9.append([it['uid'], it['name'], LV_CN[it['lv']] if it['lv'] is not None else '',
                    it['base_money'], it['money_rate'],
                    '%s ~ %s' % (it['smin'], it['smax']),
                    it['base_bullet'], it['bullet_rate'],
                    '%s ~ %s' % (it['dmin'], it['dmax'])])
    for i, w in enumerate([7, 34, 8, 13, 11, 17, 13, 11, 20], 1):
        ws9.column_dimensions[get_column_letter(i)].width = w

    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    wb.save(out_path)
    print('written %s' % out_path)
    print('items %d | suits %d | suit-tier mismatches %d' % (len(items), len(suits), mismatch))
    return 0


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--tables', default=os.path.join(HERE, 'decoded', 'item_tables.json'))
    ap.add_argument('--icons', default=os.path.join(REPO, 'export', 'icons', 'icon_map.json'))
    ap.add_argument('--out', default=os.path.join(REPO, 'export', 'G2物品总表.xlsx'))
    args = ap.parse_args()

    with open(args.tables, encoding='utf-8') as fh:
        data = json.load(fh)
    icon_map = {}
    if os.path.exists(args.icons):
        with open(args.icons, encoding='utf-8') as fh:
            icon_map = json.load(fh)
    return build(data, icon_map, args.out)


if __name__ == '__main__':
    sys.exit(main())
