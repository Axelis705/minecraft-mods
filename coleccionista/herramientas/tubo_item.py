#!/usr/bin/env python3
"""La tubería que se lleva en la mano (hotel del Coleccionista): un tubo de fierro con un CODO en una punta (la curva de 90 grados, con
sus dos anillos de cople) y el mango enrollado con cinta adhesiva gris (vueltas y una punta suelta). 32 x 32.
Uso: python3 herramientas/tubo_item.py"""
import math
import os

from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'coleccionista', 'textures', 'item', 'tubo_suelto.png')
N = 32


def camino():
    """Puntos del eje del tubo: recto, la curva del codo y un tramo corto; con la distancia recorrida y en qué parte va."""
    pts = []
    x, y = 4.5, 28.5
    ang = -math.pi / 4                      # hacia arriba a la derecha
    paso = 0.25
    largo, curva, corto = 21.0, 3.2 * math.pi / 2, 3.5
    s = 0.0
    while s < largo:
        pts.append((x, y, s, 'recto'))
        x += math.cos(ang) * paso
        y += math.sin(ang) * paso
        s += paso
    a = 0.0
    while a < math.pi / 2:
        pts.append((x, y, s, 'codo'))
        ang += paso / 3.2
        a += paso / 3.2
        x += math.cos(ang) * paso
        y += math.sin(ang) * paso
        s += paso
    t = 0.0
    while t < corto:
        pts.append((x, y, s, 'punta'))
        x += math.cos(ang) * paso
        y += math.sin(ang) * paso
        s += paso
        t += paso
    return pts, s


def main():
    pts, total = camino()
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    px = im.load()
    luz = (-0.7071, -0.7071)
    for yy in range(N):
        for xx in range(N):
            cx, cy = xx + 0.5, yy + 0.5
            best = None
            for (x, y, s, parte) in pts:
                d = math.hypot(cx - x, cy - y)
                if best is None or d < best[0]:
                    best = (d, x, y, s, parte)
            d, x, y, s, parte = best
            cinta = s < 8.0
            r = 2.0 if parte == 'recto' and not cinta else 2.3 if parte != 'recto' else 2.45
            if d > r:
                continue
            k = max(-1.0, min(1.0, ((cx - x) * luz[0] + (cy - y) * luz[1]) / r))
            if cinta:
                g = int(186 + 40 * k)
                col = (g, g + 2, g + 6)
                if (s % 2.2) < 0.55:
                    col = (int(g * 0.66), int(g * 0.67), int(g * 0.7))     # la orilla de cada vuelta de la cinta
            elif parte == 'recto':
                g = int(128 + 52 * k)
                col = (g - 4, g, g + 6)
                if abs(s - 13.5) < 0.6 or abs(s - 17.2) < 0.4:
                    col = (int(g * 0.85), int(g * 0.68), int(g * 0.5))     # óxido
            else:
                g = int(120 + 50 * k)
                col = (g - 4, g, g + 6)                                   # el codo: el mismo fierro
                if parte == 'codo' and (s - 21.0 < 0.9 or total - 3.5 - s < 0.9):
                    col = (int(g * 0.55), int(g * 0.55), int(g * 0.58))   # los anillos del cople
                if parte == 'punta' and total - s < 1.1:
                    col = (22, 20, 20) if d < 1.4 else (150, 152, 158)    # el hueco del tubo y su orilla
            if s < 0.8:
                col = (36, 36, 38)                                        # la punta del mango, tapada
            px[xx, yy] = col + (255,)
    # la punta suelta de la cinta
    for q in ((9, 27), (10, 28), (10, 27)):
        px[q[0], q[1]] = (205, 207, 212, 255)
    out = im.copy()
    po = out.load()
    for yy in range(N):
        for xx in range(N):
            if px[xx, yy][3] == 0 and any(0 <= xx + dx < N and 0 <= yy + dy < N and px[xx + dx, yy + dy][3] > 0
                                          for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                po[xx, yy] = (24, 22, 22, 255)
    out.save(SALIDA)
    print('tubo_suelto.png')


if __name__ == '__main__':
    main()
