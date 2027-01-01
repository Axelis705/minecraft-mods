#!/usr/bin/env python3
"""Las 9 torres del mapa: una por zona, con escalera de caracol y el vigía arriba. Escribe data/axelismon/torres.bin y torres.json.
Lee el mapa original (/tmp/mapa3d.npz, no va en el repo) solo para saber qué bloque había en cada lugar."""
import gzip, heapq, json, math, os, pickle, random, struct, sys
import numpy as np

AQ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/data/axelismon')
# x, z, altura del suelo
# lejos de las ciudades, para explorar (Axel marcó las dos primeras en el mapa). Las de antes: torres_v1.bin (adentro) y torres_v2.bin (junto al camino)
SITIO = {1: (275, 1054), 2: (-1053, 640), 3: (-1196, -372), 4: (-464, -1064), 5: (-104, -516), 6: (600, -1056), 7: (1012, -380), 8: (1104, 496), 9: (-408, 16)}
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


_s = np.load('/tmp/m/s4.npz'); _t = np.load('/tmp/m/sup.npz')
SUELO, CAM, RAS = _s['S'].astype(int), _s['cam'], _s['ras']


def _afina(x, z):
    """El pedazo más parejo a la redonda, sin moverse mucho de donde se pidió."""
    m = []
    for i in range(-26, 27, 2):
        for j in range(-26, 27, 2):
            a = SUELO[x + i + 1536 - 9:x + i + 1536 + 10, z + j + 1536 - 9:z + j + 1536 + 10]
            m.append(((a.max() - a.min()) * 5 + (a.min() < 64) * 99 + math.hypot(i, j) * .35, x + i, z + j))
    return min(m)[1:]


SITIO = {n: _afina(*q) for n, q in SITIO.items()}
# el centro queda a la altura más común del terreno de alrededor
SITIO = {n: (x, z, int(round(np.median(SUELO[x + 1536 - 7:x + 1536 + 8, z + 1536 - 7:z + 1536 + 8])))) for n, (x, z) in SITIO.items()}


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


RUTA = {}
SENDA = {}
FLOR = {1: ('poppy', 'dandelion', 'azure_bluet'), 2: ('pink_tulip', 'allium', 'oxeye_daisy'), 3: ('dead_bush', 'orange_tulip', 'dandelion'), 4: ('blue_orchid', 'cornflower', 'white_tulip'),
        5: ('white_tulip', 'lily_of_the_valley', 'blue_orchid'), 6: ('allium', 'blue_orchid', 'fern'), 7: ('red_tulip', 'orange_tulip', 'dead_bush'), 8: ('dandelion', 'oxeye_daisy', 'orange_tulip'),
        9: ('oxeye_daisy', 'lily_of_the_valley', 'dandelion')}
TIERRA = ('grass_block', 'dirt', 'podzol', 'coarse_dirt', 'moss_block', 'rooted_dirt')
AIRE_O_PLANTA = ('air', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush', 'poppy', 'dandelion', 'azure_bluet', 'oxeye_daisy', 'cornflower', 'allium', 'orange_tulip', 'pink_tulip', 'red_tulip', 'white_tulip',
                 'blue_orchid', 'lily_of_the_valley', 'snow', 'pink_petals', 'brown_mushroom', 'red_mushroom', 'sweet_berry_bush')


def piso(x, z):
    return int(SUELO[x + 1536, z + 1536])


def ruta(n):
    """Por dónde se llega caminando desde el camino más cercano (de la torre hacia afuera), sin cruzar agua ni barrancos. Cuadros de 2 bloques."""
    if n in RUTA:
        return RUTA[n]
    X, W, _ = SITIO[n]; G = SUELO[::2, ::2]; C = CAM[::2, ::2]; F = RAS[::2, ::2]
    ini = ((X + 1536) // 2, (W + 1536) // 2); cola = [(0, ini)]; costo = {ini: 0}; de = {}; fin = None
    while cola:
        c, a = heapq.heappop(cola)
        if c > costo[a]:
            continue
        if F[a] and math.hypot(a[0] - ini[0], a[1] - ini[1]) > 15:
            fin = a; break
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                q = (a[0] + i, a[1] + j)
                if q == a or not (0 <= q[0] < G.shape[0] and 0 <= q[1] < G.shape[1]) or (G[q] <= 62 and not C[q]):
                    continue
                h = abs(int(G[q]) - int(G[a]))
                if h > 2:
                    continue
                k = c + math.hypot(i, j) * (1 + h * 1.6)
                if k < costo.get(q, 1e9):
                    costo[q] = k; de[q] = a; heapq.heappush(cola, (k, q))
    l = [fin]
    while l[-1] != ini:
        l.append(de[l[-1]])
    RUTA[n] = [(a * 2 - 1536, b * 2 - 1536) for a, b in reversed(l)]; return RUTA[n]


def camino_de(n):
    """El punto de la ruta a unos 24 bloques de la torre: hasta ahí llega el sendero ancho."""
    X, W, _ = SITIO[n]
    return next(q for q in ruta(n) if math.hypot(q[0] - X, q[1] - W) > 23)


def mojones(n):
    """El resto de la ruta: una vereda gastada y, cada tanto, un mojón con farol."""
    X, W, Y = SITIO[n]; R = random.Random(n * 31); M, M2, LO, ES, AD, VI, LU, CO, PI = TEMA[n]; B = {}; L = [q for q in ruta(n) if math.hypot(q[0] - X, q[1] - W) > 23]
    hecho = set(); va = 0; lado = 1; k = 0
    for q, w in zip(L, L[1:]):
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                x, z = q[0] + i, q[1] + j
                if (x, z) in hecho or CAM[x + 1536, z + 1536] or R.random() > (.62 if i == 0 or j == 0 else .22):
                    continue
                hecho.add((x, z)); h = piso(x, z); g = mapa(x, h, z)
                if h <= 62 or 'leaves' in g or 'log' in g or g == 'air':
                    continue
                B[x, h, z] = R.choice(('coarse_dirt', 'gravel', 'coarse_dirt', 'packed_mud', M))
                if mapa(x, h + 1, z) in AIRE_O_PLANTA and mapa(x, h + 1, z) != 'air':
                    B[x, h + 1, z] = 'air'
        va += math.hypot(w[0] - q[0], w[1] - q[1])
        if va < 19:
            continue
        t = (w[0] - q[0], w[1] - q[1]); d = math.hypot(*t) or 1
        for s in (lado, -lado):
            x, z = round(q[0] - t[1] / d * 3.2 * s), round(q[1] + t[0] / d * 3.2 * s); h = piso(x, z)
            if CAM[x + 1536, z + 1536] or h <= 62 or any(mapa(x, h + i, z) not in AIRE_O_PLANTA for i in range(1, 5)) or abs(h - piso(*q)) > 2 or mapa(x, h, z) == 'air':
                continue
            va = 0; lado = -s; k += 1
            B[x, h, z] = M
            if k % 4 == 0:  # cada cuarto, una bandera de la zona que se ve desde lejos
                for i in range(1, 6):
                    B[x, h + i, z] = 'spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]'
                e = (1, 0) if abs(t[1]) > abs(t[0]) else (0, 1)
                for i in (1, 2):
                    B[x + e[0] * i, h + 5, z + e[1] * i] = VI + '_wool'; B[x + e[0] * i, h + 4, z + e[1] * i] = ('white' if i == 1 else VI) + '_wool'
                B[x, h + 6, z] = 'lantern[hanging=false,waterlogged=false]'
            else:
                B[x, h + 1, z] = M2; B[x, h + 2, z] = muro(PI); B[x, h + 3, z] = 'lantern[hanging=false,waterlogged=false]'
                for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if R.random() < .5 and piso(x + i, z + j) == h and mapa(x + i, h + 1, z + j) in AIRE_O_PLANTA:
                        B[x + i, h + 1, z + j] = losa(LO)
            break
    LARGO[n] = (len(L) * 2, k)
    return B


LARGO = {}


def puerta_de(n):
    X, W, _ = SITIO[n]; x, z = camino_de(n); dx, dz = x - X, z - W
    return (0 if dx > 0 else 2) if abs(dx) > abs(dz) else (1 if dz > 0 else 3)


def campamento(n, puerta):
    """La explanada de la torre: el terreno se empareja poco a poco, con el sendero al camino, la tienda del vigía, su fogata, banderas y flores."""
    X, W, Y = SITIO[n]; R = random.Random(n * 7); B = {}
    M, M2, LO, ES, AD, VI, LU, CO, PI = TEMA[n]
    alto, tipo = {}, {}

    def p(x, y, z, b):
        B[x, y, z] = b

    def limpia(x, z, y, hasta):
        for k in range(y + 1, hasta + 1):
            a = mapa(x, k, z)
            if a != 'air':
                p(x, k, z, 'air')
    for i in range(-18, 19):
        for j in range(-18, 19):
            x, z = X + i, W + j; d = math.hypot(i, j)
            if d > 18 or CAM[x + 1536, z + 1536]:
                continue
            s = piso(x, z); f = min(1, max(0, (d - 11.5) / 6.5)); f = f * f * (3 - 2 * f)
            h = round(Y + (s - Y) * f); q = mapa(x, s, z)
            if q == 'air':
                continue
            alto[x, z], tipo[x, z] = h, q
            if h < s:
                p(x, h, z, q); limpia(x, z, h, s + 2)
            elif h > s:
                for k in range(s, h):
                    p(x, k, z, 'dirt' if q in TIERRA else q)
                p(x, h, z, q); limpia(x, z, h, h + 2)
            elif d < 14:
                limpia(x, z, s, s + 2)
    hh = lambda x, z: alto.get((x, z), piso(x, z))
    senda = lambda: R.choice([M, M2, 'gravel', 'gravel', 'coarse_dirt', 'packed_mud'])
    # anillo alrededor de la torre
    for (x, z), h in list(alto.items()):
        d = math.hypot(x - X, z - W)
        if 6.4 < d <= 8.3 or 8.3 < d <= 9 and R.random() < .45:
            p(x, h, z, senda())
    # sendero de la puerta al camino, con faroles
    dx, dz = ((1, 0), (0, 1), (-1, 0), (0, -1))[puerta]
    a, c, b = np.array([X + dx * 7, W + dz * 7.]), np.array([X + dx * 14, W + dz * 14.]), np.array(camino_de(n), float)
    if np.hypot(*(b - [X, W])) < 20:
        c = np.array([X + dx * 11, W + dz * 11.])
    pts = [(1 - t) ** 2 * a + 2 * t * (1 - t) * c + t * t * b for t in np.linspace(0, 1, 90)]; SENDA[n] = [(float(q[0]), float(q[1])) for q in pts]
    hecho = set()
    for q in pts:
        for i in range(-2, 3):
            for j in range(-2, 3):
                x, z = int(math.floor(q[0] + .5)) + i, int(math.floor(q[1] + .5)) + j
                if (x, z) in hecho or math.hypot(x - q[0], z - q[1]) > 1.55 or math.hypot(x - X, z - W) <= 6.4 or CAM[x + 1536, z + 1536]:
                    continue
                hecho.add((x, z)); h = hh(x, z); p(x, h, z, senda()); limpia(x, z, h, h + 2)
    usado = set(hecho)

    def pie(x, z, r=0):
        """¿Hay lugar? Lo aparta."""
        l = {(x + i, z + j) for i in range(-r, r + 1) for j in range(-r, r + 1)}
        if l & usado or any(CAM[i + 1536, j + 1536] for i, j in l):
            return False
        usado.update(l); return True
    largo = sum(math.hypot(pts[k + 1][0] - pts[k][0], pts[k + 1][1] - pts[k][1]) for k in range(89)); cada = 89 / max(1, largo) * 7.5; lado = 1; k = cada * .55
    while k < 88:
        q, w = pts[int(k)], pts[int(k) + 1]; t = w - q; t = t / (np.hypot(*t) or 1)
        x, z = round(q[0] - t[1] * 2.7 * lado), round(q[1] + t[0] * 2.7 * lado); lado = -lado; k += cada
        if pie(x, z) and math.hypot(x - X, z - W) > 8:
            h = hh(x, z); p(x, h + 1, z, muro(PI)); p(x, h + 2, z, muro(PI)); p(x, h + 3, z, 'lantern[hanging=false,waterlogged=false]')
    lug = lambda g, r: (X + round(r * math.cos(math.radians(puerta * 90 + g))), W + round(r * math.sin(math.radians(puerta * 90 + g))))
    nivel = lambda x, z, r: [hh(x + i, z + j) for i in range(-r, r + 1) for j in range(-r, r + 1)]

    def parejo(x, z, r):
        """Deja plano ese pedacito, a la altura que más se repite."""
        v = nivel(x, z, r); y = max(set(v), key=v.count)
        for i in range(-r, r + 1):
            for j in range(-r, r + 1):
                h = hh(x + i, z + j); q = tipo.get((x + i, z + j), 'dirt')
                if h != y:
                    for g in range(min(h, y), y):
                        p(x + i, g, z + j, 'dirt' if q in TIERRA else q)
                    p(x + i, y, z + j, q); limpia(x + i, z + j, y, max(h, piso(x + i, z + j)) + 2); alto[x + i, z + j] = y
                    for g in range(y + 1, h + 1):
                        if (x + i, g, z + j) in B:
                            p(x + i, g, z + j, 'air')
        return y
    # la tienda del vigía: dos aguas de lana, alfombra y farol
    for g in (128, 232, 150, 210):
        x, z = lug(g, 11.5)
        if pie(x, z, 3):
            y = parejo(x, z, 3); lar = abs(math.cos(math.radians(puerta * 90 + g))) > .7  # a lo largo de x o de z
            for u in range(-2, 3):
                for v in range(-3, 4):
                    al = 3 - abs(v)
                    i, j = (v, u) if not lar else (u, v)
                    if abs(v) <= 3:
                        p(x + i, y + 1 + al, z + j, (VI if (u % 2 == 0) else 'white') + '_wool')
                        if u == (2 if (lar and x < X) or (not lar and z < W) else -2) * -1:  # el fondo va cerrado
                            for t in range(1, al + 1):
                                p(x + i, y + t, z + j, 'white_wool')
                        elif abs(v) <= 2:
                            p(x + i, y + 1, z + j, VI + '_carpet')
            p(x, y + 3, z, 'lantern[hanging=true,waterlogged=false]')
            break
    # la fogata con troncos para sentarse
    for g in (232, 128, 285, 75, 255, 100):
        x, z = lug(g, 11.5)
        if pie(x, z, 2):
            y = parejo(x, z, 2)
            for i in range(-1, 2):
                for j in range(-1, 2):
                    p(x + i, y, z + j, 'coarse_dirt')
            p(x, y + 1, z, 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]')
            for i, j, e in ((-2, 0, 'z'), (2, 0, 'z'), (0, -2, 'x'), (0, 2, 'x')):
                if math.hypot(x + i - X, z + j - W) < math.hypot(x - X, z - W) - 1:
                    continue  # el lado de la torre queda libre para pasar
                for t in ((-1, 0) if e == 'z' else (0, 1)):
                    i2, j2 = (i, t) if e == 'z' else (t, j)
                    p(x + i2, y + 1, z + j2, f'stripped_spruce_log[axis={e}]')
            break
    # banderas a los lados del sendero
    for g in (-34, 34):
        x, z = lug(g, 10)
        if pie(x, z):
            h = hh(x, z); p(x, h, z, M)
            for t in range(1, 8):
                p(x, h + t, z, 'spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]')
            p(x, h + 8, z, LU + '_froglight[axis=y]')
            i, j = -dz, dx
            s = 1 if g > 0 else -1
            for t in (1, 2, 3):
                for v in (5, 6, 7):
                    if t < 3 or v != 6:
                        p(x + i * t * s, h + v, z + j * t * s, ('white' if v == 6 else VI) + '_wool')
    # mojones de piedra y provisiones
    for g, que in ((180, 'mojon'), (70, 'cosas'), (290, 'mojon'), (160, 'cosas')):
        x, z = lug(g, 13)
        if pie(x, z, 1):
            y = parejo(x, z, 1)
            if que == 'mojon':
                for i in range(-1, 2):
                    for j in range(-1, 2):
                        if abs(i) + abs(j) < 2:
                            p(x + i, y + 1, z + j, M2)
                p(x, y + 2, z, M); p(x, y + 3, z, CO); p(x, y + 4, z, losa(LO))
            else:
                p(x, y + 1, z, 'hay_block[axis=x]'); p(x + 1, y + 1, z, 'hay_block[axis=z]'); p(x, y + 2, z, 'hay_block[axis=x]')
                p(x, y + 1, z + 1, 'crafting_table'); p(x - 1, y + 1, z, 'composter[level=3]')
    # bancas viendo a la torre
    for g in (100, 260, 48, 312):
        x, z = lug(g, 9.6)
        q = (X - x, W - z); f = ('east' if q[0] > 0 else 'west') if abs(q[0]) > abs(q[1]) else ('south' if q[1] > 0 else 'north')
        l = [(x, z), (x, z + 1) if f in ('east', 'west') else (x + 1, z)]
        if not any(c in usado for c in l) and len({hh(*c) for c in l}) == 1:
            usado.update(l)
            for c in l:
                p(c[0], hh(*c) + 1, c[1], f'{ES}[facing={OP[f]},half=bottom,shape=straight,waterlogged=false]')
    # flores
    for (x, z), h in alto.items():
        d = math.hypot(x - X, z - W)
        if 9 < d < 17 and (x, z) not in usado and tipo[x, z] in TIERRA + (() if n not in (3, 7) else ('red_sand', 'sand', 'terracotta')) and B.get((x, h, z), tipo[x, z]) == tipo[x, z] and R.random() < .085:
            q = R.choice(FLOR[n])
            if tipo[x, z] not in TIERRA:
                q = 'dead_bush'
            p(x, h + 1, z, q)
    return B


def todas():
    T = {}
    for n in SITIO:
        q = puerta_de(n); T[n] = {k: b for k, b in campamento(n, q).items() if math.hypot(k[0] - SITIO[n][0], k[2] - SITIO[n][1]) > 6.4 or k[1] > SITIO[n][2] + 34}
        for (x, y, z), b in torre(n, q).items():
            T[n][x, y, z] = b
        for k, b in mojones(n).items():
            T[n].setdefault(k, b)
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
        t = (k if ':' in k else 'minecraft:' + k).encode(); b += struct.pack('>H', len(t)) + t
    b += struct.pack('>i', len(L)) + b''.join(struct.pack('>hhhHH', x, y, z, num[n], num[a]) for x, y, z, n, a in L)
    open(f, 'wb').write(gzip.compress(b, 9, mtime=0)); print(len(L), 'bloques', os.path.getsize(f))


if __name__ == '__main__':
    T = todas()
    escribe(T, os.path.join(AQ, 'torres.bin'))
    json.dump([{'zona': n, 'x': SITIO[n][0], 'y': SITIO[n][2], 'z': SITIO[n][1], 'vigia': PUESTO[n]} for n in SITIO], open(os.path.join(AQ, 'torres.json'), 'w'))
    print(SITIO, PUESTO, 'sendero (bloques, mojones):', LARGO); pickle.dump((T, SITIO), open('/tmp/m/torres.pkl', 'wb'))
