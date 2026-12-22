"""CLI regressions with synthetic inputs; never use a reference-game asset."""

import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


TOOLS = Path(__file__).resolve().parents[1]
HUD = TOOLS / "gameplay" / "decoded" / "hud_geometry.py"


def command(script, *args):
    return subprocess.run(
        [sys.executable, str(script), *map(str, args)],
        capture_output=True,
        text=True,
        timeout=15,
    )


class HudTest(unittest.TestCase):
    def test_projection_drops_all_source_strings_and_preserves_numeric_fields(self):
        marker = "synthetic-secret-for-this-test"
        report = {
            marker: {"widgets": [
                {"depth": 0, "path": marker, "text": marker},
                {"depth": 1, "name": marker, "cls": marker,
                 "text_key": marker, "text_display": marker,
                 "anchors": {"min": [0.25, 0], "max": [0.75, 1], "note": marker},
                 "offsets": {"l": -12, "t": 4, "r": 24, "b": 32, "extra": marker},
                 "alignment": [0.5, 0], "z": 3, "abs": {"x": 123}},
            ], "unexpected": marker},
            "empty": {"widgets": []},
        }
        with tempfile.TemporaryDirectory() as temp:
            src, dst = Path(temp) / "raw.json", Path(temp) / "geometry.json"
            src.write_text(json.dumps(report), encoding="utf-8")
            result = command(HUD, src, dst)
            self.assertEqual(result.returncode, 0, result.stderr)
            output = dst.read_text(encoding="utf-8")
        self.assertNotIn(marker, output)
        for key in ('"text"', '"text_key"', '"text_display"', '"abs"'):
            self.assertNotIn(key, output)
        self.assertEqual(json.loads(output), {
            "schema": 1,
            "coordinates": "parent-relative-slot",
            "groups": [[{"depth": 0}, {"depth": 1,
                        "anchors": {"min": [0.25, 0], "max": [0.75, 1]},
                        "offsets": {"l": -12, "t": 4, "r": 24, "b": 32},
                        "alignment": [0.5, 0], "z": 3}]],
        })

    def test_invalid_field_does_not_create_output_and_existing_file_is_not_touched(self):
        with tempfile.TemporaryDirectory() as temp:
            src, dst = Path(temp) / "raw.json", Path(temp) / "geometry.json"
            src.write_text('{"widget":{"widgets":[{"depth":0,"z":"not numeric"}]}}',
                           encoding="utf-8")
            self.assertEqual(command(HUD, src, dst).returncode, 2)
            self.assertFalse(dst.exists())
            src.write_text('{"widget":{"widgets":[{"depth":0}]}}', encoding="utf-8")
            dst.write_text("keep me", encoding="utf-8")
            self.assertEqual(command(HUD, src, dst).returncode, 2)
            self.assertEqual(dst.read_text(encoding="utf-8"), "keep me")


class IconTest(unittest.TestCase):
    def test_standalone_helpers_on_synthetic_sprite(self):
        try:
            from PIL import Image, ImageDraw
        except ImportError:
            self.skipTest("Pillow required for the standalone icon helpers")
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            src, plate = root / "box.png", root / "plate.png"
            guide, out = root / "guide.png", root / "output.png"
            img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
            ImageDraw.Draw(img).rectangle((12, 6, 20, 23), fill=(244, 220, 30, 255))
            img.save(src)
            prep = command(TOOLS / "icons" / "prep_reference.py", src, "--work", 64,
                           "--out-plate", plate, "--out-sprite16", guide)
            self.assertEqual(prep.returncode, 0, prep.stderr)
            with Image.open(plate) as img:
                self.assertEqual(img.size, (64, 64))
                self.assertEqual(img.getpixel((0, 0)), (128, 128, 128, 255))
            with Image.open(guide) as img:
                self.assertEqual(img.size, (16, 16))
                self.assertEqual(img.getpixel((0, 0))[3], 0)
                self.assertEqual(img.getpixel((8, 8))[3], 255)
            post = command(TOOLS / "icons" / "postprocess.py", plate, out, "--colours", 8)
            self.assertEqual(post.returncode, 0, post.stderr)
            with Image.open(out) as img:
                self.assertEqual(img.size, (16, 16))
                alpha = img.getchannel("A")
                hist = alpha.histogram()
                self.assertGreater(hist[0], 0)
                self.assertGreater(hist[255], 0)
                self.assertEqual(sum(hist[1:255]), 0)
