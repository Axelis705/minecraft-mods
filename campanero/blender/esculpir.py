"""El Campanero, esculpido en Blender. Uso:
  python3 esculpir.py ver salida.png [giro] [altura] [zoom] [fase]   -> una foto rápida
  python3 esculpir.py hornear                                        -> texturas + malla para el juego + .blend
"""
import json
import math
import os
import sys

import bpy
import numpy as np
from shapely import affinity
from shapely.geometry import Point, Polygon, box
from shapely.ops import unary_union

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import relieves as R  # noqa: E402
import taller as T  # noqa: E402
from taller import Nodos, anillos, caja, gira, grietas, letra, pieza, placa, suave, superelipse, torno, tubo  # noqa: E402

TAU = math.tau
ROM = R.ROM


# ================================================================== materiales
def materiales():
    M = {}

    def metal(nom, osc, base, cla, pat, rug=0.34, dibujo=None, fuerza=0.9, dist=0.045, brilla=None, grano=9):
        N = Nodos(nom)
        v = N.ruido(grano, 5, 0.6)
        c = N.rampa(v, (0.25, osc), (0.52, base), (0.85, cla))
        nor = N.relieve(N.ruido(60, 3, 0.6), 0.10, 0.02)
        hue = N.hueco(0.22)
        if dibujo is not None:
            h = N.imagen(dibujo)
            nor = N.relieve(h, fuerza, dist, nor)
            c = N.mezcla(N.rampa(h, (0.15, (0, 0, 0)), (0.5, (70, 70, 70)), (0.85, (255, 255, 255))), N.mezcla(0.55, c, osc), N.mezcla(0.55, c, cla))
        c = N.mezcla(N.mat("MULTIPLY", N.orilla(0.025), 1.3, clamp=True), c, cla)
        # la pátina se junta en los huecos y escurre
        q = N.mat("ADD", N.ruido(5.5, 6, 0.68, 0.6), N.mat("MULTIPLY", N.mat("SUBTRACT", 1, hue), 0.42))
        pm = N.rampa(q, (1 - pat, (0, 0, 0)), (1 - pat + 0.09, (255, 255, 255)))
        c = N.mezcla(pm, c, N.rampa(N.ruido(24, 4), (0.3, (36, 74, 74)), (0.7, (104, 168, 148))))
        c = N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, hue), 0.85, clamp=True), c, tuple(int(x * .25) for x in osc))
        rr = N.mezcla(pm, (150, 150, 150), (235, 235, 235))
        m = N.fin(c, rug, 0.0, nor, brilla(N) if brilla else None)
        N.u(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.n("ShaderNodeSeparateColor").outputs[0]) if False else N.val(0.82), 1), N.p.inputs["Metallic"])
        return m
    bro, bro_o, bro_c = (150, 92, 42), (74, 40, 22), (238, 178, 96)
    oro, oro_o, oro_c = (206, 146, 48), (110, 62, 18), (255, 226, 140)
    M["bronce"] = metal("bronce", bro_o, bro, bro_c, 0.40)
    M["oro"] = metal("oro", oro_o, oro, oro_c, 0.20, 0.28)
    M["hierro"] = metal("hierro", (26, 26, 36), (62, 62, 78), (160, 160, 176), 0.16, 0.42)
    vol = R.arr(R.voluta(2048, 256, 8, 9), 1.2)
    M["bronce_g"] = metal("bronce_g", bro_o, bro, bro_c, 0.36, 0.34, vol, 0.9, 0.03)
    M["oro_g"] = metal("oro_g", oro_o, oro, oro_c, 0.18, 0.28, vol, 0.8, 0.025)

    def br_campana(N):
        m, c = grietas(N, 1.05, (0.030, 0.052, 0.082), 3.1)
        f = T.nodo_fase(N)
        # en la última fase el labio está al rojo vivo
        s = N.n("ShaderNodeSeparateXYZ")
        N.u(N.punto(), s.inputs[0])
        cal = N.mat("MULTIPLY", N.mat("GREATER_THAN", f, 2.5), N.mat("SUBTRACT", 1, N.mat("DIVIDE", N.mat("SUBTRACT", s.outputs[2], 51 / 16), 0.62), clamp=True))
        cal = N.mat("MULTIPLY", cal, N.mat("ADD", 0.35, N.ruido(6, 3)))
        return N.mezcla(1.0, c, N.rampa(cal, (0, (0, 0, 0)), (0.35, (110, 24, 4)), (0.75, (255, 120, 24)), (1, (255, 214, 120))), "ADD")
    M["campana"] = metal("campana", bro_o, (158, 100, 46), (250, 196, 112), 0.33, 0.30, R.campana(), 1.0, 0.085, br_campana, 6)

    # interior de la campana: hollín arriba y brasas
    N = Nodos("dentro")
    M["dentro"] = N.fin(N.rampa(N.ruido(8), (0.3, (26, 14, 10)), (0.7, (66, 36, 20))), 0.8, 0.2, None, (120, 52, 10))

    # telas
    def tela(nom, osc, base, cla, hilo=None, hilo_c=(226, 170, 70), esc=1.0, quema=True):
        N = Nodos(nom)
        v = N.ruido(5 * esc, 5, 0.62, 0.3)
        c = N.rampa(v, (0.25, osc), (0.55, base), (0.9, cla))
        # trama fina
        g = N.n("ShaderNodeTexWave", wave_type="BANDS", bands_direction="Z")
        g.inputs["Scale"].default_value = 26
        g.inputs["Distortion"].default_value = 1.2
        N.u(N.punto(), g.inputs["Vector"])
        nor = N.relieve(g.outputs[1], 0.18, 0.012, N.relieve(N.ruido(14, 5, 0.65), 0.35, 0.05))
        hue = N.hueco(0.4)
        rg = 0.82
        if hilo is not None:
            h = N.imagen(hilo)
            roto = N.mat("GREATER_THAN", N.ruido(11, 4, 0.7), 0.40)
            h = N.mat("MULTIPLY", h, roto)
            pun = N.n("ShaderNodeTexWave", wave_type="BANDS", bands_direction="DIAGONAL")
            pun.inputs["Scale"].default_value = 30
            N.u(N.punto(), pun.inputs["Vector"])
            c = N.mezcla(h, c, N.mezcla(pun.outputs[1], tuple(int(x * .62) for x in hilo_c), tuple(min(255, int(x * 1.18)) for x in hilo_c)))
            nor = N.relieve(h, 0.7, 0.03, nor)
        c = N.mezcla(N.mat("MULTIPLY", N.orilla(0.03), 0.5, clamp=True), c, cla)
        c = N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, hue), 0.9, clamp=True), c, tuple(int(x * .3) for x in osc))
        e = None
        if quema:                                                          # brasas que la van comiendo (fase 3)
            mk, cc = grietas(N, 2.3, (0.0, 0.0, 0.055), 7.7)
            e = N.mezcla(1.0, cc, (150, 120, 110), "MULTIPLY")
        N.p.inputs["Sheen Weight"].default_value = 0.25
        return N.fin(c, rg, 0.0, nor, e)
    ind = ((15, 15, 34), (34, 38, 78), (84, 96, 160))
    M["tela"] = tela("tela", *ind)
    orla = R.arr(R.orla(), 0.8)                                            # fila 0 abajo = borde de abajo... (v = 0 arriba en los faldones)
    M["tela_orla"] = tela("tela_orla", *ind, hilo=orla[::-1])
    M["tabardo"] = tela("tabardo", (22, 20, 46), (48, 48, 96), (100, 108, 176), hilo=R.arr(R.tabardo(), 0.7)[::-1])
    M["capa"] = tela("capa", (40, 8, 20), (104, 26, 44), (176, 64, 74), hilo=R.arr(R.capa(), 0.8)[::-1], hilo_c=(232, 176, 76))

    # madera vieja
    N = Nodos("madera")
    p = N.punto((1.2, 9, 9))
    v = N.ruido(2.2, 6, 0.65, 1.6, p)
    c = N.rampa(v, (0.28, (34, 20, 14)), (0.5, (92, 58, 36)), (0.75, (150, 104, 66)))
    c = N.mezcla(N.mat("MULTIPLY", N.orilla(0.04), 0.8, clamp=True), c, (186, 140, 96))
    c = N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.hueco(0.25)), 0.9, clamp=True), c, (14, 8, 6))
    M["madera"] = N.fin(c, 0.72, 0, N.relieve(v, 0.7, 0.04))
    N = Nodos("cuerda")
    g = N.n("ShaderNodeTexWave", wave_type="BANDS", bands_direction="DIAGONAL")
    g.inputs["Scale"].default_value = 7
    N.u(N.punto(), g.inputs["Vector"])
    M["cuerda"] = N.fin(N.rampa(g.outputs[1], (0.1, (58, 38, 24)), (0.8, (176, 138, 88))), 0.85, 0, N.relieve(g.outputs[1], 0.8, 0.03))

    # su piel: piedra que se agrieta
    N = Nodos("piedra")
    c = N.rampa(N.ruido(7, 7, 0.68), (0.28, (44, 42, 58)), (0.5, (98, 96, 114)), (0.78, (168, 166, 182)))
    c = N.mezcla(N.mat("MULTIPLY", N.orilla(0.03), 1.1, clamp=True), c, (206, 204, 214))
    mk, cc = grietas(N, 2.6, (0.030, 0.060, 0.10), 1.3)
    c = N.mezcla(mk, c, (20, 12, 10))
    c = N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.hueco(0.2)), 0.9, clamp=True), c, (16, 14, 24))
    M["piedra"] = N.fin(c, 0.75, 0, N.relieve(N.ruido(16, 6, 0.7), 0.6, 0.05), cc)

    # luz
    def luz(nom, a, e):
        N = Nodos(nom)
        v = N.ruido(7, 3)
        return N.fin(N.rampa(v, (0.3, a), (0.7, e)), 0.5, 0, None, N.rampa(v, (0.3, a), (0.6, e), (0.8, (255, 250, 226))))
    M["luz"] = luz("luz", (255, 150, 44), (255, 214, 120))
    M["filo"] = luz("filo", (255, 168, 60), (255, 236, 170))
    return M


# ================================================================== pesos
def cortes(*c):
    """Un hueso por tramo de altura: cortes(("chest"), (y, ancho), "torso", ...) de arriba hacia abajo, con transición suave."""
    hs, ys = c[0::2], c[1::2]

    def f(v):
        y = v[:, 1]
        w, queda = {}, np.ones(len(v))
        for h, (yc, an) in zip(hs[:-1], ys):
            k = suave(yc - an, yc + an, y)
            w[h] = w.get(h, 0) + queda * k
            queda = queda * (1 - k)
        w[hs[-1]] = w.get(hs[-1], 0) + queda
        return w
    return f


def dobleces(n, fuerza, sem=0, arriba=0.0):
    """Un pliegue de tela alrededor: devuelve el factor del radio para (ángulo, avance 0..1)."""
    r = np.random.default_rng(sem)
    fa, am = r.uniform(0, TAU, 4), r.uniform(.6, 1, 4)

    def f(a, t):
        x = n * a + fa[0] + 0.9 * np.sin(2 * a + fa[1]) + 0.5 * np.sin(3 * a + fa[2] + t * 2)
        q = np.abs(np.sin(x / 2)) ** 0.7 * 2 - 1
        return 1 + fuerza * (arriba + (1 - arriba) * t) * (q * am[0] + 0.35 * np.sin(2.7 * x + fa[3] + t * 3))
    return f


# ================================================================== el cuerpo
def cuerpo(M):
    n = 36
    a = np.arange(n) / n * TAU
    # ---- túnica
    per = [(56.6, 5.2, 4.8, .2), (55.2, 7.4, 6.0, .2), (53.4, 10.6, 7.2, .2), (50.5, 12.2, 8.0, 0), (47, 12.0, 8.2, -.2), (43.5, 10.8, 7.6, -.1), (40, 9.6, 6.8, 0), (37, 8.8, 6.2, 0),
           (34.5, 8.8, 6.2, 0), (32.5, 9.6, 6.8, 0), (30.5, 10.3, 7.4, 0), (28, 9.6, 7.0, 0)]
    d = dobleces(9, .05, 3)
    r = []
    for i, (y, rx, rz, cz) in enumerate(per):
        q = superelipse(rx, rz, n, 2.5, 0, cz, y)
        f = d(a, .4 + .6 * abs(i - 5) / 6)
        q[:, 0] *= f
        q[:, 2] *= f
        r.append(q)
    anillos("tunica", r, M["tela"], cortes("chest", (43, 2.6), "torso", (34, 2.2), "hips"), grupo="cuerpo")
    # cuello alto, abierto al frente, para que la campana salga de algo
    an = np.linspace(.62, TAU - .62, 30)
    r = []
    for y, rr, c in ((54, 7.6, 0), (56.5, 8.0, .6), (59, 9.2, 1.4), (61.6, 11.0, 2.4)):
        k = 1 + .05 * np.sin(an * 9)
        r.append(np.stack([np.sin(an) * rr * k, y + 1.2 * np.cos(an * 7) * (y > 60) - 2.6 * np.exp(-((an - .62) * 2) ** 2) - 2.6 * np.exp(-((an - TAU + .62) * 2) ** 2), -np.cos(an) * rr * .85 * k + c], -1))
    anillos("cuello", r, M["tela"], "chest", cerrado=False, doble=True)
    tubo("cuello_oro", r[-1], .55, M["oro"], "chest", 6)
    # costillar y peto: bandas que abrazan el pecho y un relojito con engranes
    for k, (y, rx, rz, h) in enumerate(((50.6, 12.5, 8.5, 1.5), (47.4, 12.4, 8.6, 1.3), (44.3, 11.3, 8.0, 1.2), (38.8, 9.6, 6.9, 1.1))):
        an = np.linspace(-1.35, 1.35, 20)
        hu = cortes("chest", (43, 2.6), "torso")
        arr = []
        for rr, yy in ((0, -h), (.55, -h * .8), (.55, h * .8), (0, h)):
            f = ((np.abs(np.sin(an)) ** 2.5 + np.abs(np.cos(an)) ** 2.5) ** (-1 / 2.5))
            arr.append(np.stack([np.sin(an) * (rx + rr) * f, np.full(20, y + yy) - 1.5 * np.cos(an) ** 2 * (k != 3), -np.cos(an) * (rz + rr) * f], -1))
        anillos(f"banda{k}", arr, M["bronce_g" if k < 3 else "oro_g"], hu, cerrado=False)
    torno("nucleo_aro", [(0, .2), (3.7, .2), (4.5, .9), (4.5, 1.6), (3.5, 2.0), (3.1, 1.0), (0, .8)], [0, 48, -8.0], M["oro"], "chest", 28, "z")
    _engrane("nucleo_eng", 2.9, 2.2, 12, .5, [0, 48, -9.35], M["bronce"], "nucleo", hoyos=0)
    torno("nucleo", [(0, 1.9), (.9, 1.7), (1.5, 1.0), (1.7, .3)], [0, 48, -9.1], M["luz"], "nucleo", 14, "z")
    # ---- cinturón con llaves
    r = [superelipse(rx, rx * .715, n, 2.5, 0, 0, y) for y, rx in ((29.6, 10.5), (29.9, 11.2), (32.3, 11.0), (32.6, 10.2))]
    anillos("cinto", r, M["oro_g"], "hips")
    torno("hebilla", [(0, 3.4), (1.5, 3.4), (1.9, 2.8), (3.0, 2.8), (3.8, 2.0), (4.0, .6), (0, .6)], [0, 31.2, -7.4], M["oro"], "hips", 20, "z")
    torno("hebilla2", [(0, 4.1), (.7, 3.9), (1.3, 3.3)], [0, 31.2, -7.4], M["luz"], "hips", 12, "z")
    for s, x in ((1, 6.2), (-1, -5.2)):
        for k in range(3):
            _eslabon(f"llavero{s}{k}", [x, 28.9 - k * 1.5, -7.9], k % 2, .85, M["hierro"], "falda_f")
        _llave(f"llave{s}", [x, 24.6, -8.2], M["oro"] if s > 0 else M["hierro"], "falda_f", 1.0 if s > 0 else .8)
    # ---- faldón: una sola tela con pliegues, abierta al frente (se le ven las piernas) y el paño bordado encima
    m, ab = 60, .50
    an = np.linspace(ab, TAU - ab, m)
    dd = dobleces(13, .085, 8)
    rn = np.random.default_rng(4)
    corte = np.interp(np.arange(m), np.arange(0, m, 2), rn.uniform(-1, 1, (m + 1) // 2)) * 1.1 + 1.2 * np.sin(an * 3.1)
    r = []
    for t in np.linspace(0, 1, 9):
        y = 31.4 - 27.6 * t + (corte * t ** 5 if t > .5 else 0)
        rx, rz = 10.3 + 5.4 * t ** 1.15, 7.3 + 6.2 * t ** 1.1
        f = dd(an, .15 + .85 * t)
        p = superelipse(1, 1, m, 2.3)
        s, c = np.sin(an), -np.cos(an)
        q = (np.abs(s) ** 2.3 + np.abs(c) ** 2.3) ** (-1 / 2.3)
        r.append(np.stack([s * q * rx * f, np.broadcast_to(y, (m,)), c * q * rz * f], -1))

    def falda(v):
        ang = np.arctan2(v[:, 0] / 1.3, -v[:, 2])
        t = suave(24, 15, v[:, 1])
        ar = suave(31.2, 27.5, v[:, 1])
        w = {}
        pes = {k: np.maximum(0, np.cos(ang - c)) ** 2 for k, c in (("f", 0), ("r", -math.pi / 2), ("b", math.pi), ("l", math.pi / 2))}
        su = sum(pes.values())
        for k, q in pes.items():
            q = q / su * ar
            w[f"falda_{k}"] = q * (1 - t)
            w[f"falda_{k}_low"] = q * t
        w["hips"] = 1 - ar
        return w
    anillos("faldon", r[::-1], M["tela_orla"], falda, cerrado=False, doble=True)
    x = np.linspace(-1, 1, 9)
    r = []
    for t in np.linspace(0, 1, 9):
        an_ = 5.6 + 1.1 * t
        pico = (1 - np.abs(x)) * 3.6 * t ** 4
        r.append(np.stack([x * an_, 30.6 - 24.0 * t - pico, -7.9 - 1.9 * t + .55 * np.cos(x * 7 + t * 2) * t + .9 * x ** 2], -1))
    anillos("pano", r, M["tabardo"], lambda v: {"hips": 1 - suave(31, 27.5, v[:, 1]), "falda_f": suave(31, 27.5, v[:, 1]) * (1 - suave(24, 15, v[:, 1])), "falda_f_low": suave(24, 15, v[:, 1])},
            cerrado=False, doble=True, afuera=(0, 0, -1))
    for k in range(3):
        torno(f"borla{k}", [(0, 1.1), (.45, .9), (.55, .3), (.95, -.6), (1.15, -1.5), (0, -1.4)], [(k - 1) * 4.9, 6.2 - (3.4 if k == 1 else .3), -9.7], M["oro"], "falda_f_low", 10)
    # ---- piernas
    for l, s in (("r", -1), ("l", 1)):
        x = 6.2 * s
        r = [superelipse(rx, rz, 18, 2.2, x, cz, y) for y, rx, rz, cz in ((31, 4.0, 4.4, 0), (27, 4.3, 4.6, 0), (21, 4.0, 4.3, -.1), (17, 3.5, 3.8, -.2), (15, 3.4, 3.7, -.3), (12, 3.2, 3.5, 0), (7, 2.9, 3.1, .1), (3, 2.8, 3.0, .1))]
        anillos(f"pierna_{l}", r, M["tela"], cortes(f"leg_{l}", (15, 2.0), f"leg_{l}_low"), grupo="piernas")
        r = []
        for y, g in ((13.6, .3), (13.0, 1.0), (9, 1.15), (5, .9), (3.2, 1.3), (2.6, .5)):                # greba
            an = np.linspace(-1.9, 1.9, 15)
            rr = 3.0 + g
            r.append(np.stack([x + np.sin(an) * rr, np.full(15, y) + 1.5 * np.cos(an) * (y > 12), -np.cos(an) * (rr + .4) + .1 - .5 * np.exp(-(an * 3) ** 2)], -1))
        anillos(f"greba_{l}", r[::-1], M["bronce_g"], f"leg_{l}_low", cerrado=False, doble=True, grupo="piernas")
        torno(f"rodilla_{l}", [(0, 2.4), (1.4, 2.1), (2.4, 1.2), (3.1, .1), (3.3, -.6)], [x, 15.2, -3.5], M["oro"], lambda v, l=l: {f"leg_{l}": np.full(len(v), .5), f"leg_{l}_low": np.full(len(v), .5)}, 16, "z", grupo="piernas")
        torno(f"rodilla2_{l}", [(0, 4.0), (.5, 2.6), (1.0, 2.0)], [x, 15.2, -3.5], M["bronce"], lambda v, l=l: {f"leg_{l}": np.full(len(v), .5), f"leg_{l}_low": np.full(len(v), .5)}, 8, "z", grupo="piernas")
        # escarpe: cuatro láminas y la punta
        for k in range(5):
            z0 = 2.6 - k * 2.7
            an = np.linspace(0, math.pi, 11)
            rr, hh = 3.9 - .18 * k ** 1.5, 4.3 - .78 * k
            arr = [np.stack([x + np.cos(an) * (rr - q), np.sin(an) ** .8 * (hh - q), np.full(11, z)], -1) for z, q in ((z0 + 1.6, .5), (z0 + .9, 0), (z0 - 2.1, .1), (z0 - 2.5, .7))]
            anillos(f"escarpe_{l}{k}", arr, M["bronce" if k % 2 else "oro"], f"foot_{l}", cerrado=False, doble=True, grupo="piernas")
        torno(f"puntera_{l}", [(0, -4.6), (.7, -3.6), (1.7, -1.6), (2.2, 0), (2.0, .8)], [x, 1.5, -9.6], M["oro"], f"foot_{l}", 12, "z", grupo="piernas")
        caja(f"suela_{l}", [x - 3.7, 0, -10], [7.4, .8, 14.5], M["hierro"], f"foot_{l}", .3, grupo="piernas")


def _eslabon(nom, c, girado, r, mat, peso, grupo="cuerpo", largo=1.35, g=.28):
    a = np.linspace(0, TAU, 9)[:-1]
    p = np.zeros((8, 3))
    p[:, 1] = np.cos(a) * r * largo
    p[:, 2 if girado else 0] = np.sin(a) * r * .8
    return tubo(nom, p + np.asarray(c, float), g, mat, peso, 4, cerrado=True, grupo=grupo)


def _llave(nom, c, mat, peso, e=1.0):
    o = Point(0, 0).buffer(1.5, 5).difference(Point(0, 0).buffer(.75, 4))
    f = unary_union([o, affinity.translate(o, .0, .0), box(-.32, -6.6, .32, -1.2), box(0, -6.4, 1.7, -5.7), box(0, -5.2, 1.3, -4.6), box(1.2, -6.4, 1.7, -4.9)])
    f = affinity.scale(f, e, e, origin=(0, 0))
    placa(nom, f, .6, mat, peso, lambda u, v, w: np.stack([c[0] + u, c[1] + v, c[2] - w], -1), .12)


def _engrane(nom, R0, r0, n, grueso, c, mat, peso, hoyos=5, eje="z", grupo="cuerpo", bisel=0):
    p = []
    for k in range(n):
        for q, rr in ((-.30, r0), (-.17, R0), (.17, R0), (.30, r0)):
            a = (k + q) / n * TAU
            p.append((math.sin(a) * rr, math.cos(a) * rr))
    g = Polygon(p).difference(Point(0, 0).buffer(r0 * .2, 2))
    for k in range(hoyos):
        a = k / hoyos * TAU
        g = g.difference(Point(math.sin(a) * r0 * .56, math.cos(a) * r0 * .56).buffer(r0 * .24, 2))
    pl = {"z": lambda u, v, w: np.stack([c[0] + u, c[1] + v, c[2] - w], -1), "x": lambda u, v, w: np.stack([c[0] + w, c[1] + v, c[2] + u], -1),
          "y": lambda u, v, w: np.stack([c[0] + u, c[1] + w, c[2] - v], -1)}[eje]
    return placa(nom, g, grueso, mat, peso, pl, bisel, grupo=grupo)


# ================================================================== brazos
def brazos(M):
    for l, s in (("r", -1), ("l", 1)):
        x = 15.5 * s
        g = f"brazo_{l}"
        a = np.arange(26) / 26 * TAU
        d = dobleces(7, .07, 20 + s)
        r = []
        for y, rr in ((54.5, 2.6), (53.2, 4.4), (50, 5.0), (46, 4.7), (42, 4.3), (39, 4.1), (36.5, 4.2), (34.5, 4.6), (33, 4.9)):
            f = d(a, .3 + .7 * abs(50 - y) / 17)
            r.append(np.stack([x + np.sin(a) * rr * f, np.full(26, y), -np.cos(a) * rr * f], -1))
        anillos(f"manga_alta_{l}", r, M["tela"], cortes(f"arm_{l}", (37.5, 2.6), f"arm_{l}_low"), grupo=g)
        # manga ancha que cuelga del codo hacia atrás
        an = np.linspace(.9, TAU - .9, 22)
        r = []
        for t in np.linspace(0, 1, 6):
            y = 35.5 - 13.5 * t - (np.sin(an * 5 + s) * .8 + (1 - np.cos(an)) * 2.4) * t ** 2
            rr = 4.6 + 2.2 * t
            f = 1 + .05 * np.sin(an * 9 + t * 2) * (.4 + t)
            r.append(np.stack([x + np.sin(an) * rr * f, np.broadcast_to(y, (22,)), -np.cos(an) * rr * f + 2.2 * t * (1 - np.cos(an)) * .5], -1))
        anillos(f"manga_{l}", r[::-1], M["tela_orla"], lambda v, l=l: {f"arm_{l}_low": 1 - suave(35, 27, v[:, 1]), f"manga_{l}": suave(35, 27, v[:, 1])}, cerrado=False, doble=True, grupo=g)
        # antebrazo de piedra
        r = [superelipse(rx, rz, 16, 2.4, x, 0, y) for y, rx, rz in ((36, 2.9, 3.0), (31, 3.2, 3.3), (27, 2.9, 3.0), (24, 2.5, 2.6), (22.6, 2.6, 2.4))]
        anillos(f"antebrazo_{l}", r, M["piedra"], f"arm_{l}_low", grupo=g)
        # guantelete acampanado
        an = np.linspace(-2.5, 2.5, 20)
        r = []
        for y, rr in ((24.6, 3.0), (25.0, 3.9), (27, 3.9), (30, 4.3), (33.4, 5.3), (34.0, 5.5), (34.0, 4.9)):
            pico = np.exp(-(an * 1.6) ** 2) * 2.6 * (y > 33)
            r.append(np.stack([x + np.sin(an) * rr, y + pico, -np.cos(an) * rr], -1))
        anillos(f"guantelete_{l}", r, M["bronce_g"], f"arm_{l}_low", cerrado=False, doble=True, grupo=g)
        for y, rr in ((25.3, 4.0), (33.2, 5.25)):
            q = np.stack([x + np.sin(an) * rr, y + np.exp(-(an * 1.6) ** 2) * 2.4 * (y > 33), -np.cos(an) * rr], -1)
            tubo(f"aro_{l}{y}", q, .5, M["oro"], f"arm_{l}_low", 6, grupo=g)
        torno(f"gema_{l}", [(0, 1.3), (.8, 1.0), (1.3, .3), (1.5, -.3)], [x, 30.4, -4.3], M["luz"], f"arm_{l}_low", 10, "z", grupo=g)
        # mano: palma, cuatro dedos con nudillos y pulgar (la derecha cerrada sobre la manecilla)
        r = [superelipse(rx, rz, 14, 3, x, cz, y) for y, rx, rz, cz in ((23.4, 2.4, 2.2, 0), (21.8, 3.0, 2.3, -.1), (19.6, 3.3, 2.2, -.3), (18.4, 3.0, 1.9, -.5))]
        anillos(f"palma_{l}", r, M["piedra"], f"hand_{l}", tapa1=True, grupo=g)
        anillos(f"dorso_{l}", [superelipse(rx, rz, 14, 3, x, cz, y)[[11, 12, 13, 0, 1, 2, 3]] * 1 for y, rx, rz, cz in ((23.8, 2.8, 2.7, -.2), (21.5, 3.3, 2.9, -.3), (19.4, 3.5, 2.8, -.5))], M["bronce"], f"hand_{l}", cerrado=False, doble=True, grupo=g)
        for k in range(4):
            fx = x + (-2.5 + 1.66 * k)
            la = (1.0, 1.15, 1.1, .9)[k if s > 0 else 3 - k]
            if s < 0:                                                      # agarrando: rodea el mango (eje z) ... los dedos van de atrás hacia adelante por debajo
                p = [[fx, 19.2, -1.9], [fx, 17.6, -3.2], [fx, 15.6, -3.0], [fx, 14.7, -1.4], [fx, 15.0, .2]]
                p = [[x - 2.9 - .2, 19.3 - 0, -2.6 + 1.5 * k], [x - 3.3, 17.6, -2.8 + 1.5 * k], [x - 2.4, 15.5, -2.9 + 1.5 * k], [x - .6, 14.6, -2.9 + 1.5 * k], [x + 1.2, 15.1, -2.8 + 1.5 * k]]
                h = f"hand_{l}"
            else:
                p = [[fx, 18.9, -.9], [fx * 1 + .1 * (k - 1.5), 16.9, -1.9 * la], [fx + .18 * (k - 1.5), 14.6 - .4 * la, -2.4 * la], [fx + .2 * (k - 1.5), 12.6 - 1.2 * la, -1.7 * la], [fx + .2 * (k - 1.5), 11.2 - 1.5 * la, -.5]]
                h = f"dedos_{l}"
            tubo(f"dedo_{l}{k}", p, [.95, 1.08, .92, .86, .42], M["piedra"], h, 7, grupo=g)
        if s < 0:
            tubo(f"pulgar_{l}", [[x + 2.6, 20.2, -1.5], [x + 3.3, 18.2, -2.4], [x + 2.4, 16.4, -2.8], [x + .8, 15.9, -3.0]], [1.1, 1.15, .95, .5], M["piedra"], f"hand_{l}", 7, grupo=g)
        else:
            tubo(f"pulgar_{l}", [[x - 2.6, 20.6, -1.2], [x - 4.0, 18.9, -2.6], [x - 4.4, 17.0, -3.4], [x - 3.9, 15.4, -3.6]], [1.1, 1.1, .95, .4], M["piedra"], f"hand_{l}", 7, grupo=g)
        # ---- hombrera: un campanario en miniatura (tres tejados con aleros levantados, ventanas y aguja)
        gh = f"hombro_{l}"
        cx = 16.0 * s
        for k, (y, w, dd, h) in enumerate(((52.0, 8.6, 9.6, 3.4), (54.7, 6.7, 7.6, 3.2), (57.2, 4.7, 5.5, 3.4))):
            rr = []
            for t, hh in ((1.0, 0), (1.06, .55), (.90, 1.15), (.74, h)):
                q = superelipse(w * t, dd * t, 24, 5, cx, 0, y + hh)
                esq = np.abs(np.sin(2 * np.arange(24) / 24 * TAU)) ** 3
                q[:, 1] += esq * (1.5 if t >= 1 else .3) * (1 - .15 * k)     # las esquinas del alero suben
                rr.append(q)
            anillos(f"tejado_{l}{k}", [gira(q, "z", -11 * s, [9 * s, 53, 0]) for q in rr], M["bronce" if k % 2 == 0 else "bronce_g"], f"shoulder_{l}", tapa1=True, grupo=gh)
            bo = gira(rr[1], "z", -11 * s, [9 * s, 53, 0])
            tubo(f"alero_{l}{k}", bo, .42, M["oro"], f"shoulder_{l}", 5, cerrado=True, grupo=gh)
        ag = [(1.9, 0), (2.1, .7), (1.3, 1.3), (1.5, 2.2), (.8, 3.0), (.55, 5.5), (.9, 6.0), (.9, 6.6), (.3, 7.1), (.12, 10.0), (0, 10.2)]
        o = torno(f"aguja_{l}", ag, [cx, 60.3, 0], M["oro"], f"shoulder_{l}", 10, grupo=gh, girar=("z", -11 * s, [9 * s, 53, 0]))
        for k in range(4):                                                 # agujitas en las esquinas
            q = [cx + 6.9 * (1 if k & 1 else -1), 54.6, 7.6 * (1 if k & 2 else -1)]
            torno(f"agujita_{l}{k}", [(.75, 0), (.55, .8), (.8, 1.2), (.3, 1.7), (0, 4.2)], q, M["oro"], f"shoulder_{l}", 7, grupo=gh, girar=("z", -11 * s, [9 * s, 53, 0]))


# ================================================================== yugo y campana
def arriba(M):
    for s in (-1, 1):
        # los postes salen de la espalda y se curvan al frente como cuernos de buey
        p = [[6.4 * s, 50, 5.5], [7.2 * s, 56, 6.2], [7.9 * s, 62, 5.0], [8.0 * s, 67, 1.5], [7.6 * s, 70.3, -4], [7.0 * s, 71.8, -9.5], [6.6 * s, 72.3, -13.4]]
        t = np.linspace(0, 1, 15)
        q = np.stack([np.interp(t, np.linspace(0, 1, 7), [w[i] for w in p]) for i in range(3)], -1)
        q = (np.pad(q, ((1, 1), (0, 0)), "edge")[:-2] + 2 * q + np.pad(q, ((1, 1), (0, 0)), "edge")[2:]) / 4
        sq = [(math.copysign(abs(math.cos(a)) ** .5, math.cos(a)), math.copysign(abs(math.sin(a)) ** .5, math.sin(a))) for a in np.arange(8) / 8 * TAU + TAU / 16]
        tubo(f"poste{s}", q, np.linspace(1.9, 1.55, 15), M["madera"], "yugo", 8, perfil=sq, grupo="yugo")
        for i in (3, 6, 10):
            tubo(f"cincho{s}{i}", [q[i] - (q[i + 1] - q[i]) * .35, q[i] + (q[i + 1] - q[i]) * .35], 2.15, M["hierro"], "yugo", 8, perfil=sq, grupo="yugo")
    # la viga: arqueada, tallada en las puntas
    x = np.linspace(-19, 19, 21)
    y = 72.6 + 2.6 * np.cos(x / 19 * math.pi / 2) ** 1.5 + 1.9 * (np.abs(x) / 19) ** 6
    z = -13 - .8 * (np.abs(x) / 19) ** 2
    tubo("viga", np.stack([x, y, z], -1), 1.9 + .55 * np.cos(x / 19 * math.pi / 2), M["madera"], "yugo", 8, perfil=sq, grupo="yugo")
    for s in (-1, 1):
        k = 19 * s
        torno(f"remate{s}", [(0, 2.6), (1.0, 2.2), (1.5, 1.2), (1.3, .3), (2.5, 0), (2.5, -1.6), (2.0, -2)], [0, 0, 0], M["oro"], "yugo", 12, "x", grupo="yugo")
        o = T.PARTES[-1]
        for v in o.data.vertices:
            v.co = ((v.co[0] * s) + k / 16, v.co[1] - 13.8 / 16, v.co[2] + 74.3 / 16)
        if s < 0:
            o.data.flip_normals()
        for xx in (5.2, 12.5):
            j = int(np.argmin(abs(x - xx * s)))
            tubo(f"cincho_v{s}{xx}", [[x[j] - .9, y[j], z[j]], [x[j] + .9, y[j], z[j]]], 2.75 if xx < 9 else 2.45, M["hierro"], "yugo", 8, perfil=sq, grupo="yugo")
        # cuerda enrollada
        t = np.linspace(0, 1, 52)
        for g in range(4):
            xx = (7.6 + g * .95) * s
            yy = np.interp(xx, x, y)
            an = np.arange(9) / 9 * TAU
            tubo(f"cuerda{s}{g}", np.stack([np.full(9, xx) + .25 * np.sin(an), yy + np.cos(an) * 2.5, -13.2 + np.sin(an) * 2.5], -1), .55, M["cuerda"], "yugo", 4, cerrado=True, grupo="yugo")
        ce = np.stack([(7.4 + 3.2 * t) * s, np.interp((7.4 + 3.2 * t) * s, x, y) + np.cos(t * TAU * 5) * 2.45, -13.2 + np.sin(t * TAU * 5) * 2.45], -1)
        l = "l" if s > 0 else "r"
        for q in range(6):
            _eslabon(f"cadena_{l}{q}", [14.4 * s, 69.3 - q * 1.75, -13], q % 2, 1.0, M["hierro"], f"cadena_{l}", "yugo")
        campana_(f"campanita_{l}", [14.4 * s, 52.6, -13], .235, M["oro"], M["dentro"], f"cadena_{l}", 14, "yugo", 9)
        torno(f"bad_{l}", [(0, 1.3), (.7, .7), (.6, 0), (0, -.4)], [14.4 * s, 52.2, -13], M["luz"], f"cadena_{l}", 8, grupo="yugo")
    # ---- LA campana
    campana_("campana", [0, 51, -13], 1.0, M["campana"], M["dentro"], "campana", 40, "campana", 18)
    for k in range(6):                                                     # las asas de arriba
        a = k / 6 * TAU
        p = [[math.sin(a) * rr, yy, -13 - math.cos(a) * rr] for rr, yy in ((3.2, 69.6), (3.9, 71.0), (3.3, 72.6), (1.6, 73.2), (.4, 73.2))]
        tubo(f"asa{k}", p, [.75, .8, .8, .75, .7], M["campana" if False else "bronce"], "campana", 6, grupo="campana")
    torno("asa_c", [(1.3, 69), (1.2, 74.6), (1.9, 75), (0, 75.4)], [0, 0, -13], M["bronce"], "campana", 10, grupo="campana")
    torno("badajo", [(0, 64), (.55, 63.6), (.5, 53), (1.1, 51.5), (2.3, 49.2), (2.6, 47.6), (2.0, 46.2), (1.0, 45.5), (.9, 44.3), (0, 43.9)], [0, 0, -13], M["hierro"], "badajo", 14, grupo="badajo")
    torno("badajo_aro", [(2.3, 47), (2.85, 47.3), (2.85, 48.3), (2.3, 48.6)], [0, 0, -13], M["oro"], "badajo", 14, grupo="badajo")
    torno("luz", [(0, 56.5), (3.2, 55.6), (5.2, 53.6), (5.9, 51.6), (0, 51.2)], [0, 0, -13], M["luz"], "luz", 18, grupo="luz")


PERFIL = [(0, 19.4), (2.6, 19.3), (4.6, 18.7), (5.7, 17.4), (6.05, 15.5), (6.2, 12), (6.55, 8.6), (7.3, 5.2), (8.5, 2.6), (9.6, .9), (10.0, .1), (9.7, -.35), (9.0, -.3)]


def _remuestra(p, n):
    p = np.asarray(p, float)
    s = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(p, axis=0), axis=1))])
    t = np.linspace(0, s[-1], n)
    return np.stack([np.interp(t, s, p[:, 0]), np.interp(t, s, p[:, 1])], -1)


def campana_(nom, c, e, mat, dentro, peso, n, grupo, aros=22):
    p = _remuestra(PERFIL, aros) * e
    torno(nom, p[::-1], c, mat, peso, n, grupo=grupo)
    q = _remuestra([(9.0, -.3), (8.3, 1.2), (7.0, 3.6), (6.0, 6.5), (5.5, 11), (5.2, 15), (4, 17.4), (0, 18.2)], 9) * e
    o = torno(nom + "_dentro", q, c, dentro, peso, max(10, n // 2), grupo=grupo, doble=True)
    o.data.flip_normals()
    return o


# ================================================================== el reloj de su espalda
def reloj(M):
    c = np.array([0, 55, 13.0])
    R0 = 26.0
    hueco = (math.radians(58), math.radians(86))                            # el pedazo que le falta

    def arco(nom, r, ancho, grueso, mat, a0, a1, n, z=0, dz=0, lado4=False):
        a = np.linspace(a0, a1, n)
        pf = [(ancho / 2, -grueso / 2), (ancho / 2, grueso * .15), (ancho * .28, grueso / 2), (-ancho * .28, grueso / 2), (-ancho / 2, grueso * .15), (-ancho / 2, -grueso / 2)]
        if lado4:
            pf = [(ancho / 2, 0), (0, grueso / 2), (-ancho / 2, 0), (0, -grueso / 2)]
        rr = []
        for q in a:
            rr.append([[math.sin(q) * (r + u), math.cos(q) * (r + u), -w + z] for u, w in pf])
        rr = np.array(rr) + c + np.array([0, 0, dz])
        return anillos(nom, rr, mat, "halo", tapa0=a1 - a0 < TAU - .01, tapa1=a1 - a0 < TAU - .01, grupo="halo")
    arco("aro1", R0, 3.4, 2.0, M["bronce_g"], hueco[1], TAU + hueco[0], 50)
    arco("aro1b", R0 + 2.0, .9, 2.5, M["oro"], hueco[1] + .01, TAU + hueco[0] - .02, 50, lado4=True)
    arco("aro1c", R0 - 2.0, .8, 2.4, M["oro"], hueco[1] - .02, TAU + hueco[0] + .03, 50, lado4=True)
    arco("aro2", 15.3, 1.5, 1.4, M["bronce"], 0, TAU, 37)
    arco("aro2b", 14.1, .55, 1.7, M["oro"], 0, TAU, 37, lado4=True)
    for k, (a, rr, g) in enumerate(((66, 27.6, 9), (74, 29.2, -14), (81, 28.4, 22))):          # cascotes que flotan en el hueco
        pz = placa(f"cascote{k}", Polygon([(-1.7, -1.5), (1.1, -1.9), (1.9, .6), (.3, 1.9), (-1.5, 1.2)]), 1.8, M["bronce"], "halo", lambda u, v, w, a=a, rr=rr: np.stack([math.sin(math.radians(a)) * rr + u, 55 + math.cos(math.radians(a)) * rr + v, 13 - w], -1), .3, grupo="halo", girar=("z", g, [math.sin(math.radians(a)) * rr, 55 + math.cos(math.radians(a)) * rr, 13]))
    # rayos de sol en la orilla de afuera
    for k in range(24):
        a = k * 15
        if 55 < a < 90:
            continue
        L = 4.6 if k % 2 == 0 else 2.6
        w = .95 if k % 2 == 0 else .7
        placa(f"rayo{k}", Polygon([(-w, 0), (w, 0), (w * .35, L * .55), (0, L), (-w * .35, L * .55)]), .9, M["oro"], "halo",
              lambda u, v, q, a=math.radians(a): np.stack([c[0] + math.sin(a) * (R0 + 2.3 + v) + math.cos(a) * u, c[1] + math.cos(a) * (R0 + 2.3 + v) - math.sin(a) * u, c[2] - q], -1), 0, grupo="halo")
    # tracería: doce arcos apuntados entre los dos aros, como un rosetón
    for k in range(12):
        m = math.radians(k * 30 + 15)
        if 58 < k * 30 + 15 < 88:
            continue
        for s in (-1, 1):
            p = []
            for t in np.linspace(0, 1, 7):
                an = m + s * math.radians(13.5) * math.cos(t * math.pi / 2) ** .8
                rr = 16 + 7.6 * math.sin(t * math.pi / 2)
                p.append([math.sin(an) * rr, 55 + math.cos(an) * rr, 13.1])
            tubo(f"arco{k}{s}", p[::2] if len(p) > 9 else [p[0], p[2], p[4], p[6]], .42, M["bronce"], "halo", 4, grupo="halo", tapas=False)
        torno(f"botón{k}", [(0, .8), (.6, .6), (.85, 0)], [math.sin(m) * 23.4, 55 + math.cos(m) * 23.4, 13], M["oro"], "halo", 7, "z", grupo="halo")
    # las doce horas: números de verdad, uno de bronce viejo y otro de luz en el mismo lugar
    for h in range(1, 13):
        a = math.radians(30 * h)
        hx, hy = math.sin(a) * 20, 55 + math.cos(a) * 20
        pl = lambda u, v, w, a=a, hx=hx, hy=hy: np.stack([hx + math.cos(a) * u + math.sin(a) * v, hy - math.sin(a) * u + math.cos(a) * v, 12.6 - w], -1)          # noqa: E731
        letra(f"hora_{h}", ROM[h % 12], 8.4, 1.5, M["bronce"], f"hora_{h}", pl, bisel=0, grupo="halo")
        letra(f"hora_on_{h}", ROM[h % 12], 9.2, 1.9, M["luz"], f"hora_on_{h}", pl, bisel=0, grupo="horas")
    # el centro: engranes y la única manecilla que le queda (la de las horas)
    _engrane("eng1", 6.4, 5.4, 14, 1.1, [0, 55, 13.0], M["bronce"], "halo", 6, grupo="halo")
    _engrane("eng2", 4.2, 3.4, 12, .9, [7.9, 50.4, 13.6], M["hierro"], "halo", 4, grupo="halo")
    _engrane("eng3", 3.4, 2.7, 10, .9, [-6.6, 49.7, 13.6], M["oro"], "halo", 0, grupo="halo")
    for k in range(6):
        a = math.radians(k * 60 + 30)
        tubo(f"brazo{k}", [[math.sin(a) * 5, 55 + math.cos(a) * 5, 13.4], [math.sin(a) * 15, 55 + math.cos(a) * 15, 13.2]], [.9, .6], M["bronce"], "halo", 6, grupo="halo")
    torno("eje", [(0, 2.6), (1.0, 2.4), (1.5, 1.6), (2.2, 1.2), (2.4, 0)], [0, 55, 12], M["oro"], "horario", 14, "z", grupo="horario")
    f = unary_union([box(-.55, 0, .55, 7), Point(0, 8.6).buffer(2.4, 7).difference(Point(0, 8.6).buffer(1.25, 6)), Polygon([(-2.2, 11.2), (0, 16.6), (2.2, 11.2), (.7, 11.9), (-.7, 11.9)]), box(-.5, 10.5, .5, 13)])
    placa("horario", f, .9, M["oro"], "horario", lambda u, v, w: np.stack([u, 55 + v, 10.6 - w], -1), .2, grupo="horario")


# ================================================================== el arma
def arma(M):
    X, Y = -15.5, 17.4
    pl = lambda u, v, w: np.stack([X + w, Y + v, u], -1)                                        # noqa: E731
    # mango forrado, pomo de media luna
    torno("mango", [(1.05, 15), (1.25, 13.5), (1.15, 8), (1.3, 2), (1.15, -3), (1.4, -5.6)], [X, Y, 0], M["cuerda"], "arma", 10, "z", grupo="arma")
    for v in T.PARTES[-1].data.vertices:                                     # (el torno en z va al revés: -h)
        v.co[1] = -v.co[1]
    T.PARTES[-1].data.flip_normals()
    luna = Point(0, 0).buffer(4.6, 9).difference(Point(2.3, 0).buffer(3.9, 9))
    placa("pomo", affinity.translate(luna, 20.6, 0), 1.5, M["oro"], "arma", pl, .35, grupo="arma")
    torno("pomo2", [(1.9, 0), (2.2, .8), (1.5, 1.8), (1.0, 2.4)], [X, Y, 14.6], M["oro"], "arma", 10, "z", grupo="arma")
    # guarda: el engrane que arrancó con ella
    _engrane("guarda", 5.6, 4.5, 14, 1.6, [X, Y, -7.0], M["bronce"], "arma", 0, grupo="arma", bisel=.3)
    torno("guarda2", [(0, 1.9), (1.6, 1.7), (2.7, 1.0), (3.0, 0)], [X, Y, -7.6], M["oro"], "arma", 14, "z", grupo="arma")
    torno("guarda3", [(0, 1.9), (1.6, 1.7), (2.7, 1.0), (3.0, 0)], [X, Y, -6.4], M["oro"], "arma", 14, "z", grupo="arma")
    for v in T.PARTES[-1].data.vertices:
        v.co[1] = 2 * (-6.4 / 16) - v.co[1]
    T.PARTES[-1].data.flip_normals()
    # la hoja: vástago, aro calado, volutas y la punta en forma de corazón de lanza
    vast = Polygon([(-8, 1.9), (-20, 1.35), (-33, 1.7), (-33, -1.7), (-20, -1.35), (-8, -1.9)])
    aro = Point(-40, 0).buffer(8.2, 14).difference(Point(-40, 0).buffer(5.4, 12))
    den = unary_union([aro, box(-46, -.6, -34, .6), box(-40.6, -6, -39.4, 6)]).difference(Point(-40, 0).buffer(1.2, 6))
    den = unary_union([den, Point(-40, 0).buffer(2.3, 8).difference(Point(-40, 0).buffer(1.25, 6))])
    hoja = Polygon([(-47, 2.2), (-50, 2.6), (-53, 6.4), (-56.5, 7.0), (-60, 5.2), (-65, 2.7), (-76, 0), (-65, -2.7), (-60, -5.2), (-56.5, -7.0), (-53, -6.4), (-50, -2.6), (-47, -2.2)])
    cal = Polygon([(-54.5, 0), (-57, 2.5), (-60, 1.6), (-63.5, 0), (-60, -1.6), (-57, -2.5)])
    vol = []
    for s in (-1, 1):
        for u0, sg in ((-31, 1), (-49.5, -1)):                              # roleos que sostienen el aro
            p = [(u0 + sg * (math.cos(t) * r - 1) * 1.0, s * (3.6 + math.sin(t) * r)) for t, r in zip(np.linspace(-1.9, 4.2, 22), np.linspace(3.1, 1.0, 22))]
            from shapely.geometry import LineString
            vol.append(LineString(p).buffer(.52, 2))
        vol.append(Polygon([(-13, 1.4 * s), (-17, 4.4 * s), (-25, 3.0 * s), (-20, 1.2 * s)]))
    fig = unary_union([vast, den, hoja, *vol]).difference(cal).simplify(.05)
    placa("hoja", fig, 1.9, M["oro"], "arma", pl, .62, grupo="arma", angulo=20)
    placa("hoja_br", unary_union([affinity.scale(vast, .96, .62), affinity.scale(hoja, .80, .60, origin=(-60, 0)).difference(cal.buffer(.5))]), 2.5, M["bronce_g"], "arma", pl, .25, grupo="arma")
    # el filo encendido
    lu = [box(-32, -.42, -10, .42), cal.buffer(-.1), Point(-40, 0).buffer(1.0, 6)]
    placa("filo", unary_union(lu), 2.75, M["filo"], "filo", pl, .12, grupo="filo")
    bor = hoja.buffer(.05).difference(hoja.buffer(-.75)).intersection(box(-80, -9, -51.5, 9))
    placa("filo2", bor, .75, M["filo"], "filo", pl, .1, grupo="filo")


# ================================================================== la capa (tela de verdad: el juego la mueve punto por punto)
CAPA = (12, 15)                                                             # cuadros a lo ancho y a lo largo


def capa(M):
    nx, ny = CAPA
    u = np.linspace(-1, 1, nx + 1)
    r = []
    for j in range(ny + 1):
        t = j / ny
        an = 10.8 + 4.2 * t
        r.append(np.stack([u * an, np.full(nx + 1, 57.5 - 54.5 * t), 9.4 + 2.2 * t + .9 * np.cos(u * 9) * t], -1))
    anillos("capa", r, M["capa"], "capa", cerrado=False, doble=True, grupo="capa", afuera=(0, 0, 1))
    for s in (-1, 1):                                                       # los broches que la prenden
        torno(f"broche{s}", [(0, 1.7), (1.2, 1.5), (1.7, .8), (2.6, .6), (2.8, 0)], [9.6 * s, 55.6, -5.2], M["oro"], "chest", 14, "z", grupo="cuerpo")
        torno(f"broche2{s}", [(0, 2.3), (.6, 2.0), (.9, 1.5)], [9.6 * s, 55.6, -5.2], M["luz"], "chest", 8, "z", grupo="cuerpo")
        tubo(f"cordon{s}", [[9.6 * s, 55.6, -5.4], [10.6 * s, 57.6, -1], [10.6 * s, 57.9, 4], [9.9 * s, 57.3, 9.2]], .6, M["oro"], "chest", 6, grupo="cuerpo")


def armar():
    T.limpiar()
    M = materiales()
    cuerpo(M)
    brazos(M)
    arriba(M)
    reloj(M)
    arma(M)
    capa(M)
    return M


# ================================================================== estudio
def estudio(bake=False):
    s = bpy.context.scene
    s.render.engine = "CYCLES"
    s.cycles.device = "CPU"
    s.cycles.use_denoising = True
    w = bpy.data.worlds.new("cielo")
    s.world = w
    w.use_nodes = True
    t = w.node_tree
    bg = t.nodes["Background"]
    g = t.nodes.new("ShaderNodeTexGradient")
    co = t.nodes.new("ShaderNodeTexCoord")
    mp = t.nodes.new("ShaderNodeMapping")
    mp.inputs["Rotation"].default_value = (0, math.radians(90), 0)
    mp.inputs["Location"].default_value = (.5, 0, 0)
    mp.inputs["Scale"].default_value = (.5, 1, 1)
    sep = t.nodes.new("ShaderNodeSeparateXYZ")
    ra = t.nodes.new("ShaderNodeValToRGB")
    e = ra.color_ramp.elements
    e[0].position, e[0].color = 0.0, (.10, .08, .16, 1)
    e[1].position, e[1].color = 1.0, (2.1, 1.95, 1.7, 1)
    for p, c in ((.38, (.26, .24, .38, 1)), (.52, (.62, .62, .78, 1)), (.60, (1.0, .95, .9, 1)), (.72, (.75, .78, .9, 1))):
        q = e.new(p)
        q.color = c
    m = t.nodes.new("ShaderNodeMapRange")
    m.inputs[1].default_value, m.inputs[2].default_value = -1, 1
    t.links.new(co.outputs["Generated"], sep.inputs[0])
    t.links.new(sep.outputs[2], m.inputs[0])
    t.links.new(m.outputs[0], ra.inputs[0])
    t.links.new(ra.outputs[0], bg.inputs[0])
    bg.inputs[1].default_value = .95 if bake else .7
    so = bpy.data.lights.new("sol", "SUN")
    so.energy, so.angle = 1.5, math.radians(25)
    so.color = (1, .93, .82)
    o = bpy.data.objects.new("sol", so)
    o.rotation_euler = (math.radians(38), math.radians(-18), 0)
    s.collection.objects.link(o)
    s.view_settings.view_transform = "Standard"


def poner_fase(f):
    for q in T.FASES:
        q.outputs[0].default_value = f


def brillo_a_superficie(si=True):
    """Para las fotos: suma el brillo al material."""
    for m in bpy.data.materials:
        if not m.use_nodes or "BRILLO" not in m.node_tree.nodes:
            continue
        t = m.node_tree
        e, p, s = t.nodes["BRILLO"], t.nodes["Principled BSDF"], [n for n in t.nodes if n.type == "OUTPUT_MATERIAL"][0]
        a = t.nodes.get("SUMA") or t.nodes.new("ShaderNodeAddShader")
        a.name = "SUMA"
        e.inputs[1].default_value = 2.2
        t.links.new(p.outputs[0], a.inputs[0])
        t.links.new(e.outputs[0], a.inputs[1])
        t.links.new((a if si else p).outputs[0], s.inputs[0])


def foto(ruta, giro=25, alto=2.6, zoom=1.0, fase=1, horas=5, tam=(900, 1100), muestras=24, mira=2.7):
    s = bpy.context.scene
    poner_fase(fase)
    brillo_a_superficie()
    for o in T.PARTES:
        n = o.name
        if n.startswith("hora_"):
            h = int(n.split("_")[-1].split(".")[0])
            on = n.startswith("hora_on_")
            o.hide_render = (h > horas) if on else (h <= horas)
    cam = bpy.data.cameras.new("c")
    cam.lens = 60
    o = bpy.data.objects.new("c", cam)
    s.collection.objects.link(o)
    a, d = math.radians(giro), 11.5 / zoom
    import mathutils
    ojo = mathutils.Vector((math.sin(a) * d, -math.cos(a) * d, alto))
    o.location = ojo
    o.rotation_euler = (mathutils.Vector((0, 0, mira)) - ojo).to_track_quat("-Z", "Y").to_euler()
    s.camera = o
    s.render.resolution_x, s.render.resolution_y = tam
    s.cycles.samples = muestras
    s.render.filepath = ruta
    bpy.ops.render.render(write_still=True)
    s.collection.objects.unlink(o)


if __name__ == "__main__":
    armar()
    q = sum(len(o.data.polygons) for o in T.PARTES)
    print("PIEZAS", len(T.PARTES), "CARAS", q, sorted(((len(o.data.polygons), o.name) for o in T.PARTES), reverse=True)[:12])
    if sys.argv[1] == "pose":                                                 # pose salida.png clip@t giro alto zoom fase mira
        import esqueleto as E
        estudio()
        o = E.armadura()
        E.vestir(o, T.PARTES)
        c, t = sys.argv[3].split("@")
        E.poner(o, *E.de_clip(c, float(t)))
        k = [float(x) for x in sys.argv[4:]]
        foto(sys.argv[2], k[0], k[1], k[2], int(k[3]), mira=k[4], muestras=int(k[5]) if len(k) > 5 else 20)
    elif sys.argv[1] == "ver":
        estudio()
        k = [float(x) for x in sys.argv[3:]]
        foto(sys.argv[2], *(k[:3] if len(k) >= 3 else (25, 2.6, 1)), fase=int(k[3]) if len(k) > 3 else 1, mira=k[4] if len(k) > 4 else 2.7)
    else:
        import hornear
        hornear.todo()
