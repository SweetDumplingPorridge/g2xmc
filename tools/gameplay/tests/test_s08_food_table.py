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


def decoded_decimal(value):
    if isinstance(value, str) and value.strip() in ("+0", "+0.0"):
        return 0.0
    return float(value)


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
            self.assertEqual(
                {"global_id", "name", "kind_enum", "rarity_enum", "price_money", "price_bullet",
                 "type_text", "flavour", "icon"},
                set(food))
            self.assertTrue(food["name"].strip())
            self.assertEqual("NewEnumerator3", food["kind_enum"])
            self.assertTrue(food["rarity_enum"].strip())
            self.assertGreater(food["price_money"], 0.0)
            self.assertGreaterEqual(food["price_bullet"], 0.0)
            self.assertIn("{X}", food["type_text"])
            self.assertTrue(food["flavour"].strip())
            self.assertIsInstance(food["icon"], int)
            self.assertNotIsInstance(food["icon"], bool)
            self.assertLess(food["icon"], 0)
        self.assertEqual(-122, foods[0]["icon"])
        self.assertEqual(-210, foods[-1]["icon"])

        decoded = json.loads(Path(generator.DEFAULT_DECODED).read_text(encoding="utf-8"))
        source = {row["global_id"]: row for row in decoded["use"]}
        for food in foods:
            row = source[food["global_id"]]
            self.assertEqual(row["name"].strip(), food["name"])
            self.assertEqual(row["kind_enum"], food["kind_enum"])
            self.assertEqual(row["rarity_enum"].strip(), food["rarity_enum"])
            self.assertEqual(decoded_decimal(row["price_money"]), food["price_money"])
            self.assertEqual(decoded_decimal(row["price_bullet"]), food["price_bullet"])
            self.assertEqual(row["type_text"], food["type_text"])
            self.assertEqual(row["flavour"], food["flavour"])
            self.assertEqual(row["icon"], food["icon"])
            self.assertIn("{X}", food["type_text"])

    def test_build_rejects_bad_source_rows(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "item_tables.json"

            def write(decoded):
                path.write_text(json.dumps(decoded), encoding="utf-8")
                return path

            base_rows = [
                {"global_id": gid, "name": f"fixture {gid}", "kind_enum": "NewEnumerator3",
                 "rarity_enum": "NewEnumerator4", "price_money": 30.0, "price_bullet": "+0",
                 "type_text": f"fixture {gid} restores {{X}} food",
                 "flavour": f"fixture flavour {gid}", "icon": -100 - gid}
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

            missing_rarity = json.loads(json.dumps(base))
            del missing_rarity["use"][0]["rarity_enum"]
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded rarity_enum"):
                generator.build(write(missing_rarity))

            bad_money = json.loads(json.dumps(base))
            bad_money["use"][0]["price_money"] = 0.0
            with self.assertRaisesRegex(ValueError, "row 668 has invalid price_money"):
                generator.build(write(bad_money))

            bad_bullet = json.loads(json.dumps(base))
            bad_bullet["use"][0]["price_bullet"] = -1.0
            with self.assertRaisesRegex(ValueError, "row 668 has invalid price_bullet"):
                generator.build(write(bad_bullet))

            non_numeric = json.loads(json.dumps(base))
            non_numeric["use"][0]["price_money"] = "nan"
            with self.assertRaisesRegex(ValueError, "row 668 has invalid price_money"):
                generator.build(write(non_numeric))

            boolean_money = json.loads(json.dumps(base))
            boolean_money["use"][0]["price_money"] = True
            with self.assertRaisesRegex(ValueError, "row 668 has invalid price_money"):
                generator.build(write(boolean_money))

            missing_type_text = json.loads(json.dumps(base))
            del missing_type_text["use"][0]["type_text"]
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded type_text"):
                generator.build(write(missing_type_text))

            blank_type_text = json.loads(json.dumps(base))
            blank_type_text["use"][0]["type_text"] = " "
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded type_text"):
                generator.build(write(blank_type_text))

            no_placeholder = json.loads(json.dumps(base))
            no_placeholder["use"][0]["type_text"] = "restores food"
            with self.assertRaisesRegex(ValueError, "row 668 type_text must retain \\{X\\} placeholder"):
                generator.build(write(no_placeholder))

            missing_flavour = json.loads(json.dumps(base))
            del missing_flavour["use"][0]["flavour"]
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded flavour"):
                generator.build(write(missing_flavour))

            blank_flavour = json.loads(json.dumps(base))
            blank_flavour["use"][0]["flavour"] = " "
            with self.assertRaisesRegex(ValueError, "row 668 has no decoded flavour"):
                generator.build(write(blank_flavour))

            bad_icon_bool = json.loads(json.dumps(base))
            bad_icon_bool["use"][0]["icon"] = True
            with self.assertRaisesRegex(ValueError, "row 668 has invalid icon"):
                generator.build(write(bad_icon_bool))

            bad_icon_float = json.loads(json.dumps(base))
            bad_icon_float["use"][0]["icon"] = -1.5
            with self.assertRaisesRegex(ValueError, "row 668 has invalid icon"):
                generator.build(write(bad_icon_float))

            missing_icon = json.loads(json.dumps(base))
            del missing_icon["use"][0]["icon"]
            with self.assertRaisesRegex(ValueError, "row 668 has invalid icon"):
                generator.build(write(missing_icon))

    def test_numeric_contract_accepts_numbers_and_strings_but_rejects_bool_nonfinite(self):
        self.assertEqual(0.0, generator.numeric(0))
        self.assertEqual(1.0, generator.numeric(1))
        self.assertEqual(1.5, generator.numeric(1.5))
        self.assertEqual(0.0, generator.numeric("+0"))
        self.assertEqual(0.0, generator.numeric("+0.0"))
        self.assertEqual(2.5, generator.numeric("2.5"))
        for bad in (True, False, None, object(), "abc", "nan", "inf", "-inf",
                    "1e999", float("nan"), float("inf"), float("-inf")):
            with self.assertRaises(ValueError):
                generator.numeric(bad)


if __name__ == "__main__":
    unittest.main()
