#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate and validate the G2 ammo casting conversion table.

Run from any directory:
    python tools/gameplay/gen_ammo_conversion.py
    python tools/gameplay/gen_ammo_conversion.py --check
"""
from __future__ import annotations

import argparse
import json
from fractions import Fraction
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "docs" / "内容清单-v0.1.md"
WEAPONS = ROOT / "src/main/resources/data/g2xmc/gameplay/weapons.json"
ECONOMY = ROOT / "src/main/resources/data/g2xmc/gameplay/economy.json"
OUT = ROOT / "src/main/resources/data/g2xmc/gameplay/ammo_conversion.json"

AMMO_TYPES = (
    ("DEF", "标准弹"),
    ("light", "曳光弹"),
    ("HP", "空尖弹"),
    ("Dam", "达姆弹"),
    ("Fire", "燃烧弹"),
    ("AP", "穿甲弹"),
    ("NS", "无壳弹"),
    ("Bad", "劣质弹"),
)

# Source-row order in Table_gun_data and section 3 of 内容清单.
GUNS = (
    ("light_pistol", "轻型手枪"),
    ("pistol_heavy", "重型手枪"),
    ("shotgun", "霰弹枪"),
    ("smg", "冲锋枪"),
    ("ar", "突击步枪"),
    ("rf", "狙击枪"),
    ("lmg", "轻机枪"),
    ("camera", "照相机"),
    ("revolve", "非想轮铳"),
)

UNLOAD_REFUND_PERCENT = 95
UPGRADE = {
    "cost_tech": 3500,
    "conversion_bonus_percent": 5,
    "max_level": 4,
}


def require(ok: bool, message: str) -> None:
    if not ok:
        raise ValueError(message)


def read_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def parse_conversion_table(text: str) -> dict[str, dict[str, str]]:
    lines = text.splitlines()
    header = "| 枪 | " + " | ".join(ammo_id for ammo_id, _ in AMMO_TYPES) + " |"
    start = next((i for i, line in enumerate(lines) if line.strip() == header), None)
    require(start is not None, "section 3 9x8 conversion header not found")

    rows: dict[str, dict[str, str]] = {}
    for line in lines[start + 2:]:
        stripped = line.strip()
        if not stripped.startswith("|"):
            break
        cells = [cell.strip() for cell in stripped.strip("|").split("|")]
        require(len(cells) == 1 + len(AMMO_TYPES), f"bad conversion row: {line}")

        label = cells[0]
        require(label not in rows, f"duplicate gun row: {label}")
        rates: dict[str, str] = {}
        for ammo_id, token in zip((a for a, _ in AMMO_TYPES), cells[1:]):
            require(token != "", f"empty rate for {label}/{ammo_id}")
            try:
                value = Fraction(token)
            except (ValueError, ZeroDivisionError) as exc:
                raise ValueError(f"bad rate {token!r} for {label}/{ammo_id}") from exc
            require(value >= 0, f"negative rate for {label}/{ammo_id}")
            rates[ammo_id] = token
        rows[label] = rates

    expected_labels = {label for _, label in GUNS}
    require(set(rows) == expected_labels, "section 3 must contain exactly the nine guns")
    return rows


def validate_evidence_text(text: str) -> None:
    phrases = (
        "数值 = 每 1 份弹药原料产出的子弹数",
        "`cost = need / rate`",
        "退弹返 95%",
        "升级 3500 科研点/级",
        "+5% 转化",
        "LV4 封顶",
        "不能在该站制造",
    )
    for phrase in phrases:
        require(phrase in text, f"missing evidence phrase: {phrase}")


def verify_weapon_rows() -> None:
    doc = read_json(WEAPONS)
    rows = doc.get("weapons")
    require(isinstance(rows, list) and len(rows) == len(GUNS), "weapons.json must have nine rows")

    by_source_row: dict[int, str] = {}
    for row in rows:
        source_row = row.get("source_row")
        gun_id = row.get("id")
        require(type(source_row) is int, f"bad source_row in weapons.json: {row}")
        require(isinstance(gun_id, str) and gun_id, f"bad id in weapons.json: {row}")
        require(source_row not in by_source_row, f"duplicate source_row: {source_row}")
        by_source_row[source_row] = gun_id

    expected = {i: gun_id for i, (gun_id, _) in enumerate(GUNS, start=1)}
    require(by_source_row == expected, "weapons.json ids do not match the nine content rows")


def verify_existing_anchor() -> None:
    economy = read_json(ECONOMY)
    press = economy.get("press") or {}
    require(
        press.get("scrap_cost") == 3 and press.get("rounds") == 6,
        "existing press anchor must remain 3 scrap -> 6 rounds",
    )

    currencies = economy.get("currencies") or []
    scrap = next((item for item in currencies if item.get("id") == "scrap"), None)
    require(scrap is not None, "scrap currency missing from economy.json")
    legacy = set(scrap.get("legacy_items") or [])
    require(
        {"g2xmc:ammo_scrap", "g2xmc:ammo_light"} <= legacy,
        "scrap/ammo_light legacy items must remain present",
    )


def effective_rate(rate_text: str, level: int) -> Fraction | None:
    """MC adaptation: zero stays unavailable; upgrades multiply the rate."""
    require(type(level) is int and 0 <= level <= UPGRADE["max_level"], "invalid upgrade level")
    rate = Fraction(rate_text)
    require(rate >= 0, "negative rate")
    if rate == 0:
        return None
    bonus = Fraction(UPGRADE["conversion_bonus_percent"] * level, 100)
    return rate * (Fraction(1) + bonus)


def material_cost(
    rate_text: str,
    need: int,
    level: int = 0,
    rounding: str = "ceil",
) -> int | None:
    require(type(need) is int and need > 0, "need must be a positive integer")
    rate = effective_rate(rate_text, level)
    if rate is None:
        return None

    exact = Fraction(need, 1) / rate
    if rounding == "ceil":
        return -(-exact.numerator // exact.denominator)
    if rounding == "floor":
        return exact.numerator // exact.denominator
    raise ValueError(f"unsupported cost rounding: {rounding}")


def self_check(table: dict[str, dict[str, str]], cost_rounding: str) -> None:
    for label in ("轻型手枪", "照相机", "非想轮铳"):
        require(
            all(Fraction(value) == 0 for value in table[label].values()),
            f"{label} must remain unavailable in the original table",
        )

    require(material_cost("0", 6, 0, cost_rounding) is None, "zero rate must not craft")
    require(material_cost("0", 100, UPGRADE["max_level"], cost_rounding) is None, "zero rate must stay zero after upgrades")
    require(material_cost("1.00", 75, 0, cost_rounding) == 75, "1.00 rate check failed")
    require(material_cost("0.42", 42, 0, cost_rounding) == 100, "AP rate check failed")

    expected_lmg_bad = 84 if cost_rounding == "ceil" else 83
    require(
        material_cost("0.80", 80, 4, cost_rounding) == expected_lmg_bad,
        "upgrade cost check failed",
    )


def build_data(cost_rounding: str) -> dict:
    doc_text = DOC.read_text(encoding="utf-8-sig")
    validate_evidence_text(doc_text)
    table = parse_conversion_table(doc_text)
    verify_weapon_rows()
    verify_existing_anchor()
    self_check(table, cost_rounding)

    guns = []
    for source_row, (gun_id, label) in enumerate(GUNS, start=1):
        guns.append(
            {
                "id": gun_id,
                "name": label,
                "source_row": source_row,
                "rates": table[label],
            }
        )

    return {
        "schema": 1,
        "source": {
            "conversion_table": "docs/内容清单-v0.1.md section 3",
            "ammo_types": "docs/内容清单-v0.1.md section 2",
            "gun_ids": "src/main/resources/data/g2xmc/gameplay/weapons.json",
            "existing_anchor": "src/main/resources/data/g2xmc/gameplay/economy.json#press",
            "status": "known_table_plus_explicit_mc_adaptation",
            "known_original": [
                "九个枪行乘八个弹种枚举的转化率",
                "cost = need / rate",
                "退弹返 95%",
                "升级 3500 科研点/级，+5% 转化，LV4 封顶",
                "轻型手枪、相机、非想轮铳全为零，不能在该站制造",
            ],
            "missing_original": [
                "材料消耗与退弹返还的整数取整规则",
                "每级 +5% 的精确作用位置和取整方式",
                "退弹 95% 的计算基数与取整方式",
                "八种弹种的原作物品 ID；当前只保留已有 MC 锚点物品",
            ],
        },
        "material": {
            "currency": "scrap",
            "item": "g2xmc:ammo_scrap",
        },
        "mc_damage": dict(zip((a for a,_ in AMMO_TYPES), [1, .85, 1.25, 1.15, .9, 1, 1, .65])),
        "ammo_types": [
            {"id": ammo_id, "name": name}
            for ammo_id, name in AMMO_TYPES
        ],
        "guns": guns,
        "original_rules": {
            "rate_unit": "rounds_per_material",
            "cost": "need / rate",
            "unload_refund_percent": UNLOAD_REFUND_PERCENT,
            "upgrade": UPGRADE,
            "zero_rate": "cannot_craft",
        },
        "mc_adaptation": {
            "not_original": True,
            "editable": True,
            "effective_rate": "rate * (1 + conversion_bonus_percent * level / 100)",
            "cost_rounding": cost_rounding,
            "refund_rounding": "floor",
            "existing_anchor": {
                "source": "economy.json#press",
                "scrap_cost": 3,
                "rounds": 6,
                "ammo": "light",
                "item": "g2xmc:ammo_light",
                "must_preserve": True,
                "note": "Separate existing MC anchor. Do not copy it into guns[].rates or turn a zero original rate into craftable.",
            },
            "note": "The formula, rounding, refund rounding and item mapping are authored MC adaptations, not decoded original values. Zero rates remain zero.",
        },
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="fail if the generated resource is missing or out of date",
    )
    parser.add_argument(
        "--cost-rounding",
        choices=("ceil",),
        default="ceil",
        help="MC-adapted integer material cost rounding; default is ceil",
    )
    args = parser.parse_args()

    try:
        data = build_data(args.cost_rounding)
        payload = (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode("utf-8")

        if args.check:
            require(OUT.exists(), f"missing generated resource: {OUT}")
            require(OUT.read_bytes() == payload, "generated ammo conversion resource is out of date")
            print(f"OK {OUT.relative_to(ROOT).as_posix()}")
            return

        OUT.parent.mkdir(parents=True, exist_ok=True)
        OUT.write_bytes(payload)
        print(f"wrote {OUT.relative_to(ROOT).as_posix()}")
    except (OSError, ValueError) as exc:
        raise SystemExit(f"ammo conversion: {exc}")


if __name__ == "__main__":
    main()
