"""Regression tests for decoded gear sources and their --check outputs."""
import contextlib
import copy
import importlib.util
import io
import json
import math
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock


REPO = Path(__file__).resolve().parents[3]
TOOLS = REPO / "tools/gameplay"


def load_module(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


set_rules = load_module("gen_set_rules", TOOLS / "gen_set_rules.py")
item_pools = load_module("extract_item_pools", TOOLS / "extract_item_pools.py")


def read_json(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def write_json(path, data):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
    return path


def row_property(row, prefix):
    matches = [(name, value) for name, value in row.items() if name.startswith(prefix)]
    if len(matches) != 1:
        raise AssertionError(f"expected one {prefix} property, got {len(matches)}")
    return matches[0][1]


def canonical_map(data):
    return "{\n" + ",\n".join(
        f' "{key}": ' + json.dumps(
            data[key], ensure_ascii=False, separators=(",", ":"))
        for key in sorted(data, key=int)
    ) + "\n}\n"


def mock_raw_row(item_id, name, equipment):
    props = [
        {"Name": "item_index_state_0", "Value": item_id},
        {"Name": "item_name_0", "Value": name},
    ]
    if equipment:
        props.extend([
            {
                "Name": "State_random_gain_necessarily_0",
                "EnumValue": "EQ_gain_state_ENUM::State0",
            },
            {
                "Name": "State_random_gain_plus_0",
                "Value": [{"EnumValue": "EQ_gain_state_ENUM::State1"}],
            },
            {"Name": "State_random_gain_minus_0", "Value": []},
            {
                "Name": "State_random_type_necessarily_0",
                "Value": [[
                    {"EnumValue": "EQ_gain_type_ENUM::Gain1"},
                    {"EnumValue": "EQ_gain_type_random_ENUM::Random1"},
                ]],
            },
            {
                "Name": "State_random_type_plus_0",
                "Value": [[
                    {"EnumValue": "EQ_gain_type_ENUM::Gain1"},
                    {"EnumValue": "EQ_gain_type_random_ENUM::Random1"},
                ]],
            },
            {"Name": "bag_gain_necessarily_0", "Value": 0},
            {"Name": "State_random_type_minus_0", "Value": []},
            {
                "Name": "State_must_type_0",
                "Value": [[
                    {"EnumValue": "EQ_gain_type_ENUM::Gain1"},
                    {"Value": 1500.0},
                ]],
            },
        ])
    return {"Value": props}


def raw_property(row, prefix):
    return next(prop for prop in row["Value"] if prop["Name"].startswith(prefix))


def write_mock_sources(root, mutate=None):
    decoded = root / "decoded"
    raw = root / "raw"
    catalog = {
        "equipment": [
            {"global_id": idx, "name": f"装备{idx}"}
            for idx in range(1, 667)
        ],
        "use": [
            {"global_id": idx, "name": f"道具{idx}"}
            for idx in range(667, 1517)
        ],
        "misc": [],
        "upgrade_mods": [],
    }
    enums = {
        "EQ_gain_state_ENUM": {"entries": [
            {"value": 1, "raw": "State0", "display_name": "STR"},
            {"value": 2, "raw": "State1", "display_name": "VIT"},
        ]},
        "EQ_gain_type_ENUM": {"entries": [
            {"value": 1, "raw": "Gain1", "display_name": "damage"},
        ]},
        "EQ_gain_type_random_ENUM": {"entries": [
            {"value": 1, "raw": "Random1", "display_name": "small"},
        ]},
    }
    write_json(decoded / "item_tables.json", catalog)
    write_json(decoded / "equipment_enums.json", {"enums": enums})

    for table, section in item_pools.SECTIONS.items():
        for english in (False, True):
            rows = []
            for entry in catalog[section]:
                prefix = "EN " if english else ""
                rows.append(mock_raw_row(
                    entry["global_id"], prefix + entry["name"],
                    section == "equipment"))
            if mutate is not None:
                mutate(table, section, english, rows)
            prefix = "L10N__en__" if english else ""
            path = raw / (
                f"{prefix}player_character_BP__mock__table_{table}.json")
            write_json(path, {"Exports": [{"Table": {"Data": rows}}]})
    return decoded, raw


class SetRulesSourceTest(unittest.TestCase):
    def test_committed_rules_match_sources_and_check_is_read_only(self):
        built = set_rules.build()
        out = Path(set_rules.DEFAULT_OUT)
        self.assertEqual(built, read_json(out))
        self.assertEqual(set_rules.render(built), out.read_text(encoding="utf-8"))
        with contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(0, set_rules.main(["--check"]))

        for rule in built["sets"]:
            self.assertEqual(len(rule["items"]), rule["tiers"][-1]["pieces"])
            lower = {}
            for tier in rule["tiers"]:
                gains = {gain["id"]: gain["value"] for gain in tier["gains"]}
                for gain_id, value in lower.items():
                    self.assertEqual(gains.get(gain_id), value)
                lower = gains

    def test_check_rejects_stale_output_without_writing(self):
        with tempfile.TemporaryDirectory() as temp:
            out = Path(temp) / "set_rules.json"
            stale = '{"schema": 0}\n'
            out.write_text(stale, encoding="utf-8")
            stderr = io.StringIO()
            with contextlib.redirect_stderr(stderr):
                code = set_rules.main(["--out", str(out), "--check"])
            self.assertEqual(1, code)
            self.assertIn("out of date", stderr.getvalue())
            self.assertEqual(stale, out.read_text(encoding="utf-8"))

    def test_sources_reject_bad_raw_duplicate_id_and_non_cumulative_tier(self):
        base = read_json(set_rules.DEFAULT_SETS)

        bad_raw = copy.deepcopy(base)
        row_property(
            bad_raw["table_EQ_suit_info"]["rows"][0],
            "suit_gain_map_LV_1_",
        )["entries"][0][0]["raw"] = "UnmappedGainRaw"

        duplicate = copy.deepcopy(base)
        rows = duplicate["table_EQ_suit_info"]["rows"]
        rows[1]["id"] = rows[0]["id"]
        row_property(rows[1], "suit_index_")["v"] = row_property(
            rows[0], "suit_index_")["v"]

        not_cumulative = copy.deepcopy(base)
        gain_map = row_property(
            not_cumulative["table_EQ_suit_info"]["rows"][0],
            "suit_gain_map_LV_1_",
        )
        entry = gain_map["entries"][0]
        entry[1]["v"] = float(entry[1]["v"]) + 1.0

        cases = [
            ("bad_raw", bad_raw, "unmapped gain type"),
            ("duplicate_id", duplicate, "duplicate suit id"),
            ("non_cumulative", not_cumulative, "not a cumulative snapshot"),
        ]
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            for label, document, pattern in cases:
                path = write_json(root / f"{label}.json", document)
                with self.subTest(label=label):
                    with self.assertRaisesRegex(ValueError, pattern):
                        set_rules.build(
                            path,
                            set_rules.DEFAULT_AFFIXES,
                            set_rules.DEFAULT_ITEMS,
                        )


class ItemPoolExtractorTest(unittest.TestCase):
    def test_mock_cli_writes_checks_and_rejects_stale_without_overwrite(self):
        with tempfile.TemporaryDirectory() as temp:
            decoded, raw = write_mock_sources(Path(temp))
            argv = ["extract_item_pools.py", str(raw)]
            with mock.patch.object(item_pools, "HERE", decoded):
                with mock.patch.object(sys, "argv", argv):
                    with contextlib.redirect_stdout(io.StringIO()):
                        item_pools.main()

                names_path = decoded / "item_names_en.json"
                pools_path = decoded / "equipment_pools.json"
                names_text = names_path.read_text(encoding="utf-8")
                pools_text = pools_path.read_text(encoding="utf-8")
                self.assertEqual(1516, len(read_json(names_path)))
                self.assertEqual(666, len(read_json(pools_path)))

                with mock.patch.object(sys, "argv", argv + ["--check"]):
                    with contextlib.redirect_stdout(io.StringIO()):
                        item_pools.main()
                self.assertEqual(names_text, names_path.read_text(encoding="utf-8"))
                self.assertEqual(pools_text, pools_path.read_text(encoding="utf-8"))

                stale = '{"1": {}}\n'
                pools_path.write_text(stale, encoding="utf-8")
                with mock.patch.object(sys, "argv", argv + ["--check"]):
                    with contextlib.redirect_stdout(io.StringIO()):
                        with self.assertRaisesRegex(SystemExit, "stale"):
                            item_pools.main()
                self.assertEqual(stale, pools_path.read_text(encoding="utf-8"))
                self.assertEqual(names_text, names_path.read_text(encoding="utf-8"))

    def test_mock_export_rejects_bad_raw_enum_and_duplicate_id(self):
        def bad_state_raw(table, section, english, rows):
            if section == "equipment" and not english:
                prop = raw_property(rows[0], "State_random_gain_necessarily_")
                prop["EnumValue"] = "EQ_gain_state_ENUM::Missing"

        def bad_gain_raw(table, section, english, rows):
            if section == "equipment" and not english:
                prop = raw_property(rows[0], "State_random_type_necessarily_")
                prop["Value"][0][0]["EnumValue"] = "EQ_gain_type_ENUM::Missing"

        def duplicate_id(table, section, english, rows):
            if section == "equipment" and not english:
                raw_property(rows[1], "item_index_state_")["Value"] = (
                    raw_property(rows[0], "item_index_state_")["Value"])

        cases = [
            ("bad_state_raw", bad_state_raw),
            ("bad_gain_raw", bad_gain_raw),
            ("duplicate_id", duplicate_id),
        ]
        with tempfile.TemporaryDirectory() as temp:
            for label, mutate in cases:
                decoded, raw = write_mock_sources(Path(temp) / label, mutate)
                with self.subTest(label=label):
                    with mock.patch.object(item_pools, "HERE", decoded):
                        with self.assertRaises(ValueError):
                            item_pools.export(raw)

    def test_mock_export_rejects_missing_bilingual_row(self):
        for missing_english in (False, True):
            def remove_row(table, section, english, rows, target=missing_english):
                if section == "equipment" and english == target:
                    rows.pop()

            with self.subTest(missing_english=missing_english):
                with tempfile.TemporaryDirectory() as temp:
                    decoded, raw = write_mock_sources(Path(temp), remove_row)
                    with mock.patch.object(item_pools, "HERE", decoded):
                        with self.assertRaisesRegex(
                                ValueError, "missing equipment IDs"):
                            item_pools.export(raw)


class GearDecodedArtifactsTest(unittest.TestCase):
    def test_committed_outputs_are_canonical_and_pools_match_equipment(self):
        decoded = TOOLS / "decoded"
        names_path = decoded / "item_names_en.json"
        pools_path = decoded / "equipment_pools.json"
        names = read_json(names_path)
        pool_map = read_json(pools_path)
        catalog = read_json(decoded / "item_tables.json")
        enums = read_json(decoded / "equipment_enums.json")["enums"]

        self.assertEqual(canonical_map(names), names_path.read_text(encoding="utf-8"))
        self.assertEqual(canonical_map(pool_map), pools_path.read_text(encoding="utf-8"))

        catalogue_ids = {
            row["global_id"]
            for section in item_pools.SECTIONS.values()
            for row in catalog[section]
        }
        self.assertEqual(1516, len(names))
        self.assertEqual({str(idx) for idx in catalogue_ids}, set(names))
        for idx in catalogue_ids:
            self.assertTrue(names[str(idx)].strip())

        equipment_ids = {row["global_id"] for row in catalog["equipment"]}
        self.assertEqual(666, len(equipment_ids))
        for channel, count in (("15", 6), ("19", 52), ("49", 46)):
            self.assertEqual(count, sum(channel in pool["fixed"] for pool in pool_map.values()))
        self.assertEqual(30, pool_map["422"]["fixed"]["49"])
        self.assertEqual(equipment_ids, {int(key) for key in pool_map})

        state_names = {
            entry["display_name"]
            for entry in enums["EQ_gain_state_ENUM"]["entries"]
            if entry.get("display_name")
        }
        channels = {
            str(entry["value"])
            for entry in enums["EQ_gain_type_ENUM"]["entries"]
            if 1 <= entry["value"] <= 55
        }
        random_codes = {
            entry["value"]
            for entry in enums["EQ_gain_type_random_ENUM"]["entries"]
            if (entry.get("display_name") is not None
                and entry.get("raw") != "EQ_gain_type_random_MAX")
        }

        for item_id, pool in pool_map.items():
            with self.subTest(item=item_id):
                self.assertEqual(
                    {"stat", "positive_stats", "negative_stats",
                     "required", "positive", "negative", "fixed"},
                    set(pool),
                )
                self.assertIn(pool["stat"], state_names)
                for field in ("positive_stats", "negative_stats"):
                    self.assertIsInstance(pool[field], list)
                    for state in pool[field]:
                        self.assertIn(state, state_names)
                for field in ("required", "positive", "negative"):
                    self.assertIsInstance(pool[field], dict)
                    for channel, code in pool[field].items():
                        self.assertIn(channel, channels)
                        self.assertIn(code, random_codes)
                self.assertIsInstance(pool["fixed"], dict)
                for channel, value in pool["fixed"].items():
                    self.assertIn(channel, channels)
                    self.assertNotIsInstance(value, bool)
                    self.assertIsInstance(value, (int, float))
                    self.assertTrue(math.isfinite(value))

        rules = read_json(set_rules.DEFAULT_OUT)
        set_items = {
            item_id for rule in rules["sets"] for item_id in rule["items"]
        }
        self.assertEqual(230, len(set_items))
        self.assertLessEqual(set_items, equipment_ids)


if __name__ == "__main__":
    unittest.main()
