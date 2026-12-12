#!/usr/bin/env python3
"""Los espiritines: seis compañeros elementales, cada uno en tres edades (bebé, joven y adulto).

    python3 spiritlings/herramientas/espiritines.py

Todos comparten esqueleto (los mismos nombres de hueso), así que comparten animaciones: `animations/spiritling.animation.json`.
Salen 18 modelos `geo/spiritling_<elemento>_<forma>.geo.json` (forma 0 = cría, 1 = evolucionado, 2 = forma final) con su textura en
`textures/entity/`. El frente mira a -z. Huesos: root > flota > cuerpo > (ojo_r, ojo_l, brazo_r, brazo_l, pie_r, pie_l, cresta >
cresta2, cola > cola2, ala_r, ala_l, halo), y además cuello > cabeza (joven y adulto: ahí van ojos, cresta y halo) y
vuelo_r / vuelo_l (las alas grandes del adulto). Todos los huesos existen en todas las edades (vacíos si no se usan).
"""
import json
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
from geo import Anim, Creature, save_anims  # noqa: E402

A = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "spiritlings")
S = "easeInOutSine"
C = "catmullrom"

ELEMENTOS = ["fuego", "agua", "tierra", "aire", "luz", "sombra"]
# cuerpo, panza, oscuro (contorno y patitas), acento (cresta y cola), brillo (lo que resplandece)
PALETAS = {
    "fuego": ((240, 108, 48), (255, 222, 140), (150, 44, 28), (255, 170, 40), (255, 240, 150)),
    "agua": ((66, 150, 236), (196, 234, 255), (30, 78, 160), (110, 214, 255), (220, 250, 255)),
    "tierra": ((112, 184, 84), (226, 244, 176), (52, 104, 48), (72, 150, 60), (255, 150, 190)),
    "aire": ((222, 228, 250), (255, 255, 255), (140, 150, 196), (188, 204, 250), (255, 255, 255)),
    "luz": ((255, 214, 86), (255, 246, 204), (196, 138, 30), (255, 236, 130), (255, 255, 220)),
    "sombra": ((92, 62, 150), (190, 160, 235), (44, 26, 84), (160, 107, 255), (226, 208, 255)),
}


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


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


def modelo(elemento, forma):
    """forma 0 = BEBÉ (una bolita con ojotes), 1 = JOVEN (ya tiene cuerpo, cabeza aparte, hocico, cuatro patas, alitas y púas),
    2 = ADULTO (cuello, hocico largo, cuernos, patas con garras, alas grandes, cola larga): que se note que creció."""
    cuerpo_c, panza_c, oscuro, acento, brillo = PALETAS[elemento]
    grande = forma >= 1
    mayor = forma == 2
    if grande:
        # al crecer, colores un poco más vivos y profundos (y de adulto, más)
        cuerpo_c = mix(cuerpo_c, oscuro, 0.2 if mayor else 0.12)
    c = Creature(f"geometry.spiritlings.{elemento}_{forma}", 64 if forma == 0 else 128, 64 if forma == 0 else 128,
                 seed=11 + ELEMENTOS.index(elemento) * 7 + forma)

    def marca(x, y, w, h):
        """Las manchitas del lomo y los costados, distintas en cada elemento."""
        if elemento == "fuego":
            return (x + y) % 3 == 0 and y < h - 2
        if elemento == "agua":
            return y % 3 == 1 and (x + y // 3) % 2 == 0
        if elemento == "tierra":
            return (x * 7 + y * 5) % 11 < 2
        if elemento == "aire":
            return y % 4 == 1 and 0 < x < w - 1
        if elemento == "sombra":
            return (x + 2 * y) % 5 == 0 and y > 0
        return (x * 5 + y * 3) % 13 == 0

    fuerza_marca = 0.5 if mayor else 0.35 if grande else 0.22

    def piel(face, x, y, w, h):
        """Piel con sus marcas, panza clara abajo."""
        if face == "bottom":
            return panza_c
        base = cuerpo_c
        if face == "top":
            base = mix(cuerpo_c, (255, 255, 255), 0.10)
        elif y >= h - 2:
            base = mix(cuerpo_c, oscuro, 0.22)  # sombra abajo
        if marca(x, y, w, h):
            return mix(base, oscuro if elemento != "aire" else acento, fuerza_marca)
        return base

    def cuerpo(face, x, y, w, h):
        # (bebé) panza clara al frente y abajo; lomo con sus marcas; cachetes rosados y boquita
        if face == "front":
            if y == h - 3 and x in (3, 4):
                return oscuro  # boquita
            if y >= h - 3 and 1 <= x <= w - 2:
                return panza_c
            if y == h - 3 and x in (0, w - 1):
                return mix(cuerpo_c, (255, 120, 150), 0.6)  # cachetes
            return cuerpo_c
        return piel(face, x, y, w, h)

    def torso(face, x, y, w, h):
        # (joven y adulto) pecho claro al frente y panza clara abajo; de adulto, un emblema que brilla en el pecho
        if face == "front":
            if mayor and abs(x - (w - 1) / 2) < 1.1 and 2 <= y <= 3:
                return brillo + (254,)
            if y >= 1 and 1 <= x <= w - 2:
                return panza_c
            return cuerpo_c
        if face in ("left", "right") and y >= h - 2 and mayor:
            return mix(panza_c, cuerpo_c, 0.35)
        return piel(face, x, y, w, h)

    def cabeza(face, x, y, w, h):
        # cachetes de joven; la gema de la frente; lo demás, piel
        if face == "front":
            if y == 0 and abs(x - (w - 1) / 2) < (1.6 if mayor else 1.1):
                return brillo + (254,)  # la gema de la frente
            if not mayor and y == h - 2 and x in (0, w - 1):
                return mix(cuerpo_c, (255, 120, 150), 0.6)
            return cuerpo_c
        return piel(face, x, y, w, h)

    def hocico(face, x, y, w, h):
        if face == "front":
            if y == 0 and x in (0, w - 1):
                return oscuro  # narices
            if y == h - 1 and 0 < x < w - 1:
                return oscuro  # boca
            return panza_c
        if face == "bottom" or y >= h - 1:
            return panza_c
        return mix(cuerpo_c, panza_c, 0.35)

    def ojo(face, x, y, w, h):
        # ojo grande y oscuro con dos brillos (de adulto, más rasgado y con el color de su elemento)
        if (x, y) == (0, 0):
            return (255, 255, 255, 254)
        if (x, y) == (w - 1, h - 1):
            return mix((40, 40, 70), brillo, 0.5 if not mayor else 0.85) + (254,)
        return (26, 22, 40, 254)

    def patita(face, x, y, w, h):
        return oscuro if (face == "bottom" or y >= h - 1) else mix(cuerpo_c, oscuro, 0.25)

    def garra(face, x, y, w, h):
        # la pata de adulto: dedos claros al frente
        if face == "front" and y >= h - 1:
            return brillo + (254,) if x % 2 == 0 else oscuro
        return oscuro if (face == "bottom" or y >= h - 1) else mix(cuerpo_c, oscuro, 0.3)

    def liso(col, punta=None):
        def f(face, x, y, w, h):
            if punta is not None and (face == "top" or y == 0 and face != "bottom"):
                return punta + (254,)
            return col + (254,) if punta is not None else col
        return f

    def degradado(abajo, arriba):
        def f(face, x, y, w, h):
            if face == "top":
                return arriba + (254,)
            if face == "bottom":
                return abajo + (254,)
            return mix(arriba, abajo, y / max(1, h - 1)) + (254,)
        return f

    # ---- el cuerpo de cada edad. Los adornos de cada elemento (cresta, cola, alas, halo) están dibujados una sola vez, con las
    # medidas del bebé; "anclas" dice dónde y qué tan grandes van en esta edad: {hueso: (dónde va en el bebé, dónde va aquí, tamaño)}
    c.bone("root", [0, 0, 0])
    c.bone("flota", [0, 0, 0], "root")
    lados = ((-1, "r"), (1, "l"))
    if forma == 0:
        c.bone("cuerpo", [0, 6, 0], "flota")
        c.bone("cuello", [0, 8, 0], "cuerpo")
        c.bone("cabeza", [0, 8, 0], "cuello")
        c.part("cuerpo", [-4, 2.5, -3.5], [8, 7, 7], cuerpo)
        for s, lado in lados:
            c.bone(f"ojo_{lado}", [2 * s, 6.5, -3.55], "cuerpo")
            c.plane(f"ojo_{lado}", [2 * s - 1, 5.5, -3.56], 2, 3, ojo)
            c.bone(f"brazo_{lado}", [4 * s, 5.5, -0.5], "cuerpo")
            c.part(f"brazo_{lado}", [(4 if s > 0 else -5.5), 3.5, -1.5], [1.5, 2.5, 2], patita)
            if lado == "r":
                # donde va lo que lleve en la manita (lo dibuja EspiritinRenderer, de frente y derechito)
                c.bone("objeto", [-6.6, 5.0, -2.6], "brazo_r")
            c.bone(f"pie_{lado}", [2 * s, 2.5, -0.5], "cuerpo")
            c.part(f"pie_{lado}", [2 * s - 1.25, 1.0, -2.5], [2.5, 1.5, 3.5], patita)
        testa, rabo, k_testa, k_rabo, k_ala = [0, 9.5, 0], [0, 5, 3.5], 1.0, 1.0, 1.0
        hombro = {-1: [-4, 6.5, 1.5], 1: [4, 6.5, 1.5]}
        padre_testa = "cuerpo"
    elif forma == 1:
        # JOVEN: cuerpo alargado, cabeza grande aparte con hocico, cuatro patas, púas en el lomo
        c.bone("cuerpo", [0, 5.5, 1], "flota")
        c.part("cuerpo", [-3.5, 2.5, -3], [7, 6, 8], torso)
        c.bone("cuello", [0, 8, -2.5], "cuerpo")
        c.bone("cabeza", [0, 8.5, -3], "cuello")
        c.part("cabeza", [-4, 8, -7.5], [8, 6.5, 6.5], cabeza)
        c.part("cabeza", [-2, 8.3, -9], [4, 2.5, 1.5], hocico)
        for s, lado in lados:
            c.bone(f"ojo_{lado}", [2.1 * s, 12, -7.55], "cabeza")
            c.plane(f"ojo_{lado}", [2.1 * s - 1, 10.8, -7.56], 2, 3, ojo)
            c.bone(f"brazo_{lado}", [3.2 * s, 4.5, -1.5], "cuerpo")
            c.part(f"brazo_{lado}", [(2.6 if s > 0 else -4.6), 0.5, -2.8], [2, 4, 2.5], patita)
            c.bone(f"pie_{lado}", [3.2 * s, 4.5, 3.5], "cuerpo")
            c.part(f"pie_{lado}", [(2.3 if s > 0 else -4.8), 0.5, 2.2], [2.5, 4, 3], patita)
        c.bone("objeto", [0, 8.0, -10.6], "cabeza")  # lo lleva en el hocico
        for k, z in enumerate((-1.5, 1.0, 3.2)):
            c.part("cuerpo", [-0.5, 8.5, z], [1, 1.4 - k * 0.2, 1.4], degradado(acento, brillo))  # púas del lomo
        testa, rabo, k_testa, k_rabo, k_ala = [0, 14.5, -4.2], [0, 5.6, 5], 1.15, 1.35, 1.25
        hombro = {-1: [-3.5, 7.8, 1.0], 1: [3.5, 7.8, 1.0]}
        padre_testa = "cabeza"
    else:
        # ADULTO: lomo largo, cuello, cabeza con hocico largo y cuernos, patas fuertes con garras, púas, cola larga y alas grandes
        c.bone("cuerpo", [0, 7, 2], "flota")
        c.part("cuerpo", [-4.5, 3.5, -4], [9, 7.5, 12], torso)
        c.bone("cuello", [0, 10, -3.5], "cuerpo")
        c.part("cuello", [-2.5, 9, -7], [5, 7, 4.5], piel)
        c.bone("cabeza", [0, 15.5, -5.5], "cuello")
        c.part("cabeza", [-4, 13.5, -11.5], [8, 6, 7.5], cabeza)
        c.part("cabeza", [-2.5, 13.5, -15], [5, 3.5, 3.5], hocico)
        for s, lado in lados:
            c.bone(f"ojo_{lado}", [2.4 * s, 17.5, -11.55], "cabeza")
            c.plane(f"ojo_{lado}", [2.4 * s - 1, 16.9, -11.56], 2, 2, ojo)
            # cuernos hacia atrás
            c.part("cabeza", [3.0 * s - 0.75, 18.8, -7.5], [1.5, 1.5, 4.5], degradado(mix(oscuro, acento, 0.4), brillo), rotation=[28, 0, 0],
                   pivot=[3.0 * s, 19.5, -7.5])
            c.bone(f"brazo_{lado}", [4.2 * s, 6.5, -2], "cuerpo")
            c.part(f"brazo_{lado}", [(3.6 if s > 0 else -6.1), 1.5, -3.6], [2.5, 5.5, 3], patita)
            c.part(f"brazo_{lado}", [(3.3 if s > 0 else -6.3), 0.0, -4.8], [3, 1.5, 4.2], garra)
            c.bone(f"pie_{lado}", [4.2 * s, 7, 5.5], "cuerpo")
            c.part(f"pie_{lado}", [(3.2 if s > 0 else -6.4), 1.5, 3.8], [3.2, 6, 4], patita)
            c.part(f"pie_{lado}", [(3.1 if s > 0 else -6.6), 0.0, 2.6], [3.5, 1.5, 5], garra)
        c.bone("objeto", [0, 13.4, -17.2], "cabeza")  # lo lleva en el hocico
        for k, (y, z, a) in enumerate(((16.0, -6.6, 1.3), (11.0, -2.5, 1.8), (11.0, 0.5, 2.2), (11.0, 3.6, 1.9), (11.0, 6.4, 1.4))):
            c.part("cuello" if k == 0 else "cuerpo", [-0.6, y, z], [1.2, a, 1.6], degradado(acento, brillo))  # púas
        testa, rabo, k_testa, k_rabo, k_ala = [0, 19.5, -7.8], [0, 7.2, 11.5], 1.3, 1.6, 1.0
        hombro = {-1: [-4.5, 10.8, 0.5], 1: [4.5, 10.8, 0.5]}
        padre_testa = "cabeza"
    base = {"cresta": [0, 9.5, 0], "cresta2": [0, 9.5, 0], "halo": [0, 9.5, 0], "cola": [0, 5, 3.5], "cola2": [0, 5, 3.5],
            "ala_r": [-4, 6.5, 1.5], "ala_l": [4, 6.5, 1.5]}
    aqui = {"cresta": (testa, k_testa), "cresta2": (testa, k_testa), "halo": (testa, k_testa), "cola": (rabo, k_rabo),
            "cola2": (rabo, k_rabo), "ala_r": (hombro[-1], k_ala), "ala_l": (hombro[1], k_ala)}

    def lleva(hueso, p):
        """Un punto dibujado con las medidas del bebé, puesto donde va en esta edad."""
        a, (b, k) = base[hueso], aqui[hueso]
        return [round(b[i] + (p[i] - a[i]) * k, 3) for i in range(3)]

    c.bone("cresta", lleva("cresta", [0, 9.5, 0]), padre_testa)
    c.bone("cresta2", lleva("cresta2", [0, 11.5, 0]), "cresta")
    c.bone("cola", lleva("cola", [0, 5, 3.5]), "cuerpo")
    c.bone("cola2", lleva("cola2", [0, 5.5, 6]), "cola")
    c.bone("ala_r", lleva("ala_r", [-4, 7.5, 1.5]), "cuerpo")
    c.bone("ala_l", lleva("ala_l", [4, 7.5, 1.5]), "cuerpo")
    c.bone("halo", lleva("halo", [0, 13.5, 0]), padre_testa)
    # las alas grandes del adulto (en las otras edades el hueso está, pero vacío: así las animaciones sirven para todos)
    c.bone("vuelo_r", [-4.5, 11, 1.5] if mayor else [-4, 7.5, 1.5], "cuerpo")
    c.bone("vuelo_l", [4.5, 11, 1.5] if mayor else [4, 7.5, 1.5], "cuerpo")
    if mayor:
        dedo = mix(oscuro, acento, 0.35)

        def membrana(face, x, y, w, h):
            # la tela del ala: más clara hacia la punta, con sus «dedos» y el borde de abajo recortado
            if face in ("front", "back"):
                if x % 3 == 0:
                    return dedo + (254,)
                return mix(acento, brillo, min(1.0, y / max(1, h - 1) * 0.9)) + (254,)
            return dedo + (254,)

        for s_, lado in lados:
            v = f"vuelo_{lado}"
            # el brazo del ala y tres paños que se van haciendo más cortos; todo un poco echado hacia atrás y hacia arriba
            def x0(desde, ancho):
                return desde if s_ > 0 else -(desde + ancho)
            c.part(v, [x0(4.5, 15), 11.2, 1.0], [15, 1.3, 1.3], degradado(dedo, acento))
            c.part(v, [x0(4.5, 6), 5.0, 1.4], [6, 6.4, 0.5], membrana)
            c.part(v, [x0(10.5, 5), 3.6, 1.4], [5, 7.8, 0.5], membrana)
            c.part(v, [x0(15.5, 4), 6.2, 1.4], [4, 5.2, 0.5], membrana)
            c.part(v, [x0(19.0, 1.2), 10.6, 0.7], [1.2, 2.4, 1.2], degradado(acento, brillo))  # la garra de la punta
        # la cola arranca con un tramo de su piel (los adornos de su elemento van en la punta)
        c.part("cola", [-1.6, 5.6, 7.5], [3.2, 3.2, 4.5], piel)

    class _Adornos:
        """Hace de «c» para el dibujo de los adornos: mismas medidas del bebé, y aquí se acomodan a la edad."""

        def part(self, hueso, origin, size, paint, rotation=None, pivot=None):
            if mayor and hueso.startswith("ala_"):
                return None  # el adulto lleva sus alas grandes (vuelo_r / vuelo_l)
            k = aqui[hueso][1]
            o = lleva(hueso, origin)
            sz = [round(v * k, 3) for v in size]
            return cuerpo_real.part(hueso, o, sz, paint, rotation=rotation, pivot=None if pivot is None else lleva(hueso, pivot))

    cuerpo_real, c = c, _Adornos()

    if elemento == "fuego":
        rojo, naranja, amarillo, claro = (255, 96, 24), (255, 150, 30), (255, 208, 70), (255, 246, 180)
        # una llama en la cabeza (ancha abajo, punta arriba) y otra en la cola
        c.part("cresta", [-1.5, 9.5, -1.5], [3, 2, 3], degradado(rojo, naranja))
        c.part("cresta2", [-1, 11.5, -1], [2, 2, 2], degradado(naranja, amarillo))
        c.part("cresta2", [-0.5, 13.5, -0.5], [1, 1.5 if not grande else 2.5, 1], degradado(amarillo, claro))
        c.part("cola", [-1, 4, 3.5], [2, 2, 2.5], liso(mix(cuerpo_c, oscuro, 0.2)))
        c.part("cola2", [-1.5, 4.5, 6], [3, 3, 3], degradado(rojo, amarillo))
        c.part("cola2", [-1, 7.5, 6.5], [2, 1.5, 2], degradado(amarillo, claro))
        if grande:
            for s, lado in lados:
                c.part("cresta", [2.4 * s - 0.75, 9.5, -0.75], [1.5, 2, 1.5], degradado(rojo, amarillo))  # dos llamitas a los lados
                c.part("cresta", [2.4 * s - 0.5, 11.5, -0.5], [1, 1.5, 1], degradado(amarillo, claro))
                c.part(f"ala_{lado}", [(4 if s > 0 else -8), 6.5, 1.5], [4, 3, 0.5], degradado(rojo, amarillo))  # alas de fuego
                c.part(f"ala_{lado}", [(6.5 if s > 0 else -9.5), 5, 1.5], [3, 2, 0.5], degradado(naranja, claro))
    elif elemento == "agua":
        # una gota en la cabeza, aletitas a los lados y cola de pez
        c.part("cresta", [-1.5, 9.5, -1.5], [3, 1.5, 3], liso(acento, brillo))
        c.part("cresta2", [-1, 11, -1], [2, 1.5, 2], liso(acento, brillo))
        c.part("cresta2", [-0.5, 12.5, -0.5], [1, 1.5 if not grande else 2.5, 1], liso(brillo, (255, 255, 255)))
        c.part("cola", [-1, 4.5, 3.5], [2, 2, 3], liso(mix(cuerpo_c, oscuro, 0.2)))
        c.part("cola2", [-2.5, 3.5, 6], [5, 4, 0.5], liso(acento, brillo))
        for s, lado in lados:
            c.part(f"ala_{lado}", [(4 if s > 0 else -6), 6, 0.5], [2, 2.5, 0.5], liso(acento, brillo))  # aletitas
        if grande:
            for s, lado in lados:
                c.part(f"ala_{lado}", [(5.5 if s > 0 else -8.5), 4.5, 0.5], [3, 4.5, 0.5], liso(acento, brillo))  # aletas grandes
            c.part("cresta", [-0.5, 9.5, 1.5], [1, 3, 3], liso(acento, brillo))  # aleta del lomo
            c.part("cola2", [-3.5, 2.5, 6.5], [7, 6, 0.5], liso(mix(acento, cuerpo_c, 0.4), brillo))
    elif elemento == "tierra":
        # un brote con dos hojitas en la cabeza (y una flor al evolucionar), cola de hoja
        hoja = liso(acento, (150, 220, 110))
        tallo = liso((120, 86, 44))
        c.part("cresta", [-0.5, 9.5, -0.5], [1, 2, 1], tallo)
        c.part("cresta2", [-3.2, 11.5, -0.75], [3, 0.5, 1.5], hoja, rotation=[0, 0, 22], pivot=[0, 11.5, 0])
        c.part("cresta2", [0.2, 11.5, -0.75], [3, 0.5, 1.5], hoja, rotation=[0, 0, -22], pivot=[0, 11.5, 0])
        c.part("cola", [-0.5, 4.5, 3.5], [1, 1, 3], tallo)
        c.part("cola2", [-1.5, 4.5, 6], [3, 0.5, 3.5], hoja)
        if grande:
            petalo = liso(brillo, (255, 200, 225))
            c.part("cresta2", [-0.5, 11.5, -0.5], [1, 1.5, 1], tallo)
            c.part("cresta2", [-2, 13, -2], [4, 1, 4], petalo)  # la flor
            c.part("cresta2", [-1, 13.5, -1], [2, 1, 2], liso((255, 214, 90), (255, 240, 170)))
            c.part("cresta2", [-0.75, 11.5, -3.2], [1.5, 0.5, 3], hoja, rotation=[-22, 0, 0], pivot=[0, 11.5, 0])
            c.part("cresta2", [-0.75, 11.5, 0.2], [1.5, 0.5, 3], hoja, rotation=[22, 0, 0], pivot=[0, 11.5, 0])
            for s, lado in lados:
                c.part(f"ala_{lado}", [(4 if s > 0 else -7.5), 7, 0.5], [3.5, 0.5, 2.5], hoja)  # hojas como alitas
                c.part(f"ala_{lado}", [(4 if s > 0 else -6.5), 5.5, 1], [2.5, 0.5, 2], hoja)
            c.part("cola2", [-2, 4.5, 8], [4, 0.5, 3], hoja)
    elif elemento == "aire":
        # copete de nube y cola de remolino
        nube = liso((246, 248, 255), (255, 255, 255))
        c.part("cresta", [-2.5, 9.5, -2], [5, 1.5, 4], nube)
        c.part("cresta", [-3.5, 9.5, -1], [1, 1, 2], nube)
        c.part("cresta", [2.5, 9.5, -1], [1, 1, 2], nube)
        c.part("cresta2", [-1.5, 11, -1.5], [3, 1.5 if not grande else 2.5, 3], nube)
        c.part("cola", [-1, 4.5, 3.5], [2, 2, 2.5], liso(acento))
        c.part("cola2", [-1.5, 5, 6], [3, 3, 1.5], nube)
        c.part("cola2", [-0.75, 6, 7.5], [1.5, 1.5, 1.5], liso(acento, (255, 255, 255)))
        if grande:
            for s, lado in lados:
                c.part(f"ala_{lado}", [(4 if s > 0 else -9), 6.5, 1.5], [5, 3.5, 0.5], liso((250, 252, 255), (255, 255, 255)))  # alas de pluma
                c.part(f"ala_{lado}", [(6 if s > 0 else -10), 4.5, 1.5], [4, 2, 0.5], liso(acento, (255, 255, 255)))
                c.part(f"ala_{lado}", [(8 if s > 0 else -11), 3, 1.5], [3, 1.5, 0.5], liso(mix(acento, oscuro, 0.3), (255, 255, 255)))
            c.part("cresta2", [-0.75, 13.5, -0.75], [1.5, 1, 1.5], nube)
    elif elemento == "sombra":
        # dos cuernitos, cola en punta y alas de murciélago (chiquitas de cría)
        cuerno = liso(mix(oscuro, acento, 0.35), brillo)
        membrana = liso(mix(oscuro, acento, 0.5), acento)
        for s, lado in lados:
            c.part("cresta", [2.2 * s - 0.75, 9.5, -0.75], [1.5, 1.5, 1.5], cuerno)
            c.part("cresta2", [2.6 * s - 0.5, 11, -0.5], [1, 1.5 if not grande else 2.5, 1], cuerno)
            c.part(f"ala_{lado}", [(4 if s > 0 else -6.5), 6.5, 1.5], [2.5, 2.5, 0.5], membrana)
        c.part("cola", [-0.5, 4.5, 3.5], [1, 1, 3], liso(mix(cuerpo_c, oscuro, 0.3)))
        c.part("cola2", [-1, 4, 6], [2, 2, 1.5], liso(acento, brillo))
        c.part("cola2", [-0.5, 4.5, 7.5], [1, 1, 1.5], liso(brillo, (255, 255, 255)))
        if grande:
            for s, lado in lados:
                c.part(f"ala_{lado}", [(6 if s > 0 else -10), 5.5, 1.5], [4, 4.5, 0.5], membrana)  # alas grandes
                c.part(f"ala_{lado}", [(9.5 if s > 0 else -12.5), 7, 1.5], [3, 3.5, 0.5], liso(mix(oscuro, acento, 0.3), acento))
            c.part("halo", [-1, 15.5, -1], [2, 2, 2], liso(acento, brillo))  # un orbe que flota sobre él
    else:  # luz
        # una estrella en la cabeza y otra en la cola; halo al evolucionar
        estrella = liso(acento, brillo)
        c.part("cresta", [-0.75, 9.5, -0.5], [1.5, 1.5, 1], estrella)
        c.part("cresta2", [-2.5, 11.5, -0.5], [5, 1.5, 1], estrella)
        c.part("cresta2", [-0.75, 10, -0.5], [1.5, 4.5 if not grande else 5.5, 1], estrella)
        c.part("cola", [-0.5, 4.5, 3.5], [1, 1, 3], liso(mix(cuerpo_c, oscuro, 0.3)))
        c.part("cola2", [-1.5, 4, 6], [3, 3, 1], estrella)
        if grande:
            c.part("halo", [-3, 16, -3], [6, 0.5, 1], estrella)
            c.part("halo", [-3, 16, 2], [6, 0.5, 1], estrella)
            c.part("halo", [-3, 16, -2], [1, 0.5, 4], estrella)
            c.part("halo", [2, 16, -2], [1, 0.5, 4], estrella)
            for s, lado in lados:
                c.part(f"ala_{lado}", [(4 if s > 0 else -7.5), 6.5, 1.5], [3.5, 3, 0.5], estrella)  # alitas de luz
                c.part(f"ala_{lado}", [(6 if s > 0 else -9), 5, 1.5], [3, 1.5, 0.5], liso(brillo, (255, 255, 255)))
            c.part("cola2", [-2.5, 5, 6.5], [5, 1, 1], estrella)
    if mayor:
        # ---- forma final (igual para todos): una corona de seis gemas que gira sobre su cabeza, un segundo par de alas y la
        # punta de la cola más larga
        gema = liso(acento, brillo)
        import math
        for k in range(6):
            a = k * math.pi / 3
            x, z = math.cos(a) * 6.5, math.sin(a) * 6.5
            c.part("halo", [x - 0.75, 12.8 + (k % 2) * 0.8, z - 0.75], [1.5, 1.5, 1.5], gema)
        for s, lado in lados:
            c.part(f"ala_{lado}", [(4.5 if s > 0 else -9.5), 2.6, 2.2], [5, 2.5, 0.5], liso(mix(acento, oscuro, 0.25), brillo))
            c.part(f"ala_{lado}", [(8.5 if s > 0 else -12), 1.4, 2.2], [3.5, 1.8, 0.5], liso(mix(acento, oscuro, 0.4), acento))
        c.part("cola2", [-0.75, 5.2, 8.6], [1.5, 1.5, 2], gema)
        c.part("cresta2", [-0.5, 15.6, -0.5], [1, 1.6, 1], liso(brillo, (255, 255, 255)))
        if elemento == "luz":
            estrella = liso(acento, brillo)
            for x0, z0, w0, d0 in ((-4.5, -4.5, 9, 1), (-4.5, 3.5, 9, 1), (-4.5, -3.5, 1, 7), (3.5, -3.5, 1, 7)):
                c.part("halo", [x0, 17.6, z0], [w0, 0.5, d0], estrella)  # un segundo halo, más grande
        elif elemento == "sombra":
            c.part("cresta", [-0.75, 9.5, -0.75], [1.5, 2.5, 1.5], liso(mix(oscuro, acento, 0.35), brillo))  # tercer cuerno
    c = cuerpo_real
    nombre = f"spiritling_{elemento}_{forma}"
    geo = os.path.join(A, "geo", nombre + ".geo.json")
    c.build(geo, os.path.join(A, "textures", "entity", nombre + ".png"))
    # Lo que brilla (cresta, cola, alas, halo) va en "axelis_luz": sólido y con su color de día, y con luz propia de noche. No en
    # "glow": de día se vería blanco. Los ojos no brillan (son oscuros).
    with open(geo) as f:
        g = json.load(f)
    fuerza = 0.6 if elemento in ("fuego", "luz") else 0.3 if elemento == "sombra" else 0.4
    g["minecraft:geometry"][0]["axelis_luz"] = [{"bone": b, "fuerza": fuerza} for b in ("cresta", "cresta2", "cola2", "halo", "ala_r", "ala_l", "vuelo_r", "vuelo_l")]
    with open(geo, "w") as f:
        json.dump(g, f)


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
            modelo(e, f)
    animaciones()
    print("espiritines listos: 18 modelos y 13 animaciones")


if __name__ == "__main__":
    main()
