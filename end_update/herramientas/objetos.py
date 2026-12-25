#!/usr/bin/env python3
"""Lo que deja el dragón: el Colmillo del Guardián (un espadón hecho con su diente) y el corazón de cada variante.

    python3 end_update/herramientas/objetos.py [carpeta]
"""
import os
import sys

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from dragon import Dragon  # noqa: E402
from escultor import Escultor  # noqa: E402
from pinceles import RAMPAS, VARIANTES, bronce, cristal, cuerno, liso, piel, placa  # noqa: E402


def taller(nombre, variante):
    d = Dragon()
    d.e = Escultor("geometry." + nombre, {**RAMPAS, **VARIANTES.get(variante, {})}, D=1)
    d.e.luz, d.e.rincon = 0.14, 0.55
    return d, d.e


def colmillo(variante=None):
    d, e = taller("colmillo", variante)
    h = "arma"
    e.bone("root", [0, 0, 0])
    e.bone(h, [0, 0, 0], "root")
    Y = 5.0
    # ---- la hoja: un diente que se curva hacia atrás, de raíz negra y punta de hueso
    ys = (13.0, 18.6, 24.4, 30.0, 35.2, 39.8, 43.6, 46.4)
    zs = (0.0, -0.4, -0.5, -0.1, 0.8, 2.2, 4.0, 5.8)
    ancho = (7.4, 7.0, 6.3, 5.4, 4.3, 3.0, 1.7)
    grueso = (3.4, 3.2, 2.9, 2.5, 2.1, 1.6, 1.0)
    hoja = cuerno("hueso", 0.20, 0.95, 0.34, 3, 0.42)
    n = len(ancho)
    for k in range(n):
        a, b = [0, Y + ys[k], zs[k]], [0, Y + ys[k + 1], zs[k + 1]]
        e.tramo(h, a, b, grueso[k], ancho[k], hoja(k / n, (k + 1) / n), mas=0.8)
        if k < n - 2:
            # el filo de adelante, más delgado y más claro; atrás, el lomo de placa
            f = np.array([0, 0, -ancho[k] * 0.5 - 0.5])
            e.tramo(h, np.array(a) + f, np.array(b) + f * (ancho[k + 1] / ancho[k]), grueso[k] * 0.42, 1.6, liso("hueso", 0.80 + 0.03 * k), mas=0.6)
        if k < 4:
            f = np.array([0, 0, ancho[k] * 0.5 + 0.1])
            e.tramo(h, np.array(a) + f, np.array(b) + f * (ancho[k + 1] / ancho[k]), grueso[k] + 1.0, 1.6, placa(2, 1, ("east", "west", "up", "down"), tono=0.44, rayas=0, sem=k), mas=0.6)
    # la grieta por donde se le ve la luz, y los cristales que le brotan del lomo
    for s in (-1, 1):
        for y, z, l, g in ((17.4, 0.6, 4.4, -16), (21.6, -0.8, 5.0, 14), (26.4, 0.4, 4.6, -12), (31.0, 0.6, 3.8, 10)):
            e.cen(h, [s * (grueso[0] * 0.5 - 0.02 * y + 0.10), Y + y, z], [0.5, l, 1.1], liso("cristal", 0.72, 0.95), [g, 0, 0], caras=("east", "west"))
    for y, z, l, g, at in ((18.0, 4.4, 5.4, 2.4, 36), (21.0, 4.2, 3.8, 1.9, 58), (26.0, 3.6, 4.2, 1.9, 42), (31.6, 3.4, 2.8, 1.4, 48)):
        r = np.radians(at)
        u = np.array([0, np.cos(r), np.sin(r)])
        p = np.array([0, Y + y, z])
        e.tramo(h, p - u, p + u * l * 0.62, g, g, cristal(2, 1, 0.8, 0.25, 0.60), 45, mas=0)
        e.tramo(h, p + u * l * 0.55, p + u * l, g * 0.55, g * 0.55, cristal(2, 1, 0.9, 0.60, 0.92), 45, mas=0)
    # ---- la guarda: el collar de bronce, su ojo y dos garras
    e.cen(h, [0, Y + 12.0, 0], [5.4, 3.6, 10.4], bronce(1))
    e.cen(h, [0, Y + 13.8, 0], [4.8, 1.4, 11.6], bronce(2))
    e.cen(h, [0, Y + 10.2, 0], [4.8, 1.4, 8.8], bronce(3))
    for s in (-1, 1):
        e.cen(h, [s * 2.7, Y + 12.0, 0], [1.4, 3.8, 3.8], bronce(4), [45, 0, 0])
        e.cen(h, [s * 3.1, Y + 12.0, 0], [1.4, 2.4, 2.4], cristal(1, 1, 0.95, 0.40, 0.66), [45, 0, 0])
        p = np.array([0, Y + 12.2, s * 5.0])
        for k, (dy, dz, g) in enumerate(((0.6, 3.6, 3.0), (3.4, 2.4, 2.2), (3.6, 0.2, 1.2))):
            q = p + np.array([0, dy, s * dz])
            e.tramo(h, p, q, g, g, cuerno("hueso", 0.16, 0.92, 0.3, 7, 0.4)(k / 3, (k + 1) / 3), mas=0.6)
            p = q
    # ---- el puño: cuero negro con vueltas de cadena, y el pomo que aprieta un cristal
    e.tramo(h, [0, Y + 0.6, 0], [0, Y + 10.0, 0], 2.8, 3.4, piel(0.42, (2, 1.6, 2), sem=5), mas=0)
    for y in (2.2, 4.6, 7.0, 9.0):
        e.cen(h, [0, Y + y, 0], [3.6, 0.9, 4.2], bronce(6 + int(y)), [18, 0, 0])
    e.cen(h, [0, Y + 0.2, 0], [4.4, 2.0, 4.8], bronce(12))
    e.cen(h, [0, Y - 2.0, 0], [2.8, 3.4, 2.8], cristal(1, -1, 0.9, 0.30, 0.80), [0, 45, 0])
    for s in (-1, 1):
        for q in (0, 1):
            v = [s * 2.0, 0, 0] if q else [0, 0, s * 2.2]
            e.cen(h, [v[0], Y - 1.4, v[2]], [1.2, 3.0, 1.2], bronce(13), [s * 12 * (1 - q), 0, -s * 12 * q])
    return e


def corazon(variante):
    d, e = taller("corazon", variante)
    h = "arma"
    e.bone("root", [0, 0, 0])
    e.bone(h, [0, 8, 0], "root")
    C = np.array([0, 8.0, 0])
    e.cen(h, C, [6.2, 6.2, 6.2], cristal(1, 1, 0.95, 0.26, 0.62), [0, 45, 0])
    e.cen(h, C + [0, 3.6, 0], [4.0, 2.6, 4.0], cristal(1, 1, 0.95, 0.55, 0.80), [0, 45, 0])
    e.cen(h, C - [0, 3.8, 0], [4.0, 3.0, 4.0], cristal(1, -1, 0.95, 0.30, 0.58), [0, 45, 0])
    r = np.random.RandomState(4)
    for k in range(9):
        a, b = k * 2.4, r.uniform(-0.5, 1.0)
        u = np.array([np.cos(a) * np.cos(b), np.sin(b), np.sin(a) * np.cos(b)])
        l, g = r.uniform(3.6, 5.6), r.uniform(1.5, 2.4)
        e.tramo(h, C + u * 2.2, C + u * (2.2 + l * 0.62), g, g, cristal(2, 1, 0.9, 0.28, 0.62), 45, mas=0)
        e.tramo(h, C + u * (2.0 + l * 0.58), C + u * (2.2 + l), g * 0.52, g * 0.52, cristal(2, 1, 0.95, 0.62, 0.94), 45, mas=0)
    # restos de su armadura todavía pegados
    for g in (20, 140, 255):
        e.caja(h, [-2.6, 5.4, -4.9], [5.2, 5.0, 1.3], placa(1, 1, ("north",), tono=0.46, sem=g), [8, g, 0], C)
    return e


def escama(variante=None):
    """Una escama de su lomo: en punta, con quilla y una grieta por donde todavía le brilla la luz."""
    d, e = taller("escama", variante)
    h = "arma"
    e.bone("root", [0, 0, 0])
    e.bone(h, [0, 8, 0], "root")
    # se arma por renglones, de la raíz ancha a la punta; cada renglón dobla hacia atrás a los lados
    for k, (y, w, alto) in enumerate(((12.6, 5.4, 4.6), (8.8, 5.8, 4.8), (5.2, 4.6, 4.4), (2.4, 2.8, 3.6))):
        for s in (-1, 1):
            e.cen(h, [s * w / 2, y, -0.25 * k], [w, alto, 1.4], placa(1, -1, ("north", "south"), tono=0.40 + 0.03 * k, rayas=1 if k < 2 else 0, sem=3 * k + s), [6, s * 20, -s * (3 + 5 * k)], piv=[0, y, -0.25 * k])
    e.tramo(h, [0, 14.4, -0.8], [0, 1.4, -1.9], 1.4, 1.4, cuerno("hueso", 0.10, 0.80, 0.4, 4, 0.8)(0, 1), 45, mas=0)
    for s, y, l, g in ((-1, 11.2, 4.4, 14), (1, 8.6, 5.0, -12), (-1, 6.0, 3.0, 18)):
        e.cen(h, [s * 2.3, y, -1.35], [0.8, l, 0.5], liso("cristal", 0.74, 0.95), [6, s * 20, s * 6 + g], caras=("north",), piv=[0, y, -0.6])
    e.cen(h, [0, 14.8, 0.2], [3.2, 2.6, 2.6], bronce(5), [0, 45, 0])
    return e


if __name__ == "__main__":
    sal = sys.argv[1] if len(sys.argv) > 1 else "/tmp/dv2"
    os.makedirs(os.path.join(sal, "animations"), exist_ok=True)
    for v in (None, *VARIANTES):
        f = "_" + v if v else ""
        for n, hacer in (("colmillo", colmillo), ("corazon", corazon)):
            if n == "corazon" and not v:
                continue
            g = os.path.join(sal, "geo", n + ".geo.json")
            print(n + f, hacer(v).build(g, os.path.join(sal, "textures", n + f + ".png"), os.path.join(sal, "textures", n + f + "_brillo.png"), lejos=6))

    print("escama", escama().build(os.path.join(sal, "geo", "escama.geo.json"), os.path.join(sal, "textures", "escama.png"), os.path.join(sal, "textures", "escama_brillo.png"), lejos=6))
