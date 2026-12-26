#!/usr/bin/env python3
"""Generate the 1516-row item data table and inventory resources.

Inputs (all committed):
  tools/gameplay/decoded/item_tables.json       decoded equipment/use/misc/upgrade_mods
  src/main/resources/data/g2xmc/gameplay/catalogue.json
  src/main/resources/data/g2xmc/gameplay/recycle_table.json
  src/main/resources/data/g2xmc/gameplay/s08_food_table.json

Outputs:
  src/main/resources/data/g2xmc/gameplay/items.json
  src/main/resources/assets/g2xmc/items/<id>.json       1516 item definitions
  src/main/resources/assets/g2xmc/models/item/<id>.json 1516 inherited models
  src/main/resources/assets/g2xmc/lang/en_us.json       merged item names
  src/main/resources/assets/g2xmc/lang/zh_cn.json       merged item names

The item definitions only reference existing registered item models as
placeholders; this script never copies or generates art. Existing language keys
and formatting are preserved while the generated keys are merged in.

Use ``--check`` to verify the committed outputs without writing anything.
"""

import argparse
import json
import math
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
DEFAULT_DECODED = REPO / "tools/gameplay/decoded/item_tables.json"
DEFAULT_CATALOGUE = REPO / "src/main/resources/data/g2xmc/gameplay/catalogue.json"
DEFAULT_RECYCLE = REPO / "src/main/resources/data/g2xmc/gameplay/recycle_table.json"
DEFAULT_S08 = REPO / "src/main/resources/data/g2xmc/gameplay/s08_food_table.json"
DEFAULT_OUT = REPO / "src/main/resources/data/g2xmc/gameplay/items.json"
DEFAULT_ITEMS_DIR = REPO / "src/main/resources/assets/g2xmc/items"
DEFAULT_LANG_DIR = REPO / "src/main/resources/assets/g2xmc/lang"
DEFAULT_MODELS_DIR = REPO / "src/main/resources/assets/g2xmc/models/item"

SECTION_IDS = {
    "equipment": frozenset(range(1, 667)),
    "use": frozenset(range(667, 771)) | {1516},
    "misc": frozenset(range(771, 1440)),
    "upgrade_mods": frozenset(range(1440, 1516)),
}
SECTIONS = tuple(SECTION_IDS)

SECTION_PREFIX = {
    "equipment": "eq",
    "use": "use",
    "misc": "misc",
    "upgrade_mods": "upgrade",
}

# Existing registered mod item models used only as placeholders. They are
# checked for existence before anything is written; no art is copied.
SECTION_PLACEHOLDER_MODEL = {
    "equipment": "field_jacket",
    "use": "junk_valuable",
    "misc": "junk_valuable",
    "upgrade_mods": "suppressor",
}

RARITY_ENUMS = frozenset({
    "NewEnumerator0", "NewEnumerator3", "NewEnumerator4",
    "NewEnumerator5", "NewEnumerator6", "NewEnumerator7",
})
ENUM_PATTERN = re.compile(r"^NewEnumerator\d+$")


def _load_json(path, label):
    path = Path(path)
    try:
        with path.open(encoding="utf-8") as fh:
            return json.load(fh)
    except FileNotFoundError:
        raise ValueError(f"{label} not found: {path}") from None
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"cannot read {label} {path}: {exc}") from exc


def _required(row, field, where):
    if field not in row:
        raise ValueError(f"{where} is missing {field}")
    return row[field]


def _strict_int(value, label, minimum=None):
    if isinstance(value, bool) or not isinstance(value, int):
        raise ValueError(f"{label} must be an integer: {value!r}")
    if minimum is not None and value < minimum:
        raise ValueError(f"{label} must be >= {minimum}: {value!r}")
    return value


def _text(value, label):
    if not isinstance(value, str) or not value.strip():
        raise ValueError(f"{label} must be a non-empty string: {value!r}")
    return value.strip()


def _enum(value, label, allowed=None):
    text = _text(value, label)
    if allowed is not None and text not in allowed:
        raise ValueError(f"{label} is not a recognized enum value: {value!r}")
    if not ENUM_PATTERN.match(text):
        raise ValueError(f"{label} is not a NewEnumerator enum: {value!r}")
    return text


def numeric(value, label="value"):
    """Strictly parse a decoded numeric scalar; reject bool/non-finite/negative."""
    if isinstance(value, bool) or value is None:
        raise ValueError(f"{label} is not numeric: {value!r}")
    if isinstance(value, (int, float)):
        raw = float(value)
    elif isinstance(value, str):
        text = value.strip()
        if text.startswith("+"):
            text = text[1:]
        if not text:
            raise ValueError(f"{label} is not numeric: {value!r}")
        try:
            raw = float(text)
        except ValueError:
            raise ValueError(f"{label} is not numeric: {value!r}") from None
    else:
        raise ValueError(f"{label} is not numeric: {value!r}")
    if not math.isfinite(raw):
        raise ValueError(f"{label} must be finite: {value!r}")
    if raw < 0.0:
        raise ValueError(f"{label} must be >= 0: {value!r}")
    return raw


def _strict_number(value, label):
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise ValueError(f"{label} must be a JSON number: {value!r}")
    return numeric(value, label)


def _parse_suits(decoded):
    suits = decoded.get("suits")
    if suits is None:
        return set()
    if not isinstance(suits, list):
        raise ValueError("decoded suits must be a list")
    ids = set()
    for index, suit in enumerate(suits):
        if not isinstance(suit, dict):
            raise ValueError(f"decoded suit row {index} must be an object")
        sid = _strict_int(_required(suit, "id", f"decoded suit row {index}"),
                          f"decoded suit row {index} id", minimum=1)
        if sid in ids:
            raise ValueError(f"duplicate decoded suit id {sid}")
        ids.add(sid)
    return ids


def build_items(decoded_path=DEFAULT_DECODED, catalogue_path=DEFAULT_CATALOGUE,
                recycle_path=DEFAULT_RECYCLE, s08_path=DEFAULT_S08,
                models_dir=DEFAULT_MODELS_DIR):
    """Validate all sources and return the {"schema": 1, "items": [...]} table."""
    decoded = _load_json(decoded_path, "decoded item tables")
    if not isinstance(decoded, dict):
        raise ValueError("decoded item tables must be a JSON object")
    schema = decoded.get("schema")
    if schema is not None and schema != 1:
        raise ValueError(f"decoded item tables schema must be 1, got {schema!r}")
    suit_ids = _parse_suits(decoded)

    items = []
    seen = {}
    raw_use = {}
    total_rows = 0

    for section in SECTIONS:
        rows = decoded.get(section)
        if not isinstance(rows, list):
            raise ValueError(f"decoded data is missing {section} rows")
        for index, row in enumerate(rows):
            if not isinstance(row, dict):
                raise ValueError(f"{section} row {index} must be an object")
            gid = _strict_int(_required(row, "global_id", f"{section} row {index}"),
                              f"{section} row {index} global_id", minimum=1)
            if gid in seen:
                raise ValueError(
                    f"duplicate global_id {gid} in {section} and {seen[gid]}")
            seen[gid] = section
            total_rows += 1
            where = f"{section} row {gid}"

            name = _text(_required(row, "name", where), f"{where} name")
            rarity = _enum(_required(row, "rarity_enum", where),
                           f"{where} rarity_enum", RARITY_ENUMS)

            if section == "equipment":
                kind = _enum(_required(row, "slot_enum", where),
                             f"{where} slot_enum")
                level_need = _strict_int(_required(row, "level_need", where),
                                         f"{where} level_need", minimum=0)
                raw_suit = _strict_int(_required(row, "suit_id", where),
                                       f"{where} suit_id")
                if raw_suit in (-1, 0):
                    suit_id = 0
                elif raw_suit > 0:
                    if raw_suit not in suit_ids:
                        raise ValueError(
                            f"{where} suit_id {raw_suit} is not in decoded suits")
                    suit_id = raw_suit
                else:
                    raise ValueError(
                        f"{where} suit_id must be -1, 0 or a decoded suit id: {raw_suit!r}")
                money = numeric(_required(row, "money_rate", where),
                                f"{where} money_rate")
                bullet = numeric(_required(row, "bullet_rate", where),
                                 f"{where} bullet_rate")
            elif section == "upgrade_mods":
                kind = _enum(_required(row, "usage_enum", where),
                             f"{where} usage_enum")
                level_need = 0
                suit_id = 0
                money = numeric(_required(row, "price_money", where),
                                f"{where} price_money")
                bullet = numeric(_required(row, "price_bullet", where),
                                 f"{where} price_bullet")
            else:
                kind = _enum(_required(row, "kind_enum", where),
                             f"{where} kind_enum")
                level_need = 0
                suit_id = 0
                money = numeric(_required(row, "price_money", where),
                                f"{where} price_money")
                bullet = numeric(_required(row, "price_bullet", where),
                                 f"{where} price_bullet")
                if section == "use":
                    raw_use[gid] = row

            items.append({
                "id": f"{SECTION_PREFIX[section]}_{gid:04d}",
                "global_id": gid,
                "section": section,
                "name": name,
                "rarity_enum": rarity,
                "kind_enum": kind,
                "level_need": level_need,
                "suit_id": suit_id,
                "money": money,
                "bullet": bullet,
            })

    runtime_count = decoded.get("runtime_row_count")
    if runtime_count is not None:
        runtime_count = _strict_int(runtime_count, "decoded runtime_row_count",
                                    minimum=0)
        if runtime_count != total_rows:
            raise ValueError(
                f"decoded runtime_row_count {runtime_count} != section rows {total_rows}")

    for section, expected in SECTION_IDS.items():
        actual = {gid for gid, group in seen.items() if group == section}
        if expected != actual:
            raise ValueError(f"{section} global_id mismatch; missing {sorted(expected - actual)[:4]}, "
                             f"unexpected {sorted(actual - expected)[:4]}")
    items.sort(key=lambda item: item["global_id"])
    _validate_catalogue(catalogue_path, items)
    _validate_recycle(recycle_path, items, total_rows)
    _validate_s08(s08_path, items, raw_use)
    _validate_placeholder_models(items, models_dir)
    return {"schema": 1, "items": items}


def _validate_catalogue(path, items):
    doc = _load_json(path, "catalogue")
    if not isinstance(doc, dict):
        raise ValueError("catalogue must be a JSON object")
    rows = _required(doc, "items", "catalogue")
    if not isinstance(rows, list):
        raise ValueError("catalogue items must be a list")
    equipment = {item["global_id"]: item for item in items
                 if item["section"] == "equipment"}
    seen = set()
    for index, row in enumerate(rows):
        if not isinstance(row, dict):
            raise ValueError(f"catalogue item {index} must be an object")
        where = f"catalogue item {index}"
        source_row = _strict_int(_required(row, "source_row", where),
                                 f"{where} source_row", minimum=1)
        if source_row in seen:
            raise ValueError(f"duplicate catalogue source_row {source_row}")
        seen.add(source_row)
        item = equipment.get(source_row)
        if item is None:
            raise ValueError(
                f"catalogue source_row {source_row} is not an equipment row")
        cid = _text(_required(row, "id", where), f"{where} id")
        if cid != item["id"]:
            raise ValueError(
                f"catalogue id {cid!r} does not match equipment row "
                f"{source_row} id {item['id']!r}")
    missing = sorted(set(equipment) - seen)
    if missing:
        raise ValueError(f"equipment row {missing[0]} is missing from catalogue")
    if len(rows) != len(equipment):
        raise ValueError(
            f"catalogue has {len(rows)} rows for {len(equipment)} equipment rows")


def _validate_recycle(path, items, total_rows):
    doc = _load_json(path, "recycle table")
    if not isinstance(doc, dict):
        raise ValueError("recycle table must be a JSON object")
    loaded_total = _strict_int(_required(doc, "total_rows", "recycle table"),
                               "recycle total_rows", minimum=0)
    if loaded_total != total_rows:
        raise ValueError(
            f"recycle table total_rows {loaded_total} != source rows {total_rows}")
    loaded_counts = _required(doc, "counts", "recycle table")
    if not isinstance(loaded_counts, dict):
        raise ValueError("recycle table counts must be an object")
    entries = _required(doc, "entries", "recycle table")
    if not isinstance(entries, list):
        raise ValueError("recycle table entries must be a list")

    expected_entries = []
    expected_counts = {}
    for section in SECTIONS:
        field = "bullet_rate" if section == "equipment" else "price_bullet"
        section_items = sorted(
            (item for item in items if item["section"] == section),
            key=lambda item: item["global_id"])
        count = 0
        for item in section_items:
            if item["bullet"] <= 0.0:
                continue
            entry = {
                "key": f"{section}:{item['global_id']}",
                "section": section,
                "global_id": item["global_id"],
                "field": field,
                "raw": item["bullet"],
            }
            if section == "equipment":
                entry["catalogue_id"] = item["id"]
                entry["quality_enum"] = item["rarity_enum"]
            expected_entries.append(entry)
            count += 1
        expected_counts[section] = count

    if set(loaded_counts) != set(SECTIONS):
        raise ValueError("recycle table counts must cover exactly the four sections")
    for section in SECTIONS:
        value = _strict_int(loaded_counts[section], f"recycle counts {section}",
                            minimum=0)
        if value != expected_counts[section]:
            raise ValueError(
                f"recycle counts {section} {value} != expected {expected_counts[section]}")

    if len(entries) != len(expected_entries):
        raise ValueError(
            f"recycle table has {len(entries)} entries, expected {len(expected_entries)}")
    for index, (actual, expected) in enumerate(zip(entries, expected_entries)):
        where = f"recycle entry {index}"
        if not isinstance(actual, dict):
            raise ValueError(f"{where} must be an object")
        if set(actual) != set(expected):
            raise ValueError(f"{where} fields do not match expected {expected['key']}")
        for field in ("key", "section", "field"):
            if not isinstance(actual[field], str) or actual[field] != expected[field]:
                raise ValueError(
                    f"{where} {field} {actual[field]!r} != expected {expected[field]!r}")
        gid = _strict_int(actual["global_id"], f"{where} global_id", minimum=1)
        if gid != expected["global_id"]:
            raise ValueError(f"{where} global_id {gid} != expected {expected['global_id']}")
        raw = _strict_number(actual["raw"], f"{where} raw")
        if raw != expected["raw"]:
            raise ValueError(
                f"{where} raw {raw} != expected {expected['raw']}")
        if "catalogue_id" in expected:
            if (not isinstance(actual["catalogue_id"], str)
                    or actual["catalogue_id"] != expected["catalogue_id"]):
                raise ValueError(
                    f"{where} catalogue_id {actual['catalogue_id']!r} "
                    f"!= expected {expected['catalogue_id']!r}")
            if (not isinstance(actual["quality_enum"], str)
                    or actual["quality_enum"] != expected["quality_enum"]):
                raise ValueError(
                    f"{where} quality_enum {actual['quality_enum']!r} "
                    f"!= expected {expected['quality_enum']!r}")


def _validate_s08(path, items, raw_use):
    doc = _load_json(path, "S08 food table")
    if not isinstance(doc, dict):
        raise ValueError("S08 food table must be a JSON object")
    foods = _required(doc, "foods", "S08 food table")
    if not isinstance(foods, list) or not foods:
        raise ValueError("S08 food table must contain at least one food row")
    use_items = {item["global_id"]: item for item in items
                 if item["section"] == "use"}
    seen = set()
    for index, food in enumerate(foods):
        if not isinstance(food, dict):
            raise ValueError(f"S08 food row {index} must be an object")
        where = f"S08 food row {index}"
        gid = _strict_int(_required(food, "global_id", where),
                          f"{where} global_id", minimum=1)
        where = f"S08 food row {gid}"
        if gid in seen:
            raise ValueError(f"duplicate S08 food global_id {gid}")
        seen.add(gid)
        item = use_items.get(gid)
        if item is None:
            raise ValueError(f"{where} does not reference a decoded use item")
        name = _text(_required(food, "name", where), f"{where} name")
        if name != item["name"]:
            raise ValueError(f"{where} name does not match decoded use item")
        kind = _enum(_required(food, "kind_enum", where), f"{where} kind_enum")
        if kind != item["kind_enum"]:
            raise ValueError(f"{where} kind_enum does not match decoded use item")
        rarity = _enum(_required(food, "rarity_enum", where),
                       f"{where} rarity_enum", RARITY_ENUMS)
        if rarity != item["rarity_enum"]:
            raise ValueError(f"{where} rarity_enum does not match decoded use item")
        money = numeric(_required(food, "price_money", where),
                        f"{where} price_money")
        if money != item["money"]:
            raise ValueError(f"{where} price_money does not match decoded use item")
        bullet = numeric(_required(food, "price_bullet", where),
                         f"{where} price_bullet")
        if bullet != item["bullet"]:
            raise ValueError(f"{where} price_bullet does not match decoded use item")

        raw = raw_use.get(gid)
        if raw is None:
            raise ValueError(f"{where} has no decoded use row")
        for field in ("type_text", "flavour"):
            raw_value = _required(raw, field, f"decoded use row {gid}")
            value = _required(food, field, where)
            if not isinstance(value, str) or value != raw_value:
                raise ValueError(
                    f"{where} {field} does not match decoded use row")
        raw_icon = _strict_int(_required(raw, "icon", f"decoded use row {gid}"),
                               f"decoded use row {gid} icon")
        icon = _strict_int(_required(food, "icon", where), f"{where} icon")
        if icon != raw_icon:
            raise ValueError(f"{where} icon does not match decoded use row")


def _validate_placeholder_models(items, models_dir):
    models_dir = Path(models_dir)
    used = {item["section"] for item in items}
    for section in SECTIONS:
        if section not in used:
            continue
        model = SECTION_PLACEHOLDER_MODEL[section]
        path = models_dir / f"{model}.json"
        if not path.is_file():
            raise ValueError(f"placeholder model is missing: {path}")


# Magic potions have only two display names for 46 different bottles.
# Palette follows the liquid in sheet 10, keyed by global_id, never by name.
POTION_COLORS = (
    0x9BD51E, 0x46DB0F, 0x9CF333, 0x98E425, 0xA8E814, 0x2072F4, 0xBCDE30,
    0xEA69CF, 0x32ADF8, 0xD82619, 0xFFC417, 0xEB4963, 0x8655DA, 0x9BDD34,
    0xEC3241, 0x98EC32, 0xEE8A16, 0x4179EB, 0x91E937, 0x9F3CCB, 0xF253D2,
    0xE33E49, 0x52E876, 0xED902A, 0xBC6B10, 0xE42420, 0x31DE43, 0xF4AB16,
    0x50D6F6, 0xFB2729, 0xB7E44F, 0x68E714, 0xEA9B19, 0x2174E8, 0xEC2552,
    0xFFC31B, 0x10AEBB, 0x45CA23, 0x71ED18, 0x49E30D, 0xC83269, 0xF8B41D,
    0x15D6CF, 0xE5241C, 0x307CE9, 0xDA7710,
)
# Universal, weapon, armour, accessory. Scroll grade also changes the silhouette.
PART_COLORS = {
    "普通强化部件": (0xBFC1C5, 0xF17B69, 0x70ABEF, 0xF5D263),
    "精良强化部件": (0xFFFFFF, 0xFFB096, 0x82F3FF, 0xFFF18F),
    "低阶附魔卷轴": (0xFFFFFF, 0xFF9292, 0x94C7FF, 0xFFE878),
    "高阶附魔卷轴": (0xFFFFFF, 0xFF7777, 0x78E3FF, 0xFFD955),
}


def inventory_tint(item):
    uid = item["global_id"]
    if 1247 <= uid <= 1292 and item["section"] == "misc":
        return POTION_COLORS[uid - 1247]
    if item["section"] == "upgrade_mods":
        family, _, effect = item["name"].partition("：")
        usage = effect.split("（")[-1].removesuffix("）")
        return PART_COLORS[family][("通用", "武器类", "防具类", "饰品类").index(usage)]
    return None


def definition_for(item):
    section = item.get("section")
    if section not in SECTION_PLACEHOLDER_MODEL:
        raise ValueError(f"unknown item section: {section!r}")
    model = {"type": "minecraft:model", "model": f"g2xmc:item/{item['id']}"}
    tint = inventory_tint(item)
    if tint is not None:
        model["tints"] = [{"type": "minecraft:constant", "value": tint}]
    return {"model": model}


def model_for(item):
    texture = None
    if item["section"] == "equipment" and 1 <= item["global_id"] <= 6:
        texture = item["id"]
    elif item["section"] == "upgrade_mods":
        if "附魔卷轴" in item["name"]:
            texture = "scroll_small" if item["name"].startswith("低阶") else "scroll_large"
        else:
            return {"parent": "minecraft:item/netherite_upgrade_smithing_template"}
    elif inventory_tint(item) is not None:
        return {"parent": "minecraft:item/potion"}
    if texture:
        return {"parent": "minecraft:item/generated",
                "textures": {"layer0": "g2xmc:item/catalogue/" + texture}}
    return {"parent": f"g2xmc:item/{SECTION_PLACEHOLDER_MODEL[item['section']]}"}


def language_entries(items, lang):
    if lang not in ("en_us", "zh_cn"):
        raise ValueError(f"unsupported language: {lang!r}")
    translations = _load_json(DEFAULT_DECODED.with_name("item_names_en.json"), "English item names")
    if set(translations) != {str(i) for i in range(1, 1517)}:
        raise ValueError("incomplete English item names")
    entries = {}
    for item in items:
        key = f"item.g2xmc.{item['id']}"
        if lang == "zh_cn":
            value = item["name"]
        else:
            value = _text(translations.get(str(item["global_id"])), "English item name")
        entries[key] = value
    return entries


def merge_language(existing, entries):
    if not isinstance(existing, dict):
        raise ValueError("language file must be a JSON object")
    merged = dict(existing)
    for key, value in entries.items():
        merged[key] = value
    return merged


def _read_lang(path, label, missing_ok=False):
    path = Path(path)
    if not path.is_file():
        if missing_ok:
            return {}
        raise ValueError(f"{label} not found: {path}")
    data = _load_json(path, label)
    if not isinstance(data, dict):
        raise ValueError(f"{label} must be a JSON object")
    for key, value in data.items():
        if not isinstance(key, str) or not isinstance(value, str):
            raise ValueError(f"{label} must map strings to strings")
    return data


def dump_json(data, indent):
    return json.dumps(data, ensure_ascii=False, indent=indent) + "\n"


def _write_text(path, text):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)


def generate(decoded_path=DEFAULT_DECODED, catalogue_path=DEFAULT_CATALOGUE,
             recycle_path=DEFAULT_RECYCLE, s08_path=DEFAULT_S08,
             out_path=DEFAULT_OUT, items_dir=DEFAULT_ITEMS_DIR,
             lang_dir=DEFAULT_LANG_DIR, models_dir=DEFAULT_MODELS_DIR):
    table = build_items(decoded_path, catalogue_path, recycle_path, s08_path,
                        models_dir)
    items = table["items"]
    out_path = Path(out_path)
    items_dir = Path(items_dir)
    lang_dir = Path(lang_dir)
    en_path = lang_dir / "en_us.json"
    zh_path = lang_dir / "zh_cn.json"

    existing_en = _read_lang(en_path, "en_us.json", missing_ok=True)
    existing_zh = _read_lang(zh_path, "zh_cn.json", missing_ok=True)
    merged_en = merge_language(existing_en, language_entries(items, "en_us"))
    merged_zh = merge_language(existing_zh, language_entries(items, "zh_cn"))

    items_text = dump_json(table, 1)
    definitions = {
        item["id"]: dump_json(definition_for(item), 2)
        for item in items
    }
    en_text = dump_json(merged_en, "\t")
    zh_text = dump_json(merged_zh, "\t")

    _write_text(out_path, items_text)
    for item_id, text in definitions.items():
        _write_text(items_dir / f"{item_id}.json", text)
    for item in items:
        _write_text(Path(models_dir) / f"{item['id']}.json", dump_json(model_for(item), 2))
    _write_text(en_path, en_text)
    _write_text(zh_path, zh_text)
    return table


def check(decoded_path=DEFAULT_DECODED, catalogue_path=DEFAULT_CATALOGUE,
          recycle_path=DEFAULT_RECYCLE, s08_path=DEFAULT_S08,
          out_path=DEFAULT_OUT, items_dir=DEFAULT_ITEMS_DIR,
          lang_dir=DEFAULT_LANG_DIR, models_dir=DEFAULT_MODELS_DIR):
    table = build_items(decoded_path, catalogue_path, recycle_path, s08_path,
                        models_dir)
    items = table["items"]
    out_path = Path(out_path)
    if not out_path.is_file():
        raise ValueError(f"items.json not found: {out_path}")
    current = _load_json(out_path, "items.json")
    if current != table:
        raise ValueError(f"items.json is out of date: {out_path}")

    items_dir = Path(items_dir)
    ids = {item["id"] for item in items}
    for directory in (items_dir, Path(models_dir)):
        for path in directory.glob("*.json"):
            if re.fullmatch(r"(eq|use|misc|upgrade)_\d+", path.stem) and path.stem not in ids:
                raise ValueError(f"stale catalogue resource: {path}")
    for item in items:
        path = items_dir / f"{item['id']}.json"
        if not path.is_file():
            raise ValueError(f"item definition not found: {path}")
        actual = _load_json(path, f"item definition {item['id']}")
        model_path = Path(models_dir) / f"{item['id']}.json"
        if _load_json(model_path, "item model") != model_for(item):
            raise ValueError(f"item model is out of date: {model_path}")
        expected = definition_for(item)
        if actual != expected:
            raise ValueError(f"item definition is out of date: {path}")

    lang_dir = Path(lang_dir)
    for lang in ("en_us", "zh_cn"):
        path = lang_dir / f"{lang}.json"
        current = _read_lang(path, f"{lang}.json")
        entries = language_entries(items, lang)
        for key in current:
            if re.fullmatch(r"item[.]g2xmc[.](eq|use|misc|upgrade)_[0-9]+", key) and key not in entries:
                raise ValueError(f"stale catalogue key {key} in {lang}")
        merged = merge_language(current, entries)
        if merged != current:
            wrong = [key for key, value in entries.items()
                     if current.get(key) != value]
            raise ValueError(
                f"{lang}.json is out of date ({len(wrong)} generated keys differ): {path}")
    return table


def main(argv=None):
    parser = argparse.ArgumentParser(
        description=__doc__,
        formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--decoded", default=str(DEFAULT_DECODED))
    parser.add_argument("--catalogue", default=str(DEFAULT_CATALOGUE))
    parser.add_argument("--recycle", default=str(DEFAULT_RECYCLE))
    parser.add_argument("--s08", default=str(DEFAULT_S08))
    parser.add_argument("--out", default=str(DEFAULT_OUT))
    parser.add_argument("--items-dir", default=str(DEFAULT_ITEMS_DIR))
    parser.add_argument("--lang-dir", default=str(DEFAULT_LANG_DIR))
    parser.add_argument("--models-dir", default=str(DEFAULT_MODELS_DIR))
    parser.add_argument("--check", action="store_true",
                        help="verify generated outputs without writing files")
    args = parser.parse_args(argv)

    try:
        if args.check:
            table = check(args.decoded, args.catalogue, args.recycle, args.s08,
                          args.out, args.items_dir, args.lang_dir, args.models_dir)
            print(f"checked {len(table['items'])} items at {args.out}", file=sys.stderr)
        else:
            table = generate(args.decoded, args.catalogue, args.recycle, args.s08,
                             args.out, args.items_dir, args.lang_dir, args.models_dir)
            print(f"wrote {len(table['items'])} items to {args.out}", file=sys.stderr)
    except ValueError as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
