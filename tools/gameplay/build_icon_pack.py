#!/usr/bin/env python3
"""Build the optional 26.2 dev pack from a local, user-supplied icon map."""
import json
import re
import sys
import zipfile
from pathlib import Path
from tempfile import NamedTemporaryFile

ROOT = Path(__file__).resolve().parents[2]
ITEMS = ROOT / "src/main/resources/data/g2xmc/gameplay/items.json"
OUTPUT = ROOT / "run/client/resourcepacks/g2xmc-local-icons.zip"


def build(items, icons: Path, output: Path) -> Path:
    base = icons.resolve(strict=True)
    mapping = json.loads((base / "icon_map.json").read_text(encoding="utf-8"))
    if not items or not isinstance(mapping, dict) or len(mapping) != len(items):
        raise ValueError("expected one local icon for every catalogue item")
    entries, seen = {}, set()
    for row in items:
        iid, gid = row["id"], row["global_id"]
        if not re.fullmatch(r"[a-z0-9_]+", iid) or iid in entries:
            raise ValueError(f"invalid or duplicate item id: {iid!r}")
        entry = mapping.get(str(gid))
        if type(gid) is not int or gid in seen or not isinstance(entry, dict):
            raise ValueError(f"missing or duplicate global id: {gid!r}")
        if type(entry.get("uid")) is not int or entry["uid"] != gid or entry.get("name") != row["name"]:
            raise ValueError(f"icon identity mismatch for {iid}")
        relative = Path(entry["png"])
        src = (base / relative).resolve()
        if relative.anchor or not src.is_relative_to(base) or src.suffix.lower() != ".png":
            raise ValueError(f"invalid icon path for {iid}")
        raw = src.read_bytes()
        if not raw.startswith(b"\x89PNG\r\n\x1a\n") or raw[12:16] != b"IHDR" or raw[-8:-4] != b"IEND":
            raise ValueError(f"invalid PNG for {iid}")
        seen.add(gid)
        entries[iid] = raw

    meta = {"pack": {"description": "G2xMC local development icons",
                     "min_format": [88, 0], "max_format": [88, 0]}}
    output.parent.mkdir(parents=True, exist_ok=True)
    tmp_path = None
    try:
        with NamedTemporaryFile(dir=output.parent, suffix=".part", delete=False) as tmp:
            tmp_path = Path(tmp.name)
            with zipfile.ZipFile(tmp, "w") as archive:
                archive.writestr(zipfile.ZipInfo("pack.mcmeta"), json.dumps(meta))
                for iid, raw in sorted(entries.items()):
                    # Local full-colour artwork must not inherit the catalogue's template dyes.
                    direct = {"model": {"type": "minecraft:model", "model": f"g2xmc:item/{iid}"}}
                    archive.writestr(zipfile.ZipInfo(f"assets/g2xmc/items/{iid}.json"), json.dumps(direct))
                    model = {"parent": "minecraft:item/generated",
                             "textures": {"layer0": f"g2xmc:item/local/{iid}"}}
                    archive.writestr(zipfile.ZipInfo(f"assets/g2xmc/models/item/{iid}.json"), json.dumps(model))
                    archive.writestr(zipfile.ZipInfo(f"assets/g2xmc/textures/item/local/{iid}.png"), raw)
        tmp_path.replace(output)
    finally:
        if tmp_path is not None:
            tmp_path.unlink(missing_ok=True)
    return output


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("usage: python tools/gameplay/build_icon_pack.py <icons-dir>")
    catalogue = json.loads(ITEMS.read_text(encoding="utf-8"))["items"]
    print(build(catalogue, Path(sys.argv[1]), OUTPUT))
