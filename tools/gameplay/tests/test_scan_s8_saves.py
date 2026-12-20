"""Tests for the read-only S08 save scanner using synthetic GVAS property frames."""
import importlib.util
import struct
import tempfile
import unittest
from pathlib import Path


REPO = Path(__file__).resolve().parents[3]
SCANNER = REPO / "tools/gameplay/scan_s8_saves.py"
spec = importlib.util.spec_from_file_location("scan_s8_saves", SCANNER)
scanner = importlib.util.module_from_spec(spec)
spec.loader.exec_module(scanner)


def property_bytes(name, value, *, has_guid=0, array_index=0, type_bytes=b"IntProperty\x00"):
    out = bytearray(b"\x00\x00" + name.encode("ascii") + b"\x00")
    out += struct.pack("<i", len(type_bytes)) + type_bytes
    out += struct.pack("<i", 4) + struct.pack("<i", array_index)
    out += bytes([has_guid]) + struct.pack("<i", value)
    return bytes(out) + b"TRAILER\x00\x00"


class S08SaveScannerTest(unittest.TestCase):
    def test_scans_properties_and_rejects_non_plain_frames(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "nested").mkdir()
            (root / "nested" / "GG_save_D_0.sav").write_bytes(
                b"GVAS" + property_bytes("S8_kill_count_AYA", 4)
                + property_bytes("S8_kill_count_MMJ", 1, has_guid=1))
            (root / "GG_save_D_1.sav").write_bytes(
                property_bytes("S8_kill_count_AYA", 8)
                + property_bytes("S8_kill_count_RES", 5, array_index=1)
                + property_bytes("S8_kill_count_NUE", 7, type_bytes=b"Int64Property\x00"))
            (root / "other_save.sav").write_bytes(
                property_bytes("S8_kill_count_NUE", 5))
            (root / "ignored.txt").write_bytes(
                property_bytes("S8_kill_count_AYA", 99))

            result = scanner.scan(str(root))
            self.assertEqual(3, result["total_sav"])
            self.assertEqual(2, result["gg_save_d_files"])
            self.assertEqual(2, result["gg_save_d_with_s8"])
            self.assertEqual(1, len(result["other_s8_files"]))
            self.assertTrue(result["other_s8_files"][0].endswith("other_save.sav"))
            self.assertEqual({"AYA": 2, "NUE": 1}, result["field_counts_by_character"])
            self.assertEqual(
                {"AYA:4": 1, "AYA:8": 1, "NUE:5": 1},
                result["value_counts"])

    def test_decode_rejects_truncated_and_wrong_type_frames(self):
        good = property_bytes("S8_kill_count_AYA", 4)
        match = scanner.NAME_RE.search(good)
        self.assertEqual(4, scanner.decode_value(good, match))
        self.assertIsNone(scanner.decode_value(good[:match.end() + 20], match))
        bad = property_bytes("S8_kill_count_AYA", 4, type_bytes=b"BoolProperty\x00")
        self.assertIsNone(scanner.decode_value(bad, scanner.NAME_RE.search(bad)))


if __name__ == "__main__":
    unittest.main()
