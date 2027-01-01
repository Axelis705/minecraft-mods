#!/usr/bin/env python3
"""Las paradas del viaje rápido: una en cada ciudad y otras en lugares de la isla. Escribe data/axelismon/paradas.bin y paradas.json
(el lugar, y hacia dónde está despejado para despegar). Lee el mapa original igual que torres.py."""
import json, math, os, random, sys
import numpy as np
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../torres'))
import torres as t
_s = np.load('/tmp/m/sup.npz'); A, TOP = _s['ALTO'].astype(int), _s['TOP']
O = {'N': (0, -1), 'S': (0, 1), 'E': (1, 0), 'O': (-1, 0)}
# id: (centro x, z, hacia dónde mira el frente, zona que le da el color, Pokémon, nombre si no es de ciudad). Las de ciudad van centradas en su avenida;
# las de un edificio, en su eje; las de los volcanes, a la mitad del cráter.
SITIO = {1: (88, 903, 'O', 1, 'pidgeot', ''), 2: (-557, 676, 'E', 2, 'altaria', ''), 3: (-988, 113, 'S', 3, 'skarmory', ''), 4: (-626, -583, 'S', 4, 'pelipper', ''),
         5: (-121, -945, 'O', 5, 'corviknight', ''), 6: (559, -686, 'O', 6, 'crobat', ''), 7: (877, 25, 'O', 7, 'charizard', ''), 8: (549, 667, 'O', 8, 'togekiss', ''),
         9: (118, 0, 'E', 9, 'dragonite', ''),
         10: (-33, 532, 'N', 9, 'pidgeot', 'Centro Comercial'), 11: (-1284, 641, 'E', 7, 'charizard', 'Volcán del Oeste'), 12: (1319, -373, 'O', 7, 'corviknight', 'Volcán del Norte'),
         13: (1315, 281, 'O', 7, 'skarmory', 'Volcán del Este'), 14: (-395, 252, 'N', 4, 'pelipper', 'Santuario de la Lluvia'), 15: (-392, -393, 'N', 8, 'dragonite', 'Santuario del Sol'),
         16: (398, -410, 'O', 6, 'crobat', 'Santuario de la Luna'), 17: (389, 302, 'N', 5, 'togekiss', 'Santuario del Vendaval'), 18: (-690, 27, 'S', 3, 'altaria', 'El Templo')}
H = lambda u: 7 * (lambda q: q * q * (3 - 2 * q))(min(1, u / .25)) + 43 * max(0, (u - .15) / .85) ** 1.5
S = lambda u: 52 * max(0, (u - .12) / .88) ** 1.7


def rumbo(x, z, y, frente):
    """Hacia dónde se despega: de frente si está libre; si no, lo menos torcido que se pueda (grados de Minecraft: 0 sur, 90 oeste)."""
    m = []
    for d in range(-75, 90, 15):
        g = (frente + d) % 360; r = math.radians(g); dx, dz = -math.sin(r), math.cos(r); libre = 99
        for u in np.linspace(.1, 1, 40):
            s, h = S(u), H(u)
            for l in range(-4, 5):
                for f in (-3, 0, 3):
                    i, j = round(x + dx * (s + f) - dz * l), round(z + dz * (s + f) + dx * l)
                    libre = min(libre, y + h - A[i + 1536, j + 1536] if math.hypot(i - x, j - z) > 5.5 else 99)
        m.append((min(libre, 6), -abs(d), libre, g))
    return max(m)


def parada(n):
    x0, z0, fr, tema, pk, nombre = SITIO[n]; M, M2, LO, ES, AD, VI, LU, CO, PI = t.TEMA[tema]; a = A[x0 + 1536 - 4:x0 + 1536 + 5, z0 + 1536 - 4:z0 + 1536 + 5]; y = int(np.median(a)); B = {}
    ax = O[fr]; lx, lz = -ax[1], ax[0]; g0 = {'S': 0, 'O': 90, 'N': 180, 'E': 270}[fr]; cara = {'N': 'north', 'S': 'south', 'E': 'east', 'O': 'west'}[fr]
    r = rumbo(x0, z0, y, g0); g = r[3]; print(n, nombre, (x0, y, z0), 'frente', fr, 'rumbo', g, 'aire libre', r[2], 'desnivel', a.max() - a.min())

    def p(x, h, z, b):
        B[x0 + x, y + h, z0 + z] = b

    def q(f, l, h, b):  # f: hacia el frente, l: hacia un lado
        p(ax[0] * f + lx * l, h, ax[1] * f + lz * l, b)
    c = range(-7, 8)
    for x in c:
        for z in c:
            d = math.hypot(x, z)
            s = int(A[x0 + x + 1536, z0 + z + 1536])
            if d <= 6.6:  # despejado alrededor, para que no quede enterrada en una ladera
                for h in range(1 if d <= 5.4 else 2, max(4, s - y + 3)):
                    if t.mapa(x0 + x, y + h, z0 + z) != 'air':
                        p(x, h, z, 'air')
            if d <= 5.4:
                for h in range(min(0, s - y), 0):
                    p(x, h, z, M)
            if d <= 4.6:
                b = CO if 3.6 < d else M
                if d <= 3.6:
                    b = 'smooth_quartz' if 2.4 < d else M2
                if x == 0 and abs(z) <= 1 or z == 0 and abs(x) <= 1:
                    b = LU + '_froglight[axis=y]'
                p(x, 0, z, b)
            elif d <= 5.4:
                p(x, 0, z, M)
    # atrás: el arco con sus banderas y el poste. Todo igual de los dos lados
    for l in range(-3, 4):
        s = int(A[x0 - ax[0] * 5 + lx * l + 1536, z0 - ax[1] * 5 + lz * l + 1536])
        for h in range(min(0, s - y), 1):
            q(-5, l, h, M)
        for h in range(1, 7):
            if abs(l) < 3:
                q(-5, l, h, 'air')
    for l in (-3, 3):
        for h in range(1, 5):
            q(-5, l, h, t.eje(AD))
        q(-5, l, 5, LU + '_froglight[axis=y]')
    for l in range(-2, 3):
        q(-5, l, 5, t.losa(LO) if l else CO)
        if l:
            q(-5, l, 4, (VI if abs(l) == 2 else 'white') + '_wool')
    q(-5, 0, 1, f'axelismon:parada[facing={cara}]')
    for l in (-4, 4):  # un farol en cada esquina
        for f in (-3, 3):
            s = int(A[x0 + ax[0] * f + lx * l + 1536, z0 + ax[1] * f + lz * l + 1536])
            for h in range(min(0, s - y), 1):
                q(f, l, h, M)
            q(f, l, 1, t.muro(PI)); q(f, l, 2, 'lantern[hanging=false,waterlogged=false]')
    # una senda hasta el camino, si está cerca y no está ya en él
    suelo = t.ids[TOP[x0 + ax[0] * 7 + 1536, z0 + ax[1] * 7 + 1536]]; k = 6; R = random.Random(n)
    if n in (1, 3, 4, 16):
        while k < 17 and t.ids[TOP[x0 + ax[0] * k + 1536, z0 + ax[1] * k + 1536]] == suelo:
            k += 1
        for f in range(5, k):
            for l in (-1, 0, 1):
                i, j = x0 + ax[0] * f + lx * l, z0 + ax[1] * f + lz * l; s = int(A[i + 1536, j + 1536])
                if (i, y, j) not in B and t.ids[TOP[i + 1536, j + 1536]] == suelo:
                    B[i, s, j] = M if R.random() < .7 else M2
                    if t.mapa(i, s + 1, j) != 'air':
                        B[i, s + 1, j] = 'air'
        print('   senda de', k - 5)
    return B, dict(id=n, zona=tema if n < 10 else 0, color=tema, nombre=nombre, pokemon=pk, x=x0, y=y + 1, z=z0, rumbo=g, mira=(g0 + 180) % 360, poste=[x0 - ax[0] * 5, y + 1, z0 - ax[1] * 5])


if __name__ == '__main__':
    T, J = {}, []
    for n in SITIO:
        T[n], j = parada(n); J.append(j)
    t.escribe(T, os.path.join(t.AQ, 'paradas.bin')); json.dump(J, open(os.path.join(t.AQ, 'paradas.json'), 'w', encoding='utf8'), ensure_ascii=False)
