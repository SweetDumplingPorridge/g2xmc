"""Cross-check committed catalogue assets and the section boundaries used by Java."""
import json
import unittest
from unittest.mock import patch

from tools.gameplay import generate_items as items


class ItemResourceContractTest(unittest.TestCase):
    def test_committed_assets_and_noncontiguous_use_range(self):
        table = items.check()
        self.assertEqual([row["global_id"] for row in table["items"]], list(range(1, 1517)))
        self.assertEqual("use_1516", table["items"][-1]["id"])
        self.assertEqual(515, sum(row["bullet"] > 0 for row in table["items"]))

    def test_same_count_cannot_hide_wrong_section(self):
        decoded = json.loads(items.DEFAULT_DECODED.read_text(encoding="utf-8"))
        a = decoded["equipment"][0]
        b = decoded["misc"][0]
        a["global_id"], b["global_id"] = b["global_id"], a["global_id"]
        with patch.object(items, "_load_json", return_value=decoded):
            with self.assertRaisesRegex(ValueError, "equipment global_id mismatch"):
                items.build_items()

    def test_stale_pairs_are_rejected_even_with_matching_filenames(self):
        orphan = items.DEFAULT_ITEMS_DIR / "eq_9999.json"
        with patch.object(items.Path, "glob", return_value=[orphan]):
            with self.assertRaisesRegex(ValueError, "stale catalogue resource"):
                items.check()
