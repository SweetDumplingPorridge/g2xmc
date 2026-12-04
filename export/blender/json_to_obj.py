"""Convert the exported Minecraft model JSON into Wavefront .obj files.

Vanilla mob models are built in code (LayerDefinition), not shipped as model
files, so the JSON dumped by G2ModelExporter is the authoritative source.

Usage:  python json_to_obj.py            # converts every *.json in this folder
Units:  Minecraft model units (1 = 1/16 block). Y is flipped so the model is
        upright in Blender/OBJ space.
"""
import glob
import json
import math
import os

FACES = [
    (0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1),
    (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3),
]


def rotate(v, rot):
    x, y, z = v
    rx, ry, rz = rot
    # Minecraft applies Z, then Y, then X.
    if rz:
        c, s = math.cos(rz), math.sin(rz)
        x, y = x * c - y * s, x * s + y * c
    if ry:
        c, s = math.cos(ry), math.sin(ry)
        x, z = x * c + z * s, -x * s + z * c
    if rx:
        c, s = math.cos(rx), math.sin(rx)
        y, z = y * c - z * s, y * s + z * c
    return x, y, z


def convert(path):
    data = json.load(open(path, encoding="utf-8"))
    name = data["model"]
    out = [f"# {name} exported from Minecraft 26.2 baked model data",
           "# units: 1 = 1/16 block, Y up"]
    base = 1
    for part in data["parts"]:
        if not part["cubes"]:
            continue
        out.append(f"g {part['name']}")
        px, py, pz = part["pivot"]
        rot = part["rot"]
        for cube in part["cubes"]:
            x0, y0, z0, x1, y1, z1 = cube
            corners = [
                (x0, y0, z0), (x1, y0, z0), (x0, y0, z1), (x1, y0, z1),
                (x0, y1, z0), (x1, y1, z0), (x0, y1, z1), (x1, y1, z1),
            ]
            for c in corners:
                rx, ry, rz = rotate(c, rot)
                # Translate by pivot, scale to blocks, flip Y for Blender.
                vx = (rx + px) / 16.0
                vy = -(ry + py) / 16.0
                vz = (rz + pz) / 16.0
                out.append(f"v {vx:.5f} {vy:.5f} {vz:.5f}")
            for f in FACES:
                out.append("f " + " ".join(str(base + i) for i in f))
            base += 8
    obj_path = os.path.join(os.path.dirname(path), name + ".obj")
    open(obj_path, "w", encoding="utf-8").write("\n".join(out) + "\n")
    print("wrote", obj_path)


for f in sorted(glob.glob(os.path.join(os.path.dirname(__file__), "*.json"))):
    convert(f)
