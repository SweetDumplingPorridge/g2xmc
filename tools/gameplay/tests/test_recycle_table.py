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
            else:
                self.assertEqual("price_bullet", entry["field"])
                self.assertNotIn("catalogue_id", entry)
        self.assertEqual(
            {"key": "equipment:1", "section": "equipment", "global_id": 1,
             "field": "bullet_rate", "raw": 2.0, "catalogue_id": "eq_0001"},
            entries[0])
        self.assertEqual("misc:771", entries[304]["key"])
        self.assertEqual(450.0, entries[304]["raw"])
        self.assertEqual("upgrade_mods:1440", entries[477]["key"])
        self.assertEqual(120.0, entries[477]["raw"])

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
                "equipment": [{"global_id": 1, "bullet_rate": 2.0}],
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


if __name__ == "__main__":
    unittest.main()
