"""Busca el claro más parejo cerca de cada lugar de viaje rápido fuera de las ciudades."""
import numpy as np
from scipy import ndimage as nd
q = np.load('/tmp/m/s4.npz'); S = q['S'].astype(int); d = np.load('/tmp/m/s3.npz'); A = np.load('/tmp/m/sup.npz')['ALTO'].astype(int)
malo = nd.binary_dilation(d['hoj'] | (d['arq'] & (A > 62)), iterations=8)
def claro(x, z, r, dist=0):
    i, j = np.meshgrid(np.arange(x - r, x + r + 1), np.arange(z - r, z + r + 1), indexing='ij'); s = (slice(x - r + 1530, x + r + 1543), slice(z - r + 1530, z + r + 1543)); h = S[s]
    n = (nd.maximum_filter(h, 13) - nd.minimum_filter(h, 13))[6:-6, 6:-6]; h = h[6:-6, 6:-6]; m = malo[x - r + 1536:x + r + 1537, z - r + 1536:z + r + 1537]
    D = np.hypot(i - x, j - z); c = np.where(m | (h < 64) | (D > r) | (D < dist), 1e9, n * 9 + D * .25); k = np.unravel_index(c.argmin(), c.shape); return int(i[k]), int(j[k]), int(h[k]), int(n[k])
