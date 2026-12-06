"""Regression tests for icon export output handling (no game pak required)."""
import csv
import importlib.util
import json
import os
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch


spec = importlib.util.spec_from_file_location(
    "decode_item_icons", Path(__file__).resolve().parents[1] / "decode_item_icons.py")
exporter = importlib.util.module_from_spec(spec)
spec.loader.exec_module(exporter)


class IconExporterOutputTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.source = self.root / "unpacked"
        self.source.mkdir()
        tag = b"PF_B8G8R8A8"
        (self.source / "sample.uexp").write_bytes(
            struct.pack("<4i", 8, 8, 1, len(tag) + 1)
            + tag + b"\0" + bytes([0, 64, 255, 255]) * 64)
        self.tables = self.root / "tables.json"
        self.tables.write_text("{}", encoding="utf-8")
        self.out = self.root / "icons"
        self.out.mkdir()

    def run_export(self, *flags):
        mapping = [{"uid": n, "name": "sample", "cat": "items", "sub": "",
                    "file": "sample"} for n in range(1, 1517)]
        argv = ["decode_item_icons.py", "--tables", str(self.tables), "--out", str(self.out), *flags]
        with patch.object(sys, "argv", argv), patch.object(exporter, "build_mapping", return_value=mapping), \
                patch.object(exporter, "unpack", return_value=str(self.source)), \
                patch.dict(os.environ, {"G2_ICON_ROOT": str(self.source)}):
            self.assertEqual(0, exporter.main())

    def test_full_export_preserves_unrelated_directories_and_files(self):
        handmade = self.out / "handmade" / "keep.txt"
        handmade.parent.mkdir()
        handmade.write_text("keep", encoding="utf-8")
        other = self.out / "items" / "notes.txt"
        other.parent.mkdir()
        other.write_text("notes", encoding="utf-8")
        self.run_export("--pak", "unused.pak", "--repak", "unused")
        self.assertEqual("keep", handmade.read_text(encoding="utf-8"))
        self.assertEqual("notes", other.read_text(encoding="utf-8"))
        self.assertEqual(1516, len(list((self.out / "items").glob("*.png"))))

    def test_skip_png_retains_existing_paths_in_both_indexes(self):
        existing = self.out / "items" / "0001_sample.png"
        existing.parent.mkdir()
        existing.write_bytes(b"do not rewrite")
        self.run_export("--skip-png")
        self.assertEqual(b"do not rewrite", existing.read_bytes())
        index = json.loads((self.out / "icon_map.json").read_text(encoding="utf-8"))
        self.assertEqual("items/0001_sample.png", index["1"]["png"])
        self.assertNotIn("png", index["2"])
        with (self.out / "图标索引.csv").open(encoding="utf-8-sig", newline="") as fh:
            rows = list(csv.DictReader(fh))
        self.assertEqual("items/0001_sample.png", rows[0]["PNG"])
        self.assertEqual("", rows[1]["PNG"])
        self.assertEqual([existing], list(existing.parent.glob("*.png")))
