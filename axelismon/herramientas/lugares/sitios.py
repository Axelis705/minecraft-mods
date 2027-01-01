#!/usr/bin/env python3
"""Escoge dónde van los campamentos (uno por zona, cerca del camino) y las ruinas (dos por zona, escondidas). Escribe /tmp/m/lugares.json."""
import json
import numpy as np
from scipy import ndimage as nd
from PIL import Image, ImageDraw
T = '/tmp/m/'; q = np.load(T + 's4.npz'); S = q['S'].astype(np.int16); dr = q['dr']; cam = q['cam']; d = np.load(T + 's3.npz'); zona = d['zona']; hoj = d['hoj']; arq = d['arq']
CI = [(-190, 770, 190, 1130), (-830, 522, -520, 832), (-1140, -160, -720, 170), (-950, -900, -510, -500), (-156, -1100, 156, -788), (524, -842, 836, -530), (844, -130, 1152, 180), (516, 512, 826, 824), (-156, -156, 156, 156),
      (-272, 402, -56, 618), (-421, 264, -369, 316), (340, -401, 392, -349), (363, 314, 415, 366), (-410, -372, -374, -336), (-740, -130, -640, 30)]
R = '/home/claude/axw/axelismon/src/main/resources/data/axelismon/'
TO = [(t['x'], t['z']) for t in json.load(open(R + 'torres.json'))]; PA = [(p['x'], p['z']) for p in json.load(open(R + 'paradas.json'))]
s = (slice(None, None, 4),) * 2; x, z = np.meshgrid(np.arange(3072) - 1536, np.arange(3072) - 1536, indexing='ij'); x = x[s]; z = z[s]
rect = lambda r: np.hypot(np.maximum(np.maximum(r[0] - x, x - r[2]), 0), np.maximum(np.maximum(r[1] - z, z - r[3]), 0))
ciu = np.minimum.reduce([rect(r) for r in CI]); S4 = S[s]; seco = (S4 > 63) | cam[s]
l, _ = nd.label(nd.binary_dilation(seco), np.ones((3, 3))); tierra = l == l[1536 // 4, (750 + 1536) // 4]
mar = nd.distance_transform_edt(S4 > 63) * 4; DR = dr[s]; ZO = zona[s]
def plano(r):
    a = S[::2, ::2]; return (nd.maximum_filter(a, r) - nd.minimum_filter(a, r))[::2, ::2]
def libre(m, r): return nd.maximum_filter(m[::2, ::2], r)[::2, ::2] == 0
tor = np.minimum.reduce([np.hypot(x - a, z - b) for a, b in TO]); par = np.minimum.reduce([np.hypot(x - a, z - b) for a, b in PA])
p12, h12, a12 = plano(13), libre(hoj, 15), libre(arq & (S > 63), 15); p8, h8, a8 = plano(9), libre(hoj, 11), libre(arq & (S > 63), 13)
h8b = libre(hoj, 7)
L = {'campamentos': [], 'ruinas': []}; otros = []
lejos = lambda p, m: all(np.hypot(p[0] - u[0], p[1] - u[1]) > m for u in otros)
for n in range(1, 10):
    b = (ZO == n) & tierra & (tor > 95) & (par > 70) & (mar > 16)
    ot = np.minimum.reduce([np.full(x.shape, 9e9)] + [np.hypot(x - u[1], z - u[2]) for u in L['campamentos']])
    m = b & (p12 <= 7) & h12 & a12 & (ciu > 45) & (DR > 20) & (ot > 280); sc = np.where(m, -np.abs(DR - 34) * .8 - p12 * 9 + np.minimum(ciu, 160) * .25, -1e9)
    k = np.unravel_index(sc.argmax(), sc.shape); P = (int(x[k]), int(z[k])); L['campamentos'].append((n, *P)); otros.append(P); print(n, 'campamento', P, 'sale', sc[k] > -1e8, 'desnivel', int(p12[k]), 'camino', int(DR[k]), 'ciudad', int(ciu[k]))
    m = b & (p8 <= 9) & h8b & a8 & (ciu > 70) & (DR > 50); sc = np.where(m, np.minimum(DR, 190) * .5 + np.minimum(ciu, 260) * .3 + np.minimum(tor, 220) * .15 - p8 * 8 - ~h8 * 40., -1e9); van = 0
    for i in np.argsort(-sc, axis=None):
        k = np.unravel_index(i, sc.shape)
        if sc[k] < -1e8 or van == 2: break
        P = (int(x[k]), int(z[k]))
        if lejos(P, 190): L['ruinas'].append((n, *P)); otros.append(P); van += 1; print('   ruina', P, 'desnivel', int(p8[k]), 'camino', int(DR[k]), 'ciudad', int(ciu[k]))
json.dump(L, open(T + 'lugares.json', 'w'))
im = Image.open(T + 'vista.png').convert('RGB'); D = ImageDraw.Draw(im)
for n, a, b in L['campamentos']: D.ellipse([a + 1510, b + 1510, a + 1562, b + 1562], fill=(255, 140, 0)); D.text((a + 1524, b + 1514), str(n), fill=(0, 0, 0), font_size=40)
for n, a, b in L['ruinas']: D.ellipse([a + 1510, b + 1510, a + 1562, b + 1562], fill=(190, 90, 255)); D.text((a + 1524, b + 1514), str(n), fill=(0, 0, 0), font_size=40)
for a, b in TO: D.rectangle([a + 1516, b + 1516, a + 1556, b + 1556], fill=(255, 255, 0))
for a, b in PA: D.ellipse([a + 1520, b + 1520, a + 1552, b + 1552], fill=(255, 255, 255))
im.resize((1300, 1300)).save('/tmp/lug.png')
