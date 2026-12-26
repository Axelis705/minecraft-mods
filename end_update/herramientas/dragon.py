#!/usr/bin/env python3
"""El Dragón del End, segunda versión: puesto caja por caja (ver escultor.py y pinceles.py).

    python3 end_update/herramientas/dragon.py [parte...]        (sin nada: el dragón completo)

Quién es: el guardián que alguien encadenó a su campana hace siglos. Obsidiana en placas que se enciman como una armadura, panza pálida,
cuernos de hueso: el izquierdo se lo rompieron y se lo remataron con bronce; en la cuenca del otro lado le creció un cristal. Trae el
collar, un grillete en la pata y pedazos de cadena; las alas están rotas. En el pecho le late lo que cuida.

El frente mira a -z. Se dibuja al doble (1 unidad = 1/8 de bloque). Los huesos (nombres y pivotes) son los mismos de la primera versión,
para que sigan sirviendo las animaciones: root > cuerpo > (pecho > cuello1..5 > cabeza > mandibula; cadera > cola1..8 > hoja;
ala_r/l > ala2 > ala3 (y sus telas); brazo > brazo2 > mano; pierna > pierna2 > tobillo > pie).
"""
import json
import math
import os
import sys

import numpy as np
from scipy.ndimage import label

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from escultor import Escultor, Pintura, azar, nube  # noqa: E402
from pinceles import RAMPAS, VARIANTES, bronce, cristal, cuerno, garra, largo, liso, panza, piel, placa, suave  # noqa: E402


def lado(s):
    return "l" if s > 0 else "r"


def ojo(p, cerrado=False):
    """Almendra encendida con pupila de rendija. Cerrado: se lo cortaron; apenas asoma una raya de luz."""
    q = Pintura(p, "obsi", 0.05)
    if cerrado:
        if p.cara in ("east", "west"):
            a, b = p.lz / p.sz * 2, p.ly / p.sy * 2
            q.pon(np.abs(b) < 1.2, "piel", 0.34 + 0.10 * b, 0, 0.4)
            q.pon((np.abs(b + 0.28 * a + 0.2) < 0.16) & (np.abs(a) < 0.62), "cristal", 0.52, 0.55, 1)
        return q
    if p.cara == "north":
        q.pon(np.abs(p.ly / p.sy * 2) < 0.62, "cristal", 0.78, 1.0, 1)          # también se le ve de frente
    if p.cara in ("east", "west"):
        a, b = p.lz / p.sz * 2, p.ly / p.sy * 2                       # -1..1; a = -1 es hacia la nariz
        dentro = (np.abs(a) ** 1.6 + np.abs(b - 0.25 * a) ** 1.5) < 0.98
        q.pon(dentro, "cristal", 0.80 - 0.22 * np.abs(a) + 0.16 * b, 1.0, 1)
        q.pon(dentro & (np.abs(a + 0.12) < 0.13), "obsi", 0.02, 0, 1)
    return q


class Dragon:
    def __init__(self, variante=None):
        self.variante = variante
        self.e = Escultor("geometry.dragon_end", {**RAMPAS, **VARIANTES.get(variante, {})})
        self.e.nivel, self.e.niveles, self.e.retoque = 0, 4, self.heridas

    # ------------------------------------------------------------------------------------------ lo que le van haciendo
    # (desde qué nivel, hueso, de dónde a dónde, qué tan ancho): cortes en la piel por donde se le ve lo que trae adentro. El nivel es la fase
    CORTES = [
        (1, "cuerpo", (-12, 48, 7), (-11, 34, 17), 1.3), (1, "cuerpo", (-12, 47, 11.5), (-11, 35, 21), 1.0), (1, "pecho", (12, 51, -13), (18, 37, -3), 1.5), (1, "cuello2", (-6, 50, -38), (-8, 38, -31), 1.3),
        (1, "pierna_l", (18, 40, 22), (18, 27, 32), 1.4), (1, "cola2", (7, 47, 51), (8, 37, 58), 1.2), (1, "ala_r", (-18, 54, -14), (-28, 53, -5), 1.3), (1, "brazo_r", (-20, 38, -14), (-20, 27, -6), 1.2),
        (2, "cabeza", (-6.6, 54.5, -87.0), (-6.9, 38.0, -97.5), 1.25), (2, "cabeza", (-6.0, 51, -82), (-7.0, 40, -88.5), 0.75), (2, "pecho", (-10, 50, -22), (-8, 28, -27), 2.0), (2, "pecho", (-15, 49, -16), (-15, 33, -8), 1.8),
        (2, "cadera", (14, 47, 24), (13, 33, 36), 2.0), (2, "cuello4", (5, 49, -60), (6, 37, -54), 1.5), (2, "cola4", (-6, 45, 75), (-6, 36, 83), 1.4), (2, "pierna_r", (-19, 41, 34), (-18, 27, 24), 1.6),
        (2, "ala_l", (14, 54, -13), (26, 53, -5), 1.6), (2, "mandibula", (6.6, 41, -84), (6.2, 36, -96), 1.1),
        (3, "cuerpo", (12, 49, 6), (11, 32, 21), 2.7), (3, "pecho", (14, 52, 2), (16, 35, -16), 2.4), (3, "cadera", (-14, 48, 24), (-13, 32, 37), 2.6), (3, "cuello3", (-6, 50, -49), (-6, 36, -43), 2.0),
        (3, "cabeza", (6.8, 50, -76), (6.6, 38, -86), 1.4), (3, "cuello1", (9, 52, -30), (9, 36, -23), 2.0), (3, "ala2_r", (-50, 53, -13), (-66, 52, -5), 1.8), (3, "brazo_l", (20, 40, -4), (20, 26, -14), 2.0),
        (3, "cola1", (8, 49, 38), (9, 34, 47), 2.2), (3, "cola5", (4.6, 44, 87), (4.8, 36, 94), 1.4)]

    def heridas(self, p, q, nivel):
        h, m = p.it["h"], p.m
        x, y, z = m[..., 0], m[..., 1], m[..., 2]
        if nivel >= 3 and h in ("ala3_l", "tela3_l"):
            # el ala izquierda ya no llega completa: se la arrancaron a la mitad
            r = np.hypot(x - 82, z + 9) + (nube(x, y, z, 3.0, 811) - 0.5) * 9 + 3.5 * np.sin(np.arctan2(z + 9, x - 82) * 9)
            q.hueco |= r > 33
            q.pon(r > 30.6, "carne", 0.42, 0.0, 0.5)
            q.pon((r > 32.0) & (nube(x, y, z, 2.2, 812) > 0.45), "cristal", 0.7, 0.85, 1)
        if p.it["lam"]:
            return
        for desde, hueso, a, b, ancho in self.CORTES:
            if nivel < desde or h != hueso and not (hueso == "cabeza" and h == "ojos"):
                continue
            a, b = np.array(a, float), np.array(b, float)
            d = b - a
            t = np.clip(((m - a) @ d) / (d @ d), 0, 1)
            lejos = np.sqrt((((a + t[..., None] * d) - m) ** 2).sum(-1))
            # la herida es un corte: cuenta la distancia sobre la piel, no lo hondo que esté la pieza
            w = ancho * (1.0 + 0.16 * (nivel - desde)) * np.sin(math.pi * np.clip(t, 0.03, 0.97)) ** 0.55
            lejos = np.maximum(0, lejos - 1.6) + 0.45 * np.minimum(lejos, 1.6) + (nube(x, y, z, 1.7, 820) - 0.5) * (0.5 if hueso == "cabeza" else 0.9)
            q.pon(lejos < w + 1.0, None, np.maximum(0.04, q.tono - 0.15))
            q.pon(lejos < w + 0.35, None, np.minimum(0.9, q.tono + 0.26))        # la orilla levantada
            q.pon(lejos < w, "carne", 0.16 + 0.34 * nube(x, y, z, 1.1, 821), 0.10, 0.5)
            q.pon(lejos < w * 0.16 - 0.12, "cristal", 0.44 + 0.30 * nube(x, y, z, 1.5, 822), 0.60, 1)

    # ------------------------------------------------------------------------------------------ esqueleto
    def esqueleto(self):
        b = self.e.bone
        b("root", [0, 0, 0])
        b("cuerpo", [0, 40, 12], "root")
        b("pecho", [0, 40, 4], "cuerpo", [-6, 0, 0])
        b("nucleo", [0, 34, -22], "pecho")
        b("cristales", [0, 52, 0], "pecho")
        b("cadera", [0, 40, 24], "cuerpo", [5, 0, 0])
        z, padre = -18.0, "pecho"
        for i, r in enumerate([-30, -20, -4, 18, 24]):
            b("cuello%d" % (i + 1), [0, 43, z], padre, [r, 0, 0])
            padre, z = "cuello%d" % (i + 1), z - 12
        b("collar", [0, 43, -22.5], "cuello1")
        b("cadena", [0, 32, -22.5], "cuello1", [54, 0, 0])
        b("cabeza", [0, 43, -78], "cuello5", [22, 0, 0])
        b("ojos", [0, 46, -92], "cabeza")
        b("boca", [0, 40.4, -107], "cabeza")                 # de aquí salen el fuego y el rayo
        b("mandibula", [0, 40.4, -82], "cabeza", [16, 0, 0])
        b("garganta", [0, 40, -84], "mandibula")
        z, padre = 37.0, "cadera"
        for i, r in enumerate([-16, -10, -4, 6, 10, 10, 8, 6]):
            b("cola%d" % (i + 1), [0, 40, z], padre, [r, 0, 0])
            padre, z = "cola%d" % (i + 1), z + 12
        b("hoja", [0, 40, z], padre)
        for s in (-1, 1):
            l = lado(s)
            Y, Z = 49.0, -9.0
            b("ala_" + l, [s * 10, Y, Z], "pecho", [0, s * 14, -s * 34])
            b("ala2_" + l, [s * 41, Y, Z], "ala_" + l, [0, 0, s * 12])
            b("ala3_" + l, [s * 82, Y, Z], "ala2_" + l, [0, 0, s * 16])
            b("tela_" + l, [s * 10, Y, Z], "ala_" + l)
            b("tela2_" + l, [s * 41, Y, Z], "ala2_" + l)
            b("tela3_" + l, [s * 82, Y, Z], "ala3_" + l)
            b("dedo_" + l, [s * 41, Y, Z], "ala2_" + l)
            x = s * 14.5
            b("brazo_" + l, [x, 40, -9], "pecho", [16, 0, -s * 5])
            b("brazo2_" + l, [x, 20.5, -8], "brazo_" + l, [-34, 0, 0])
            b("mano_" + l, [x, 0.5, -8], "brazo2_" + l, [24, 0, s * 5])
            x = s * 11.5
            b("pierna_" + l, [x, 40, 30], "cadera", [-20, 0, -s * 4])
            b("pierna2_" + l, [x, 21, 26], "pierna_" + l, [52, 0, 0])
            b("tobillo_" + l, [x, 7, 27], "pierna2_" + l, [-62, 0, 0])
            b("pie_" + l, [x, -5, 27], "tobillo_" + l, [25, 0, s * 4])

    # ------------------------------------------------------------------------------------------ cabeza
    def cabeza(self):
        e, h = self.e, "cabeza"
        X, Y, Z = 0.0, 43.0, -78.0

        def c(x, y, z):
            return [X + x, Y + y, Z + z]

        cuero = piel(0.50, (2.6, 2.1, 3.2), sem=3)
        # el cráneo y el hocico, que se va afinando
        e.cen(h, c(0, 2.6, -6.5), [12.6, 10.4, 15], cuero, [4, 0, 0])
        e.cen(h, c(0, 2.2, -18), [9.6, 7.0, 12], cuero, [7, 0, 0])
        e.cen(h, c(0, 1.0, -26.6), [7.6, 5.2, 9.6], cuero, [5, 0, 0])
        e.cen(h, c(0, 0.9, -31.6), [6.6, 4.8, 4.0], cuero, [-6, 0, 0])
        # techo del hocico: dos aguas de placa, y la frente
        for s in (-1, 1):
            e.cen(h, c(s * 2.1, 5.6, -19.2), [4.9, 1.6, 12.6], placa(tono=0.40, sem=1), [9, -s * 3, s * 21])
            e.cen(h, c(s * 1.8, 3.6, -27.6), [4.0, 1.4, 8.6], placa(tono=0.44, sem=2), [8, -s * 3, s * 21])
            e.cen(h, c(s * 1.5, 3.3, -32.4), [3.2, 1.3, 3.4], placa(tono=0.46, sem=3), [-10, 0, s * 18])
            # narices, con un hilo de luz adentro
            e.cen(h, c(s * 2.7, 1.9, -33.0), [2.0, 2.2, 3.0], placa(eje=2, plana=("east", "west", "up"), tono=0.42), [-8, s * 14, 0])
            e.cen(h, c(s * 2.95, 1.9, -34.35), [1.1, 1.1, 0.7], liso("cristal", 0.26, 0.55), [-8, s * 14, 0])
        e.cen(h, c(0, 8.0, -12.8), [8.6, 2.6, 9.8], placa(tono=0.42, quilla=True, sem=4), [15, 0, 0])
        e.cen(h, c(0, 9.0, -4.0), [10.6, 2.6, 11.0], placa(tono=0.38, sem=5), [3, 0, 0])
        # la gema de la frente, en su engaste
        e.cen(h, c(0, 8.7, -14.6), [4.8, 1.6, 4.8], bronce(3), [15, 45, 0])
        e.cen(h, c(0, 9.4, -14.6), [3.3, 1.8, 3.3], cristal(2, 1, 0.95, 0.45, 0.80), [15, 45, 0])
        # el cuerno de la nariz
        e.curva(h, c(0, 4.0, -31.4), [(3.0, 2.4, 44, 0), (2.8, 1.7, 30, 0), (2.4, 0.9, 18, 0)], cuerno(sem=5, oscuro=0.3), gira=45)
        for s in (-1, 1):
            # la ceja: pesada, sube de la nariz a la sien. Es lo que le da la mirada
            e.cen(h, c(s * 5.5, 6.6, -12.8), [5.4, 3.0, 12.4], placa(tono=0.40, quilla=True, sem=6 + s, plana=("up", "east", "west")), [20, s * 15, s * 24])
            e.cen(h, c(s * 4.5, 4.7, -18.8), [3.8, 2.4, 6.0], placa(tono=0.42, sem=8 + s), [30, s * 12, s * 20])
            # pómulo y sien
            e.cen(h, c(s * 6.5, 0.2, -10.0), [2.8, 4.4, 11.4], placa(plana=("east", "west"), quilla=True, rayas=2, tono=0.47, sem=10 + s), [6, s * 9, s * 6])
            e.cen(h, c(s * 6.9, 4.2, -3.8), [2.4, 6.4, 8.4], placa(plana=("east", "west"), quilla=True, rayas=2, tono=0.47, sem=12 + s), [10, s * 8, 0])
            # cuenca hundida
            e.cen(h, c(s * 5.0, 3.5, -15.0), [2.0, 3.4, 6.4], liso("obsi", 0.10), [8, s * 6, 0])
        # el ojo bueno, y del otro lado el cristal que le creció donde estaba el suyo
        e.cen("ojos", c(-5.8, 3.3, -15.0), [1.2, 3.2, 6.2], lambda p: ojo(p, self.e.nivel >= 2), [14, -8, 0], caras=("east", "west", "up", "down"))
        for x, y, z, l, g, sube, abre in ((5.4, 3.6, -15.6, 5.4, 2.2, 10, 62), (5.5, 4.4, -13.6, 4.2, 1.7, 34, 40), (5.6, 2.7, -16.6, 3.2, 1.4, -14, 104), (5.6, 2.8, -13.4, 2.8, 1.3, -20, 50)):
            e.curva("ojos", c(x, y, z), [(l * 0.62, g, sube, abre), (l * 0.38, g * 0.55, sube, abre)], lambda a, b: cristal(2, 1, 0.9, 0.30 + 0.3 * a, 0.62 + 0.36 * b), gira=45, mas=0.2)
        # cuernos. El derecho entero; el izquierdo roto a la mitad, con un remate de bronce y luz en la herida
        grande = [(8, 5.6, 38, 28), (9, 5.0, 22, 22), (9, 4.2, 13, 9), (8, 3.3, 24, -3), (7, 2.4, 40, -9), (5.5, 1.4, 54, -8)]
        for s in (-1, 1):
            e.cen(h, c(s * 4.6, 8.6, -1.6), [7.4, 7.0, 4.4], placa(tono=0.36, plana=("up", "east", "west", "south")), [38, s * 28, 0])
        e.curva(h, c(-4.6, 8.6, -1.6), grande, cuerno(sem=1), s=-1)
        fin = e.curva(h, c(4.6, 8.6, -1.6), [grande[0], grande[1], (4.5, 4.4, 13, 9)], lambda a, b: cuerno(sem=2)(a * 0.45, b * 0.45), s=1)
        for dx, dy, l, g in ((1.0, 0.9, 3.4, 1.7), (-1.0, 0.7, 2.2, 1.8), (0.9, -1.0, 1.8, 1.8), (-0.9, -1.0, 2.8, 1.6)):
            e.curva(h, fin + np.array([dx, dy, -0.6]), [(l, g, 13, 9)], lambda a, b: cuerno(sem=4)(0.42, 0.7), s=1, mas=0.4)
        e.curva(h, fin + np.array([0, 0, -1.0]), [(2.4, 1.9, 13, 9)], lambda a, b: liso("cristal", 0.72, 0.9), s=1, gira=45, mas=0)
        a = np.array(c(4.6, 8.6, -1.6))
        for t, g in ((12.4, 6.2), (14.4, 5.9)):
            r1, r2 = [math.radians(v) for v in (38, 28)], [math.radians(v) for v in (22, 22)]
            q = a + 8 * np.array([math.sin(r1[1]) * math.cos(r1[0]), math.sin(r1[0]), math.cos(r1[1]) * math.cos(r1[0])]) + (t - 8) * np.array([math.sin(r2[1]) * math.cos(r2[0]), math.sin(r2[0]), math.cos(r2[1]) * math.cos(r2[0])])
            e.cen(h, q, [g, g, 1.4], bronce(8), [22, 22, 0])
        # cuernos menores, púas de la mejilla y la cresta de la nuca
        for s in (-1, 1):
            e.curva(h, c(s * 6.2, 5.6, -1.0), [(6.5, 3.4, 4, 36), (6.5, 2.7, 10, 30), (6, 1.9, 24, 16), (4.6, 1.1, 40, 6)], cuerno(sem=6 + s), s=s)
            e.curva(h, c(s * 6.8, 0.6, -5.4), [(5, 2.6, 2, 34), (4.6, 1.8, 8, 26), (3.6, 1.0, 20, 14)], cuerno(sem=8 + s, oscuro=0.6), s=s, gira=45)
            e.curva(h, c(s * 6.4, -2.0, -7.0), [(4.0, 2.0, -14, 40), (3.4, 1.1, -6, 26)], cuerno(sem=10 + s, oscuro=0.6), s=s, gira=45)
        for z, y, l, g in ((-7.6, 9.6, 0.8, 1.9), (-3.0, 9.8, 1.15, 2.3), (1.4, 9.2, 0.95, 2.1)):
            e.curva(h, c(0, y, z), [(4.6 * l, g, 48, 0), (4.0 * l, g * 0.68, 36, 0), (3.0 * l, g * 0.38, 22, 0)], cuerno(sem=int(z), oscuro=0.7), gira=45)
        # la boca: encías, paladar y dientes puestos uno por uno (ninguno igual a su vecino)
        e.cen(h, c(0, -1.9, -19.6), [6.8, 1.0, 25], liso("carne", 0.34))
        for s in (-1, 1):
            e.cen(h, c(s * 4.0, -1.4, -19.4), [1.0, 1.4, 10.6], liso("carne", 0.52), [7, -s * 5, 0])
            e.cen(h, c(s * 3.2, -1.7, -28.0), [1.0, 1.2, 8.6], liso("carne", 0.52), [5, -s * 5, 0])
        arriba = [(-32.6, 1.5, 2.0, 1.2), (-30.4, 3.0, 5.4, 1.9), (-28.0, 3.3, 2.4, 1.3), (-26.0, 3.5, 3.4, 1.5), (-23.8, 3.8, 1.9, 1.2), (-21.6, 4.1, 3.0, 1.5), (-19.2, 4.3, 2.2, 1.3), (-17.0, 4.5, 2.6, 1.4), (-14.8, 4.7, 1.6, 1.2)]
        for s in (-1, 1):
            for k, (z, x, l, g) in enumerate(arriba):
                if s > 0 and k == 3:
                    l = 1.2                                                    # el que perdió en una pelea
                self.diente(h, c(s * x, -1.6, z), l, g, -1, s, k)
        # la mandíbula
        m = "mandibula"
        for s in (-1, 1):
            e.cen(m, c(s * 5.2, -2.8, -7.0), [2.8, 6.6, 7.6], cuero, [12, s * 4, 0])
            e.cen(m, c(s * 4.2, -5.0, -15.2), [3.2, 3.6, 14.4], cuero, [-2, s * 6, 0])
            e.cen(m, c(s * 2.7, -5.0, -25.6), [2.9, 3.0, 9.4], cuero, [-2, s * 6, 0])
            e.cen(m, c(s * 5.7, -4.9, -12.6), [1.4, 4.2, 11.6], placa(plana=("east", "west"), quilla=True, rayas=2, tono=0.48, sem=20 + s), [6, s * 8, -s * 6])
            e.cen(m, c(s * 4.0, -5.2, -22.6), [1.2, 3.4, 8.4], placa(plana=("east", "west"), rayas=2, tono=0.50, sem=22 + s), [5, s * 7, -s * 6])
            e.curva(m, c(s * 5.6, -6.4, -8.0), [(4.4, 2.2, -26, 20), (4.0, 1.4, -14, 12), (3.0, 0.8, 0, 6)], cuerno(sem=24 + s, oscuro=0.6), s=s, gira=45)
            e.curva(m, c(s * 3.4, -6.4, -20.0), [(2.8, 1.6, -44, 14), (2.4, 0.9, -26, 10)], cuerno(sem=26 + s, oscuro=0.6), s=s, gira=45)
        e.cen(m, c(0, -5.0, -30.4), [5.4, 3.4, 3.8], cuero, [-10, 0, 0])
        e.cen(m, c(0, -5.4, -32.0), [4.2, 3.0, 1.6], placa(eje=1, hacia=1, plana=("north",), tono=0.46), [-16, 0, 0])
        for k, (z, w) in enumerate(((-27.0, 5.0), (-20.6, 6.4), (-13.4, 7.6))):
            e.cen(m, c(0, -6.7 - 0.12 * k, z), [w, 1.3, 7.8], panza(30 + k, 2, 1), [-7, 0, 0])
        e.curva(m, c(0, -6.6, -30.4), [(3.6, 2.2, -52, 0), (3.2, 1.4, -34, 0), (2.4, 0.8, -14, 0)], cuerno(sem=33, oscuro=0.5), gira=45)
        g = "garganta"
        e.cen(m, c(0, -4.6, -17.6), [6.4, 1.0, 25], liso("carne", 0.30))
        e.cen(g, c(0, -3.7, -15.0), [3.8, 1.2, 12], liso("carne", 0.62, eje=2, cambia=-0.18), [-3, 0, 0])
        e.cen(g, c(0, -3.5, -23.4), [2.8, 1.0, 6.4], liso("carne", 0.74, eje=2, cambia=-0.10), [7, 0, 0])
        e.cen(g, c(0, -1.6, -6.2), [6.6, 4.8, 2.0], liso("cristal", 0.55, 0.9))
        abajo = [(-31.4, 1.4, 2.4, 1.2), (-28.6, 2.7, 3.8, 1.6), (-26.4, 2.9, 1.8, 1.1), (-24.2, 3.1, 2.6, 1.3), (-21.4, 3.5, 1.7, 1.2), (-18.8, 3.9, 2.4, 1.3), (-16.2, 4.2, 1.5, 1.1)]
        for s in (-1, 1):
            for k, (z, x, l, w) in enumerate(abajo):
                self.diente(m, c(s * x, -3.6, z), l, w, 1, s, k + 20)

    def diente(self, h, a, l, g, va, s, sem):
        """Un colmillo de dos piezas, un poco chueco."""
        e = self.e
        x, z = (azar(sem, 1) - 0.5) * 14 + s * va * 5, (azar(sem, 2) - 0.5) * 12 + 5
        y = a[1]
        for k, (t0, t1, w) in enumerate(((-0.25, 0.62, 1.0), (0.55, 1.0, 0.62))):
            o = [a[0] - g * w / 2, y + va * l * t0 if va > 0 else y - l * t1, a[2] - g * w / 2]
            e.caja(h, o, [g * w, l * (t1 - t0), g * w], liso("hueso", 0.50 + 0.18 * k, eje=1, cambia=0.22, hacia=va), [z, 0, x], a)


    # ------------------------------------------------------------------------------------------ cuello, collar y cadena
    def cuello(self):
        e, Y = self.e, 43.0
        z = -18.0
        for i, a in enumerate([18.0, 15.6, 13.6, 12.0, 11.0]):
            h = "cuello%d" % (i + 1)
            e.cen(h, [0, Y, z - 6], [a * 0.80, a * 0.90, 14.8], piel(0.46, (3.4, 2.7, 4.2), sem=40))
            e.cen(h, [0, Y - a * 0.10, z - 6], [a * 0.92, a * 0.50, 13.6], piel(0.46, (3.4, 2.7, 4.2), sem=41))
            for s in (-1, 1):
                for k, zz in enumerate((-9.2, -3.2)):
                    v = z + zz
                    # dos hileras de placas por lado: la de arriba a dos aguas, la de los costados abriéndose hacia atrás
                    e.cen(h, [s * a * 0.235, Y + a * 0.47 + 0.15 * k, v], [a * 0.54, 1.7, 8.4], placa(tono=0.40, quilla=k == 1, sem=42 + i * 4 + k + s), [9, 0, s * 25])
                    if i == 2 and s > 0 and k == 0:
                        continue                                           # aquí le arrancaron una: se le ve lo de adentro
                    e.cen(h, [s * a * 0.475, Y + a * 0.13, v + 0.6], [1.6, a * 0.46, 7.8], placa(plana=("east", "west"), tono=0.44, sem=60 + i * 4 + k + s), [-6, s * 9, -s * 8])
                e.cen(h, [s * a * 0.33, Y - a * 0.43, z - 6], [a * 0.20, a * 0.20, 12.6], piel(0.50, (2.6, 2.2, 3), sem=44), [0, 0, 45])
            if i == 2:
                for dy, dz, l in ((1.6, -10.4, 4.0), (0.2, -8.4, 5.4), (2.6, -7.4, 3.0)):
                    e.curva(h, [a * 0.42, Y + dy, z + dz], [(l * 0.6, 1.7, 24, 58), (l * 0.4, 0.9, 24, 58)], lambda q, r: cristal(2, 1, 0.75, 0.2 + 0.3 * q, 0.6 + 0.35 * r), gira=45, mas=0.2)
            for k, zz in enumerate((-10.6, -7.0, -3.4) if i < 3 else (-10.2, -6.2, -2.4)):
                e.cen(h, [0, Y - a * 0.50 - 0.1 * k, z + zz], [a * 0.60, 1.8, 5.4], panza(50 + i * 3 + k, 2, 1), [-9, 0, 0])
            l, g = (8.6, 8.0, 7.2, 6.2, 5.4)[i], (3.0, 2.8, 2.6, 2.3, 2.1)[i]
            e.curva(h, [0, Y + a * 0.50, z - 5], [(l * 0.42, g, 52, 0, g * 1.5), (l * 0.36, g * 0.7, 40, 0, g), (l * 0.30, g * 0.42, 24, 0)], cuerno(sem=70 + i, oscuro=0.8))
            z -= 12
        self.collar()

    def collar(self):
        """La argolla de bronce: ocho tramos con runas, remaches y púas (dos rotas); de abajo cuelga la cadena."""
        e, h = self.e, "collar"
        y, z, r = 43.0, -22.5, 11.2
        for k in range(8):
            g = k * 45
            piv = [0, y, z]
            e.caja(h, [-4.9, y + r - 1.0, z - 3.2], [9.8, 2.2, 6.4], bronce(5, runas=True), [0, 0, g], piv)
            e.caja(h, [-5.1, y + r - 0.7, z - 3.9], [10.2, 2.4, 1.5], bronce(6), [0, 0, g], piv)
            e.caja(h, [-5.1, y + r - 0.7, z + 2.4], [10.2, 2.4, 1.5], bronce(7), [0, 0, g], piv)
            e.caja(h, [-1.3, y + r + 0.6, z - 1.3], [2.6, 1.6, 2.6], bronce(9), [0, 0, g + 22.5], piv)
            if k not in (4,):
                l = 1.6 if k in (1, 6) else 5.0
                e.caja(h, [-1.5, y + r + 1.0, z - 1.5], [3.0, 1.5, 3.0], bronce(10), [0, 0, g], piv)
                e.caja(h, [-1.0, y + r + 2.2, z - 1.0], [2.0, l * 0.6, 2.0], bronce(11), [0, 0, g], piv)
                if l > 2:
                    e.caja(h, [-0.55, y + r + 2.2 + l * 0.55, z - 0.55], [1.1, l * 0.5, 1.1], bronce(12), [0, 0, g], piv)
        # la argolla de donde sale la cadena
        c, yy = "cadena", y - r - 0.6
        e.caja(h, [-2.2, yy - 1.6, z - 2.2], [4.4, 2.4, 4.4], bronce(13))
        self.eslabones(c, [0, yy - 0.6, z], 3)

    def eslabones(self, h, a, n, g=1.25, w=2.2, l=5.2, eje=0):
        """Eslabones colgando de `a`: dos barras largas y dos cortas, uno de frente y otro de lado."""
        e, y = self.e, a[1]
        for k in range(n):
            de_frente = (k + eje) % 2 == 0
            for s in (-1, 1):
                p = [a[0] + (s * (w - g / 2) if de_frente else 0), y - l / 2, a[2] + (0 if de_frente else s * (w - g / 2))]
                e.cen(h, p, [g, l - g, g], self.fierro(k))
            for yy in (y - g / 2, y - l + g / 2):
                e.cen(h, [a[0], yy, a[2]], [2 * w - 0.8, g, g] if de_frente else [g, g, 2 * w - 0.8], self.fierro(k + 5))
            y -= l - 2 * g

    @staticmethod
    def fierro(k):
        return bronce(20 + k, viejo=0.35)

    # ------------------------------------------------------------------------------------------ tronco
    def tronco(self):
        e = self.e
        grande = (4.4, 3.5, 5.6)
        h = "pecho"
        e.cen(h, [0, 40.5, -6], [24, 22, 27], piel(0.45, grande, sem=80))
        e.cen(h, [0, 51.0, -6], [16.5, 4.6, 26], piel(0.42, grande, sem=81))
        e.cen(h, [0, 28.6, -9.5], [16.5, 9, 23], piel(0.48, grande, sem=82), [5, 0, 0])
        e.cen(h, [0, 24.0, -10.5], [11.0, 5, 19], piel(0.50, grande, sem=85), [7, 0, 0])
        for s in (-1, 1):
            e.cen(h, [s * 8.4, 33.0, -20.4], [12.4, 17.0, 8.0], piel(0.50, grande, sem=83), [-8, s * 17, s * 9])       # pectoral
            e.cen(h, [s * 12.6, 41, -2], [4, 15, 17], piel(0.48, grande, sem=84), [0, -s * 5, s * 4])
        # peto: placas pálidas en V, de la garganta a la panza, abiertas alrededor del corazón
        for k, (y, z, w, gx) in enumerate(((46.0, -23.6, 6.0, 8), (40.8, -25.4, 6.6, 2), (24.0, -23.2, 6.4, -20), (20.6, -19.4, 5.6, -44))):
            for s in (-1, 1):
                e.cen(h, [s * 3.5, y, z], [w, 6.4, 2.3], panza(90 + k, 1, -1), [gx, s * 17, s * 11])
        for s in (-1, 1):
            # la herida del pecho: placas levantadas a los lados y la luz que se le escapa
            e.cen(h, [s * 6.6, 34.4, -26.0], [5.4, 7.0, 2.2], panza(96 + s, 0, -s, ("north",)), [6, s * 34, s * 16])
            e.cen(h, [s * 6.2, 28.4, -25.6], [5.0, 6.2, 2.2], panza(98 + s, 0, -s, ("north",)), [-12, s * 34, -s * 12])
        n = "nucleo"
        e.cen(n, [0, 31.4, -24.2], [8.4, 11.6, 3.0], liso("cristal", 0.34, 0.55))
        e.cen(n, [0, 31.6, -25.4], [5.2, 8.0, 2.4], liso("cristal", 0.62, 0.95), [0, 0, 8])
        for x, y, l, g, sube, abre in ((0.2, 31.8, 9.0, 4.0, 10, 0), (-1.8, 34.2, 6.4, 2.8, 38, -22), (1.9, 29.2, 6.4, 2.9, -22, 26), (1.8, 34.8, 5.0, 2.2, 52, 28), (-2.0, 28.6, 5.0, 2.3, -40, -28), (-3.2, 31.4, 4.4, 1.9, 4, -46), (3.2, 32.2, 4.0, 1.8, 10, 50)):
            # (hacia el frente: se arma hacia atrás y se le da la vuelta con 180 - abre)
            e.curva(n, [x, y, -25.0], [(l * 0.62, g, sube, 180 - abre), (l * 0.38, g * 0.55, sube, 180 - abre)], lambda q, r: cristal(2, 1, 0.95, 0.20 + 0.25 * q, 0.44 + 0.42 * r), gira=45, mas=0.2, punta=False)
        for k, z in enumerate((-15.0, -9.6, -4.2, 1.2)):
            e.cen(h, [0, 21.6 + 0.95 * k, z], [11.6 - 0.3 * k, 2.2, 6.8], panza(100 + k, 2, 1), [2, 0, 0])
        # hombreras: tres láminas que se enciman, cada una con su púa
        for s in (-1, 1):
            v = 0.7 if s > 0 else 0.0
            e.cen(h, [s * 11.4, 52.6, -8.6], [10.5, 2.2, 16.5], placa(tono=0.40, quilla=True, sem=110 + s, vivo=v), [7, s * 5, s * 30])
            e.cen(h, [s * 16.2, 47.4, -8.2], [9.4, 2.2, 15.0], placa(tono=0.40, quilla=True, sem=112 + s, vivo=v * 0.6), [6, s * 6, s * 62])
            e.cen(h, [s * 17.2, 41.0, -7.6], [2.2, 9.0, 13.0], placa(plana=("east", "west"), tono=0.42, sem=114 + s), [0, s * 8, s * 6])
            e.curva(h, [s * 14.6, 52.2, -3.0], [(5.4, 2.8, 22, 38), (4.8, 1.9, 10, 26), (3.8, 1.0, -4, 14)], cuerno(sem=116 + s, oscuro=0.7), s=s)
            e.curva(h, [s * 17.6, 45.4, -3.4], [(4.4, 2.2, 4, 40), (3.8, 1.3, -6, 24)], cuerno(sem=118 + s, oscuro=0.7), s=s)
        self.lomo(h, [(-17.4, 54.2, 8.6, 9.0, 0), (-9.4, 54.8, 9.2, 9.4, 0), (-1.4, 54.4, 9.0, 9.4, 1)], [(-14.6, 9.5, 3.4), (-7.0, 13.5, 4.0), (0.8, 12.0, 3.8)], 55.0)
        # el cristal que le brota del hombro izquierdo (de ahí saca el escudo)
        c = "cristales"
        for x, y, z, l, g, at, la in ((7.6, 53.0, -4.4, 21, 5.6, 26, 18), (11.6, 51.4, 0.8, 15, 4.6, 40, 34), (5.0, 53.4, 2.4, 16, 4.4, 48, 8), (11.4, 51.6, -9.6, 12, 4.0, 10, 40), (8.0, 52.6, 6.4, 11, 3.6, 62, 22), (14.2, 49.0, -4.4, 9, 3.2, 24, 62),
                                         (-6.2, 53.6, 3.4, 10, 3.4, 46, -16), (-9.0, 52.6, 5.4, 7, 2.8, 56, -34)):
            self.punta(c, x, y, z, l, g, at, la, x > 0)
        # la cintura: se le marcan las costillas
        h = "cuerpo"
        e.cen(h, [0, 39.6, 14.6], [19, 18.6, 21.6], piel(0.44, grande, sem=120))
        e.cen(h, [0, 49.2, 14.6], [13, 3.4, 21], piel(0.42, grande, sem=121))
        for s in (-1, 1):
            for k in range(4):
                z = 5.6 + 4.7 * k
                a, b, c, d = [s * (8.4 - 0.2 * k), 48.6, z - 1.2], [s * (11.4 - 0.45 * k), 42.4, z], [s * (11.0 - 0.45 * k), 35.6, z + 1.8], [s * (7.4 - 0.3 * k), 30.4, z + 4.0]
                for q, (p0, p1) in enumerate(((a, b), (b, c), (c, d))):
                    e.tramo(h, p0, p1, 2.5 - 0.3 * q, 2.0, piel(0.60 - 0.05 * q, (3, 2.6, 3), "piel", 0.5, 122), mas=1.0)
        for k, z in enumerate((6.6, 12.0, 17.4, 22.8)):
            e.cen(h, [0, 29.6 + 0.25 * k, z], [11.4 - 0.5 * k, 2.2, 6.8], panza(130 + k, 2, 1), [-7, 0, 0])
        self.lomo(h, [(7.0, 51.4, 8.4, 9.2, 0), (15.0, 50.8, 7.8, 9.0, 1), (22.6, 50.2, 7.6, 8.6, 0)], [(10.0, 9.5, 3.4), (17.6, 8.0, 3.0)], 51.4)
        h = "cadera"
        e.cen(h, [0, 39.6, 30.5], [21, 19, 18], piel(0.45, grande, sem=140))
        e.cen(h, [0, 49.2, 30.5], [13.5, 3.2, 17], piel(0.42, grande, sem=141))
        for s in (-1, 1):
            e.cen(h, [s * 10.6, 47.4, 29.0], [9.4, 2.2, 14.6], placa(tono=0.40, quilla=True, sem=142 + s), [5, s * 5, s * 38])
            e.cen(h, [s * 13.2, 42.0, 30.4], [2.2, 7.8, 11.8], placa(plana=("east", "west"), tono=0.42, sem=144 + s), [0, s * 8, s * 12])
            e.curva(h, [s * 13.2, 46.2, 34.0], [(4.6, 2.3, 14, 34), (4.0, 1.4, 2, 20)], cuerno(sem=146 + s, oscuro=0.7), s=s)
        for k, z in enumerate((28.0, 33.4, 38.4)):
            e.cen(h, [0, 30.2 + 0.3 * k, z], [10 - 0.5 * k, 2.2, 6.6], panza(150 + k, 2, 1), [-7, 0, 0])
        self.lomo(h, [(30.4, 50.4, 7.6, 8.8, 0), (37.6, 49.8, 7.2, 8.4, 0)], [(25.6, 8.4, 3.0), (33.6, 7.6, 2.8)], 51.0)

    def lomo(self, h, placas, puas, y):
        """Placas del lomo a dos aguas y, en medio, la hilera de púas."""
        e = self.e
        for k, (z, yy, w, l, vivo) in enumerate(placas):
            for s in (-1, 1):
                e.cen(h, [s * w * 0.46, yy - w * 0.10, z], [w, 2.0, l], placa(tono=0.41, quilla=True, sem=int(z) + s, vivo=0.8 if vivo and s > 0 else 0), [8, s * 3, s * 21])
        for z, l, g in puas:
            e.curva(h, [0, y - 0.8, z], [(l * 0.36, g, 60, 0, g * 1.6), (l * 0.34, g * 0.72, 46, 0, g * 1.1), (l * 0.32, g * 0.44, 28, 0)], cuerno(sem=int(z) + 160, oscuro=0.75))

    # Los cristales por donde le duele: (hueso, de quién cuelga, dónde queda el centro). Guardian.java sabe dónde quedan en cada postura
    DEBILES = [("d0", "pecho", (0, 31.6, -28.5)), ("d1", "pecho", (9.5, 60, 1)), ("d2", "cadera", (-18.0, 44, 31)), ("d3", "cadera", (18.0, 44, 31)), ("d4", "brazo2_r", (-20.5, 13.5, -8.5)), ("d5", "brazo2_l", (20.5, 13.5, -8.5)),
               ("d6", "cola4", (0, 51, 79)), ("d7", "cabeza", (9.0, 47.4, -94))]

    def debiles(self):
        e = self.e
        for n, padre, c in self.DEBILES:
            e.bone(n, c, padre)
        vivo = lambda a, b: cristal(2, 1, 1.0, 0.34 + 0.30 * a, 0.62 + 0.38 * b)  # noqa: E731
        for s in (-1, 1):
            l = lado(s)
            # en la cadera y en el antebrazo: racimos que se abren hacia afuera
            for h, o, k in (("d2" if s < 0 else "d3", (12.6, 43.0, 31.0), 1.0), ("d4" if s < 0 else "d5", (17.4, 13.0, -8.4), 0.80)):
                for dy, dz, largo_, g, sube, abre in ((0, 0, 11.0, 4.6, 16, 84), (3.0, 2.6, 8.6, 3.6, 46, 58), (-2.8, 1.8, 7.8, 3.4, -28, 66), (1.8, -3.0, 7.8, 3.3, 26, 122), (-1.6, -2.4, 6.4, 2.9, -20, 128), (4.4, -0.6, 6.2, 2.6, 66, 96)):
                    e.curva(h, [s * o[0], o[1] + dy * k, o[2] + dz * k], [(largo_ * k * 0.62, g * k, sube, abre), (largo_ * k * 0.42, g * k * 0.60, sube, abre)], vivo, s=s, gira=45, mas=0.2)
        for dx, dz, largo_, g, at, la in ((0, 0, 12, 4.4, 24, 0), (2.4, -2.4, 9, 3.4, 10, 34), (-2.4, 1.6, 9.4, 3.4, 34, -32), (0.6, 4.2, 8.4, 3.0, 56, 8), (-1.4, -3.6, 6.6, 2.8, -12, -14)):
            self.punta("d6", dx, 45.5, 78 + dz, largo_, g, at, la, True)

    def punta(self, h, x, y, z, l, g, atras, lado_, vivo=False):
        """Un cristal grande: prisma girado que se afina en tres pasos."""
        e = self.e
        a = np.array([x, y - 1.5, z], float)
        r, b = math.radians(90 - atras), math.radians(lado_)
        d = np.array([math.sin(b) * math.sin(r), math.cos(b) * math.sin(r), math.cos(r)])
        for q, (t0, t1, w) in enumerate(((0, 0.60, 1.0), (0.56, 0.84, 0.70), (0.80, 1.0, 0.36))):
            e.tramo(h, a + d * l * t0, a + d * l * t1, g * w, g * w, cristal(2, 1, 1.0 if vivo else 0.7, (0.34 if vivo else 0.12) + 0.62 * t0 * (0.7 if vivo else 1), min(1.0, (0.40 if vivo else 0.16) + 0.80 * t1), sem=int(x * 7)), gira=45 if q != 1 else 22, mas=0)

    # ------------------------------------------------------------------------------------------ cola
    def cola(self):
        e, Y, z = self.e, 40.0, 37.0
        for i, a in enumerate([17.5, 15.4, 13.2, 11.2, 9.4, 7.8, 6.4, 5.2]):
            h = "cola%d" % (i + 1)
            e.cen(h, [0, Y, z + 5.6], [a * 0.80, a * 0.88, 14.8], piel(0.45, (3.6, 2.9, 4.4), sem=200))
            e.cen(h, [0, Y - a * 0.10, z + 5.6], [a * 0.92, a * 0.48, 13.8], piel(0.46, (3.6, 2.9, 4.4), sem=201))
            for s in (-1, 1):
                for k, zz in enumerate((2.6, 8.6)):
                    v = z + zz
                    e.cen(h, [s * a * 0.235, Y + a * 0.455, v], [a * 0.54, 1.7 if i < 5 else 1.3, 8.4], placa(tono=0.40, quilla=k == 0 and i < 6, sem=202 + i * 4 + k + s, vivo=0.7 if i == 1 and s < 0 else 0), [9, 0, s * 25])
                    if i < 7 and not (i == 3 and s < 0 and k == 1):
                        e.cen(h, [s * a * 0.475, Y + a * 0.10, v + 0.6], [1.5 if i < 5 else 1.1, a * 0.44, 7.8], placa(plana=("east", "west"), tono=0.44, sem=240 + i * 4 + k + s), [-5, s * 9, -s * 8])
                if i in (0, 2, 4, 6):
                    l = 1.0 - 0.07 * i
                    e.curva(h, [s * a * 0.50, Y + a * 0.02, z + 6], [(5.0 * l, 2.4 * l, 6, 50), (4.4 * l, 1.7 * l, 2, 34), (3.4 * l, 1.0 * l, -4, 18)], cuerno(sem=280 + i + s, oscuro=0.6), s=s)
            for k, zz in enumerate((1.6, 5.4, 9.2)):
                e.cen(h, [0, Y - a * 0.49 - 0.06 * k, z + zz], [a * 0.52, 1.5, 5.2], panza(300 + i * 3 + k, 2, 1), [-8, 0, 0])
            l, g = 7.6 - i * 0.58, 2.8 - i * 0.20
            e.curva(h, [0, Y + a * 0.48, z + 6.4], [(l * 0.42, g, 52, 0, g * 1.5), (l * 0.36, g * 0.7, 38, 0, g), (l * 0.30, g * 0.42, 22, 0)], cuerno(sem=320 + i, oscuro=0.8))
            z += 12
        # la punta: garfios de hueso alrededor de una hoja de cristal
        h = "hoja"
        e.tramo(h, [0, Y, z - 1], [0, Y, z + 7], 4.6, 4.6, piel(0.45, (2.4, 2, 3), sem=340))
        for k in range(8):
            e.caja(h, [-1.55, Y + 2.3, z + 0.6], [3.1, 1.3, 2.8], bronce(341, runas=False), [0, 0, k * 45], [0, Y, z])
        for s in (-1, 1):
            e.curva(h, [s * 1.8, Y, z + 3.6], [(6, 3.0, 0, 58), (6, 2.5, 0, 34), (6, 1.8, 0, 8), (5, 1.0, 0, -18)], cuerno(sem=342 + s, oscuro=0.5), s=s)
        e.curva(h, [0, Y + 1.6, z + 3.4], [(5.4, 2.8, 56, 0), (5.4, 2.1, 34, 0), (4.6, 1.2, 8, 0)], cuerno(sem=345, oscuro=0.5))
        e.curva(h, [0, Y - 1.6, z + 3.4], [(4.4, 2.4, -52, 0), (4.2, 1.7, -30, 0), (3.6, 0.9, -6, 0)], cuerno(sem=346, oscuro=0.5))
        for q, (t0, t1, w, a) in enumerate(((3, 12, 1.0, 1.0), (11.4, 18, 0.8, 0.74), (17.4, 23, 0.5, 0.42))):
            e.tramo(h, [0, Y, z + t0], [0, Y, z + t1], 2.4 * w, 7.0 * a, cristal(2, 1, 0.75, 0.15 + 0.22 * q, 0.42 + 0.26 * q), mas=0)
            e.tramo(h, [0, Y, z + t0], [0, Y, z + t1 - 1.5], 5.6 * a, 2.0 * w, cristal(2, 1, 0.75, 0.15 + 0.22 * q, 0.42 + 0.26 * q), mas=0)

    # ------------------------------------------------------------------------------------------ alas
    DEDOS = [(4, 72), (30, 69), (59, 61), (90, 57)]

    def ala(self, s):
        e, l = self.e, lado(s)
        Y, Z = 49.0, -9.0
        X0, X1, X2 = 10.0, 41.0, 82.0
        hum, ant, man = "ala_" + l, "ala2_" + l, "ala3_" + l
        cuero = piel(0.46, (3.6, 2.8, 3.4), sem=400)
        # brazo: músculo que se adelgaza hacia el codo
        for x0, x1, a, b, dy in ((5, 22, 10.0, 9.4, 0), (18, 33, 8.4, 8.0, 0.2), (30, 43, 7.2, 7.0, 0)):
            e.cen(hum, [s * (x0 + x1) / 2, Y + dy, Z], [x1 - x0, a, b], cuero, [0, 0, 0])
        e.cen(hum, [s * 20, Y - 1.4, Z + 3.2], [19, 5.4, 5.6], cuero, [12, 0, 0])
        for k, (x, w) in enumerate(((15.4, 9.6), (23.6, 8.8), (31.6, 8.0), (39.0, 7.4))):
            e.cen(hum, [s * x, Y + 0.50 * w + 0.3, Z - 0.4], [10.4, 1.7, w + 0.6], placa(0, s, "up", tono=0.41, quilla=True, sem=402 + k + s), [0, 0, -s * 7])
            e.cen(hum, [s * x, Y + 0.2, Z - 0.50 * w - 0.4], [10.0, w * 0.72, 1.6], placa(0, s, ("north", "south"), tono=0.43, sem=408 + k + s), [0, s * 7, 0])
        for k, (x0, x1, a) in enumerate(((39, 54, 6.6), (51, 68, 5.8), (65, 83.5, 5.0))):
            e.cen(ant, [s * (x0 + x1) / 2, Y, Z], [x1 - x0, a, a + 0.6], cuero)
        for k, (x, w) in enumerate(((47.0, 6.9), (55.4, 6.4), (63.6, 5.9), (71.6, 5.5), (79.0, 5.2))):
            if s > 0 and k == 2:
                continue
            e.cen(ant, [s * x, Y + 0.5 * w + 0.1, Z - 0.2], [10.0, 1.4, w + 0.4], placa(0, s, "up", tono=0.41, quilla=k % 2 == 0, sem=414 + k + s), [0, 0, -s * 6])
            e.cen(ant, [s * x, Y + 0.1, Z - 0.5 * w - 0.2], [9.6, w * 0.7, 1.3], placa(0, s, ("north", "south"), tono=0.43, sem=420 + k + s), [0, s * 6, 0])
        # codo y muñeca, con sus garfios hacia el frente
        e.cen(ant, [s * X1, Y + 0.4, Z - 0.4], [8.4, 8.8, 9.0], placa(tono=0.42, plana=("up", "north", "east", "west"), sem=430), [0, s * 45, 0])
        e.curva(ant, [s * X1, Y + 1.6, Z - 3.0], [(5.4, 3.2, 26, 180 - 16), (5.0, 2.3, 8, 180 - 28), (4.2, 1.3, -14, 180 - 42)], cuerno(sem=431 + s, oscuro=0.6), s=s)
        e.cen(man, [s * X2, Y + 0.1, Z], [6.6, 6.4, 6.6], placa(tono=0.44, plana=("up", "north", "east", "west"), sem=432), [0, s * 45, 0])
        for dx, k in ((-1.4, 1.0), (1.6, 0.72)):
            e.curva(man, [s * (X2 + dx), Y + 0.8, Z - 2.2], [(5.6 * k, 2.9 * k, 14, 180 - 10), (5.2 * k, 2.1 * k, -10, 180 - 24), (4.4 * k, 1.2 * k, -38, 180 - 34)], cuerno(sem=433 + s, oscuro=0.35), s=s)
        # los dedos: tres falanges, nudillos y una uña en la punta
        def dedo(h, x, a, largo_, g):
            r = math.radians(a)
            d = np.array([s * math.cos(r), 0, math.sin(r)])
            o = np.array([s * x, Y, Z])
            for k, (t0, t1, w) in enumerate(((0.02, 0.36, 1.0), (0.34, 0.68, 0.76), (0.66, 0.95, 0.52))):
                e.tramo(h, o + d * largo_ * t0, o + d * largo_ * t1, g * w, g * w * 0.92, cuerno("hueso", 0.10, 0.62, 0.15, 440 + k, 0.95)(t0 * 0.8, t1 * 0.8), mas=0)
                if k:
                    e.cen(h, o + d * largo_ * t0, [g * w * 1.34] * 3, placa(tono=0.46, plana=("up",), rayas=0), [0, 45 - a if s > 0 else a - 45, 0])
            e.tramo(h, o + d * largo_ * 0.93, o + d * (largo_ + 3.0), g * 0.42, g * 0.42, garra()(0.5, 1.0), 45, mas=0)

        dedo("dedo_" + l, X1, 90, 46.0, 3.0)
        for k, (a, r) in enumerate(self.DEDOS):
            dedo(man, X2, a, r, 3.4 - 0.22 * k)
        self.telas(s, X0, X1, X2, Y, Z)

    def telas(self, s, X0, X1, X2, Y, Z):
        """Las membranas. Cada una sabe hasta dónde llega entre hueso y hueso; encima se le abren rasgones y agujeros puestos a mano."""
        e, l = self.e, lado(s)
        L1, L2 = 46.0, 57.0

        def borde(x, a, b, la, lb, hondo):
            t = np.clip((x - a) / (b - a), 0, 1)
            return la + (lb - la) * t - hondo * np.sin(math.pi * t)

        # rasgones: (tela, punto de la orilla, hacia dónde entra, qué tan hondo, qué tan ancho); agujeros: (tela, x, z, radio, alargado)
        if s > 0:
            ras = [(1, 27, 40, -16, 20, 4.4), (2, 52, 47, 8, 24, 5.0), (2, 70, 48, -20, 13, 3.0), (3, 60, 24, 200, 26, 5.4), (3, 34, 48, 262, 22, 5.0), (3, 50, 38, 226, 12, 2.6), (3, 12, 52, 284, 12, 3.0)]
            hoy = [(1, 20, 17, 2.6, 1.5), (2, 63, 22, 3.4, 1.7), (2, 57, 14, 1.4, 1.0), (3, 30, 22, 3.0, 1.6), (3, 22, 34, 1.7, 1.2), (3, 44, 14, 2.0, 1.4)]
        else:
            ras = [(1, 31, 41, 12, 11, 2.8), (2, 60, 46, -12, 16, 3.6), (3, 62, 22, 204, 15, 3.4), (3, 28, 50, 268, 13, 3.0)]
            hoy = [(2, 70, 24, 2.0, 1.4), (3, 40, 24, 2.4, 1.5)]
        # los que le van abriendo en la pelea (el primer número: desde qué nivel)
        ras0, hoy0 = ras, hoy
        if s > 0:
            mas_r, mas_h = [(1, 2, 62, 50, -4, 18, 3.2), (2, 1, 18, 38, 14, 22, 4.4), (3, 2, 74, 50, 6, 34, 6.0), (3, 1, 34, 44, -8, 30, 5.0)], [(1, 1, 28, 12, 2.0, 1.3), (2, 2, 72, 16, 3.2, 1.3), (3, 2, 50, 26, 4.2, 1.2)]
        else:
            mas_r, mas_h = [(1, 3, 44, 42, 224, 16, 3.6), (2, 2, 50, 48, 10, 26, 4.6), (2, 1, 20, 38, -10, 18, 3.8), (3, 3, 16, 54, 280, 26, 4.8), (3, 2, 73, 50, -8, 24, 4.2)], [(1, 2, 58, 20, 2.4, 1.3), (2, 3, 28, 30, 3.0, 1.4), (3, 1, 26, 18, 3.6, 1.4), (3, 3, 48, 14, 2.4, 1.2)]

        def tela(cual, dentro, nace):
            def f(p):
                nv = self.e.nivel
                ras, hoy = ras0 + [r[1:] for r in mas_r if nv >= r[0]], hoy0 + [r[1:] for r in mas_h if nv >= r[0]]
                x, z = np.abs(p.x), p.z - Z
                d, fuera = dentro(x, z)                      # d: 1 junto al hueso .. 0 en la orilla
                X, W = (x - X2, z) if cual == 3 else (x, z)
                q = Pintura(p, "tela", 0.26 + 0.38 * suave(0.95, 0.12, d) - 0.10 * suave(0.12, 0.0, d))
                roto = np.full(x.shape, 9.0)
                for c, a, b, g, hondo, ancho in ras:
                    if c == cual:
                        r = math.radians(g)
                        ux, uz = (math.sin(r), -math.cos(r)) if cual != 3 else (math.cos(r), math.sin(r))
                        t = (X - a) * ux + (W - b) * uz
                        k = np.abs((X - a) * uz - (W - b) * ux) + (nube(p.x, 0, p.z, 2.0, cual + int(hondo)) - 0.5) * 2.2
                        roto = np.minimum(roto, np.where((t > -9) & (t < hondo), k - ancho * np.clip(1 - t / hondo, 0, 1.4), 9))
                for c, a, b, r0, k in hoy:
                    if c == cual:
                        roto = np.minimum(roto, np.hypot((X - a) / k, W - b) - r0 + (nube(p.x, 0, p.z, 1.6, int(a)) - 0.5) * 2.0)
                # venas: salen del hueso y se van partiendo
                v = self.venas(p, cual * 10 + s, nace(x, z))
                q.tono = np.where(v == 1, q.tono - 0.15, np.where(v == 2, q.tono + 0.09, q.tono))
                q.tono += (nube(p.x, 0, p.z, 7, 500 + cual) - 0.5) * 0.16
                # orilla cosida: filo claro, y quemado alrededor de lo roto
                o = np.where(fuera, 0, d)
                q.tono = np.where(o < 0.022, 0.86, q.tono)
                q.tono = np.where(roto < 0.55, 0.88, np.where(roto < 1.7, q.tono - 0.12, q.tono))
                hay, n = label(~(fuera | (roto < 0)))                    # sin pedacitos flotando
                tam = np.bincount(hay.ravel())
                q.hueco[:] = (hay == 0) | (tam[hay] < 200)
                q.brilla[:] = 0.10 + 0.24 * np.clip(q.tono - 0.35, 0, 1)
                q.liso[:] = 0.7
                if self.variante == "tormenta":
                    # por algunas venas corre la electricidad
                    viva = (v == 1) & (nube(p.x, 0, p.z, 9, 700 + cual) > 0.52)
                    q.pon(viva, "cristal", 0.55 + 0.35 * d, 0.85)
                elif self.variante == "brasa":
                    # la orilla quemada todavía arde
                    q.pon((o < 0.05) | (roto < 1.4), "cristal", 0.35 + 0.4 * nube(p.x, 0, p.z, 2.5, 710), 0.75)
                return q
            return f

        def d1(x, z):
            m = borde(x, X0 - 2, X1, 32, L1, 6)
            return 1 - z / m, (x < X0 - 2) | (x > X1 + 0.3) | (z < 0) | (z > m)

        def d2(x, z):
            m = borde(x, X1, X2, L1, L2, 8)
            return 1 - z / m, (x < X1 - 0.3) | (x > X2 + 0.3) | (z < 0) | (z > m)

        def d3(x, z):
            r, a = np.hypot(x - X2, z), np.degrees(np.arctan2(z, x - X2))
            m, D = np.zeros(x.shape), self.DEDOS
            for (a0, r0), (a1, r1) in zip(D, D[1:]):
                t = np.clip((a - a0) / (a1 - a0), 0, 1)
                m = np.where((a >= a0) & (a <= a1 + 0.6), r0 + (r1 - r0) * t - 14 * np.sin(math.pi * t) ** 0.8, m)
            return 1 - r / np.maximum(m, 0.1), (a < D[0][0]) | (a > 90.6) | (r > m)

        for n, x0, w, z1, cual, d in (("tela_", X0 - 2, X1 - X0 + 2.3, 47, 1, d1), ("tela2_", X1 - 0.3, X2 - X1 + 0.6, 58, 2, d2), ("tela3_", X2, 73, 63, 3, d3)):
            e.lamina(n + l, [x0 if s > 0 else -x0 - w, Y, Z], [w, 0, z1], tela(cual, d, lambda x, z: None), grosor=0.3)

    def venas(self, p, sem, _):
        """1 = vena, 2 = su orilla con luz. Se dibujan como raíces, desde el brazo hacia la orilla (o en abanico desde la muñeca)."""
        r = np.random.RandomState(abs(sem) * 7 + 3)
        a = np.zeros((p.nv, p.nu), np.uint8)
        filas = p.v                                     # v crece hacia atrás (+z)
        tercera = abs(sem) // 10 == 3 or p.nu > 140
        s = 1 if p.x.mean() > 0 else -1

        def rama(x, z, g, n, h):
            for _ in range(int(n)):
                i, j = int(x), int(z)
                if 0 <= i < p.nu and 0 <= j < p.nv:
                    a[j, i] = 1
                x += math.cos(g)
                z += math.sin(g)
                g += r.uniform(-0.13, 0.13)
                if h and r.rand() < 0.040:
                    rama(x, z, g + r.choice([-1, 1]) * r.uniform(0.35, 0.7), n * 0.5, h - 1)

        if tercera:
            for g in (0.10, 0.27, 0.42, 0.62, 0.80, 0.93, 1.14, 1.30, 1.47):
                rama(0 if s > 0 else p.nu - 1, 0, g if s > 0 else math.pi - g, 130, 2)
        else:
            for k in range(7):
                rama((k + 0.3 + 0.4 * r.rand()) * p.nu / 7, 0, math.pi / 2 + r.uniform(-0.2, 0.2), 110, 2)
        a = a[filas, p.u]
        b = np.zeros_like(a)
        b[:, 1:] |= a[:, :-1]
        return np.where(a, 1, np.where(b, 2, 0))

    def alas(self):
        for s in (-1, 1):
            self.ala(s)

    # ------------------------------------------------------------------------------------------ patas
    def patas(self):
        e = self.e
        gr = (3.8, 3.2, 4.4)
        for s in (-1, 1):
            l = lado(s)
            x = s * 14.5
            h = "brazo_" + l
            e.cen(h, [x, 34.5, -8.8], [10.4, 17, 13.0], piel(0.47, gr, sem=600), [4, 0, 0])
            e.cen(h, [x, 25.6, -8.4], [8.6, 14, 10.0], piel(0.48, gr, sem=601), [-4, 0, 0])
            e.cen(h, [x + s * 0.6, 32.0, -13.4], [7.0, 12, 5.0], piel(0.50, gr, sem=602), [-10, 0, 0])
            e.cen(h, [x + s * 5.2, 35.0, -8.8], [1.8, 11.0, 11.6], placa(1, -1, ("east", "west"), tono=0.42, quilla=True, sem=604 + s), [0, 0, -s * 9])
            e.cen(h, [x + s * 4.8, 27.0, -8.6], [1.7, 9.6, 9.6], placa(1, -1, ("east", "west"), tono=0.42, sem=606 + s), [0, 0, -s * 8])
            h = "brazo2_" + l
            e.cen(h, [x, 15.6, -7.8], [8.0, 12.4, 9.0], piel(0.48, gr, sem=610))
            e.cen(h, [x, 6.4, -8.0], [6.4, 13, 7.0], piel(0.48, gr, sem=611))
            for k, (y, z, w) in enumerate(((17.0, -12.7, 7.6), (11.0, -12.1, 7.0), (5.0, -11.8, 6.6))):
                e.cen(h, [x, y, z], [w, 7.6, 1.6], placa(1, -1, ("north", "south"), tono=0.43, quilla=True, sem=612 + k + s), [-8, 0, 0])
            for y, k in ((18.6, 1.0), (13.4, 0.74), (9.0, 0.55)):
                e.curva(h, [x, y, -4.0], [(5.6 * k, 2.9 * k, 26, s * 6), (5.0 * k, 2.0 * k, 38, s * 4), (4.0 * k, 1.1 * k, 54, 0)], cuerno(sem=616 + int(y), oscuro=0.6))
            self.zarpa("mano_" + l, x, 0.5, -8.0, s, (( -3.2, 15, 1.0), (0.0, 0, 1.12), (3.2, -15, 1.0)), 1.0)
            x = s * 11.5
            h = "pierna_" + l
            e.cen(h, [x, 34.5, 29.6], [12.8, 18, 18.5], piel(0.46, gr, sem=620), [-6, 0, 0])
            e.cen(h, [x, 25.6, 27.2], [10.8, 14.5, 14.0], piel(0.47, gr, sem=621), [4, 0, 0])
            e.cen(h, [x + s * 0.4, 31.0, 21.6], [8.8, 14, 6.0], piel(0.50, gr, sem=622), [-8, 0, 0])
            e.cen(h, [x + s * 6.4, 35.6, 29.0], [1.9, 13.0, 16.0], placa(1, -1, ("east", "west"), tono=0.42, quilla=True, sem=624 + s), [0, 0, -s * 8])
            e.cen(h, [x + s * 5.8, 26.4, 27.6], [1.8, 10.0, 12.6], placa(1, -1, ("east", "west"), tono=0.42, sem=626 + s), [0, 0, -s * 8])
            e.cen(h, [x, 22.2, 19.8], [8.6, 7.4, 2.4], placa(1, -1, ("north", "south"), tono=0.45, quilla=True, sem=628 + s), [-14, 0, 0])
            e.curva(h, [x, 24.0, 19.6], [(3.6, 2.4, 30, 180), (3.4, 1.4, 52, 180)], cuerno(sem=629, oscuro=0.6))
            h = "pierna2_" + l
            e.cen(h, [x, 15.4, 26.8], [8.8, 13.5, 10.0], piel(0.47, gr, sem=630))
            e.cen(h, [x, 8.6, 26.8], [7.0, 9.0, 7.6], piel(0.47, gr, sem=631))
            e.cen(h, [x, 14.4, 21.4], [7.2, 9.6, 1.7], placa(1, -1, ("north", "south"), tono=0.43, quilla=True, sem=632 + s), [-6, 0, 0])
            h = "tobillo_" + l
            e.cen(h, [x, 1.2, 27.0], [6.2, 14.6, 6.8], piel(0.48, gr, sem=640))
            for k, y in enumerate((4.4, -1.6)):
                e.cen(h, [x, y, 23.2 + 0.2 * k], [6.6, 7.6, 1.6], placa(1, -1, ("north", "south"), tono=0.43, quilla=True, sem=641 + k + s), [-8, 0, 0])
            e.curva(h, [x, 5.6, 30.0], [(5.0, 2.5, 30, 0), (4.4, 1.7, 44, 0), (3.4, 0.9, 60, 0)], cuerno(sem=644 + s, oscuro=0.6))
            if s < 0:
                # el grillete: la pata que nunca le soltaron, con la cadena rota
                for k in range(8):
                    for a, b, c in ((-1.4, 1.5, 4.4), (-2.3, 1.9, 1.2), (2.3, 1.9, 1.2)):
                        e.caja(h, [x - 2.05, -1.2 + a - (c / 2 if c > 2 else c / 2) + (1.4 if c > 2 else 0), 27.0 + 4.2], [4.1, c, b], bronce(650 + int(a), runas=False), [0, k * 45, 0], [x, 0, 27.0])
                self.eslabones(h, [x + 0.4, -2.0, 33.6], 2, 1.2, 2.0, 4.8)
            self.zarpa("pie_" + l, x, -5.0, 27.0, s, ((-3.5, 17, 1.0), (0.0, 0, 1.15), (3.5, -17, 1.0)), 1.12)

    def zarpa(self, h, x, y, z, s, dedos, k):
        """Mano o pie: empeine en cuña, dedos con nudillo levantado y garra curva. (x, y, z) es el tobillo; el piso queda en y - 4.6."""
        e = self.e
        gr = (2.8, 2.4, 3.2)
        e.cen(h, [x, y - 2.0, z - 1.0], [8.4 * k, 5.0, 9.4 * k], piel(0.48, gr, sem=660))
        e.cen(h, [x, y - 0.2, z - 2.4 * k], [7.4 * k, 3.6, 9.0 * k], piel(0.50, gr, sem=661), [14, 0, 0])
        e.cen(h, [x, y + 1.3, z - 3.4 * k], [6.6 * k, 1.5, 8.0 * k], placa(2, -1, "up", tono=0.44, quilla=True, sem=662 + s), [18, 0, 0])
        piso = y - 4.6
        for i, (dx, g, t) in enumerate(dedos):
            r = math.radians(g)
            d = np.array([-math.sin(r), 0, -math.cos(r)])
            a = np.array([x + dx * k, piso + 2.6, z - 4.6 * k])
            b = a + d * 4.6 * k * t + [0, 1.7, 0]                          # nudillo
            c = b + d * 4.4 * k * t + [0, -2.4, 0]
            e.tramo(h, a, b, 3.5 * k, 3.6, piel(0.50, gr, sem=664 + i), mas=1.0)
            e.tramo(h, b, c, 3.1 * k, 3.0, piel(0.50, gr, sem=667 + i), mas=1.0)
            e.cen(h, b + [0, 1.3, 0], [2.9 * k, 1.3, 4.4], placa(2, -1, "up", tono=0.48, rayas=0, sem=670 + i), [4, -g, 0])
            p0, p1, p2 = c + [0, 0.4, 0], c + d * 3.4 * t + [0, 0.3, 0], c + d * 6.4 * t + [0, -1.7, 0]
            e.tramo(h, p0, p1, 2.3 * k, 2.5, garra(i)(0.0, 0.5), mas=0.8)
            e.tramo(h, p1, p2, 1.5 * k, 1.6, garra(i)(0.5, 0.85), mas=0.5)
            e.tramo(h, p2 - d * 0.3, p2 + d * 1.8 + [0, -0.8, 0], 0.8 * k, 0.8, garra(i)(0.85, 1.0), mas=0)
        # el espolón de atrás
        e.tramo(h, [x, piso + 2.8, z + 2.6 * k], [x, piso + 2.0, z + 6.4 * k], 2.4 * k, 2.6, piel(0.50, gr, sem=674), mas=0.6)
        e.tramo(h, [x, piso + 2.0, z + 6.2 * k], [x, piso + 0.6, z + 9.6 * k], 1.4 * k, 1.5, garra(5)(0.2, 1.0), mas=0.2)


PARTES = ("cabeza", "cuello", "tronco", "debiles", "cola", "alas", "patas")


def hacer(sal, partes=PARTES, variante=None):
    d = Dragon(variante)
    d.esqueleto()
    for p in partes:
        getattr(d, p)()
    n = "dragon_end" + ("_" + variante if variante else "")
    r = d.e.build(os.path.join(sal, "geo" if not variante else "geo_igual", "dragon_end.geo.json"), os.path.join(sal, "textures", n + ".png"), os.path.join(sal, "textures", n + "_brillo.png"))
    import dragon_anim
    dragon_anim.guardar(os.path.join(sal, "animations", "dragon_end.animation.json"))
    return d, r


if __name__ == "__main__":
    sal = os.environ.get("SAL", "/tmp/dv2")
    if "variantes" in sys.argv:
        for v in VARIANTES:                                  # el modelo es el mismo: solo cambian las dos texturas
            print(v, hacer(sal, variante=v)[1])
    else:
        print(hacer(sal, sys.argv[1:] or PARTES)[1])
