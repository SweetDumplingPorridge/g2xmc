"""Regression tests for the formal quality drop weight generator (no game pak required)."""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
GENERATOR = REPO / "tools/gameplay/gen_quality_weights.py"
spec = importlib.util.spec_from_file_location("gen_quality_weights", GENERATOR)
generator = importlib.util.module_from_spec(spec)
spec.loader.exec_module(generator)


class QualityWeightsGeneratorTest(unittest.TestCase):
    def test_committed_resource_matches_decoded_source(self):
        generated = generator.build(generator.DEFAULT_DECODED)
        committed = json.loads(Path(generator.DEFAULT_OUT).read_text(encoding="utf-8"))
        self.assertEqual(committed, generated)
        self.assertEqual(1, generated["schema"])
        weights = generated["weights"]
        self.assertEqual(6, len(weights))
        self.assertEqual(
            ["bad", "normal", "good", "very_good", "epic", "forget"],
            [row["quality"] for row in weights])
        self.assertEqual(list(range(6)), [row["code"] for row in weights])
        self.assertEqual(
            ["LV_1_bad", "LV_2_nomal", "LV_3_good", "LV_4_very_good", "LV_5_epic", "LV_6_forget"],
            [row["source_id"] for row in weights])
        expected = [
            0.36893999576568604, 0.30847999453544617, 0.22924000024795532,
            0.0646200031042099, 0.021539999172091484, 0.007180000189691782]
        self.assertEqual(expected, [row["weight"] for row in weights])
        self.assertAlmostEqual(1.0, sum(row["weight"] for row in weights), places=6)

    def test_build_rejects_bad_rows(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "equipment_affixes.json"

            def write(table):
                path.write_text(json.dumps({"table_loot_LV_random": table}), encoding="utf-8")
                return path

            def row(code, weight, source="Q"):
                return {
                    "id": str(code + 1),
                    "lv": {"t": "Byte", "value": code, "display_name": source},
                    "rate": {"t": "Float", "v": weight},
                }

            valid_rows = [row(code, 1.0 / 6.0) for code in range(6)]
            table = {"row_count": 6, "rows": valid_rows}
            self.assertEqual(6, len(generator.build(write(table))["weights"]))

            with self.assertRaisesRegex(ValueError, "row_count"):
                generator.build(write({"row_count": 5, "rows": valid_rows}))

            wrong_sum = [row(code, 0.1) for code in range(6)]
            with self.assertRaisesRegex(ValueError, "sum to 1"):
                generator.build(write({"row_count": 6, "rows": wrong_sum}))

            bad_code = [row(code, 1.0 / 6.0) for code in range(6)]
            bad_code[-1]["lv"]["value"] = 9
            with self.assertRaisesRegex(ValueError, "out-of-range code"):
                generator.build(write({"row_count": 6, "rows": bad_code}))

            bad_weight = [row(code, 1.0 / 6.0) for code in range(6)]
            bad_weight[0]["rate"]["v"] = "not-a-number"
            with self.assertRaisesRegex(ValueError, "non-numeric weight"):
                generator.build(write({"row_count": 6, "rows": bad_weight}))


if __name__ == "__main__":
    unittest.main()
