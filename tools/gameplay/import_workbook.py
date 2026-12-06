"""Import the extraction workbook into catalogue.json.

Source: export/G2物品总表.xlsx (produced by the neighbouring extraction work).
It supersedes the generated values for three fields, and adds two the generated
version did not have:

  description   the original item_text_13 is null on every row; the workbook
                carries a decoded flavour text for all 666 pieces
  price         每件物品各自的变卖/拆解区间 (the generated version only had a
                per-quality window)
  icon          the texture path the artwork should land at
  suit          suit membership resolved from the workbook's members column
  suit effects  the 47 named channels with their original increment, which is
                what the generated version was missing entirely

Quality deliberately stays as decoded from the raw pak dump, NOT the workbook
column: the workbook disagrees with the raw data on two rows (see the report in
the commit message), and the raw dump is the primary source.

Usage:
  python tools/gameplay/import_workbook.py [--xlsx PATH] [--report PATH]
"""

import argparse
import json
import re
import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

REPO = Path(__file__).resolve().parents[2]
DEFAULT_XLSX = REPO / "export/G2物品总表.xlsx"
DECODED = REPO / "tools/gameplay/decoded"
OUT = REPO / "src/main/resources/data/g2xmc/gameplay/catalogue.json"

M = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"

SLOT_MAP = {
    "glove": "glove", "cloth": "cloth", "WEP": "weapon", "knife": "knife",
    "jacket": "jacket", "DEF": "def", "shield": "shield", "Armor": "armor",
    "backpack": "backpack", "color": "color", "sock": "sock", "MAGE": "mage",
}


def read_workbook(path):
    """Returns {sheet_name: [[cell, ...], ...]} preserving sheet order."""
    z = zipfile.ZipFile(path)
    names = z.namelist()

    wb = ET.fromstring(z.read("xl/workbook.xml"))
    sheets = [(s.get("name"), s.get("sheetId")) for s in wb.iter(M + "sheet")]
    rels = ET.fromstring(z.read("xl/_rels/workbook.xml.rels"))
    rel_map = {r.get("Id"): r.get("Target") for r in rels}

    shared = []
    if "xl/sharedStrings.xml" in names:
        ss = ET.fromstring(z.read("xl/sharedStrings.xml"))
        for si in ss.iter(M + "si"):
            shared.append("".join(t.text or "" for t in si.iter(M + "t")))

    def col_index(ref):
        m = re.match(r"([A-Z]+)", ref or "")
        if not m:
            return 0
        n = 0
        for ch in m.group(1):
            n = n * 26 + (ord(ch) - 64)
        return n - 1

    def read_sheet(target):
        root = ET.fromstring(z.read(target))
        rows = []
        for row in root.iter(M + "row"):
            values = {}
            for c in row.iter(M + "c"):
                t = c.get("t")
                v = c.find(M + "v")
                isel = c.find(M + "is")
                if t == "s" and v is not None:
                    val = shared[int(v.text)]
                elif t == "inlineStr" and isel is not None:
                    val = "".join(x.text or "" for x in isel.iter(M + "t"))
                elif v is not None:
                    val = v.text
                else:
                    val = None
                if val is not None:
                    values[col_index(c.get("r"))] = val
            if values:
                rows.append([values.get(i, "") for i in range(max(values) + 1)])
        return rows

    out = {}
    for idx, (name, sid) in enumerate(sheets, start=1):
        target = rel_map.get(f"rId{idx}", "").lstrip("/")
        if target in names:
            out[name] = read_sheet(target)
    return out


def sheet_by_prefix(book, prefix):
    for name, rows in book.items():
        if name.startswith(prefix):
            return rows
    raise SystemExit(f"workbook has no sheet starting with {prefix!r}: {list(book)}")


def header_index(rows):
    return {name: i for i, name in enumerate(rows[0])}


def cell(row, header, key):
    i = header.get(key)
    return row[i] if i is not None and i < len(row) else ""


def num(text):
    """The workbook stores numbers as text, sometimes as floats like 226.8."""
    try:
        return float(str(text).strip())
    except (TypeError, ValueError):
        return None


def decode_quality():
    """Quality per item name, straight from the raw pak dump."""
    with open(DECODED / "equipment_decoded.json", encoding="utf-8") as fh:
        doc = json.load(fh)
    out = {}
    for row in doc["rows"]:
        res = row.get("resolved") or {}
        if res.get("is_equipment"):
            out[res["item_name"]] = {
                "quality": (res.get("quality_value") or 0) + 1,
                "quality_raw": res.get("quality_raw"),
                "slot_path": res.get("slot") or "",
            }
    return out


def build(xlsx):
    book = read_workbook(xlsx)
    items_rows = sheet_by_prefix(book, "物品总表")
    suit_rows = sheet_by_prefix(book, "套装效果")
    suit_head_rows = None
    for name, rows in book.items():
        if name == "套装":
            suit_head_rows = rows
            break
    if suit_head_rows is None:
        raise SystemExit("workbook has no 套装 sheet")

    IH = header_index(items_rows)
    decoded = decode_quality()

    # --- suit membership: "77：name\n173：name" on the 套装 sheet ---
    SH = header_index(suit_head_rows)
    member_of = {}
    for row in suit_head_rows[1:]:
        sid = cell(row, SH, "套装ID")
        blob = cell(row, SH, "套装成员（物品ID：名称）")
        for line in str(blob).split("\n"):
            m = re.match(r"\s*(\d+)\s*[：:]", line)
            if m:
                member_of[int(m.group(1))] = f"suit_{int(sid):03d}"

    # --- suit effect detail: one row per (suit, tier) ---
    EH = header_index(suit_rows)
    effects = {}
    for row in suit_rows[1:]:
        sid = f"suit_{int(cell(row, EH, '套装ID')):03d}"
        tier = cell(row, EH, "档位")
        need = num(cell(row, EH, "所需件数"))
        channel = cell(row, EH, "词条")
        increment = num(cell(row, EH, "原表增量值"))
        text = cell(row, EH, "官方显示文本") or cell(row, EH, "显示效果（增量）")
        official_match = cell(row, EH, "与官方一致")
        if need is None or not channel:
            continue
        effects.setdefault(sid, []).append({
            "pieces": int(need),
            "channel": channel,
            "value": increment,
            "text": text,
            "official_match": official_match == "是",
        })
    for sid in effects:
        effects[sid].sort(key=lambda e: e["pieces"])

    # --- items ---
    items = []
    disputes = []
    for row in items_rows[1:]:
        if cell(row, IH, "大类") != "装备":
            continue
        source_row = int(cell(row, IH, "行号") or cell(row, IH, "序号"))
        name = cell(row, IH, "名称")
        dec = decoded.get(name)
        if dec is None:
            print(f"WARN: {name!r} (row {source_row}) is not in the raw dump", file=sys.stderr)
            continue

        slot_tail = dec["slot_path"].rsplit("_", 1)[-1] if dec["slot_path"] else ""
        slot = SLOT_MAP.get(slot_tail) or SLOT_MAP.get(slot_tail.lower())
        if slot is None:
            print(f"WARN: unknown slot {dec['slot_path']!r} for {name!r}", file=sys.stderr)
            continue

        # Their rarity label vs the raw dump. The dump wins; record the dispute.
        their_rarity = cell(row, IH, "稀有度")
        expected = {"劣质": 1, "普通": 2, "优良": 3, "精良": 4, "史诗": 5, "遗物": 6}.get(their_rarity)
        if expected is not None and expected != dec["quality"]:
            disputes.append({
                "row": source_row,
                "name": name,
                "workbook_rarity": their_rarity,
                "raw_quality": dec["quality"],
                "raw_enum": dec["quality_raw"],
            })

        sell_lo = num(cell(row, IH, "变卖值下限"))
        sell_hi = num(cell(row, IH, "变卖值上限"))
        dis_lo = num(cell(row, IH, "拆解值下限"))
        dis_hi = num(cell(row, IH, "拆解值上限"))
        if None in (sell_lo, sell_hi, dis_lo, dis_hi):
            print(f"WARN: {name!r} has a missing price bound", file=sys.stderr)
            continue

        icon = cell(row, IH, "图标PNG")
        items.append({
            "id": f"eq_{source_row:04d}",
            "source_row": source_row,
            "name": name,
            "description": cell(row, IH, "专属描述（风味文本）"),
            "slot": slot,
            "quality": dec["quality"],
            "suit": member_of.get(source_row),
            "stats": {},
            "price": {
                "sell": round((sell_lo + sell_hi) / 2.0, 1),
                "dismantle": round((dis_lo + dis_hi) / 2.0, 1),
                "sell_range": {"low": sell_lo, "high": sell_hi},
                "dismantle_range": {"low": dis_lo, "high": dis_hi},
            },
            "icon": icon or None,
            "provenance": "decoded",
        })

    suits = []
    for row in suit_head_rows[1:]:
        sid = f"suit_{int(cell(row, SH, '套装ID')):03d}"
        tiers = effects.get(sid, [])
        suits.append({
            "id": sid,
            "name": cell(row, SH, "套装名称"),
            "flavour": cell(row, SH, "套装描述"),
            "tiers": [
                {
                    "pieces": t["pieces"],
                    "channel": t["channel"],
                    "value": t["value"],
                    "text": t["text"],
                }
                for t in tiers
            ],
        })

    return {
        "schema": 1,
        "source": {
            "decoded": ("item name/slot/quality from table_EQ_info (raw pak dump); "
                        "description, per-item price ranges, icon path and suit "
                        "membership from export/G2物品总表.xlsx"),
            "generated": ("price.sell / price.dismantle are the midpoint of the "
                          "workbook's own range for that item"),
            "disputed": ("quality comes from the raw dump, not the workbook's "
                         "rarity column; see disputes[] for the rows where the "
                         "two disagree"),
            "note": "Regenerate with tools/gameplay/import_workbook.py.",
        },
        "disputes": disputes,
        "items": items,
        "suits": suits,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--xlsx", default=str(DEFAULT_XLSX))
    parser.add_argument("--out", default=str(OUT))
    args = parser.parse_args()

    data = build(args.xlsx)
    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=1)

    print(f"items: {len(data['items'])}  suits: {len(data['suits'])}", file=sys.stderr)
    print(f"disputed quality rows: {len(data['disputes'])}", file=sys.stderr)
    with_suit = sum(1 for i in data["items"] if i["suit"])
    print(f"items in a suit: {with_suit}", file=sys.stderr)
    with_desc = sum(1 for i in data["items"] if i["description"].strip())
    print(f"items with a description: {with_desc}", file=sys.stderr)
    tiers = sum(len(s["tiers"]) for s in data["suits"])
    print(f"suit tiers: {tiers}", file=sys.stderr)


if __name__ == "__main__":
    main()
