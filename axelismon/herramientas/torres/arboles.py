#!/usr/bin/env python3
"""Árboles del mapa que chocan con las torres: se quitan enteros (tronco y su copa), para no dejar hojas flotando. Escribe torres_arboles.bin."""
import gzip, math, os, struct
import torres as t

SUELTO = ('leaves', 'vine', 'lantern', 'bee_nest')
quita = []
T = t.todas()
for n, (X, W, Y) in t.SITIO.items():
    R = 40
    logs, resto = {}, []
    for x in range(X - R, X + R + 1):
        for z in range(W - R, W + R + 1):
            for y in range(Y - 8, Y + 46):
                b = t.mapa(x, y, z)
                if b.endswith('_log') and not b.startswith('stripped'):
                    logs[x, y, z] = b
                elif any(s in b for s in SUELTO) and b != 'sea_lantern':
                    resto.append((x, y, z, b))
    # troncos: grupos de madera pegados (también en diagonal)
    falta, arb = set(logs), []
    while falta:
        g, c = [], [falta.pop()]
        while c:
            p = c.pop(); g.append(p)
            for i in (-1, 0, 1):
                for j in (-1, 0, 1):
                    for k in (-1, 0, 1):
                        q = (p[0] + i, p[1] + j, p[2] + k)
                        if q in falta:
                            falta.remove(q); c.append(q)
        arb.append([g, []])
    for x, y, z, b in resto:
        if not arb:
            break
        d, a = min((min((x - p[0]) ** 2 + (z - p[2]) ** 2 + .3 * (y - p[1]) ** 2 for p in a[0]), i) for i, a in enumerate(arb))
        if d <= 64:
            arb[d and a or a][1].append((x, y, z, b))
    k = 0
    for g, h in arb:
        todo = [(*p, logs[p]) for p in g] + h
        # lo que tape la torre, el campamento o el sendero
        if any(math.hypot(x - X, z - W) <= 15.5 or (x, y, z) in T[n] and math.hypot(x - X, z - W) < 30 for x, y, z, b in todo) or any(math.hypot(x - i, z - j) < 3.2 for i, j in t.SENDA[n][::4] for x, y, z, b in todo):
            k += 1
            quita += [q for q in todo if q[:3] not in T[n]]
    print('torre', n, 'árboles', len(arb), 'quitados', k)
usa = sorted({q[3] for q in quita} | {'air'}); num = {k: i for i, k in enumerate(usa)}
b = struct.pack('>H', len(usa))
for k in usa:
    s = ('minecraft:' + k).encode(); b += struct.pack('>H', len(s)) + s
b += struct.pack('>i', len(quita)) + b''.join(struct.pack('>hhhHH', x, y, z, num['air'], num[a]) for x, y, z, a in quita)
open(os.path.join(t.AQ, 'torres_arboles.bin'), 'wb').write(gzip.compress(b, 9, mtime=0)); print(len(quita), 'bloques')
