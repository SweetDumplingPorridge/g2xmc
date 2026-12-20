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
  python tools/gameplay/import_workbook.py [--xlsx PATH] [--decoded PATH] [--out PATH]
"""

import argparse
import json
import posixpath
import re
import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

REPO = Path(__file__).resolve().parents[2]
DEFAULT_XLSX = REPO / "export/G2物品总表.xlsx"
DECODED = REPO / "tools/gameplay/decoded"
# The committed 666-row slice of the pak dump. The full dump is 12.6 MB and
# gitignored, so this is what keeps the import reproducible from a clean clone.
DEFAULT_DECODED = DECODED / "equipment_quality.json"
OUT = REPO / "src/main/resources/data/g2xmc/gameplay/catalogue.json"

M = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"
R = "{http://schemas.openxmlformats.org/officeDocument/2006/relationships}"

SLOT_MAP = {
    "glove": "glove", "cloth": "cloth", "WEP": "weapon", "knife": "knife",
    "jacket": "jacket", "DEF": "def", "shield": "shield", "Armor": "armor",
    "backpack": "backpack", "color": "color", "sock": "sock", "MAGE": "mage",
}

# --- budgets for an untrusted workbook (issue #25) ---------------------------
#
# The importer is run by a human against a file from elsewhere, so it has to
# survive a zip bomb or a pathological sheet rather than trying to parse it. The
# numbers are far above the real workbook and far below anything that would
# matter for memory: 9 sheets / 1516 rows today, so 512 sheets, 4 MiB per member
# and 32 MiB expanded in total leave two orders of magnitude of headroom.
MAX_MEMBERS = 4096              # entries in the zip
MAX_MEMBER_BYTES = 4 * 1024 * 1024
MAX_TOTAL_BYTES = 32 * 1024 * 1024
MAX_SHEETS = 512
MAX_ROWS_PER_SHEET = 200_000
MAX_CELLS_PER_SHEET = 2_000_000
# Largest column this importer will materialise a row for. The real workbook's
# widest sheet uses ~40 columns; 16 384 is Excel's own limit, so anything above
# it is malformed, and anything up to it still cannot make one cell allocate a
# huge list (see MAX_ROW_WIDTH below).
MAX_COLUMNS = 16_384
# Ceiling on the number of entries one output row may contain. This is the
# check that actually bounds the list built for a row: without it a cell at the
# far right of a sheet makes `range(max(col)+1)` allocate that many entries.
MAX_ROW_WIDTH = 4_096
# Ceiling on cells across the whole workbook, not per sheet: many sheets that are
# each under their own budget can still add up.
MAX_TOTAL_CELLS = 4_000_000


class WorkbookBudgetError(SystemExit):
    """A workbook exceeded a budget; the message says which one."""


def _budget(what, actual, limit):
    if actual > limit:
        raise WorkbookBudgetError(
            f"workbook exceeds the {what} budget: {actual} > {limit} "
            f"(see MAX_* in {__file__})")


class WorkbookRelationshipError(SystemExit):
    """A sheet relationship is missing, external or escapes the package."""


_SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")


def _resolve_workbook_part(base_part, target, sheet_name, rel_id):
    """Resolve an internal relationship target to a zip member name.

    Relative targets resolve from the source part's directory, absolute ones
    from the package root. External targets, backslashes and ``..`` segments
    that could escape the package are refused.
    """
    where = f"sheet {sheet_name!r} relationship {rel_id!r}"
    if not target or not target.strip():
        raise WorkbookRelationshipError(f"{where} has no target")
    if "\\" in target:
        raise WorkbookRelationshipError(
            f"{where} target {target!r} uses a backslash")
    if _SCHEME.match(target) or target.startswith("//"):
        raise WorkbookRelationshipError(
            f"{where} target {target!r} is external")
    # Keep the path relative while normalising so an excess ".." remains
    # visible instead of being silently clamped to the package root.
    base = "" if target.startswith("/") else posixpath.dirname(base_part)
    part = posixpath.normpath(posixpath.join(base, target.lstrip("/")))
    if part in ("", ".", "..") or part.startswith("../") or part.startswith("/"):
        raise WorkbookRelationshipError(
            f"{where} target {target!r} escapes the package root")
    return part


def read_workbook(path):
    """Returns {sheet_name: [[cell, ...], ...]} preserving sheet order.

    Every read goes through the budgets above: the zip member count, each part's
    uncompressed size and the running total are checked before anything is
    parsed, and the row/cell counts are checked per sheet. A file that trips one
    exits with a message naming it, rather than being parsed until the machine
    gives up (issue #25).
    """
    with zipfile.ZipFile(path) as z:
        names = z.namelist()
        _budget("zip member count", len(names), MAX_MEMBERS)

        infos = z.infolist()
        expanded_total = sum(info.file_size for info in infos)
        _budget("expanded size", expanded_total, MAX_TOTAL_BYTES)
        for info in infos:
            _budget(f"member size ({info.filename})", info.file_size, MAX_MEMBER_BYTES)

        def read_part(part):
            # The size was already checked; this second guard covers the case
            # where the central directory lies about file_size.
            if part not in names:
                raise WorkbookRelationshipError(f"workbook is missing required part {part!r}")
            data = z.read(part)
            _budget(f"member size ({part})", len(data), MAX_MEMBER_BYTES)
            return data

        workbook_part = "xl/workbook.xml"
        wb = ET.fromstring(read_part(workbook_part))
        sheets = [(s.get("name"), s.get(R + "id")) for s in wb.iter(M + "sheet")]
        _budget("sheet count", len(sheets), MAX_SHEETS)
        rels = ET.fromstring(read_part("xl/_rels/workbook.xml.rels"))
        rel_map = {}
        for rel in rels:
            rel_id = rel.get("Id")
            if not rel_id:
                raise WorkbookRelationshipError(
                    "workbook.xml.rels has a relationship without an Id")
            if rel_id in rel_map:
                raise WorkbookRelationshipError(
                    f"workbook.xml.rels defines relationship id {rel_id!r} "
                    f"more than once")
            rel_map[rel_id] = rel

        shared = []
        if "xl/sharedStrings.xml" in names:
            ss = ET.fromstring(read_part("xl/sharedStrings.xml"))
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

        # Parsed once per part: two sheet entries may point at the same target,
        # and re-parsing it would double the work and the stored rows.
        parsed_parts = {}
        total_cells = 0

        def read_sheet(target):
            nonlocal total_cells
            if target in parsed_parts:
                return parsed_parts[target]
            root = ET.fromstring(read_part(target))
            rows = []
            traversed = 0
            cells = 0
            for row in root.iter(M + "row"):
                # Count traversed rows, not output rows: a sheet of empty rows
                # is still work, and `len(rows)` would never see it.
                traversed += 1
                if traversed > MAX_ROWS_PER_SHEET:
                    raise WorkbookBudgetError(
                        f"sheet {target!r} exceeds the row budget: "
                        f"{MAX_ROWS_PER_SHEET} rows traversed (see MAX_ROWS_PER_SHEET)")
                values = {}
                for c in row.iter(M + "c"):
                    cells += 1
                    total_cells += 1
                    if cells > MAX_CELLS_PER_SHEET:
                        raise WorkbookBudgetError(
                            f"sheet {target!r} exceeds the cell budget: "
                            f"{MAX_CELLS_PER_SHEET} (see MAX_CELLS_PER_SHEET)")
                    if total_cells > MAX_TOTAL_CELLS:
                        raise WorkbookBudgetError(
                            f"workbook exceeds the total cell budget: "
                            f"{MAX_TOTAL_CELLS} (see MAX_TOTAL_CELLS)")
                    t = c.get("t")
                    v = c.find(M + "v")
                    isel = c.find(M + "is")
                    if t == "s" and v is not None:
                        # A shared-string index out of range is a malformed file,
                        # not something to raise IndexError on mid-parse.
                        try:
                            val = shared[int(v.text)]
                        except (IndexError, TypeError, ValueError):
                            raise WorkbookBudgetError(
                                f"sheet {target!r} references shared string {v.text!r}, "
                                f"which the file does not contain")
                    elif t == "inlineStr" and isel is not None:
                        val = "".join(x.text or "" for x in isel.iter(M + "t"))
                    elif v is not None:
                        val = v.text
                    else:
                        val = None
                    if val is not None:
                        column = col_index(c.get("r"))
                        # Check the column before it is ever used as a length.
                        if column < 0 or column >= MAX_COLUMNS:
                            raise WorkbookBudgetError(
                                f"sheet {target!r} has a cell in column index {column}, "
                                f"outside 0..{MAX_COLUMNS - 1} (see MAX_COLUMNS)")
                        values[column] = val
                if values:
                    width = max(values) + 1
                    # This is the allocation the review asked about: the list is
                    # built from the widest column, so the ceiling must be on the
                    # width, not on the number of cells that produced it.
                    if width > MAX_ROW_WIDTH:
                        raise WorkbookBudgetError(
                            f"sheet {target!r} has a row {width} columns wide, "
                            f"above {MAX_ROW_WIDTH} (see MAX_ROW_WIDTH)")
                    rows.append([values.get(i, "") for i in range(width)])
            parsed_parts[target] = rows
            return rows

        out = {}
        for name, rel_id in sheets:
            if not name or name in out:
                raise WorkbookRelationshipError(f"missing or duplicate sheet name {name!r}")
            if not rel_id:
                raise WorkbookRelationshipError(
                    f"sheet {name!r} has no relationship id (r:id)")
            rel = rel_map.get(rel_id)
            if rel is None:
                raise WorkbookRelationshipError(
                    f"sheet {name!r} references missing relationship {rel_id!r}")
            if rel.get("TargetMode", "Internal") != "Internal":
                raise WorkbookRelationshipError(
                    f"sheet {name!r} relationship {rel_id!r} is external")
            rel_type = rel.get("Type")
            if rel_type != R[1:-1] + "/worksheet":
                raise WorkbookRelationshipError(
                    f"sheet {name!r} relationship {rel_id!r} is not a "
                    f"worksheet relationship ({rel_type!r})")
            part = _resolve_workbook_part(
                workbook_part, rel.get("Target"), name, rel_id)
            if part not in names:
                raise WorkbookRelationshipError(
                    f"sheet {name!r} relationship {rel_id!r} points at "
                    f"{part!r}, which is not in the workbook")
            out[name] = read_sheet(part)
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


def decode_quality(decoded_path):
    """Quality per item id, from the raw pak dump or the committed deriving table.

    The full dump is 12.6 MB and gitignored, so a clean checkout cannot read it.
    ``equipment_quality.json`` is the 666-row slice the catalogue actually needs
    and IS committed, which is what makes this import reproducible from a fresh
    clone. Pass ``--decoded`` to read a full dump instead; both share the shape
    this function consumes.
    """
    with open(decoded_path, encoding="utf-8") as fh:
        doc = json.load(fh)

    out = {}
    for row in doc["rows"]:
        # The derived table is already flat; a full dump nests under "resolved".
        res = row.get("resolved") or row
        if not res.get("is_equipment", True):
            continue
        item_id = int(row.get("id", res.get("id", 0)))
        if item_id <= 0:
            continue
        if item_id in out:
            raise SystemExit(f"{decoded_path} lists item id {item_id} twice")
        out[item_id] = {
            "name": res.get("item_name") or res.get("name"),
            "quality": (res.get("quality_value") or 0) + 1,
            "quality_raw": res.get("quality_raw"),
            "slot_path": res.get("slot") or res.get("slot_path") or "",
        }
    return out


def build(xlsx, decoded_path):
    """Returns ``(catalogue, problems)``.

    ``problems`` lists every row that could not be imported. The caller fails on a
    non-empty list: a skipped row used to be a stderr warning nobody read, and a
    catalogue silently missing items is worse than no catalogue.
    """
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
    decoded = decode_quality(decoded_path)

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
    problems = []
    seen_ids = set()
    for row in items_rows[1:]:
        if cell(row, IH, "大类") != "装备":
            continue
        source_row = int(cell(row, IH, "行号") or cell(row, IH, "序号"))
        name = cell(row, IH, "名称")

        # Match on the item id, not the name: two items can share a display name,
        # and a rename on either side must not silently drop a row.
        if source_row in seen_ids:
            problems.append(f"item id {source_row} appears twice in the workbook")
            continue
        seen_ids.add(source_row)

        dec = decoded.get(source_row)
        if dec is None:
            problems.append(f"row {source_row} ({name!r}) is missing from {decoded_path}")
            continue
        if dec["name"] and dec["name"] != name:
            problems.append(f"row {source_row}: workbook says {name!r}, decoded says {dec['name']!r}")
            continue

        slot_tail = dec["slot_path"].rsplit("_", 1)[-1] if dec["slot_path"] else ""
        slot = SLOT_MAP.get(slot_tail) or SLOT_MAP.get(slot_tail.lower())
        if slot is None:
            problems.append(f"row {source_row} ({name!r}) has unknown slot {dec['slot_path']!r}")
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
            problems.append(f"row {source_row} ({name!r}) has a missing price bound")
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
            "decoded": ("item name/slot/quality from table_EQ_info; the 666-row "
                        "slice lives in tools/gameplay/decoded/equipment_quality.json "
                        "(committed, so a clean checkout can regenerate)"),
            "workbook": ("description, per-item price ranges, icon path and suit "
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
    }, problems


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--xlsx", default=str(DEFAULT_XLSX),
                        help="workbook exported by export_item_catalogue.py")
    parser.add_argument("--decoded", default=str(DEFAULT_DECODED),
                        help="quality source: the committed 666-row slice, or a full "
                             "equipment_decoded.json dump")
    parser.add_argument("--out", default=str(OUT))
    args = parser.parse_args()

    if not Path(args.xlsx).is_file():
        raise SystemExit(f"workbook not found: {args.xlsx}\n"
                         f"Regenerate it with tools/gameplay/export_item_catalogue.py")
    if not Path(args.decoded).is_file():
        raise SystemExit(f"quality source not found: {args.decoded}\n"
                         f"The committed slice is tools/gameplay/decoded/equipment_quality.json; "
                         f"pass --decoded <path> to read a full pak dump instead")

    data, problems = build(args.xlsx, args.decoded)

    print(f"items: {len(data['items'])}  suits: {len(data['suits'])}", file=sys.stderr)
    print(f"disputed quality rows: {len(data['disputes'])}", file=sys.stderr)
    with_suit = sum(1 for i in data["items"] if i["suit"])
    print(f"items in a suit: {with_suit}", file=sys.stderr)
    with_desc = sum(1 for i in data["items"] if i["description"].strip())
    print(f"items with a description: {with_desc}", file=sys.stderr)
    tiers = sum(len(s["tiers"]) for s in data["suits"])
    print(f"suit tiers: {tiers}", file=sys.stderr)

    if problems:
        for line in problems:
            print(f"ERROR: {line}", file=sys.stderr)
        raise SystemExit(f"{len(problems)} item(s) could not be imported")

    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as fh:
        json.dump(data, fh, ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
