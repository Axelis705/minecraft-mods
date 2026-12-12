#!/usr/bin/env python3
"""Los espiritines: seis compañeros elementales, cada uno en tres edades (bebé, joven y adulto), modelados «a mano».

    python3 spiritlings/herramientas/espiritines.py

Salen 18 modelos `geo/spiritling_<elemento>_<forma>.geo.json` (forma 0 = bebé, 1 = joven, 2 = adulto) con su textura en
`textures/entity/`, y las animaciones que comparten todos: `animations/spiritling.animation.json`.

Cómo están hechos (ver `modelado.py` y `formas.py`):
  * 2 píxeles de textura por unidad, pintados según el punto del modelo (sombras de abajo a arriba, panza, marcas de cada elemento),
  * cabeza, cuerpo y muslos «redondos» (cajas con tapas), hocico, mandíbula que abre, patas con dedos y garras,
  * alas, aletas, hojas, llamas, orejas y estrellas como láminas con la silueta recortada,
  * y cada elemento con sus propias piezas (no solo otro color).

El frente mira a -z. Huesos (los mismos en las tres edades, vacíos si no se usan, para compartir animaciones):
root > flota > cuerpo > (brazo_r/l, pie_r/l, cola > cola2 > punta, ala_r/l, vuelo_r/l, lomo_cuerpo, cuello > cabeza >
(ojo_r/l, oreja_r/l, mandibula, cresta > cresta2, halo, objeto)). En el bebé la «cabeza» es el propio cuerpo.
"""
import json
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
sys.path.insert(0, AQUI)
from geo import Anim, save_anims  # noqa: E402
from modelado import Escultor, fijo, luz, mix  # noqa: E402
from formas import (arte, clamp, f_ala_dragon, f_ala_hada, f_ala_pluma, f_aleta, f_aro, f_branquia, f_cola_pez, f_cresta,  # noqa: E402
                    f_destello, f_estrella, f_flama, f_flor, f_hoja, f_oreja, f_oreja_larga, f_oreja_murcielago, f_pasto, f_pica,
                    f_pluma, f_sierra, f_voluta, silueta)

A = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "spiritlings")
S = "easeInOutSine"
C = "catmullrom"

ELEMENTOS = ["fuego", "agua", "tierra", "aire", "luz", "sombra"]
# cuerpo, panza, oscuro (sombras, patas), acento (adornos), brillo (lo que resplandece)
PALETAS = {
    "fuego": ((240, 108, 48), (255, 222, 140), (150, 44, 28), (255, 170, 40), (255, 240, 150)),
    "agua": ((66, 150, 236), (196, 234, 255), (30, 78, 160), (110, 214, 255), (220, 250, 255)),
    "tierra": ((112, 184, 84), (226, 244, 176), (52, 104, 48), (72, 150, 60), (255, 150, 190)),
    "aire": ((222, 228, 250), (255, 255, 255), (140, 150, 196), (188, 204, 250), (255, 255, 255)),
    "luz": ((255, 214, 86), (255, 246, 204), (196, 138, 30), (255, 236, 130), (255, 255, 220)),
    "sombra": ((92, 62, 150), (190, 160, 235), (44, 26, 84), (160, 107, 255), (226, 208, 255)),
}
NEGRO = (28, 24, 44)
BLANCO = (255, 255, 255)
# lo que resplandece de noche (hueso: se llena al final con la fuerza de cada elemento)
LUCES = ("cresta", "cresta2", "punta", "halo", "ala_r", "ala_l", "vuelo_r", "vuelo_l", "lomo_cuerpo", "lomo_cuello", "lomo_cola",
         "lomo_cola2")


def cyc(vals, length, phase=0.0, ease=C):
    n = len(vals)
    out_ = {}
    for i, v in enumerate(vals):
        t = ((i / n + phase) % 1.0) * length
        out_[round(t, 4)] = (v, ease)
    first = min(out_)
    if first > 0:
        last = max(out_)
        out_[0.0] = out_[last] if (length - last) < first else out_[first]
    out_[length] = out_[0.0]
    return out_


def tex(p):
    """El píxel (de la cuadrícula de todo el modelo) en el plano de la cara: así un dibujo sigue de una caja a otra."""
    if p.cara in ("north", "south"):
        return int(math.floor(p.x * 2 + 1e-6)), int(math.floor(p.y * 2 + 1e-6))
    if p.cara in ("east", "west"):
        return int(math.floor(p.z * 2 + 1e-6)), int(math.floor(p.y * 2 + 1e-6))
    return int(math.floor(p.x * 2 + 1e-6)), int(math.floor(p.z * 2 + 1e-6))


def azar(u, v, s=0):
    n = (u * 73856093) ^ (v * 19349663) ^ (s * 83492791)
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


# Signos de giro (calibrados con el visor): con estos, un ángulo positivo hace lo que dice su nombre.
AFUERA = -1   # giro en z: la punta de una pieza del lado +x se abre hacia afuera
ATRAS = -1    # giro en x: la punta de una pieza que sube se echa hacia atrás (+z)
SUBE_Y = 1     # el segundo paño de un ala sigue subiendo donde terminó el primero
GIRA = 1      # giro en y: la orilla de afuera de una pieza del lado +x se va hacia atrás (+z)

OJO_BEBE = [".kkk.", "kwwkk", "kwkkk", "kkkkk", "kkiik", ".kkk."]
OJO_JOVEN = ["ooooo", "kwwkk", "kwkkk", "kkkik", "kkiik", ".kkk."]
OJO_ADULTO = ["ooo...", "kwjooo", "kijkik", "kiikik", ".kkkk."]  # el del lado -x; el otro va en espejo
# el ojo visto de lado (la primera columna es la de adelante): así la cabeza no se ve «ciega» de perfil
OJO_LADO_JOVEN = ["ooo", "kwk", "kkk", "kik", ".k."]
OJO_LADO_ADULTO = ["oooo", "kwik", "kiik", ".kk."]
# orejas (la del lado +x; la otra va en espejo): o = orilla, c = piel, d = por dentro, b = punta que brilla, v/n = hoja y nervio
OREJA = {
    "fuego": ["..o..", ".oco.", ".odo.", "ocdco", "ocdco", "occco"],
    "sombra": ["...o..", "..oco.", ".odco.", ".oddco", "ocddco", "ocddco", "ocddco", ".occo."],
    "luz": [".bb.", "obbo", "ocdo", "ocdo", "ocdo", "ocdo", "occo", ".oo."],
    "tierra": ["..o..", ".ovo.", ".ovno", "ovnvo", "ovnvo", ".ono.", "..n.."],
    "aire": [".cc.", "ccdc", "cdcc", "ccdc", "cdcc", ".cc.", ".d.."],
}
BRANQUIA = [".c.c.c", "ccccd.", ".c.c.c"]  # raíz a la izquierda
ALA_PLUMA = ["...wwwwwww....", ".wwwwwwwwwww..", "wwwwwwwwwwwww.", "wwsswsswsswssw", "wlwwlwwlwwlwww", "wlwwlwwlwwlwwl", ".lwwlwwlwwlwwl",
             "..w.lwwlwwlwwl", "......wlwwlwwl", ".........wlwwl", "............wl"]
ESTRELLA = ["...b...", "..bbb..", "bbbwbbb", ".bwwwb.", "..bwb..", ".bb.bb.", ".b...b."]
ESTRELLA_G = ["....b....", "...bbb...", "...bwb...", "bbbbwbbbb", ".bbwwwbb.", "..bwwwb..", "..bwbwb..", ".bbb.bbb.", ".b.....b."]
ALITA = {
    "fuego": ["ddd....", "dmmdd..", "dmlmmd.", "dmdmlmd", ".d.dmdm", "....d.d"],
    "sombra": ["ddd....", "dmmdd..", "dmlmmd.", "dmdmlmd", ".d.dmdm", "....d.d"],
    "agua": ["..mmm..", ".mlllm.", "ddlllmm", ".mlllm.", "..mmm..", "......."],
    "aire": [".mmmm..", "mmmmmm.", "mdmdmdm", ".mdmdmd", "..m.m.m", "......."],
    "luz": ["..mmm..", ".mlllm.", "mlldllm", ".mlllm.", "..mlm..", "...m..."],
}


def modelo(elemento, forma):
    cuerpo_c, panza_c, oscuro, acento, brillo = PALETAS[elemento]
    bebe, joven, adulto = forma == 0, forma == 1, forma == 2
    if not bebe:
        cuerpo_c = mix(cuerpo_c, oscuro, 0.2 if adulto else 0.1)  # al crecer, colores un poco más profundos
    sombra_c = mix(cuerpo_c, oscuro, 0.45)
    rubor = (255, 128, 150)
    e = Escultor(f"geometry.spiritlings.{elemento}_{forma}", seed=11 + ELEMENTOS.index(elemento) * 7 + forma, ruido=3)
    lados = ((-1, "r"), (1, "l"))

    # ------------------------------------------------------------------ pintores
    def marcas(p, c, t):
        """Las marcas de la piel de cada elemento (t: 0 abajo, 1 arriba de la parte)."""
        U, V = tex(p)
        arriba = p.cara == "up"
        if elemento == "fuego":  # escamas en el lomo
            if arriba or t > 0.52:
                fila = V // 3
                if V % 3 == 0 and (U + fila % 2 * 2) % 4 == 0:
                    return mix(c, oscuro, 0.5)
                if V % 3 == 1 and (U + fila % 2 * 2) % 4 == 0:
                    return luz(c, 0.2)
            return c
        if elemento == "agua":  # lunares claros, como burbujas
            if arriba or t > 0.42:
                cu, cv = U // 6, V // 6
                if azar(cu, cv, 3) < 0.55:
                    du = U % 6 - 1 - int(azar(cu, cv, 5) * 3)
                    dv = V % 6 - 1 - int(azar(cu, cv, 9) * 3)
                    if du in (0, 1) and dv in (0, 1):
                        return mix(c, panza_c, 0.55)
            return c
        if elemento == "tierra":  # musgo con florecitas arriba, pecas claras a los lados
            if arriba or t > 0.70 + 0.16 * azar(U, 0, 2):
                r = azar(U, V, 4)
                if r < 0.045:
                    return brillo
                if r < 0.085:
                    return (255, 232, 120)
                return luz(mix(acento, oscuro, 0.25), (azar(U // 2, V // 2, 6) - 0.5) * 0.3)
            if t > 0.28 and azar(U // 5, V // 5, 8) < 0.42 and U % 5 == 2 and V % 5 == 2:
                return mix(c, panza_c, 0.6)
            return c
        if elemento == "aire":  # ricitos de viento
            if arriba or t > 0.35:
                if azar(U // 7, V // 6, 3) < 0.5 and (U % 7, V % 6) in ((2, 4), (3, 4), (1, 3), (1, 2), (2, 1), (3, 1), (4, 2)):
                    return mix(c, mix(acento, oscuro, 0.4), 0.85)
            return c
        if elemento == "luz":  # destellitos
            if arriba or t > 0.3:
                if azar(U // 7, V // 7, 3) < 0.45:
                    du, dv = U % 7 - 3, V % 7 - 3
                    if (du, dv) == (0, 0):
                        return fijo(BLANCO)
                    if abs(du) + abs(dv) == 1:
                        return fijo(brillo)
            return c
        # sombra: rayas que brillan y estrellitas
        Z = int(math.floor(p.z * 2 + 1e-6))
        if p.cara in ("up", "east", "west") and Z % 7 in (0, 1) and (arriba or t > 0.55 + 0.14 * ((Z // 7) % 2)):
            return fijo(mix(c, acento, 0.8))
        if (arriba or t > 0.4) and azar(U, V, 5) < 0.022:
            return fijo(brillo)
        return c

    def piel(y0, y1, panza=None, con_marcas=True):
        """Piel sombreada de abajo (y0) a arriba (y1). panza(p) dice dónde va la panza clara con sus placas."""
        def f(p):
            t = clamp((p.y - y0) / max(0.01, y1 - y0))
            if panza is not None and panza(p):
                c = mix(luz(panza_c, -0.16), panza_c, clamp(t * 2.4 + 0.2))
                if tex(p)[1] % 3 == 0:
                    c = luz(c, -0.10)
                return c
            c = mix(sombra_c, cuerpo_c, clamp(t * 1.9 + 0.12))
            if t > 0.7:
                c = luz(c, 0.12 * (t - 0.7) / 0.3)
            if con_marcas:
                c = marcas(p, c, t)
            if len(c) == 3 and p.cara not in ("up", "down") and p.ny > 2:
                if p.iy == p.ny - 1:
                    c = luz(c, 0.07)
                elif p.iy == 0:
                    c = luz(c, -0.10)
            return c
        return f

    def sobre(base, *capas):
        def f(p):
            for capa in capas:
                r = capa(p)
                if r is not None:
                    return r
            return base(p)
        return f

    def pata(y0, y1, dedos=False):
        """Patas: se oscurecen hacia abajo; con dedos marcados al frente."""
        def f(p):
            t = clamp((p.y - y0) / max(0.01, y1 - y0))
            c = mix(oscuro, mix(cuerpo_c, oscuro, 0.2), clamp(t * 1.4))
            if p.cara == "down":
                return mix(oscuro, NEGRO, 0.3)
            if dedos and p.nx >= 5 and (p.cara == "north" or (p.cara == "up" and p.iz < 3)):
                paso = -(-p.nx // 3)
                if (p.ix + 1) % paso == 0 and p.ix < p.nx - 1:
                    return mix(oscuro, NEGRO, 0.3)
            return c
        return f

    def liso(c, punta=None, brilla=False):
        """Un color con sombra suave de abajo a arriba (y la punta de otro color)."""
        def f(p):
            t = p.iy / max(1, p.ny - 1)
            col = mix(luz(c, -0.18), c, clamp(t * 1.5 + 0.2))
            if punta is not None and (p.cara == "up" or p.iy == p.ny - 1):
                col = punta
            return fijo(col) if brilla else col
        return f

    def cuerno(c0, c1, eje="z"):
        """Cuerno con anillos: c0 en la base, c1 en la punta, a lo largo del eje."""
        def f(p):
            i, n = (p.iz, p.nz) if eje == "z" else (p.iy, p.ny)
            c = mix(c0, c1, i / max(1, n - 1))
            if i % 3 == 2:
                c = luz(c, -0.14)
            return c
        return f

    def hocico(y0, y1, narices=True):
        def f(p):
            if p.cara == "down":
                return (120, 44, 66)  # el paladar (se ve al abrir la boca)
            t = clamp((p.y - y0) / max(0.01, y1 - y0))
            c = mix(panza_c, mix(cuerpo_c, panza_c, 0.3), clamp(t * 1.8 - 0.5))
            if p.cara == "up":
                return marcas(p, mix(cuerpo_c, panza_c, 0.2), 1.0)
            if p.iy == 0:
                return mix(c, oscuro, 0.6)  # el labio
            if narices and p.cara == "north" and p.iy >= p.ny - 2 and p.ix in (1, p.nx - 2):
                return NEGRO
            return c
        return f

    def quijada(p):
        if p.cara == "up":
            if 1 <= p.ix < p.nx - 1 and 1 <= p.iz < p.nz - 1:
                return (236, 120, 140)  # la lengua
            return (120, 44, 66)
        if p.cara == "north" and p.iy == p.ny - 1 and p.ix in (1, p.nx - 2):
            return BLANCO  # dos colmillitos
        return luz(panza_c, -0.16 if p.cara == "down" else -0.05)

    iris = (110, 165, 240) if elemento == "aire" else mix(acento, brillo, 0.3)
    col_ojo = {"k": fijo(NEGRO), "w": fijo(BLANCO), "i": fijo(iris), "j": fijo(luz(iris, 0.5)), "o": fijo(mix(oscuro, NEGRO, 0.55))}

    def lam_xy(h, x0, y0, z, w, a, pint, rot=None, piv=None):
        return e.lamina(h, [x0, y0, z], [w, a, 0], pint, rot, piv)

    def lam_yz(h, x, y0, z0, d, a, pint, rot=None, piv=None):
        return e.lamina(h, [x, y0, z0], [0, a, d], pint, rot, piv)

    def lam_xz(h, x0, y, z0, w, d, pint, rot=None, piv=None):
        return e.lamina(h, [x0, y, z0], [w, 0, d], pint, rot, piv)

    def cruz(h, cx, y0, cz, w, a, fn, borde=0.3):
        """Dos láminas cruzadas (se ve con cuerpo desde cualquier lado): llamas, estrellas, volutas."""
        lam_xy(h, cx - w / 2, y0, cz, w, a, silueta(fn, borde))
        lam_yz(h, cx, y0, cz - w / 2, w, a, silueta(fn, borde))

    def lx(s, x, w):
        """Dónde empieza (en x) una pieza de ancho w que arranca a `x` del centro, del lado s."""
        return x if s > 0 else -(x + w)

    def cola(inicio, tramos, padre):
        """La cola: tramos (hueso, largo, grosor, cuánto sube en grados, pintor) uno tras otro hacia atrás, cada vez más levantados
        (una curva). Crea los huesos "cola" y "cola2" donde empieza su primer tramo. Devuelve [(inicio, fin, hueso, grosor)]."""
        x, y, z = inicio
        out, hechos = [], []
        for hueso, largo, g, ang, pint in tramos:
            if hueso not in hechos:
                e.bone(hueso, [x, y, z], padre if not hechos else hechos[-1])
                hechos.append(hueso)
            e.caja(hueso, [x - g / 2, y - g / 2, z - 0.3], [g, g, largo + 0.3], pint, rotation=[-ATRAS * ang, 0, 0], pivot=[x, y, z])
            r = math.radians(ang)
            fin = [x, y + largo * math.sin(r), z + largo * math.cos(r)]
            out.append(([x, y, z], fin, hueso, g))
            x, y, z = fin
        if "cola2" not in hechos:
            e.bone("cola2", [x, y, z], hechos[-1])
        return out

    # ------------------------------------------------------------------ el cuerpo de cada edad
    e.bone("root", [0, 0, 0])
    e.bone("flota", [0, 0, 0], "root")
    if bebe:
        # BEBÉ: una bolita con ojotes, manitas, patitas y una colita
        Y0, Y1 = 2.0, 9.8

        def panza(p):
            if p.cara == "down":
                return abs(p.x) < 3.3
            return p.cara == "north" and (p.x / 2.8) ** 2 + ((p.y - 2.2) / 2.1) ** 2 < 1

        def carita(p):
            if p.cara != "north" or p.z > -3.45:
                return None
            gx, gy = tex(p)
            if (gy == 9 and gx in (-1, 0)) or (gy == 10 and gx in (-2, 1)):
                return mix(oscuro, NEGRO, 0.4)  # sonrisa
            if gy in (8, 9) and gx in (-7, -6, 5, 6):
                return mix(cuerpo_c, rubor, 0.8)  # cachetes
            if elemento == "sombra" and gy == 17 and gx in (-1, 0):
                return fijo(brillo)  # el tercer ojito
            return None

        cuerpo_p = sobre(piel(Y0, Y1, panza), carita)
        e.bone("cuerpo", [0, 6, 0], "flota")
        e.redonda("cuerpo", [-4, 2.5, -3.5], [8, 6.2, 7], cuerpo_p, r=0.75, g={"u": 0.5, "d": 0.4, "s": 0.45, "e": 0.45, "w": 0.45},
                  lados="udsew")
        # hociquito y cachetes que sobresalen un poco (la sonrisa y el rubor van pintados encima)
        e.caja("cuerpo", [-1.25, 4.1, -3.9], [2.5, 1.2, 0.4], sobre(lambda p: mix(cuerpo_c, panza_c, 0.45 if p.cara != "up" else 0.3), carita),
               caras=("up", "down", "north", "east", "west"))
        for s, lado in lados:
            e.caja("cuerpo", [lx(s, 2.4, 1.5), 3.8, -3.8], [1.5, 1.4, 0.3], sobre(piel(Y0, Y1, con_marcas=False), carita),
                   caras=("up", "down", "north", "east", "west"))
        e.bone("cuello", [0, 8, 0], "cuerpo")
        e.bone("cabeza", [0, 8, 0], "cuello")
        e.bone("mandibula", [0, 4.5, -3.5], "cuerpo")
        for s, lado in lados:
            e.bone(f"ojo_{lado}", [2.15 * s, 6.7, -3.55], "cuerpo")
            e.lamina(f"ojo_{lado}", [lx(s, 0.9, 2.5), 5.2, -3.6], [2.5, 3, 0], arte(OJO_BEBE, col_ojo), caras=("north",))
            e.bone(f"brazo_{lado}", [4.3 * s, 5.6, -0.5], "cuerpo")
            e.caja(f"brazo_{lado}", [lx(s, 4.25, 1.3), 3.5, -1.3], [1.3, 2.4, 1.7], pata(3.0, 6.0), rotation=[0, 0, AFUERA * 12 * s],
                   pivot=[4.3 * s, 5.8, -0.5])
            if lado == "r":
                e.bone("objeto", [-6.6, 5.0, -2.6], "brazo_r")  # lo que lleve en la manita (lo dibuja EspiritinRenderer)
            e.bone(f"pie_{lado}", [2 * s, 2.5, -0.5], "cuerpo")
            e.caja(f"pie_{lado}", [2 * s - 1.25, 0.9, -2.9], [2.5, 1.6, 3.7], pata(0.9, 3.4, dedos=True))
        tr = cola([0, 4.6, 3.8], [("cola", 2.4, 1.5, 16, piel(Y0, Y1, con_marcas=False))], "cuerpo")
        K = {"h": "cuerpo", "k": 1.0, "top": 9.2, "zc": 0.0, "zf": -3.5, "zb": 3.5, "hw": 4.0, "oreja": (2.6, 8.9, 0.3),
             "mejilla": (4.45, 6.6, 0.8), "lomo": [("cuerpo", 9.15, 2.0, 0.8)], "punta": tr[-1][1], "hombro": (4.45, 6.6, 1.6),
             "vuelo": (4.5, 7.5, 1.5), "y_cabeza": (2.0, 9.2), "frente": 8.5}
    elif joven:
        # JOVEN: un cachorro: cuerpo, cabeza grande con hocico y mandíbula, cuatro patas, cola de dos tramos
        Y0, Y1 = 2.0, 9.2

        def panza(p):
            if p.cara == "down":
                return abs(p.x) < 2.6
            return p.cara == "north" and abs(p.x) < 2.6 and p.y < 7.2

        e.bone("cuerpo", [0, 5.5, 1], "flota")
        e.redonda("cuerpo", [-3.5, 2.6, -3], [7, 5.8, 8], piel(Y0, Y1, panza), r=0.8,
                  g={"u": 0.5, "d": 0.4, "s": 0.45, "e": 0.45, "w": 0.45, "n": 0.4}, lados="udsewn")
        e.caja("cuerpo", [-2.5, 2.3, -3.9], [5, 4.3, 1.3], piel(Y0, Y1, lambda p: True))  # pecho
        e.bone("cuello", [0, 8, -2.5], "cuerpo")
        e.caja("cuello", [-2, 6.4, -4.9], [4, 3.2, 3], piel(5.5, 9.6, lambda p: p.cara in ("north", "down")))
        e.bone("cabeza", [0, 8.5, -3], "cuello")
        HY0, HY1 = 7.6, 15.5

        def carita(p):
            if p.cara != "north" or p.z > -7.45:
                return None
            gx, gy = tex(p)
            if gy in (19, 20) and gx in (-7, -6, 5, 6):
                return mix(cuerpo_c, rubor, 0.8)
            if elemento == "sombra" and gy in (28, 29) and gx in (-1, 0):
                return fijo(brillo)
            return None

        e.redonda("cabeza", [-4, 8, -7.5], [8, 6.4, 6.5], sobre(piel(HY0, HY1), carita), r=0.8,
                  g={"u": 0.5, "d": 0.3, "s": 0.45}, lados="uds")
        for s, lado in lados:  # las mejillas empiezan detrás del ojo: así el ojo da la vuelta a la esquina
            e.caja("cabeza", [lx(s, 4.0, 0.45), 8.8, -5.3], [0.45, 4.8, 3.5], piel(HY0, HY1))
        e.caja("cabeza", [-2.25, 8.5, -9.6], [4.5, 2.5, 2.1], hocico(8.5, 11.0, narices=False))
        e.caja("cabeza", [-0.75, 10.5, -9.95], [1.5, 0.7, 0.6], lambda p: fijo(NEGRO))  # la nariz
        e.bone("mandibula", [0, 8.7, -7.5], "cabeza")
        e.caja("mandibula", [-1.9, 7.8, -9.3], [3.8, 0.8, 2.2], quijada)
        for s, lado in lados:
            e.bone(f"ojo_{lado}", [2.65 * s, 12.4, -7.55], "cabeza")
            e.lamina(f"ojo_{lado}", [lx(s, 1.5, 2.5), 10.9, -7.6], [2.5, 3, 0], arte(OJO_JOVEN, col_ojo), caras=("north",))
            e.lamina(f"ojo_{lado}", [4.06 * s, 10.9, -7.5], [0, 2.5, 1.5], arte(OJO_LADO_JOVEN, col_ojo), caras=("east" if s > 0 else "west",))
            e.bone(f"brazo_{lado}", [3.0 * s, 4.6, -1.6], "cuerpo")
            e.caja(f"brazo_{lado}", [lx(s, 2.2, 2.2), 2.0, -2.9], [2.2, 2.8, 2.6], pata(0.4, 5.0))
            e.caja(f"brazo_{lado}", [lx(s, 2.1, 2.5), 0.4, -3.6], [2.5, 1.7, 3.3], pata(0.4, 5.0, dedos=True))
            e.bone(f"pie_{lado}", [3.1 * s, 4.6, 3.4], "cuerpo")
            e.redonda(f"pie_{lado}", [lx(s, 2.0, 3.0), 1.9, 1.8], [3, 3.7, 3.6], pata(0.4, 6.0), r=0.6, g=0.4, lados="e" if s > 0 else "w")
            e.caja(f"pie_{lado}", [lx(s, 2.2, 2.6), 0.4, 1.3], [2.6, 1.6, 3.7], pata(0.4, 5.0, dedos=True))
        e.bone("objeto", [0, 8.0, -11.2], "cabeza")  # lo lleva en el hocico
        tr = cola([0, 5.5, 5.2], [("cola", 3.1, 2.5, 6, piel(Y0, Y1)), ("cola2", 2.9, 1.8, 20, piel(Y0, Y1))], "cuerpo")
        K = {"h": "cabeza", "k": 1.15, "top": 14.9, "zc": -4.2, "zf": -7.5, "zb": -1.0, "hw": 4.0, "oreja": (2.9, 14.6, -3.6),
             "mejilla": (4.5, 11.4, -3.4), "lomo": [("cuerpo", 9.0, -0.6, 0.85), ("cuerpo", 9.0, 1.6, 1.0), ("cuerpo", 9.0, 3.6, 0.8)],
             "punta": tr[-1][1], "hombro": (3.9, 7.9, 0.6), "vuelo": (3.9, 8.4, 0.6), "y_cabeza": (HY0, HY1), "frente": 14.2,
             "collar": (7.2, -3.4, 2.6)}
    else:
        # ADULTO: un dragoncito: pecho y cadera, cuello, cabeza con cejas, hocico largo, mandíbula y colmillos, patas con garras,
        # cola de cuatro tramos y alas grandes
        Y0, Y1 = 3.0, 12.0

        def panza(p):
            if p.cara == "down":
                return abs(p.x) < 3.0
            return p.cara == "north" and abs(p.x) < 3.0 and p.y < 9.0

        e.bone("cuerpo", [0, 7, 2], "flota")
        e.redonda("cuerpo", [-4.5, 3.6, -4.2], [9, 7.6, 7.2], piel(Y0, Y1, panza), r=1.0,
                  g={"u": 0.55, "d": 0.4, "e": 0.5, "w": 0.5, "n": 0.5}, lados="udewn")
        e.redonda("cuerpo", [-4, 4.2, 3], [8, 6.4, 5.6], piel(Y0, Y1, panza), r=0.9, g={"u": 0.45, "d": 0.4, "e": 0.45, "w": 0.45, "s": 0.5},
                  lados="udews")
        e.caja("cuerpo", [-2.75, 3.05, -3.6], [5.5, 0.6, 11.6], piel(Y0, Y1, lambda p: True), caras=("down", "north", "south", "east", "west"))
        e.bone("cuello", [0, 10, -3.5], "cuerpo")
        e.caja("cuello", [-2.6, 8.6, -6.6], [5.2, 5.0, 4.4], piel(8.0, 17.0))
        e.caja("cuello", [-2.3, 12.4, -8.0], [4.6, 3.6, 4.2], piel(8.0, 17.0))
        e.caja("cuello", [-1.8, 8.9, -7.2], [3.6, 3.6, 0.7], piel(8.0, 17.0, lambda p: True))  # la garganta
        e.caja("cuello", [-1.6, 12.3, -8.5], [3.2, 2.2, 0.6], piel(8.0, 17.0, lambda p: True))
        e.bone("cabeza", [0, 15.5, -5.5], "cuello")
        HY0, HY1 = 13.0, 20.0

        def carita(p):
            if p.cara != "north" or p.z > -11.55:
                return None
            gx, gy = tex(p)
            if elemento == "sombra" and gy in (37, 38) and gx in (-1, 0):
                return fijo(brillo)
            return None

        e.redonda("cabeza", [-4, 13.6, -11.6], [8, 5.8, 7.4], sobre(piel(HY0, HY1), carita), r=0.8,
                  g={"u": 0.5, "d": 0.3, "s": 0.45}, lados="uds")
        for s, lado in lados:
            e.caja("cabeza", [lx(s, 4.0, 0.45), 14.4, -9.3], [0.45, 4.2, 4.3], piel(HY0, HY1))
        e.caja("cabeza", [-2.75, 13.7, -15.6], [5.5, 3.3, 4.1], hocico(13.7, 17.0, narices=False))
        e.caja("cabeza", [-1.75, 16.9, -15.2], [3.5, 0.7, 3.7], piel(HY0, HY1), caras=("up", "north", "east", "west"))
        e.bone("mandibula", [0, 13.9, -11.5], "cabeza")
        e.caja("mandibula", [-2.4, 12.7, -15.2], [4.8, 1.1, 4.4], quijada)
        marfil = lambda p: fijo((250, 244, 226))  # noqa: E731
        for s, lado in lados:
            ceja = mix(cuerpo_c, oscuro, 0.55)
            e.caja("cabeza", [lx(s, 0.7, 3.2), 18.4, -12.0], [3.2, 1.0, 2.2], lambda p, c=ceja: luz(c, 0.1) if p.cara == "up" else c,
                   rotation=[0, 0, AFUERA * 11 * s], pivot=[2.3 * s, 18.9, -11])
            e.caja("cabeza", [lx(s, 1.2, 1.0), 16.6, -15.95], [1.0, 0.9, 0.8], lambda p: NEGRO if p.cara == "north" and p.iy == 0 else mix(cuerpo_c, oscuro, 0.3))
            e.caja("cabeza", [lx(s, 1.7, 0.6), 12.9, -15.45], [0.6, 0.9, 0.6], marfil)  # colmillos
            e.bone(f"ojo_{lado}", [2.4 * s, 17.2, -11.65], "cabeza")
            e.lamina(f"ojo_{lado}", [lx(s, 1.0, 3.0), 16.0, -11.7], [3.0, 2.5, 0], arte(OJO_ADULTO, col_ojo, espejo=s > 0), caras=("north",))
            e.lamina(f"ojo_{lado}", [4.06 * s, 16.5, -11.6], [0, 2.0, 2.0], arte(OJO_LADO_ADULTO, col_ojo), caras=("east" if s > 0 else "west",))
            # una púa en cada quijada, hacia atrás y hacia afuera
            e.caja("cabeza", [lx(s, 4.1, 1.0), 14.0, -6.8], [1.0, 1.0, 2.8], cuerno(mix(cuerpo_c, oscuro, 0.5), (250, 244, 226)),
                   rotation=[0, GIRA * 24 * s, 0], pivot=[4.2 * s, 14.5, -6.8])
            e.bone(f"brazo_{lado}", [4.4 * s, 6.8, -2], "cuerpo")
            e.redonda(f"brazo_{lado}", [lx(s, 3.6, 3.2), 4.4, -3.8], [3.2, 4.0, 3.6], pata(0.0, 9.0), r=0.6, g=0.4, lados="e" if s > 0 else "w")
            e.caja(f"brazo_{lado}", [lx(s, 3.9, 2.6), 1.4, -3.4], [2.6, 3.2, 2.6], pata(0.0, 8.0))
            e.caja(f"brazo_{lado}", [lx(s, 3.6, 3.2), 0.0, -4.9], [3.2, 1.5, 4.2], pata(0.0, 7.0, dedos=True))
            e.bone(f"pie_{lado}", [4.3 * s, 7.2, 5.6], "cuerpo")
            e.redonda(f"pie_{lado}", [lx(s, 3.2, 3.6), 3.4, 3.6], [3.6, 5.4, 4.8], pata(0.0, 10.0), r=0.7, g=0.5, lados="e" if s > 0 else "w")
            e.caja(f"pie_{lado}", [lx(s, 3.6, 2.8), 1.3, 5.6], [2.8, 2.4, 2.8], pata(0.0, 8.0))
            e.caja(f"pie_{lado}", [lx(s, 3.3, 3.4), 0.0, 3.2], [3.4, 1.5, 5.2], pata(0.0, 7.0, dedos=True))
            for j in range(3):  # garras
                e.caja(f"brazo_{lado}", [lx(s, 3.75 + j * 1.1, 0.7), 0.0, -5.6], [0.7, 0.8, 0.8], marfil)
                e.caja(f"pie_{lado}", [lx(s, 3.5 + j * 1.15, 0.7), 0.0, 2.5], [0.7, 0.8, 0.8], marfil)
        e.bone("objeto", [0, 13.2, -17.6], "cabeza")  # lo lleva en el hocico
        abajo = lambda p: p.cara == "down"  # noqa: E731
        tr = cola([0, 7.3, 8.4], [("cola", 4.8, 3.7, 3, piel(4.5, 9.6, abajo)), ("cola", 4.4, 2.9, 9, piel(4.5, 9.2, abajo)),
                                  ("cola2", 4.2, 2.2, 17, piel(4.5, 8.8, abajo)), ("cola2", 3.4, 1.5, 28, piel(4.5, 8.4))], "cuerpo")
        K = {"h": "cabeza", "k": 1.45, "top": 19.9, "zc": -7.9, "zf": -11.6, "zb": -4.2, "hw": 4.0, "oreja": (3.2, 19.3, -6.4),
             "mejilla": (4.5, 16.4, -7.0),
             "lomo": [("cuello", 13.5, -3.3, 0.8), ("cuerpo", 11.9, -1.8, 1.0), ("cuerpo", 11.9, 0.9, 1.1), ("cuerpo", 11.1, 4.2, 1.0),
                      ("cuerpo", 11.1, 6.6, 0.85)] + [(b, (a[1] + f[1]) / 2 + g / 2 - 0.1, (a[2] + f[2]) / 2, 0.75 - 0.12 * i)
                                                      for i, (a, f, b, g) in enumerate(tr[:3])],
             "punta": tr[-1][1], "hombro": (4.3, 8.6, 5.0), "vuelo": (4.6, 11.4, 0.4), "y_cabeza": (HY0, HY1), "frente": 18.2,
             "collar": (9.6, -5.2, 3.4)}

    # ------------------------------------------------------------------ huesos de los adornos (iguales en todas las edades)
    h, k, top, zc, zf, zb, hw = K["h"], K["k"], K["top"], K["zc"], K["zf"], K["zb"], K["hw"]
    ox, oy, oz = K["mejilla"] if elemento == "agua" else K["oreja"]
    px, py, pz = K["punta"]
    hx, hy, hz = K["hombro"]
    vx, vy, vz = K["vuelo"]
    for s, lado in lados:
        e.bone(f"oreja_{lado}", [ox * s, oy, oz], h)
        e.bone(f"ala_{lado}", [hx * s, hy, hz], "cuerpo")
        e.bone(f"vuelo_{lado}", [vx * s, vy, vz], "cuerpo")
    e.bone("cresta", [0, top, zc], h)
    e.bone("cresta2", [0, top + 1.5 * k, zc], "cresta")
    e.bone("halo", [0, top + 3.4 * k, zc], h)
    e.bone("punta", [px, py, pz], "cola2")
    e.bone("lomo_cuerpo", [0, 9, 0], "cuerpo")
    e.bone("lomo_cuello", [0, 12, -4], "cuello")
    e.bone("lomo_cola", [0, 8, 10], "cola")
    e.bone("lomo_cola2", [0, 8, 18], "cola2")
    lomo = [("lomo_" + b, y, z, kk * k) for b, y, z, kk in K["lomo"]]

    def orejas(fn_de, w, a, abre=18, atras=0, borde=0.3, girar=False, gy=0.0):
        """Dos orejas (láminas que miran al frente), abiertas hacia afuera `abre` grados y echadas hacia atrás `atras`."""
        for s, lado in lados:
            e.lamina(f"oreja_{lado}", [ox * s - w / 2, oy - 0.25 + gy, oz], [w, a, 0], silueta(fn_de, borde, inv=s < 0, girar=girar),
                     rotation=[ATRAS * atras, 0, AFUERA * abre * s], pivot=[ox * s, oy, oz])

    def orejas_arte(colores, abre=20, atras=0, gira=24, filas=None):
        """Dos orejas dibujadas píxel por píxel (OREJA), abiertas hacia afuera y un poco giradas para que se vean de lado."""
        filas = filas or OREJA[elemento]
        w, a = len(filas[0]) / 2, len(filas) / 2
        for s, lado in lados:
            e.lamina(f"oreja_{lado}", [ox * s - w / 2, oy - 0.3, oz], [w, a, 0], arte(filas, colores, espejo=s < 0),
                     rotation=[ATRAS * atras, GIRA * gira * s, AFUERA * abre * s], pivot=[ox * s, oy, oz])

    def alas(fmt, raiz, w, a, fn, ancla=0.5, sube=0, barre=16, barre2=36, doblez=0.42, borde=0.3):
        """Un par de alas, cada una en dos paños con un doblez: el de adentro barrido `barre` grados hacia atrás y el de afuera
        `barre2` más (así el ala tiene cuerpo y nunca queda toda de canto). ancla: a qué altura de la lámina queda la raíz.
        sube: grados hacia arriba."""
        x, y, z = raiz
        b1, g = math.radians(barre), math.radians(sube)
        for s, lado in lados:
            w1, w2 = w * doblez, w * (1 - doblez)
            dentro = lambda u, v: fn(u * doblez, v)  # noqa: E731
            fuera = lambda u, v: fn(doblez + u * (1 - doblez), v)  # noqa: E731
            e.lamina(fmt.format(lado), [lx(s, x, w1), y - a * ancla, z], [w1, a, 0], silueta(dentro, borde, inv=s < 0),
                     rotation=[0, GIRA * barre * s, -AFUERA * sube * s], pivot=[x * s, y, z])
            # dónde quedó la orilla del primer paño: ahí empieza el segundo
            largo = w1 - 0.15
            fx, fy, fz = x + largo * math.cos(b1) * math.cos(g), y + SUBE_Y * largo * math.cos(b1) * math.sin(g), z + largo * math.sin(b1)
            e.lamina(fmt.format(lado), [lx(s, fx, w2), fy - a * ancla, fz], [w2, a, 0], silueta(fuera, borde, inv=s < 0),
                     rotation=[0, GIRA * (barre + barre2) * s, -AFUERA * sube * s], pivot=[fx * s, fy, fz])

    def alitas(colores):
        """Las alitas del bebé, dibujadas píxel por píxel."""
        for s, lado in lados:
            e.lamina(f"ala_{lado}", [lx(s, hx, 3.5), hy - 1.6, hz], [3.5, 3.0, 0], arte(ALITA[elemento], colores, espejo=s < 0),
                     rotation=[0, GIRA * 22 * s, -AFUERA * 14 * s], pivot=[hx * s, hy, hz])

    def rama(hueso, base, largo, grosor, ang, pint, eje="z"):
        """Una rama o tramo de cuerno que sale de `base` inclinada `ang` grados (hacia +x si eje = "z"; hacia atrás si eje = "x").
        Devuelve dónde quedó la punta."""
        bx, by, bz = base
        rot = [0, 0, AFUERA * ang] if eje == "z" else [ATRAS * ang, 0, 0]
        e.caja(hueso, [bx - grosor / 2, by, bz - grosor / 2], [grosor, largo, grosor], pint, rotation=rot, pivot=[bx, by, bz])
        r = math.radians(ang)
        if eje == "z":
            return [bx + largo * math.sin(r), by + largo * math.cos(r), bz]
        return [bx, by + largo * math.cos(r), bz + largo * math.sin(r)]

    # ------------------------------------------------------------------ lo propio de cada elemento
    if elemento == "fuego":
        rojo, naranja, amarillo, claro = (238, 66, 20), (255, 140, 30), (255, 206, 70), (255, 246, 190)
        flama = f_flama(rojo, naranja, amarillo)
        flamita = f_flama(naranja, amarillo, claro, lenguas=((0.5, 0.44, 1.0, 0.13),))
        orejas_arte({"o": mix(cuerpo_c, oscuro, 0.55), "c": cuerpo_c, "d": mix(panza_c, rubor, 0.35)}, abre=26)
        cruz("cresta", 0, top - 0.4, zc, 4.0 * k, 4.2 * k, flama, borde=None)       # melena de fuego
        cruz("cresta2", 0, top + 1.0 * k, zc, 2.2 * k, 3.2 * k, flamita, borde=None)
        marfil_c, marfil_p = (236, 214, 176), (255, 250, 232)
        if joven:
            for s, lado in lados:
                p1 = rama(h, [2.0 * s, top - 0.6, zc + 1.3], 1.5, 0.9, 40, cuerno(mix(oscuro, (70, 40, 34), 0.5), marfil_c, eje="y"), eje="x")
                rama(h, [p1[0], p1[1] - 0.2, p1[2] - 0.1], 1.2, 0.6, 12, cuerno(marfil_c, marfil_p, eje="y"), eje="x")
        if adulto:
            for s, lado in lados:
                p1 = rama(h, [2.7 * s, top - 1.0, zc + 0.4], 3.6, 1.5, 58, cuerno(mix(oscuro, (70, 40, 34), 0.5), marfil_c, eje="y"), eje="x")
                p2 = rama(h, [p1[0], p1[1] - 0.35, p1[2] - 0.3], 3.0, 1.1, 30, cuerno(marfil_c, marfil_p, eje="y"), eje="x")
                rama(h, [p2[0], p2[1] - 0.25, p2[2] - 0.15], 1.8, 0.7, 6, cuerno(marfil_p, BLANCO, eje="y"), eje="x")
        for b, y, z, kk in lomo:
            lam_yz(b, 0, y - 0.35, z - 1.1 * kk, 2.2 * kk, 3.0 * kk, silueta(flamita, None))
        cruz("punta", 0, py - 1.4 * k, pz + 0.9 * k, 3.6 * k, 4.6 * k, flama, borde=None)
        lam_yz("punta", 0, py - 0.9 * k, pz - 0.1, 2.0 * k, 2.6 * k, silueta(flamita, None))
        dedo = mix(oscuro, rojo, 0.35)
        if bebe:
            alitas({"d": fijo(dedo), "m": fijo(naranja), "l": fijo(amarillo)})
        elif joven:
            alas("ala_{}", (hx, hy, hz), 6.8, 5.4, f_ala_dragon(dedo, naranja, amarillo, brilla=True), ancla=0.62, sube=12)
        else:
            alas("vuelo_{}", (vx, vy, vz), 17, 12.5, f_ala_dragon(dedo, rojo, amarillo, brilla=True), ancla=0.66, sube=8)
    elif elemento == "agua":
        rosa, rosa2 = (255, 128, 186), (255, 208, 230)
        linea = mix(acento, oscuro, 0.3)
        br = [".c.c.c.c", "cccccccd", ".c.c.c.c"] if adulto else BRANQUIA
        for s, lado in lados:  # tres branquias de ajolote por lado
            for ang, dy in ((36, 0.9), (0, 0.0), (-36, -0.9)):
                w_, a_ = len(br[0]) / 2, 1.5
                e.lamina(f"oreja_{lado}", [lx(s, ox - 0.4, w_), oy + dy - a_ / 2, oz], [w_, a_, 0],
                         arte(br, {"c": fijo(rosa), "d": fijo(rosa2)}, espejo=s < 0), rotation=[0, GIRA * 18 * s, -AFUERA * ang * s],
                         pivot=[(ox - 0.4) * s, oy + dy, oz])
        gota = lambda p: fijo(mix(acento, BLANCO, clamp(p.iy / max(1, p.ny - 1) * 0.8 + (0.3 if p.cara == "up" else 0))))  # noqa: E731
        if bebe:
            e.caja("cresta", [-0.3, top - 0.2, zc - 0.3], [0.6, 1.4, 0.6], liso(acento, brilla=True))
            e.redonda("cresta2", [-0.9, top + 1.0, zc - 0.9], [1.8, 1.5, 1.8], gota, r=0.4, g=0.35, lados="udnsew")
            e.caja("cresta2", [-0.4, top + 2.85, zc - 0.4], [0.8, 0.6, 0.8], lambda p: fijo(BLANCO))
            lam_yz("lomo_cuerpo", 0, 9.0, 0.6, 3.0, 1.8, silueta(f_cresta(acento, brillo, linea, picos=3)))
        else:
            lam_yz("cresta", 0, top - 0.5, zf + 1.6, (zb - zf) - 0.8, 2.6 * k, silueta(f_cresta(acento, brillo, linea, picos=4)))
            e.redonda("cresta2", [-0.8, top + 0.3, zf + 0.4], [1.6, 1.4, 1.6], gota, r=0.35, g=0.3, lados="udnsew")
            z0, z1 = K["lomo"][0][2] - 1.2, [z for b, y, z, kk in K["lomo"] if b == "cuerpo"][-1] + 1.6
            if adulto:
                z0 = -3.4
            lam_yz("lomo_cuerpo", 0, [y for b, y, z, kk in K["lomo"] if b == "cuerpo"][-1] - 0.3, z0, z1 - z0, 2.4 * k,
                   silueta(f_cresta(acento, brillo, linea, picos=6 if adulto else 4)))
            if adulto:
                lam_yz("lomo_cola", 0, 8.6, 8.6, 8.2, 2.2, silueta(f_cresta(acento, brillo, linea, picos=5, alto0=0.4)))
        d_, a_ = (3.2, 4.2) if bebe else (4.6, 5.8) if joven else (7.0, 9.0)
        lam_yz("punta", 0, py - a_ / 2, pz - 0.4, d_, a_, silueta(f_cola_pez(acento, brillo, linea)))
        if bebe:
            alitas({"d": fijo(linea), "m": fijo(acento), "l": fijo(brillo)})
        elif joven:
            alas("ala_{}", (hx, hy - 0.6, hz), 4.8, 4.8, f_aleta(acento, brillo, linea, n=4), ancla=0.5, sube=10)
        else:
            # alas de dragón marino: brazo y dedos con la tela entre ellos
            alas("vuelo_{}", (vx, vy, vz), 16.5, 12.5, f_ala_dragon(mix(linea, oscuro, 0.3), mix(acento, cuerpo_c, 0.35), brillo, brilla=True), ancla=0.66, sube=8)
            alas("ala_{}", (hx, hy - 1.2, hz), 4.8, 4.2, f_aleta(acento, brillo, linea, n=4), ancla=0.5, sube=-25)
    elif elemento == "tierra":
        verde, verde2, nervio = acento, (158, 224, 114), mix(acento, oscuro, 0.55)
        madera = cuerno((112, 78, 42), (176, 136, 84), eje="y")
        hoja = f_hoja(verde, verde2, nervio)
        orejas_arte({"o": nervio, "v": verde, "n": verde2}, abre=42)
        # el brote de la cabeza: un tallito con dos hojas (y de adulto, una flor)
        alto_t = 1.6 * k
        e.caja("cresta", [-0.35, top - 0.2, zc - 0.35], [0.7, alto_t + 0.2, 0.7], liso((104, 160, 66)))
        for s, lado in lados:
            w_, a_ = 3.0 * k, 1.9 * k
            e.lamina("cresta2", [lx(s, 0.0, w_), top + alto_t - a_ / 2, zc], [w_, a_, 0], silueta(hoja, 0.3, inv=s < 0),
                     rotation=[0, 0, -AFUERA * 28 * s], pivot=[0, top + alto_t, zc])
        if joven:
            e.redonda("cresta2", [-0.6, top + alto_t, zc - 0.6], [1.2, 1.1, 1.2], liso(brillo, (255, 206, 226)), r=0.3, g=0.3, lados="u")
            for s, lado in lados:
                rama(h, [2.2 * s, top - 0.6, zc + 1.2], 1.8, 0.8, 24 * s, madera)
        if adulto:
            lam_xz("cresta2", -2.6, top + alto_t + 0.5, zc - 2.6, 5.2, 5.2, silueta(f_flor(brillo, (255, 214, 232), (255, 214, 90)), 0.25))
            e.caja("cresta2", [-0.7, top + alto_t + 0.2, zc - 0.7], [1.4, 0.9, 1.4], liso((255, 206, 80), (255, 236, 150)))
            for s, lado in lados:  # astas de rama con hojitas
                p1 = rama(h, [2.6 * s, top - 0.8, zc + 1.4], 4.0, 0.9, 24 * s, madera)
                rama(h, [p1[0], p1[1] - 0.2, p1[2]], 2.4, 0.7, 62 * s, madera)
                p3 = rama(h, [p1[0], p1[1] - 0.3, p1[2]], 2.6, 0.7, -8 * s, madera)
                rama(h, [2.6 * s + 0.9 * s, top + 1.0, zc + 1.4], 1.8, 0.6, 70 * s, madera)
                e.lamina(h, [lx(s, abs(p3[0]) - 0.3, 2.4), p3[1] - 0.2, p3[2]], [2.4, 1.5, 0], silueta(hoja, 0.3, inv=s < 0))
                e.lamina(h, [lx(s, abs(p1[0]) + 1.6, 2.2), p1[1] + 0.6, p1[2]], [2.2, 1.4, 0], silueta(hoja, 0.3, inv=s < 0))
        for i, (b, y, z, kk) in enumerate(lomo):  # mechones de musgo y un honguito
            lam_yz(b, 0, y - 0.2, z - 1.1 * kk, 2.2 * kk, 1.7 * kk, silueta(f_pasto(mix(verde, oscuro, 0.2), verde2), 0.25))
            lam_xy(b, -1.1 * kk, y - 0.2, z, 2.2 * kk, 1.5 * kk, silueta(f_pasto(mix(verde, oscuro, 0.2), verde2, n=3), 0.25))
        if not bebe:
            b, y, z, kk = lomo[1]
            xh = 2.0 if joven else 2.6
            e.caja("cuerpo", [xh - 0.4, y - 0.5, z + 1.0], [0.8, 1.4, 0.8], liso((246, 238, 214)))
            e.redonda("cuerpo", [xh - 1.1, y + 0.9, z + 0.3], [2.2, 0.8, 2.2],
                      lambda p: BLANCO if azar(*tex(p), 3) < 0.16 else (226, 70, 60), r=0.5, g=0.4, lados="u")
        w_, d_ = (2.8, 3.8) if bebe else (3.4, 4.6) if joven else (4.4, 6.0)
        for s, lado in lados:  # dos hojas en «V» (así se ven también de lado)
            lam_xz("punta", lx(s, -0.3, w_), py, pz - 0.3, w_, d_, silueta(hoja, 0.3, girar=True), rot=[0, GIRA * 16 * s, -AFUERA * 30 * s],
                   piv=[0, py, pz])
        if adulto:
            lam_yz("punta", 0, py - 0.4, pz - 0.3, 6.5, 3.4, silueta(hoja, 0.3))
        if bebe:
            alas("ala_{}", (hx, hy, hz), 3.2, 2.0, hoja, ancla=0.5, sube=18)
        elif joven:
            alas("ala_{}", (hx, hy, hz), 5.4, 3.2, hoja, ancla=0.5, sube=26)
            alas("ala_{}", (hx, hy - 0.6, hz + 0.3), 4.0, 2.6, f_hoja(mix(verde, oscuro, 0.15), verde2, nervio), ancla=0.5, sube=-14)
        else:
            alas("vuelo_{}", (vx, vy, vz), 15.5, 9.5, f_hoja(verde, verde2, nervio, muescas=0.32), ancla=0.5, sube=22)
            alas("vuelo_{}", (vx, vy - 1.0, vz + 0.4), 11, 6.5, f_hoja(mix(verde, oscuro, 0.18), verde2, nervio, muescas=0.25), ancla=0.5, sube=-16)
    elif elemento == "aire":
        nube_c, nube_s = (252, 253, 255), (200, 214, 250)

        def nube(hueso, cx, cy, cz, r):
            """Un copo de nube: una bolita redondeada, blanca arriba y azulada abajo."""
            def pint(p):
                t = clamp((p.y - (cy - r)) / (2 * r))
                return mix(nube_s, nube_c, clamp(t * 1.6))
            # tres cajas cruzadas: una bolita sin escalones a la vista
            e.caja(hueso, [cx - r, cy - 0.55 * r, cz - 0.6 * r], [2 * r, 1.1 * r, 1.2 * r], pint)
            e.caja(hueso, [cx - 0.6 * r, cy - 0.55 * r, cz - r], [1.2 * r, 1.1 * r, 2 * r], pint)
            e.caja(hueso, [cx - 0.72 * r, cy - 0.85 * r, cz - 0.72 * r], [1.44 * r, 1.7 * r, 1.44 * r], pint)

        pluma = f_pluma(nube_c, acento, mix(acento, oscuro, 0.4))
        orejas_arte({"c": nube_c, "d": acento}, abre=28, atras=12)
        nube("cresta", 0, top + 0.5 * k, zc + 0.2, 1.5 * k)
        for s, lado in lados:
            nube("cresta", 1.6 * k * s, top + 0.2 * k, zc + 0.4, 1.0 * k)
        nube("cresta2", 0, top + 1.9 * k, zc - 0.5 * k, 0.85 * k)
        if not bebe:
            cy, cz, cr = K["collar"]
            for ang in (0, 60, 120, 180, 240, 300):  # collar de nube
                r_ = math.radians(ang)
                nube("cuello", math.sin(r_) * cr, cy + math.cos(r_) * cr * 0.8 - 0.2, cz + 0.4 * math.cos(r_), 0.85 * k)
        for b, y, z, kk in lomo:
            nube(b, 0, y + 0.25 * kk, z, 0.8 * kk)  # copitos de nube en el lomo
        nube("punta", 0, py + 0.2, pz + 1.0 * k, 1.35 * k)
        nube("punta", 0, py + 1.3 * k, pz + 2.4 * k, 0.95 * k)
        if adulto:
            nube("punta", 0, py + 2.5 * k, pz + 3.0 * k, 0.6 * k)
        linea = mix(acento, oscuro, 0.35)
        if bebe:
            alitas({"d": linea, "m": nube_c, "l": acento})
        elif joven:
            for s, lado in lados:  # alas de plumas dibujadas a mano
                e.lamina(f"ala_{lado}", [lx(s, hx, 7.0), hy - 3.6, hz], [7.0, 5.5, 0],
                         arte(ALA_PLUMA, {"w": nube_c, "l": linea, "s": mix(nube_c, acento, 0.6)}, espejo=s < 0),
                         rotation=[0, GIRA * 20 * s, -AFUERA * 12 * s], pivot=[hx * s, hy, hz])
        else:
            alas("vuelo_{}", (vx, vy, vz), 17.5, 13, f_ala_pluma(nube_c, mix(nube_c, acento, 0.45), acento, linea, n=8), ancla=0.64, sube=8)
    elif elemento == "luz":
        oro, oro2 = (255, 200, 60), (255, 244, 180)
        estrella = f_estrella(oro, (255, 252, 230))
        orejas_arte({"o": mix(cuerpo_c, oscuro, 0.5), "c": cuerpo_c, "d": mix(panza_c, rubor, 0.3), "b": fijo(BLANCO)}, abre=18)
        alto_t = 1.2 * k if bebe else 2.4 * k
        e.caja("cresta", [-0.4, top - 0.3, zc - 0.4], [0.8, alto_t + 0.4, 0.8], cuerno(oro, oro2, eje="y"))
        if adulto:
            e.caja("cresta", [-0.65, top - 0.3, zc - 0.65], [1.3, 1.2, 1.3], cuerno(mix(oro, oscuro, 0.3), oro, eje="y"))
        def lucero(hueso, cx, cy, cz, r):
            """Una estrella con cuerpo: un corazón blanco y seis rayos (los de arriba y abajo, más largos)."""
            n = r * 0.34
            e.caja(hueso, [cx - n, cy - n, cz - n], [2 * n, 2 * n, 2 * n], lambda p: fijo((255, 252, 230)))
            for eje, sg in ((0, 1), (0, -1), (1, 1), (1, -1), (2, 1), (2, -1)):
                largo = r * (1.0 if eje == 1 else 0.74) - n
                for g, desde, tramo, col in ((n * 0.62, n, largo * 0.62, oro2), (n * 0.34, n + largo * 0.62, largo * 0.38, oro)):
                    o = [cx - g, cy - g, cz - g]
                    t = [2 * g, 2 * g, 2 * g]
                    o[eje] = [cx, cy, cz][eje] + (desde if sg > 0 else -(desde + tramo))
                    t[eje] = tramo
                    e.caja(hueso, o, t, lambda p, c=col: fijo(c))

        est = ESTRELLA if bebe else ESTRELLA_G
        t_ = 3.6 if bebe else 4.4 if joven else 5.6
        col_e = {"b": fijo(oro), "w": fijo((255, 252, 230))}
        lucero("cresta2", 0, top + alto_t + t_ * 0.36, zc, t_ / 2)
        if not bebe:
            r_ = 3.6 if joven else 4.6
            yh = top + alto_t + t_ * 0.95
            lam_xz("halo", -r_, yh, zc - r_, 2 * r_, 2 * r_, silueta(f_aro(oro, (255, 252, 230)), 0.2), rot=[12, 0, 0], piv=[0, yh, zc])
            lam_xz("halo", -r_ * 0.8, yh + 0.5, zc - r_ * 0.8, 1.6 * r_, 1.6 * r_, silueta(f_aro(oro2, BLANCO, dentro=0.8), None), rot=[-10, 0, 8],
                   piv=[0, yh, zc])
            for ang in (0, 90, 180, 270):
                a_ = math.radians(ang + 45)
                e.caja("halo", [math.cos(a_) * r_ * 0.9 - 0.4, yh - 0.1, math.sin(a_) * r_ * 0.9 + zc - 0.4], [0.8, 0.8, 0.8], lambda p: fijo(BLANCO))
        for b, y, z, kk in lomo:
            lam_yz(b, 0, y - 0.15, z - 0.9 * kk, 1.8 * kk, 2.1 * kk, silueta(f_destello(oro, (255, 252, 230)), 0.2))
        lucero("punta", 0, py + 0.3, pz + t_ * 0.3, t_ * 0.42)
        lam_yz("punta", 0, py + 0.3 - len(est) / 4, pz + t_ * 0.3 - len(est) / 4, len(est) / 2, len(est) / 2, arte(est, col_e))
        vena = mix(oro, oscuro, 0.25)
        if bebe:
            alitas({"d": fijo(vena), "m": fijo(oro), "l": fijo(oro2)})
        elif joven:
            alas("ala_{}", (hx, hy, hz), 6.2, 6.6, f_ala_hada(oro, oro2, vena, BLANCO), ancla=0.46, sube=8)
        else:
            alas("vuelo_{}", (vx, vy, vz), 15.5, 15, f_ala_hada(oro, oro2, vena, BLANCO), ancla=0.46, sube=10)
    else:  # sombra
        morado, lila = acento, brillo
        piel_o = mix(cuerpo_c, oscuro, 0.35)
        orejas_arte({"o": mix(oscuro, NEGRO, 0.3), "c": piel_o, "d": mix(rubor, acento, 0.55)}, abre=24)
        cruz("cresta", 0, top - 0.3, zc, 2.4 * k, 3.4 * k, f_voluta(morado, lila))
        hueso_c = cuerno(mix(oscuro, NEGRO, 0.3), lila, eje="y")
        if bebe:
            for s, lado in lados:
                rama(h, [1.4 * s, top - 0.5, zc - 1.2], 1.1, 0.7, 12 * s, cuerno(mix(oscuro, NEGRO, 0.3), morado, eje="y"))
        elif joven:
            for s, lado in lados:
                p1 = rama(h, [2.0 * s, top - 0.6, zc - 0.6], 1.8, 1.0, 26 * s, hueso_c)
                rama(h, [p1[0], p1[1] - 0.2, p1[2]], 1.4, 0.7, -6 * s, cuerno(mix(morado, oscuro, 0.3), lila, eje="y"))
        else:
            for s, lado in lados:
                p1 = rama(h, [2.4 * s, top - 0.9, zc - 0.4], 2.8, 1.4, 34 * s, hueso_c)
                p2 = rama(h, [p1[0], p1[1] - 0.3, p1[2]], 2.4, 1.1, 4 * s, cuerno(mix(oscuro, morado, 0.4), morado, eje="y"))
                rama(h, [p2[0], p2[1] - 0.2, p2[2]], 1.8, 0.7, -22 * s, cuerno(morado, lila, eje="y"))
            e.redonda("halo", [-1.1, top + 5.6, zc - 1.1], [2.2, 2.2, 2.2], lambda p: fijo(mix(morado, lila, p.iy / max(1, p.ny - 1))), r=0.5,
                      g=0.4, lados="udnsew")
        if bebe:
            lam_yz("lomo_cuerpo", 0, 9.0, 0.8, 2.6, 1.3, silueta(f_sierra(piel_o, morado, dientes=2)))
        else:
            cu = [(y, z) for b, y, z, kk in K["lomo"] if b == "cuerpo"]
            z0, z1 = (cu[0][1] - 1.2, cu[-1][1] + 1.4) if joven else (-3.6, 8.4)
            lam_yz("lomo_cuerpo", 0, cu[-1][0] - 0.25, z0, z1 - z0, 1.9 * k, silueta(f_sierra(piel_o, morado, dientes=4 if joven else 6, cae=0.3)))
            if adulto:
                lam_yz("lomo_cola", 0, 8.6, 9.0, 8.0, 1.9, silueta(f_sierra(piel_o, morado, dientes=5, cae=0.5)))
        d_, a_ = (3.4, 2.8) if bebe else (4.4, 3.6) if joven else (6.0, 5.0)
        lam_yz("punta", 0, py - a_ / 2, pz - 0.3, d_, a_, silueta(f_pica(piel_o, lila)))
        dedo = mix(oscuro, NEGRO, 0.2)
        if bebe:
            alitas({"d": dedo, "m": mix(morado, oscuro, 0.3), "l": morado})
        elif joven:
            alas("ala_{}", (hx, hy, hz), 7.0, 5.6, f_ala_dragon(dedo, mix(morado, oscuro, 0.45), morado), ancla=0.62, sube=12)
        else:
            alas("vuelo_{}", (vx, vy, vz), 17.5, 12.5, f_ala_dragon(dedo, mix(morado, oscuro, 0.5), mix(morado, lila, 0.4)), ancla=0.66, sube=8)
    if adulto:
        # la corona del adulto: seis gemas que giran sobre su cabeza
        for j in range(6):
            a_ = j * math.pi / 3
            x, z = math.cos(a_) * 6.4, math.sin(a_) * 6.4 + zc
            y = top + 1.6 + (j % 2) * 0.9
            cruz("halo", x, y, z, 1.8, 2.4, f_destello(mix(acento, brillo, 0.3), BLANCO), borde=None)
    nombre = f"spiritling_{elemento}_{forma}"
    geo = os.path.join(A, "geo", nombre + ".geo.json")
    g, tam = e.build(geo, os.path.join(A, "textures", "entity", nombre + ".png"))
    # Lo que resplandece va en "axelis_luz": sólido y con su color de día, y con luz propia de noche.
    fuerza = 0.6 if elemento == "fuego" else 0.3 if elemento == "sombra" else 0.4
    luces = [b for b in LUCES if not (elemento in ("tierra", "aire") and b.startswith("lomo"))]
    if elemento == "agua":
        luces += ["oreja_r", "oreja_l"]
    g["axelis_luz"] = [{"bone": b, "fuerza": fuerza} for b in luces]
    with open(geo, "w") as f:
        json.dump({"format_version": "1.12.0", "minecraft:geometry": [g]}, f)
    return tam


def animaciones():
    an = []
    # flotar quieto: sube y baja, respira, parpadea, mueve cresta y cola
    L = 3.0
    a = Anim("idle", L, True)
    a.pos("flota", cyc([[0, 0, 0], [0, 1.2, 0]], L))
    a.rot("cuerpo", cyc([[2, 0, 0], [-2, 0, 2], [2, 0, 0], [-2, 0, -2]], L))
    a.scale("cuerpo", cyc([[1, 1, 1], [1.03, 0.97, 1.03]], L / 2))
    a.rot("cresta2", cyc([[0, 0, -8], [0, 0, 8]], L / 2)).rot("cresta", cyc([[4, 0, 0], [-4, 0, 0]], L))
    a.rot("cola", cyc([[0, -14, 0], [0, 14, 0]], L / 2)).rot("cola2", cyc([[0, -12, 0], [0, 12, 0]], L / 2, 0.2))
    a.rot("brazo_r", cyc([[0, 0, 8], [0, 0, -4]], L)).rot("brazo_l", cyc([[0, 0, -8], [0, 0, 4]], L))
    a.rot("pie_r", cyc([[10, 0, 0], [-6, 0, 0]], L)).rot("pie_l", cyc([[-6, 0, 0], [10, 0, 0]], L))
    a.rot("ala_r", cyc([[0, 20, 0], [0, -25, 0]], 0.5)).rot("ala_l", cyc([[0, -20, 0], [0, 25, 0]], 0.5))
    a.rot("halo", {0: [0, 0, 0], L: [0, 360, 0]})
    a.rot("vuelo_r", cyc([[0, 8, 22], [0, -4, -26]], L / 2)).rot("vuelo_l", cyc([[0, -8, -22], [0, 4, 26]], L / 2))
    a.rot("cuello", cyc([[3, 0, 0], [-3, 0, 0]], L)).rot("cabeza", cyc([[0, -9, 0], [2, 0, 0], [0, 9, 0], [2, 0, 0]], L * 2))
    # las orejas se sacuden de vez en cuando y la punta de la cola se menea
    a.rot("oreja_r", {0: [0, 0, 0], 1.2: [0, 0, 0], 1.3: ([-10, 0, 10], S), 1.42: ([0, 0, -4], S), 1.55: ([0, 0, 0], S), L: [0, 0, 0]})
    a.rot("oreja_l", {0: [0, 0, 0], 1.9: [0, 0, 0], 2.0: ([-10, 0, -10], S), 2.12: ([0, 0, 4], S), 2.25: ([0, 0, 0], S), L: [0, 0, 0]})
    a.rot("punta", cyc([[0, -12, 0], [0, 12, 0]], L / 2, 0.4))
    for lado in ("r", "l"):
        a.scale(f"ojo_{lado}", {0: [1, 1, 1], 2.5: [1, 1, 1], 2.58: ([1, 0.1, 1], S), 2.7: ([1, 1, 1], S), L: [1, 1, 1]})
    an.append(a)
    # avanzar: inclinado hacia adelante, patitas colgando hacia atrás
    L = 0.8
    a = Anim("walk", L, True)
    a.pos("flota", cyc([[0, 0.3, 0], [0, 0.9, 0]], L))
    a.rot("cuerpo", cyc([[14, 0, -3], [11, 0, 3]], L))
    a.rot("cola", cyc([[-20, -18, 0], [-20, 18, 0]], L)).rot("cola2", cyc([[0, -16, 0], [0, 16, 0]], L, 0.2))
    a.rot("brazo_r", [30, 0, 12]).rot("brazo_l", [30, 0, -12])
    a.rot("pie_r", cyc([[35, 0, 0], [20, 0, 0]], L)).rot("pie_l", cyc([[20, 0, 0], [35, 0, 0]], L))
    a.rot("cresta", [-18, 0, 0]).rot("cresta2", cyc([[-10, 0, -6], [-10, 0, 6]], L))
    a.rot("ala_r", cyc([[0, 30, 0], [0, -35, 0]], 0.25)).rot("ala_l", cyc([[0, -30, 0], [0, 35, 0]], 0.25))
    a.rot("vuelo_r", cyc([[0, 14, 30], [0, 0, -34]], L / 2)).rot("vuelo_l", cyc([[0, -14, -30], [0, 0, 34]], L / 2))
    a.rot("cuello", [-10, 0, 0]).rot("cabeza", [-6, 0, 0])
    a.rot("oreja_r", [-18, 0, 0]).rot("oreja_l", [-18, 0, 0]).rot("punta", cyc([[0, -14, 0], [0, 14, 0]], L, 0.4))
    an.append(a)
    a = Anim("run", L, True)
    a.bones = {k: dict(v) for k, v in an[-1].bones.items()}
    an.append(a)
    # contento: brinco con vuelta
    L = 1.2
    a = Anim("happy", L)
    a.pos("flota", {0: [0, 0, 0], 0.25: ([0, -1, 0], S), 0.55: ([0, 5, 0], "easeOutQuad"), 0.9: ([0, 0, 0], "easeInQuad"), L: [0, 0.6, 0]})
    a.rot("flota", {0: [0, 0, 0], 0.25: [0, 0, 0], 0.9: ([0, 360, 0], S), L: [0, 360, 0]})
    a.scale("cuerpo", {0: [1, 1, 1], 0.25: ([1.15, 0.8, 1.15], S), 0.5: ([0.9, 1.15, 0.9], S), 0.95: ([1.1, 0.9, 1.1], S), L: [1, 1, 1]})
    a.rot("brazo_r", {0: [0, 0, 0], 0.4: ([0, 0, 110], S), 1.0: ([0, 0, 110], S), L: [0, 0, 0]})
    a.rot("brazo_l", {0: [0, 0, 0], 0.4: ([0, 0, -110], S), 1.0: ([0, 0, -110], S), L: [0, 0, 0]})
    a.rot("mandibula", {0: [0, 0, 0], 0.4: ([20, 0, 0], S), 0.95: ([20, 0, 0], S), L: [0, 0, 0]})
    an.append(a)
    # truco: se encoge, se estira con los brazos arriba y suelta su poder
    L = 1.3
    a = Anim("truco", L)
    a.scale("cuerpo", {0: [1, 1, 1], 0.35: ([1.25, 0.7, 1.25], S), 0.55: ([0.85, 1.3, 0.85], "easeOutBack"), 0.95: ([1.05, 0.95, 1.05], S), L: [1, 1, 1]})
    a.pos("flota", {0: [0, 0, 0], 0.35: ([0, -1.5, 0], S), 0.55: ([0, 3, 0], "easeOutBack"), L: ([0, 0.5, 0], S)})
    a.rot("brazo_r", {0: [0, 0, 0], 0.35: ([40, 0, 20], S), 0.55: ([0, 0, 140], "easeOutBack"), 1.0: ([0, 0, 140], S), L: [0, 0, 0]})
    a.rot("brazo_l", {0: [0, 0, 0], 0.35: ([40, 0, -20], S), 0.55: ([0, 0, -140], "easeOutBack"), 1.0: ([0, 0, -140], S), L: [0, 0, 0]})
    a.scale("cresta", {0: [1, 1, 1], 0.35: ([0.8, 0.7, 0.8], S), 0.55: ([1.5, 1.8, 1.5], "easeOutBack"), 1.0: ([1.2, 1.3, 1.2], S), L: [1, 1, 1]})
    a.rot("cola", {0: [0, 0, 0], 0.55: ([-35, 0, 0], "easeOutBack"), L: [0, 0, 0]})
    a.rot("vuelo_r", {0: [0, 0, 0], 0.35: ([0, 30, -20], S), 0.55: ([0, -10, 40], "easeOutBack"), 1.0: ([0, -10, 40], S), L: [0, 0, 0]})
    a.rot("vuelo_l", {0: [0, 0, 0], 0.35: ([0, -30, 20], S), 0.55: ([0, 10, -40], "easeOutBack"), 1.0: ([0, 10, -40], S), L: [0, 0, 0]})
    a.rot("cuello", {0: [0, 0, 0], 0.35: ([20, 0, 0], S), 0.55: ([-25, 0, 0], "easeOutBack"), 1.0: ([-25, 0, 0], S), L: [0, 0, 0]})
    a.rot("mandibula", {0: [0, 0, 0], 0.4: [0, 0, 0], 0.58: ([30, 0, 0], "easeOutBack"), 1.0: ([30, 0, 0], S), L: [0, 0, 0]})  # abre la boca
    a.rot("oreja_r", {0: [0, 0, 0], 0.55: ([-25, 0, 0], S), 1.0: ([-25, 0, 0], S), L: [0, 0, 0]})
    a.rot("oreja_l", {0: [0, 0, 0], 0.55: ([-25, 0, 0], S), 1.0: ([-25, 0, 0], S), L: [0, 0, 0]})
    an.append(a)
    # saludar con un bracito
    L = 1.4
    a = Anim("saludar", L)
    a.rot("brazo_l", {0: [0, 0, 0], 0.2: ([0, 0, -150], S), 0.45: ([0, 0, -115], S), 0.7: ([0, 0, -150], S), 0.95: ([0, 0, -115], S), 1.2: ([0, 0, -150], S), L: [0, 0, 0]})
    a.rot("cuerpo", {0: [0, 0, 0], 0.3: ([0, 0, -8], S), 1.1: ([0, 0, -8], S), L: [0, 0, 0]})
    an.append(a)
    # dormir: baja, cierra los ojos y respira lento
    L = 4.0
    a = Anim("dormir", L, True)
    a.pos("flota", cyc([[0, -1.6, 0], [0, -1.2, 0]], L))
    a.rot("cuerpo", [10, 0, 6])
    a.scale("cuerpo", cyc([[1.05, 0.95, 1.05], [1, 1.02, 1]], L))
    for lado in ("r", "l"):
        a.scale(f"ojo_{lado}", [1, 0.12, 1])
    a.rot("cresta", [14, 0, 8]).rot("cola", [0, 30, 0])
    a.rot("ala_r", [0, 60, 0]).rot("ala_l", [0, -60, 0])
    a.rot("vuelo_r", [0, 55, -30]).rot("vuelo_l", [0, -55, 30]).rot("cuello", [25, 0, 0]).rot("cabeza", [18, 0, 10])
    a.rot("oreja_r", [0, 0, 16]).rot("oreja_l", [0, 0, -16])  # orejas caídas
    an.append(a)
    # nacer: sale de la nada girando, crece de más y se acomoda
    L = 1.6
    a = Anim("nacer", L)
    a.scale("flota", {0: [0.01, 0.01, 0.01], 0.6: ([1.25, 1.25, 1.25], "easeOutBack"), 0.9: ([0.92, 0.92, 0.92], S), 1.2: ([1, 1, 1], S), L: [1, 1, 1]})
    a.rot("flota", {0: [0, -540, 0], 0.9: ([0, 0, 0], "easeOutCubic"), L: [0, 0, 0]})
    a.pos("flota", {0: [0, -3, 0], 0.6: ([0, 3, 0], "easeOutQuad"), 1.2: ([0, 0, 0], S), L: [0, 0, 0]})
    an.append(a)
    # evolucionar: gira cada vez más rápido mientras late, y al final se encoge (ahí el juego cambia el modelo)
    L = 2.6
    a = Anim("evolucionar", L)
    a.rot("flota", {0: [0, 0, 0], 1.0: ([0, 360, 0], "easeInQuad"), 1.8: ([0, 1440, 0], "linear"), 2.4: ([0, 2880, 0], "linear"), L: [0, 2880, 0]})
    a.pos("flota", {0: [0, 0, 0], 2.2: ([0, 6, 0], S), L: [0, 6, 0]})
    a.scale("flota", {0: [1, 1, 1], 0.5: ([1.15, 1.15, 1.15], S), 0.9: ([0.95, 0.95, 0.95], S), 1.3: ([1.25, 1.25, 1.25], S), 1.7: ([0.95, 0.95, 0.95], S),
                      2.1: ([1.4, 1.4, 1.4], S), 2.5: ([0.2, 0.2, 0.2], "easeInQuad"), L: [0.2, 0.2, 0.2]})
    an.append(a)
    # creció: sale del destello ya con su cuerpo nuevo: crece de golpe, abre las alas, alza el cuello y sacude la cabeza (ruge)
    L = 2.2
    a = Anim("crecio", L)
    a.scale("flota", {0: [0.2, 0.2, 0.2], 0.5: ([1.35, 1.35, 1.35], "easeOutBack"), 0.9: ([0.95, 0.95, 0.95], S), 1.3: ([1.08, 1.08, 1.08], S),
                      1.8: ([1, 1, 1], S), L: [1, 1, 1]})
    a.pos("flota", {0: [0, 6, 0], 0.5: ([0, 7, 0], S), 1.6: ([0, 2, 0], S), L: [0, 0, 0]})
    a.rot("vuelo_r", {0: [0, 60, -30], 0.5: ([0, -15, 45], "easeOutBack"), 1.5: ([0, -15, 45], S), L: [0, 0, 0]})
    a.rot("vuelo_l", {0: [0, -60, 30], 0.5: ([0, 15, -45], "easeOutBack"), 1.5: ([0, 15, -45], S), L: [0, 0, 0]})
    a.rot("ala_r", {0: [0, 60, 0], 0.5: ([0, -45, 0], "easeOutBack"), 1.5: ([0, -45, 0], S), L: [0, 0, 0]})
    a.rot("ala_l", {0: [0, -60, 0], 0.5: ([0, 45, 0], "easeOutBack"), 1.5: ([0, 45, 0], S), L: [0, 0, 0]})
    a.rot("cuello", {0: [20, 0, 0], 0.6: ([-32, 0, 0], "easeOutBack"), 1.5: ([-32, 0, 0], S), L: [0, 0, 0]})
    a.rot("cabeza", {0: [0, 0, 0], 0.6: ([-18, 0, 0], S), 0.8: ([-18, 0, 9], S), 1.0: ([-18, 0, -9], S), 1.2: ([-18, 0, 9], S), 1.5: ([-18, 0, 0], S),
                     L: [0, 0, 0]})
    a.rot("brazo_r", {0: [0, 0, 0], 0.6: ([-40, 0, 25], S), 1.5: ([-40, 0, 25], S), L: [0, 0, 0]})
    a.rot("brazo_l", {0: [0, 0, 0], 0.6: ([-40, 0, -25], S), 1.5: ([-40, 0, -25], S), L: [0, 0, 0]})
    a.scale("cresta", {0: [1, 1, 1], 0.6: ([1.5, 1.8, 1.5], "easeOutBack"), 1.5: ([1.2, 1.3, 1.2], S), L: [1, 1, 1]})
    a.rot("cola", {0: [0, 0, 0], 0.6: ([-30, 0, 0], "easeOutBack"), 1.5: ([-30, 0, 0], S), L: [0, 0, 0]})
    a.rot("mandibula", {0: [0, 0, 0], 0.5: [0, 0, 0], 0.7: ([34, 0, 0], "easeOutBack"), 1.5: ([34, 0, 0], S), L: [0, 0, 0]})  # ruge
    an.append(a)
    # bailar: se mece de lado a lado con los brazos arriba, brinquitos al ritmo
    L = 1.0
    a = Anim("bailar", L, True)
    a.pos("flota", cyc([[0, 0, 0], [0, 1.6, 0]], L / 2))
    a.rot("cuerpo", cyc([[0, 0, -14], [0, 0, 14]], L))
    a.rot("brazo_r", cyc([[0, 0, 120], [0, 0, 60]], L / 2)).rot("brazo_l", cyc([[0, 0, -60], [0, 0, -120]], L / 2))
    a.rot("pie_r", cyc([[25, 0, 0], [-10, 0, 0]], L)).rot("pie_l", cyc([[-10, 0, 0], [25, 0, 0]], L))
    a.rot("cresta", cyc([[0, 0, 10], [0, 0, -10]], L)).rot("cola", cyc([[0, -25, 0], [0, 25, 0]], L / 2))
    a.rot("ala_r", cyc([[0, 30, 0], [0, -35, 0]], 0.25)).rot("ala_l", cyc([[0, -30, 0], [0, 35, 0]], 0.25))
    a.rot("vuelo_r", cyc([[0, 0, 30], [0, 0, -20]], L / 2)).rot("vuelo_l", cyc([[0, 0, -30], [0, 0, 20]], L / 2))
    a.rot("cabeza", cyc([[0, 0, 12], [0, 0, -12]], L))
    a.rot("mandibula", cyc([[14, 0, 0], [2, 0, 0]], L / 2)).rot("oreja_r", cyc([[0, 0, 10], [0, 0, -6]], L / 2)).rot("oreja_l", cyc([[0, 0, -10], [0, 0, 6]], L / 2))
    an.append(a)
    # asustado: encogido, tiembla y se tapa los ojos con las manitas
    L = 0.3
    a = Anim("asustado", L, True)
    a.pos("flota", cyc([[0.15, -1.2, 0], [-0.15, -1.2, 0]], L, ease="linear"))
    a.scale("cuerpo", [1.06, 0.9, 1.06])
    a.rot("brazo_r", [-80, -35, 0]).rot("brazo_l", [-80, 35, 0])
    a.rot("cresta", cyc([[20, 0, 6], [20, 0, -6]], L, ease="linear")).rot("cola", [35, 0, 0])
    a.rot("ala_r", [0, 60, 0]).rot("ala_l", [0, -60, 0])
    a.rot("vuelo_r", [0, 60, -35]).rot("vuelo_l", [0, -60, 35]).rot("cuello", [30, 0, 0]).rot("cabeza", [25, 0, 0])
    a.rot("oreja_r", [-38, 0, 12]).rot("oreja_l", [-38, 0, -12])  # orejas pegadas hacia atrás
    an.append(a)
    # sentado (en la cabeza de su dueño): tranquilo, patitas colgando que se columpian
    L = 2.4
    a = Anim("sentado", L, True)
    a.pos("flota", [0, -1.0, 0])
    a.scale("cuerpo", cyc([[1.04, 0.96, 1.04], [1, 1.01, 1]], L))
    a.rot("pie_r", cyc([[-50, 0, 0], [-25, 0, 0]], L / 2)).rot("pie_l", cyc([[-25, 0, 0], [-50, 0, 0]], L / 2))
    a.rot("brazo_r", [0, 0, 12]).rot("brazo_l", [0, 0, -12])
    a.rot("cresta2", cyc([[0, 0, -6], [0, 0, 6]], L)).rot("cola", cyc([[0, -18, 0], [0, 18, 0]], L))
    a.rot("ala_r", [0, 40, 0]).rot("ala_l", [0, -40, 0])
    for lado in ("r", "l"):
        a.scale(f"ojo_{lado}", {0: [1, 1, 1], 1.9: [1, 1, 1], 1.98: ([1, 0.1, 1], S), 2.1: ([1, 1, 1], S), L: [1, 1, 1]})
    an.append(a)
    save_anims("spiritling", an, os.path.join(A, "animations", "spiritling.animation.json"))


def main():
    for e in ELEMENTOS:
        for f in (0, 1, 2):
            tam = modelo(e, f)
            print(f"  {e}_{f}: textura {tam[0]}x{tam[1]}")
    animaciones()
    print("espiritines listos: 18 modelos y 13 animaciones")


if __name__ == "__main__":
    main()
