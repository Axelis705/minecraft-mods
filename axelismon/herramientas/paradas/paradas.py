#!/usr/bin/env python3
"""Las 9 paradas del viaje rápido: una plataforma dentro de cada ciudad, cerca de donde se llega. Escribe data/axelismon/paradas.bin y paradas.json
(el lugar, y hacia dónde está despejado para despegar). Lee el mapa original igual que torres.py."""
import json, math, os, random, sys
import numpy as np
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../torres'))
import torres as t
from scipy import ndimage as nd
A = np.load('/tmp/m/sup.npz')['ALTO'].astype(int)
SITIO = {1: (86, 904), 2: (-571, 671), 3: None, 4: (-626, -583), 5: (-104, -950), 6: (576, -691), 7: (923, -91), 8: (596, 551), 9: (30, 122)}


def zona3():
    """La ciudad de la zona 3 no es plana: el pedazo más parejo y sin nada construido, del lado de su torre."""
    x0, z0, x1, z1 = -1120, -120, -880, 120; i, j = slice(x0 + 1536, x1 + 1537), slice(z0 + 1536, z1 + 1537); a = A[i, j]
    d = nd.maximum_filter(a, 13) - nd.minimum_filter(a, 13); arq = nd.maximum_filter(np.load('/tmp/m/s3.npz')['arq'][i, j].astype(np.uint8), 15)
    X, W = np.meshgrid(np.arange(x0, x1 + 1), np.arange(z0, z1 + 1), indexing='ij'); s = np.where(arq == 0, d * 25 + np.hypot(X + 952, W - 242), 1e9); k = np.unravel_index(s.argmin(), s.shape)
    print('zona 3:', X[k], W[k], 'desnivel', d[k]); return int(X[k]), int(W[k])


SITIO[3] = zona3()
H = lambda u: 7 * (lambda q: q * q * (3 - 2 * q))(min(1, u / .25)) + 43 * max(0, (u - .15) / .85) ** 1.5
S = lambda u: 52 * max(0, (u - .12) / .88) ** 1.7


def rumbo(x, z, y):
    """Hacia dónde se despega: la dirección con más aire libre alrededor del camino (grados de Minecraft: 0 sur, 90 oeste)."""
    m = []
    for g in range(0, 360, 15):
        r = math.radians(g); dx, dz = -math.sin(r), math.cos(r); libre = 99
        for u in np.linspace(.1, 1, 40):
            s, h = S(u), H(u)
            for l in range(-4, 5):
                for f in (-3, 0, 3):
                    i, j = round(x + dx * (s + f) - dz * l), round(z + dz * (s + f) + dx * l)
                    libre = min(libre, y + h - A[i + 1536, j + 1536] if math.hypot(i - x, j - z) > 5.5 else 99)
        m.append((min(libre, 6), -abs((g + 45) % 90 - 45), libre, g))  # si da igual, mejor derecho
    return max(m)


def parada(n):
    x0, z0 = SITIO[n]; M, M2, LO, ES, AD, VI, LU, CO, PI = t.TEMA[n]; a = A[x0 + 1536 - 4:x0 + 1536 + 5, z0 + 1536 - 4:z0 + 1536 + 5]; y = int(np.median(a)); B = {}
    r = rumbo(x0, z0, y); g = r[3]; print(n, (x0, y, z0), 'rumbo', g, 'aire libre', r[2])

    def p(x, h, z, b):
        B[x0 + x, y + h, z0 + z] = b
    c = range(-6, 7)
    for x in c:
        for z in c:
            d = math.hypot(x, z)
            if d <= 5.4:
                s = int(A[x0 + x + 1536, z0 + z + 1536])
                for h in range(1, max(4, s - y + 3)):
                    if t.mapa(x0 + x, y + h, z0 + z) != 'air':
                        p(x, h, z, 'air')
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
    # atrás (del lado contrario a donde se despega): el arco con sus banderas y el poste
    q = math.radians(g); fx, fz = -math.sin(q), math.cos(q)
    ax = (round(fx), 0) if abs(fx) >= abs(fz) else (0, round(fz)); lx, lz = -ax[1], ax[0]
    cara = {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}[ax]
    bx, bz = -ax[0] * 5, -ax[1] * 5
    for s in range(-3, 4):
        p(bx + lx * s, 0, bz + lz * s, M)
        for h in range(1, 7):
            p(bx + lx * s, h, bz + lz * s, 'air') if abs(s) < 3 else None
    for s in (-3, 3):
        for h in range(1, 5):
            p(bx + lx * s, h, bz + lz * s, t.eje(AD))
        p(bx + lx * s, 5, bz + lz * s, LU + '_froglight[axis=y]')
    for s in range(-2, 3):
        p(bx + lx * s, 5, bz + lz * s, t.losa(LO) if s else CO)
        if abs(s) in (1, 2):
            p(bx + lx * s, 4, bz + lz * s, (VI if abs(s) == 2 else 'white') + '_wool')
    p(bx, 1, bz, f'axelismon:parada[facing={cara}]')
    # faroles en las esquinas y provisiones para el que vuela
    for s in (-1, 1):
        i, j = ax[0] * 3 + lx * 4 * s, ax[1] * 3 + lz * 4 * s
        p(i, 0, j, M); p(i, 1, j, t.muro(PI)); p(i, 2, j, 'lantern[hanging=false,waterlogged=false]')
    i, j = -ax[0] * 4 + lx * 3, -ax[1] * 4 + lz * 3; p(i, 1, j, 'hay_block[axis=x]')
    i, j = -ax[0] * 4 - lx * 3, -ax[1] * 4 - lz * 3; p(i, 1, j, 'water_cauldron[level=3]')
    return B, dict(zona=n, x=x0, y=y + 1, z=z0, rumbo=g, poste=[x0 + bx, y + 1, z0 + bz])


if __name__ == '__main__':
    T, J = {}, []
    for n in range(1, 10):
        T[n], j = parada(n); J.append(j)
    t.escribe(T, os.path.join(t.AQ, 'paradas.bin')); json.dump(J, open(os.path.join(t.AQ, 'paradas.json'), 'w')); print(J)
