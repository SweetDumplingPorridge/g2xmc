"""Build deterministic 16-swatch UV tables for the jointed infected models.
Use the same texel on shared parts. The emissive pass lights only exposed tissue.
"""
from pathlib import Path
import struct
import zlib

OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/g2xmc/textures/entity"
# ink, shell, steel, bone, hide, tendon, muscle, teeth, ember, ice, acid, orchid, gold, heart, shale, ochre
COLORS = "171723 322834 584858 cdb897 4d4945 6b1626 a52430 f2dec0 ff703d 50ece5 c4ff4c e072ff ffc331 ff333e 353b51 a05830".split()


def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))


def texture(glow):
    pixels = bytearray()
    for y in range(256):
        pixels.append(0)
        for x in range(256):
            i = (y//64)*4 + x//64
            if glow and i not in range(8, 14):
                pixels.extend(bytes(4))
                continue
            u, v = x % 64, y % 64
            # Pixel clusters, diagonal lamellae and short broken striations.
            noise = (u*439 + v*1729 + u*v*113 + i*337) % 61
            cluster = (u//2 * 13 + v//3 * 17) % 23
            shade = noise//3 + cluster - 22
            if 8 <= i <= 13:
                shade = 34 if (v+u//3) % 4 == 0 else shade//2
            elif i in (3, 7, 15):
                shade += 13 if u % 4 == 0 else (-25 if noise < 6 else 0)
            elif i in (5, 6):
                shade += 35 if (u+v//2) % 5 == 0 else -4
            else:
                shade += 23 if (v+u//3) % 6 == 0 else -11 if noise < 8 else 0
            pixels.extend(max(0, min(255, c + shade)) for c in bytes.fromhex(COLORS[i]))
            pixels.append(255)
    name = "rift_glow.png" if glow else "rift.png"
    header = struct.pack(">IIBBBBB", 256, 256, 8, 6, 0, 0, 0)
    (OUT / name).write_bytes(bytes.fromhex("89504e470d0a1a0a") + chunk(b"IHDR", header)
                             + chunk(b"IDAT", zlib.compress(pixels, 9)) + chunk(b"IEND", b""))


if __name__ == "__main__":
    texture(False)
    texture(True)
