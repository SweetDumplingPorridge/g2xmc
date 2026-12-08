"""Budget tests for an untrusted workbook (issue #25, P2).

The importer is pointed at a file a human received from somewhere, so it has to
refuse a zip bomb or a pathological sheet instead of parsing until the machine
gives up. Each test builds a small synthetic fixture that trips exactly one
budget, so the failure is attributable.
"""

import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[3]
IMPORTER = REPO / "tools/gameplay/import_workbook.py"

# Loaded the same way the other tool tests load their module, so this file needs
# no import-path setup and can run under plain `unittest discover`.
spec = importlib.util.spec_from_file_location("import_workbook", IMPORTER)
importer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(importer)

MAIN_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
DOC_REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
PKG_REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"


def make_workbook(path, extra_members=(), sheet_rows=None, sheets=1):
    """Writes a minimal workbook; `sheet_rows` overrides the sheet body."""
    sheet_tags = "".join(
        f'<sheet name="S{i}" sheetId="{i}" r:id="rId{i}"/>' for i in range(1, sheets + 1)
    )
    rel_tags = "".join(
        f'<Relationship Id="rId{i}" Type="{DOC_REL_NS}/worksheet" '
        f'Target="/xl/worksheets/sheet{i}.xml"/>' for i in range(1, sheets + 1)
    )
    row_markup = sheet_rows if sheet_rows is not None else (
        '<row><c r="A1" t="inlineStr"><is><t>value</t></is></c></row>'
    )
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr(
            "xl/workbook.xml",
            f'<workbook xmlns="{MAIN_NS}" xmlns:r="{DOC_REL_NS}">'
            f"<sheets>{sheet_tags}</sheets></workbook>")
        archive.writestr(
            "xl/_rels/workbook.xml.rels",
            f'<Relationships xmlns="{PKG_REL_NS}">{rel_tags}</Relationships>')
        for i in range(1, sheets + 1):
            archive.writestr(
                f"xl/worksheets/sheet{i}.xml",
                f'<worksheet xmlns="{MAIN_NS}"><sheetData>{row_markup}'
                "</sheetData></worksheet>")
        for name, payload in extra_members:
            archive.writestr(name, payload)


class WorkbookBudgetTest(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.path = Path(self._tmp.name) / "fixture.xlsx"

    def assert_budget_error(self, needle):
        with self.assertRaises(importer.WorkbookBudgetError) as caught:
            importer.read_workbook(self.path)
        self.assertIn(needle, str(caught.exception),
                      f"the failure should name the budget, got: {caught.exception}")

    def test_a_normal_small_workbook_still_reads(self):
        # The budgets must not reject a legitimate file, or the fix is worse than
        # the risk it removes.
        make_workbook(self.path)
        self.assertEqual({"S1": [["value"]]}, importer.read_workbook(self.path))

    def test_too_many_zip_members_is_refused(self):
        limit = importer.MAX_MEMBERS
        extra = [(f"junk/{i}.bin", "x") for i in range(limit + 1)]
        make_workbook(self.path, extra_members=extra)
        self.assert_budget_error("zip member count")

    def test_an_oversized_member_is_refused(self):
        # A single part far above any legitimate XML in a spreadsheet.
        big = "A" * (importer.MAX_MEMBER_BYTES + 1)
        make_workbook(self.path, extra_members=[("xl/media/big.bin", big)])
        self.assert_budget_error("member size")

    def test_a_compressed_bomb_is_refused_on_expanded_size(self):
        # Highly compressible data: the zip is small, the expansion is not. This is
        # the shape a naive reader would happily inflate.
        chunk = "0" * (importer.MAX_MEMBER_BYTES - 1024)
        per_sheet = importer.MAX_TOTAL_BYTES // importer.MAX_MEMBER_BYTES
        members = [(f"bomb/{i}.bin", chunk) for i in range(per_sheet + 1)]
        make_workbook(self.path, extra_members=members)
        self.assert_budget_error("expanded size")

    def test_too_many_sheets_is_refused(self):
        make_workbook(self.path, sheets=importer.MAX_SHEETS + 1)
        self.assert_budget_error("sheet count")

    def test_too_many_rows_is_refused(self):
        # The row budget is large, so trip it with a temporarily lowered limit
        # rather than writing 200k rows into a fixture.
        rows = "".join(f'<row><c r="A{i}" t="inlineStr"><is><t>v</t></is></c></row>'
                       for i in range(1, 12))
        make_workbook(self.path, sheet_rows=rows)
        original = importer.MAX_ROWS_PER_SHEET
        importer.MAX_ROWS_PER_SHEET = 10
        try:
            self.assert_budget_error("row budget")
        finally:
            importer.MAX_ROWS_PER_SHEET = original

    def test_too_many_cells_is_refused(self):
        rows = ('<row>' + "".join(
            f'<c r="{chr(65 + i)}1" t="inlineStr"><is><t>v</t></is></c>'
            for i in range(10)) + "</row>")
        make_workbook(self.path, sheet_rows=rows)
        original = importer.MAX_CELLS_PER_SHEET
        importer.MAX_CELLS_PER_SHEET = 5
        try:
            self.assert_budget_error("cell budget")
        finally:
            importer.MAX_CELLS_PER_SHEET = original

    def test_a_shared_string_index_out_of_range_is_reported_not_crashed(self):
        # `shared[int(v.text)]` would raise IndexError deep in the parse; the
        # message should say what is wrong with the file instead.
        sheet = ('<row><c r="A1" t="s"><v>99</v></c></row>')
        make_workbook(self.path, sheet_rows=sheet)
        self.assert_budget_error("shared string")

    # ---- output-side budgets (second review, issue #25) --------------------

    def test_a_far_right_cell_does_not_allocate_a_wide_row(self):
        # This is the case the input cell budget cannot catch: ONE cell, in a
        # column far to the right. Without a width check,
        # `[values.get(i) for i in range(max(values)+1)]` allocates one entry per
        # column up to that index.
        far_right = f"{'A' * 1}{''}"  # placeholder, replaced below
        rows = '<row><c r="XFD1" t="inlineStr"><is><t>v</t></is></c></row>'
        make_workbook(self.path, sheet_rows=rows)
        self.assert_budget_error("columns wide")

    def test_a_cell_beyond_the_column_ceiling_is_refused(self):
        # XFE is one past Excel's own limit, so it is malformed rather than merely
        # large.
        rows = '<row><c r="XFE1" t="inlineStr"><is><t>v</t></is></c></row>'
        make_workbook(self.path, sheet_rows=rows)
        self.assert_budget_error("column index")

    def test_empty_rows_count_toward_the_row_budget(self):
        # The old check used len(rows), which only counts rows that produced
        # values. A sheet of empty rows was walked in full and never counted.
        rows = "<row></row>" * 20
        make_workbook(self.path, sheet_rows=rows)
        original = importer.MAX_ROWS_PER_SHEET
        importer.MAX_ROWS_PER_SHEET = 10
        try:
            self.assert_budget_error("rows traversed")
        finally:
            importer.MAX_ROWS_PER_SHEET = original

    def test_total_cells_are_capped_across_sheets(self):
        # Each sheet is under its own budget; the total is what bounds the
        # workbook.
        rows = "".join(
            f'<row><c r="A{i}" t="inlineStr"><is><t>v</t></is></c></row>'
            for i in range(1, 4))
        make_workbook(self.path, sheet_rows=rows, sheets=3)
        original = importer.MAX_TOTAL_CELLS
        importer.MAX_TOTAL_CELLS = 5
        try:
            self.assert_budget_error("total cell budget")
        finally:
            importer.MAX_TOTAL_CELLS = original

    def test_a_repeated_sheet_target_is_parsed_once(self):
        # Two sheet entries pointing at the same part must not double the work or
        # the stored rows. Built in one pass: appending to an existing zip leaves
        # duplicate members behind, which zipfile warns about.
        with zipfile.ZipFile(self.path, "w", zipfile.ZIP_DEFLATED) as archive:
            archive.writestr(
                "xl/workbook.xml",
                f'<workbook xmlns="{MAIN_NS}" xmlns:r="{DOC_REL_NS}"><sheets>'
                '<sheet name="A" sheetId="1" r:id="rId1"/>'
                '<sheet name="B" sheetId="2" r:id="rId2"/></sheets></workbook>')
            archive.writestr(
                "xl/_rels/workbook.xml.rels",
                f'<Relationships xmlns="{PKG_REL_NS}">'
                f'<Relationship Id="rId1" Type="{DOC_REL_NS}/worksheet" '
                'Target="/xl/worksheets/sheet1.xml"/>'
                f'<Relationship Id="rId2" Type="{DOC_REL_NS}/worksheet" '
                'Target="/xl/worksheets/sheet1.xml"/></Relationships>')
            archive.writestr(
                "xl/worksheets/sheet1.xml",
                f'<worksheet xmlns="{MAIN_NS}"><sheetData><row>'
                '<c r="A1" t="inlineStr"><is><t>once</t></is></c>'
                "</row></sheetData></worksheet>")

        book = importer.read_workbook(self.path)
        # Both names resolve, and both hold the same parsed rows.
        self.assertEqual({"A", "B"}, set(book))
        self.assertEqual(book["A"], book["B"])
        self.assertEqual([["once"]], book["A"])


if __name__ == "__main__":
    unittest.main()
