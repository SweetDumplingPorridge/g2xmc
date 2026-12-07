"""Regression tests for the workbook catalogue import (no game pak required).

These guard the property issue #7 asked for: a clean checkout must be able to
regenerate catalogue.json from tracked files alone. That means the quality slice
the importer reads must be committed, and the importer must fail loudly when a
row cannot be matched instead of silently dropping it.
"""

import importlib.util
import json
import os
from pathlib import Path
import tempfile
import unittest
import zipfile

REPO = Path(__file__).resolve().parents[3]
IMPORTER = REPO / "tools/gameplay/import_workbook.py"

spec = importlib.util.spec_from_file_location("import_workbook", IMPORTER)
importer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(importer)


class ImportInputsTest(unittest.TestCase):
    def test_default_quality_source_is_committed(self):
        # If this ever points at equipment_decoded.json again, a clean checkout
        # cannot regenerate and issue #7 has regressed.
        self.assertEqual("equipment_quality.json", importer.DEFAULT_DECODED.name)
        self.assertTrue(importer.DEFAULT_DECODED.is_file(),
                        "the 666-row slice must ship with the repo")

    def test_quality_slice_covers_every_equipment_row(self):
        with open(importer.DEFAULT_DECODED, encoding="utf-8") as fh:
            doc = json.load(fh)
        self.assertEqual(666, doc["count"])
        self.assertEqual(666, len(doc["rows"]))

        # The five visible tiers plus the 遗物 one; counts match the pak dump.
        from collections import Counter
        hist = Counter(r["quality_value"] for r in doc["rows"])
        self.assertEqual({0: 186, 1: 64, 2: 67, 3: 107, 4: 93, 5: 149}, dict(hist))

    def test_every_slice_row_has_the_fields_the_importer_reads(self):
        with open(importer.DEFAULT_DECODED, encoding="utf-8") as fh:
            doc = json.load(fh)
        for row in doc["rows"]:
            for key in ("id", "name", "quality_value", "quality_raw"):
                self.assertIn(key, row, f"row {row.get('id')} is missing {key}")
            self.assertIsInstance(row["id"], int)
            self.assertGreater(row["id"], 0)


class ImportMatchingTest(unittest.TestCase):
    """The importer must join workbook rows to the slice by id, not by name."""

    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.decoded = self.root / "quality.json"

    def write_slice(self, rows):
        self.decoded.write_text(json.dumps({
            "count": len(rows),
            "rows": rows,
        }), encoding="utf-8")

    def test_a_mismatched_row_is_reported_not_skipped(self):
        # A one-row slice that does not cover the workbook. Every workbook row is
        # therefore either missing outright or fails the name check -- either way
        # it must show up in problems instead of vanishing.
        self.write_slice([
            {"id": 1, "name": "alpha", "quality_value": 0, "quality_raw": "NE0",
             "slot_path": "Class_1_Equip_1_glove"},
        ])
        import io
        import contextlib
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            _, problems = importer.build(importer.DEFAULT_XLSX, self.decoded)
        self.assertTrue(problems, "an unmatched row must be reported, not skipped")
        # The first workbook row matches id 1 but not its name, so the name check
        # fires; later rows are missing from the slice entirely.
        joined = "\n".join(problems)
        self.assertTrue("decoded says" in joined or "missing from" in joined, joined)

    def test_duplicate_ids_are_rejected(self):
        self.write_slice([
            {"id": 1, "name": "alpha", "quality_value": 0, "quality_raw": "NE0",
             "slot_path": "Class_1_Equip_1_glove"},
            {"id": 1, "name": "alpha again", "quality_value": 0, "quality_raw": "NE0",
             "slot_path": "Class_1_Equip_1_glove"},
        ])
        with self.assertRaises(SystemExit) as raised:
            importer.decode_quality(self.decoded)
        self.assertIn("twice", str(raised.exception))


class WorkbookRelationshipsTest(unittest.TestCase):
    def read_fixture(self, tabs, first_target):
        main_ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        doc_rel_ns = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        package_rel_ns = "http://schemas.openxmlformats.org/package/2006/relationships"
        sheet_tags = "".join(
            f'<sheet name="{name}" sheetId="{i}" r:id="{rel}"/>'
            for i, (name, rel) in enumerate(tabs, start=1)
        )
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "fixture.xlsx"
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr("xl/workbook.xml",
                                 f'<workbook xmlns="{main_ns}" xmlns:r="{doc_rel_ns}">'
                                 f"<sheets>{sheet_tags}</sheets></workbook>")
                archive.writestr("xl/_rels/workbook.xml.rels",
                                 f'<Relationships xmlns="{package_rel_ns}">'
                                 f'<Relationship Id="rId1" Type="{doc_rel_ns}/worksheet" '
                                 f'Target="{first_target}"/>'
                                 f'<Relationship Id="rId2" Type="{doc_rel_ns}/worksheet" '
                                 'Target="/xl/worksheets/sheet2.xml"/></Relationships>')
                for i, value in enumerate(("alpha", "beta"), start=1):
                    archive.writestr(f"xl/worksheets/sheet{i}.xml",
                                     f'<worksheet xmlns="{main_ns}"><sheetData><row>'
                                     f'<c r="A1" t="inlineStr"><is><t>{value}</t></is></c>'
                                     "</row></sheetData></worksheet>")
            return importer.read_workbook(path)

    def test_relationship_ids_are_independent_of_tab_order(self):
        book = self.read_fixture(
            [("Second", "rId2"), ("First", "rId1")], "/xl/worksheets/sheet1.xml")
        self.assertEqual([("Second", [["beta"]]), ("First", [["alpha"]])],
                         list(book.items()))

    def test_relative_and_package_rooted_targets_are_both_supported(self):
        book = self.read_fixture(
            [("First", "rId1"), ("Second", "rId2")], "worksheets/sheet1.xml")
        self.assertEqual([("First", [["alpha"]]), ("Second", [["beta"]])],
                         list(book.items()))


class RealImportTest(unittest.TestCase):
    def test_the_committed_workbook_reimports_identically(self):
        import io
        import contextlib
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            data, problems = importer.build(importer.DEFAULT_XLSX, importer.DEFAULT_DECODED)
        self.assertEqual([], problems)
        self.assertEqual(666, len(data["items"]))
        self.assertEqual(75, len(data["suits"]))
        self.assertEqual(230, sum(1 for i in data["items"] if i["suit"]))
        self.assertEqual(155, sum(len(s["tiers"]) for s in data["suits"]))
        # The two disputed rows survive the round trip and keep the dump's verdict.
        self.assertEqual(2, len(data["disputes"]))
        rows = sorted(d["row"] for d in data["disputes"])
        self.assertEqual([144, 395], rows)
        for dispute in data["disputes"]:
            self.assertEqual(4, dispute["raw_quality"], "both are LV_4_very_good in the dump")

    def test_prices_are_the_midpoint_of_their_range(self):
        import io
        import contextlib
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            data, _ = importer.build(importer.DEFAULT_XLSX, importer.DEFAULT_DECODED)
        for item in data["items"]:
            price = item["price"]
            for key, range_key in (("sell", "sell_range"), ("dismantle", "dismantle_range")):
                window = price[range_key]
                midpoint = (window["low"] + window["high"]) / 2.0
                # The importer rounds to one decimal, so 141.75 becomes 141.8.
                # 0.06 rather than 0.05 keeps the boundary out of float error.
                self.assertAlmostEqual(midpoint, price[key], delta=0.06,
                                       msg=f"{item['id']} {key} is not the range midpoint")


if __name__ == "__main__":
    unittest.main()
