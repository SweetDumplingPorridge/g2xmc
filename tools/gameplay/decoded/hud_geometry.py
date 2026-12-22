"""Project a local HUD layout report onto parent-relative numeric geometry only."""

import argparse
import json
import math
from pathlib import Path


def number(value):
    if type(value) not in (int, float) or not math.isfinite(value):
        raise ValueError("expected a finite number")
    return value


def vector(value, size):
    if not isinstance(value, list) or len(value) != size:
        raise ValueError(f"expected a {size}-element vector")
    return [number(component) for component in value]


def widget_geometry(widget):
    depth = widget["depth"]
    if type(depth) is not int or depth < 0:
        raise ValueError("expected a nonnegative widget depth")
    row = {"depth": depth}
    if "anchors" in widget:
        row["anchors"] = {
            kind: vector(widget["anchors"][kind], 2) for kind in ("min", "max")
        }
    if "offsets" in widget:
        row["offsets"] = {
            edge: number(widget["offsets"][edge]) for edge in ("l", "t", "r", "b")
        }
    if "alignment" in widget:
        row["alignment"] = vector(widget["alignment"], 2)
    if "z" in widget:
        row["z"] = number(widget["z"])
    return row


def project(report):
    """Keep groups in input order. Do not copy any input names, labels or IDs."""
    if not isinstance(report, dict) or not report:
        raise ValueError("expected a nonempty object of HUD groups")
    groups = []
    for group in report.values():
        if not isinstance(group, dict) or not isinstance(group.get("widgets"), list):
            raise ValueError("each HUD group must have a widgets list")
        if group["widgets"]:
            groups.append([widget_geometry(widget) for widget in group["widgets"]])
    if not groups:
        raise ValueError("report contains no widget records")
    return {"schema": 1, "coordinates": "parent-relative-slot", "groups": groups}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="local hud_layout.json")
    parser.add_argument("output", type=Path, help="new geometry-only JSON file")
    args = parser.parse_args()
    try:
        with args.input.open(encoding="utf-8-sig") as src:
            result = project(json.load(src))
        payload = json.dumps(result, indent=2, allow_nan=False) + "\n"
        # Validate and serialize before opening a path. Never truncate an existing file.
        with args.output.open("x", encoding="utf-8", newline="\n") as dst:
            dst.write(payload)
    except (OSError, KeyError, TypeError, ValueError, OverflowError) as exc:
        parser.exit(2, f"Cannot export HUD geometry: {exc}\n")


if __name__ == "__main__":
    main()
