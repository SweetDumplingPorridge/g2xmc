"""Regression tests for the read-only loot policy generator (no game pak required)."""
import contextlib
import importlib.util
import io
import json
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
GENERATOR = REPO / "tools/gameplay/generate_loot_policy.py"
spec = importlib.util.spec_from_file_location("generate_loot_policy", GENERATOR)
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)


def write_json(path, data):
    path.write_text(json.dumps(data), encoding="utf-8")
    return path


def read_json(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def weight_row(code, weight):
    return {
        "id": str(code + 1),
        "lv": {"t": "Byte", "value": code, "display_name": f"LV_{code + 1}"},
        "rate": {"t": "Float", "v": weight},
    }


def valid_sources(root):
    enemy_rows = [
        {"id": "1", "loot_drop_rate": 0.1, "loot_item_count_min": 1, "loot_item_count_max": 2},
        {"id": "2", "loot_drop_rate": 0.75, "loot_item_count_min": 1, "loot_item_count_max": 3},
        {"id": "3", "loot_drop_rate": 1.0, "loot_item_count_min": 2, "loot_item_count_max": 4},
        {"id": "4", "loot_drop_rate": 0.0, "loot_item_count_min": 0, "loot_item_count_max": 0},
    ]
    for row, tier in zip(enemy_rows, ("small", "elite", "boss", "none")):
        row["inferred_tier"] = tier
    enemy = write_json(root / "enemy.json", {
        "source": "fixture/table_enemy_loot_row.json",
        "rows_decoded": len(enemy_rows),
        "rows": enemy_rows,
    })
    quality_rows = [
        {"id": idx + 1, "quality_value": idx, "quality_raw": f"NewEnumerator{idx}"}
        for idx in range(6)
    ]
    quality = write_json(root / "quality.json", {
        "source": "fixture/equipment_decoded.json",
        "count": len(quality_rows),
        "rows": quality_rows,
    })
    equipment = [
        {"global_id": idx + 1, "level_need": 0, "rarity_enum": f"NewEnumerator{(0, 3, 4, 5, 6, 7)[idx]}"}
        for idx in range(6)
    ]
    tables = write_json(root / "tables.json", {
        "source": {"pak": "fixture.pak"},
        "equipment": equipment,
    })
    affixes = write_json(root / "affixes.json", {
        "table_loot_LV_random": {
            "row_count": 6,
            "rows": [weight_row(code, 1.0 / 6.0) for code in range(6)],
        },
    })
    return enemy, quality, tables, affixes


class LootPolicyGeneratorTest(unittest.TestCase):
    def test_committed_resource_matches_sources(self):
        generated = generator.build()
        committed = json.loads(Path(generator.DEFAULT_OUT).read_text(encoding="utf-8"))
        self.assertEqual(committed, generated)
        self.assertEqual(1, generated["schema"])

        weights = generated["quality_weights"]
        self.assertEqual(6, len(weights))
        self.assertEqual(
            ["bad", "normal", "good", "very_good", "epic", "forget"],
            [row["quality"] for row in weights])
        self.assertEqual(list(range(6)), [row["code"] for row in weights])
        self.assertEqual(
            [
                "LV_1_bad", "LV_2_nomal", "LV_3_good",
                "LV_4_very_good", "LV_5_epic", "LV_6_forget",
            ],
            [row["source_id"] for row in weights])
        self.assertEqual(
            [
                0.36893999576568604, 0.30847999453544617, 0.22924000024795532,
                0.0646200031042099, 0.021539999172091484, 0.007180000189691782,
            ],
            [row["weight"] for row in weights])
        self.assertAlmostEqual(1.0, sum(row["weight"] for row in weights), places=6)

        quality = generated["equipment_quality"]
        self.assertEqual(666, quality["total"])
        self.assertEqual(
            ["bad", "normal", "good", "very_good", "epic", "forget"],
            [row["quality"] for row in quality["counts"]])
        self.assertEqual([186, 64, 67, 107, 93, 149],
                         [row["count"] for row in quality["counts"]])

        self.assertEqual([186, 64, 67, 105, 94, 150],
                         [row["count"] for row in quality["registered_counts"]])
        enemy = generated["enemy"]
        self.assertEqual(104, enemy["rows_decoded"])
        self.assertTrue(enemy["original_source"].endswith("table_enemy_loot_row.json"))
        self.assertEqual(
            {"small": "small", "normal": "elite", "big": "boss", "disabled": "none"},
            enemy["cohort_mapping"])
        small = enemy["cohorts"]["small"]
        self.assertEqual(48, small["rows"])
        self.assertEqual(0.02250000089406967, small["loot_drop_rate_min"])
        self.assertEqual(0.699999988079071, small["loot_drop_rate_max"])
        self.assertEqual(1, small["item_count_min"])
        self.assertEqual(4, small["item_count_max"])
        normal = enemy["cohorts"]["normal"]
        self.assertEqual("elite", normal["source_tier"])
        self.assertEqual(19, normal["rows"])
        self.assertEqual(0.75, normal["loot_drop_rate_min"])
        self.assertEqual(1.0, normal["loot_drop_rate_max"])
        self.assertEqual(0, normal["item_count_min"])
        self.assertEqual(6, normal["item_count_max"])
        big = enemy["cohorts"]["big"]
        self.assertEqual("boss", big["source_tier"])
        self.assertEqual(25, big["rows"])
        self.assertEqual(1.0, big["loot_drop_rate_min"])
        self.assertEqual(1.0, big["loot_drop_rate_max"])
        self.assertEqual(1, big["item_count_min"])
        self.assertEqual(18, big["item_count_max"])
        disabled = enemy["disabled"]
        self.assertEqual(12, disabled["rows"])
        self.assertEqual(0.0, disabled["loot_drop_rate_max"])

        chest = generated["chest"]
        self.assertEqual("mc_adaptation_default", chest["origin"])
        self.assertEqual(0.5, chest["drop_rate"])
        self.assertEqual(1, chest["item_count_min"])
        self.assertEqual(2, chest["item_count_max"])

        level = generated["level_gates"]["evidence"]
        self.assertEqual(666, level["rows"])
        self.assertEqual([0], level["unique_values"])
        self.assertTrue(level["all_zero"])
        gates = generated["level_gates"]["mc_adaptation_default"]["gates"]
        self.assertEqual([0, 1, 2, 3, 4, 5], [gate["code"] for gate in gates])
        self.assertEqual([0, 5, 10, 20, 35, 50],
                         [gate["min_player_level"] for gate in gates])

        d171 = generated["exclusions"]["d171"]
        self.assertEqual([40, 168, 197, 216, 225, 256, 266, 625],
                         d171["item_index_states"])
        self.assertEqual(["s08_food_backpack_candidates"], d171["applies_to"])
        self.assertIn("enemy_loot_pool", d171["does_not_apply_to"])
        self.assertIn("chest_loot_pool", d171["does_not_apply_to"])
        self.assertIn("equipment_quality_weights", d171["does_not_apply_to"])

        pity = generated["pity"]
        self.assertFalse(pity["enabled"])
        self.assertEqual({"enabled", "source", "note"}, set(pity))

    def test_check_verifies_without_writing(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            enemy, quality, tables, affixes = valid_sources(root)
            out = root / "loot_policy.json"
            args = [
                "--enemy", str(enemy),
                "--quality", str(quality),
                "--tables", str(tables),
                "--affixes", str(affixes),
                "--out", str(out),
            ]
            with contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(0, generator.main(args))
            original = out.read_text(encoding="utf-8")
            with contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(0, generator.main(args + ["--check"]))
            self.assertEqual(original, out.read_text(encoding="utf-8"))

            out.write_text("{\"schema\": 1}\n", encoding="utf-8")
            stderr = io.StringIO()
            with contextlib.redirect_stderr(stderr):
                self.assertEqual(1, generator.main(args + ["--check"]))
            self.assertIn("out of date", stderr.getvalue())
            self.assertEqual("{\"schema\": 1}\n", out.read_text(encoding="utf-8"))

    def test_cohorts_use_decoder_labels_and_cross_check_summary(self):
        source = read_json(generator.DEFAULT_ENEMY)
        self.assertEqual(104, len(source["rows"]))
        for row in source["rows"]:
            self.assertIn(row["inferred_tier"], source["cohorts"])
        source["cohorts"]["small"]["rows"] += 1
        with self.assertRaisesRegex(ValueError, "cohorts disagree"):
            generator._enemy_groups(source)
        for rate, high in ((1.0, 3), (0.7, 4), (0.5, 2)):
            row = dict(loot_drop_rate=rate, loot_item_count_min=1,
                       loot_item_count_max=high, inferred_tier="small")
            doc = dict(rows_decoded=1, rows=[row])
            self.assertEqual([(rate, 1, high)], generator._enemy_groups(doc)[1]["small"])
            row["inferred_tier"] = "unknown"
            with self.assertRaisesRegex(ValueError, "inferred_tier"):
                generator._enemy_groups(doc)

    def test_build_rejects_bad_enemy_rows(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            enemy, quality, tables, affixes = valid_sources(root)

            def build():
                return generator.build(enemy, quality, tables, affixes)

            self.assertEqual(1, build()["schema"])
            base = read_json(enemy)

            wrong_count = json.loads(json.dumps(base))
            wrong_count["rows_decoded"] = 99
            write_json(enemy, wrong_count)
            with self.assertRaisesRegex(ValueError, "rows_decoded"):
                build()

            write_json(enemy, base)
            bad_rate = json.loads(json.dumps(base))
            bad_rate["rows"][0]["loot_drop_rate"] = "not-a-number"
            write_json(enemy, bad_rate)
            with self.assertRaisesRegex(ValueError, "finite number"):
                build()

            write_json(enemy, base)
            bad_range = json.loads(json.dumps(base))
            bad_range["rows"][0]["loot_item_count_max"] = 0
            write_json(enemy, bad_range)
            with self.assertRaisesRegex(ValueError, "loot_item_count_max"):
                build()

    def test_build_rejects_bad_quality_weights_and_levels(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            enemy, quality, tables, affixes = valid_sources(root)

            def build():
                return generator.build(enemy, quality, tables, affixes)

            base_quality = read_json(quality)
            bad_quality = json.loads(json.dumps(base_quality))
            bad_quality["count"] = 5
            write_json(quality, bad_quality)
            with self.assertRaisesRegex(ValueError, "equipment_quality count"):
                build()

            write_json(quality, base_quality)
            base_affixes = read_json(affixes)
            bad_weights = json.loads(json.dumps(base_affixes))
            bad_weights["table_loot_LV_random"]["rows"][0]["rate"]["v"] = 0.1
            write_json(affixes, bad_weights)
            with self.assertRaisesRegex(ValueError, "sum to 1"):
                build()

            write_json(affixes, base_affixes)
            base_tables = read_json(tables)
            bad_level = json.loads(json.dumps(base_tables))
            bad_level["equipment"][0]["level_need"] = -1
            write_json(tables, bad_level)
            with self.assertRaisesRegex(ValueError, "level_need"):
                build()

            bad_rows = json.loads(json.dumps(base_tables))
            bad_rows["equipment"] = bad_rows["equipment"][:5]
            write_json(tables, bad_rows)
            with self.assertRaisesRegex(ValueError, "item_tables equipment rows"):
                build()


if __name__ == "__main__":
    unittest.main()
