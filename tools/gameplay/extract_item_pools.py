"""Extract only IDs, short names and numeric pools from local UAssetAPI exports.

Run with the directory of flattened build_data JSON, never the runtime
table_EQ_info. Raw assets and their paths are not packaged.
"""
import argparse
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent / "decoded"
SECTIONS = {"equipment_info": "equipment", "use_info": "use",
            "Misc_info": "misc", "UG_mod": "upgrade_mods"}


def load(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def rows(directory, table, english):
    prefix = "L10N__en__" if english else ""
    path, = directory.glob(f"{prefix}player_character_BP__*__table_{table}.json")
    return load(path)["Exports"][0]["Table"]["Data"]


def field(row, prefix):
    result, = (p for p in row["Value"] if p["Name"].startswith(prefix))
    return result


def item_id(row):
    return field(row, ("item_ID_state_", "item_index_state_"))["Value"]


def export(directory):
    enums = load(HERE / "equipment_enums.json")["enums"]
    catalogue = load(HERE / "item_tables.json")
    def lookup(prop, enum, key="value"):
        type_name, raw = prop["EnumValue"].split("::")
        if type_name != enum:
            raise ValueError(f"unexpected enum {type_name}")
        entry, = (v for v in enums[enum]["entries"] if v["raw"] == raw)
        return entry[key]

    def stat(prop):
        return lookup(prop, "EQ_gain_state_ENUM", "display_name")

    def channel_map(row, name, fixed=False):
        values = {}
        for k, v in field(row, name)["Value"]:
            channel = lookup(k, "EQ_gain_type_ENUM")
            val = v["Value"] if fixed else lookup(v, "EQ_gain_type_random_ENUM")
            if channel in values or not 1 <= channel <= 55 or not math.isfinite(val):
                raise ValueError(f"invalid {name} in {item_id(row)}")
            values[channel] = val
        return values

    names, pools = {}, {}
    for table, section in SECTIONS.items():
        expected = {r["global_id"]: r["name"].strip() for r in catalogue[section]}
        for english in (False, True):
            seen = set()
            for row in rows(directory, table, english):
                idx = item_id(row)
                name = field(row, "item_name_")["Value"].strip()
                if idx in seen or idx not in expected or not name:
                    raise ValueError(f"bad {section} row {idx}")
                seen.add(idx)
                if english:
                    names[idx] = name
                    continue
                if name != expected[idx]:
                    raise ValueError(f"mismatched source for {idx}")
                if section == "equipment":
                    fixed = channel_map(row, "State_must_type_", True)
                    bag = field(row, "bag_gain_necessarily_")["Value"]
                    if type(bag) is not int or bag < 0 or (bag and "49" in fixed):
                        raise ValueError(f"invalid bag capacity for {idx}")
                    if bag:
                        fixed["49"] = bag
                    pools[idx] = {
                        "stat": stat(field(row, "State_random_gain_necessarily_")),
                        "positive_stats": [stat(v) for v in field(row, "State_random_gain_plus_")["Value"]],
                        "negative_stats": [stat(v) for v in field(row, "State_random_gain_minus_")["Value"]],
                        "required": channel_map(row, "State_random_type_necessarily_"),
                        "positive": channel_map(row, "State_random_type_plus_"),
                        "negative": channel_map(row, "State_random_type_minus_"),
                        "fixed": fixed,
                    }
            if seen != expected.keys():
                raise ValueError(f"missing {section} IDs")
    if len(names) != 1516 or len(pools) != 666:
        raise ValueError("incomplete source")
    return {"item_names_en": names, "equipment_pools": pools}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    for name, content in export(args.directory).items():
        path = HERE / f"{name}.json"
        text = "{\n" + ",\n".join(
            f' "{idx}": ' + json.dumps(content[idx], ensure_ascii=False, separators=(",", ":"))
            for idx in sorted(content)) + "\n}\n"
        if args.check:
            if path.read_text(encoding="utf-8") != text:
                raise SystemExit(f"stale {path}")
        else:
            with path.open("w", encoding="utf-8", newline="\n") as out:
                out.write(text)
        print(name, len(content))


if __name__ == "__main__":
    main()
