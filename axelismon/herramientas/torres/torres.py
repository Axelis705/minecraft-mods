#!/usr/bin/env python3
"""Las 9 torres del mapa: una por zona, con escalera de caracol y el vigía arriba. Escribe data/axelismon/torres.bin y torres.json.
Lee el mapa original (/tmp/mapa3d.npz, no va en el repo) solo para saber qué bloque había en cada lugar."""
import gzip, json, math, os, pickle, random, struct, sys
import numpy as np

AQ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/data/axelismon')
# x, z, altura del suelo
SITIO = {1: (-42, 916, 68), 2: (-606, 826, 86), 3: (-902, 20, 106), 4: (-602, -610, 79), 5: (-68, -796, 122), 6: (540, -626, 99), 7: (844, 0, 71), 8: (530, 596, 93), 9: (108, 140, 143)}
# muro, muro 2, losa, escalón, madera/adorno, vidrio, luz, color fuerte, pilar
TEMA = {
    1: ('stone_bricks', 'mossy_stone_bricks', 'spruce_slab', 'stone_brick_stairs', 'stripped_spruce_log', 'lime', 'verdant', 'moss_block', 'stone_brick_wall'),
    2: ('cherry_planks', 'white_terracotta', 'cherry_slab', 'cherry_stairs', 'stripped_cherry_log', 'pink', 'pearlescent', 'pink_concrete', 'diorite_wall'),
    3: ('waxed_cut_copper', 'cut_red_sandstone', 'waxed_cut_copper_slab', 'waxed_cut_copper_stairs', 'stripped_acacia_log', 'orange', 'ochre', 'waxed_copper_block', 'red_sandstone_wall'),
    4: ('prismarine_bricks', 'prismarine', 'prismarine_brick_slab', 'prismarine_brick_stairs', 'dark_prismarine', 'light_blue', 'pearlescent', 'light_blue_concrete', 'prismarine_wall'),
    5: ('quartz_bricks', 'snow_block', 'quartz_slab', 'quartz_stairs', 'packed_ice', 'cyan', 'pearlescent', 'blue_ice', 'diorite_wall'),
    6: ('deepslate_bricks', 'cracked_deepslate_bricks', 'deepslate_brick_slab', 'deepslate_brick_stairs', 'stripped_dark_oak_log', 'purple', 'pearlescent', 'amethyst_block', 'deepslate_brick_wall'),
    7: ('polished_blackstone_bricks', 'cracked_polished_blackstone_bricks', 'polished_blackstone_brick_slab', 'polished_blackstone_brick_stairs', 'red_nether_bricks', 'red', 'ochre', 'magma_block', 'polished_blackstone_brick_wall'),
    8: ('smooth_sandstone', 'cut_sandstone', 'smooth_sandstone_slab', 'smooth_sandstone_stairs', 'stripped_birch_log', 'yellow', 'verdant', 'lime_concrete', 'sandstone_wall'),
    9: ('smooth_quartz', 'chiseled_quartz_block', 'smooth_quartz_slab', 'smooth_quartz_stairs', 'gold_block', 'yellow', 'ochre', 'gold_block', 'diorite_wall')}
H, VUELTAS = 20, 2.5  # altura de la plataforma y vueltas de la escalera
SUBE = H / VUELTAS
OP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
Z = np.load('/tmp/mapa3d.npz'); ids = ['air'] + pickle.load(open('/tmp/ids.pkl', 'rb')); REG = {}


def mapa(x, y, z):
    k = f'{x >> 9}_{z >> 9}'
    if k not in REG:
        REG[k] = Z[k]
    return ids[REG[k][x & 511, z & 511, y - 48]]


def losa(b, t='bottom'):
    return f'{b}[type={t},waterlogged=false]'


def muro(b):
    return f'{b}[east=none,north=none,south=none,up=true,waterlogged=false,west=none]'


def eje(b):
    return b + '[axis=y]' if b.startswith('stripped') or b.endswith('pillar') else b


PUESTO = {}


def torre(n, puerta):
    """puerta: hacia qué lado está la entrada (0 este, 1 sur, 2 oeste, 3 norte)"""
    R = random.Random(n); B = {}
    M, M2, LO, ES, AD, VI, LU, CO, PI = TEMA[n]
    vid, luz = VI + '_stained_glass', LU + '_froglight[axis=y]'
    a0 = puerta * 90
    m = lambda: M if R.random() < .82 else M2

    def p(x, y, z, b):
        B[x, y, z] = b
    c = range(-9, 10)
    # cimiento y piso
    for x in c:
        for z in c:
            d = math.hypot(x, z)
            if d <= 6.4:
                for y in range(-4, 0):
                    p(x, y, z, M)
                p(x, 0, z, CO if 5.2 < d else M2 if (x + z) % 2 else M)
            if d <= 4.5:
                for y in range(1, H + 1):
                    p(x, y, z, 'air')
    # muro redondo, con franjas y ventanas que siguen la escalera
    for x in c:
        for z in c:
            d = math.hypot(x, z)
            if not 3.6 < d <= 4.6:
                continue
            an = (math.degrees(math.atan2(z, x)) - a0) % 360
            for y in range(1, H):
                b = m()
                if y in (1, 2) and R.random() < .6:
                    b = M2
                if y % 8 == 0:
                    b = eje(AD)
                h = an / 360 * SUBE  # por dónde va la escalera en ese ángulo
                if any(h + SUBE * k + 1.4 < y < h + SUBE * k + 4 for k in range(4)) and y < H - 1 and round(an / 22.5) % 2 == 0:
                    b = vid
                p(x, y, z, b)
    # contrafuertes abajo
    for q in range(8):
        a = math.radians(q * 45 + 22.5)
        x, z = round(5.4 * math.cos(a)), round(5.4 * math.sin(a))
        for y in range(1, 5 + q % 2):
            p(x, y, z, M)
        p(x, 5 + q % 2, z, losa(LO))
    # pilar de luz en medio
    for y in range(1, H + 8):
        for x in (-1, 0, 1):
            for z in (-1, 0, 1):
                if x == z == 0:
                    p(x, y, z, luz if y % 3 else CO)
                elif abs(x) + abs(z) == 2:
                    if y <= H:
                        p(x, y, z, eje(AD))
                else:
                    p(x, y, z, vid)
    # escalera de caracol
    for x in c:
        for z in c:
            d = math.hypot(x, z)
            if d > 3.6 or max(abs(x), abs(z)) < 2:
                continue
            an = (math.degrees(math.atan2(z, x)) - a0 - 12) % 360
            k = 0
            while True:
                h = (an / 360 + k) * SUBE
                if h > H + .01:
                    break
                s = round(h * 2) / 2  # altura de la superficie, en medios bloques
                if s >= .5:
                    if s % 1:
                        p(x, int(s) + 1, z, losa(LO))
                    else:
                        p(x, int(s), z, losa(LO, 'top'))
                k += 1
    # plataforma: hueco donde termina de subir la escalera
    fin = (VUELTAS % 1) * 360
    for x in c:
        for z in c:
            d = math.hypot(x, z)
            an = (math.degrees(math.atan2(z, x)) - a0 - 12) % 360
            if d <= 7.5:
                hueco = max(abs(x), abs(z)) >= 2 and d <= 3.6 and (fin - an) % 360 <= 150 and (fin - an) % 360 > 0
                if not hueco and max(abs(x), abs(z)) >= 2:
                    p(x, H, z, CO if 6.3 < d <= 7.5 and (x + z) % 2 else M2 if d > 5.5 else M)
                    if d <= 3.6 and (an - fin) % 360 > 200:
                        pass
                if 6.6 < d <= 7.5:
                    p(x, H + 1, z, muro(PI))
                    if (x * 3 + z * 5) % 4 == 0:
                        p(x, H + 2, z, 'lantern[hanging=false,waterlogged=false]')
                # ménsulas debajo de la orilla
                if 4.6 < d <= 5.6:
                    p(x, H - 1, z, M); p(x, H - 2, z, losa(LO, 'top'))
                elif 5.6 < d <= 6.6:
                    p(x, H - 1, z, losa(LO, 'top'))
                # baranda del hueco
                if 3.6 < d <= 4.6 and 12 < (fin - an) % 360 <= 162:
                    p(x, H + 1, z, muro(PI))
    # 8 pilares y corona
    for q in range(8):
        a = math.radians(q * 45 + 22.5)
        x, z = round(6.9 * math.cos(a)), round(6.9 * math.sin(a))
        for y in range(1, 7):
            p(x, H + y, z, eje(AD) if y < 6 else CO)
        p(x, H + 7, z, luz)
        for t in range(1, 7):  # arco hacia el centro
            f = t / 7
            x1, z1 = round(x * (1 - f)), round(z * (1 - f))
            p(x1, H + 6 + round(3.2 * math.sin(f * math.pi / 2)), z1, M)
    # aguja
    for y in range(H + 8, H + 14):
        p(0, y, 0, vid if y < H + 12 else luz)
        if y < H + 11:
            for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                p(i, y, k, vid if y > H + 9 else CO)
    p(0, H + 14, 0, 'end_rod[facing=up]')
    # puerta de 3 de ancho con su marco, y dos escalones
    dx, dz = ((1, 0), (0, 1), (-1, 0), (0, -1))[puerta]
    lx, lz = -dz, dx
    f = ('east', 'south', 'west', 'north')[puerta]
    for s in range(-2, 3):
        for r in (4, 5):
            for y in range(1, 6):
                x, z = dx * r + lx * s, dz * r + lz * s
                if abs(s) <= 1 and y <= 3:
                    p(x, y, z, 'air')
                elif r == 5:
                    p(x, y, z, eje(AD) if abs(s) == 2 and y < 5 else CO if y == 4 else losa(LO) if y == 5 else M)
        for y in range(1, 5):
            p(dx * 6 + lx * s, y, dz * 6 + lz * s, 'air')
    for s in (-2, 2):
        p(dx * 6 + lx * s, 1, dz * 6 + lz * s, M); p(dx * 6 + lx * s, 2, dz * 6 + lz * s, 'lantern[hanging=false,waterlogged=false]')
    X, W, Y = SITIO[n]
    # el vigía: del lado contrario a donde se sale
    sal = math.radians(fin + a0 + 12)
    vx, vz = -4.6 * math.cos(sal), -4.6 * math.sin(sal)
    vx, vz = math.floor(vx) + .5, math.floor(vz) + .5
    # mira hacia el centro... un poco de lado, para no quedar viendo al pilar
    giro = math.degrees(math.atan2(-(-vx), -vz))
    PUESTO[n] = [round(X + vx, 1), Y + H + 1, round(W + vz, 1), round(giro) % 360]
    return {(X + x, Y + y, W + z): b for (x, y, z), b in B.items()}


def puerta_de(n):
    S = np.load('/tmp/m/suelo.npz'); T, A = S['T'], S['A']
    cam = np.isin(T, [i for i, s in enumerate(ids) if s in ('dirt_path', 'gravel', 'stone_bricks', 'polished_andesite', 'smooth_stone', 'polished_diorite', 'cobblestone', 'andesite', 'packed_mud', 'smooth_sandstone', 'smooth_quartz')])
    x, z, y = SITIO[n]; i, j = x + 1536, z + 1536
    v = []
    for q, (dx, dz) in enumerate(((1, 0), (0, 1), (-1, 0), (0, -1))):
        k = next((k for k in range(7, 60) if cam[i + dx * k - 1:i + dx * k + 2, j + dz * k - 1:j + dz * k + 2].any()), 99)
        v.append((k + 3 * abs(int(A[i + dx * 8, j + dz * 8]) - y), q))
    return min(v)[1]


def todas():
    T = {}
    for n in SITIO:
        T[n] = torre(n, puerta_de(n))
    return T


def escribe(T, f):
    L = []
    for t in T.values():
        for (x, y, z), b in sorted(t.items(), key=lambda q: q[0][1]):
            a = mapa(x, y, z)
            if y - 0 and b.split('[')[0] == a:
                continue
            L.append((x, y, z, b, a))
    usa = sorted({q[3] for q in L} | {q[4] for q in L}); num = {k: i for i, k in enumerate(usa)}
    b = struct.pack('>H', len(usa))
    for k in usa:
        t = ('minecraft:' + k).encode(); b += struct.pack('>H', len(t)) + t
    b += struct.pack('>i', len(L)) + b''.join(struct.pack('>hhhHH', x, y, z, num[n], num[a]) for x, y, z, n, a in L)
    open(f, 'wb').write(gzip.compress(b, 9, mtime=0)); print(len(L), 'bloques', os.path.getsize(f))


if __name__ == '__main__':
    T = todas()
    escribe(T, os.path.join(AQ, 'torres.bin'))
    json.dump([{'zona': n, 'x': SITIO[n][0], 'y': SITIO[n][2], 'z': SITIO[n][1], 'vigia': PUESTO[n]} for n in SITIO], open(os.path.join(AQ, 'torres.json'), 'w'))
    print(PUESTO); pickle.dump((T, SITIO), open('/tmp/m/torres.pkl', 'wb'))
