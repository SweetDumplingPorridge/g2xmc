"""Tests for tools/gameplay/build_icon_pack.py."""
import base64
import importlib.util
import json
import tempfile
import unittest
import zipfile
from unittest import mock
from pathlib import Path

spec = importlib.util.spec_from_file_location(
    "build_icon_pack", Path(__file__).resolve().parents[1] / "build_icon_pack.py")
mod = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mod)
PNG = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=")


class BuildIconPackTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.icons = self.root / "icons"
        self.icons.mkdir()
        self.output = self.root / "pack.zip"
        (self.icons / "a.png").write_bytes(PNG)
        self.items = [{"id": "eq_0001", "global_id": 1, "name": "测试"}]
        self.mapping = {"1": {"uid": 1, "name": "测试", "png": "a.png"}}

    def run_build(self):
        (self.icons / "icon_map.json").write_text(
            json.dumps(self.mapping, ensure_ascii=False), encoding="utf-8")
        mod.build(self.items, self.icons, self.output)

    def test_builds_pack(self):
        self.run_build()
        with zipfile.ZipFile(self.output) as zf:
            meta = json.loads(zf.read("pack.mcmeta"))["pack"]
            self.assertEqual([88, 0], meta["min_format"])
            self.assertEqual([88, 0], meta["max_format"])
            model = json.loads(zf.read("assets/g2xmc/models/item/eq_0001.json"))
            self.assertEqual("g2xmc:item/local/eq_0001", model["textures"]["layer0"])
            self.assertEqual(PNG, zf.read("assets/g2xmc/textures/item/local/eq_0001.png"))
            direct = json.loads(zf.read("assets/g2xmc/items/eq_0001.json"))["model"]
            self.assertNotIn("tints", direct)
            self.assertEqual("g2xmc:item/eq_0001", direct["model"])

    def test_rejects_invalid_mapping_and_preserves_pack(self):
        self.output.write_bytes(b"old pack")
        (self.root / "outside.png").write_bytes(PNG)
        for name, png in [("wrong", "a.png"), ("测试", "../outside.png")]:
            self.mapping["1"].update(name=name, png=png)
            with self.subTest(png=png), self.assertRaises(ValueError):
                self.run_build()
            self.assertEqual(b"old pack", self.output.read_bytes())

    def test_failed_pack_write_or_replace_does_not_leave_partial_file(self):
        self.output.write_bytes(b"old pack")
        patches = [
            mock.patch.object(zipfile.ZipFile, "writestr", side_effect=OSError("write failed")),
            mock.patch.object(Path, "replace", side_effect=PermissionError("destination is open")),
        ]
        for failure in patches:
            with self.subTest(failure=failure.attribute), failure, self.assertRaises(OSError):
                self.run_build()
            self.assertEqual(b"old pack", self.output.read_bytes())
            self.assertEqual([], list(self.root.glob("*.part")))

    def test_missing_or_swapped_icon_ids_are_rejected(self):
        self.mapping["1"]["uid"] = 2
        with self.assertRaises(ValueError):
            self.run_build()
        self.mapping.clear()
        with self.assertRaises(ValueError):
            self.run_build()
        self.assertFalse(self.output.exists())


if __name__ == "__main__":
    unittest.main()
