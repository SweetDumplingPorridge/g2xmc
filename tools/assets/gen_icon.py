import struct, zlib, math, os
W = H = 128
img = [[(0,0,0,0) for _ in range(W)] for _ in range(H)]

def lerp(a,b,t): return int(a+(b-a)*t)
for y in range(H):
    for x in range(W):
        # radial dark violet background
        dx, dy = (x-64)/64.0, (y-64)/64.0
        d = min(1.0, math.sqrt(dx*dx+dy*dy))
        img[y][x] = (lerp(38,12,d), lerp(30,8,d), lerp(52,18,d), 255)

# obelisk
def rect(x0,y0,x1,y1,c):
    for y in range(max(0,y0), min(H,y1)):
        for x in range(max(0,x0), min(W,x1)):
            img[y][x] = c

rect(52,26,76,104,(34,28,42,255))          # body
rect(52,26,56,104,(58,48,70,255))          # left highlight
rect(72,26,76,104,(20,16,26,255))          # right shade
rect(56,22,72,26,(44,36,56,255))           # top

# glowing sigils
for y in (44,60,76,92):
    rect(60,y,68,y+4,(168,86,214,255))
    rect(60,y,68,y+1,(214,150,240,255))

# base
rect(40,104,88,112,(30,26,36,255))
rect(40,104,88,107,(52,44,64,255))

# glow bloom around sigils (simple additive-ish blend)
for cx in (64,):
    for y in range(30,100):
        for x in range(40,88):
            dx,dy = x-cx, y-64
            d = math.sqrt(dx*dx+dy*dy)
            if 18 < d < 42:
                r,g,b,a = img[y][x][:4]
                k = (42-d)/24.0*0.35
                if k > 0:
                    img[y][x] = (min(255,int(r+160*k)), min(255,int(g+60*k)), min(255,int(b+190*k)), a)

raw = b""
for row in img:
    raw += b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row)
def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag+data) & 0xffffffff)
png = b"\x89PNG\r\n\x1a\n"
png += chunk(b"IHDR", struct.pack(">IIBBBBB", W,H,8,6,0,0,0))
png += chunk(b"IDAT", zlib.compress(raw,9))
png += chunk(b"IEND", b"")
out = r"src\main\resources\assets\g2xmc\icon.png"
os.makedirs(os.path.dirname(out), exist_ok=True)
open(out,"wb").write(png)
print("icon", os.path.getsize(out), "bytes")
