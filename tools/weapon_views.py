"""Rebuild the cosmetic combat models. Axes are Minecraft model units, muzzle towards -Z."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/g2xmc'
PALETTE = {
    'ink': 'black_concrete', 'rubber': 'black_terracotta', 'steel': 'gray_concrete',
    'metal': 'polished_deepslate', 'alloy': 'polished_andesite', 'chrome': 'iron_block',
    'tan': 'brown_mushroom_block', 'sand': 'stripped_birch_log', 'brass': 'raw_gold_block',
    'walnut': 'stripped_dark_oak_log', 'amber': 'orange_concrete', 'dot': 'sea_lantern',
    'glass': 'cyan_terracotta', 'blue': 'blue_terracotta', 'olive': 'green_terracotta', 'shell': 'red_concrete',
}


class Model:
    def __init__(self):
        self.parts = []
        self.textures = {'particle': 'minecraft:block/gray_concrete'}

    def block(self, color, z, end, y, top, width, x=8, tilt=0):
        """Add one slab, centred horizontally unless offset for side details."""
        start = [round(x - width / 2, 3), y, z]
        stop = [round(x + width / 2, 3), top, end]
        assert all(-16 <= a < b <= 32 for a, b in zip(start, stop))
        self.textures[color] = 'minecraft:block/' + PALETTE[color]
        face = {'texture': '#' + color, 'uv': [2, 2, 14, 14]}
        part = {'from': start, 'to': stop,
                'faces': dict.fromkeys(('up', 'down', 'east', 'west', 'north', 'south'), face)}
        if tilt:
            part['rotation'] = {'origin': [x, top, (z + end) / 2], 'axis': 'x', 'angle': tilt}
        self.parts.append(part)

    def round(self, color, z, end, y, width):
        # An octagonal profile with inset corners.
        self.block(color, z, end, y - width * .31, y + width * .31, width)
        self.block(color, z + .01, end - .01, y - width / 2, y + width / 2, width * .62)

    def write(self, name):
        transforms = {'thirdperson_righthand': {'translation': [0, 2, -2], 'scale': [.86] * 3},
                      'gui': {'rotation': [14, 65, 0], 'scale': [.42] * 3}}
        if name in ('revolve', 'exosuit'):
            transforms['thirdperson_lefthand'] = transforms['thirdperson_righthand']
        root = {'textures': self.textures, 'display': transforms}
        header = json.dumps(root, indent=2).rstrip()[:-1].rstrip()
        lines = ',\n    '.join(json.dumps(p, separators=(',', ':')) for p in self.parts)
        path = ROOT / f'models/item/view/{name}.json'
        path.parent.mkdir(exist_ok=True, parents=True)
        path.write_text(header + ',\n  "elements": [\n    ' + lines + '\n  ]\n}\n',
                        encoding='utf-8', newline='\n')
        item = {'model': {'type': 'minecraft:model', 'model': f'g2xmc:item/view/{name}'}}
        path = ROOT / f'items/view/{name}.json'
        path.parent.mkdir(exist_ok=True, parents=True)
        path.write_text(json.dumps(item) + '\n', encoding='utf-8', newline='\n')


def receiver(name):
    m = Model()
    b = m.block
    # Grip and trigger silhouette shared by the handheld props.
    b('walnut' if name == 'revolve' else 'ink', 9, 12, 2.4, 8.6, 2.15, tilt=-12)
    b('steel', 6, 9.7, 5.8, 6.25, 1.65)
    b('steel', 6, 6.48, 6, 8.2, 1.65)
    b('metal', 7.8, 8.28, 6.6, 8.1, .7, tilt=-15)
    for x in (6.9, 9.1):
        b('alloy', 10.5, 11.1, 6.95, 7.55, .17, x)
    return m


def sights(m, front, back, y):
    b = m.block
    b('ink', front, front + .67, y, y + .8, .54)
    b('amber', front + .67, front + .76, y + .44, y + .78, .34)
    for x in (7.15, 8.85):
        b('ink', back - .6, back, y, y + .82, .66, x)
        b('dot', back, back + .08, y + .36, y + .61, .29, x)


def handguns():
    # Glock 17. Low squared slide, rear serrations, matte frame.
    m = receiver('light_pistol')
    b = m.block
    b('ink', 2, 12.55, 7.7, 9.2, 2.15)
    b('steel', 1.6, 12.45, 8.93, 10.68, 2.4)
    b('metal', 1.76, 12.33, 10.68, 10.95, 2.02)
    b('ink', 5.25, 7.9, 10.76, 10.99, 1.55)
    m.round('ink', 1.48, 1.69, 9.94, 1.1)
    for k in range(5):
        z = 9.66 + k * .47
        b('ink', z, z + .18, 9.08, 10.53, 2.46)
    sights(m, 2, 12, 10.95)
    m.write('light_pistol')
    # Same grip and frame, slide locked open, exposed barrel and breech.
    m = receiver('light_pistol')
    b = m.block
    b('ink', 2, 12.55, 7.7, 9.2, 2.15)
    m.round('steel', 1.48, 6.6, 9.94, 1.29)
    m.round('ink', 1.42, 1.69, 9.94, .77)
    b('steel', 4.45, 15.3, 8.93, 10.68, 2.4)
    b('metal', 4.61, 15.18, 10.68, 10.95, 2.02)
    b('ink', 7.6, 10.8, 10.77, 11, 1.65)
    for k in range(5):
        z = 12.51 + k * .47
        b('ink', z, z + .18, 9.08, 10.53, 2.46)
    sights(m, 4.85, 14.85, 10.95)
    m.write('light_pistol_open')

    # Desert Eagle. Two-tone slab sides and a stepped triangular ridge.
    m = receiver('pistol_heavy')
    b = m.block
    b('rubber', 2, 13.1, 7.46, 8.6, 2.54)
    b('alloy', -.8, 12.86, 8.5, 10.37, 2.85)
    b('chrome', -.85, 8.51, 10.37, 11.14, 2.28)
    b('alloy', -.8, 12.72, 11.14, 11.65, 1.34)
    b('steel', 8.5, 12.81, 10.37, 11.16, 2.54)
    b('ink', 12.84, 13.48, 9.86, 11.2, .89)
    for k in range(5):
        z = 9.7 + k * .54
        b('metal', z, z + .27, 8.72, 10.1, 2.91)
    m.round('ink', -.99, -.77, 9.85, 1.28)
    sights(m, -.44, 12.46, 11.65)
    m.write('pistol_heavy')

    # Python. Bright fluted cylinder, walnut grip and vented top rib.
    m = receiver('revolve')
    b = m.block
    b('alloy', 4.8, 12.25, 7.6, 11.08, 2)
    b('chrome', -3, 5.25, 8.22, 10.52, 1.83)
    b('alloy', -3, 5.02, 7.55, 8.23, 1.66)
    b('chrome', -3, 12, 11.06, 11.5, 1.34)
    for i in range(5):
        z = -3 + 1.88 * i
        b('alloy', z, z + .54, 10.5, 11.08, 1.24)
    m.round('chrome', 5.6, 9.96, 9.25, 4.05)
    for y in (8.48, 9.58):
        b('metal', 5.94, 8.78, y, y + .41, 4.12)
    b('metal', 11.92, 13.08, 10.19, 11.69, .68, tilt=-22.5)
    m.round('ink', -3.14, -2.96, 9.56, 1)
    sights(m, -2.73, 11.98, 11.5)
    m.write('revolve')


def compact():
    # SPAS-12. Over-folded skeletal stock, vent slots and a ribbed pump.
    m = receiver('shotgun')
    b = m.block
    b('steel', 2.68, 13.2, 7.44, 10.8, 2.69)
    m.round('metal', -12, 3, 9.75, 1.68)
    m.round('ink', -10.5, 3, 7.89, 1.35)
    b('ink', -7.4, 1.51, 6.83, 9.28, 3.04)
    for i in range(9):
        z = -7 + i * .94
        b('steel', z, z + .36, 6.65, 8.84, 3.28)
        b('metal', z, z + .62, 9.18, 10.81, 2.51)
    for x in (6.69, 9.31):
        b('ink', -.8, 13.84, 11.32, 12.04, .56, x)
        b('metal', 11.74, 13.84, 8.24, 11.76, .56, x)
        b('alloy', 12.13, 12.88, 9.43, 10.14, .68, x)
    b('ink', -1.28, -.44, 11.31, 13.34, 3.1)
    b('steel', -.91, .94, 12.82, 13.35, 2.87)
    b('ink', -10.68, -10.04, 10.58, 11.86, .48)
    b('metal', 3.39, 6.46, 8.99, 10.27, 2.78)
    m.write('shotgun')

    # Vector. Low barrel line, large dropped housing and open triangular stock.
    m = receiver('smg')
    b = m.block
    b('steel', 0, 13, 8.05, 11.02, 2.88)
    b('ink', -.35, 12.85, 11.02, 11.52, 2)
    b('rubber', -.35, 5.4, 4, 8.21, 3.25)
    b('steel', 4.39, 6.85, 4.9, 8.43, 2.91, tilt=22.5)
    b('ink', .83, 3.24, -.96, 5.3, 1.95, tilt=-9)
    b('metal', 1.68, 4.33, -1.38, -.61, 2.27)
    b('amber', .05, 3.42, 8.37, 8.66, 2.96)
    b('metal', 12.3, 19.69, 9.43, 10.65, 1.82)
    b('ink', 18.66, 20, 5.11, 10.81, 2.14)
    b('steel', 12.62, 19.25, 7.28, 8.22, 1.44, tilt=22.5)
    m.round('metal', -3.15, .1, 7.14, 1.41)
    m.round('ink', -3.8, -2.33, 7.14, 1.91)
    for i in range(12):
        b('metal', i, i + .58, 11.52, 11.8, 2.18)
    sights(m, .63, 12, 11.8)
    m.write('smg')


def long_guns():
    # AR-15, M110 SASS and Colt LMG share a family silhouette.
    for name in ('ar', 'rf', 'lmg'):
        m = receiver(name)
        b = m.block
        marksman = name == 'rf'
        heavy = name == 'lmg'
        finish = 'tan' if marksman else 'steel'
        stock = 'sand' if marksman else 'rubber' if heavy else 'ink'
        b(finish, 2, 12.58, 7.5, 10.8, 2.5)
        b('metal', 4.63, 8.34, 9.04, 10.08, 2.62)
        b('ink', 11.63, 12.69, 10.04, 10.46, 3.1)
        b(finish, 12.49, 17, 8.56, 10.36, 1.8)
        b(stock, 14.3, 21.09, 7 if marksman else 8.43, 10.76, 2.6)
        b(stock, 17, 21.01, 6.32, 9, 2.55)
        b('ink', 20.94, 21.74, 6.16, 10.85, 2.84)
        b('metal', 2.35, 6, 6.42, 7.62, 2.4)
        front = -9 if marksman else -7
        m.round('metal', -13, 3, 9.4, 1.36)
        m.round('ink', -14, -12.2, 9.4, 1.85)
        b(stock, front, 2.22, 7.97, 10.69, 3.6 if heavy else 2.64)
        if heavy:
            # Squared handguard, forward grip, folded bipod, carry loop and large magazine.
            b('metal', 1.41, 6.32, 1.88, 6.5, 5.2)
            b('olive', 1.24, 6.51, 2.29, 6.19, 5.47)
            b('ink', -4, -2.27, 3.43, 8.24, 1.52)
            for x in (5.93, 10.07):
                b('steel', -9.67, -.84, 7.05, 7.59, .5, x)
                b('ink', -.96, .15, 6.77, 7.8, .89, x)
            for z in (-4.85, .66):
                b('ink', z, z + .64, 10.67, 13.13, 1)
            b('rubber', -4.99, 1.46, 13.08, 13.94, 1.31)
        else:
            b('ink', 2.66, 5.65, 3.87 if marksman else 1.64, 6.66, 1.98, tilt=0 if marksman else 9)
            for z in (3.01, 3.83, 4.65):
                b('steel', z, z + .27, 4.1 if marksman else 2.53, 6.4, 2.09, tilt=0 if marksman else 9)
        for i in range(front, 2):
            b(finish if not heavy else 'ink', i, i + .55, 9.16, 10.11, 3.65 if heavy else 2.73)
            b('metal', i, i + .53, 10.68, 11.06, 1.91)
        if marksman:
            # Long optic, turrets and lens caps.
            m.round('tan', -15.74, -10.05, 9.4, 2.2)
            for z in (3.4, 8.7):
                b('metal', z, z + 1.15, 10.78, 12.81, 2.3)
                m.round('steel', z, z + 1.15, 13.27, 2.98)
            m.round('tan', -2.64, 12.52, 13.27, 2.07)
            m.round('tan', -3.59, .6, 13.27, 3.66)
            m.round('steel', 10.18, 13.32, 13.27, 3.06)
            m.round('glass', 13.28, 13.43, 13.27, 2.4)
            m.round('blue', 13.4, 13.52, 13.27, 1.9)
            b('metal', 5.33, 7.12, 14, 15.27, 1.78)
            b('metal', 5.46, 6.96, 12.5, 14.01, 4.09)
        else:
            # Raised bridge with an open sight channel.
            for z in (4.1, 10.5):
                b('steel', z, z + 1.1, 10.72, 12.77, 1.68)
            b('metal', 4.03, 11.9, 12.58, 13.11, 1.85)
            for x in (7.29, 8.71):
                b('ink', 4, 11.78, 13, 13.41, .41, x)
            b('ink', -8.13, -7.41, 9.7, 13.14, .83)
            b('metal', -7.5, -7.02, 10, 12.75, .77, tilt=-22.5)
            sights(m, -8.06, 11.68, 13.11)
        m.write(name)


def rangefinder():
    # Leica M3-inspired film body. The rear has a film reminder dial and an offset finder.
    m = Model()
    b = m.block
    b('ink', 5.73, 10.21, 4.32, 10.16, 12.25)
    b('alloy', 5.61, 10.35, 4.01, 4.72, 12.4)
    b('chrome', 5.6, 10.4, 10.16, 12.15, 12.39)
    b('alloy', 5.74, 10.24, 12.15, 12.39, 12.09)
    # stepped lens, dark aperture and glint
    for color, z, end, width in [('alloy', 4.92, 5.8, 6.8), ('steel', 3.73, 4.94, 6.16),
                                  ('chrome', 3.26, 3.77, 6.22), ('ink', 1.51, 3.31, 5.65),
                                  ('metal', 1.18, 1.55, 5.99), ('blue', 1.11, 1.21, 4.63),
                                  ('ink', 1, 1.13, 3.51)]:
        m.round(color, z, end, 7.99, width)
    b('glass', .95, 1.12, 8.53, 9.29, .82, 7.17)
    for x in (3.13, 8.12, 12.31):
        b('metal', 5.47, 5.61, 10.36, 11.96, 1.42 if x != 12.31 else 2.62, x)
        b('glass', 5.39, 5.49, 10.62, 11.71, 1 if x != 12.31 else 2.2, x)
    b('ink', 10.38, 10.82, 10.31, 12.01, 2.24, 3.47)
    b('glass', 10.82, 10.9, 10.63, 11.66, 1.58, 3.47)
    b('rubber', 10.21, 10.33, 4.86, 9.94, 9.65)
    m.round('alloy', 10.32, 10.54, 7.31, 3.02)
    m.round('ink', 10.54, 10.59, 7.31, 2.42)
    m.round('metal', 10.59, 10.63, 7.31, 1.62)
    b('amber', 10.63, 10.68, 7.32, 8.28, .25, 8)
    for x in (3.13, 9.86, 12.93):
        b('metal', 7.01, 8.97, 12.38, 12.93, 1.96, x)
        b('chrome', 7.12, 8.86, 12.93, 13.15, 1.75, x)
    b('alloy', 8.47, 9.23, 12.52, 12.83, 3, 12.47)
    for x in (6.33, 7.84):
        b('steel', 7.23, 9.42, 12.37, 12.72, .33, x)
    m.write('camera')


def exosuit():
    """Paired armatures with telescoping rails, a copper coil and an armoured cuff."""
    m = Model()
    b = m.block
    m.round('metal', -4, 16, 8, 6.4)
    m.round('ink', 8, 15, 8, 8.5)
    m.round('chrome', 7.6, 9, 8, 8.9)
    m.round('brass', 14.8, 16.2, 8, 8)
    for i in range(5):
        m.round('amber' if i % 2 else 'brass', i * 2 - 2.8, i * 2 - 1.8, 8, 6.9)
    m.round('steel', -5, -3, 8, 7.3)
    m.round('ink', -5.3, -4.8, 8, 5.7)
    m.round('dot', -5.5, -5, 8, 3.4)
    for side in (-1, 1):
        b('alloy', -7, 10, 6.6, 9.4, 1.4, 8 + side * 3.8)
        b('dot', -6, 4, 7.5, 8.5, .4, 8 + side * 4.53)
        b('steel', 1, 13, 10, 12.7, 1.6, 8 + side * 2.6)
        b('chrome', 6, 14, 11, 14, 1.3, 8 + side * 2.6, tilt=-15)
    m.write('exosuit')


def shell():
    m = Model()
    m.round('shell', 5.8, 9.6, 8, 1.65)
    m.round('brass', 9.6, 10.4, 8, 1.8)
    m.round('brass', 10.4, 10.65, 8, 2.0)
    m.write('shell')


def guard():
    # A rimmed riot shield with an open vision slot, raised by the guard cue.
    m = Model()
    b = m.block
    b('ink', 6, 8, -6, 11, 16)
    b('steel', 5.7, 6, -4.8, 10, 14)
    b('ink', 6, 8, 16, 19, 16)
    for x in (1, 15):
        b('metal', 5.8, 8.2, -5, 18, 2, x)
        b('alloy', 5.6, 5.8, 11, 16, 1, x)
        b('dot', 5.45, 5.6, 7, 10, .45, x)
    b('glass', 5.55, 5.7, 1, 3, 12)
    b('dot', 5.5, 5.6, 1.6, 2.4, 5)
    b('metal', 8, 11, 4, 10, 2)
    m.write('guard')


def melee_views():
    # All grips lie at the hand origin. Blades and prongs point along -Z.
    for name in ('sword', 'trident', 'melee'):
        m = Model()
        b = m.block
        b('walnut', 5, 15, 7.32, 8.68, 1.3)
        for z in (6, 8, 10, 12, 14):
            b('rubber', z, z + .45, 7.21, 8.79, 1.49)
        b('brass', 15, 16, 7, 9, 2)
        if name == 'trident':
            b('metal', -9, 5, 7.35, 8.65, 1.35)
            for z in (-8.4, -6, -5.3, 4):
                b('brass', z, z + .55, 7, 9, 1.9)
            b('blue', -9.6, -7.8, 7.12, 8.88, 7.1)
            for side in (-1, 0, 1):
                x = 8 + 3 * side
                z = -16 if side == 0 else -14.8
                b('glass', z + 1.2, -8.6, 7.28, 8.72, 1.35, x)
                b('chrome', z, z + 1.3, 7.73, 8.27, .7, x)
                b('dot', z + 1.8, -9.65, 8.72, 8.82, .43, x)
            b('metal', 14, 27, 7.46, 8.54, 1.08)
            b('brass', 26, 28, 7.18, 8.82, 1.64)
        else:
            length = -14 if name == 'sword' else -3
            width = 4.6 if name == 'sword' else 2.35
            b('metal', 3.2, 5.1, 6.8, 9.2, width * 1.8)
            b('brass', 3.5, 4.1, 6.67, 9.33, width * 1.85)
            b('chrome', length + 2.5, 3.4, 7.65, 8.35, width)
            b('alloy', length + 1.5, 3.3, 7.53, 8.47, width * .71)
            b('chrome', length + .55, length + 2.6, 7.6, 8.4, width * .56)
            b('chrome', length, length + 1, 7.78, 8.22, width * .27)
            b('steel', length + 3, 3.4, 7.47, 8.53, width * .24)
            b('amber', .8, 3.51, 7.3, 8.7, .6)
        m.write(name)


if __name__ == '__main__':
    handguns()
    compact()
    long_guns()
    rangefinder()
    melee_views()
    guard()
    shell()
    exosuit()
