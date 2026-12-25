#!/usr/bin/env python3
"""La campana del guardián: bronce viejo colgado de dos cuernos enormes que se cruzan sobre el portal del centro.

    python3 end_update/herramientas/campana.py [carpeta]

El punto (0, 0, 0) es la punta del pilar de piedra base; el aro del portal queda 48 unidades más abajo (ahí se clavan los cuernos).
Huesos: root > arco, campana > (badajo, runas).
"""
import os
import sys

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
from escultor import Escultor  # noqa: E402
from geo import Anim, save_anims  # noqa: E402
from pinceles import RAMPAS, bronce, cristal, cuerno, garra, liso, piel, placa  # noqa: E402
from dragon import Dragon  # noqa: E402


def modelo():
    d = Dragon()
    e = d.e = Escultor("geometry.campana", RAMPAS, D=1)
    b = e.bone
    b("root", [0, 0, 0])
    b("arco", [0, 0, 0], "root")
    b("cristales", [0, -40, 0], "arco")
    b("campana", [0, 70, 0], "root")
    b("badajo", [0, 48, 0], "campana")
    h = "arco"
    # ---- los cuernos: del aro del portal a la cruz de arriba. No son iguales: el izquierdo es más grueso y está astillado
    for s in (-1, 1):
        q = [(47, -52, 0), (53, -34, -2 * s), (55, -14, -3 * s), (52, 6, -3 * s), (45, 25, -2 * s), (35, 42, 0), (23, 56, 2 * s), (9, 66, 4 * s), (-5, 74, 5 * s), (-13, 84, 6 * s), (-16, 93, 6 * s)]
        g = [15, 14.4, 13.4, 12.2, 11, 9.8, 8.4, 6.8, 5, 3.2]
        if s > 0:
            q, g = q[:9], [v * 1.08 for v in g[:8]]
        for k in range(len(q) - 1):
            t0, t1 = k / 10, (k + 1) / 10
            a, c = np.array([s * q[k][0], q[k][1], q[k][2]]), np.array([s * q[k + 1][0], q[k + 1][1], q[k + 1][2]])
            e.tramo(h, a, c, g[k], g[k] * 0.92, cuerno(sem=20 + s, oscuro=0.75)(t0, t1), mas=1.6)
            if k in (1, 3) or k == 5 and s < 0:
                # costillas de hueso por fuera
                m = (a + c) / 2
                f = np.array([s * g[k] * 0.42, 2.0, 0])
                e.tramo(h, m + f, m + f + [s * (8.5 - k), 6.5, 0], 4.2 - 0.4 * k, 4.2 - 0.4 * k, cuerno(sem=30 + k, oscuro=0.7)(0, 0.6), mas=1)
                e.tramo(h, m + f + [s * (8.3 - k), 6.2, 0], m + f + [s * (11.5 - k), 13.5, 0], 2.2, 2.2, cuerno(sem=31 + k)(0.6, 1.0), mas=0.4)
        if s > 0:
            fin = np.array([-5.0, 74.0, 5.0])
            for dx, dy, l in ((-1.4, 0.6, 5.0), (0.9, 1.2, 3.2), (-0.4, -1.4, 3.6)):
                e.tramo(h, fin + [dx, 0, dy], fin + [dx - l * 0.5, l, dy], 1.8, 1.8, cuerno(sem=33)(0.55, 0.8), mas=0.8)
        # abrazaderas de bronce con letras, y la garra que muerde el aro
        for (x, y, w, giro) in ((54.6, -20.0, 17.5, 4), (41.0, 32.0, 13.6, -34)):
            c = [s * x, y, -2.5 * s]
            for r in range(4):
                e.caja(h, [c[0] - w / 2, c[1] - 4, c[2] - w / 2 - 0.4], [w, 8, 2.0], bronce(40 + r, runas=True, donde="north", chorrea=0.5), [0, r * 90, s * giro], c)
            for dy in (-4.6, 4.6):
                for r in range(4):
                    e.caja(h, [c[0] - w / 2 - 0.7, c[1] + dy - 0.9, c[2] - w / 2 - 1.1], [w + 1.4, 1.8, 2.4], bronce(44 + r), [0, r * 90, s * giro], c)
        e.cen(h, [s * 47.5, -49.5, 0], [19, 7, 19], placa(tono=0.40, plana=("up",), sem=50), [0, 45, 0])
        for g_ in (0, 90, 180, 270):
            r = np.radians(g_ + 45)
            u = np.array([np.sin(r), 0, np.cos(r)])
            p0 = np.array([s * 47.5, -46.5, 0])
            e.tramo(h, p0 + u * 5, p0 + u * 13 + [0, 2.5, 0], 5.4, 5.0, cuerno(sem=52, oscuro=0.8)(0, 0.4), mas=1)
            e.tramo(h, p0 + u * 12.6 + [0, 2.4, 0], p0 + u * 17.4 + [0, -3.0, 0], 3.8, 3.6, garra(3)(0.1, 0.6), mas=0.8)
            e.tramo(h, p0 + u * 17.2 + [0, -2.8, 0], p0 + u * 18.6 + [0, -8.0, 0], 2.1, 2.1, garra(3)(0.6, 1.0), mas=0.2)
        for x, y, z, l, g_, at, la in ((s * 40, -46, 7, 17, 5.0, 70, -s * 20), (s * 44, -47, -8, 12, 4.0, 118, -s * 14), (s * 54, -46, 8, 10, 3.6, 66, s * 24), (s * 38, -47, -3, 9, 3.2, 100, -s * 46)):
            d.punta("cristales", x, y, z, l, g_, at, la)
    # ---- la cruz: una pieza de bronce con el ojo del guardián
    e.cen(h, [0, 68.5, 0], [17, 8.4, 15], bronce(60, chorrea=0.4), [0, 0, 0])
    e.cen(h, [0, 68.5, 0], [20, 3.2, 17.6], bronce(61))
    e.cen(h, [0, 74.0, 0], [10, 3.6, 10], bronce(62))
    for s in (-1, 1):
        e.cen(h, [0, 68.5, s * 8.0], [6.4, 6.4, 2.0], bronce(63), [0, 0, 45])
        e.cen(h, [0, 68.5, s * 8.6], [4.0, 4.0, 2.2], cristal(1, 1, 0.95, 0.30, 0.55), [0, 0, 45])
        e.cen(h, [s * 9.4, 64.0, 0], [3.2, 6.4, 8.6], bronce(64, chorrea=0.5), [0, 0, -s * 18])
    # ---- la campana, anillo por anillo (ocho lados)
    c = "campana"
    d.eslabones(c, [0, 65.6, 0], 2, 1.9, 3.3, 8.2)
    e.cen(c, [0, 54.6, 0], [7.0, 5.0, 3.0], bronce(70))
    e.cen(c, [0, 54.6, 0], [3.0, 5.0, 7.0], bronce(71))
    perfil = [(49.6, 3.4, 8.6), (45.6, 4.4, 12.2), (40.4, 5.6, 14.4), (33.4, 7.4, 15.8), (27.2, 6.6, 17.6), (21.8, 5.6, 20.2), (17.2, 5.0, 23.4)]
    for i, (y, alto, r) in enumerate(perfil):
        ancho = 2 * r * 0.4142 + 1.0
        for k in range(8):
            if i == 6 and k == 5:
                continue                                                         # un pedazo que le falta al labio
            cara = bronce(72 + i, viejo=0.62, runas=i == 3, donde="north", chorrea=0.9)
            e.caja(c, [-ancho / 2, y - 0.4, -r], [ancho, alto + 0.8, 3.0], cara, [0, k * 45, 0], [0, y, 0])
        if i in (0, 2, 4, 6):
            w = 2 * (r + 1.0) * 0.4142 + 1.0
            yy = y + (0 if i == 6 else alto - 0.4)
            for k in range(8):
                if i == 6 and k == 5:
                    continue
                e.caja(c, [-w / 2, yy - 0.8, -r - 1.2], [w, 2.0 if i != 6 else 2.6, 2.6], bronce(80 + i, viejo=0.4), [0, k * 45, 0], [0, y, 0])
    e.cen(c, [0, 51.6, 0], [15, 2.4, 15], bronce(90), [0, 22.5, 0])
    # la herida del labio: se le ve luz
    e.caja(c, [-6.0, 21.0, -20.6], [12.0, 2.0, 2.0], liso("cristal", 0.55, 0.9), [0, 225, 0], [0, 21, 0])
    for x, l, g_ in ((-5.2, 5.0, 2.0), (-1.6, 3.0, 1.8), (2.6, 4.4, 2.0), (5.6, 3.0, 1.6)):
        e.caja(c, [x - g_ / 2, 21.4 - l, -22.4], [g_, l, 2.2], bronce(91), [0, 225, x * 1.4], [0, 21, 0])
    # cuatro cabezas de dragón chiquitas mirando a los cuatro lados: lo que guarda
    for k in range(4):
        piv = [0, 30, 0]
        gira = [0, k * 90, 0]
        for o, t, p in (([-3.4, 41.0, -17.6], [6.8, 5.6, 3.2], bronce(92, viejo=0.35)), ([-2.4, 40.4, -20.6], [4.8, 3.6, 3.4], bronce(93, viejo=0.35)), ([-4.8, 44.6, -17.0], [1.8, 5.6, 1.8], bronce(94, viejo=0.35)), ([3.0, 44.6, -17.0], [1.8, 5.6, 1.8], bronce(94, viejo=0.35)),
                        ([-2.9, 43.4, -18.1], [1.6, 1.2, 0.8], liso("cristal", 0.75, 1.0)), ([1.3, 43.4, -18.1], [1.6, 1.2, 0.8], liso("cristal", 0.75, 1.0))):
            e.caja(c, o, t, p, gira, piv)
    # ---- el badajo: un hueso con un cristal en la punta
    m = "badajo"
    e.tramo(m, [0, 48, 0], [0, 27, 0], 2.6, 2.6, cuerno(sem=95, oscuro=0.3)(0.2, 0.7))
    e.cen(m, [0, 47.0, 0], [5, 3, 5], bronce(96))
    e.cen(m, [0, 26.0, 0], [5.6, 3.0, 5.6], bronce(97), [0, 45, 0])
    e.cen(m, [0, 21.0, 0], [6.4, 8.0, 6.4], cristal(1, -1, 0.95, 0.24, 0.70), [0, 45, 0])
    e.cen(m, [0, 14.6, 0], [4.0, 6.0, 4.0], cristal(1, -1, 0.95, 0.50, 0.90), [0, 45, 0])
    return e


def animaciones(ruta):
    a = Anim("idle", 6.0, True)
    a.rot("campana", {0: ([0, 0, -1.6], "catmullrom"), 1.5: ([0.9, 0, 0], "catmullrom"), 3.0: ([0, 0, 1.6], "catmullrom"), 4.5: ([-0.9, 0, 0], "catmullrom"), 6.0: ([0, 0, -1.6], "catmullrom")})
    a.rot("badajo", {0: ([0, 0, 2.6], "catmullrom"), 1.8: ([-2, 0, 0], "catmullrom"), 3.0: ([0, 0, -2.6], "catmullrom"), 4.8: ([2, 0, 0], "catmullrom"), 6.0: ([0, 0, 2.6], "catmullrom")})
    save_anims("campana", [a], ruta)


if __name__ == "__main__":
    sal = sys.argv[1] if len(sys.argv) > 1 else "/tmp/dv2"
    print(modelo().build(os.path.join(sal, "geo", "campana.geo.json"), os.path.join(sal, "textures", "campana.png"), os.path.join(sal, "textures", "campana_brillo.png"), lejos=12))
    animaciones(os.path.join(sal, "animations", "campana.animation.json"))
