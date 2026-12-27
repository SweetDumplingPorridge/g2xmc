"""Original naturally lit tissue swatches, one texel per model unit.
Run this script from any working directory. It requires only the standard library.
"""
from pathlib import Path
import struct
import zlib

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/g2xmc/textures/entity"
# Mouth, scab, cadaver skin, rib, rot, sinew, exposed muscle, tooth,
# bruising, bone marrow, bile, spider chitin, tendon, pupil, torn cloth, fat.
PALE = "1f1011 4d2420 b19a79 cab594 747352 701d1d 983429 e7d2a6 65504c b66a51 a48c42 3b312b ca9178 e3ceb0 43534a c29862"
DARK = "140b09 301815 665550 c4b294 37352e 5e1314 8e221c ebd9b3 37282a a44639 b19046 271b1c d9a381 fbe1ab 2c302e 9d724f"


def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))


def texture(elite):
    colours = [bytes.fromhex(c) for c in (DARK if elite else PALE).split()]
    pixels = bytearray()
    for y in range(256):
        pixels.append(0)
        for x in range(256):
            i = (y//64)*4 + x//64
            u, v = x % 64, y % 64
            # Mottling in clumps, interrupted fibres with faded edges, and
            # occasional dark branching veins on the desiccated host skin.
            seed = (u*439 + v*1729 + u*v*113 + i*337) % 61
            patch = ((u+v//4)//2*313 + (v-u//6)//3*67 + i*37) % 43
            shade = seed//3 + patch - 31
            rgb = colours[i]
            if i in (3, 7):
                shade = shade//2 + (11 if u % 4 == 0 else -21 if seed < 6 else 0)
                if patch < 5 and seed < 39:
                    rgb = colours[9]
            elif i in (5, 6, 9, 12):
                grain = (u + v//3 + v//7) % 6
                shade += (26 if grain == 0 else -21 if grain in (2, 3) else 0)
                if seed < 5 and grain == 1:
                    rgb = colours[12]
            elif i in (2, 4, 8, 10, 15):
                if ((u-v//2+v//5) % 9 == 0 or (u+v) % 11 == 1) and seed < 40:
                    rgb = colours[1 if patch < 19 else 9]
                elif patch < 6:
                    rgb = colours[8]
            elif i in (0, 13):
                shade //= 3
            pixels.extend(max(0, min(255, c + shade)) for c in rgb)
            pixels.append(255)
    name = "marrow_elite.png" if elite else "marrow.png"
    header = struct.pack(">IIBBBBB", 256, 256, 8, 6, 0, 0, 0)
    (OUT / name).write_bytes(bytes.fromhex("89504e470d0a1a0a") + chunk(b"IHDR", header)
                             + chunk(b"IDAT", zlib.compress(pixels, 9)) + chunk(b"IEND", b""))


if __name__ == "__main__":
    texture(False)
    texture(True)
