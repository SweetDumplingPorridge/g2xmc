"""Regression tests for the formal S08 food candidate generator (no pak needed)."""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
GENERATOR = REPO / "tools/gameplay/gen_s08_food_table.py"
spec = importlib.util.spec_from_file_location("gen_s08_food_table", GENERATOR)
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)


class S08FoodTableGeneratorTest(unittest.TestCase):
    def test_committed_resource_matches_decoded_source(self):
        generated = generator.build(generator.DEFAULT_DECODED)
        committed = json.loads(Path(generator.DEFAULT_OUT).read_text(encoding="utf-8"))
        self.assertEqual(committed, generated)
        self.assertEqual(1, generated["schema"])
        foods = generated["foods"]
        self.assertEqual(11, len(foods))
        self.assertEqual(
            [668, 672, 674, 675, 676, 680, 681, 682, 691, 692, 714],
            [food["global_id"] for food in foods])
        self.assertNotIn(667, [food["global_id"] for food in foods])
        self.assertEqual(11, len({food["global_id"] for food in foods}))
        for food in foods:
            self.assertEqual({"global_id", "name", "kind_enum"}, set(food))
            self.assertTrue(food["name"].strip())
            self.assertEqual("NewEnumerator3", food["kind_enum"])

        decoded = json.loads(Path(generator.DEFAULT_DECODED).read_text(encoding="utf-8"))
        source = {row["global_id"]: row for row in decoded["use"]}
        for food in foods:
            row = source[food["global_id"]]
            self.assertEqual(row["name"].strip(), food["name"])
            self.assertEqual(row["kind_enum"], food["kind_enum"])

    def test_build_rejects_bad_source_rows(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "item_tables.json"

            def write(decoded):
                path.write_text(json.dumps(decoded), encoding="utf-8")
                return path

            base_rows = [
                {"global_id": gid, "name": f"fixture {gid}", "kind_enum": "NewEnumerator3"}
                for gid in generator.ORIGINAL_FOOD_GLOBAL_IDS
            ]
            base = {"use": base_rows}
            table = generator.build(write(base))
            self.assertEqual(11, len(table["foods"]))

            missing = json.loads(json.dumps(base))
            missing["use"].pop(0)
            with self.assertRaisesRegex(ValueError, "row 668 is missing"):
                generator.build(write(missing))

            blank_name = json.loads(json.dumps(base))
            blank_name["use"][0]["name"] = " "
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded name"):
                generator.build(write(blank_name))

            missing_kind = json.loads(json.dumps(base))
            del missing_kind["use"][0]["kind_enum"]
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded kind_enum"):
                generator.build(write(missing_kind))


if __name__ == "__main__":
    unittest.main()
