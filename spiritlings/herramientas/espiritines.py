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
from formas import (arco_ala, arte, clamp, f_ala_dragon, f_plumas, f_ala_hada, f_ala_pluma, f_aleta, f_aro, f_branquia, f_cola_pez, f_cresta,  # noqa: E402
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
LUCES = ("cresta", "cresta2", "punta", "halo", "joya", "ala_r", "ala_l", "vuelo_r", "vuelo_l", "ala2_r", "ala2_l", "vuelo2_r", "vuelo2_l", "lomo_cuerpo", "lomo_cuello", "lomo_cola",
         "lomo_cola2")


# Las alas grandes del adulto en reposo: (arriba, barrido hacia atrás, punta). Ver alas_adulto.
PLIEGUE = (-60.0, 85.0, -70.0)
# plegada, la tela se recoge: menos larga (x) y mucho menos ancha (y, la cuerda del ala)
ESCALA_PLIEGUE, ESCALA_PLIEGUE2 = (0.8, 0.38, 1.0), (0.85, 0.6, 1.0)


def alas_adulto(d, arriba, punta=0.0, barre=0.0, recoge=(1, 1, 1), recoge2=(1, 1, 1)):
    """Pone las alas grandes del adulto en una postura: `arriba` sube el ala (grados), `barre` la echa hacia atrás y `punta` sube la
    parte de afuera. Con PLIEGUE quedan plegadas y pegadas al lomo. Se escribe como diferencia con el reposo del
    modelo (PLIEGUE), porque la animación se suma a él."""
    for s, lado in ((-1, "r"), (1, "l")):
        d[f"vuelo_{lado}", "rot"] = [0, -s * (barre - PLIEGUE[1]), -s * (arriba - PLIEGUE[0])]
        d[f"vuelo2_{lado}", "rot"] = [0, -s * (punta - PLIEGUE[2]), 0]
        # abierta, la tela a lo largo; plegada, recogida (los dedos juntan la membrana): ESCALA_PLIEGUE
        d[f"vuelo_{lado}", "scale"] = list(recoge)
        d[f"vuelo2_{lado}", "scale"] = list(recoge2)


def abrir(d, k, arriba=35.0, punta=10.0, barre=-5.0):
    """Abre las alas grandes del adulto de plegadas (k = 0) a la postura dada (k = 1), soltando la tela recogida."""
    m = lambda a, b: a + (b - a) * k  # noqa: E731
    alas_adulto(d, m(PLIEGUE[0], arriba), m(PLIEGUE[2], punta), m(PLIEGUE[1], barre),
                recoge=[m(ESCALA_PLIEGUE[q], 1.0) for q in range(3)], recoge2=[m(ESCALA_PLIEGUE2[q], 1.0) for q in range(3)])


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
ALZA = -1     # giro en z: la punta de una pieza que sale hacia +x sube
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
        # ADULTO: una montura de verdad (la mide el render ×2: ~2.3 bloques de lomo, ~9 de largo, ~10 de alas). Pecho ancho y cadera
        # fuerte, cuello largo de tres tramos que sube hacia adelante, cabeza más chica y fiera, patas de dos tramos con garras, cola
        # larga de cinco tramos. La silla va en el lomo, detrás del cuello.
        Y0, Y1 = 8.0, 18.6

        def panza(p):
            if p.cara == "down":
                return abs(p.x) < 4.0
            return p.cara == "north" and abs(p.x) < 4.0 and p.y < 15.0

        e.bone("cuerpo", [0, 13, 0], "flota")
        e.redonda("cuerpo", [-6, 8.5, -10], [12, 10, 10.5], piel(Y0, Y1, panza), r=1.3,
                  g={"u": 0.6, "d": 0.45, "e": 0.55, "w": 0.55, "n": 0.55}, lados="udewn")
        e.redonda("cuerpo", [-5.5, 9.0, -0.5], [11, 8.6, 10.5], piel(Y0, Y1, panza), r=1.2, g={"u": 0.5, "d": 0.45, "e": 0.5, "w": 0.5, "s": 0.55},
                  lados="udews")
        e.caja("cuerpo", [-3.6, 8.0, -9.0], [7.2, 0.7, 18.5], piel(Y0, Y1, lambda p: True), caras=("down", "north", "south", "east", "west"))
        # el cuello: tres tramos que suben hacia adelante, con la garganta clara
        # el cuello: dos tramos largos inclinados 37° hacia adelante y arriba (sin escalones), con la garganta clara por abajo
        e.bone("cuello", [0, 16, -9], "cuerpo")
        CU = math.radians(37)
        for (by, bz), w_, h_, L in (((16.0, -8.5), 7.0, 7.2, 10.0), ((16.0 + 6.5 * math.sin(CU), -8.5 - 6.5 * math.cos(CU)), 5.8, 6.0, 10.5)):
            e.caja("cuello", [-w_ / 2, by - h_ / 2, bz - L], [w_, h_, L], piel(12.0, 28.0), rotation=[-37, 0, 0], pivot=[0, by, bz])
            e.caja("cuello", [-w_ / 2 + 1.0, by - h_ / 2 - 0.6, bz - L + 0.5], [w_ - 2.0, 0.9, L - 1.0], piel(12.0, 28.0, lambda p: True),
                   rotation=[-37, 0, 0], pivot=[0, by, bz])  # la garganta
        e.bone("cabeza", [0, 25, -21], "cuello")
        HY0, HY1 = 22.0, 28.6

        def carita(p):
            if p.cara != "north" or p.z > -28.45:
                return None
            gx, gy = tex(p)
            if elemento == "sombra" and gy in (54, 55) and gx in (-1, 0):
                return fijo(brillo)
            return None

        e.redonda("cabeza", [-3.6, 22.4, -28.5], [7.2, 5.6, 7.2], sobre(piel(HY0, HY1), carita), r=0.8,
                  g={"u": 0.5, "d": 0.3, "s": 0.45}, lados="uds")
        for s, lado in lados:
            e.caja("cabeza", [lx(s, 3.6, 0.45), 23.0, -26.4], [0.45, 4.2, 4.4], piel(HY0, HY1))
        e.caja("cabeza", [-2.6, 22.6, -33.6], [5.2, 3.2, 5.3], hocico(22.6, 25.8, narices=False))
        e.caja("cabeza", [-1.8, 25.7, -33.2], [3.6, 0.6, 4.8], piel(HY0, HY1), caras=("up", "north", "east", "west"))
        e.bone("mandibula", [0, 22.8, -28.2], "cabeza")
        e.caja("mandibula", [-2.3, 21.4, -33.3], [4.6, 1.2, 5.1], quijada)
        marfil = lambda p: fijo((250, 244, 226))  # noqa: E731
        for s, lado in lados:
            ceja = mix(cuerpo_c, oscuro, 0.55)
            e.caja("cabeza", [lx(s, 0.5, 3.4), 27.4, -29.0], [3.4, 1.0, 2.4], lambda p, c=ceja: luz(c, 0.1) if p.cara == "up" else c,
                   rotation=[0, 0, AFUERA * 14 * s], pivot=[2.2 * s, 27.9, -28])
            e.caja("cabeza", [lx(s, 1.0, 1.0), 25.0, -33.9], [1.0, 0.9, 0.8], lambda p: NEGRO if p.cara == "north" and p.iy == 0 else mix(cuerpo_c, oscuro, 0.3))
            e.caja("cabeza", [lx(s, 1.6, 0.6), 21.7, -33.1], [0.6, 1.0, 0.6], marfil)  # colmillos
            e.caja("cabeza", [lx(s, 1.6, 0.5), 21.8, -31.0], [0.5, 0.8, 0.5], marfil)
            e.bone(f"ojo_{lado}", [2.3 * s, 26.6, -28.55], "cabeza")
            e.lamina(f"ojo_{lado}", [lx(s, 0.9, 3.0), 25.5, -28.6], [3.0, 2.5, 0], arte(OJO_ADULTO, col_ojo, espejo=s > 0), caras=("north",))
            e.lamina(f"ojo_{lado}", [3.66 * s, 25.7, -28.3], [0, 2.0, 2.0], arte(OJO_LADO_ADULTO, col_ojo), caras=("east" if s > 0 else "west",))
            # púas en las quijadas, hacia atrás y afuera
            e.caja("cabeza", [lx(s, 3.5, 1.0), 22.9, -23.8], [1.0, 1.0, 3.2], cuerno(mix(cuerpo_c, oscuro, 0.5), (250, 244, 226)),
                   rotation=[0, GIRA * 24 * s, 0], pivot=[3.6 * s, 23.4, -23.8])
            # patas delanteras: brazo, antebrazo y mano con tres garras
            e.bone(f"brazo_{lado}", [5.2 * s, 13, -6], "cuerpo")
            e.redonda(f"brazo_{lado}", [lx(s, 4.0, 4.2), 6.5, -8.6], [4.2, 7.5, 4.6], pata(0.0, 15.0), r=0.7, g=0.45, lados="e" if s > 0 else "w")
            e.caja(f"brazo_{lado}", [lx(s, 4.4, 3.4), 2.0, -8.1], [3.4, 5.0, 3.4], pata(0.0, 12.0))
            e.caja(f"brazo_{lado}", [lx(s, 4.0, 4.2), 0.0, -10.3], [4.2, 2.0, 5.0], pata(0.0, 9.0, dedos=True))
            # patas traseras: muslo grande, pantorrilla y pie largo
            e.bone(f"pie_{lado}", [5.0 * s, 13.5, 5.5], "cuerpo")
            e.redonda(f"pie_{lado}", [lx(s, 3.6, 5.0), 6.5, 1.5], [5.0, 9.0, 8.0], pata(0.0, 16.0), r=0.9, g=0.55, lados="e" if s > 0 else "w")
            e.caja(f"pie_{lado}", [lx(s, 4.1, 3.6), 1.8, 6.0], [3.6, 5.6, 3.6], pata(0.0, 12.0))
            e.caja(f"pie_{lado}", [lx(s, 3.8, 4.2), 0.0, 2.4], [4.2, 2.0, 7.0], pata(0.0, 9.0, dedos=True))
            for j in range(3):  # garras
                e.caja(f"brazo_{lado}", [lx(s, 4.2 + j * 1.3, 0.8), 0.0, -11.1], [0.8, 1.0, 1.0], marfil)
                e.caja(f"pie_{lado}", [lx(s, 4.0 + j * 1.3, 0.8), 0.0, 1.6], [0.8, 1.0, 1.0], marfil)
        e.bone("objeto", [0, 22.0, -35.4], "cabeza")  # lo lleva en el hocico
        abajo = lambda p: p.cara == "down"  # noqa: E731
        tr = cola([0, 13.6, 9.6], [("cola", 7.0, 5.6, 3, piel(10.0, 17.0, abajo)), ("cola", 6.5, 4.6, 6, piel(10.0, 16.5, abajo)),
                                   ("cola2", 6.5, 3.6, 8, piel(10.0, 16.0, abajo)), ("cola2", 6.0, 2.6, 12, piel(10.0, 15.5, abajo)),
                                   ("cola2", 5.0, 1.8, 18, piel(10.0, 15.0))], "cuerpo")
        K = {"h": "cabeza", "k": 1.45, "top": 28.3, "zc": -25.0, "zf": -28.5, "zb": -21.3, "hw": 3.6, "oreja": (2.9, 27.8, -23.2),
             "mejilla": (3.9, 25.0, -23.8),
             "lomo": [("cuello", 21.2, -10.6, 0.95), ("cuello", 24.4, -14.9, 0.9), ("cuello", 27.2, -18.9, 0.8), ("cuerpo", 18.7, -7.0, 1.15),
                      ("cuerpo", 18.9, -2.2, 1.2),
                      ("cuerpo", 17.8, 2.8, 1.15), ("cuerpo", 17.7, 7.0, 1.0)]
                     + [(b, (a[1] + f[1]) / 2 + g / 2 - 0.1, (a[2] + f[2]) / 2, 0.95 - 0.13 * i) for i, (a, f, b, g) in enumerate(tr[:4])],
             "punta": tr[-1][1], "hombro": (5.4, 16.2, -1.5), "vuelo": (5.8, 18.0, -5.5), "y_cabeza": (HY0, HY1), "frente": 27.6,
             "collar": (19.0, -14.0, 4.4)}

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

    def varilla(hueso, s, p0, p1, g, pint, z, prof=None):
        """Un hueso en relieve (del ala, de una hoja…): una barrita de `p0` a `p1` (puntos del ala extendida, del lado +x)."""
        dx, dy = p1[0] - p0[0], p1[1] - p0[1]
        largo = math.hypot(dx, dy)
        prof = prof or g
        e.caja(hueso, [lx(s, p0[0], largo), p0[1] - g / 2, z - prof / 2], [largo, g, prof], pint,
               rotation=[0, 0, ALZA * math.degrees(math.atan2(dy, dx)) * s], pivot=[p0[0] * s, p0[1], z])

    def alas(fmt, raiz, w, a, capas, ancla=0.5, sube=0, barre=14, barre2=34, doblez=0.42, varillas=None, mitades=0):
        """Un par de alas con cuerpo. Cada ala son dos paños: el de adentro va en el hueso `fmt` y el de afuera en su hijo
        (`ala2_…` / `vuelo2_…`), que gira en la línea del doblez: así el ala se dobla y aletea con la punta retrasada.
        capas: [(silueta, cuánto se adelanta, contorno)], una delante de otra (plumas en filas). varillas(s, b1, b2, P, z): pone
        los huesos en relieve (P(u, v) da el punto del ala extendida). mitades: grados de «V» (una hoja: mitad de arriba y de
        abajo inclinadas sobre el nervio). ancla: a qué altura queda la raíz. sube y barre: cómo queda el ala en reposo."""
        x, y, z = raiz
        fmt2 = fmt.replace("_{}", "2_{}")
        w1, w2 = w * doblez, w * (1 - doblez)
        if isinstance(capas, list) is False:
            capas = [(capas, 0, 0.3)]
        for s, lado in lados:
            b1, b2 = fmt.format(lado), fmt2.format(lado)
            h1 = e._hueso(b1)
            h1["pivot"] = [round(x * s, 4), y, z]
            h1["rotation"] = [0, GIRA * barre * s, ALZA * sube * s]
            if not e.tiene(b2):
                e.bone(b2, [(x + w1) * s, y, z], b1, rotation=[0, GIRA * barre2 * s, 0])
            for fn, dz, borde in capas:
                dentro = lambda u, v, fn=fn: fn(u * doblez, v)  # noqa: E731
                fuera = lambda u, v, fn=fn: fn(doblez + u * (1 - doblez), v)  # noqa: E731
                for hueso, x0, ww, f in ((b1, x, w1, dentro), (b2, x + w1, w2, fuera)):
                    if not mitades:
                        e.lamina(hueso, [lx(s, x0, ww), y - a * ancla, z - dz], [ww, a, 0], silueta(f, borde, inv=s < 0))
                        continue
                    medio = y - a * ancla + a / 2
                    for arriba in (True, False):
                        g = (lambda u, v, f=f: f(u, 0.5 + v * 0.5)) if arriba else (lambda u, v, f=f: f(u, v * 0.5))  # noqa: E731
                        e.lamina(hueso, [lx(s, x0, ww), medio if arriba else medio - a / 2, z - dz], [ww, a / 2, 0],
                                 silueta(g, borde, inv=s < 0), rotation=[ATRAS * (mitades if arriba else -mitades), 0, 0],
                                 pivot=[x0 * s, medio, z - dz])
            if varillas:
                varillas(s, b1, b2, lambda u, v: (x + u * w, y - a * ancla + v * a), z)

    def huesos_dragon(g1, g2, col, garra=(250, 244, 226)):
        """Los huesos de un ala de dragón: brazo, dedo de adentro, garra del pulgar y tres dedos largos que salen de la muñeca."""
        W = (0.30, 0.90)

        def f(s, b1, b2, P, z):
            pint = liso(col)
            varilla(b1, s, P(0.0, 0.78), P(*W), g1, pint, z)
            varilla(b1, s, P(W[0] - 0.01, W[1]), P(0.27, 0.10), g2, pint, z)
            wx, wy = P(*W)
            varilla(b1, s, (wx - g1 * 0.3, wy + g1 * 0.2), (wx + g1 * 0.2, wy + g1 * 1.7), g2 * 0.8, lambda p: fijo(garra), z)
            for k, t in enumerate(((0.985, 0.66), (0.86, 0.14), (0.56, 0.03))):
                varilla(b2, s, P(*W), P(*t), g2 * (1.0 if k == 0 else 0.85), pint, z)
        return f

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
            alas("ala_{}", (hx, hy, hz), 6.8, 5.4, f_ala_dragon(dedo, naranja, amarillo, brilla=True), ancla=0.62, sube=12, doblez=0.30,
                 varillas=huesos_dragon(0.7, 0.45, dedo))
        else:
            alas("vuelo_{}", (vx, vy, vz), 35, 22, f_ala_dragon(dedo, rojo, amarillo, brilla=True), ancla=0.66, sube=8, doblez=0.30,
                 varillas=huesos_dragon(2.1, 1.3, dedo))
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
            alas("vuelo_{}", (vx, vy, vz), 34, 22, f_ala_dragon(mix(linea, oscuro, 0.3), mix(acento, cuerpo_c, 0.35), brillo, brilla=True),
                 ancla=0.66, sube=8, doblez=0.30, varillas=huesos_dragon(2.0, 1.2, mix(linea, oscuro, 0.3), garra=brillo))
            alas("ala_{}", (hx, hy - 1.2, hz), 8.0, 7.0, f_aleta(acento, brillo, linea, n=4), ancla=0.5, sube=-25)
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
        def nervio_3d(g):
            """El nervio de la hoja, en relieve (la hoja se dobla en «V» sobre él)."""
            def f(s, b1, b2, P, z):
                pint = liso(mix(nervio, verde2, 0.35))
                varilla(b1, s, P(0.0, 0.5), P(0.42, 0.5), g, pint, z)
                varilla(b2, s, P(0.42, 0.5), P(0.93, 0.5), g * 0.65, pint, z)
            return f

        if bebe:
            alas("ala_{}", (hx, hy, hz), 3.2, 2.0, hoja, ancla=0.5, sube=18, doblez=0.5)
        elif joven:
            alas("ala_{}", (hx, hy, hz), 5.8, 3.6, hoja, ancla=0.5, sube=24, mitades=12, varillas=nervio_3d(0.5))
        else:
            alas("vuelo_{}", (vx, vy, vz), 31, 17.5, f_hoja(verde, verde2, nervio, muescas=0.32), ancla=0.5, sube=22, mitades=14,
                 varillas=nervio_3d(1.5))
            alas("vuelo_{}", (vx, vy - 1.2, vz + 0.6), 22, 12, f_hoja(mix(verde, oscuro, 0.18), verde2, nervio, muescas=0.25), ancla=0.5, sube=-14,
                 barre=22, mitades=12, varillas=nervio_3d(1.2), doblez=31 * 0.42 / 22)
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
            def brazo_pluma(s, b1, b2, P, z):
                pint = lambda p: mix(nube_s, nube_c, clamp(p.iy / max(1, p.ny - 1) * 1.6))  # noqa: E731
                varilla(b1, s, P(0.0, arco_ala(0.0) - 0.05), P(0.45, arco_ala(0.45) - 0.03), 2.6, pint, z - 0.35, prof=2.2)
                varilla(b2, s, P(0.45, arco_ala(0.45) - 0.03), P(0.80, arco_ala(0.80) - 0.03), 2.0, pint, z - 0.35, prof=1.8)

            # plumas en tres filas, una delante de otra: las largas de la orilla, las medianas y las del hombro
            alas("vuelo_{}", (vx, vy, vz), 35, 23, [
                (f_plumas(mix(nube_c, acento, 0.35), acento, linea, n=8, largo=1.0), 0, 0.3),
                (f_plumas(nube_c, mix(nube_c, acento, 0.45), linea, n=7, largo=0.60), 0.3, 0.3),
                (f_plumas(nube_c, nube_c, mix(nube_c, linea, 0.5), n=6, largo=0.30), 0.6, 0.22)], ancla=0.64, sube=8, doblez=0.45,
                varillas=brazo_pluma)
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

        def venas(g, ocelo):
            """La vena gruesa de la orilla de arriba, en relieve, y el ocelo como una gema."""
            def f(s, b1, b2, P, z):
                varilla(b1, s, P(0.02, 0.62), P(0.45, 0.95), g, lambda p: fijo(oro), z)
                varilla(b2, s, P(0.45, 0.95), P(0.86, 0.87), g * 0.8, lambda p: fijo(oro), z)
                if ocelo:
                    ox_, oy_ = P(0.70, 0.70)
                    e.caja(b2, [lx(s, ox_ - 0.5, 1.0), oy_ - 0.5, z - 0.3], [1.0, 1.0, 0.6], lambda p: fijo(BLANCO))
            return f

        if bebe:
            alitas({"d": fijo(vena), "m": fijo(oro), "l": fijo(oro2)})
        elif joven:
            alas("ala_{}", (hx, hy, hz), 6.2, 6.6, f_ala_hada(oro, oro2, vena, BLANCO), ancla=0.46, sube=8, doblez=0.45, varillas=venas(0.4, False))
        else:
            # el lóbulo de arriba y el de abajo van aparte (cada uno aletea a su ritmo, como una mariposa)
            alas("vuelo_{}", (vx, vy, vz), 31, 28, f_ala_hada(oro, oro2, vena, BLANCO, lobulos="a"), ancla=0.46, sube=10, doblez=0.45,
                 varillas=venas(1.2, True))
            alas("vuelo_{}", (vx, vy - 0.4, vz + 0.5), 31, 28, f_ala_hada(oro, oro2, vena, BLANCO, lobulos="b"), ancla=0.46, sube=-4, barre=26,
                 doblez=0.45)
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
            alas("ala_{}", (hx, hy, hz), 7.0, 5.6, f_ala_dragon(dedo, mix(morado, oscuro, 0.45), morado), ancla=0.62, sube=12, doblez=0.30,
                 varillas=huesos_dragon(0.7, 0.45, dedo, garra=lila))
        else:
            alas("vuelo_{}", (vx, vy, vz), 35, 22, f_ala_dragon(dedo, mix(morado, oscuro, 0.5), mix(morado, lila, 0.4)), ancla=0.66, sube=8,
                 doblez=0.30, varillas=huesos_dragon(2.1, 1.3, dedo, garra=lila))
    if adulto:
        # la corona del adulto: seis gemas que giran sobre su cabeza
        for j in range(6):
            a_ = j * math.pi / 3
            x, z = math.cos(a_) * 6.4, math.sin(a_) * 6.4 + zc
            y = top + 1.6 + (j % 2) * 0.9
            cruz("halo", x, y, z, 1.8, 2.4, f_destello(mix(acento, brillo, 0.3), BLANCO), borde=None)
    if adulto:
        # la forma final: una joya de su elemento en el pecho, engarzada en oro (brilla de noche), y púas en los hombros
        e.bone("joya", [0, 13.0, -10.2], "cuerpo")
        oro_j = lambda p: fijo((250, 214, 96)) if p.cara in ("up", "north") else (214, 170, 60)  # noqa: E731

        piedra = {"fuego": (240, 40, 40), "agua": (40, 140, 255), "tierra": (40, 200, 90), "aire": (170, 235, 255), "luz": (255, 255, 235),
                  "sombra": (170, 70, 255)}[elemento]

        def gema(p):
            U, V = tex(p)
            c = piedra
            if (U + V) % 3 == 0:
                c = mix(c, BLANCO, 0.55)
            elif p.cara != "north":
                c = luz(c, -0.2)
            return fijo(c)
        e.caja("joya", [-2.0, 11.0, -10.55], [4.0, 4.0, 0.6], oro_j)
        e.caja("joya", [-1.4, 11.6, -11.05], [2.8, 2.8, 0.7], gema)
        e.caja("joya", [-0.6, 15.0, -10.45], [1.2, 0.8, 0.5], oro_j)
        e.caja("joya", [-0.6, 10.2, -10.45], [1.2, 0.8, 0.5], oro_j)
        for s_ in (-1, 1):
            e.caja("cuerpo", [4.6 * s_ - 0.7, 17.6, -9.0], [1.4, 2.8, 1.4], cuerno(mix(cuerpo_c, oscuro, 0.5), (250, 244, 226), eje="y"),
                   rotation=[-30, 0, AFUERA * 28 * s_], pivot=[4.6 * s_, 17.6, -8.3])
            e.caja("cuerpo", [4.8 * s_ - 0.5, 16.8, 3.8], [1.0, 2.0, 1.0], cuerno(mix(cuerpo_c, oscuro, 0.5), (250, 244, 226), eje="y"),
                   rotation=[-35, 0, AFUERA * 28 * s_], pivot=[4.8 * s_, 16.8, 4.3])
    if adulto:
        # las monturas (se ven solo si se las pusiste: el juego oculta o muestra "montura" y "montura2"; con alguna puesta se
        # esconden las púas del lomo). La primera va donde te sientas tú (justo detrás del cuello); la segunda, más atrás.
        def cuero(p):
            c = (132, 80, 42) if p.cara == "up" else (104, 60, 30)
            if p.cara != "up" and (p.iy == p.ny - 1):
                c = (226, 182, 70)  # costura dorada en la orilla de arriba
            elif azar(*tex(p), 3) > 0.8:
                c = luz(c, -0.08)
            return c

        def manta(p):
            c = mix(acento, oscuro, 0.35)
            borde = p.ix in (0, p.nx - 1) or p.iy in (0, p.ny - 1) if p.cara in ("up", "down") else p.iy == 0
            if borde:
                return (232, 188, 76)
            U, V = tex(p)
            if (U + V * 3) % 7 == 0:
                return mix(c, brillo, 0.6)
            return c

        dorado_m = lambda p: fijo((246, 206, 84)) if p.cara == "up" else (214, 170, 60)  # noqa: E731
        for hueso, z0, y0, faldas in (("montura", -3.6, 18.5, True), ("montura2", 4.4, 17.6, False)):
            e.bone(hueso, [0, y0, z0], "cuerpo")
            e.caja(hueso, [-5.4, y0, z0 - 3.4], [10.8, 0.7, 6.8], manta)
            if faldas:
                for s_ in (-1, 1):
                    e.caja(hueso, [5.4 if s_ > 0 else -6.0, y0 - 3.4, z0 - 3.0], [0.6, 4.1, 6.0], manta, caras=("east", "west", "north", "south", "down"))
            e.caja(hueso, [-3.0, y0 + 0.7, z0 - 2.6], [6.0, 0.9, 5.0], cuero)
            e.caja(hueso, [-2.8, y0 + 1.6, z0 + 1.6], [5.6, 1.5, 0.9], cuero)  # el respaldo
            e.caja(hueso, [-0.7, y0 + 1.6, z0 - 2.9], [1.4, 1.7, 1.0], dorado_m)  # el pomo de enfrente
            for s_ in (-1, 1):  # correas y estribos
                x = 6.0 if s_ > 0 else -6.5
                e.caja(hueso, [x, y0 - 6.0, z0 - 0.3], [0.5, 6.0, 0.7], cuero)
                e.caja(hueso, [x - 0.05, y0 - 7.1, z0 - 0.9], [0.6, 1.1, 1.9], dorado_m)
    for fmt in ("ala", "vuelo"):
        for s, lado in lados:
            if not e.tiene(f"{fmt}2_{lado}"):
                e.bone(f"{fmt}2_{lado}", e._hueso(f"{fmt}_{lado}")["pivot"], f"{fmt}_{lado}")
    if adulto:
        # en reposo, las alas grandes van PLEGADAS y pegadas al cuerpo (acostadas con 90° en x y barridas hacia atrás); las
        # animaciones las abren (ver alas_adulto): así nunca parecen velas paradas
        for s, lado in lados:
            e._hueso(f"vuelo_{lado}")["rotation"] = [90, -s * PLIEGUE[1], -s * PLIEGUE[0]]
            e._hueso(f"vuelo2_{lado}")["rotation"] = [0, -s * PLIEGUE[2], 0]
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


TAU = 2 * math.pi


def sn(t, periodo, fase=0.0):
    return math.sin(TAU * (t / periodo + fase))


def golpe(t, a, b):
    """Una subida y bajada suave entre a y b (0 fuera de ahí)."""
    return math.sin(math.pi * (t - a) / (b - a)) ** 2 if a < t < b else 0.0


def clave(t, puntos):
    """Valor en t de una curva dada por puntos [(tiempo, valor o [x, y, z])], con entrada y salida suaves entre cada par."""
    if t <= puntos[0][0]:
        return puntos[0][1]
    for (t0, v0), (t1, v1) in zip(puntos, puntos[1:]):
        if t <= t1:
            k = (t - t0) / max(1e-6, t1 - t0)
            k = k * k * (3 - 2 * k)
            if isinstance(v0, (list, tuple)):
                return [v0[q] + (v1[q] - v0[q]) * k for q in range(3)]
            return v0 + (v1 - v0) * k
    return puntos[-1][1]


def parpadeo(t, veces, dura=0.2):
    """Cuánto están abiertos los ojos (1 = abiertos): se cierran un instante en cada tiempo de `veces`."""
    for t0 in veces:
        if t0 < t < t0 + dura:
            return 1 - 0.9 * math.sin(math.pi * (t - t0) / dura)
    return 1.0


def vivo(t, T=3.0, alas=1.0, cola=1.0, veces=(), Ta=0.5, giro_halo=120.0):
    """Lo que un espiritín hace siempre, esté haciendo lo que esté: flota, respira, mueve la cola por tramos (cada uno un poco
    después que el anterior), aletea con la punta del ala retrasada, parpadea. Devuelve {(hueso, canal): [x, y, z]}."""
    d = {}
    d["flota", "pos"] = [0, 0.6 + 0.6 * sn(t, T), 0]
    d["cuerpo", "rot"] = [2 * sn(t, T, 0.25), 0, 1.5 * sn(t, 2 * T)]
    b = 0.03 * sn(t, T / 2)
    d["cuerpo", "scale"] = [1 + b, 1 - b, 1 + b]
    d["cuello", "rot"] = [3 * sn(t, T, 0.1), 0, 0]
    d["cabeza", "rot"] = [2 * sn(t, T, 0.3), 9 * sn(t, 2 * T), 0]
    d["cola", "rot"] = [4 * sn(t, T), 14 * cola * sn(t, T / 2), 0]
    d["cola2", "rot"] = [3 * sn(t, T, -0.1), 16 * cola * sn(t, T / 2, -0.15), 0]
    d["punta", "rot"] = [6 * sn(t, T, -0.2), 18 * cola * sn(t, T / 2, -0.3), 0]
    d["cresta", "rot"] = [4 * sn(t, T), 0, 0]
    d["cresta2", "rot"] = [0, 0, 8 * sn(t, T / 2)]
    d["brazo_r", "rot"] = [0, 0, 2 + 6 * sn(t, T)]
    d["brazo_l", "rot"] = [0, 0, -2 - 6 * sn(t, T)]
    d["pie_r", "rot"] = [2 + 8 * sn(t, T), 0, 0]
    d["pie_l", "rot"] = [2 + 8 * sn(t, T, 0.5), 0, 0]
    f, f2 = sn(t, Ta), sn(t, Ta, -0.2)
    d["ala_r", "rot"] = [0, -2 + 22 * alas * f, 0]
    d["ala_l", "rot"] = [0, 2 - 22 * alas * f, 0]
    d["ala2_r", "rot"] = [0, 16 * alas * f2, 0]
    d["ala2_l", "rot"] = [0, -16 * alas * f2, 0]
    g, g2, g3 = sn(t, T / 2), sn(t, T / 2, -0.18), sn(t, T / 2, 0.25)
    d["vuelo_r", "scale"] = list(ESCALA_PLIEGUE)  # (las alas grandes del adulto van plegadas salvo que la animación las abra)
    d["vuelo_l", "scale"] = list(ESCALA_PLIEGUE)
    d["vuelo2_r", "scale"] = list(ESCALA_PLIEGUE2)
    d["vuelo2_l", "scale"] = list(ESCALA_PLIEGUE2)
    d["vuelo_r", "rot"] = [0, 2 + 6 * g3, -2 + 24 * alas * g]
    d["vuelo_l", "rot"] = [0, -2 - 6 * g3, 2 - 24 * alas * g]
    d["vuelo2_r", "rot"] = [0, 8 * alas * g2, 16 * alas * g2]
    d["vuelo2_l", "rot"] = [0, -8 * alas * g2, -16 * alas * g2]
    d["halo", "rot"] = [0, giro_halo * t, 0]
    d["mandibula", "rot"] = [2 * max(0.0, sn(t, T / 2)), 0, 0]
    d["oreja_r", "rot"] = [0, 0, 0]
    d["oreja_l", "rot"] = [0, 0, 0]
    pj = parpadeo(t, veces)
    d["ojo_r", "scale"] = [1, pj, 1]
    d["ojo_l", "scale"] = [1, pj, 1]
    return d


def mas(d, hueso, canal, v):
    """Suma v a lo que ya hace ese hueso."""
    a = d.get((hueso, canal)) or ([1, 1, 1] if canal == "scale" else [0, 0, 0])
    d[hueso, canal] = [a[q] + v[q] for q in range(3)]


def pon(d, hueso, canal, v):
    d[hueso, canal] = list(v)


def anim(nombre, largo, fn, loop=False, paso=0.1):
    """Arma una animación muestreando fn(t) -> {(hueso, canal): [x, y, z]} cada `paso` segundos."""
    a = Anim(nombre, largo, loop)
    n = int(round(largo / paso))
    cuadros = [fn(min(largo, k * paso)) for k in range(n + 1)]
    for clave_ in cuadros[0]:
        serie = [c.get(clave_, cuadros[0][clave_]) for c in cuadros]
        neutro = [1, 1, 1] if clave_[1] == "scale" else [0, 0, 0]
        if all(max(abs(v[q] - neutro[q]) for q in range(3)) < 1e-4 for v in serie):
            continue  # no se mueve: no hace falta escribirlo
        llaves = {round(k * paso, 4): [round(x, 3) for x in v] for k, v in enumerate(serie)}
        {"rot": a.rot, "pos": a.pos, "scale": a.scale}[clave_[1]](clave_[0], llaves)
    return a


def animaciones():
    an = []

    # ---- quieto: todo lo de «vivo» y, además, parpadea (una vez y luego dos seguidas), ladea la cabeza y sacude las orejas
    def idle(t):
        d = vivo(t, veces=(1.8, 4.6, 4.9))
        mas(d, "cabeza", "rot", [0, 0, 10 * golpe(t, 3.0, 3.9)])
        o1, o2, o3 = golpe(t, 1.2, 1.5), golpe(t, 3.5, 3.8), golpe(t, 5.3, 5.6)
        pon(d, "oreja_r", "rot", [-10 * (o1 + o3), 0, 10 * (o1 + o3)])
        pon(d, "oreja_l", "rot", [-10 * (o2 + o3), 0, -10 * (o2 + o3)])
        return d
    an.append(anim("idle", 6.0, idle, True))

    # ---- avanzar: echado hacia adelante, patas hacia atrás, la cola ondea detrás y aletea más fuerte
    def walk(t):
        d = vivo(t, T=1.0, alas=1.3, cola=1.25, veces=(0.6,), giro_halo=360.0)
        pon(d, "flota", "pos", [0, 0.6 + 0.3 * sn(t, 1.0), 0])
        pon(d, "cuerpo", "rot", [13 + 1.5 * sn(t, 1.0), 0, 3 * sn(t, 1.0, 0.25)])
        mas(d, "cola", "rot", [-20, 0, 0])
        pon(d, "brazo_r", "rot", [30 + 4 * sn(t, 0.5), 0, 12])
        pon(d, "brazo_l", "rot", [30 + 4 * sn(t, 0.5, 0.5), 0, -12])
        pon(d, "pie_r", "rot", [28 + 8 * sn(t, 1.0), 0, 0])
        pon(d, "pie_l", "rot", [28 + 8 * sn(t, 1.0, 0.5), 0, 0])
        pon(d, "cresta", "rot", [-18, 0, 0])
        pon(d, "cresta2", "rot", [-10, 0, 6 * sn(t, 0.5)])
        pon(d, "cuello", "rot", [-10, 0, 0])
        pon(d, "cabeza", "rot", [-6 + 1.5 * sn(t, 0.5), 0, 0])
        pon(d, "oreja_r", "rot", [-18 + 4 * sn(t, 0.5), 0, 0])
        pon(d, "oreja_l", "rot", [-18 + 4 * sn(t, 0.5, 0.3), 0, 0])
        return d
    an.append(anim("walk", 1.0, walk, True))
    an.append(anim("run", 1.0, walk, True))

    # ---- contento: brinco con vuelta, boca abierta, cola a toda prisa
    def happy(t):
        d = vivo(t, T=1.2, alas=1.6, cola=0.0, veces=(1.0,))
        pon(d, "flota", "pos", [0, clave(t, [(0, 0.6), (0.25, -1), (0.55, 5), (0.9, 0), (1.2, 0.6)]), 0])
        pon(d, "flota", "rot", [0, clave(t, [(0, 0), (0.25, 0), (0.9, 360), (1.2, 360)]), 0])
        pon(d, "cuerpo", "scale", clave(t, [(0, [1, 1, 1]), (0.25, [1.15, 0.8, 1.15]), (0.5, [0.9, 1.15, 0.9]), (0.95, [1.1, 0.9, 1.1]), (1.2, [1, 1, 1])]))
        z = clave(t, [(0, 0), (0.4, 110), (1.0, 110), (1.2, 0)])
        pon(d, "brazo_r", "rot", [0, 0, z])
        pon(d, "brazo_l", "rot", [0, 0, -z])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.4, 22), (0.95, 22), (1.2, 0)]), 0, 0])
        w = 28 * sn(t, 0.3)
        pon(d, "cola", "rot", [-12, w, 0])
        pon(d, "cola2", "rot", [0, 28 * sn(t, 0.3, -0.15), 0])
        pon(d, "punta", "rot", [0, 30 * sn(t, 0.3, -0.3), 0])
        return d
    an.append(anim("happy", 1.2, happy, paso=0.05))

    # ---- truco: se encoge, se estira con los brazos arriba, abre las alas y la boca y suelta su poder
    def truco(t):
        d = vivo(t, T=1.3, alas=0.0, veces=())
        pon(d, "cuerpo", "scale", clave(t, [(0, [1, 1, 1]), (0.35, [1.25, 0.7, 1.25]), (0.55, [0.85, 1.3, 0.85]), (0.95, [1.05, 0.95, 1.05]), (1.3, [1, 1, 1])]))
        pon(d, "flota", "pos", [0, clave(t, [(0, 0.6), (0.35, -1.5), (0.55, 3), (1.3, 0.6)]), 0])
        br = clave(t, [(0, [0, 0, 0]), (0.35, [40, 0, 20]), (0.55, [0, 0, 140]), (1.0, [0, 0, 140]), (1.3, [0, 0, 0])])
        pon(d, "brazo_r", "rot", br)
        pon(d, "brazo_l", "rot", [br[0], 0, -br[2]])
        pon(d, "cresta", "scale", clave(t, [(0, [1, 1, 1]), (0.35, [0.8, 0.7, 0.8]), (0.55, [1.5, 1.8, 1.5]), (1.0, [1.2, 1.3, 1.2]), (1.3, [1, 1, 1])]))
        pon(d, "cola", "rot", [clave(t, [(0, 0), (0.55, -35), (1.3, 0)]), 0, 0])
        pon(d, "cola2", "rot", [clave(t, [(0, 0), (0.65, -25), (1.3, 0)]), 0, 0])
        v = clave(t, [(0, [0, 0, 0]), (0.35, [0, 30, -20]), (0.55, [0, -10, 40]), (1.0, [0, -10, 40]), (1.3, [0, 0, 0])])
        # (el adulto) abre las alas de golpe y las sacude
        abrir(d, clave(t, [(0, 0), (0.35, 0.5), (0.55, 1), (1.0, 1), (1.3, 0)]), arriba=30 + v[2] * 0.4, punta=10, barre=-6)

        al = clave(t, [(0, 0), (0.35, 40), (0.55, -40), (1.0, -40), (1.3, 0)])
        pon(d, "ala_r", "rot", [0, al, 0])
        pon(d, "ala_l", "rot", [0, -al, 0])
        pon(d, "ala2_r", "rot", [0, al * 0.6, 0])
        pon(d, "ala2_l", "rot", [0, -al * 0.6, 0])
        pon(d, "cuello", "rot", [clave(t, [(0, 0), (0.35, 20), (0.55, -25), (1.0, -25), (1.3, 0)]), 0, 0])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.4, 0), (0.58, 30), (1.0, 30), (1.3, 0)]), 0, 0])
        o = clave(t, [(0, 0), (0.55, -25), (1.0, -25), (1.3, 0)])
        pon(d, "oreja_r", "rot", [o, 0, 0])
        pon(d, "oreja_l", "rot", [o, 0, 0])
        return d
    an.append(anim("truco", 1.3, truco, paso=0.05))

    # ---- saludar con un bracito
    def saludar(t):
        d = vivo(t, T=1.4, veces=(0.9,))
        pon(d, "brazo_l", "rot", [0, 0, clave(t, [(0, 0), (0.2, -150), (0.45, -115), (0.7, -150), (0.95, -115), (1.2, -150), (1.4, 0)])])
        mas(d, "cuerpo", "rot", [0, 0, clave(t, [(0, 0), (0.3, -8), (1.1, -8), (1.4, 0)])])
        mas(d, "cabeza", "rot", [0, 0, clave(t, [(0, 0), (0.3, 8), (1.1, 8), (1.4, 0)])])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.3, 12), (1.1, 12), (1.4, 0)]), 0, 0])
        return d
    an.append(anim("saludar", 1.4, saludar, paso=0.05))

    # ---- dormir: baja, cierra los ojos, pliega las alas y respira lento; de vez en cuando se le mueve la punta de la cola
    def dormir(t):
        b = sn(t, 4.0)
        d = {}
        pon(d, "flota", "pos", [0, -1.4 + 0.2 * b, 0])
        pon(d, "cuerpo", "rot", [10, 0, 6])
        pon(d, "cuerpo", "scale", [1.025 + 0.025 * b, 0.985 - 0.035 * b, 1.025 + 0.025 * b])
        pon(d, "ojo_r", "scale", [1, 0.12, 1])
        pon(d, "ojo_l", "scale", [1, 0.12, 1])
        pon(d, "cresta", "rot", [14, 0, 8])
        pon(d, "cola", "rot", [0, 30, 0])
        pon(d, "cola2", "rot", [0, 24, 0])
        pon(d, "punta", "rot", [0, 20 + 14 * golpe(t, 2.6, 3.1), 0])
        pon(d, "ala_r", "rot", [0, 60, 0])
        pon(d, "ala_l", "rot", [0, -60, 0])
        pon(d, "ala2_r", "rot", [0, 30, 0])
        pon(d, "ala2_l", "rot", [0, -30, 0])
        pon(d, "cuello", "rot", [25, 0, 0])
        pon(d, "cabeza", "rot", [18 + 1.5 * b, 0, 10])
        pon(d, "oreja_r", "rot", [0, 0, 16 - 6 * golpe(t, 1.0, 1.3)])
        pon(d, "oreja_l", "rot", [0, 0, -16])
        pon(d, "mandibula", "rot", [3 + 3 * b, 0, 0])
        pon(d, "halo", "rot", [0, 90 * t, 0])
        return d
    an.append(anim("dormir", 4.0, dormir, True))

    # ---- nacer (4 s, junto con lo que hace el juego): 1.7 s escondido en el capullo mientras la maceta se carga de luz; ¡se abre!
    #      y sale disparado girando, hecho bolita; flota, se desenrolla, abre las alas, abre los ojos, da su primer grito y baja
    ABRE = 1.7

    def latido(t, veces, fuerza=0.13, dura=0.28):
        """Un golpecito de tamaño en cada tiempo de `veces` (se infla y vuelve)."""
        return sum(fuerza * golpe(t, t0, t0 + dura) for t0 in veces)

    def nacer(t):
        d = vivo(t, T=1.6, alas=0.0, veces=())
        if t < ABRE:
            pon(d, "flota", "scale", [0.001, 0.001, 0.001])
            return d
        u = t - ABRE
        k = clave(u, [(0, 0.15), (0.22, 1.3), (0.42, 0.9), (0.62, 1.06), (0.85, 1.0), (2.3, 1.0)])
        pon(d, "flota", "scale", [k, k, k])
        pon(d, "flota", "pos", [0, clave(u, [(0, 0), (0.3, 11), (1.6, 9), (2.3, 0.6)]), 0])
        pon(d, "flota", "rot", [clave(u, [(0, -30), (0.5, 0), (2.3, 0)]), clave(u, [(0, -900), (0.55, 0), (2.3, 0)]), 0])
        abre = clave(u, [(0, 0), (0.45, 0), (1.0, 1), (2.3, 1)])  # 0 hecho bolita · 1 ya extendido
        pon(d, "cuerpo", "scale", clave(u, [(0, [1.2, 0.75, 1.2]), (0.45, [1.15, 0.8, 1.15]), (0.95, [0.9, 1.15, 0.92]), (1.25, [1, 1, 1]), (2.3, [1, 1, 1])]))
        pon(d, "cuello", "rot", [clave(u, [(0, 40), (0.6, 30), (1.0, -22), (1.5, -22), (2.0, 0)]), 0, 0])
        pon(d, "cabeza", "rot", [clave(u, [(0, 30), (0.6, 24), (1.0, -10), (1.5, -12), (2.0, 0)]), 0,
                                 10 * sn(u, 0.3) * golpe(u, 1.1, 1.5)])  # sacude la cabeza al despertar
        pon(d, "cola", "rot", [clave(u, [(0, 60), (0.5, 50), (1.0, -20), (2.3, 0)]), 16 * sn(u, 0.5) * abre, 0])
        pon(d, "cola2", "rot", [clave(u, [(0, 50), (0.55, 40), (1.05, -14), (2.3, 0)]), 18 * sn(u, 0.5, -0.15) * abre, 0])
        pon(d, "punta", "rot", [clave(u, [(0, 40), (0.6, 30), (1.1, -10), (2.3, 0)]), 20 * sn(u, 0.5, -0.3) * abre, 0])
        # las alas: envueltas, se abren de golpe y luego aletean
        envuelve = 1 - abre
        ale = sn(u, 0.42) * clave(u, [(0, 0), (1.0, 0), (1.3, 1), (2.3, 0.6)])
        pon(d, "vuelo_r", "rot", [0, 70 * envuelve - 10 * abre, -30 * envuelve + 40 * abre * clave(u, [(0, 0), (1.0, 1), (1.8, 0.5)]) + 22 * ale])
        pon(d, "vuelo_l", "rot", [0, -70 * envuelve + 10 * abre, 30 * envuelve - 40 * abre * clave(u, [(0, 0), (1.0, 1), (1.8, 0.5)]) - 22 * ale])
        pon(d, "vuelo2_r", "rot", [0, 60 * envuelve - 20 * abre * golpe(u, 0.8, 1.5), 12 * sn(u, 0.42, -0.2) * abre])
        pon(d, "vuelo2_l", "rot", [0, -60 * envuelve + 20 * abre * golpe(u, 0.8, 1.5), -12 * sn(u, 0.42, -0.2) * abre])
        pon(d, "ala_r", "rot", [0, 60 * envuelve - 25 * ale, 0])
        pon(d, "ala_l", "rot", [0, -60 * envuelve + 25 * ale, 0])
        pon(d, "ala2_r", "rot", [0, 35 * envuelve - 16 * ale, 0])
        pon(d, "ala2_l", "rot", [0, -35 * envuelve + 16 * ale, 0])
        # los brazos: abrazándose, luego arriba en el grito
        b = clave(u, [(0, -70), (0.6, -60), (1.0, 0), (1.3, 0), (1.5, 0), (2.3, 0)])
        g = clave(u, [(0, 0), (1.3, 0), (1.5, 120), (1.9, 120), (2.2, 0), (2.3, 0)])
        pon(d, "brazo_r", "rot", [b, -30 * envuelve, g])
        pon(d, "brazo_l", "rot", [b, 30 * envuelve, -g])
        pon(d, "pie_r", "rot", [clave(u, [(0, -50), (0.6, -40), (1.1, 10), (2.3, 2)]), 0, 0])
        pon(d, "pie_l", "rot", [clave(u, [(0, -50), (0.6, -40), (1.1, 10), (2.3, 2)]), 0, 0])
        # ojos: cerrados hasta que se despierta; parpadea dos veces
        oj = clave(u, [(0, 0.1), (1.0, 0.1), (1.12, 1), (2.3, 1)]) * parpadeo(u, (1.3, 1.55), 0.16)
        pon(d, "ojo_r", "scale", [1, oj, 1])
        pon(d, "ojo_l", "scale", [1, oj, 1])
        # su primer grito
        pon(d, "mandibula", "rot", [clave(u, [(0, 0), (1.35, 0), (1.5, 32), (1.9, 32), (2.1, 0), (2.3, 0)]), 0, 0])
        o = clave(u, [(0, -30), (1.0, -30), (1.2, 10), (1.5, -24), (1.9, -24), (2.2, 0), (2.3, 0)])
        pon(d, "oreja_r", "rot", [o, 0, 8 * golpe(u, 1.1, 1.4)])
        pon(d, "oreja_l", "rot", [o, 0, -8 * golpe(u, 1.1, 1.4)])
        pon(d, "cresta", "scale", clave(u, [(0, [0.6, 0.6, 0.6]), (1.0, [0.8, 0.8, 0.8]), (1.5, [1.4, 1.6, 1.4]), (2.3, [1, 1, 1])]))
        return d
    an.append(anim("nacer", 4.0, nacer, paso=0.05))

    # ---- evolucionar (5.5 s, junto con lo que hace el juego): sube, se hace bolita envuelto en sus alas, gira cada vez más rápido
    #      y late (los latidos caen cuando el juego lanza sus anillos de luz); al final se encoge en un punto de luz
    LATIDOS = (1.0, 2.25, 3.25, 4.0, 4.6, 5.05)

    def evolucionar(t):
        d = vivo(t, T=2.0, alas=0.0, cola=0.0, veces=())
        sube = clave(t, [(0, 0.6), (1.5, 22), (5.5, 22)])
        pon(d, "flota", "pos", [0, sube + 1.2 * sn(t, 0.5) * clave(t, [(0, 0), (1.5, 1), (4.5, 0)]), 0])
        giro = clave(t, [(0, 0), (1.5, 30), (2.5, 220), (3.5, 760), (4.3, 1700), (4.9, 2900), (5.5, 4300)])
        pon(d, "flota", "rot", [0, giro, 0])
        k = clave(t, [(0, 1), (1.5, 0.95), (4.8, 1.0), (5.3, 0.45), (5.5, 0.3)]) + latido(t, LATIDOS, 0.16)
        pon(d, "flota", "scale", [k, k, k])
        bola = clave(t, [(0, 0), (1.3, 1), (5.5, 1)])  # 0 normal · 1 hecho bolita
        pon(d, "cuerpo", "scale", [1 + 0.12 * bola, 1 - 0.2 * bola, 1 + 0.12 * bola])
        pon(d, "cuello", "rot", [45 * bola, 0, 0])
        pon(d, "cabeza", "rot", [35 * bola, 0, 0])
        pon(d, "cola", "rot", [70 * bola, 0, 0])
        pon(d, "cola2", "rot", [60 * bola, 0, 0])
        pon(d, "punta", "rot", [45 * bola, 0, 0])
        tiembla = 4 * sn(t, 0.12) * clave(t, [(0, 0), (3.5, 0), (5.0, 1)])
        pon(d, "ala_r", "rot", [0, 65 * bola, 0])
        pon(d, "ala_l", "rot", [0, -65 * bola, 0])
        pon(d, "ala2_r", "rot", [0, 40 * bola, 0])
        pon(d, "ala2_l", "rot", [0, -40 * bola, 0])
        pon(d, "brazo_r", "rot", [-70 * bola, -30 * bola, 0])
        pon(d, "brazo_l", "rot", [-70 * bola, 30 * bola, 0])
        pon(d, "pie_r", "rot", [-50 * bola, 0, 0])
        pon(d, "pie_l", "rot", [-50 * bola, 0, 0])
        pon(d, "oreja_r", "rot", [-30 * bola, 0, 0])
        pon(d, "oreja_l", "rot", [-30 * bola, 0, 0])
        oj = clave(t, [(0, 1), (1.1, 1), (1.4, 0.1), (5.5, 0.1)])
        pon(d, "ojo_r", "scale", [1, oj, 1])
        pon(d, "ojo_l", "scale", [1, oj, 1])
        c = 1 + latido(t, LATIDOS, 0.5)
        pon(d, "cresta", "scale", [c, c, c])
        pon(d, "halo", "rot", [0, giro * 2, 0])
        return d
    an.append(anim("evolucionar", 5.5, evolucionar, paso=0.05))

    # ---- creció (2.8 s): sale del estallido ya con su cuerpo nuevo, todavía hecho bolita y girando; se abre de golpe, extiende las
    #      alas, alza el cuello y RUGE (le tiemblan las alas), y baja despacio aleteando
    def crecio(t):
        d = vivo(t, T=2.8, alas=0.0, cola=0.0, veces=(2.3,))
        k = clave(t, [(0, 0.3), (0.3, 1.35), (0.55, 0.92), (0.8, 1.06), (1.05, 1.0), (2.8, 1.0)])
        pon(d, "flota", "scale", [k, k, k])
        pon(d, "flota", "pos", [0, clave(t, [(0, 22), (0.4, 25), (1.7, 21), (2.8, 0.6)]), 0])
        pon(d, "flota", "rot", [0, clave(t, [(0, -720), (0.45, 0), (2.8, 0)]), 0])
        abre = clave(t, [(0, 0), (0.15, 0), (0.45, 1), (2.8, 1)])
        bola = 1 - abre
        pon(d, "cuerpo", "scale", clave(t, [(0, [1.12, 0.8, 1.12]), (0.3, [0.9, 1.15, 0.9]), (0.6, [1.05, 0.96, 1.05]), (0.9, [1, 1, 1]), (2.8, [1, 1, 1])]))
        ruge = clave(t, [(0, 0), (0.55, 0), (0.75, 1), (1.7, 1), (2.0, 0), (2.8, 0)])
        tiembla = 4 * sn(t, 0.12) * ruge
        ale = sn(t, 0.55) * clave(t, [(0, 0), (1.8, 0), (2.1, 1), (2.8, 0.7)])
        abiertas = clave(t, [(0, 0), (0.45, 1), (1.8, 1), (2.4, 0.3), (2.8, 0)])
        # (el adulto) despliega las alas enormes, tiemblan y dan un aletazo
        abrir(d, abiertas, arriba=38 + tiembla + 24 * ale, punta=12 + 14 * sn(t, 0.55, -0.2) * abre, barre=-8)
        pon(d, "ala_r", "rot", [0, 65 * bola - 42 * abiertas - 20 * ale, 0])
        pon(d, "ala_l", "rot", [0, -65 * bola + 42 * abiertas + 20 * ale, 0])
        pon(d, "ala2_r", "rot", [0, 40 * bola - 24 * abiertas, 0])
        pon(d, "ala2_l", "rot", [0, -40 * bola + 24 * abiertas, 0])
        pon(d, "cuello", "rot", [45 * bola - 34 * ruge, 0, 0])
        pon(d, "cabeza", "rot", [35 * bola - 18 * ruge, 0, 9 * sn(t, 0.35) * ruge])
        pon(d, "mandibula", "rot", [34 * ruge, 0, 0])
        b = clave(t, [(0, -70), (0.4, 0), (0.6, -40), (1.7, -40), (2.1, 0), (2.8, 0)])
        pon(d, "brazo_r", "rot", [b, 0, 25 * ruge])
        pon(d, "brazo_l", "rot", [b, 0, -25 * ruge])
        pon(d, "pie_r", "rot", [-50 * bola + 10 * abre, 0, 0])
        pon(d, "pie_l", "rot", [-50 * bola + 10 * abre, 0, 0])
        pon(d, "cola", "rot", [70 * bola - 30 * ruge, 14 * sn(t, 0.6) * abre, 0])
        pon(d, "cola2", "rot", [60 * bola - 22 * ruge, 16 * sn(t, 0.6, -0.15) * abre, 0])
        pon(d, "punta", "rot", [45 * bola - 12 * ruge, 20 * sn(t, 0.6, -0.3) * abre, 0])
        o = -30 * bola - 28 * ruge
        pon(d, "oreja_r", "rot", [o, 0, 0])
        pon(d, "oreja_l", "rot", [o, 0, 0])
        oj = clave(t, [(0, 0.1), (0.3, 0.1), (0.42, 1), (2.8, 1)])
        pon(d, "ojo_r", "scale", [1, oj, 1])
        pon(d, "ojo_l", "scale", [1, oj, 1])
        pon(d, "cresta", "scale", clave(t, [(0, [1, 1, 1]), (0.6, [1.5, 1.8, 1.5]), (1.7, [1.25, 1.35, 1.25]), (2.4, [1, 1, 1]), (2.8, [1, 1, 1])]))
        return d
    an.append(anim("crecio", 2.8, crecio, paso=0.05))

    # ---- bailar: se mece de lado a lado con los brazos arriba, brinquitos al ritmo, canta
    def bailar(t):
        d = vivo(t, T=1.0, alas=1.2, cola=1.6, veces=(0.5,), giro_halo=360.0)
        pon(d, "flota", "pos", [0, 0.8 + 0.8 * sn(t, 0.5), 0])
        pon(d, "cuerpo", "rot", [0, 0, 14 * sn(t, 1.0)])
        pon(d, "brazo_r", "rot", [0, 0, 90 + 30 * sn(t, 0.5)])
        pon(d, "brazo_l", "rot", [0, 0, -90 - 30 * sn(t, 0.5, 0.5)])
        pon(d, "pie_r", "rot", [8 + 18 * sn(t, 1.0), 0, 0])
        pon(d, "pie_l", "rot", [8 + 18 * sn(t, 1.0, 0.5), 0, 0])
        pon(d, "cresta", "rot", [0, 0, 10 * sn(t, 1.0, 0.5)])
        pon(d, "cabeza", "rot", [0, 0, 12 * sn(t, 1.0, 0.1)])
        pon(d, "mandibula", "rot", [8 + 6 * sn(t, 0.5), 0, 0])
        pon(d, "oreja_r", "rot", [0, 0, 2 + 8 * sn(t, 0.5)])
        pon(d, "oreja_l", "rot", [0, 0, -2 - 8 * sn(t, 0.5)])
        return d
    an.append(anim("bailar", 1.0, bailar, True, paso=0.05))

    # ---- asustado: encogido, tiembla, se tapa los ojos con las manitas, orejas hacia atrás, cola entre las patas
    def asustado(t):
        d = {}
        pon(d, "flota", "pos", [0.15 * sn(t, 0.1), -1.2, 0])
        pon(d, "cuerpo", "scale", [1.06, 0.9, 1.06])
        pon(d, "brazo_r", "rot", [-80, -35, 0])
        pon(d, "brazo_l", "rot", [-80, 35, 0])
        pon(d, "cresta", "rot", [20, 0, 6 * sn(t, 0.15)])
        pon(d, "cola", "rot", [35, 0, 0])
        pon(d, "cola2", "rot", [22, 0, 0])
        pon(d, "punta", "rot", [10, 8 * sn(t, 0.15), 0])
        pon(d, "ala_r", "rot", [0, 60, 0])
        pon(d, "ala_l", "rot", [0, -60, 0])
        pon(d, "ala2_r", "rot", [0, 35, 0])
        pon(d, "ala2_l", "rot", [0, -35, 0])
        pon(d, "cuello", "rot", [30, 0, 0])
        pon(d, "cabeza", "rot", [25, 0, 0])
        pon(d, "oreja_r", "rot", [-38, 0, 12])
        pon(d, "oreja_l", "rot", [-38, 0, -12])
        pon(d, "ojo_r", "scale", [1, 0.35, 1])
        pon(d, "ojo_l", "scale", [1, 0.35, 1])
        return d
    an.append(anim("asustado", 0.3, asustado, True, paso=0.025))

    # ---- sentado (en la cabeza de su dueño): tranquilo, patitas colgando que se columpian
    def sentado(t):
        d = vivo(t, T=2.4, alas=0.25, cola=0.8, veces=(1.9, 3.6), Ta=0.6, giro_halo=150.0)
        pon(d, "flota", "pos", [0, -1.0, 0])
        pon(d, "pie_r", "rot", [-38 + 12 * sn(t, 1.2), 0, 0])
        pon(d, "pie_l", "rot", [-38 + 12 * sn(t, 1.2, 0.5), 0, 0])
        pon(d, "brazo_r", "rot", [0, 0, 12])
        pon(d, "brazo_l", "rot", [0, 0, -12])
        o = golpe(t, 2.9, 3.2)
        pon(d, "oreja_r", "rot", [-8 * o, 0, 8 * o])
        pon(d, "oreja_l", "rot", [-8 * o, 0, -8 * o])
        return d
    an.append(anim("sentado", 4.8, sentado, True))

    # ================================================================ montado (solo el adulto, ya grande)
    # ---- volar: bate las alas con fuerza (la punta, retrasada), el cuerpo echado hacia adelante, las patas recogidas, la cola ondea
    def volar(t):
        d = vivo(t, T=0.8, alas=0.0, cola=1.6, veces=(0.5,), giro_halo=240.0)
        pon(d, "flota", "pos", [0, 0.8 * sn(t, 0.8, 0.25), 0])
        pon(d, "cuerpo", "rot", [10 + 2 * sn(t, 0.8, 0.25), 0, 0])
        g, g2 = sn(t, 0.8), sn(t, 0.8, -0.2)
        pon(d, "vuelo_r", "rot", [0, 6 + 8 * sn(t, 0.8, 0.25), 4 + 38 * g])
        pon(d, "vuelo_l", "rot", [0, -6 - 8 * sn(t, 0.8, 0.25), -4 - 38 * g])
        pon(d, "vuelo2_r", "rot", [0, -6 + 10 * g2, 24 * g2])
        pon(d, "vuelo2_l", "rot", [0, 6 - 10 * g2, -24 * g2])
        pon(d, "ala_r", "rot", [0, -10 + 30 * g, 0])
        pon(d, "ala_l", "rot", [0, 10 - 30 * g, 0])
        pon(d, "ala2_r", "rot", [0, 20 * g2, 0])
        pon(d, "ala2_l", "rot", [0, -20 * g2, 0])
        pon(d, "cuello", "rot", [-14, 0, 0])
        pon(d, "cabeza", "rot", [4 + 2 * sn(t, 0.8, 0.4), 0, 0])
        pon(d, "brazo_r", "rot", [55, 0, 6])
        pon(d, "brazo_l", "rot", [55, 0, -6])
        pon(d, "pie_r", "rot", [62 + 4 * sn(t, 0.8), 0, 0])
        pon(d, "pie_l", "rot", [62 + 4 * sn(t, 0.8, 0.1), 0, 0])
        mas(d, "cola", "rot", [-12, 0, 0])
        pon(d, "oreja_r", "rot", [-30, 0, 0])
        pon(d, "oreja_l", "rot", [-30, 0, 0])
        pon(d, "cresta", "rot", [-22, 0, 0])
        return d
    an.append(anim("volar", 0.8, volar, True, paso=0.04))

    # ---- planear: alas bien abiertas, aleteo lento y corto; flota subiendo y bajando
    def planear(t):
        d = vivo(t, T=2.4, alas=0.0, cola=0.9, veces=(1.1,), giro_halo=150.0)
        pon(d, "flota", "pos", [0, 1.2 * sn(t, 2.4), 0])
        g, g2 = sn(t, 1.2), sn(t, 1.2, -0.2)
        pon(d, "vuelo_r", "rot", [0, -4, 20 + 14 * g])
        pon(d, "vuelo_l", "rot", [0, 4, -20 - 14 * g])
        pon(d, "vuelo2_r", "rot", [0, -12, 10 * g2])
        pon(d, "vuelo2_l", "rot", [0, 12, -10 * g2])
        pon(d, "ala_r", "rot", [0, -20 + 12 * g, 0])
        pon(d, "ala_l", "rot", [0, 20 - 12 * g, 0])
        pon(d, "brazo_r", "rot", [30, 0, 8])
        pon(d, "brazo_l", "rot", [30, 0, -8])
        pon(d, "pie_r", "rot", [35 + 5 * sn(t, 2.4), 0, 0])
        pon(d, "pie_l", "rot", [35 + 5 * sn(t, 2.4, 0.2), 0, 0])
        pon(d, "cuello", "rot", [-6 + 3 * sn(t, 2.4, 0.1), 0, 0])
        return d
    an.append(anim("planear", 2.4, planear, True))

    # ================= el adulto: andar en cuatro patas y volar montado como un grifo =================
    # Las alas del adulto en vuelo van horizontales (antes iban como velas paradas): «vuelo» rota 90° en X para acostar la membrana
    # hacia atrás; en Z sube (+) o baja (-) el ala; en Y la barre hacia atrás (+); «vuelo2» (la punta) sube con +Y respecto al ala.
    def alas(d, arriba, punta=0.0, barre=0.0):
        alas_adulto(d, arriba, punta, barre)

    def recogido(d, k=1.0):
        """Patas recogidas hacia atrás, como un ave en vuelo."""
        pon(d, "brazo_r", "rot", [62 * k, 0, 8])
        pon(d, "brazo_l", "rot", [62 * k, 0, -8])
        pon(d, "pie_r", "rot", [72 * k, 0, 0])
        pon(d, "pie_l", "rot", [72 * k, 0, 0])

    def plegadas(d, mueve=0.0):
        """Alas plegadas y pegadas a los costados (en el suelo): no parecen velas."""
        alas_adulto(d, PLIEGUE[0] + mueve, punta=PLIEGUE[2], barre=PLIEGUE[1], recoge=ESCALA_PLIEGUE, recoge2=ESCALA_PLIEGUE2)

    # ---- caminar: paso de cuatro patas (diagonales juntas), el lomo se mece, la cola ondea, las alas plegadas
    def caminar(t):
        d = vivo(t, T=2.0, alas=0.0, cola=0.6, veces=(0.7,))
        pon(d, "flota", "pos", [0, 0.6 + 0.35 * sn(t, 0.5), 0])
        pon(d, "cuerpo", "rot", [1.2 * sn(t, 0.5, 0.25), 2.5 * sn(t, 1.0), 2.2 * sn(t, 1.0, 0.25)])
        a, b = 26 * sn(t, 1.0), 26 * sn(t, 1.0, 0.5)
        pon(d, "brazo_r", "rot", [a, 0, 2])
        pon(d, "pie_l", "rot", [a * 0.9, 0, 0])
        pon(d, "brazo_l", "rot", [b, 0, -2])
        pon(d, "pie_r", "rot", [b * 0.9, 0, 0])
        pon(d, "cuello", "rot", [-3 + 3 * sn(t, 0.5, 0.15), -3 * sn(t, 1.0, 0.1), 0])
        pon(d, "cabeza", "rot", [2 * sn(t, 0.5, 0.3), 5 * sn(t, 1.0, 0.2) + 8 * sn(t, 4.0), 0])
        pon(d, "cola", "rot", [2 * sn(t, 0.5), 14 * sn(t, 1.0, -0.1), 0])
        pon(d, "cola2", "rot", [2 * sn(t, 0.5, -0.1), 16 * sn(t, 1.0, -0.25), 0])
        pon(d, "punta", "rot", [3 * sn(t, 0.5, -0.2), 20 * sn(t, 1.0, -0.4), 0])
        plegadas(d, 2 * sn(t, 0.5))
        return d
    an.append(anim("caminar", 1.0, caminar, True, paso=0.05))

    # ---- trotar: galope a saltos (delanteras juntas y luego traseras), el cuerpo se arquea, la cola latiguea
    def trotar(t):
        T = 0.6
        d = vivo(t, T=1.2, alas=0.0, cola=0.6, veces=())
        pon(d, "flota", "pos", [0, 0.6 + 1.3 * max(0.0, sn(t, T, 0.05)), 0])
        pon(d, "cuerpo", "rot", [6 * sn(t, T, 0.25), 0, 0])
        a, b = 40 * sn(t, T), 40 * sn(t, T, 0.45)
        pon(d, "brazo_r", "rot", [a, 0, 4])
        pon(d, "brazo_l", "rot", [a * 0.9 + 4, 0, -4])
        pon(d, "pie_r", "rot", [b, 0, 0])
        pon(d, "pie_l", "rot", [b * 0.9 + 4, 0, 0])
        pon(d, "cuello", "rot", [8 - 6 * sn(t, T, 0.3), 0, 0])
        pon(d, "cabeza", "rot", [-8 + 4 * sn(t, T, 0.4), 0, 0])
        pon(d, "cola", "rot", [-6 + 8 * sn(t, T, -0.1), 8 * sn(t, 2 * T), 0])
        pon(d, "cola2", "rot", [8 * sn(t, T, -0.25), 10 * sn(t, 2 * T, -0.2), 0])
        pon(d, "punta", "rot", [10 * sn(t, T, -0.4), 12 * sn(t, 2 * T, -0.4), 0])
        pon(d, "oreja_r", "rot", [-25, 0, 0])
        pon(d, "oreja_l", "rot", [-25, 0, 0])
        plegadas(d, 8 + 6 * sn(t, T))
        return d
    an.append(anim("trotar", 0.6, trotar, True, paso=0.03))

    # ---- aletear: aletazos fuertes (el ala baja con fuerza y la punta la sigue como un látigo); el cuerpo sube en cada bajada
    def aletear(t):
        T = 0.7
        d = vivo(t, T=1.4, alas=0.0, cola=0.5, veces=(0.4,), giro_halo=300.0)
        g = sn(t, T)
        alas(d, 8 + 46 * g, punta=24 * sn(t, T, -0.15), barre=-6 * sn(t, T, 0.25))
        pon(d, "flota", "pos", [0, 1.0 - 1.1 * sn(t, T, 0.05), 0])
        pon(d, "cuerpo", "rot", [3 + 2.5 * sn(t, T, 0.3), 0, 0])
        pon(d, "cuello", "rot", [14 - 3 * sn(t, T, 0.4), 0, 0])
        pon(d, "cabeza", "rot", [-10 + 2 * sn(t, T, 0.5), 0, 0])
        recogido(d)
        pon(d, "cola", "rot", [-6 + 3 * sn(t, T, -0.1), 6 * sn(t, 2 * T), 0])
        pon(d, "cola2", "rot", [3 * sn(t, T, -0.3), 8 * sn(t, 2 * T, -0.2), 0])
        pon(d, "punta", "rot", [5 * sn(t, T, -0.5), 10 * sn(t, 2 * T, -0.4), 0])
        pon(d, "oreja_r", "rot", [-35, 0, 0])
        pon(d, "oreja_l", "rot", [-35, 0, 0])
        pon(d, "cresta", "rot", [-22, 0, 0])
        return d
    an.append(anim("aletear", 0.7, aletear, True, paso=0.035))

    # ---- deslizar: planea con las alas tendidas, apenas temblando las puntas; se mece un poco de lado
    def deslizar(t):
        T = 2.0
        d = vivo(t, T=T, alas=0.0, cola=0.4, veces=(1.2,), giro_halo=150.0)
        alas(d, 4 + 3 * sn(t, T), punta=5 * sn(t, T / 2, -0.2) + 3 * sn(t, 0.25), barre=8)
        pon(d, "flota", "pos", [0, 0.8 + 0.5 * sn(t, T), 0])
        pon(d, "cuerpo", "rot", [2, 0, 3 * sn(t, T, 0.25)])
        pon(d, "cuello", "rot", [12 + 2 * sn(t, T, 0.1), 0, 0])
        pon(d, "cabeza", "rot", [-9, 6 * sn(t, T, 0.4), 0])
        recogido(d, 0.95)
        pon(d, "cola", "rot", [-5, 7 * sn(t, T, -0.1), 0])
        pon(d, "cola2", "rot", [0, 9 * sn(t, T, -0.25), 0])
        pon(d, "punta", "rot", [0, 12 * sn(t, T, -0.4), 0])
        pon(d, "oreja_r", "rot", [-30, 0, 0])
        pon(d, "oreja_l", "rot", [-30, 0, 0])
        pon(d, "cresta", "rot", [-20, 0, 0])
        return d
    an.append(anim("deslizar", 2.0, deslizar, True, paso=0.05))

    # ---- picada: alas barridas hacia atrás y pegadas, todo estirado como una flecha; la cola tiembla con el viento
    def picada(t):
        T = 0.8
        d = vivo(t, T=T, alas=0.0, cola=0.2, veces=(), giro_halo=420.0)
        alas(d, 14 + 2 * sn(t, 0.2), punta=-12 + 3 * sn(t, 0.15), barre=52)
        pon(d, "flota", "pos", [0, 0.8, 0])
        pon(d, "cuerpo", "rot", [0, 0, 1.5 * sn(t, 0.2)])
        pon(d, "cuello", "rot", [20, 0, 0])
        pon(d, "cabeza", "rot", [-14, 0, 0])
        recogido(d, 1.15)
        pon(d, "cola", "rot", [-8, 3 * sn(t, 0.2), 0])
        pon(d, "cola2", "rot", [0, 4 * sn(t, 0.16, -0.2), 0])
        pon(d, "punta", "rot", [0, 7 * sn(t, 0.13, -0.4), 0])
        pon(d, "oreja_r", "rot", [-45, 0, 0])
        pon(d, "oreja_l", "rot", [-45, 0, 0])
        pon(d, "cresta", "rot", [-30, 0, 0])
        return d
    an.append(anim("picada", 0.8, picada, True, paso=0.04))

    # ---- cernerse: casi parado en el aire, erguido, aletazos amplios de adelante hacia atrás y las patas colgando
    def cernerse(t):
        T = 0.55
        d = vivo(t, T=1.1, alas=0.0, cola=0.6, veces=(0.3,), giro_halo=240.0)
        g = sn(t, T)
        alas(d, 12 + 50 * g, punta=26 * sn(t, T, -0.15), barre=-18 + 22 * sn(t, T, 0.25))
        pon(d, "flota", "pos", [0, 1.2 - 1.0 * sn(t, T, 0.05), 0])
        pon(d, "cuerpo", "rot", [-12 + 3 * sn(t, T, 0.3), 0, 0])
        pon(d, "cuello", "rot", [-4, 0, 0])
        pon(d, "cabeza", "rot", [16, 0, 0])
        pon(d, "brazo_r", "rot", [-12 + 10 * sn(t, T, 0.2), 0, 10])
        pon(d, "brazo_l", "rot", [-12 + 10 * sn(t, T, 0.3), 0, -10])
        pon(d, "pie_r", "rot", [14 + 6 * sn(t, T, 0.4), 0, 0])
        pon(d, "pie_l", "rot", [14 + 6 * sn(t, T, 0.5), 0, 0])
        pon(d, "cola", "rot", [16 + 4 * sn(t, T), 10 * sn(t, 2 * T), 0])
        pon(d, "cola2", "rot", [8 * sn(t, T, -0.2), 12 * sn(t, 2 * T, -0.2), 0])
        return d
    an.append(anim("cernerse", 0.55, cernerse, True, paso=0.025))

    # ---- despegar (una vez): se agacha, se impulsa con las patas y da un aletazo enorme hacia abajo
    def despegar(t):
        d = vivo(t, T=1.2, alas=0.0, cola=0.3, veces=())
        arriba = clave(t, [(0, 10), (0.18, 70), (0.42, -40), (0.6, 20)])
        alas(d, arriba, punta=clave(t, [(0, 0), (0.2, 30), (0.45, -25), (0.6, 10)]), barre=clave(t, [(0, 0), (0.2, -15), (0.45, 10), (0.6, 0)]))
        pon(d, "flota", "pos", [0, clave(t, [(0, 0.6), (0.16, -1.8), (0.3, 1.5), (0.6, 1.0)]), 0])
        pon(d, "cuerpo", "rot", [clave(t, [(0, 0), (0.16, 8), (0.32, -18), (0.6, 2)]), 0, 0])
        pon(d, "cuello", "rot", [clave(t, [(0, 0), (0.16, 10), (0.35, -10), (0.6, 12)]), 0, 0])
        k = clave(t, [(0, 0), (0.16, -0.3), (0.32, 1.1), (0.6, 1.0)])
        pon(d, "brazo_r", "rot", [62 * k, 0, 8])
        pon(d, "brazo_l", "rot", [62 * k, 0, -8])
        pon(d, "pie_r", "rot", [72 * k, 0, 0])
        pon(d, "pie_l", "rot", [72 * k, 0, 0])
        pon(d, "cola", "rot", [clave(t, [(0, 0), (0.2, 15), (0.45, -15), (0.6, -6)]), 0, 0])
        return d
    an.append(anim("despegar", 0.6, despegar, False, paso=0.03))

    # ---- quieto (el adulto en el suelo): como «idle», pero con las alas plegadas pegadas al cuerpo
    def quieto(t):
        d = idle(t)
        plegadas(d, 1.5 * sn(t, 3.0))
        pon(d, "flota", "pos", [0, 0.3 + 0.25 * sn(t, 3.0), 0])
        return d
    an.append(anim("quieto", 6.0, quieto, True))

    # ================================================================ gestos (de vez en cuando, cuando está tranquilo)
    # ---- estirarse y bostezar: baja el pecho, alza la cola, abre las alas hasta la punta, bosteza con los ojos cerrados
    def estirar(t):
        d = vivo(t, T=2.4, alas=0.0, cola=0.3)
        k = clave(t, [(0, 0), (0.6, 1), (1.6, 1), (2.4, 0)])
        mas(d, "cuerpo", "rot", [12 * k, 0, 0])
        pon(d, "cuerpo", "scale", [1 - 0.04 * k, 1 - 0.05 * k, 1 + 0.12 * k])
        pon(d, "cola", "rot", [-30 * k, 0, 0])
        pon(d, "cola2", "rot", [-24 * k, 0, 0])
        pon(d, "punta", "rot", [-16 * k, 10 * sn(t, 0.6) * k, 0])
        pon(d, "brazo_r", "rot", [-45 * k, 0, 6])
        pon(d, "brazo_l", "rot", [-45 * k, 0, -6])
        pon(d, "pie_r", "rot", [30 * k, 0, 0])
        pon(d, "pie_l", "rot", [30 * k, 0, 0])
        pon(d, "vuelo_r", "rot", [0, -12 * k, 38 * k])
        pon(d, "vuelo_l", "rot", [0, 12 * k, -38 * k])
        pon(d, "vuelo2_r", "rot", [0, -26 * k, 0])
        pon(d, "vuelo2_l", "rot", [0, 26 * k, 0])
        pon(d, "ala_r", "rot", [0, -38 * k, 0])
        pon(d, "ala_l", "rot", [0, 38 * k, 0])
        pon(d, "ala2_r", "rot", [0, -20 * k, 0])
        pon(d, "ala2_l", "rot", [0, 20 * k, 0])
        pon(d, "cuello", "rot", [-22 * k, 0, 0])
        pon(d, "cabeza", "rot", [-14 * k, 0, 0])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.5, 4), (0.9, 34), (1.5, 34), (1.9, 0), (2.4, 0)]), 0, 0])
        oj = clave(t, [(0, 1), (0.6, 0.12), (1.7, 0.12), (2.0, 1), (2.4, 1)])
        pon(d, "ojo_r", "scale", [1, oj, 1])
        pon(d, "ojo_l", "scale", [1, oj, 1])
        pon(d, "oreja_r", "rot", [-22 * k, 0, 8 * k])
        pon(d, "oreja_l", "rot", [-22 * k, 0, -8 * k])
        return d
    an.append(anim("estirar", 2.4, estirar, paso=0.05))

    # ---- sacudirse (como un perrito mojado): el cuerpo y la cabeza van y vienen rápido y se va calmando
    def sacudir(t):
        d = vivo(t, T=1.2, alas=0.4, cola=0.0)
        fuerza = golpe(t, 0.05, 1.1)
        w = sn(t, 0.16) * fuerza
        mas(d, "cuerpo", "rot", [0, 0, 16 * w])
        pon(d, "cabeza", "rot", [0, 0, -26 * sn(t, 0.16, 0.12) * fuerza])
        pon(d, "oreja_r", "rot", [0, 0, 30 * sn(t, 0.16, 0.3) * fuerza])
        pon(d, "oreja_l", "rot", [0, 0, 30 * sn(t, 0.16, 0.3) * fuerza])
        pon(d, "cola", "rot", [0, 26 * sn(t, 0.16, -0.2) * fuerza, 0])
        pon(d, "cola2", "rot", [0, 30 * sn(t, 0.16, -0.4) * fuerza, 0])
        pon(d, "punta", "rot", [0, 34 * sn(t, 0.16, -0.6) * fuerza, 0])
        pon(d, "cresta", "rot", [0, 0, -20 * sn(t, 0.16, 0.2) * fuerza])
        pon(d, "cresta2", "rot", [0, 0, -24 * sn(t, 0.16, 0.05) * fuerza])
        pon(d, "vuelo_r", "rot", [0, 20 * fuerza, -10 * fuerza + 10 * w])
        pon(d, "vuelo_l", "rot", [0, -20 * fuerza, 10 * fuerza + 10 * w])
        pon(d, "ala_r", "rot", [0, 30 * w, 0])
        pon(d, "ala_l", "rot", [0, 30 * w, 0])
        oj = 1 - 0.85 * (1 if fuerza > 0.15 else 0)
        pon(d, "ojo_r", "scale", [1, oj, 1])
        pon(d, "ojo_l", "scale", [1, oj, 1])
        return d
    an.append(anim("sacudir", 1.2, sacudir, paso=0.04))

    # ---- curioso: estira el cuello, ladea la cabeza a un lado y al otro, para las orejas y parpadea
    def curioso(t):
        d = vivo(t, T=2.0, alas=0.6, veces=(0.7, 1.5))
        k = clave(t, [(0, 0), (0.35, 1), (1.65, 1), (2.0, 0)])
        lado = clave(t, [(0, 0), (0.4, 20), (0.95, 20), (1.25, -16), (1.7, -16), (2.0, 0)])
        pon(d, "cuello", "rot", [-12 * k, 0, 0])
        pon(d, "cabeza", "rot", [-4 * k, lado * 0.3, lado])
        pon(d, "oreja_r", "rot", [10 * k, 0, -6 * k + 8 * golpe(t, 1.0, 1.25)])
        pon(d, "oreja_l", "rot", [10 * k, 0, 6 * k - 8 * golpe(t, 0.45, 0.7)])
        pon(d, "punta", "rot", [0, 22 * sn(t, 0.5), 0])
        return d
    an.append(anim("curioso", 2.0, curioso, paso=0.05))

    # ---- menear la cola: contento sin brincar; la cola a toda prisa, el cuerpo se contonea, jadea
    def colita(t):
        d = vivo(t, T=1.6, alas=1.2, cola=0.0, veces=(1.1,))
        k = golpe(t, 0.0, 1.6) ** 0.5
        pon(d, "cola", "rot", [-14 * k, 30 * sn(t, 0.2) * k, 0])
        pon(d, "cola2", "rot", [-8 * k, 34 * sn(t, 0.2, -0.18) * k, 0])
        pon(d, "punta", "rot", [0, 38 * sn(t, 0.2, -0.36) * k, 0])
        mas(d, "cuerpo", "rot", [0, 6 * sn(t, 0.2, 0.5) * k, 5 * sn(t, 0.4) * k])
        pon(d, "flota", "pos", [0, 0.6 + 0.5 * abs(sn(t, 0.8)) * k, 0])
        pon(d, "mandibula", "rot", [(10 + 4 * sn(t, 0.2)) * k, 0, 0])
        pon(d, "oreja_r", "rot", [0, 0, 8 * k])
        pon(d, "oreja_l", "rot", [0, 0, -8 * k])
        return d
    an.append(anim("colita", 1.6, colita, paso=0.04))

    # ---- echado (6 s, en bucle): se acuesta en el suelo con las patas recogidas y la cabeza sobre ellas; respira despacio, la cola
    #      se mece y de vez en cuando da un coletazo; parpadea, mueve una oreja y a veces levanta la cabeza a mirar
    def echado(t):
        b = sn(t, 3.0)
        d = {}
        mira = golpe(t, 3.6, 4.8)
        pon(d, "flota", "pos", [0, -2.6 + 0.12 * b, 0])
        pon(d, "cuerpo", "rot", [4, 0, 0])
        pon(d, "cuerpo", "scale", [1.02 + 0.02 * b, 0.97 - 0.03 * b, 1.02 + 0.02 * b])
        for lado, s_ in (("r", 1), ("l", -1)):
            pon(d, f"brazo_{lado}", "rot", [-70, 0, 6 * s_])
            pon(d, f"pie_{lado}", "rot", [-80, 0, 10 * s_])
            pon(d, f"ala_{lado}", "rot", [0, 55 * s_, 6 * s_])
            pon(d, f"ala2_{lado}", "rot", [0, 25 * s_, 0])
            pon(d, f"vuelo_{lado}", "rot", [0, 50 * s_, (-26 + 2 * b) * s_])
            pon(d, f"vuelo2_{lado}", "rot", [0, 35 * s_, 0])
        pon(d, "cuello", "rot", [22 - 26 * mira, 0, 0])
        pon(d, "cabeza", "rot", [16 - 22 * mira + 1.5 * b, 20 * mira * sn(t, 1.2), 4])
        ojos = 1 - 0.88 * golpe(t, 1.5, 1.68) - 0.88 * golpe(t, 5.1, 5.28)
        pon(d, "ojo_r", "scale", [1, ojos, 1])
        pon(d, "ojo_l", "scale", [1, ojos, 1])
        pon(d, "oreja_r", "rot", [0, 0, 10 - 18 * golpe(t, 2.4, 2.7)])
        pon(d, "oreja_l", "rot", [0, 0, -10])
        coletazo = golpe(t, 4.9, 5.4)
        pon(d, "cola", "rot", [6, 26 + 12 * sn(t, 3.0) - 40 * coletazo, 0])
        pon(d, "cola2", "rot", [0, 22 + 14 * sn(t, 3.0, -0.2) - 35 * coletazo, 0])
        pon(d, "punta", "rot", [0, 18 + 20 * sn(t, 3.0, -0.4) - 30 * coletazo, 0])
        pon(d, "mandibula", "rot", [2 + 2 * b + 14 * golpe(t, 0.4, 0.9), 0, 0])
        pon(d, "halo", "rot", [0, 60 * t, 0])
        return d
    an.append(anim("echado", 6.0, echado, True, paso=0.05))

    # ---- ataque (0.55 s): se encoge hacia atrás, se lanza hacia adelante con la boca abierta y las garras, y regresa
    def ataque(t):
        d = vivo(t, T=0.55, alas=1.8, veces=())
        z = clave(t, [(0, 0), (0.15, 2.5), (0.28, -6), (0.4, -4), (0.55, 0)])
        pon(d, "flota", "pos", [0, clave(t, [(0, 0.6), (0.15, 0), (0.28, 1.4), (0.55, 0.6)]), z])
        pon(d, "cuerpo", "rot", [clave(t, [(0, 0), (0.15, -12), (0.28, 22), (0.42, 14), (0.55, 0)]), 0, 0])
        pon(d, "cuerpo", "scale", clave(t, [(0, [1, 1, 1]), (0.15, [1.12, 0.88, 1.12]), (0.28, [0.92, 1.08, 0.92]), (0.55, [1, 1, 1])]))
        pon(d, "cuello", "rot", [clave(t, [(0, 0), (0.15, 18), (0.28, -26), (0.45, -10), (0.55, 0)]), 0, 0])
        pon(d, "cabeza", "rot", [clave(t, [(0, 0), (0.15, 10), (0.28, -14), (0.55, 0)]), 0, 0])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.15, 30), (0.27, 34), (0.32, 0), (0.55, 0)]), 0, 0])
        br = clave(t, [(0, [0, 0, 0]), (0.15, [-60, 0, 10]), (0.3, [70, 0, 5]), (0.55, [0, 0, 0])])
        pon(d, "brazo_r", "rot", br)
        pon(d, "brazo_l", "rot", [br[0], 0, -br[2]])
        pon(d, "cola", "rot", [clave(t, [(0, 0), (0.15, 20), (0.3, -25), (0.55, 0)]), 0, 0])
        o = clave(t, [(0, 0), (0.15, -30), (0.55, 0)])
        pon(d, "oreja_r", "rot", [o, 0, 0])
        pon(d, "oreja_l", "rot", [o, 0, 0])
        return d
    an.append(anim("ataque", 0.55, ataque, paso=0.025))

    # ---- lanzar (1.0 s): toma aire (pecho inflado, alas atrás, cuello hacia atrás) y suelta su poder de golpe hacia adelante
    def lanzar(t):
        d = vivo(t, T=1.0, alas=0.0, veces=())
        pon(d, "flota", "pos", [0, clave(t, [(0, 0.6), (0.45, 2.2), (0.55, 1.0), (1.0, 0.6)]), clave(t, [(0, 0), (0.45, 2), (0.55, -2.5), (1.0, 0)])])
        pon(d, "cuerpo", "scale", clave(t, [(0, [1, 1, 1]), (0.45, [1.18, 1.12, 1.1]), (0.55, [0.92, 0.95, 1.08]), (0.8, [1, 1, 1]), (1.0, [1, 1, 1])]))
        pon(d, "cuerpo", "rot", [clave(t, [(0, 0), (0.45, -18), (0.55, 16), (0.85, 6), (1.0, 0)]), 0, 0])
        pon(d, "cuello", "rot", [clave(t, [(0, 0), (0.45, 30), (0.55, -30), (0.85, -20), (1.0, 0)]), 0, 0])
        pon(d, "cabeza", "rot", [clave(t, [(0, 0), (0.45, 12), (0.55, -18), (1.0, 0)]), 0, 0])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.45, 6), (0.55, 38), (0.85, 38), (1.0, 0)]), 0, 0])
        al = clave(t, [(0, 0), (0.45, 45), (0.55, -50), (0.85, -40), (1.0, 0)])
        pon(d, "ala_r", "rot", [0, al, 0])
        pon(d, "ala_l", "rot", [0, -al, 0])
        v = clave(t, [(0, [0, 0, 0]), (0.45, [0, 40, -30]), (0.55, [0, -15, 50]), (0.85, [0, -10, 40]), (1.0, [0, 0, 0])])
        # (el adulto) abre las alas de golpe y las sacude
        abrir(d, clave(t, [(0, 0), (0.35, 0.5), (0.55, 1), (1.0, 1), (1.3, 0)]), arriba=30 + v[2] * 0.4, punta=10, barre=-6)
        pon(d, "cresta", "scale", clave(t, [(0, [1, 1, 1]), (0.45, [1.4, 1.6, 1.4]), (0.7, [1.1, 1.2, 1.1]), (1.0, [1, 1, 1])]))
        pon(d, "cola", "rot", [clave(t, [(0, 0), (0.45, -30), (0.6, 20), (1.0, 0)]), 0, 0])
        o = clave(t, [(0, 0), (0.45, -35), (1.0, 0)])
        pon(d, "oreja_r", "rot", [o, 0, 0])
        pon(d, "oreja_l", "rot", [o, 0, 0])
        return d
    an.append(anim("lanzar", 1.0, lanzar, paso=0.025))

    # ---- herido (0.4 s): se echa para atrás de golpe, cierra los ojos y sacude la cabeza
    def herido(t):
        d = vivo(t, T=0.4, alas=0.6, veces=())
        pon(d, "flota", "pos", [0, clave(t, [(0, 0.6), (0.08, 1.4), (0.4, 0.6)]), clave(t, [(0, 0), (0.08, 3), (0.4, 0)])])
        pon(d, "cuerpo", "rot", [clave(t, [(0, 0), (0.08, -20), (0.4, 0)]), 0, clave(t, [(0, 0), (0.15, 8), (0.25, -6), (0.4, 0)])])
        pon(d, "cabeza", "rot", [clave(t, [(0, 0), (0.08, -18), (0.4, 0)]), clave(t, [(0, 0), (0.15, 15), (0.25, -15), (0.4, 0)]), 0])
        ojos = clave(t, [(0, 1), (0.06, 0.15), (0.3, 0.15), (0.4, 1)])
        pon(d, "ojo_r", "scale", [1, ojos, 1])
        pon(d, "ojo_l", "scale", [1, ojos, 1])
        o = clave(t, [(0, 0), (0.08, -40), (0.4, 0)])
        pon(d, "oreja_r", "rot", [o, 0, 0])
        pon(d, "oreja_l", "rot", [o, 0, 0])
        return d
    an.append(anim("herido", 0.4, herido, paso=0.02))

    # ---- desmayo (2.0 s, se queda así): se tambalea, cierra los ojos y cae de lado, con las alas caídas
    def desmayo(t):
        d = {}
        caida = clave(t, [(0, 0), (0.5, 0.15), (0.9, 0.4), (1.3, 1), (2.0, 1)])
        bam = golpe(t, 1.25, 1.5)
        pon(d, "flota", "pos", [0, 0.6 - 2.6 * caida + 0.6 * bam, 0])
        pon(d, "flota", "rot", [0, clave(t, [(0, 0), (0.5, 18), (0.9, -12), (1.3, 0), (2.0, 0)]), 0])
        pon(d, "cuerpo", "rot", [clave(t, [(0, 0), (0.9, -10), (1.3, 0), (2.0, 0)]), 0, 82 * caida])
        pon(d, "cuerpo", "scale", [1 + 0.06 * bam, 1 - 0.08 * bam, 1 + 0.06 * bam])
        ojos = clave(t, [(0, 1), (0.4, 0.6), (0.7, 1), (0.9, 0.12), (2.0, 0.12)])
        pon(d, "ojo_r", "scale", [1, ojos, 1])
        pon(d, "ojo_l", "scale", [1, ojos, 1])
        pon(d, "cuello", "rot", [20 * caida, 0, 0])
        pon(d, "cabeza", "rot", [10 * caida, clave(t, [(0, 0), (0.5, 15), (0.9, -15), (1.3, 0), (2.0, 0)]), 15 * caida])
        pon(d, "mandibula", "rot", [10 * caida, 0, 0])
        for lado, s_ in (("r", 1), ("l", -1)):
            pon(d, f"ala_{lado}", "rot", [0, 50 * caida * s_, 0])
            pon(d, f"vuelo_{lado}", "rot", [0, 45 * caida * s_, -35 * caida * s_])
            pon(d, f"oreja_{lado}", "rot", [-10 * caida, 0, 25 * caida * s_])
            pon(d, f"brazo_{lado}", "rot", [20 * caida, 0, 20 * caida * s_])
        pon(d, "cola", "rot", [0, 25 * caida, 0])
        pon(d, "cola2", "rot", [0, 20 * caida, 0])
        pon(d, "halo", "rot", [0, 300 * t, 0])
        return d
    an.append(anim("desmayo", 2.0, desmayo, paso=0.04))

    # ---- rugido de victoria (1.6 s): se yergue, alza la cabeza al cielo con la boca bien abierta, abre las alas de par en par y da
    #      dos aletazos, la cresta se inflama y la cola latiguea de lado a lado; luego vuelve con orgullo
    def rugido(t):
        d = vivo(t, T=1.6, alas=0.0, veces=())
        sube = clave(t, [(0, 0), (0.35, 1), (1.25, 1), (1.6, 0)])
        temb = math.sin(t * 70) * 1.2 * golpe(t, 0.45, 1.2)
        pon(d, "flota", "pos", [0, 0.6 + 0.5 * sube, -1.5 * sube])
        pon(d, "cuerpo", "rot", [-24 * sube + temb, 0, 0])
        pon(d, "cuerpo", "scale", clave(t, [(0, [1, 1, 1]), (0.35, [1.08, 1.1, 1.08]), (1.25, [1.08, 1.1, 1.08]), (1.6, [1, 1, 1])]))
        pon(d, "cuello", "rot", [-30 * sube + temb, 0, 0])
        pon(d, "cabeza", "rot", [-22 * sube, clave(t, [(0, 0), (0.6, 0), (0.85, 8), (1.1, -8), (1.3, 0), (1.6, 0)]), 0])
        pon(d, "mandibula", "rot", [clave(t, [(0, 0), (0.3, 8), (0.45, 42), (1.15, 40), (1.35, 0), (1.6, 0)]), 0, 0])
        bate = clave(t, [(0, 0), (0.35, 0), (0.55, 1), (0.75, -0.6), (0.95, 1), (1.15, -0.4), (1.4, 0), (1.6, 0)])
        for lado, s_ in (("r", 1), ("l", -1)):
            pon(d, f"ala_{lado}", "rot", [0, (-35 * sube - 25 * bate) * s_, 0])

            pon(d, f"brazo_{lado}", "rot", [-45 * sube, 0, 15 * sube * s_])
            pon(d, f"oreja_{lado}", "rot", [-40 * sube, 0, 0])
        pon(d, "cresta", "scale", clave(t, [(0, [1, 1, 1]), (0.45, [1.5, 1.8, 1.5]), (1.2, [1.35, 1.6, 1.35]), (1.6, [1, 1, 1])]))
        pon(d, "cola", "rot", [12 * sube, 35 * math.sin(t * 9) * sube, 0])
        pon(d, "cola2", "rot", [0, 30 * math.sin(t * 9 - 0.8) * sube, 0])
        pon(d, "halo", "rot", [0, 220 * t, 0])
        abrir(d, sube, arriba=28 + 32 * bate, punta=10 + 16 * bate, barre=-10)
        return d
    an.append(anim("rugido", 1.6, rugido, paso=0.04))

    ruta = os.path.join(A, "animations", "spiritling.animation.json")
    save_anims("spiritling", an, ruta)
    with open(ruta) as f:  # sin sangrías: son muchas llaves (una cada décima de segundo) y así pesa la tercera parte
        todo = json.load(f)
    with open(ruta, "w") as f:
        json.dump(todo, f, separators=(",", ":"))
    return len(an)


def main():
    for e in ELEMENTOS:
        for f in (0, 1, 2):
            tam = modelo(e, f)
            print(f"  {e}_{f}: textura {tam[0]}x{tam[1]}")
    n = animaciones()
    print(f"espiritines listos: 18 modelos y {n} animaciones")


if __name__ == "__main__":
    main()
