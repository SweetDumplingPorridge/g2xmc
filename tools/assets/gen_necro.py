import os, zlib, struct, random

W = H = 64
OUT = r"D:/G2_Depart_Minecraft_Version/src/main/resources/assets/g2xmc/textures/entity"
os.makedirs(OUT, exist_ok=True)

SKIN = (146, 156, 138, 255)
SKIN_D = (120, 130, 114, 255)
CLOTH = (58, 62, 70, 255)
CLOTH_D = (44, 47, 54, 255)
BONE = (198, 198, 186, 255)
EYE = (176, 74, 196, 255)
BLOOD = (92, 40, 44, 255)

c = [[SKIN for _ in range(W)] for _ in range(H)]
random.seed(7)

def rect(x0, y0, x1, y1, color):
    for y in range(max(0, y0), min(H, y1 + 1)):
        for x in range(max(0, x0), min(W, x1 + 1)):
            c[y][x] = color

# torn clothing on torso / legs regions (standard 64x64 skin layout)
rect(20, 20, 27, 31, CLOTH)
rect(32, 20, 39, 31, CLOTH_D)
rect(4, 20, 11, 31, CLOTH)
rect(20, 20, 27, 22, CLOTH_D)
# exposed ribs
for y in (24, 26, 28):
    rect(22, y, 25, y, BONE)
# blood stains
rect(24, 30, 26, 31, BLOOD)
rect(6, 27, 8, 29, BLOOD)

# face: eyes and mouth (face area is x 8..15, y 8..15)
rect(10, 11, 10, 12, EYE)
rect(13, 11, 13, 12, EYE)
rect(10, 14, 13, 14, BLOOD)
rect(9, 10, 14, 10, SKIN_D)

# speckle the skin so it does not look flat
for _ in range(600):
    x = random.randrange(W)
    y = random.randrange(H)
    c[y][x] = SKIN_D if random.random() < 0.5 else SKIN

# arms slightly darker
rect(44, 20, 47, 31, SKIN_D)
rect(36, 52, 39, 63, SKIN_D)

raw = b""
for row in c:
    raw += b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row)

def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)

png = b"\x89PNG\r\n\x1a\n"
png += chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0))
png += chunk(b"IDAT", zlib.compress(raw, 9))
png += chunk(b"IEND", b"")
open(os.path.join(OUT, "necromorph.png"), "wb").write(png)
print("necromorph texture written", W, H)

# growth layer texture (bone spikes)
GW = GH = 16
g = [[(0, 0, 0, 0) for _ in range(GW)] for _ in range(GH)]
BONE_L = (214, 210, 190, 255)
BONE_D = (150, 146, 128, 255)
DARK = (60, 58, 52, 255)
for y in range(GH):
    for x in range(GW):
        if x < 14 and y < 14:
            g[y][x] = BONE_L if (x + y) % 5 else BONE_D
for x in range(GW):
    g[0][x] = DARK if x < 14 else (0, 0, 0, 0)
    g[13][x] = DARK if x < 14 else (0, 0, 0, 0)
for y in range(GH):
    g[y][0] = DARK if y < 14 else (0, 0, 0, 0)
    g[y][13] = DARK if y < 14 else (0, 0, 0, 0)
raw = b""
for row in g:
    raw += b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row)
png = b"\x89PNG\r\n\x1a\n"
png += chunk(b"IHDR", struct.pack(">IIBBBBB", GW, GH, 8, 6, 0, 0, 0))
png += chunk(b"IDAT", zlib.compress(raw, 9))
png += chunk(b"IEND", b"")
open(os.path.join(OUT, "necromorph_growth.png"), "wb").write(png)
print("growth texture written")

# arm tentacle texture 16x32: raw flesh with bone tips
AW, AH = 16, 32
a = [[(0, 0, 0, 0) for _ in range(AW)] for _ in range(AH)]
FLESH = (150, 92, 92, 255)
FLESH_D = (108, 62, 66, 255)
BONE_L = (216, 212, 194, 255)
DARK = (42, 34, 36, 255)
for y in range(AH):
    for x in range(AW):
        if x < 14:
            a[y][x] = FLESH if ((x * 3 + y) % 7) else FLESH_D
for y in range(22, 32):
    for x in range(14):
        a[y][x] = BONE_L if ((x + y) % 3) else (190, 186, 168, 255)
for y in range(AH):
    a[y][0] = DARK if y < AH else 0
    a[y][13] = DARK if y < AH else 0
raw = b""
for row in a:
    raw += b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row)
png = b"\x89PNG\r\n\x1a\n"
png += chunk(b"IHDR", struct.pack(">IIBBBBB", AW, AH, 8, 6, 0, 0, 0))
png += chunk(b"IDAT", zlib.compress(raw, 9))
png += chunk(b"IEND", b"")
open(os.path.join(OUT, "necromorph_arm.png"), "wb").write(png)
print("arm texture written")
