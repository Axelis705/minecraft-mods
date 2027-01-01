#!/usr/bin/env python3
"""Rediseño del centro comercial de Meridian Vale: plaza de cajas, 16 locales para jugadores, 4 jardines de las estaciones y adornos.
Lee /tmp/m/mall.pkl (bloques del mundo de Axel, no va en el repo) y escribe data/axelismon/mercado.bin: solo lo que cambia, con lo que había antes."""
import json, os, sys, math, random, pickle, re
import numpy as np
sys.path.insert(0, '/tmp/m')
V0, BL, SL, n0, _, _, (X0, Y0, Z0) = pickle.load(open('/tmp/m/mall.pkl', 'rb'))
V = V0.copy(); ids = {s: i for i, s in enumerate(n0)}; nom = list(n0)
CX, CZ, P = -164, 510, 92  # centro y altura del piso
R = random.Random(7)


def id_(s):
    if s not in ids:
        ids[s] = len(nom); nom.append(s)
    return ids[s]


def pon(x, y, z, s):
    V[y - Y0, z - Z0, x - X0] = id_(s)


def lee(x, y, z):
    return nom[V[y - Y0, z - Z0, x - X0]]


def est(b, lado='bottom', f='north', forma='straight'):
    return f'{b}[facing={f},half={lado},shape={forma},waterlogged=false]'


def losa(b, t='bottom'):
    return f'{b}[type={t},waterlogged=false]'


def hoja(b):
    return f'{b}[distance=1,persistent=true,waterlogged=false]'


CADENA = 'chain[axis=y,waterlogged=false]'
FAROL = 'lantern[hanging=true,waterlogged=false]'
FAROL_P = 'lantern[hanging=false,waterlogged=false]'
CERCA = lambda b: f'{b}[east=false,north=false,south=false,waterlogged=false,west=false]'
VARA = lambda f='up': f'end_rod[facing={f}]'
LUZ = 'pearlescent_froglight[axis=y]'
LUZA = 'ochre_froglight[axis=y]'
LUZV = 'verdant_froglight[axis=y]'
OP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


class Vista:
    """Un cuarto del lugar, siempre dibujado como si fuera el del noroeste."""
    def __init__(s, este=False, sur=False):
        s.e, s.s = este, sur

    def p(s, x, z):
        return (2 * CX - x if s.e else x, 2 * CZ - z if s.s else z)

    def t(s, b):
        def g(m):
            f = m.group(1)
            if s.e and f in ('east', 'west') or s.s and f in ('north', 'south'):
                f = OP[f]
            return 'facing=' + f
        return re.sub(r'facing=(\w+)', g, b)

    def pon(s, x, y, z, b):
        a, c = s.p(x, z); pon(a, y, c, s.t(b))

    def lee(s, x, y, z):
        a, c = s.p(x, z); return lee(a, y, c)


CUARTOS = {'NO': Vista(), 'NE': Vista(True), 'SO': Vista(False, True), 'SE': Vista(True, True)}

# ---------------------------------------------------------------- locales
t = V0[P - Y0:108 - Y0, 416 - Z0:451 - Z0, -202 - X0:-179 - X0].copy()  # [y, fondo, ancho]: el local morado, que está limpio
LOCALES = []
COLOR = {('NO', 'v2'): 'gray', ('NO', 'v3'): 'purple', ('NE', 'v3'): 'green', ('NE', 'v2'): 'white', ('SO', 'v2'): 'yellow', ('SO', 'v3'): 'orange', ('SE', 'v3'): 'red', ('SE', 'v2'): 'blue',
         ('NO', 'h2'): 'magenta', ('NO', 'h3'): 'black', ('SO', 'h3'): 'brown', ('SO', 'h2'): 'cyan', ('NE', 'h2'): 'lime', ('NE', 'h3'): 'light_gray', ('SE', 'h3'): 'light_blue', ('SE', 'h2'): 'pink'}
QUITA = {'v2': range(431, 435), 'h2': list(range(431, 436)) + list(range(439, 442)), 'v3': (), 'h3': ()}


def limpia(v, x0, x1, z0, z1, y0=P + 1, y1=106):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(y0, y1 + 1):
                v.pon(x, y, z, 'air')
            v.pon(x, P, z, 'polished_diorite')


def local(q, cual):
    v, c = CUARTOS[q], COLOR[q, cual]
    filas = [i for i in range(35) if 416 + i not in QUITA[cual]]
    for k, i in enumerate(filas):
        for a in range(23):
            x, z = (-202 + a - (25 if cual == 'v2' else 0), 416 + k) if cual[0] == 'v' else (-258 + k, 472 + a - (25 if cual == 'h2' else 0))
            for j in range(16):
                s = nom[t[j, i, a]]
                if s == 'waxed_cut_copper' or j == 15:
                    continue
                if s == 'purple_concrete':
                    s = c + '_concrete'
                elif s == 'white_concrete' and c in ('white', 'light_gray'):
                    s = 'gray_concrete' if c == 'white' else 'white_concrete'
                elif s == 'pumpkin':
                    s = 'potted_' + R.choice(['fern', 'poppy', 'azalea_bush', 'blue_orchid', 'allium', 'cornflower', 'pink_tulip', 'oxeye_daisy'])
                elif s == 'bookshelf' and j > 3:
                    s = 'bookshelf'
                v.pon(x, P + j, z, s)
    fondo = len(filas)
    if cual[0] == 'v':
        x = -202 - (25 if cual == 'v2' else 0)
        a, b = v.p(x + 2, 417), v.p(x + 20, 416 + fondo - 1)
    else:
        z = 472 - (25 if cual == 'h2' else 0)
        a, b = v.p(-257, z + 2), v.p(-258 + fondo - 1, z + 20)
    LOCALES.append((c, min(a[0], b[0]), P, min(a[1], b[1]), max(a[0], b[0]), 105, max(a[1], b[1])))


# ---------------------------------------------------------------- piezas
def flor(v, x, y, z, f):
    if f in ('peony', 'lilac', 'rose_bush', 'sunflower'):
        v.pon(x, y, z, f + '[half=lower]'); v.pon(x, y + 1, z, f + '[half=upper]')
    else:
        v.pon(x, y, z, f)


def copa(v, x, y, z, rx, ry, hojas, hueco=.0):
    for i in range(-rx, rx + 1):
        for k in range(-rx, rx + 1):
            for j in range(-ry, ry + 1):
                d = (i * i + k * k) / (rx + .3) ** 2 + j * j / (ry + .3) ** 2
                if d <= 1 - (.28 * R.random()) and R.random() >= hueco and y + j <= 106 and v.lee(x + i, y + j, z + k) == 'air':
                    v.pon(x + i, y + j, z + k, hoja(R.choice(hojas)))


def lampara(v, x, z, luz=LUZ, abajo=102):
    """cuelga del techo"""
    for y in range(abajo + 1, 107):
        if v.lee(x, y, z) != 'air':
            return
    for y in range(abajo + 1, 107):
        v.pon(x, y, z, CADENA)
    v.pon(x, abajo, z, luz)
    v.pon(x, abajo - 1, z, 'quartz_slab[type=top,waterlogged=false]')


def farola(v, x, z, luz=LUZA):
    v.pon(x, P + 1, z, 'polished_blackstone_bricks')
    for y in (2, 3, 4):
        v.pon(x, P + y, z, CERCA('dark_oak_fence'))
    v.pon(x, P + 5, z, luz)
    v.pon(x, P + 6, z, losa('smooth_quartz_slab'))


def banca(v, x, z, mira, largo=3, mad='cherry'):
    """mira: hacia dónde se sienta uno"""
    f = OP[mira]
    for i in range(-(largo // 2), largo // 2 + 1):
        a, c = (x + i, z) if mira in ('north', 'south') else (x, z + i)
        v.pon(a, P + 1, c, est(mad + '_stairs', f=f))


# ---------------------------------------------------------------- jardines de las estaciones (las 4 esquinas)
EST = {
    'NO': dict(hojas=['cherry_leaves'], tronco='cherry_log', mad='cherry', suelo=['grass_block[snowy=false]', 'grass_block[snowy=false]', 'moss_block'], camino=['pink_glazed_terracotta[facing=north]', 'polished_granite'],
               flores=['pink_tulip', 'allium', 'pink_petals[facing=north,flower_amount=4]', 'peony', 'lilac'], luz=LUZ, arb=['azalea', 'flowering_azalea']),
    'NE': dict(hojas=['oak_leaves', 'flowering_azalea_leaves', 'azalea_leaves'], tronco='oak_log', mad='bamboo', suelo=['grass_block[snowy=false]', 'grass_block[snowy=false]', 'moss_block'], camino=['smooth_sandstone', 'cut_sandstone'],
               flores=['dandelion', 'sunflower', 'oxeye_daisy', 'rose_bush', 'poppy'], luz=LUZV, arb=['flowering_azalea', 'azalea']),
    'SO': dict(hojas=['mangrove_leaves', 'acacia_leaves'], tronco='dark_oak_log', mad='mangrove', suelo=['podzol[snowy=false]', 'coarse_dirt', 'rooted_dirt'], camino=['packed_mud', 'mud_bricks'],
               flores=['orange_tulip', 'red_tulip', 'dead_bush', 'fern', 'torchflower'], luz=LUZA, arb=['pumpkin', 'hay_block[axis=y]']),
    'SE': dict(hojas=['spruce_leaves'], tronco='spruce_log', mad='spruce', suelo=['snow_block', 'snow_block', 'powder'], camino=['packed_ice', 'polished_diorite'],
               flores=['blue_orchid', 'cornflower', 'lily_of_the_valley', 'white_tulip'], luz=LUZ, arb=['blue_ice', 'packed_ice'])}
OTONO = ['orange_wool', 'orange_terracotta', 'red_wool', 'yellow_wool', 'orange_wool']


def jardin(q):
    v, e = CUARTOS[q], EST[q]
    limpia(v, -258, -228, 416, 446)
    ox, oz = -244, 430  # el árbol grande
    for x in range(-258, -227):
        for z in range(416, 447):
            d = math.hypot(x - ox, z - oz)
            an = math.atan2(z - oz, x - ox)
            # caminos: un anillo y una diagonal que baja a la entrada; y salidas a los pasillos de atrás
            cam = 7.6 < d < 10.2 or abs((x - ox) - (z - oz)) <= 1.6 and x > ox + 8 or abs(z - oz) <= 1 and x < ox - 8 or abs(x - ox) <= 1 and z < oz - 8
            if cam:
                v.pon(x, P, z, e['camino'][0 if R.random() < .5 else 1])
                continue
            s = R.choice(e['suelo'])
            v.pon(x, P, z, 'snow_block' if s == 'powder' else s)
            if d < 3.2:
                continue
            r = R.random()
            if q == 'SE' and r > .45:
                v.pon(x, P + 1, z, 'white_carpet')
            if r < .20:
                f = R.choice(e['flores'])
                if q == 'SE':
                    v.pon(x, P, z, 'grass_block[snowy=false]')
                flor(v, x, P + 1, z, f)
            elif r < .27 and q != 'SE':
                v.pon(x, P + 1, z, 'short_grass' if q != 'SO' else 'fern')
    # árbol grande: raíces, tronco y copa en varias nubes
    for i, k in ((0, 0), (1, 0), (0, 1), (1, 1)):
        for y in range(P + 1, P + 11):
            v.pon(ox + i, y, oz + k, e['tronco'] + '[axis=y]')
    for i, k, ax in ((-1, 0, 'x'), (2, 1, 'x'), (1, -1, 'z'), (0, 2, 'z')):
        v.pon(ox + i, P + 1, oz + k, e['tronco'] + f'[axis={ax}]')
        v.pon(ox + i, P + 7, oz + k, e['tronco'] + f'[axis={ax}]')
    nubes = [(0, 11, 0, 5, 2), (-4, 9, -2, 3, 2), (5, 9, 2, 3, 2), (2, 10, -5, 3, 2), (-2, 9, 5, 3, 2)]
    if q == 'SE':
        nubes = [(0, 13, 0, 2, 1), (0, 11, 0, 3, 1), (0, 9, 0, 4, 1), (0, 7, 0, 5, 1), (0, 5, 0, 6, 1)]
    for i, j, k, rx, ry in nubes:
        copa(v, ox + i, P + j, oz + k, rx, ry, e['hojas'])
    if q == 'SO':  # otoño: se pintan las hojas
        for x in range(ox - 9, ox + 11):
            for z in range(oz - 9, oz + 10):
                for y in range(P + 5, 107):
                    if 'leaves' in v.lee(x, y, z):
                        v.pon(x, y, z, R.choice(OTONO) if R.random() < .8 else hoja('mangrove_leaves'))
    if q == 'SE':
        for x in range(ox - 7, ox + 9):
            for z in range(oz - 7, oz + 9):
                for y in range(P + 4, 106):
                    if 'leaves' in v.lee(x, y, z) and v.lee(x, y + 1, z) == 'air':
                        v.pon(x, y + 1, z, 'white_carpet')
    for i, k in ((-4, 3), (4, -3), (3, 4), (-3, -4), (5, 1), (-5, -1)):  # faroles en el árbol
        y = P + 9
        while y > P + 3 and v.lee(ox + i, y, oz + k) != 'air':
            y -= 1
        if v.lee(ox + i, y + 1, oz + k) != 'air':
            v.pon(ox + i, y, oz + k, FAROL if q != 'SE' else 'soul_lantern[hanging=true,waterlogged=false]')
    # árboles chicos
    for x, z in ((-255, 419), (-255, 443), (-232, 419), (-253, 431 - 12)):
        if v.lee(x, P, z) in e['camino']:
            continue
        for y in range(P + 1, P + 5):
            v.pon(x, y, z, e['tronco'] + '[axis=y]')
        copa(v, x, P + 6, z, 2, 1 if q != 'SE' else 2, e['hojas'] if q != 'SO' else ['acacia_leaves'])
        if q == 'SO':
            for i in range(-2, 3):
                for k in range(-2, 3):
                    for y in range(P + 5, P + 8):
                        if 'leaves' in v.lee(x + i, y, z + k):
                            v.pon(x + i, y, z + k, R.choice(OTONO))
    # arbustos, bancas alrededor del anillo y farolas
    for a in range(0, 360, 30):
        x, z = round(ox + 12 * math.cos(math.radians(a + 15))), round(oz + 12 * math.sin(math.radians(a + 15)))
        if -258 <= x <= -228 and 416 <= z <= 446 and v.lee(x, P, z) not in e['camino']:
            v.pon(x, P + 1, z, R.choice(e['arb'])); v.pon(x, P + 2, z, 'air')
    for x, z, m in ((ox - 11, oz - 4, 'east'), (ox + 1, oz + 11, 'north'), (ox + 12, oz - 5, 'west'), (ox - 5, oz - 11, 'south')):
        for i in range(-2, 3):
            a, c = (x + i, z) if m in ('north', 'south') else (x, z + i)
            v.pon(a, P, c, e['camino'][1]); v.pon(a, P + 1, c, 'air'); v.pon(a, P + 2, c, 'air')
        banca(v, x, z, m, 3, e['mad'])
    for a in (45 + 22, 135, 180 + 25, 270 + 22, 340):
        x, z = round(ox + 11 * math.cos(math.radians(a))), round(oz + 11 * math.sin(math.radians(a)))
        farola(v, x, z, e['luz'])
    # la entrada: un arco
    for (x, z) in ((-230, 450), (-226, 446 + 0)):
        pass
    for x, z in ((-240, 418), (-250, 424), (-234, 424), (-250, 440), (-238, 442), (-231, 434)):
        if v.lee(x, 104, z) == 'air':
            lampara(v, x, z, e['luz'], 104)


# ---------------------------------------------------------------- plaza de las cajas
def disco(r, f):
    for i in range(-int(r) - 1, int(r) + 2):
        for k in range(-int(r) - 1, int(r) + 2):
            d = math.hypot(i, k)
            if d <= r + .4:
                f(CX + i, CZ + k, d, i, k)


CAJAS = []
TEMA = {'comun': ('stripped_oak_log[axis=y]', 'orange_stained_glass', 'copper', LUZA, 'orange_terracotta'), 'rara': ('light_blue_concrete', 'light_blue_stained_glass', 'x', LUZ, 'blue_concrete'),
        'epica': ('purpur_block', 'purple_stained_glass', 'x', LUZ, 'purple_concrete'), 'evento': ('pink_concrete', 'pink_stained_glass', 'x', LUZ, 'magenta_concrete')}


def plaza():
    def suelo(x, z, d, i, k):
        for y in range(P + 1, 104):
            s = lee(x, y, z)
            if s != 'air' and 'cherry' not in s:
                pon(x, y, z, 'air')
        an = math.degrees(math.atan2(k, i)) % 360
        if d > 19.5:
            s = 'dark_prismarine'
        elif d > 18.5:
            s = 'gold_block' if round(an) % 15 < 3 else 'smooth_quartz'
        elif d > 17.5:
            s = 'dark_prismarine'
        elif d > 9.5:  # sol de 16 rayos
            q = (an + 11.25) % 22.5 - 11.25
            s = 'prismarine_bricks' if abs(q) < 11.25 * (1 - (d - 9.5) / 9) else ('calcite' if (i + k) % 2 else 'polished_diorite')
        else:
            s = 'smooth_quartz'
        pon(x, P, z, s)
    disco(21, suelo)
    for a in range(0, 360, 15):  # luces en el piso
        x, z = round(CX + 16 * math.cos(math.radians(a + 7.5))), round(CZ + 16 * math.sin(math.radians(a + 7.5)))
        pon(x, P, z, 'sea_lantern')

    def agua(x, z, d, i, k):
        puente = abs(i) <= 1 or abs(k) <= 1
        if 7.5 < d <= 8.5:
            pon(x, P, z, 'smooth_quartz')
            if not puente:
                pon(x, P + 1, z, losa('smooth_quartz_slab'))
        elif 4.5 < d <= 7.5:
            if puente:
                pon(x, P, z, 'smooth_quartz' if abs(i) == 1 or abs(k) == 1 else 'gold_block' if (abs(i) + abs(k)) % 2 else 'quartz_bricks')
            else:
                pon(x, P - 1, z, 'sea_lantern' if (i * 3 + k * 5) % 7 == 0 else 'dark_prismarine')
                pon(x, P, z, 'water[level=0]')
                if R.random() < .16:
                    pon(x, P + 1, z, 'lily_pad')
        elif d <= 4.5:  # la isla del centro, en dos escalones
            if d > 3.4:
                pon(x, P, z, 'dark_prismarine')
            elif d > 2.3:
                f = ('west' if i < 0 else 'east') if abs(i) >= abs(k) else ('north' if k < 0 else 'south')
                pon(x, P, z, 'smooth_quartz'); pon(x, P + 1, z, est('smooth_quartz_stairs', f=OP[f]) if abs(i) != abs(k) else losa('smooth_quartz_slab'))
            else:
                pon(x, P, z, 'smooth_quartz'); pon(x, P + 1, z, LUZA if abs(i) == 1 and abs(k) == 1 else 'gold_block' if d < 1.5 else 'chiseled_quartz_block')
    disco(9, agua)
    CAJAS.append(('legendaria', CX, P + 2, CZ, 'south', False))
    # 4 pilares dorados alrededor del centro, con su luz
    for i, k in ((-6, -6), (6, -6), (-6, 6), (6, 6)):
        for y in range(P, P + 1):
            pon(CX + i, y, CZ + k, 'chiseled_quartz_block')
        for y in range(P + 1, P + 5):
            pon(CX + i, y, CZ + k, 'quartz_pillar[axis=y]')
        pon(CX + i, P + 5, CZ + k, 'gold_block'); pon(CX + i, P + 6, CZ + k, LUZA); pon(CX + i, P + 7, CZ + k, VARA())
    # corona colgada de la cúpula
    for a in range(0, 360, 6):
        x, z = round(CX + 5 * math.cos(math.radians(a))), round(CZ + 5 * math.sin(math.radians(a)))
        pon(x, 103, z, 'gold_block' if (x + z) % 3 else LUZ)
        if (x * 7 + z) % 4 == 0:
            pon(x, 102, z, FAROL); pon(x, 104, z, VARA())
    for i, k in ((5, 0), (-5, 0), (0, 5), (0, -5)):
        y = 104
        while y < Y0 + V.shape[0] - 1 and lee(CX + i, y, CZ + k) in ('air', VARA()):
            pon(CX + i, y, CZ + k, CADENA); y += 1
    # las otras 4 cajas, en las diagonales y mirando al centro
    for (i, k), tipo in zip(((-1, -1), (1, -1), (1, 1), (-1, 1)), ('comun', 'rara', 'epica', 'evento')):
        b, vid, _, luz, orla = TEMA[tipo]
        px, pz = CX + i * 10, CZ + k * 10
        for a in range(-3, 4):
            for c in range(-3, 4):
                d = math.hypot(a, c)
                x, z = px + a, pz + c
                if d <= 3.2:
                    pon(x, P, z, orla if d > 2.3 else b)
                    if d <= 1.5:
                        pon(x, P + 1, z, luz if a == 0 and c == 0 else losa('smooth_quartz_slab') if abs(a) + abs(c) == 2 else b)
        pon(px, P + 1, pz, luz)
        CAJAS.append((tipo, px, P + 2, pz, {(-1, -1): 'south', (1, -1): 'west', (1, 1): 'north', (-1, 1): 'east'}[i, k], True))
        # respaldo en abanico, por fuera
        for a, c, h in ((3, 3, 6), (4, 1, 5), (1, 4, 5), (4, -1, 3), (-1, 4, 3), (4, 2, 5), (2, 4, 5), (4, 0, 4), (0, 4, 4), (4, 3, 5), (3, 4, 5)):
            x, z = px + i * a, pz + k * c
            pon(x, P, z, orla)
            for y in range(1, h):
                pon(x, P + y, z, vid if y > 1 else 'smooth_quartz')
            pon(x, P + h, z, losa('smooth_quartz_slab') if (a, c) != (3, 3) else 'gold_block')
        pon(px + i * 3, P + 7, pz + k * 3, VARA())
        for a, c in ((4, -2), (-2, 4)):
            x, z = px + i * a, pz + k * c
            pon(x, P + 1, z, 'smooth_quartz'); pon(x, P + 2, z, 'flowering_azalea')


# ---------------------------------------------------------------- avenidas
def jardinera(x, z, largo_x, flores, hojas, luz):
    """macetón de 3 x 9 con flores, un arbolito y dos farolas"""
    v = CUARTOS['NO']
    for a in range(-4, 5):
        for c in (-1, 0, 1):
            x1, z1 = (x + a, z + c) if largo_x else (x + c, z + a)
            borde = abs(a) == 4 or c != 0
            if abs(a) == 4 and c != 0:
                pon(x1, P + 1, z1, 'smooth_quartz'); pon(x1, P + 2, z1, losa('smooth_quartz_slab'))
            elif borde:
                f = {(True, 0): 0}.get((largo_x, 9))
                lado = ('north' if c < 0 else 'south') if largo_x else ('west' if c < 0 else 'east')
                if c == 0:
                    lado = ('west' if a < 0 else 'east') if largo_x else ('north' if a < 0 else 'south')
                pon(x1, P + 1, z1, est('smooth_quartz_stairs', f=OP[lado]) if abs(a) in (1, 2) and c else 'smooth_quartz')
            else:
                pon(x1, P + 1, z1, 'grass_block[snowy=false]')
                if a == 0:
                    for y in range(2, 5):
                        pon(x1, P + y, z1, 'cherry_log[axis=y]' if hojas == ['cherry_leaves'] else 'oak_log[axis=y]')
                    copa(v, x1, P + 6, z1, 2, 1, hojas)
                elif abs(a) == 3:
                    pon(x1, P + 2, z1, CERCA('dark_oak_fence')); pon(x1, P + 3, z1, CERCA('dark_oak_fence')); pon(x1, P + 4, z1, luz)
                    pon(x1, P + 5, z1, losa('smooth_quartz_slab'))
                else:
                    flor(v, x1, P + 2, z1, R.choice(flores))


def guirnalda(x0, x1, z, eje_x, hojas):
    """hojas y faroles de lado a lado de la avenida, colgando un poco en medio"""
    for a in range(x0, x1 + 1):
        m = (a - x0) / (x1 - x0); y = 105 - round(3.2 * 4 * m * (1 - m))
        x, c = (a, z) if eje_x else (z, a)
        if lee(x, y, c) != 'air':
            continue
        pon(x, y, c, hoja(R.choice(hojas)))
        if (a - x0) % 4 == 2 and lee(x, y - 1, c) == 'air':
            pon(x, y - 1, c, FAROL)
    for a in (x0, x1):
        x, c = (a, z) if eje_x else (z, a)
        if lee(x, 106, c) == 'air':
            pon(x, 106, c, CADENA)


def avenidas():
    FL = [(['pink_tulip', 'allium', 'pink_petals[facing=north,flower_amount=4]'], ['cherry_leaves'], LUZ), (['dandelion', 'oxeye_daisy', 'poppy'], ['flowering_azalea_leaves', 'azalea_leaves'], LUZA)]
    for k, d in enumerate((30, 48, 66, 84)):
        f = FL[k % 2]
        for s in (-1, 1):
            jardinera(CX + s * d, CZ, True, *f)
            jardinera(CX, CZ + s * d, False, *f)
            if d < 84:
                guirnalda(CZ - 11, CZ + 11, CX + s * (d + 9), False, f[1])
                guirnalda(CX - 11, CX + 11, CZ + s * (d + 9), True, f[1])


# ---------------------------------------------------------------- un rincón distinto en cada cuarto
def rincon(q):
    v = CUARTOS[q]
    ox, oz = -202, 476
    for x in range(-214, -180):  # quita la banca que estaba ahí
        for z in range(467, 487):
            for y in (P + 1, P + 2):
                if any(s in v.lee(x, y, z) for s in ('warped_stairs', 'spruce_log')):
                    v.pon(x, y, z, 'air')

    def piso(r, f):
        for i in range(-r, r + 1):
            for k in range(-r, r + 1):
                d = math.hypot(i, k)
                if d <= r + .3:
                    f(ox + i, oz + k, d, i, k)
    if q == 'NO':  # glorieta de flores
        def f(x, z, d, i, k):
            if d > 6.5:
                v.pon(x, P, z, 'pink_terracotta')
            elif d > 5.4:
                v.pon(x, P + 1, z, 'smooth_quartz' if abs(i) != abs(k) else LUZ)
            else:
                v.pon(x, P, z, 'dirt'); v.pon(x, P + 1, z, 'grass_block[snowy=false]')
                if d > .9:
                    flor(v, x, P + 2, z, ['allium', 'pink_tulip', 'lilac', 'white_tulip', 'peony', 'pink_petals[facing=north,flower_amount=4]'][int(d * 1.2 + math.degrees(math.atan2(k, i)) / 60) % 6])
        piso(7, f)
        for y in range(2, 8):
            v.pon(ox, P + y, oz, 'cherry_log[axis=y]')
        copa(v, ox, P + 9, oz, 4, 2, ['cherry_leaves'])
        for i, k in ((3, 0), (-3, 0), (0, 3), (0, -3)):
            v.pon(ox + i, P + 6, oz + k, FAROL)
        for a, c, m in ((0, -9, 'south'), (0, 9, 'north'), (-9, 0, 'east'), (9, 0, 'west')):
            banca(v, ox + a, oz + c, m)
    elif q == 'NE':  # cafetería con sombrillas
        piso(9, lambda x, z, d, i, k: v.pon(x, P, z, 'dark_oak_planks' if d > 8.3 else 'spruce_planks' if (i // 2 + k // 2) % 2 else 'oak_planks'))
        for (a, c), col in zip(((-5, -4), (4, -5), (5, 4), (-4, 5)), ('red', 'yellow', 'lime', 'light_blue')):
            x, z = ox + a, oz + c
            for y in (1, 2, 3):
                v.pon(x, P + y, z, CERCA('birch_fence'))
            for i in range(-2, 3):
                for k in range(-2, 3):
                    if abs(i) + abs(k) < 4:
                        v.pon(x + i, P + 4, z + k, (col if (abs(i) + abs(k)) % 2 == 0 else 'white') + '_wool' if abs(i) + abs(k) else LUZ)
            v.pon(x, P + 5, z, col + '_carpet')
            for i, k, f in ((-2, 0, 'west'), (2, 0, 'east'), (0, -2, 'north'), (0, 2, 'south')):
                v.pon(x + i, P + 1, z + k, est('cherry_stairs', f=f))
            for i, k in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                v.pon(x + i, P + 1, z + k, 'spruce_slab[type=top,waterlogged=false]')
            v.pon(x - 1, P + 2, z, 'potted_' + R.choice(['poppy', 'dandelion', 'allium'])); v.pon(x + 1, P + 2, z, 'candle[candles=3,lit=true,waterlogged=false]')
        for i in range(-1, 2):  # la barra, en medio
            for k in range(-1, 2):
                v.pon(ox + i, P + 1, oz + k, 'air' if i == k == 0 else 'stripped_cherry_log[axis=y]')
                v.pon(ox + i, P + 5, oz + k, 'pink_wool' if (i + k) % 2 else 'white_wool')
        for i, k in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            for y in (2, 3, 4):
                v.pon(ox + i, P + y, oz + k, CERCA('cherry_fence'))
        v.pon(ox, P + 1, oz, 'barrel[facing=up,open=false]'); v.pon(ox, P + 4, oz, FAROL); v.pon(ox, P + 6, oz, 'cake[bites=0]')
        v.pon(ox + 1, P + 2, oz, 'cake[bites=0]'); v.pon(ox - 1, P + 2, oz, 'potted_azalea_bush'); v.pon(ox, P + 2, oz - 1, 'candle[candles=2,lit=true,waterlogged=false]')
    elif q == 'SO':  # escenario para eventos
        for i in range(-8, 9):
            for k in range(-4, 5):
                x, z = ox + i, oz + k
                v.pon(x, P + 1, z, 'dark_oak_planks' if (i % 4) else 'stripped_dark_oak_log[axis=z]')
                if k == 4:
                    v.pon(x, P + 1, z, LUZA if i % 4 == 0 else 'polished_blackstone_bricks')
                if k == -4:
                    for y in range(2, 9):
                        v.pon(x, P + y, z, ('red_wool' if i % 2 else 'red_concrete') if abs(i) < 8 else 'dark_oak_log[axis=y]')
                if k == -3 and abs(i) in (6, 7):
                    for y in range(2, 9):
                        v.pon(x, P + y, z, 'red_wool')
                if k in (-3, -2, -1) or k == 0:
                    v.pon(x, P + 9, z, 'dark_oak_planks')
                if k == -4:
                    v.pon(x, P + 9, z, 'dark_oak_planks')
                if k == 1:
                    v.pon(x, P + 9, z, 'gold_block' if i % 2 else 'red_concrete')
                    if i % 4 == 0:
                        v.pon(x, P + 8, z, FAROL)
        for i in (-8, 8):
            for y in range(2, 9):
                v.pon(ox + i, P + y, oz + 1, 'dark_oak_log[axis=y]')
        for i in range(-1, 2):
            v.pon(ox + i, P + 1, oz + 5, est('dark_oak_stairs', f='north'))
        v.pon(ox - 5, P + 2, oz - 2, 'jukebox[has_record=false]'); v.pon(ox + 5, P + 2, oz - 2, 'note_block[instrument=harp,note=0,powered=false]')
        v.pon(ox + 4, P + 2, oz - 2, 'note_block[instrument=harp,note=0,powered=false]')
        for fila in (8, 10):
            for s in (-1, 1):
                for i in range(2, 7):
                    v.pon(ox + s * i, P + 1, oz + fila, est('cherry_stairs', f='south'))
    else:  # estanque con puente
        def f(x, z, d, i, k):
            b = 7 + 1.2 * math.sin(3 * math.atan2(k, i))
            if d > b:
                return
            if d > b - 1.3:
                v.pon(x, P, z, R.choice(['moss_block', 'mossy_cobblestone', 'moss_block'])); v.pon(x, P + 1, z, R.choice(['mossy_cobblestone_slab[type=bottom,waterlogged=false]', 'moss_carpet', 'fern', 'azalea', 'air']))
            else:
                v.pon(x, P - 2, z, 'sea_lantern' if (i * 5 + k * 3) % 11 == 0 else 'clay'); v.pon(x, P - 1, z, 'water[level=0]'); v.pon(x, P, z, 'water[level=0]')
                if R.random() < .12:
                    v.pon(x, P + 1, z, 'lily_pad')
        piso(9, f)
        for i in range(-9, 10):
            y = P + 1 if abs(i) > 5 else P + 2
            for k in (-1, 0, 1):
                for yy in (P + 1, P + 2, P + 3):
                    v.pon(ox + i, yy, oz + k, 'air')
                if abs(i) in (9, 5):
                    v.pon(ox + i, P + 1 if abs(i) == 9 else P + 1, oz + k, est('cherry_stairs', f='east' if i < 0 else 'west') if abs(i) == 9 else 'cherry_planks')
                elif abs(i) > 5:
                    v.pon(ox + i, P + 1, oz + k, 'cherry_planks')
                else:
                    v.pon(ox + i, P + 2, oz + k, 'cherry_slab[type=bottom,waterlogged=false]')
            if i % 3 == 0 and abs(i) < 9:
                for k in (-2, 2):
                    b = P + 1
                    v.pon(ox + i, b, oz + k, 'cherry_planks'); v.pon(ox + i, b + 1, oz + k, CERCA('cherry_fence')); v.pon(ox + i, b + 2, oz + k, FAROL_P)
        for a in (20, 110, 200, 290):
            x, z = round(ox + 9 * math.cos(math.radians(a))), round(oz + 9 * math.sin(math.radians(a)))
            farola(v, x, z, LUZV)


# ---------------------------------------------------------------- todo junto
def quita_sueltos():
    # árboles y bancas que atraviesan los locales de los lados (los de en medio se quedan)
    for v in CUARTOS.values():
        for x in range(-250, -241):
            for z in range(487, 498):
                for y in range(P + 1, 107):
                    if 'cherry' in v.lee(x, y, z) or 'lantern' in v.lee(x, y, z):
                        v.pon(x, y, z, 'air')


quita_sueltos()
for q, v in CUARTOS.items():
    limpia(v, -258, -224, 416, 470)          # lo encimado de la esquina
    limpia(v, -227, -204, 416, 451)
    jardin(q)
    for c in ('v2', 'v3', 'h2', 'h3'):
        local(q, c)
    rincon(q)
avenidas()
plaza()

# luz: donde quede oscuro bajo techo, una luz metida en el piso (como las que ya traía el mapa)
from luzcalc import calcula
OSC, PISOS = 7, {'polished_diorite', 'smooth_quartz', 'dark_prismarine'}
C0, C1 = 90 - Y0, 109 - Y0


def piso_luz():
    return calcula(V[C0:C1], nom)[P + 1 - Y0 - C0]


techo = np.isin(V[107 - Y0], [ids['waxed_cut_copper']])
techo[:408 - Z0] = 0; techo[613 - Z0:] = 0
for vuelta in range(12):
    L = piso_luz().copy()
    libre = V[P + 1 - Y0] == 0
    sirve = np.isin(V[P - Y0], [ids[k] for k in PISOS if k in ids]) & libre
    zz, xx = np.mgrid[0:V.shape[1], 0:V.shape[2]]
    puso = 0
    while True:
        mal = techo & sirve & (L < OSC)
        z, x = np.nonzero(mal)
        if len(z) == 0:
            break
        i = L[z, x].argmin(); V[P - Y0, z[i], x[i]] = id_('sea_lantern'); puso += 1
        L = np.maximum(L, 14 - abs(zz - z[i]) - abs(xx - x[i]))
    print('vuelta', vuelta, 'luces', puso)
    if not puso:
        break
L = piso_luz()

def escribe(f):
    import gzip, struct
    d = np.argwhere(V != V0)
    usa = sorted({int(V[tuple(i)]) for i in d} | {int(V0[tuple(i)]) for i in d}); num = {k: i for i, k in enumerate(usa)}
    b = struct.pack('>H', len(usa))
    for k in usa:
        t = ('minecraft:' + nom[k]).encode(); b += struct.pack('>H', len(t)) + t
    b += struct.pack('>i', len(d))
    # de abajo hacia arriba: lo que se apoya va después que su suelo
    b += b''.join(struct.pack('>hhhHH', x + X0, y + Y0, z + Z0, num[int(V[y, z, x])], num[int(V0[y, z, x])]) for y, z, x in d)
    open(f, 'wb').write(gzip.compress(b, 9, mtime=0)); print(f, os.path.getsize(f))


if __name__ == '__main__':
    d = np.argwhere(V != V0); print('cambian', len(d), 'bloques;', len(nom) - len(n0), 'estados nuevos; locales', len(LOCALES))
    print('luz mínima bajo techo', np.bincount(L[techo & (V[P + 1 - Y0] == 0)]))
    for l in LOCALES: print(l)
    print(CAJAS)
    pickle.dump((V, nom, LOCALES, CAJAS), open('/tmp/m/nuevo.pkl', 'wb'))
    AQ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/data/axelismon')
    escribe(os.path.join(AQ, 'mercado.bin'))
    ES = dict(gray='Gris', purple='Morado', magenta='Magenta', black='Negro', white='Blanco', green='Verde', lime='Lima', light_gray='Plata', yellow='Amarillo', orange='Naranja', cyan='Turquesa', brown='Café', blue='Azul', red='Rojo',
              pink='Rosa', light_blue='Celeste')
    json.dump([{'nombre': 'Local_' + ES[l[0]], 'min': [int(q) for q in l[1:4]], 'max': [int(q) for q in l[4:7]]} for l in LOCALES], open(os.path.join(AQ, 'locales.json'), 'w'), ensure_ascii=False, indent=1)
