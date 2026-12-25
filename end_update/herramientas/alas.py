#!/usr/bin/env python3
"""Las Alas del Guardián: un arnés de escamas y bronce con las alas del dragón a la espalda, para ponérselas en lugar del peto.

Se esculpen al doble de tamaño (dos píxeles de textura por cada uno de la piel del jugador) y al guardar se achican a la mitad. Los grupos
de arriba se llaman como las partes del cuerpo (cuerpo, brazo_der, brazo_izq) para que el Vestuario del Core las haga seguir al jugador.
En reposo el modelo está con las alas abiertas; de plegarlas, planear y aletear se encargan las animaciones de aquí mismo.

    python3 end_update/herramientas/alas.py [carpeta]
"""
import json
import math
import os
import sys

import numpy as np
from scipy.ndimage import label

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from dragon_anim import C, Pose, TAU, curva, suave  # noqa: E402
from escultor import Escultor, Pintura, nube  # noqa: E402
from geo import Anim, save_anims  # noqa: E402
from pinceles import RAMPAS, VARIANTES, bronce, cristal, cuerno, garra, liso, piel, placa, suave as rampa  # noqa: E402

ESCALA = 0.5
HUM, ANT = 15.0, 24.0                                   # lo que miden el brazo y el antebrazo
DEDOS = ((2, 45.0), (28, 45.0), (56, 41.0), (86, 36.0))  # hacia dónde sale cada dedo (grados) y cuánto mide
L0, L1, L2 = 18.0, 28.0, 36.0                           # hasta dónde baja la membrana: en el cuerpo, en el codo y en la muñeca


def nombre(s):
    return "izq" if s > 0 else "der"


class Alas:
    def __init__(self, variante=None, maniqui=False):
        self.variante = variante
        self.e = e = Escultor("geometry.alas", {**RAMPAS, **VARIANTES.get(variante, {})}, D=1)
        e.luz, e.rincon = 0.16, 0.55
        e.bone("cuerpo", [0, 48, 0])
        for s in (-1, 1):
            n = nombre(s)
            e.bone("brazo_" + n, [s * 10, 44, 0])
        if maniqui:
            # (solo para verlas fuera del juego) el cuerpo de un jugador
            for c, t, q in (([0, 56, 0], [16, 16, 16], 0.75), ([0, 36, 0], [16, 24, 8], 0.45), ([-4, 12, 0], [8, 24, 8], 0.25), ([4, 12, 0], [8, 24, 8], 0.28)):
                e.cen("cuerpo", c, t, liso("panza", q))
            for s in (-1, 1):
                e.cen("brazo_" + nombre(s), [s * 12, 36, 0], [8, 24, 8], liso("panza", 0.55))
        self.arnes()
        for s in (-1, 1):
            self.hombrera(s)
            self.ala(s)

    # ------------------------------------------------------------------------------------------ el arnés
    def arnes(self):
        e, h = self.e, "cuerpo"
        cuero = piel(0.36, (2.2, 1.8, 2.2), sem=5)
        for s in (-1, 1):
            # correas: del hombro al medallón y del medallón a las costillas; por arriba pasan al otro lado
            e.tramo(h, [s * 6.6, 48.2, -5.2], [s * 1.6, 39.6, -5.5], 3.2, 1.2, cuero, 0, mas=0.8)
            e.tramo(h, [s * 1.8, 37.6, -5.5], [s * 8.4, 31.0, -4.9], 2.6, 1.1, cuero, 0, mas=0.8)
            e.cen(h, [s * 6.4, 48.5, 0], [3.4, 1.2, 10.4], cuero)
            e.cen(h, [s * 8.5, 31.0, 0], [1.1, 2.8, 10.2], cuero)
            e.tramo(h, [s * 6.4, 48.2, 4.8], [s * 2.2, 42.4, 5.0], 3.2, 1.2, cuero, 0, mas=0.8)
            e.tramo(h, [s * 8.4, 31.0, 4.7], [s * 2.0, 36.0, 5.0], 2.6, 1.1, cuero, 0, mas=0.8)
            for x, y in ((5.4, 46.2), (5.2, 34.2)):
                e.cen(h, [s * x, y, -6.0], [1.6, 1.6, 0.9], bronce(3), [0, 0, 45])
            # el peto: escamas grandes sobre el pecho y las costillas
            e.cen(h, [s * 4.1, 43.6, -4.4], [7.8, 7.4, 1.2], placa(1, -1, ("north",), tono=0.40, quilla=True, sem=8 + s), [7, 0, 0])
            e.cen(h, [s * 4.2, 37.6, -4.3], [7.6, 6.6, 1.0], placa(1, -1, ("north",), tono=0.37, sem=10 + s), [6, 0, 0])
            e.cen(h, [s * 3.4, 32.2, -4.2], [6.2, 6.0, 0.9], placa(1, -1, ("north",), tono=0.35, sem=12 + s), [5, 0, 0])
            e.cen(h, [s * 8.2, 42.4, 0], [0.9, 8.8, 7.6], placa(1, -1, ("east", "west"), tono=0.36, sem=14 + s), [0, 0, s * 3])
        # el medallón: bronce con el cristal del dragón
        e.cen(h, [0, 38.6, -5.8], [6.8, 6.8, 1.6], bronce(1), [0, 0, 45])
        e.cen(h, [0, 38.6, -6.4], [5.4, 5.4, 1.4], bronce(2))
        e.cen(h, [0, 38.6, -7.3], [2.9, 2.9, 1.6], cristal(1, 1, 0.95, 0.40, 0.74), [0, 0, 45])
        # el espinazo: placas una sobre otra, con su cresta
        for k, (y, w) in enumerate(((46.0, 7.6), (41.4, 8.4), (36.8, 7.4), (32.4, 6.0))):
            e.cen(h, [0, y, 5.2 + 0.25 * (k % 2)], [w, 6.4, 1.7], placa(1, -1, "south", tono=0.40, quilla=True, sem=20 + k), [-9, 0, 0])
            l = (4.6, 4.2, 3.4, 2.4)[k]
            e.curva(h, [0, y + 0.4, 5.6], [(l * 0.55, 2.0 - 0.25 * k, 26, 0), (l * 0.6, 1.2 - 0.12 * k, 44, 0)], cuerno(sem=30 + k, oscuro=0.6), mas=0.4)

    def hombrera(self, s):
        e, h = self.e, "brazo_" + nombre(s)
        e.cen(h, [s * 12.4, 49.0, 0], [9.0, 1.8, 10.2], placa(0, s, "up", tono=0.42, quilla=True, sem=40 + s), [0, 0, -s * 8])
        e.cen(h, [s * 16.7, 45.6, 0], [1.7, 7.4, 10.0], placa(1, -1, ("east", "west"), tono=0.42, quilla=True, sem=44 + s), [0, 0, s * 9])
        e.cen(h, [s * 16.9, 41.0, 0], [1.5, 6.2, 8.8], placa(1, -1, ("east", "west"), tono=0.40, sem=48 + s), [0, 0, s * 5])
        for z in (-3.4, 3.4):
            e.cen(h, [s * 9.6, 50.0, z], [1.5, 1.2, 1.5], bronce(50), [0, 45, 0])
        e.curva(h, [s * 14.2, 49.6, 0.6], [(3.4, 2.5, 52, 60), (2.8, 1.6, 66, 40)], cuerno(sem=52 + s, oscuro=0.55), s=s, mas=0.5)

    # ------------------------------------------------------------------------------------------ las alas
    def ala(self, s):
        e, n = self.e, nombre(s)
        P = np.array([s * 3.2, 43.0, 6.4])
        X1, X2 = HUM, HUM + ANT
        # se arma acostada (x hacia afuera, z hacia los pies, y hacia atrás) y el hueso del hombro la pone de pie contra la espalda
        e.bone("hombro_" + n, P, "cuerpo", [-90, 0, 0])
        e.bone("ala_" + n, P, "hombro_" + n)
        e.bone("tela_" + n, P, "ala_" + n)
        en = lambda x, y=0.0, z=0.0: P + np.array([s * x, y, z])  # noqa: E731
        e.bone("ala2_" + n, en(X1), "ala_" + n)
        e.bone("tela2_" + n, en(X1), "ala2_" + n)
        e.bone("ala3_" + n, en(X2), "ala2_" + n)
        cuero = piel(0.46, (2.6, 2.0, 2.4), sem=60)
        h = "ala_" + n
        e.cen(h, en(1.0, 0.2, 0), [5.4, 5.0, 5.4], piel(0.42, (2.4, 2.0, 2.4), sem=61), [0, 45, 0])
        e.cen(h, en(8.0), [13.6, 3.8, 4.2], cuero)
        for k, x in enumerate((4.2, 8.8, 13.2)):
            e.cen(h, en(x, 2.2, -0.3), [5.8, 1.1, 4.9 - 0.3 * k], placa(0, s, "up", tono=0.42, quilla=k == 1, sem=62 + k + s), [0, 0, -s * 8])
        h = "ala2_" + n
        e.cen(h, en(X1, 0.2, -0.2), [4.8, 4.6, 5.0], placa(tono=0.42, plana=("up", "north"), sem=66), [0, 45, 0])
        e.cen(h, en(X1 + 6.6), [12.6, 3.0, 3.3], cuero)
        e.cen(h, en(X1 + 17.6), [12.4, 2.6, 2.8], cuero)
        for k, x in enumerate((4.6, 9.6, 14.4, 19.2)):
            if s < 0 and k == 2:
                continue                                # una que perdió
            e.cen(h, en(X1 + x, 1.8 - 0.08 * k, -0.2), [5.8, 1.0, 3.9 - 0.25 * k], placa(0, s, "up", tono=0.42, quilla=k % 2 == 0, sem=70 + k + s), [0, 0, -s * 7])
        e.curva(h, en(X1, 0.8, -1.8), [(3.2, 1.9, 24, 180 - 16), (2.8, 1.3, 6, 180 - 28)], cuerno(sem=74 + s, oscuro=0.6), s=s, mas=0.5)
        h = "ala3_" + n
        e.cen(h, en(X2, 0.1, 0), [3.7, 3.5, 3.7], placa(tono=0.45, plana=("up", "north"), sem=76), [0, 45, 0])
        for dx, k in ((-0.9, 1.0), (1.1, 0.72)):
            e.curva(h, en(X2 + dx, 0.5, -1.4), [(4.4 * k, 1.9 * k, 14, 180 - 10), (4.2 * k, 1.3 * k, -14, 180 - 26)], garra(77), s=s, mas=0.5)
        # los dedos: cada uno se arma recto y su hueso lo abre en abanico
        for k, (a, l) in enumerate(DEDOS):
            h = "dedo%d_%s" % (k, n)
            e.bone(h, en(X2), "ala3_" + n, [0, -s * a, 0])
            g = 2.0 - 0.16 * k
            for j, (t0, t1, w) in enumerate(((0.03, 0.38, 1.0), (0.36, 0.70, 0.76), (0.68, 0.96, 0.54))):
                e.tramo(h, en(X2 + l * t0), en(X2 + l * t1), max(0.9, g * w), max(0.9, g * w), cuerno("hueso", 0.10, 0.62, 0.15, 80 + j, 0.95)(t0 * 0.8, t1 * 0.8), mas=0)
                if j:
                    e.cen(h, en(X2 + l * t0), [g * w * 1.4] * 3, placa(tono=0.46, plana=("up",), rayas=0), [0, 45, 0])
            e.tramo(h, en(X2 + l * 0.94), en(X2 + l + 2.4), 0.9, 0.9, garra()(0.5, 1.0), 45, mas=0)
        self.telas(s, P, en, X1, X2)

    def telas(self, s, P, en, X1, X2):
        e, n = self.e, nombre(s)
        ras = {1: [(9, 24, 90, 7, 1.8)], 2: [(7, 29, 80, 12, 2.3), (17, 32, 104, 8, 1.7)], 10: [(33, 9, 200, 9, 2.0)], 11: [(30, 12, 208, 13, 2.4), (39, 6, 190, 6, 1.4)], 12: [(29, 9, 205, 9, 1.8)]}
        hoy = {2: [(12, 12, 1.7, 1.5)], 11: [(17, 5, 1.4, 1.5)]}
        if s < 0:
            ras = {1: [(5, 23, 86, 6, 1.6)], 2: [(13, 31, 98, 14, 2.5)], 10: [(26, 9, 206, 7, 1.7), (38, 7, 196, 6, 1.5)], 11: [(34, 9, 200, 10, 2.0)], 12: [(26, 10, 205, 11, 2.2)]}
            hoy = {10: [(18, 4, 1.3, 1.6)], 12: [(12, 4, 1.2, 1.4)]}

        def franja(a, b, la, lb, hondo):
            """Entre dos huesos: cuelga de la hasta lb, con la orilla comida hacia adentro."""
            def d(x, z):
                t = np.clip((x - a) / (b - a), 0, 1)
                m = la + (lb - la) * t - hondo * np.sin(math.pi * t)
                return 1 - z / m, (x < a - 0.6) | (x > b + 0.6) | (z < 0) | (z > m)
            return d

        def abanico(k):
            """Entre un dedo y el que sigue (medido desde el primero)."""
            (a0, r0), (a1, r1) = DEDOS[k], DEDOS[k + 1]

            def d(x, z):
                r, a = np.hypot(x, z), np.degrees(np.arctan2(z, x))
                t = np.clip(a / (a1 - a0), 0, 1)
                m = r0 + (r1 - r0) * t - 8.5 * np.sin(math.pi * t) ** 0.8
                return 1 - r / m, (a < 0) | (a > a1 - a0 + 0.8) | (r > m)
            return d

        def tela(cual, ox, dentro):
            def f(p):
                x, z = np.abs(p.x - P[0]) - ox, p.z - P[2]
                d, fuera = dentro(x, z)
                q = Pintura(p, "tela", 0.27 + 0.40 * rampa(0.95, 0.10, d) - 0.10 * rampa(0.12, 0.0, d))
                roto = np.full(x.shape, 9.0)
                for a, b, g, hondo, ancho in ras.get(cual, []):
                    r = math.radians(g)
                    ux, uz = -math.cos(r) if cual < 10 else math.cos(r), -math.sin(r)
                    t = (x - a) * ux + (z - b) * uz
                    k = np.abs((x - a) * uz - (z - b) * ux) + (nube(p.x, 0, p.z, 1.6, cual + int(hondo)) - 0.5) * 1.4
                    roto = np.minimum(roto, np.where((t > -6) & (t < hondo), k - ancho * np.clip(1 - t / hondo, 0, 1.4), 9))
                for a, b, r0, k in hoy.get(cual, []):
                    roto = np.minimum(roto, np.hypot((x - a) / k, z - b) - r0 + (nube(p.x, 0, p.z, 1.4, int(a)) - 0.5) * 1.2)
                v = self.venas(p, cual * 10 + s, s, cual >= 10)
                q.tono = np.where(v == 1, q.tono - 0.15, np.where(v == 2, q.tono + 0.08, q.tono))
                q.tono += (nube(p.x, 0, p.z, 5, 500 + cual) - 0.5) * 0.18
                o = np.where(fuera, 0, d)
                q.tono = np.where(o < 0.035, 0.84, q.tono)
                q.tono = np.where(roto < 0.5, 0.86, np.where(roto < 1.4, q.tono - 0.12, q.tono))
                hay, _ = label(~(fuera | (roto < 0)))
                tam = np.bincount(hay.ravel())
                q.hueco[:] = (hay == 0) | (tam[hay] < 40)
                q.brilla[:] = 0.10 + 0.26 * np.clip(q.tono - 0.35, 0, 1)
                q.liso[:] = 0.7
                if self.variante == "tormenta":
                    q.pon((v == 1) & (nube(p.x, 0, p.z, 6, 700 + cual) > 0.50), "cristal", 0.55 + 0.35 * d, 0.85)
                elif self.variante == "brasa":
                    q.pon((o < 0.06) | (roto < 1.1), "cristal", 0.35 + 0.4 * nube(p.x, 0, p.z, 2.0, 710), 0.75)
                elif self.variante == "escarcha":
                    q.pon((o < 0.05) & (nube(p.x, 0, p.z, 1.6, 720) > 0.45), "cristal", 0.85, 0.7)
                return q
            return f

        def lam(h, x0, w, z1, cual, ox, d, y):
            a = en(x0, y)
            e.lamina(h, [a[0] if s > 0 else a[0] - w, a[1], a[2]], [w, 0, z1], tela(cual, ox, d), grosor=0.24)

        lam("tela_" + n, -1, X1 + 1.6, 30, 1, 0, franja(-1, X1, L0, L1, 3.0), -0.2)
        lam("tela2_" + n, X1 - 0.6, X2 - X1 + 1.2, 38, 2, X1, franja(0, X2 - X1, L1, L2, 6.0), 0.0)
        for k in range(3):
            h = "red%d_%s" % (k, n)
            e.bone(h, en(X2), "dedo%d_%s" % (k, n))
            r = max(DEDOS[k][1], DEDOS[k + 1][1])
            alto = r * math.sin(math.radians(DEDOS[k + 1][0] - DEDOS[k][0])) + 1.5
            lam(h, X2, math.ceil(r + 1), math.ceil(alto), 10 + k, X2, abanico(k), -0.22 + 0.22 * k)

    @staticmethod
    def venas(p, sem, s, abanico):
        r = np.random.RandomState(abs(sem) * 7 + 3)
        a = np.zeros((p.nv, p.nu), np.uint8)

        def rama(x, z, g, n, h):
            for _ in range(int(n)):
                i, j = int(x), int(z)
                if 0 <= i < p.nu and 0 <= j < p.nv:
                    a[j, i] = 1
                x += math.cos(g)
                z += math.sin(g)
                g += r.uniform(-0.12, 0.12)
                if h and r.rand() < 0.05:
                    rama(x, z, g + r.choice([-1, 1]) * r.uniform(0.35, 0.7), n * 0.45, h - 1)

        if abanico:
            for g in (0.10, 0.24, 0.38):
                rama(0 if s > 0 else p.nu - 1, 0, g if s > 0 else math.pi - g, 60, 1)
        else:
            m = max(3, p.nu // 6)
            for k in range(m):
                rama((k + 0.3 + 0.4 * r.rand()) * p.nu / m, 0, math.pi / 2 + r.uniform(-0.2, 0.2), 60, 1)
        a = a[p.v, p.u]
        b = np.zeros_like(a)
        b[:, 1:] |= a[:, :-1]
        return np.where(a, 1, np.where(b, 2, 0))


def objeto(ruta, salida):
    """El mismo modelo con las alas alzadas y a medio cerrar, como un escudo: así se ve en el inventario y en la mano."""
    d = json.load(open(ruta))
    p = Ala().m("ala", -62, 6).m("ala2", 108, 4).m("ala3", 26, 3)
    for i, (a, _) in enumerate(DEDOS):
        p.m("dedo%d" % i, -a * 0.30)
    for b in d["minecraft:geometry"][0]["bones"]:
        if b["name"] in p:
            b["rotation"] = [round(x + y, 3) for x, y in zip(b.get("rotation", [0, 0, 0]), p[b["name"]])]
        elif b["name"] == "cuerpo":
            b["pivot"] = [0, 0, 0]
    json.dump(d, open(salida, "w"), separators=(",", ":"))


def achicar(ruta, k=ESCALA):
    """Todo el modelo a la mitad (las texturas quedan igual: cada cara trae su propio pedazo)."""
    d = json.load(open(ruta))
    for b in d["minecraft:geometry"][0]["bones"]:
        b["pivot"] = [round(v * k, 4) for v in b["pivot"]]
        for c in b.get("cubes", []):
            for n in ("origin", "size", "pivot"):
                if n in c:
                    c[n] = [round(v * k, 4) for v in c[n]]
    json.dump(d, open(ruta, "w"), separators=(",", ":"))


# ---------------------------------------------------------------------------------------------- animaciones
class Ala(Pose):
    """Ángulos de las dos alas a la vez: «barre» lleva hacia los pies, «sube» levanta hacia atrás de la espalda."""

    def m(self, hueso, barre=0.0, sube=0.0, tuerce=0.0):
        for s in (-1, 1):
            self.r("%s_%s" % (hueso, nombre(s)), tuerce, -s * barre, -s * sube)
        return self

    def dos(self, que, hueso, x, y, z):
        for s in (-1, 1):
            getattr(self, que)("%s_%s" % (hueso, nombre(s)), s * x if que == "p" else x, y, z)
        return self

    def pliega(self, k):
        """0 abiertas, 1 recogidas contra la espalda: el brazo baja, el antebrazo sube y los dedos cuelgan juntos."""
        self.m("ala", 74 * k, 10 * k).m("ala2", -158 * k, 5 * k).m("ala3", 166 * k, 3 * k)
        for i, (a, _) in enumerate(DEDOS):
            self.m("dedo%d" % i, (-a + 9 * i - 6) * k)
        for i in range(3):
            self.dos("e", "red%d" % i, 1, 1, 1 - 0.56 * k)
        self.dos("e", "tela", 1, 1, 1 - 0.72 * k).dos("e", "tela2", 1, 1, 1 - 0.74 * k)
        return self


def plegada(t):
    p, r = Ala(), math.sin(TAU * t / 3.2)
    return p.pliega(1).m("ala", 0, 1.6 * r).m("ala3", 1.2 * r, 0)


def carrera(t):
    """Corriendo se le entreabren y rebotan con el paso."""
    p, r = Ala(), math.sin(TAU * t / 0.5)
    return p.pliega(0.90).m("ala", 0, 6 + 3 * r).m("ala2", 0, 3 * r).m("ala3", 3 * r, 3)


def planeo(t):
    p, a, b = Ala(), math.sin(TAU * t / 2.4), math.sin(TAU * t / 2.4 - 0.9)
    p.m("ala", -10, 9 + 2.5 * a, 4).m("ala2", 12, -4 + 2.5 * b).m("ala3", 2, -3 + 3 * b)
    for i in range(4):
        p.m("dedo%d" % i, 0.8 * math.sin(TAU * t / 1.2 + i), 2.2 * math.sin(TAU * t / 1.2 - i * 0.8))
    return p


def picada(t):
    """En picada las mete para bajar más rápido."""
    p, r = Ala(), math.sin(TAU * t / 0.34)
    p.m("ala", 26, 4 + 0.8 * r).m("ala2", -40, 2).m("ala3", 62 + r, 1)
    for i, (a, _) in enumerate(DEDOS):
        p.m("dedo%d" % i, -a * 0.42)
    for i in range(3):
        p.dos("e", "red%d" % i, 1, 1, 0.66)
    return p.dos("e", "tela", 1, 1, 0.8).dos("e", "tela2", 1, 1, 0.72)


def freno(t):
    """Al subir o frenar las abre de más, como paracaídas."""
    p, a = Ala(), math.sin(TAU * t / 1.6)
    p.m("ala", -20, 20 + 3 * a, -10).m("ala2", 14, 8 + 3 * a).m("ala3", -4, 6)
    for i in range(4):
        p.m("dedo%d" % i, -2 + 2 * i, 3 * math.sin(TAU * t / 0.8 - i))
    return p


def aleteo(t):
    """Un aletazo: sube, azota hacia abajo y se abre otra vez (0.62 s)."""
    p = Ala()
    s = curva(t, (0, 9), (0.13, 58), (0.30, -46), (0.42, -30), (0.62, 9))
    c = curva(t, (0, -4), (0.17, -26), (0.31, 26), (0.45, 6), (0.62, -4))
    m = curva(t, (0, -3), (0.20, -30), (0.33, 34), (0.48, 8), (0.62, -3))
    b = curva(t, (0, -10), (0.13, 8), (0.30, -16), (0.62, -10))
    p.m("ala", b, s, 4).m("ala2", 12 + 0.5 * (b + 10), c).m("ala3", 2 + 0.6 * (b + 10), m)
    for i in range(4):
        p.m("dedo%d" % i, 0, curva(t, (0, 0), (0.22, -12), (0.34, 14), (0.50, 0), (0.62, 0)))
    return p


CLIPS = (("plegada", 3.2, True, plegada, 0.4), ("carrera", 0.5, True, carrera, 0.0625), ("planeo", 2.4, True, planeo, 0.15), ("picada", 0.34, True, picada, 0.0425), ("freno", 1.6, True, freno, 0.1), ("aleteo", 0.62, False, aleteo, 0.031))


def animaciones(ruta):
    lista = []
    for n, dura, ciclo, f, paso in CLIPS:
        a = Anim(n, dura, ciclo)
        k = int(round(dura / paso))
        cuadros = [(round(dura * i / k, 4), f(dura * i / k)) for i in range(k + 1)]
        for h in dict.fromkeys(q for _, p in cuadros for q in p):
            clave = isinstance(h, tuple)
            cero = [1.0, 1.0, 1.0] if clave and h[0] == "esc" else [0.0, 0.0, 0.0]
            v = {t: ([round(q, 3) for q in p.get(h, cero)], C) for t, p in cuadros}
            if ciclo:
                v[round(dura, 4)] = v[0.0]
            if all(abs(x - y) < 1e-3 for q, _ in v.values() for x, y in zip(q, cero)):
                continue
            (a.pos if clave and h[0] == "pos" else a.scale if clave else a.rot)(h[1] if clave else h, v)
        lista.append(a)
    save_anims("alas", lista, ruta)


if __name__ == "__main__":
    sal = sys.argv[1] if len(sys.argv) > 1 else "/tmp/dv2"
    prueba = "maniqui" in sys.argv
    for v in (None, *VARIANTES):
        f = "_" + v if v else ""
        g = os.path.join(sal, "geo", "alas.geo.json")
        print("alas" + f, Alas(v, prueba).e.build(g, os.path.join(sal, "textures", "alas" + f + ".png"), os.path.join(sal, "textures", "alas" + f + "_brillo.png"), lejos=7))
        achicar(g)
        b = g.replace(".geo.json", "_brillo.geo.json")
        achicar(b)
        objeto(g, g.replace("alas.geo", "alas_objeto.geo"))
        objeto(b, b.replace("alas_brillo.geo", "alas_objeto_brillo.geo"))
        if prueba:
            break
    animaciones(os.path.join(sal, "animations", "alas.animation.json"))
