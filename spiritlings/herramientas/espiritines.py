#!/usr/bin/env python3
"""Los espiritines: cinco compañeros elementales (Brasa, Gota, Brote, Soplo, Lucero), cada uno en dos formas (cría y evolucionado).

    python3 spiritlings/herramientas/espiritines.py

Todos comparten esqueleto (los mismos nombres de hueso), así que comparten animaciones: `animations/spiritling.animation.json`.
Salen 10 modelos `geo/spiritling_<elemento>_<forma>.geo.json` (forma 0 = cría, 1 = evolucionado) con su textura en
`textures/entity/`. El frente mira a -z. Huesos: root > flota > cuerpo > (ojo_r, ojo_l, brazo_r, brazo_l, pie_r, pie_l, cresta >
cresta2, cola > cola2, ala_r, ala_l, halo).
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
from geo import Anim, Creature, save_anims  # noqa: E402

A = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "spiritlings")
S = "easeInOutSine"
C = "catmullrom"

ELEMENTOS = ["fuego", "agua", "tierra", "aire", "luz"]
# cuerpo, panza, oscuro (contorno y patitas), acento (cresta y cola), brillo (lo que resplandece)
PALETAS = {
    "fuego": ((240, 108, 48), (255, 222, 140), (150, 44, 28), (255, 170, 40), (255, 240, 150)),
    "agua": ((66, 150, 236), (196, 234, 255), (30, 78, 160), (110, 214, 255), (220, 250, 255)),
    "tierra": ((112, 184, 84), (226, 244, 176), (52, 104, 48), (72, 150, 60), (255, 150, 190)),
    "aire": ((222, 228, 250), (255, 255, 255), (140, 150, 196), (188, 204, 250), (255, 255, 255)),
    "luz": ((255, 214, 86), (255, 246, 204), (196, 138, 30), (255, 236, 130), (255, 255, 220)),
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
    cuerpo_c, panza_c, oscuro, acento, brillo = PALETAS[elemento]
    grande = forma == 1
    c = Creature(f"geometry.spiritlings.{elemento}_{forma}", 64, 64, seed=11 + ELEMENTOS.index(elemento) * 7 + forma)

    def cuerpo(face, x, y, w, h):
        # panza clara al frente y abajo; lomo un poco más oscuro; cachetes rosados
        if face == "bottom":
            return panza_c
        if face == "front":
            if y >= h - 3 and 1 <= x <= w - 2:
                return panza_c
            if y == h - 4 and x in (1, w - 2):
                return mix(cuerpo_c, (255, 130, 150), 0.55)  # cachetes
            if y == h - 3 and x in (3, 4):
                return oscuro  # boquita
        if face == "top":
            return mix(cuerpo_c, oscuro, 0.12) if (x + y) % 4 == 0 else cuerpo_c
        if face == "back":
            return mix(cuerpo_c, oscuro, 0.18) if y < 2 else cuerpo_c
        return cuerpo_c

    def ojo(face, x, y, w, h):
        # ojo grande y oscuro con dos brillos
        if (x, y) == (0, 0):
            return (255, 255, 255, 254)
        if (x, y) == (w - 1, h - 1):
            return mix((40, 40, 70), brillo, 0.45) + (254,)
        return (26, 22, 40, 254)

    def patita(face, x, y, w, h):
        return oscuro if (face == "bottom" or y >= h - 1) else mix(cuerpo_c, oscuro, 0.25)

    def liso(col, punta=None):
        def f(face, x, y, w, h):
            if punta is not None and y == 0 and face != "bottom":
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

    c.bone("root", [0, 0, 0])
    c.bone("flota", [0, 0, 0], "root")
    c.bone("cuerpo", [0, 6, 0], "flota")
    c.part("cuerpo", [-4, 2.5, -3.5], [8, 7, 7], cuerpo)
    for lado, s in (("r", -1), ("l", 1)):
        c.bone(f"ojo_{lado}", [2 * s, 6.5, -3.55], "cuerpo")
        c.plane(f"ojo_{lado}", [2 * s - 1, 5.5, -3.56], 2, 3, ojo)
        c.bone(f"brazo_{lado}", [4 * s, 5.5, -0.5], "cuerpo")
        c.part(f"brazo_{lado}", [4 * s - (1 if s < 0 else 0) - (0.5 if s < 0 else -0.5) * 0, 3.5, -1.5], [1.5, 2.5, 2], patita) if False else None
        c.part(f"brazo_{lado}", [(4 if s > 0 else -5.5), 3.5, -1.5], [1.5, 2.5, 2], patita)
        c.bone(f"pie_{lado}", [2 * s, 2.5, -0.5], "cuerpo")
        c.part(f"pie_{lado}", [2 * s - 1.25, 1.0, -2.5], [2.5, 1.5, 3.5], patita)
    c.bone("cresta", [0, 9.5, 0], "cuerpo")
    c.bone("cresta2", [0, 12, 0], "cresta")
    c.bone("cola", [0, 5, 3.5], "cuerpo")
    c.bone("cola2", [0, 5.5, 6], "cola")
    c.bone("ala_r", [-4, 7.5, 1.5], "cuerpo")
    c.bone("ala_l", [4, 7.5, 1.5], "cuerpo")
    c.bone("halo", [0, 13.5, 0], "cuerpo")

    if elemento == "fuego":
        # llama en la cabeza y cola de llama
        c.part("cresta", [-1.5, 9.5, -1.5], [3, 2.5, 3], degradado((255, 140, 30), (255, 200, 60)))
        c.part("cresta2", [-1, 12, -1], [2, 2.5 if not grande else 3.5, 2], degradado((255, 200, 60), (255, 246, 170)))
        c.part("cola", [-1, 4, 3.5], [2, 2, 2.5], liso(mix(cuerpo_c, oscuro, 0.2)))
        c.part("cola2", [-1.5, 4.5, 6], [3, 3.5, 3], degradado((255, 130, 30), (255, 236, 130)))
        if grande:
            for s, lado in ((-1, "r"), (1, "l")):
                c.part("cresta", [2.2 * s - 0.75, 9.5, -0.75], [1.5, 2.5, 1.5], degradado((255, 140, 30), (255, 220, 100)))  # dos llamitas
                c.part(f"ala_{lado}", [(4 if s > 0 else -8), 6.5, 1.5], [4, 3, 0.5], degradado((255, 120, 30), (255, 220, 100)))
    elif elemento == "agua":
        # gota en la cabeza, cola de pez
        c.part("cresta", [-1.5, 9.5, -1.5], [3, 2, 3], liso(acento, brillo))
        c.part("cresta2", [-0.75, 11.5, -0.75], [1.5, 2 if not grande else 3, 1.5], liso(brillo, (255, 255, 255)))
        c.part("cola", [-1, 4.5, 3.5], [2, 2, 3], liso(mix(cuerpo_c, oscuro, 0.2)))
        c.part("cola2", [-2.5, 3.5, 6], [5, 4, 0.5], liso(acento, brillo))
        if grande:
            for s, lado in ((-1, "r"), (1, "l")):
                c.part(f"ala_{lado}", [(4 if s > 0 else -7.5), 5, 0.5], [3.5, 4, 0.5], liso(acento, brillo))  # aletas
            c.part("cresta", [-0.5, 9.5, 1.5], [1, 3, 3], liso(acento, brillo))  # aleta del lomo
    elif elemento == "tierra":
        # dos hojitas en la cabeza (y una flor al evolucionar), cola de hoja
        hoja = liso(acento, (150, 220, 110))
        c.part("cresta", [-0.5, 9.5, -0.5], [1, 2, 1], liso((120, 86, 44)))  # tallito
        c.part("cresta2", [-3, 11.5, -0.75], [3, 0.5, 1.5], hoja, rotation=[0, 0, 22], pivot=[0, 11.5, 0])
        c.part("cresta2", [0, 11.5, -0.75], [3, 0.5, 1.5], hoja, rotation=[0, 0, -22], pivot=[0, 11.5, 0])
        c.part("cola", [-0.5, 4.5, 3.5], [1, 1, 3], liso((120, 86, 44)))
        c.part("cola2", [-1.5, 4.5, 6], [3, 0.5, 3.5], hoja)
        if grande:
            c.part("cresta2", [-1.25, 12, -1.25], [2.5, 1.5, 2.5], liso(brillo, (255, 220, 120)))  # flor
            c.part("cresta2", [-0.5, 13.5, -0.5], [1, 0.75, 1], liso((255, 220, 120), (255, 240, 170)))
            for s, lado in ((-1, "r"), (1, "l")):
                c.part(f"ala_{lado}", [(4 if s > 0 else -7), 7, 1], [3, 0.5, 2.5], hoja)  # hojas como alitas
    elif elemento == "aire":
        # copete de nube, cola de remolino
        nube = liso((255, 255, 255), (255, 255, 255))
        c.part("cresta", [-2.5, 9.5, -2], [5, 1.5, 4], nube)
        c.part("cresta2", [-1.5, 11, -1.5], [3, 1.5 if not grande else 2.5, 3], nube)
        c.part("cola", [-1, 4.5, 3.5], [2, 2, 2.5], liso(acento))
        c.part("cola2", [-1.5, 5, 6], [3, 3, 1.5], nube)
        if grande:
            for s, lado in ((-1, "r"), (1, "l")):
                c.part(f"ala_{lado}", [(4 if s > 0 else -9), 6.5, 1.5], [5, 3.5, 0.5], liso((250, 252, 255), (255, 255, 255)))  # alitas de pluma
                c.part(f"ala_{lado}", [(6 if s > 0 else -9), 5, 1.5], [3, 1.5, 0.5], liso(acento, (255, 255, 255)))
    else:  # luz
        # estrella en la cabeza, cola de estrella; halo al evolucionar
        estrella = liso(acento, brillo)
        c.part("cresta", [-0.75, 9.5, -0.75], [1.5, 1.5, 1.5], estrella)
        c.part("cresta2", [-2.5, 11, -0.5], [5, 1.5, 1], estrella)
        c.part("cresta2", [-0.75, 9.75, -0.5], [1.5, 4 if not grande else 5, 1], estrella)
        c.part("cola", [-0.5, 4.5, 3.5], [1, 1, 3], liso(mix(cuerpo_c, oscuro, 0.3)))
        c.part("cola2", [-1.5, 4, 6], [3, 3, 1], estrella)
        if grande:
            c.part("halo", [-3, 14.5, -3], [6, 0.5, 1], estrella)
            c.part("halo", [-3, 14.5, 2], [6, 0.5, 1], estrella)
            c.part("halo", [-3, 14.5, -2], [1, 0.5, 4], estrella)
            c.part("halo", [2, 14.5, -2], [1, 0.5, 4], estrella)
            for s, lado in ((-1, "r"), (1, "l")):
                c.part(f"ala_{lado}", [(4 if s > 0 else -7.5), 6.5, 1.5], [3.5, 3, 0.5], estrella)
    c.glow("ojo_r", "ojo_l", "cresta", "cresta2", "cola2", "halo", "ala_r", "ala_l")
    nombre = f"spiritling_{elemento}_{forma}"
    c.build(os.path.join(A, "geo", nombre + ".geo.json"), os.path.join(A, "textures", "entity", nombre + ".png"))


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
    save_anims("spiritling", an, os.path.join(A, "animations", "spiritling.animation.json"))


def main():
    for e in ELEMENTOS:
        for f in (0, 1):
            modelo(e, f)
    animaciones()
    print("espiritines listos: 10 modelos y 9 animaciones")


if __name__ == "__main__":
    main()
