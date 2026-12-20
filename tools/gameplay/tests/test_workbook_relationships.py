"""Synthetic workbook relationship regressions for import_workbook.py."""

import importlib.util
import tempfile
import unittest
import zipfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[3]
spec = importlib.util.spec_from_file_location(
    "import_workbook", REPO / "tools/gameplay/import_workbook.py")
importer = importlib.util.module_from_spec(spec)
spec.loader.exec_module(importer)

MAIN_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
DOC_REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
PKG_REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"


def worksheet(value):
    return (f'<worksheet xmlns="{MAIN_NS}"><sheetData><row>'
            f'<c r="A1" t="inlineStr"><is><t>{value}</t></is></c>'
            "</row></sheetData></worksheet>")


def relationship(rel_id, target, rel_type="worksheet", mode=None):
    extra = f' TargetMode="{mode}"' if mode else ""
    return (f'<Relationship Id="{rel_id}" Type="{DOC_REL_NS}/{rel_type}" '
            f'Target="{target}"{extra}/>')


class WorkbookRelationshipTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path = Path(tmp.name) / "fixture.xlsx"

    def write_fixture(self, sheet_tags, relationships, members):
        with zipfile.ZipFile(self.path, "w") as archive:
            archive.writestr(
                "xl/workbook.xml",
                f'<workbook xmlns="{MAIN_NS}" xmlns:r="{DOC_REL_NS}">'
                f"<sheets>{sheet_tags}</sheets></workbook>")
            archive.writestr(
                "xl/_rels/workbook.xml.rels",
                f'<Relationships xmlns="{PKG_REL_NS}">{relationships}'
                "</Relationships>")
            for name, payload in members.items():
                archive.writestr(name, payload)

    def read(self):
        return importer.read_workbook(self.path)

    def test_reordered_non_contiguous_relationship_ids(self):
        self.write_fixture(
            '<sheet name="Second" sheetId="1" r:id="rId9"/>'
            '<sheet name="First" sheetId="2" r:id="rId4"/>',
            relationship("rId4", "/xl/worksheets/sheet1.xml")
            + relationship("rId9", "worksheets/sheet2.xml"),
            {"xl/worksheets/sheet1.xml": worksheet("alpha"),
             "xl/worksheets/sheet2.xml": worksheet("beta")})
        self.assertEqual(
            [("Second", [["beta"]]), ("First", [["alpha"]])],
            list(self.read().items()))

    def test_parent_within_package_and_unrelated_external_link(self):
        self.write_fixture(
            '<sheet name="Moved" sheetId="1" r:id="rId9"/>',
            relationship("rId9", "../sheets/tab.xml")
            + relationship("link", "https://example.invalid", "externalLink", "External"),
            {"sheets/tab.xml": worksheet("inside")})
        self.assertEqual({"Moved": [["inside"]]}, self.read())

    def test_duplicate_sheet_name_does_not_overwrite_another_sheet(self):
        self.write_fixture(
            '<sheet name="Same" sheetId="1" r:id="rId1"/>'
            '<sheet name="Same" sheetId="2" r:id="rId2"/>',
            relationship("rId1", "a.xml") + relationship("rId2", "b.xml"),
            {"xl/a.xml": worksheet("a"), "xl/b.xml": worksheet("b")})
        with self.assertRaises(importer.WorkbookRelationshipError):
            self.read()

    def test_external_relationship_is_refused(self):
        self.write_fixture(
            '<sheet name="Ext" sheetId="1" r:id="rId1"/>',
            relationship("rId1", "https://example.invalid/sheet.xml",
                         mode="External"),
            {})
        with self.assertRaises(importer.WorkbookRelationshipError) as raised:
            self.read()
        self.assertIn("external", str(raised.exception).lower())

    def test_targets_cannot_escape_the_package(self):
        for target in ("../../outside.xml", "/../outside.xml",
                       "..\\..\\outside.xml"):
            with self.subTest(target=target):
                self.write_fixture(
                    '<sheet name="Esc" sheetId="1" r:id="rId1"/>',
                    relationship("rId1", target),
                    {"outside.xml": worksheet("leak")})
                with self.assertRaises(importer.WorkbookRelationshipError):
                    self.read()

    def test_missing_relationship_part_names_the_member(self):
        with zipfile.ZipFile(self.path, "w") as archive:
            archive.writestr("xl/workbook.xml", f'<workbook xmlns="{MAIN_NS}"/>')
        with self.assertRaisesRegex(importer.WorkbookRelationshipError, "xl/_rels/workbook.xml.rels"):
            self.read()

    def test_missing_relationship_is_refused(self):
        self.write_fixture(
            '<sheet name="Ghost" sheetId="1" r:id="rId7"/>',
            relationship("rId1", "/xl/worksheets/sheet1.xml"),
            {"xl/worksheets/sheet1.xml": worksheet("unused")})
        with self.assertRaises(importer.WorkbookRelationshipError) as raised:
            self.read()
        self.assertIn("rId7", str(raised.exception))

    def test_relationship_without_target_is_refused(self):
        self.write_fixture(
            '<sheet name="NoTarget" sheetId="1" r:id="rId1"/>',
            f'<Relationship Id="rId1" Type="{DOC_REL_NS}/worksheet"/>',
            {})
        with self.assertRaises(importer.WorkbookRelationshipError):
            self.read()

    def test_missing_sheet_part_is_refused(self):
        self.write_fixture(
            '<sheet name="Missing" sheetId="1" r:id="rId1"/>',
            relationship("rId1", "worksheets/nope.xml"),
            {})
        with self.assertRaises(importer.WorkbookRelationshipError) as raised:
            self.read()
        self.assertIn("nope.xml", str(raised.exception))

    def test_sheet_without_rid_is_refused(self):
        self.write_fixture(
            '<sheet name="NoRel" sheetId="1"/>',
            relationship("rId1", "/xl/worksheets/sheet1.xml"),
            {"xl/worksheets/sheet1.xml": worksheet("alpha")})
        with self.assertRaises(importer.WorkbookRelationshipError):
            self.read()

    def test_non_worksheet_relationship_is_refused(self):
        self.write_fixture(
            '<sheet name="Wrong" sheetId="1" r:id="rId1"/>',
            relationship("rId1", "styles.xml", rel_type="styles"),
            {"xl/styles.xml": worksheet("not a sheet")})
        with self.assertRaises(importer.WorkbookRelationshipError):
            self.read()

    def test_duplicate_relationship_ids_are_refused(self):
        self.write_fixture(
            '<sheet name="Dup" sheetId="1" r:id="rId1"/>',
            relationship("rId1", "worksheets/a.xml")
            + relationship("rId1", "worksheets/b.xml"),
            {"xl/worksheets/a.xml": worksheet("a"),
             "xl/worksheets/b.xml": worksheet("b")})
        with self.assertRaises(importer.WorkbookRelationshipError):
            self.read()


if __name__ == "__main__":
    unittest.main()