import numpy as np
def emite(s):
    a = s.split('[')[0]
    if a in ('sea_lantern', 'lantern', 'glowstone', 'shroomlight') or 'froglight' in a: return 15
    if a == 'soul_lantern': return 10
    if a in ('end_rod', 'torch'): return 14
    if a == 'candle' and 'lit=true' in s: return 3 * int(s.split('candles=')[1][0])
    return 0
PASA = ('chain', 'lantern', 'fence', 'potted', 'pane', 'slab', 'stairs', 'carpet', 'tulip', 'poppy', 'fern', 'short_grass', 'bars', 'wall', 'end_rod', 'petals', 'peony', 'lilac', 'rose_bush', 'sunflower', 'allium', 'daisy', 'dandelion', 'bush',
        'mushroom', 'orchid', 'cornflower', 'lily', 'candle', 'cake', 'azalea', 'snow[')
def opaco(s):
    a = s.split('[')[0]
    if a in ('sea_lantern', 'grass_block', 'snow_block'): return 15
    if 'leaves' in a or a == 'water': return 1
    if a == 'air' or 'glass' in a or any(k in s for k in PASA): return 0
    return 15
def propaga(L, O):
    while True:
        M = L.copy()
        for ax in range(3):
            for d in (1, -1):
                r = np.roll(L, d, ax); i = [slice(None)] * 3; i[ax] = 0 if d == 1 else -1; r[tuple(i)] = 0
                M = np.maximum(M, np.where(O < 15, r - np.maximum(1, O), 0))
        if (M == L).all(): return M
        L = M
def calcula(V, nom):
    O = np.array([opaco(s) for s in nom], np.int16)[V]; E = np.array([emite(s) for s in nom], np.int16)[V]
    return propaga(E, O)
