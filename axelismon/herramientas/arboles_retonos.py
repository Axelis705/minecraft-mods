#!/usr/bin/env python3
"""Los retoños que trae el mapa y lo que había alrededor: para que no crezcan encima de las casas y quitar los que ya crecieron. Escribe retonos.bin."""
import os, pickle, sys
import numpy as np
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'torres'))
import torres as t
L = [q for q in pickle.load(open('/tmp/m/retonos.pkl', 'rb')) if not q[3].startswith('potted')]; R = 7
ARB = np.array([q.endswith('_leaves') or q.endswith('_log') and not q.startswith('stripped') for q in t.ids])
S, V = {}, set()
for x, y, z, b in L:
    S[x, y, z] = b
    for i in range((x - R) >> 9, ((x + R) >> 9) + 1):
        for j in range((z - R) >> 9, ((z + R) >> 9) + 1):
            k = f'{i}_{j}'
            if k not in t.Z.files: continue
            if k not in t.REG: t.REG[k] = t.Z[k]
            x0, x1 = max(x - R, i * 512) - i * 512, min(x + R, i * 512 + 511) - i * 512 + 1; z0, z1 = max(z - R, j * 512) - j * 512, min(z + R, j * 512 + 511) - j * 512 + 1
            for a, c, e in np.argwhere(ARB[t.REG[k][x0:x1, z0:z1, y - 48:y - 48 + 16]]):
                V.add((i * 512 + x0 + int(a), y + int(e), j * 512 + z0 + int(c)))
print(len(S), 'retoños', len(V), 'hojas y troncos de otros árboles')
import gzip, struct
# retoños: x y z y de qué es; lo demás: solo el lugar
tipos = sorted(set(S.values())); b = struct.pack('>H', len(tipos)) + b''.join(struct.pack('>H', len(q)) + q.encode() for q in tipos)
b += struct.pack('>i', len(S)) + b''.join(struct.pack('>hhhB', *p, tipos.index(q)) for p, q in sorted(S.items()))
V = np.array(sorted(V), dtype='>i2'); b += struct.pack('>i', len(V)) + V.tobytes()
b = gzip.compress(b, 9, mtime=0); open(os.path.join(t.AQ, 'retonos.bin'), 'wb').write(b); print(len(b), 'bytes')
