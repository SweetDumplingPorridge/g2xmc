"""Regression tests for the gear rules generator and its committed data."""

import copy
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
GENERATOR_PATH = REPO / "tools/gameplay/gen_gear_rules.py"
spec = importlib.util.spec_from_file_location("gen_gear_rules", GENERATOR_PATH)
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)

FIELDS = {"stat", "positive_stats", "negative_stats", "required", "positive", "negative", "fixed"}
BUDGET_KEYS = ["0", "3", "4", "5", "6", "7"]
SHIELD_CHANNEL = "15"


def clone(value):
    return copy.deepcopy(value)


def raw_channel_ids(affixes, items):
    rows = affixes["table_gain_type_data"]["rows"]
    ids = {}
    for row in rows:
        raw = generator.get(row, "gain_type_")["raw"]
        ids[raw] = int(row["id"])
    return ids


class GearRulesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rules = json.loads(generator.OUT.read_text(encoding="utf-8"))
        cls.affixes = generator.load(generator.DEF["affixes"])
        cls.items = generator.load(generator.DEF["items"])
        cls.enums = generator.load(generator.DEF["enums"])
        cls.pools = generator.load(generator.DEF["pools"])

    def run_check(self, *extra):
        command = [sys.executable, str(GENERATOR_PATH), "--check", *extra]
        return subprocess.run(
            command, cwd=str(REPO), capture_output=True, text=True,
            encoding="utf-8", errors="replace", check=False)

    def test_cli_check_matches_committed_file_without_writing(self):
        before = generator.OUT.read_bytes()
        result = self.run_check()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("gear_rules ok: 76 parts, 666 pools", result.stdout.strip())
        self.assertEqual("", result.stderr)
        self.assertEqual(before, generator.OUT.read_bytes())

    def test_cli_check_rejects_a_stale_output_file(self):
        altered = clone(self.rules)
        altered["budgets"]["0"][0] += 1
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "gear_rules.json"
            path.write_text(
                json.dumps(altered, ensure_ascii=False, indent=1) + "\n",
                encoding="utf-8")
            result = self.run_check("--out", str(path))
            self.assertEqual(1, result.returncode)
            self.assertIn("stale", result.stderr)

    def test_fresh_build_equals_committed_rules(self):
        self.assertEqual(self.rules, generator.build())

    def test_all_55_channels_keep_four_raw_signed_windows(self):
        ids = raw_channel_ids(self.affixes, self.items)
        self.assertEqual(55, len(ids))
        self.assertEqual(list(range(1, 56)), sorted(ids.values()))

        rows = self.affixes["table_gain_type_random"]["rows"]
        self.assertEqual(220, len(rows))
        expected = {cid: {} for cid in range(1, 56)}
        signed_rows = 0
        for row in rows:
            type_ref = generator.get(row, "random_gain_type_")
            size_ref = generator.get(row, "random_gain_size_")
            cid = ids[type_ref["raw"]]
            tier = size_ref["value"]
            self.assertNotIn(tier, expected[cid])
            lo = generator.num(generator.get(row, "random_value_min_")["v"], "min")
            hi = generator.num(generator.get(row, "random_value_max_")["v"], "max")
            if lo < 0 or hi < 0:
                signed_rows += 1
            expected[cid][tier] = sorted([lo, hi])

        self.assertGreater(signed_rows, 0, "raw evidence must contain signed windows")
        channels = {channel["id"]: channel for channel in self.rules["channels"]}
        self.assertEqual(list(range(1, 56)), sorted(channels))
        for cid in range(1, 56):
            self.assertEqual({0, 1, 2, 3}, set(expected[cid]))
            actual = channels[cid]["ranges"]
            self.assertEqual([expected[cid][tier] for tier in range(4)], actual)
            self.assertTrue(any(lo < 0 or hi < 0 for lo, hi in actual)
                            or all(lo >= 0 and hi >= 0 for lo, hi in actual))

    def test_76_parts_preserve_stats_kinds_and_merge_bag_into_49(self):
        rows = self.affixes["table_UG_mod"]["rows"]
        self.assertEqual(76, len(rows))
        ids = raw_channel_ids(self.affixes, self.items)
        state_map = {
            entry["raw"]: entry["display_name"]
            for entry in self.enums["enums"]["EQ_gain_state_ENUM"]["entries"]
            if entry.get("raw") and entry.get("display_name") not in (None, "0_none")
        }

        expected = {}
        bag_parts = []
        for row in rows:
            pid = generator.get(row, "item_ID_state_")["v"]
            kind = generator.get(row, "EQ_UG_mod_enable_use_equip_class_")["value"]
            stats = {}
            for key, value in generator.get(row, "EQ_UG_mod_gain_state_")["entries"]:
                stats[state_map[key["raw"]]] = generator.num(value["v"], "stat")
            gains = {}
            for key, value in generator.get(row, "EQ_UG_mod_gain_type_")["entries"]:
                gains[str(ids[key["raw"]])] = generator.num(value["v"], "gain")
            bag = generator.num(generator.get(row, "EQ_UG_mod_gain_bag_")["v"], "bag")
            if bag:
                gains["49"] = gains.get("49", 0) + bag
                bag_parts.append((pid, bag))
            expected[pid] = {"kind": kind, "stats": stats, "gains": gains}

        parts = {part["id"]: part for part in self.rules["parts"]}
        self.assertEqual(76, len(parts))
        self.assertEqual(set(range(1440, 1516)), set(parts))
        self.assertTrue(bag_parts, "decoded parts must exercise the bag field")
        for pid, bag in bag_parts:
            self.assertIn("49", parts[pid]["gains"])
        for pid in range(1440, 1516):
            self.assertEqual(expected[pid]["kind"], parts[pid]["kind"])
            self.assertEqual(expected[pid]["stats"], parts[pid]["stats"])
            self.assertEqual(expected[pid]["gains"], parts[pid]["gains"])

    def test_six_budgets_copy_exact_integer_triples(self):
        expected = {}
        rows = self.items["random_step"]
        self.assertEqual(6, len(rows))
        for row in rows:
            key = generator.BUDGET_KEYS[row["rarity_enum"]]
            self.assertNotIn(key, expected)
            values = [row["gain_value_min"], row["gain_value_max"], row["upgrade_max"]]
            for value in values:
                self.assertIs(int, type(value))
            expected[key] = values

        self.assertEqual(BUDGET_KEYS, list(self.rules["budgets"]))
        self.assertEqual({key: expected[key] for key in BUDGET_KEYS},
                         self.rules["budgets"])

        duplicate = clone(self.items)
        duplicate["random_step"][1]["rarity_enum"] = duplicate["random_step"][0]["rarity_enum"]
        with self.assertRaisesRegex(ValueError, "bad random_step"):
            generator.build_budgets(duplicate)

        bad_value = clone(self.items)
        bad_value["random_step"][0]["upgrade_max"] = True
        with self.assertRaisesRegex(ValueError, "bad values"):
            generator.build_budgets(bad_value)

    def test_all_666_pools_copy_fixed_shield_and_allow_whole_pool_replacement(self):
        self.assertEqual(self.pools, self.rules["pools"])
        self.assertEqual([str(i) for i in range(1, 667)], list(self.rules["pools"]))
        shield = next(c for c in self.rules["channels"] if c["id"] == 15)
        self.assertEqual(("护盾容量", True), (shield["name"], shield["positive"]))

        fixed_pools = {"15": 0, "19": 0, "49": 0}
        for pool in self.rules["pools"].values():
            self.assertEqual(FIELDS, set(pool))
            for name in ("required", "positive", "negative", "fixed"):
                for channel, value in pool[name].items():
                    self.assertIn(channel, {str(i) for i in range(1, 56)})
                    self.assertIsInstance(value, (int, float))
                    self.assertNotIsInstance(value, bool)
            if pool["fixed"]:
                for channel, value in pool["fixed"].items():
                    fixed_pools[channel] += 1
                    self.assertGreater(value, 0)
        self.assertEqual({"15": 6, "19": 52, "49": 46}, fixed_pools)
        self.assertEqual({"15": 1500.0}, self.rules["pools"]["296"]["fixed"])

        replacement = clone(self.pools)
        changed = set()
        for pid, pool in replacement.items():
            delta = (int(pid) + 1) / 1000.0
            for name in ("required", "positive", "negative", "fixed"):
                for channel in pool[name]:
                    pool[name][channel] += delta
                    changed.add(pid)
        self.assertEqual(set(replacement), changed)
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "equipment_pools.json"
            path.write_text(json.dumps(replacement, ensure_ascii=False), encoding="utf-8")
            rebuilt = generator.build(pools_path=path)
        self.assertEqual(replacement, rebuilt["pools"])
        self.assertEqual(self.rules["channels"], rebuilt["channels"])
        self.assertEqual(self.rules["parts"], rebuilt["parts"])
        self.assertEqual(self.rules["budgets"], rebuilt["budgets"])

    def test_duplicate_raw_channel_is_rejected(self):
        bad = clone(self.affixes)
        rows = bad["table_gain_type_data"]["rows"]
        duplicate_raw = generator.get(rows[0], "gain_type_")["raw"]
        generator.get(rows[1], "gain_type_")["raw"] = duplicate_raw
        with self.assertRaisesRegex(ValueError, "invalid channel row"):
            generator.build_channels(bad, self.items)

    def test_wrong_links_and_mutations_are_rejected(self):
        ids = raw_channel_ids(self.affixes, self.items)
        first_raw = next(iter(ids))

        linked_items = clone(self.items)
        target = next(row for row in linked_items["gain_types"] if row["key"] == first_raw)
        target["zh"] += "-wrong"
        with self.assertRaisesRegex(ValueError, "disagrees with item_tables"):
            generator.build_channels(self.affixes, linked_items)

        duplicate_tier = clone(self.affixes)
        random_rows = duplicate_tier["table_gain_type_random"]["rows"]
        first_type = generator.get(random_rows[0], "random_gain_type_")
        second_type = generator.get(random_rows[1], "random_gain_type_")
        second_type["raw"] = first_type["raw"]
        second_type["enum_type"] = "EQ_gain_type_ENUM"
        first_size = generator.get(random_rows[0], "random_gain_size_")
        second_size = generator.get(random_rows[1], "random_gain_size_")
        second_size["value"] = first_size["value"]
        second_size["enum_type"] = "EQ_gain_type_random_ENUM"
        with self.assertRaisesRegex(ValueError, "duplicate tier"):
            generator.build_channels(duplicate_tier, self.items)

        bad_pools = clone(self.pools)
        pool = bad_pools["1"]
        name = next(name for name in ("required", "positive", "negative", "fixed")
                    if pool[name])
        pool[name]["56"] = 1
        with self.assertRaisesRegex(ValueError, "channels"):
            generator.copy_pools(bad_pools, set(ids.values()))

        bad_parts = clone(self.affixes)
        part_row = next(row for row in bad_parts["table_UG_mod"]["rows"]
                        if generator.get(row, "EQ_UG_mod_gain_type_")["entries"])
        entries = generator.get(part_row, "EQ_UG_mod_gain_type_")["entries"]
        entries[0][0]["raw"] = "__missing_channel__"
        with self.assertRaisesRegex(ValueError, "invalid/duplicate gain"):
            generator.build_parts(bad_parts, self.items, self.enums, ids)


if __name__ == "__main__":
    unittest.main()
