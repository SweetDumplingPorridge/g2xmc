"""Check the shipped inventory assets against catalogue identities, including repeated names."""
import hashlib
import json
import struct
import unittest
from pathlib import Path

RES = Path(__file__).resolve().parents[3] / "src/main/resources"
ASSETS = RES / "assets/g2xmc"


class CatalogueIconTest(unittest.TestCase):
    def test_icons(self):
        def read(path):
            return json.loads(path.read_text(encoding="utf-8"))

        potions, parts, scrolls, gloves = set(), set(), set(), set()
        items = read(RES / "data/g2xmc/gameplay/items.json")["items"]
        for row in items:
            uid, key = row["global_id"], row["id"]
            if not (uid <= 6 or 1247 <= uid <= 1292 or row["section"] == "upgrade_mods"):
                continue
            definition = read(ASSETS / "items" / (key + ".json"))["model"]
            self.assertEqual("g2xmc:item/" + key, definition["model"])
            model = read(ASSETS / "models/item" / (key + ".json"))
            if uid <= 6:
                self.assertNotIn("tints", definition)
                self.assertEqual("g2xmc:item/catalogue/" + key, model["textures"]["layer0"])
                gloves.add(key)
                continue
            tint, = definition["tints"]
            self.assertEqual("minecraft:constant", tint["type"])
            self.assertTrue(0 < tint["value"] <= 0xffffff)
            if row["section"] == "misc":
                self.assertIn("药剂", row["name"])
                self.assertEqual("minecraft:item/potion", model["parent"])
                potions.add(uid)
            elif "附魔卷轴" in row["name"]:
                size = "small" if "低阶" in row["name"] else "large"
                self.assertEqual("g2xmc:item/catalogue/scroll_" + size, model["textures"]["layer0"])
                scrolls.add((size, tint["value"]))
            else:
                self.assertIn("强化部件", row["name"])
                self.assertEqual("minecraft:item/netherite_upgrade_smithing_template", model["parent"])
                parts.add(uid)
        self.assertEqual((46, 38, 8, 6), tuple(map(len, (potions, parts, scrolls, gloves))))
        for name in gloves | {"scroll_small", "scroll_large"}:
            png = (ASSETS / "textures/item/catalogue" / (name + ".png")).read_bytes()
            self.assertEqual((64, 64, 8, 6), struct.unpack(">IIBB", png[16:26]), name)

    def test_full_catalogue_texture_contract(self):
        from PIL import Image

        catalogue = json.loads((RES / "data/g2xmc/gameplay/items.json").read_text(encoding="utf-8"))
        directory = ASSETS / "textures/item/catalogue"
        expected = {"scroll_large", "scroll_small"}
        for row in catalogue["items"]:
            uid, key = row["global_id"], row["id"]
            if row["section"] == "upgrade_mods" or 1247 <= uid <= 1292:
                continue  # The shared-template contract is tested above.
            definition = json.loads((ASSETS / "items" / f"{key}.json").read_text(encoding="utf-8"))
            self.assertEqual({"type": "minecraft:model", "model": f"g2xmc:item/{key}"}, definition["model"])
            model = json.loads((ASSETS / "models/item" / f"{key}.json").read_text(encoding="utf-8"))
            self.assertEqual("minecraft:item/generated", model["parent"], key)
            self.assertEqual({"layer0": f"g2xmc:item/catalogue/{key}"}, model["textures"], key)
            expected.add(key)
        self.assertEqual(1396, len(expected))
        self.assertEqual(expected, {path.stem for path in directory.glob("*.png")})

        seen = {}
        for key in sorted(expected):
            with Image.open(directory / f"{key}.png") as sprite:
                self.assertEqual(("PNG", "RGBA", (64, 64)), (sprite.format, sprite.mode, sprite.size), key)
                alpha = sprite.getchannel("A")
                self.assertEqual((0, 255), alpha.getextrema(), key)
                x0, y0, x1, y1 = alpha.getbbox()
                self.assertTrue(x0 > 0 and y0 > 0 and x1 < 64 and y1 < 64, key)
                self.assertGreaterEqual(max(x1 - x0, y1 - y0), 48, key)
                digest = hashlib.sha256(sprite.tobytes()).digest()
                self.assertNotIn(digest, seen, f"{key} duplicates {seen.get(digest)}")
                seen[digest] = key
