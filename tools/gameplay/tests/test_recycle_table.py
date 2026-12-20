"""Regression tests for the formal raw recycle table generator (no game pak required)."""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
GENERATOR = REPO / "tools/gameplay/gen_recycle_table.py"
spec = importlib.util.spec_from_file_location("gen_recycle_table", GENERATOR)
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)


class RecycleTableGeneratorTest(unittest.TestCase):
    def test_committed_resource_matches_decoded_source(self):
        generated = generator.build(generator.DEFAULT_DECODED, generator.DEFAULT_CATALOGUE)
        committed = json.loads(Path(generator.DEFAULT_OUT).read_text(encoding="utf-8"))
        self.assertEqual(committed, generated)
        self.assertEqual(1, generated["schema"])
        self.assertEqual(1516, generated["total_rows"])
        self.assertEqual(
            {"equipment": 304, "use": 0, "misc": 173, "upgrade_mods": 38},
            generated["counts"])
        entries = generated["entries"]
        self.assertEqual(515, len(entries))
        self.assertEqual(515, len({entry["key"] for entry in entries}))
        for entry in entries:
            self.assertGreater(entry["raw"], 0.0)
            self.assertNotIn("test_fixture", entry["key"])
            self.assertEqual(f"{entry['section']}:{entry['global_id']}", entry["key"])
            if entry["section"] == "equipment":
                self.assertEqual("bullet_rate", entry["field"])
                self.assertRegex(entry["catalogue_id"], r"^eq_\d{4}$")
                self.assertIn(entry["quality_enum"], {
                    "NewEnumerator0", "NewEnumerator3", "NewEnumerator4",
                    "NewEnumerator5", "NewEnumerator6", "NewEnumerator7"})
            else:
                self.assertEqual("price_bullet", entry["field"])
                self.assertNotIn("catalogue_id", entry)
                self.assertNotIn("quality_enum", entry)
        self.assertEqual(
            {"key": "equipment:1", "section": "equipment", "global_id": 1,
             "field": "bullet_rate", "raw": 2.0, "catalogue_id": "eq_0001",
             "quality_enum": "NewEnumerator4"},
            entries[0])
        self.assertEqual("misc:771", entries[304]["key"])
        self.assertEqual(450.0, entries[304]["raw"])
        self.assertEqual("upgrade_mods:1440", entries[477]["key"])
        self.assertEqual(120.0, entries[477]["raw"])
        by_key = {entry["key"]: entry for entry in entries}
        self.assertEqual("NewEnumerator6", by_key["equipment:144"]["quality_enum"])
        self.assertEqual("eq_0144", by_key["equipment:144"]["catalogue_id"])
        self.assertNotIn("equipment:395", by_key)

    def test_numeric_is_strict_but_accepts_decoded_plus_zero(self):
        self.assertEqual(0.0, generator.numeric("+0"))
        self.assertEqual(0.0, generator.numeric(" +0.0 "))
        self.assertEqual(2.0, generator.numeric("+2.0"))
        for bad in (None, True, object(), "abc", float("nan"), float("inf"), -0.5):
            with self.assertRaises(ValueError):
                generator.numeric(bad)

    def test_build_rejects_bad_source_rows(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            catalogue = root / "catalogue.json"
            catalogue.write_text(json.dumps({"items": [{"source_row": 1, "id": "eq_0001"}]}),
                                 encoding="utf-8")

            def write(decoded):
                path = root / "item_tables.json"
                path.write_text(json.dumps(decoded), encoding="utf-8")
                return path

            base = {
                "runtime_row_count": 4,
                "equipment": [{"global_id": 1, "bullet_rate": 2.0,
                               "rarity_enum": "NewEnumerator4"}],
                "use": [{"global_id": 2, "price_bullet": "+0"}],
                "misc": [{"global_id": 3, "price_bullet": 0.0}],
                "upgrade_mods": [{"global_id": 4, "price_bullet": 12.0}],
            }
            table = generator.build(write(base), catalogue)
            self.assertEqual({"equipment": 1, "use": 0, "misc": 0, "upgrade_mods": 1},
                             table["counts"])
            self.assertEqual(["equipment:1", "upgrade_mods:4"],
                             [entry["key"] for entry in table["entries"]])

            wrong_runtime = dict(base, runtime_row_count=99)
            with self.assertRaisesRegex(ValueError, "runtime_row_count"):
                generator.build(write(wrong_runtime), catalogue)

            missing_field = json.loads(json.dumps(base))
            del missing_field["misc"][0]["price_bullet"]
            with self.assertRaisesRegex(ValueError, "missing price_bullet"):
                generator.build(write(missing_field), catalogue)

            bad_value = json.loads(json.dumps(base))
            bad_value["equipment"][0]["bullet_rate"] = "not-a-number"
            with self.assertRaisesRegex(ValueError, "not numeric"):
                generator.build(write(bad_value), catalogue)

            missing_catalogue = json.loads(json.dumps(base))
            missing_catalogue["equipment"][0]["global_id"] = 99
            with self.assertRaisesRegex(ValueError, "no catalogue id"):
                generator.build(write(missing_catalogue), catalogue)

            missing_quality = json.loads(json.dumps(base))
            del missing_quality["equipment"][0]["rarity_enum"]
            with self.assertRaisesRegex(ValueError, "no original rarity_enum"):
                generator.build(write(missing_quality), catalogue)

    def test_source_value_alignment_for_formal_mapping(self):
        decoded_dir = Path(generator.DEFAULT_DECODED).parent
        decoded = json.loads(Path(generator.DEFAULT_DECODED).read_text(encoding="utf-8"))
        catalogue = json.loads(Path(generator.DEFAULT_CATALOGUE).read_text(encoding="utf-8"))
        affixes = json.loads((decoded_dir / "equipment_affixes.json").read_text(encoding="utf-8"))
        enums = json.loads((decoded_dir / "equipment_enums.json").read_text(encoding="utf-8"))
        quality = json.loads((decoded_dir / "equipment_quality.json").read_text(encoding="utf-8"))
        formal = json.loads(Path(generator.DEFAULT_OUT).read_text(encoding="utf-8"))

        enum_values = {
            entry["raw"]: entry["value"]
            for entry in enums["enums"]["item_type_1_Equip_LV_Enum"]["entries"]
            if entry.get("display_name")
        }
        bullet_base = {}
        for row in affixes["table_price_info"]["rows"]:
            code = next(v["value"] for v in row.values()
                        if isinstance(v, dict) and v.get("t") == "Byte" and "value" in v)
            price = next(v["v"] for key, v in row.items()
                         if isinstance(v, dict) and key.startswith("item_price_bullet"))
            bullet_base[code] = float(price)
        catalogue_by_row = {item["source_row"]: item for item in catalogue["items"]}
        quality_by_id = {row["id"]: row for row in quality["rows"]}
        formal_by_key = {entry["key"]: entry for entry in formal["entries"]}

        max_diff = 0.0
        worst_id = None
        for row in decoded["equipment"]:
            gid = row["global_id"]
            rate = generator.numeric(row["bullet_rate"])
            base = bullet_base[enum_values[row["rarity_enum"]]]
            candidate = base * rate * 1.05
            actual = catalogue_by_row[gid]["price"]["dismantle"]
            diff = abs(candidate - actual)
            if diff > max_diff:
                max_diff = diff
                worst_id = gid
        self.assertLessEqual(max_diff, 0.075 + 1e-9,
                             f"equipment midpoint link drift too large at {worst_id}: {max_diff}")
        self.assertEqual(446, worst_id)

        row144 = next(row for row in decoded["equipment"] if row["global_id"] == 144)
        self.assertEqual("NewEnumerator6", row144["rarity_enum"])
        self.assertEqual(4, enum_values[row144["rarity_enum"]])
        self.assertEqual(270.0, bullet_base[enum_values[row144["rarity_enum"]]])
        rate144 = generator.numeric(row144["bullet_rate"])
        candidate144 = 270.0 * rate144 * 1.05
        actual144 = catalogue_by_row[144]["price"]["dismantle"]
        self.assertAlmostEqual(340.2, candidate144, places=3)
        self.assertAlmostEqual(340.2, actual144, places=3)
        wrong_raw = quality_by_id[144]["quality_raw"]
        self.assertEqual("NewEnumerator5", wrong_raw)
        wrong_candidate = bullet_base[enum_values[wrong_raw]] * rate144 * 1.05
        self.assertAlmostEqual(226.8, wrong_candidate, places=3)
        self.assertGreater(abs(actual144 - wrong_candidate), 100.0)
        entry144 = formal_by_key["equipment:144"]
        self.assertEqual("NewEnumerator6", entry144["quality_enum"])
        self.assertEqual("eq_0144", entry144["catalogue_id"])
        self.assertAlmostEqual(rate144, entry144["raw"], places=12)

        row2 = next(row for row in decoded["equipment"] if row["global_id"] == 2)
        self.assertEqual("NewEnumerator5", row2["rarity_enum"])
        rate2 = generator.numeric(row2["bullet_rate"])
        self.assertEqual(0, int(rate2))
        candidate2 = bullet_base[enum_values[row2["rarity_enum"]]] * rate2 * 1.05
        self.assertAlmostEqual(37.8, candidate2, places=3)
        self.assertAlmostEqual(37.8, catalogue_by_row[2]["price"]["dismantle"], places=3)
        entry2 = formal_by_key["equipment:2"]
        self.assertEqual("NewEnumerator5", entry2["quality_enum"])
        self.assertAlmostEqual(rate2, entry2["raw"], places=12)

        misc771 = next(row for row in decoded["misc"] if row["global_id"] == 771)
        self.assertEqual(450.0, generator.numeric(misc771["price_bullet"]))
        self.assertEqual(450.0, formal_by_key["misc:771"]["raw"])
        self.assertNotIn("quality_enum", formal_by_key["misc:771"])
        self.assertNotIn(771, catalogue_by_row)

        row395 = next(row for row in decoded["equipment"] if row["global_id"] == 395)
        self.assertEqual("NewEnumerator7", row395["rarity_enum"])
        self.assertEqual(0.0, generator.numeric(row395["bullet_rate"]))
        self.assertEqual(0.0, catalogue_by_row[395]["price"]["dismantle"])
        self.assertNotIn("equipment:395", formal_by_key)


if __name__ == "__main__":
    unittest.main()
