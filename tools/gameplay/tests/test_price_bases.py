"""Regression tests for the formal equipment price base generator (no pak needed)."""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
GENERATOR = REPO / "tools/gameplay/gen_price_bases.py"
spec = importlib.util.spec_from_file_location("gen_price_bases", GENERATOR)
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)


class PriceBasesGeneratorTest(unittest.TestCase):
    def test_committed_resource_matches_decoded_source(self):
        generated = generator.build(generator.DEFAULT_DECODED)
        committed = json.loads(Path(generator.DEFAULT_OUT).read_text(encoding="utf-8"))
        self.assertEqual(committed, generated)
        self.assertEqual(1, generated["schema"])
        tiers = generated["tiers"]
        self.assertEqual(6, len(tiers))
        self.assertEqual(
            [
                "NewEnumerator0", "NewEnumerator3", "NewEnumerator4",
                "NewEnumerator5", "NewEnumerator6", "NewEnumerator7",
            ],
            [tier["quality_enum"] for tier in tiers])
        self.assertEqual([100.0, 130.0, 175.0, 245.0, 355.0, 600.0],
                         [tier["money_base"] for tier in tiers])
        self.assertEqual([60.0, 90.0, 135.0, 180.0, 270.0, 360.0],
                         [tier["bullet_base"] for tier in tiers])
        self.assertEqual(
            [
                "LV_1_bad", "LV_2_nomal", "LV_3_good",
                "LV_4_very_good", "LV_5_epic", "LV_6_forget",
            ],
            [tier["source_id"] for tier in tiers])

        decoded = json.loads(Path(generator.DEFAULT_DECODED).read_text(encoding="utf-8"))
        rows = decoded["table_price_info"]["rows"]
        for tier, row in zip(tiers, rows):
            code = next(v["value"] for v in row.values()
                        if isinstance(v, dict) and v.get("t") == "Byte" and "value" in v)
            bullet = next(v["v"] for k, v in row.items()
                          if isinstance(v, dict) and k.startswith("item_price_bullet"))
            money = next(v["v"] for k, v in row.items()
                         if isinstance(v, dict) and k.startswith("item_price_money"))
            self.assertEqual(code, tier["code"])
            self.assertEqual(float(money), tier["money_base"])
            self.assertEqual(float(bullet), tier["bullet_base"])

    def test_build_rejects_bad_source_tables(self):
        def row(code, enum, money, bullet):
            return {
                "id": str(code + 1),
                "lv": {"t": "Byte", "value": code, "raw": enum, "display_name": f"LV_{code}"},
                "item_price_money_x": {"t": "Float", "v": money},
                "item_price_bullet_x": {"t": "Float", "v": bullet},
            }

        valid_rows = [
            row(0, "NewEnumerator0", 100.0, 60.0),
            row(1, "NewEnumerator3", 130.0, 90.0),
            row(2, "NewEnumerator4", 175.0, 135.0),
            row(3, "NewEnumerator5", 245.0, 180.0),
            row(4, "NewEnumerator6", 355.0, 270.0),
            row(5, "NewEnumerator7", 600.0, 360.0),
        ]
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "affixes.json"

            def write(rows):
                path.write_text(json.dumps({"table_price_info": {"row_count": len(rows), "rows": rows}}),
                                encoding="utf-8")
                return path

            self.assertEqual(6, len(generator.build(write(valid_rows))["tiers"]))

            missing_table = Path(temp) / "missing.json"
            missing_table.write_text(json.dumps({}), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "missing table_price_info"):
                generator.build(missing_table)

            with self.assertRaisesRegex(ValueError, "exactly 6 rows"):
                generator.build(write(valid_rows[:5]))

            bad_code = json.loads(json.dumps(valid_rows))
            bad_code[0]["lv"]["value"] = 9
            with self.assertRaisesRegex(ValueError, "invalid code"):
                generator.build(write(bad_code))

            bad_enum = json.loads(json.dumps(valid_rows))
            bad_enum[0]["lv"]["raw"] = " "
            with self.assertRaisesRegex(ValueError, "no raw quality enum"):
                generator.build(write(bad_enum))

            bad_bullet = json.loads(json.dumps(valid_rows))
            bad_bullet[0]["item_price_bullet_x"]["v"] = 0.0
            with self.assertRaisesRegex(ValueError, "invalid bullet base"):
                generator.build(write(bad_bullet))


if __name__ == "__main__":
    unittest.main()
