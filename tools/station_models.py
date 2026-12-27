"""Generate camp models from vanilla materials. Coordinates are in sixteenths, front = north."""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/g2xmc"
PALETTE = dict(iron="iron_block", zinc="polished_andesite", gray="smooth_stone",
               dark="polished_deepslate", ink="black_concrete", rubber="gray_concrete",
               brass="gold_block", gold="yellow_concrete", red="red_concrete", ivory="quartz_block_side",
               wood="stripped_spruce_log", oak="oak_planks", teal="oxidized_copper", blue="blue_concrete",
               navy="cyan_terracotta", mint="sea_lantern", cyan="light_blue_concrete", paper="white_wool",
               gem="amethyst_block", ruby="magenta_concrete", plum="purple_concrete", neon="ochre_froglight_side",
               green="green_terracotta", cable="black_wool", copper="copper_block")
parts = []


def box(material, x, y, z, w, h, d):
    end = [round(a + b, 3) for a, b in zip((x, y, z), (w, h, d))]
    assert min(x, y, z) >= 0 and max(end) <= 16 and min(w, h, d) > 0
    faces = {side: {"texture": "#" + material} for side in "north east south west up down".split()}
    parts.append({"from": [x, y, z], "to": end, "faces": faces})


def export(name, surface):
    dest = ASSETS / "models/block" / (name + ".json")
    materials = sorted({e["faces"]["north"]["texture"][1:] for e in parts})
    textures = {m: "minecraft:block/" + PALETTE[m] for m in materials}
    textures["particle"] = textures[surface]
    data = {"parent": "minecraft:block/block", "textures": textures}
    elements = ",\n".join("    " + json.dumps(p, separators=(",", ":")) for p in parts)
    dest.write_text(json.dumps(data, indent=2)[:-2] + ',\n  "elements": [\n' + elements + '\n  ]\n}\n',
                    encoding="utf8", newline="\n")
    variants = {"facing=" + facing: {"model": "g2xmc:block/" + name, "y": i * 90}
                for i, facing in enumerate(["north", "east", "south", "west"])}
    (ASSETS / "blockstates" / (name + ".json")).write_text(
        json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf8", newline="\n")
    parts.clear()


def table():
    for x in (1, 13):
        for z in (2, 12):
            box("wood", x, 0, z, 2, 8, 2)
    box("wood", 1, 1, 4, 14, 1, 8)
    box("oak", 0, 8, 1, 16, 1.5, 14)


def display(x, y, z, w, h, glow):
    box("rubber", x, y, z, w, h, 1)
    box("ink", x+.5, y+.5, z-.1, w-1, h-1, .1)
    for i, length in enumerate([.6, .9, .35]):
        box(glow, x+1, y+h-1.5-i*.8, z-.2, (w-2)*length, .35, .1)


# Field radio, keyboard, handset and telescoping aerial.
box("dark", .5, 0, .5, 15, 2, 15)
box("green", 1, 2, 2, 14, 6, 12)
box("rubber", 0, 8, 0, 16, 1, 16)
display(1, 9, 11, 10, 7, "mint")
box("ink", 1, 9, 2, 10, .5, 4)
for i in range(3):
    box("zinc", 2, 9.5, 2.5+i, 8, .25, .6)
box("cable", 12, 9, 2, 2, 1, 7)
box("iron", 13, 9, 12, .75, 7, .75)
for i in range(3):
    box("ink", 3, 3+i*1.5, 1.8, 6, .65, .2)
box("mint", 11, 5, 1.75, 2, 1, .25)
export("camp_terminal", "green")

# Reinforced cargo trunk and clasps.
box("zinc", 3, .4, 2.5, 10, 6.6, 11)
box("ink", 3, 7, 2.4, 10, .5, 11.2)
box("gray", 3, 7.5, 2.5, 10, 2, 11)
for x in (0, 13):
    box("dark", x, 0, 2, 3, 10, 12)
    for i in (1, 4, 7):
        box("gold", x, i, 1.875, 3, 1, .125)
        box("gold", x, 10, i+2, 3, .125, 1.25)
for x in (4, 10):
    box("iron", x, 5.5, 2, 2, 3, .5)
    box("ink", x+.5, 6, 1.9, 1, 1, .1)
box("rubber", 6, 3, 1.9, 4, 1.2, 1)
export("warehouse", "gray")

# Repair shop with vise, pegboard, blue shelf, red tool drawers.
table()
box("red", 3, 2, 2, 5, 5, 10)
box("blue", 8, 2, 3, 5, 2, 10)
for y in (3, 4.5, 6):
    box("iron", 3.5, y, 1.7, 4, .4, .3)
box("wood", 0, 9.5, 13, 16, 6.5, 2)
box("ivory", 1, 10, 12.8, 14, 5.5, .2)
for x, c in ((3, "red"), (6, "blue"), (11, "rubber")):
    box(c, x, 11, 12, .7, 3, .8)
    box("zinc", x-.7, 14, 12, 2, .7, .8)
box("blue", 11, 9.5, 2, 4, 2.5, 5)
box("iron", 10, 10.5, 4, 6, .8, 1)
export("armor_bench", "wood")

# Reforging bench with laptop, parts tray, hammer and anvil.
table()
display(1, 10, 10, 7, 4, "gold")
box("zinc", 1, 9.5, 6, 7, .5, 5)
box("rubber", 2, 10, 6.5, 5, .2, 2.5)
box("copper", 9, 9.5, 9, 6, 2, 5)
box("dark", 10, 11.5, 10, 4, .3, 3)
box("dark", 7, 9.5, 1, 7, 1, 5)
box("zinc", 8, 10.5, 2, 5, 2, 3)
box("dark", 5, 12.5, 1, 10, 1.5, 5)
box("wood", 2.5, 9.5, 3, 3.5, .7, 1)
box("iron", 1, 9.5, 2, 1.5, 1.6, 3)
export("weapon_bench", "wood")

# Notice board with a brass rail, pinned briefs and magnetic disk.
for x in (1, 13):
    box("wood", x, 1, 8, 2, 4, 2)
    box("dark", x, 0, 4, 2, 1, 9)
box("wood", 0, 5, 7, 16, 11, 3)
box("rubber", 1, 6, 6.5, 14, 9, .5)
box("brass", 1, 15, 6, 14, .7, 1)
for x, y, c in ((2, 8, "paper"), (6, 7, "ivory")):
    box(c, x, y, 6, 3.5, 6, .5)
    box("red", x+1, y+5, 5.5, .75, .75, .5)
    for k in (1, 2, 3):
        box("zinc", x+.5, y+k, 5.85, 2.5, .3, .15)
box("ink", 10, 9, 6, 4, 4, .5)
box("iron", 11, 11, 5.9, 2, 2, .1)
box("red", 11, 9.5, 5.9, 2, .5, .1)
export("commission_board", "wood")

# Suspended violet crystal and brass socket.
box("dark", 3, 0, 3, 10, 1, 10)
box("brass", 4, 1, 4, 8, .75, 8)
for y, w, c in ((3, 1, "plum"), (4, 3, "plum"), (5, 5, "plum"), (6, 7, "ruby"),
                (8, 9, "ruby"), (10, 7, "gem"), (12, 5, "gem"), (13, 3, "gem"), (14, 1, "gem")):
    box(c, 8-w/2, y, 8-w/2, w, 2 if w >= 7 or y == 14 else 1, w)
box("paper", 5, 8.5, 3.4, .7, 1.25, .1)
export("respec_station", "gem")
# Market stall: striped awning, produce, raccoon mask on the counter.
table()
box("wood", 3, 2, 2, 10, 6, 1)
for x in (1, 14):
    box("wood", x, 9.5, 12, 1, 5, 1)
for i in range(8):
    c = "red" if i % 2 == 0 else "ivory"
    box(c, i*2, 14.5, 1, 2, 1, 14)
    box(c, i*2, 13.5, 1, 2, 1, 1)
for i, c in enumerate(["red", "green", "gold", "ruby"]):
    box(c, 1+i*3.5, 9.5, 4, 3, 2, 3)
box("ivory", 5, 2.5, 1.75, 6, 5, .25)
for x in (5, 9):
    box("ink", x, 4.5, 1.5, 2, 1.5, .25)
    box("wood", x, 7.5, 1.75, 2, 1, .5)
box("ink", 7.5, 3.5, 1.5, 1, 1, .25)
export("raccoon_market", "oak")

# Teal roster kiosk.
box("dark", 2, 0, 2, 12, 2, 12)
box("copper", 3, 2, 3, 10, 2, 10)
box("teal", 2, 4, 3, 12, 12, 10)
display(3, 5, 2, 10, 10, "cyan")
box("mint", 6, 6, 1.7, 4, 1, .1)
box("ink", 4, 9, 13, 8, 3, .25)
export("member_station", "teal")

# Colour-coded stacked transport cases on a pallet.
box("oak", 0, 0, 1, 16, 1, 14)
for i, (color, x) in enumerate((("navy", 1), ("red", 2), ("teal", 0), ("ink", 1), ("navy", 1))):
    y = 1+3*i
    box(color, x, y, 2, 14, 1.8, 12)
    box(color, x, y+2.3, 2, 14, .7, 12)
    box("rubber", x, y+1.8, 1.75, 14, .5, 12.5)
    box("ink", x+5, y+.75, 1, 4, 1, 1)
    for dx in (1, 11):
        box("brass", x+dx, y+1.25, 1.5, 2, 1.5, .5)
for x in (6, 9):
    box("gold", x, 15.1, 1.43, 1, .65, .56)
export("ammo_press", "teal")

# Open ordnance case with racks and brass cartridges.
box("green", 0, 0, 1, 16, 6, 14)
box("dark", .5, 6, 2, 15, .5, 10)
box("green", 0, 6, 12, 16, 9, 3)
box("ink", 1, 7, 11.75, 14, 7, .25)
for x in range(2, 15, 2):
    box("brass", x, 6.5, 3, 1, 1, 5)
    box("copper", x, 6.5, 8, 1, 1, 1)
    box("zinc", x, 7.5, 11, .5, 6, .75)
box("wood", 2, 9, 9.5, 4, 2, 1.5)
box("zinc", 6, 10, 9.5, 5, 1.5, 1.5)
box("rubber", 7, 8, 10, 1.5, 2, 1)
box("iron", 11, 10.5, 10, 4, .65, 1)
for x in (2, 12):
    box("brass", x, 3, .5, 2, 3, .5)
export("weapon_vault", "green")

# Salvage hopper and twin feed rollers.
box("rubber", 1, 0, 1, 14, 8, 14)
box("ink", 2, 1, .75, 12, 3, .25)
box("dark", 0, 8, 1, 16, 2, 14)
for x in (0, 14):
    box("zinc", x, 10, 1, 2, 3, 14)
for z in (1, 13):
    box("zinc", 2, 10, z, 12, 3, 2)
for i in range(7):
    box("gold", 1+2*i, 6, .75, 1, 1, .25)
    box("iron", 2+1.5*i, 10, 3+i%2, 1, 1.5, 4)
    box("gray", 2+1.5*i, 10, 8+i%2, 1, 1.5, 4)
export("disassembly_machine", "zinc")

# Dispatch beacon. Three splayed feet, brass locking ring and luminous core.
for x, z in [(2, 2), (11, 2), (6.5, 11)]:
    box("rubber", x, 0, z, 3, 1, 3)
    for step in range(4):
        box("blue", x + .5 + (6.5 - x) * step / 5, 1 + step, z + .5 + (6.5 - z) * step / 5, 2, 1, 2)
box("dark", 4, 5, 4, 8, 2, 8)
box("brass", 5, 7, 5, 6, .5, 6)
box("blue", 4.5, 7.5, 4.5, 7, 1.5, 7)
box("mint", 5, 9, 5, 6, 5, 6)
for x in (4, 11):
    for z in (4, 11):
        box("cyan", x, 9, z, 1, 5, 1)
box("blue", 4.5, 14, 4.5, 7, 1, 7)
box("mint", 6, 15, 6, 4, 1, 4)
export("travel_beacon", "blue")
