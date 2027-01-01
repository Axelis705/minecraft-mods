#!/usr/bin/env python3
"""Los campamentos de entrenadores (uno por zona) y las ruinas con su cofre. Todo parejo de los dos lados. Escribe data/axelismon/lugares.bin y lugares.json."""
import json, math, os, random, sys
import numpy as np
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../torres'))
import torres as t
L = json.load(open('/tmp/m/lugares.json')); CAM = np.load('/tmp/m/s4.npz')['cam']
VIEJO = {1: 'mossy_cobblestone', 2: 'mossy_stone_bricks', 3: 'chiseled_red_sandstone', 4: 'dark_prismarine', 5: 'packed_ice', 6: 'cracked_deepslate_tiles', 7: 'gilded_blackstone', 8: 'mossy_cobblestone', 9: 'cracked_stone_bricks'}


class Obra:
    """Un pedazo de terreno emparejado con sus propias direcciones: f = hacia el frente, l = hacia un lado."""
    def __init__(s, x, z, frente, r, orilla, semilla):
        s.X, s.W, s.B, s.R = x, z, {}, random.Random(semilla); s.a = frente; s.b = (-frente[1], frente[0])
        v = [t.piso(x + i, z + j) for i in range(-r, r + 1) for j in range(-r, r + 1) if math.hypot(i, j) <= r]; s.Y = int(np.median(v)); s.suelo = {}
        for i in range(-r - orilla, r + orilla + 1):
            for j in range(-r - orilla, r + orilla + 1):
                d = math.hypot(i, j)
                if d > r + orilla or CAM[x + i + 1536, z + j + 1536]: continue
                h0 = t.piso(x + i, z + j); f = min(1, max(0, (d - r) / orilla)); f = f * f * (3 - 2 * f); h = round(s.Y + (h0 - s.Y) * f); q = t.mapa(x + i, h0, z + j)
                if q == 'air': continue
                s.suelo[i, j] = (h, q)
                if h != h0:
                    for k in range(min(h0, h), h): s.pon(x + i, k, z + j, 'dirt' if q in t.TIERRA else q)
                    s.pon(x + i, h, z + j, q)
                if h < h0 or d < r + 1:
                    for k in range(h + 1, max(h0 + 3, h + 3)):
                        if t.mapa(x + i, k, z + j) != 'air': s.pon(x + i, k, z + j, 'air')

    def pon(s, x, y, z, b): s.B[x, y, z] = b

    def lugar(s, f, l): return s.X + s.a[0] * f + s.b[0] * l, s.W + s.a[1] * f + s.b[1] * l

    def p(s, f, h, l, b):
        x, z = s.lugar(f, l); s.B[x, s.Y + h, z] = b

    def dos(s, f, h, l, b):
        for k in {l, -l}: s.p(f, h, k, b(1 if k > 0 else -1) if callable(b) else b)

    def cara(s, f, l):
        """Hacia dónde mira algo que ve hacia (f, l)."""
        x, z = s.a[0] * f + s.b[0] * l, s.a[1] * f + s.b[1] * l
        return {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}[x, z]

    def eje(s, aF): return 'x' if (s.a[0] != 0) == aF else 'z'


CERCA = 'spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]'


def frente(x, z):
    """La dirección derecha que más se acerca al camino."""
    c = np.argwhere(CAM[max(0, x + 1536 - 260):x + 1536 + 260, max(0, z + 1536 - 260):z + 1536 + 260]) - [min(260, x + 1536), min(260, z + 1536)]
    if not len(c): return (0, 1)
    d = c[np.hypot(c[:, 0], c[:, 1]).argmin()]; return (int(np.sign(d[0])), 0) if abs(d[0]) > abs(d[1]) else (0, int(np.sign(d[1])) or 1)


def campamento(n, x, z):
    M, M2, LO, ES, AD, VI, LU, CO, PI = t.TEMA[n]; fr = frente(x, z); o = Obra(x, z, fr, 12, 5, n * 91); senda = lambda: o.R.choice(['dirt_path', 'dirt_path', 'coarse_dirt', 'gravel'])
    for f in range(-12, 15):  # el piso: una senda del frente a la fogata y un claro alrededor
        for l in range(0, 13):
            d = math.hypot(f + 1, l)
            if d <= 4.3 or l <= 1 and f > 0:
                q = senda(); o.dos(f, 0, l, q)
    # la fogata con troncos para sentarse
    for f in (-2, -1, 0):
        for l in (0, 1): o.dos(f, 0, l, 'coarse_dirt')
    o.p(-1, 1, 0, 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]')
    for k in (-1, 0, 1):
        o.dos(-1 + k, 1, 3, f'stripped_spruce_log[axis={o.eje(True)}]'); o.p(-4, 1, k, f'stripped_spruce_log[axis={o.eje(False)}]')
    # dos tiendas iguales, abiertas hacia la fogata
    for f in range(-9, -3):
        for v in range(-3, 4):
            al = 3 - abs(v); l = 7 + v; c = (VI if f % 2 else 'white') + '_wool'
            o.dos(f, 1 + al, l, c)
            if f == -9:
                for h in range(1, al + 1): o.dos(f, h, l, 'white_wool')
            elif abs(v) <= 2:
                o.dos(f, 1, l, VI + '_carpet')
    o.dos(-7, 3, 7, 'lantern[hanging=true,waterlogged=false]')
    o.dos(-8, 1, 6, 'barrel[facing=up,open=false]'); o.dos(-8, 1, 8, 'hay_block[axis=y]')
    # el círculo de batalla, al frente
    for f in range(3, 12):
        for l in range(0, 5):
            d = math.hypot(f - 7, l)
            if d <= 4.3: o.dos(f, 0, l, CO if d > 3.4 else 'smooth_quartz' if f == 7 else M if (f + l) % 2 else M2)
    # la entrada: dos postes con banderas y faroles en las orillas
    for h in range(1, 6): o.dos(12, h, 4, CERCA)
    o.dos(12, 0, 4, M); o.dos(12, 6, 4, LU + '_froglight[axis=y]')
    for h in (3, 4, 5): o.dos(12, h, 5, (VI if h != 4 else 'white') + '_wool')
    for f, l in ((4, 7), (10, 7), (-11, 3)):
        o.dos(f, 0, l, M); o.dos(f, 1, l, t.muro(PI)); o.dos(f, 2, l, 'lantern[hanging=false,waterlogged=false]')
    o.dos(1, 1, 9, 'hay_block[axis=x]'); o.dos(2, 1, 9, 'hay_block[axis=x]'); o.dos(1, 2, 9, 'hay_block[axis=x]')
    g = {(0, 1): 0, (-1, 0): 90, (0, -1): 180, (1, 0): -90}[fr]; puestos = []
    for l in (-5, 5):
        a, b = o.lugar(7, l); puestos.append([a + .5, o.Y + 1, b + .5, g]); o.p(7, 0, l, CO)
    return o, puestos


def ruina(i, n, x, z):
    M, M2, LO, ES, AD, VI, LU, CO, PI = t.TEMA[n]; V = VIEJO[n]; fr = frente(x, z); o = Obra(x, z, fr, 8, 4, i * 57 + 5); R = o.R; m = lambda: R.choice([M, M, M2, V]); tipo = i % 3
    for f in range(-7, 8):  # el piso, gastado
        for l in range(0, 8):
            d = math.hypot(f, l)
            if d <= 7.4 and R.random() < (.97 if d < 4 else .74 if d < 6 else .4): o.dos(f, 0, l, lambda k: CO if 2.5 < d <= 3.4 else m())
    def pilar(f, l, h):
        for k in range(1, h + 1): o.p(f, k, l, m() if k < h or h < 4 else t.losa(LO) if R.random() < .6 else M)
    if tipo == 0:  # el círculo de pilares
        for f, l in ((6, 2), (2, 6), (-2, 6), (-6, 2)):
            for s in (1, -1):
                a = R.choice([2, 3, 4, 5, 5]); pilar(f, l * s, a)
        for l in (-2, -1, 0, 1, 2): o.p(-6, 6, l, t.losa(LO) if abs(l) < 2 else M)  # el único arco que sigue en pie
        for s in (-2, 2):
            for k in range(1, 6): o.p(-6, k, s, m())
    elif tipo == 1:  # el gran arco roto
        for l in (3, 4):
            for s in (1, -1):
                for k in range(1, 7 if s * (1 if i % 2 else -1) > 0 else 5): o.p(-5, k, l * s, m()); o.p(-4, k, l * s, m()) if k < 4 else None
        s = 1 if i % 2 else -1
        for l, h in ((4, 7), (3, 7), (2, 7), (1, 8), (0, 8)): o.p(-5, h, l * s, m())
        for f, l, h in ((3, 6, 2), (0, 6, 3), (6, 3, 2)):
            for s in (1, -1): pilar(f, l * s, h + R.choice([0, 1, -1]))
    else:  # la torre caída
        for f in range(-6, 7):
            for l in range(-6, 7):
                d = math.hypot(f, l)
                if 4.6 <= d < 5.6 and not (f > 3 and abs(l) < 2):
                    g = math.degrees(math.atan2(l, f)); h = round(3.2 + 2.6 * math.cos(math.radians(g - 180)) + R.uniform(-.7, .7))
                    for k in range(1, max(1, h) + 1):
                        if not (k in (2, 3) and abs(abs(g) - 90) < 9): o.p(f, k, l, m())
    # escombros, musgo y telarañas
    for _ in range(16):
        f, l = R.randint(-7, 7), R.randint(-7, 7); a, b = o.lugar(f, l)
        if 3.6 < math.hypot(f, l) < 7.5 and (a, o.Y + 1, b) not in o.B and not (f > 0 and abs(l) < 2): o.p(f, 1, l, R.choice([t.losa(LO), t.losa(LO), 'moss_carpet', 'moss_carpet', M2, 'cobweb']))
    # el altar con su cofre, viendo al frente
    c = -3 if tipo else 0
    for f in (-1, 0, 1):
        for l in (0, 1): o.dos(c + f, 1, l, M if f or l else CO)
    o.p(c + 2, 1, 0, f'{ES}[facing={o.cara(-1, 0)},half=bottom,shape=straight,waterlogged=false]')
    o.p(c, 2, 0, f'chest[facing={o.cara(1, 0)},type=single,waterlogged=false]')
    o.dos(c, 2, 1, 'soul_lantern[hanging=false,waterlogged=false]')
    a, b = o.lugar(c, 0); return o, [a, o.Y + 2, b]


if __name__ == '__main__':
    T, J, P = {}, [], {}
    for n, x, z in L['campamentos']:
        o, pu = campamento(n, x, z); T['c', n] = o.B; P[n] = pu; J.append(dict(tipo='campamento', zona=n, x=x, y=o.Y + 1, z=z)); print('campamento', n, (x, o.Y, z), len(o.B), pu)
    for i, (n, x, z) in enumerate(L['ruinas']):
        o, c = ruina(i, n, x, z); T['r', i] = o.B; J.append(dict(tipo='ruina', zona=n, x=x, y=o.Y + 1, z=z, cofre=c)); print('ruina', i, n, (x, o.Y, z), len(o.B), c)
    t.escribe(T, os.path.join(t.AQ, 'lugares.bin')); json.dump(J, open(os.path.join(t.AQ, 'lugares.json'), 'w')); json.dump(P, open('/tmp/m/puestos.json', 'w'))
