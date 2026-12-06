import os, sys, zlib, struct

W = H = 16
OUT = r"D:\G2_Depart_Minecraft_Version\src\main\resources\assets\g2xmc\textures\item"

# These files were redrawn by hand (handoff: tools/assets/source/G2XMC-Pixel-Assets.zip).
# The generator below must never overwrite them; pass --force to regenerate anyway.
HAND_DRAWN = {
    "light_pistol", "pistol_heavy", "shotgun", "smg", "ar", "rf", "lmg", "camera", "revolve",
    "ammo_light", "ammo_scrap", "junk_valuable", "tech_data",
    "field_jacket", "field_pants", "field_boots", "lucky_charm",
}
FORCE = "--force" in sys.argv

def canvas():
    return [[(0, 0, 0, 0) for _ in range(W)] for _ in range(H)]

def rect(c, x0, y0, x1, y1, color):
    for y in range(max(0, y0), min(H, y1 + 1)):
        for x in range(max(0, x0), min(W, x1 + 1)):
            c[y][x] = color

def px(c, x, y, color):
    if 0 <= x < W and 0 <= y < H:
        c[y][x] = color

def outline(c, color=(26, 26, 26, 255)):
    # add outline around opaque pixels
    src = [row[:] for row in c]
    for y in range(H):
        for x in range(W):
            if src[y][x][3] == 0:
                continue
            for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
                nx, ny = x+dx, y+dy
                if 0 <= nx < W and 0 <= ny < H and src[ny][nx][3] == 0:
                    c[ny][nx] = color

def write_png(path, c):
    raw = b""
    for row in c:
        raw += b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row)
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    open(path, "wb").write(png)

DARK = (26, 26, 26, 255)
STEEL = (120, 124, 130, 255)
STEEL_L = (170, 175, 182, 255)
STEEL_D = (74, 78, 84, 255)
BRASS = (200, 160, 60, 255)
BRASS_L = (240, 205, 105, 255)
GOLD = (226, 180, 62, 255)
BLUE = (70, 120, 190, 255)
GREEN = (86, 112, 62, 255)
NAVY = (62, 74, 104, 255)
BROWN = (110, 74, 46, 255)
RED = (176, 62, 62, 255)

def light_pistol():
    c = canvas()
    rect(c, 3, 5, 12, 7, STEEL)      # slide
    rect(c, 3, 5, 12, 5, STEEL_L)    # highlight
    rect(c, 12, 6, 14, 6, STEEL_D)   # muzzle
    rect(c, 5, 8, 8, 11, STEEL_D)    # grip
    rect(c, 5, 11, 8, 11, DARK)
    rect(c, 2, 5, 2, 6, DARK)
    outline(c)
    return c

def pistol_heavy():
    # Heavier silhouette: thicker slide, longer barrel, deeper grip.
    c = canvas()
    rect(c, 2, 4, 13, 7, STEEL)
    rect(c, 2, 4, 13, 4, STEEL_L)
    rect(c, 13, 5, 15, 6, STEEL_D)
    rect(c, 4, 8, 8, 12, STEEL_D)
    rect(c, 4, 12, 8, 12, DARK)
    rect(c, 1, 4, 1, 6, DARK)
    outline(c)
    return c

def shotgun():
    c = canvas()
    rect(c, 1, 6, 13, 7, STEEL)        # long barrel
    rect(c, 1, 6, 13, 6, STEEL_L)
    rect(c, 2, 8, 10, 9, BROWN)        # wooden pump
    rect(c, 9, 8, 13, 11, BROWN)       # stock
    rect(c, 0, 5, 1, 7, DARK)          # muzzle
    outline(c)
    return c

def smg():
    c = canvas()
    rect(c, 3, 5, 11, 7, STEEL)
    rect(c, 3, 5, 11, 5, STEEL_L)
    rect(c, 4, 8, 6, 11, STEEL_D)      # magazine
    rect(c, 7, 8, 9, 10, STEEL_D)      # grip
    rect(c, 11, 6, 14, 6, STEEL_D)
    rect(c, 2, 6, 3, 7, DARK)
    outline(c)
    return c

def ar():
    c = canvas()
    rect(c, 2, 5, 13, 7, STEEL)
    rect(c, 2, 5, 13, 5, STEEL_L)
    rect(c, 13, 6, 15, 6, STEEL_D)
    rect(c, 5, 8, 7, 12, STEEL_D)      # curved mag
    rect(c, 6, 12, 8, 13, STEEL_D)
    rect(c, 9, 8, 11, 11, GREEN)       # furniture
    rect(c, 0, 5, 1, 7, DARK)
    outline(c)
    return c

def rf():
    # Designated marksman rifle: very long barrel + scope.
    c = canvas()
    rect(c, 0, 7, 15, 8, STEEL)
    rect(c, 0, 7, 15, 7, STEEL_L)
    rect(c, 6, 9, 10, 11, BROWN)       # stock/grip
    rect(c, 4, 4, 9, 5, NAVY)          # scope
    rect(c, 5, 3, 8, 3, STEEL_L)
    rect(c, 2, 6, 2, 8, DARK)
    outline(c)
    return c

def lmg():
    c = canvas()
    rect(c, 1, 4, 13, 7, STEEL)
    rect(c, 1, 4, 13, 4, STEEL_L)
    rect(c, 13, 5, 15, 7, STEEL_D)
    rect(c, 5, 8, 8, 13, BRASS)        # belt box
    rect(c, 4, 9, 4, 12, BRASS_L)
    rect(c, 9, 8, 12, 11, STEEL_D)
    rect(c, 0, 4, 1, 7, DARK)
    outline(c)
    return c

def camera():
    # The original "camera" gun row: a boxy摄影 device used as a weapon.
    c = canvas()
    rect(c, 3, 5, 12, 11, STEEL_D)
    rect(c, 4, 6, 7, 10, NAVY)         # lens housing
    rect(c, 5, 7, 6, 9, (150, 200, 255, 255))
    rect(c, 9, 6, 11, 7, STEEL_L)
    rect(c, 7, 4, 9, 4, DARK)          # viewfinder
    outline(c)
    return c

def revolve():
    c = canvas()
    rect(c, 3, 5, 12, 7, STEEL)
    rect(c, 3, 5, 12, 5, STEEL_L)
    # cylinder bulge
    rect(c, 6, 8, 9, 10, STEEL_D)
    rect(c, 7, 9, 8, 9, BRASS)
    rect(c, 4, 8, 6, 11, STEEL_D)      # grip
    rect(c, 12, 6, 14, 6, STEEL_D)
    outline(c)
    return c

def ammo_light():
    c = canvas()
    rect(c, 6, 4, 9, 10, BRASS)
    rect(c, 6, 4, 6, 10, BRASS_L)
    rect(c, 7, 2, 8, 3, BRASS_L)
    rect(c, 5, 11, 10, 12, (150, 110, 40, 255))
    outline(c)
    return c

def ammo_scrap():
    c = canvas()
    rect(c, 3, 8, 7, 11, STEEL_D)
    rect(c, 9, 5, 12, 9, STEEL)
    rect(c, 6, 4, 8, 6, STEEL_L)
    outline(c)
    return c

def ammo_recyclable():
    # Scavenged rounds: two dented brass cases leaning against each other, one
    # with a bent rim, so it reads differently from the stacked material icon.
    c = canvas()
    rect(c, 4, 3, 6, 12, BRASS)
    rect(c, 4, 3, 4, 12, BRASS_L)
    rect(c, 3, 2, 6, 2, BRASS_L)       # rim
    rect(c, 9, 5, 11, 13, (150, 110, 40, 255))
    rect(c, 9, 5, 9, 13, BRASS)
    rect(c, 8, 4, 11, 4, BRASS_L)
    px(c, 7, 12, STEEL_D)              # dent
    px(c, 2, 13, STEEL_D)
    outline(c)
    return c

def junk_valuable():
    c = canvas()
    rect(c, 5, 4, 10, 11, GOLD)
    rect(c, 6, 3, 9, 3, GOLD)
    rect(c, 6, 12, 9, 12, GOLD)
    rect(c, 7, 6, 8, 9, (180, 140, 40, 255))
    outline(c)
    return c

def tech_data():
    c = canvas()
    rect(c, 4, 4, 11, 11, BLUE)
    rect(c, 6, 6, 9, 9, (150, 200, 255, 255))
    for y in (5, 8, 10):
        px(c, 3, y, STEEL_L); px(c, 12, y, STEEL_L)
    outline(c)
    return c

def field_jacket():
    c = canvas()
    rect(c, 4, 3, 11, 12, GREEN)
    rect(c, 6, 3, 9, 4, (60, 80, 44, 255))
    rect(c, 4, 3, 5, 8, (70, 92, 52, 255))
    rect(c, 10, 3, 11, 8, (70, 92, 52, 255))
    rect(c, 7, 6, 8, 11, (60, 80, 44, 255))
    outline(c)
    return c

def field_pants():
    c = canvas()
    rect(c, 4, 3, 11, 6, NAVY)
    rect(c, 4, 6, 7, 13, NAVY)
    rect(c, 8, 6, 11, 13, NAVY)
    rect(c, 4, 3, 11, 3, (80, 92, 124, 255))
    outline(c)
    return c

def field_boots():
    c = canvas()
    rect(c, 3, 8, 6, 13, BROWN)
    rect(c, 3, 12, 7, 13, (86, 56, 34, 255))
    rect(c, 9, 8, 12, 13, BROWN)
    rect(c, 8, 12, 13, 13, (86, 56, 34, 255))
    outline(c)
    return c

def lucky_charm():
    c = canvas()
    rect(c, 6, 5, 9, 10, RED)
    rect(c, 7, 4, 8, 4, RED)
    rect(c, 7, 11, 8, 11, RED)
    rect(c, 5, 6, 5, 9, (200, 90, 90, 255))
    rect(c, 7, 6, 8, 6, (230, 140, 140, 255))
    rect(c, 7, 1, 8, 3, GOLD)
    outline(c)
    return c

icons = {
    "light_pistol": light_pistol,
    "pistol_heavy": pistol_heavy,
    "shotgun": shotgun,
    "smg": smg,
    "ar": ar,
    "rf": rf,
    "lmg": lmg,
    "camera": camera,
    "revolve": revolve,
    "ammo_light": ammo_light,
    "ammo_scrap": ammo_scrap,
    "ammo_recyclable": ammo_recyclable,
    "junk_valuable": junk_valuable,
    "tech_data": tech_data,
    "field_jacket": field_jacket,
    "field_pants": field_pants,
    "field_boots": field_boots,
    "lucky_charm": lucky_charm,
}

os.makedirs(OUT, exist_ok=True)
skipped = 0
for name, fn in icons.items():
    if name in HAND_DRAWN and not FORCE:
        skipped += 1
        continue
    write_png(os.path.join(OUT, name + ".png"), fn())
print("generated", len(icons) - skipped, "icons, skipped", skipped,
      "hand-drawn (use --force to overwrite)")

# ---- block textures ----
BLOCK_OUT = r"D:/G2_Depart_Minecraft_Version/src/main/resources/assets/g2xmc/textures/block"
HAND_DRAWN_BLOCKS = {"marker", "marker_base"}

def marker_texture():
    c = canvas()
    dark = (38, 34, 46, 255)
    edge = (58, 50, 68, 255)
    glow = (150, 90, 190, 255)
    rect(c, 4, 0, 11, 15, dark)
    for y in range(16):
        px(c, 4, y, edge); px(c, 11, y, edge)
    for y in (3, 7, 11):
        rect(c, 6, y, 9, y, glow)
    rect(c, 6, 14, 9, 15, edge)
    return c

def marker_base_texture():
    c = canvas()
    a = (44, 42, 52, 255)
    b = (34, 32, 40, 255)
    rect(c, 0, 0, 15, 15, a)
    # brick pattern
    for y in range(0, 16, 4):
        rect(c, 0, y, 15, y, b)
        offset = 0 if (y // 4) % 2 == 0 else 8
        for x in range(offset, 16, 8):
            rect(c, x, y, x, min(15, y + 3), b)
    return c

os.makedirs(BLOCK_OUT, exist_ok=True)
skipped_blocks = 0
for name, fn in (("marker", marker_texture), ("marker_base", marker_base_texture)):
    if name in HAND_DRAWN_BLOCKS and not FORCE:
        skipped_blocks += 1
        continue
    write_png(os.path.join(BLOCK_OUT, name + ".png"), fn())
print("generated block textures, skipped", skipped_blocks, "hand-drawn")
