#!/usr/bin/env python3
"""Personajes del Core 2.0: personas con modelo propio y detallado (ya no usan la piel de jugador).

    python3 axelis_core/herramientas/personaje.py

Cada personaje se describe con unas cuantas palabras (piel, pelo, ropa, accesorios: ver MARA e IKER abajo) y de ahí salen su modelo
(geo/personaje_<nombre>.geo.json) y su textura (textures/entity/personaje/<nombre>.png). Todos comparten esqueleto y animaciones
(animations/personaje.animation.json), así que cualquier gesto sirve para cualquiera.

Lo que los hace verse mejor que la forma de jugador (para copiarlo en los personajes de un mod nuevo):

  * SILUETA de persona: hombros más anchos que la cintura, brazos delgados con mano, zapatos que salen al frente, cuello.
  * PELO con volumen (piezas aparte: copete, patillas, nuca, coleta que se mueve) y cara con relieve: nariz, orejas, cejas.
  * CARA que actúa: cejas que suben, bajan y se inclinan; párpados que se cierran (parpadeo, sueño, sospecha); pupilas que miran a
    los lados; seis bocas (normal, sonrisa, abierta, triste, "o" y dientes) y rubor. El juego las combina en emociones
    (character/Personaje: feliz, enojado, triste, sorprendido, asustado, pensativo, dormido...).
  * ROPA por capas: cuello, cinturón, delantal o chaqueta, puños, bufanda. Pintada con reglas (sombra hacia abajo, pliegues, dobladillo).
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from geo import Anim, Creature  # noqa: E402

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "axelis_core")

MARA = dict(nombre="mara", piel=(236, 188, 152), pelo=(134, 66, 40), peinado="coleta", ojos=(78, 150, 96),
            camisa=(84, 140, 92), mangas="cortas", pantalon=(96, 74, 58), zapatos=(58, 42, 32), delantal=(238, 228, 206),
            cinturon=(70, 50, 36), panuelo=(214, 96, 84))
IKER = dict(nombre="iker", piel=(200, 146, 108), pelo=(46, 36, 32), peinado="corto", barba=True, ojos=(96, 72, 50),
            camisa=(206, 180, 132), mangas="largas", chaqueta=(98, 74, 54), pantalon=(64, 78, 104), zapatos=(44, 36, 32),
            cinturon=(40, 32, 28), bufanda=(176, 64, 54))
LU = dict(nombre="lu", piel=(246, 214, 186), pelo=(34, 30, 44), peinado="largo", ojos=(104, 86, 170), lentes=(40, 40, 52),
          camisa=(142, 104, 190), mangas="largas", pantalon=(60, 56, 78), falda=(78, 66, 120), zapatos=(48, 40, 58), botas=True,
          mochila=(206, 150, 70))
NILO = dict(nombre="nilo", piel=(214, 164, 128), pelo=(206, 204, 198), peinado="corto", barba=True, ojos=(70, 110, 150),
            camisa=(232, 226, 210), mangas="largas", chaqueta=(222, 184, 70), pantalon=(74, 84, 92), zapatos=(52, 58, 60), botas=True,
            sombrero=(196, 160, 96), cinturon=(60, 44, 34))
PERSONAJES = (MARA, IKER, LU, NILO)

# Las emociones (en el juego las arma character/Persona con estos mismos números):
# sonrisa (-1 comisuras abajo .. 1 arriba), boca abierta (0..1), dientes apretados, cejas (giro en grados, subir en píxeles),
# párpado de arriba (0 abierto .. 1 cerrado), mejilla (el párpado de abajo sube: la sonrisa de verdad se ve en los ojos),
# pupila (corrimiento) y rubor.
EMOCIONES = {
    "normal": (0.0, 0.0, False, 0, 0.0, 0.0, 0.0, 0.0, False),
    "contento": (0.45, 0.0, False, 0, 0.2, 0.0, 0.3, 0.0, False),
    "feliz": (0.8, 0.3, False, -3, 0.5, 0.0, 0.55, 0.0, False),
    "alegre": (1.0, 0.75, False, -4, 0.7, 0.1, 0.75, 0.0, True),
    "serio": (-0.1, 0.0, False, 6, -0.2, 0.1, 0.0, 0.0, False),
    "aburrido": (-0.15, 0.0, False, -4, -0.3, 0.5, 0.0, 0.0, False),
    "curioso": (0.2, 0.15, False, -2, 0.9, 0.0, 0.0, 0.5, False),
    "apenado": (0.3, 0.0, False, -10, 0.3, 0.15, 0.3, -0.6, True),
    "preocupado": (-0.45, 0.1, False, -14, 0.4, 0.0, 0.0, 0.0, False),
    "pensativo": (0.05, 0.0, False, 10, 0.3, 0.2, 0.0, 0.7, False),
    "triste": (-0.8, 0.0, False, -20, 0.2, 0.35, 0.0, 0.0, False),
    "enojado": (-0.5, 0.0, True, 22, -0.7, 0.3, 0.2, 0.0, False),
    "sorprendido": (0.0, 0.9, False, 0, 1.2, 0.0, 0.0, 0.0, False),
    "asustado": (-0.5, 1.0, False, -16, 1.0, 0.0, 0.0, 0.0, False),
    "dormido": (0.0, 0.1, False, -4, -0.2, 1.0, 0.0, 0.0, False),
}


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def osc(c, t):
    return mix(c, (0, 0, 0), t)


def cla(c, t):
    return mix(c, (255, 255, 255), t)


def ruido(x, y, s=0):
    n = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def tela(col, semilla=0, pliegues=True, dobladillo=True):
    """Tela: más oscura hacia abajo y a los lados, pliegues suaves y dobladillo."""
    def f(face, x, y, w, h):
        if face == "top":
            return cla(col, 0.08)
        if face == "bottom":
            return osc(col, 0.35)
        c = mix(cla(col, 0.07), osc(col, 0.16), y / max(1, h - 1))
        if face in ("left", "right"):
            c = osc(c, 0.08)
        if face == "back":
            c = osc(c, 0.05)
        if pliegues and h > 3 and y > 0 and (x * 3 + semilla) % 5 == 0 and ruido(x, y // 2, semilla) < 0.7:
            c = osc(c, 0.09)
        if dobladillo and y == h - 1 and h > 2:
            c = osc(c, 0.2)
        return c
    return f


def piel(col):
    def f(face, x, y, w, h):
        if face == "bottom":
            return osc(col, 0.22)
        c = mix(cla(col, 0.05), osc(col, 0.1), y / max(1, h - 1))
        if face in ("left", "right", "back"):
            c = osc(c, 0.06)
        return c
    return f


def cabello(col, semilla=0):
    """Pelo: mechones (columnas un poco más claras y más oscuras) y un brillo arriba."""
    def f(face, x, y, w, h):
        c = col
        if face == "top":
            c = cla(col, 0.03 if (x + y + semilla) % 3 else 0.1)
        else:
            c = cla(col, 0.08) if (x + semilla) % 3 == 0 else osc(col, 0.10) if (x + semilla) % 3 == 1 else col
            c = mix(c, osc(c, 0.2), y / max(1, h - 1) * 0.8)
            if y == 1 and h > 3:
                c = cla(c, 0.16)
        if face == "bottom":
            c = osc(col, 0.3)
        return c
    return f


def liso(col):
    return lambda face, x, y, w, h: osc(col, 0.3) if face == "bottom" else osc(col, 0.12) if face in ("left", "right", "back") else col


def personaje(p, emocion=None, salida=None):
    """Hace el modelo y la textura. Con `emocion` (para las hojas de prueba) deja la cara ya puesta en esa emoción."""
    n = p["nombre"]
    c = Creature("geometry.axelis_core.personaje_" + n, 128, 128, seed=7)
    sk, hair = piel(p["piel"]), cabello(p["pelo"], 1)

    def caja(hueso, x0, y0, z0, w, h, d, pintar, rot=None, piv=None, inflar=0):
        c.part(hueso, [x0, y0, z0], [w, h, d], pintar, inflate=inflar, rotation=rot, pivot=piv)

    def par(hueso, x0, y0, z0, w, h, d, pintar, rot=None, piv=None, inflar=0):
        """La misma pieza en los dos lados: right_... (x negativa, como se dio) y left_... (espejo)."""
        caja("right_" + hueso, x0, y0, z0, w, h, d, pintar, rot, piv, inflar)
        caja("left_" + hueso, -(x0 + w), y0, z0, w, h, d, pintar, [rot[0], -rot[1], -rot[2]] if rot else None,
             [-piv[0], piv[1], piv[2]] if piv else None, inflar)

    # ---- esqueleto: los mismos nombres y puntos de giro que la Persona de siempre (sus animaciones sirven aquí)
    c.bone("root", [0, 0, 0])
    c.bone("body", [0, 12, 0], "root")
    c.bone("chest", [0, 18, 0], "body")
    c.bone("head", [0, 24, 0], "chest")
    for s, lado in ((-1, "right"), (1, "left")):
        c.bone(f"{lado}_arm", [5 * s, 22, 0], "chest")
        c.bone(f"{lado}_forearm", [5.5 * s, 17.5, 0], f"{lado}_arm")
        c.bone(f"{lado}_item", [5.5 * s, 11, -1.5], f"{lado}_forearm")
        c.bone(f"{lado}_leg", [1.9 * s, 12, 0], "root")
        c.bone(f"{lado}_shin", [1.9 * s, 6, 0], f"{lado}_leg")
        c.bend(f"{lado}_arm", f"{lado}_forearm", 17.5)
        c.bend(f"{lado}_leg", f"{lado}_shin", 6)

    # ---- piernas, zapatos
    pant = tela(p["pantalon"], 3)
    par("leg", -3.7, 6, -1.8, 3.6, 6, 3.6, pant)
    par("shin", -3.6, 1.5, -1.7, 3.4, 4.5, 3.4, tela(p["pantalon"], 4, dobladillo=True))

    def zapato(face, x, y, w, h):
        base = p["zapatos"]
        if face == "bottom" or y == h - 1:
            return osc(base, 0.45)                                              # suela
        return cla(base, 0.12) if face == "top" else base
    par("shin", -3.8, 0, -2.9, 3.8, 1.8, 4.9, zapato)
    if p.get("botas"):
        par("shin", -3.75, 1.5, -1.85, 3.7, 3, 3.7, liso(p["zapatos"]))                     # caña de la bota
        par("shin", -3.85, 4.2, -1.95, 3.9, 0.7, 3.9, liso(cla(p["zapatos"], 0.14)))
    # ---- cadera y torso (la cintura es más angosta que los hombros)
    caja("body", -3.8, 11, -2, 7.6, 3.2, 4, pant)
    caja("body", -3.6, 14, -1.9, 7.2, 4, 3.8, tela(p["camisa"], 5))
    if p.get("falda"):
        caja("body", -4.3, 6.6, -2.5, 8.6, 5.4, 5, tela(p["falda"], 18))
        caja("body", -4.5, 6.2, -2.7, 9, 1, 5.4, tela(osc(p["falda"], 0.12), 19, pliegues=False))    # vuelo
    if p.get("mochila"):
        caja("chest", -3.2, 16.6, 2.2, 6.4, 7, 2.6, tela(p["mochila"], 20))
        caja("chest", -2.4, 21.2, 2.4, 4.8, 2.4, 2.9, tela(cla(p["mochila"], 0.1), 20, pliegues=False))   # tapa
        for sx in (-3.4, 2.4):
            caja("chest", sx, 17.5, -2.45, 1, 6.6, 0.3, liso(osc(p["mochila"], 0.25)))                # correas
    if p.get("cinturon"):
        def hebilla(face, x, y, w, h):
            return (228, 190, 96) if face == "front" and abs(x - (w - 1) / 2) < 1 else liso(p["cinturon"])(face, x, y, w, h)
        caja("body", -4, 13.3, -2.2, 8, 1.2, 4.4, hebilla)
    arriba = p.get("chaqueta") or p["camisa"]
    caja("chest", -4.3, 18, -2.2, 8.6, 6, 4.4, tela(arriba, 6))
    if p.get("chaqueta"):
        # chaqueta abierta: se ve la camisa por el centro y tiene faldón
        def frente(face, x, y, w, h):
            if face == "front" and abs(x - (w - 1) / 2) < 1.2:
                return tela(p["camisa"], 2)(face, x, y, w, h)
            return tela(p["chaqueta"], 6)(face, x, y, w, h)
        caja("chest", -4.3, 18, -2.3, 8.6, 6, 0.4, frente)
        caja("body", -4.2, 12.6, -2.25, 8.4, 5.4, 4.5, tela(p["chaqueta"], 8), inflar=0)
        caja("body", -1.2, 12.6, -2.3, 2.4, 5.4, 0.3, tela(p["camisa"], 2))
    # cuello de la camisa y cuello
    caja("chest", -2.6, 23.2, -2.4, 5.2, 1, 4.6, tela(cla(p["camisa"], 0.12), 2, pliegues=False))
    caja("chest", -1.5, 23.4, -1.5, 3, 1.4, 3, sk)
    if p.get("delantal"):
        def delantal(face, x, y, w, h):
            cc = tela(p["delantal"], 9)(face, x, y, w, h)
            if face == "front" and (x in (0, w - 1) or y == 0):
                cc = osc(cc, 0.12)                                               # ribete
            return cc
        caja("body", -3.3, 8.2, -2.45, 6.6, 9.6, 0.5, delantal)
        caja("chest", -2.4, 18, -2.5, 4.8, 4.2, 0.4, delantal)
    if p.get("panuelo"):
        caja("chest", -2.9, 22.6, -2.7, 5.8, 1.5, 5.2, tela(p["panuelo"], 11, pliegues=False))
        caja("chest", -0.8, 21, -2.9, 1.6, 2, 0.6, tela(p["panuelo"], 11), [0, 0, 12], [0, 22.6, -2.6])
    if p.get("bufanda"):
        caja("chest", -3.1, 22.4, -2.8, 6.2, 2, 5.6, tela(p["bufanda"], 12))
        c.bone("scarf", [2, 22.6, -2.6], "chest")
        caja("scarf", 1, 17.6, -3, 2, 5.2, 0.8, tela(p["bufanda"], 13))
    # ---- brazos delgados, con mano
    manga = tela(arriba, 14)
    par("arm", -7, 17.5, -1.6, 3.2, 6.7, 3.2, manga)
    par("arm", -7.3, 22, -1.9, 3.8, 2.3, 3.8, tela(arriba, 15, pliegues=False))             # hombro
    largas = p.get("mangas") == "largas" or p.get("chaqueta")
    par("forearm", -6.9, 12.2, -1.5, 3, 5.3, 3, tela(arriba, 16) if largas else sk)
    if largas:
        par("forearm", -7.05, 12.2, -1.65, 3.3, 1.1, 3.3, tela(cla(arriba, 0.14), 17, pliegues=False))   # puño
    else:
        par("arm", -7.15, 17.5, -1.75, 3.5, 1.1, 3.5, tela(osc(arriba, 0.1), 17, pliegues=False))        # orilla de la manga corta
    def mano(face, x, y, w, h):
        cc = sk(face, x, y, w, h)
        if face in ("front", "back") and y == h - 1 and x in (1, 2):
            cc = osc(cc, 0.16)                                                   # la raya entre los dedos
        return cc
    par("forearm", -6.95, 10.2, -1.55, 3.1, 2.2, 3.1, mano)                                 # mano
    par("forearm", -5.2, 10.9, -2.3, 1, 1.5, 1.2, piel(osc(p["piel"], 0.04)))               # pulgar
    # ---- cabeza
    def cara(face, x, y, w, h):
        cc = sk(face, x, y, w, h)
        if face == "front" and y == h - 1:
            cc = osc(cc, 0.06)                                                   # sombra de la barbilla
        return cc
    caja("head", -4, 24.4, -4, 8, 8, 8, cara)
    caja("head", -0.6, 27.1, -4.8, 1.2, 1.6, 1, piel(osc(p["piel"], 0.05)))                  # nariz
    caja("head", -4.6, 27, -1.2, 0.8, 2.2, 1.8, piel(osc(p["piel"], 0.06)))                  # orejas
    caja("head", 3.8, 27, -1.2, 0.8, 2.2, 1.8, piel(osc(p["piel"], 0.06)))
    # pelo
    caja("head", -4.4, 31.2, -4.4, 8.8, 1.5, 8.8, hair)                                     # coronilla
    caja("head", -3.6, 32.6, -3.7, 7.2, 0.7, 7.2, hair)                                     # (más redonda arriba)
    caja("head", -4.4, 26.4, 3, 8.8, 5, 1.5, hair)                                          # nuca
    caja("head", -4.45, 28.6, -2.6, 0.9, 2.8, 5.8, hair)                                    # patillas
    caja("head", 3.55, 28.6, -2.6, 0.9, 2.8, 5.8, hair)
    caja("head", -4.3, 30.9, -4.5, 5.2, 0.9, 0.9, hair, [0, 0, -4], [-4, 31.4, -4.2])       # copete, de lado (deja ver las cejas)
    caja("head", 0.6, 31, -4.45, 3.7, 0.7, 0.8, hair)
    if p["peinado"] == "coleta":
        caja("head", -1.3, 29.2, 4.2, 2.6, 2.4, 1.4, tela(p.get("panuelo", p["camisa"]), 1, pliegues=False))   # liga
        c.bone("hair_tail", [0, 30, 5], "head")
        caja("hair_tail", -1.4, 23.6, 4.4, 2.8, 6.6, 2.2, hair, [16, 0, 0], [0, 30, 5])
        caja("hair_tail", -1, 21.6, 4.7, 2, 2.4, 1.6, hair, [16, 0, 0], [0, 30, 5])
    elif p["peinado"] == "largo":
        # melena: cae por la espalda (se mece) y dos mechones al frente
        c.bone("hair_tail", [0, 27, 3.8], "head")
        caja("hair_tail", -4.4, 18.5, 3.1, 8.8, 8.5, 1.7, hair)
        caja("hair_tail", -3.6, 17, 3.3, 7.2, 1.6, 1.3, hair)
        caja("head", -4.5, 23.2, -3.2, 1, 5.6, 2.2, hair)
        caja("head", 3.5, 23.2, -3.2, 1, 5.6, 2.2, hair)
    elif p["peinado"] == "mono":
        caja("head", -2, 31.8, 2.2, 4, 3.2, 3.2, hair)                                       # chongo
    elif p["peinado"] == "rizado":
        for i, (x0, y0, z0) in enumerate(((-4.9, 30, -3), (2.9, 30.4, -2), (-3, 32.6, -4.6), (0.6, 32.9, 1), (-4.8, 28, 1.5), (2.8, 28.4, 2.4),
                                         (-1.2, 33, -2), (-4.6, 31.6, 1.6), (2.4, 32.2, -4.4))):
            caja("head", x0, y0, z0, 2.2, 2.2, 2.2, cabello(p["pelo"], i))
    if p.get("sombrero"):
        paja = tela(p["sombrero"], 21, pliegues=True, dobladillo=False)
        caja("head", -6.5, 32.2, -6.5, 13, 0.8, 13, paja)                                   # ala
        caja("head", -4, 33, -4, 8, 2.8, 8, paja)                                           # copa
        caja("head", -4.15, 33, -4.15, 8.3, 0.9, 8.3, liso(osc(p["sombrero"], 0.45)))       # cinta
    if p.get("gorro"):
        caja("head", -4.6, 30.6, -4.6, 9.2, 3, 9.2, tela(p["gorro"], 22, dobladillo=False))
        caja("head", -4.75, 30.2, -4.75, 9.5, 1.2, 9.5, tela(cla(p["gorro"], 0.15), 23, pliegues=False))
    if p.get("lentes"):
        # armazón fino (barritas delgadas alrededor de cada ojo: los ojos se siguen viendo) y puente
        fino = liso(p["lentes"])
        for x0 in (-3.3, 0.7):
            caja("head", x0, 29.8, -4.62, 2.6, 0.3, 0.15, fino)
            caja("head", x0, 27.3, -4.62, 2.6, 0.3, 0.15, fino)
            caja("head", x0, 27.6, -4.62, 0.3, 2.2, 0.15, fino)
            caja("head", x0 + 2.3, 27.6, -4.62, 0.3, 2.2, 0.15, fino)
        caja("head", -0.7, 28.9, -4.62, 1.4, 0.3, 0.15, fino)
        caja("head", -4.3, 28.4, -4.5, 0.4, 0.5, 4, liso(p["lentes"]))                       # patillas
        caja("head", 3.9, 28.4, -4.5, 0.4, 0.5, 4, liso(p["lentes"]))
    if p.get("barba"):
        barba = cabello(osc(p["pelo"], 0.05), 4)
        caja("head", -4.2, 24.2, -4.35, 8.4, 2.6, 1, barba)
        caja("head", -4.25, 24.2, -3.4, 0.9, 3.6, 3.4, barba)
        caja("head", 3.35, 24.2, -3.4, 0.9, 3.6, 3.4, barba)
        caja("head", -1.6, 26.4, -4.4, 3.2, 0.7, 0.6, barba)                                 # bigote
    # ---- la cara que actúa
    sonrisa, abierta, dientes, giro, sube, parpado, mejilla, pupila, rubor = EMOCIONES[emocion] if emocion else (0, 0, False, 0, 0, 0, 0, 0, False)
    blanco, iris = (246, 244, 238), p["ojos"]
    for s, lado in ((-1, "r"), (1, "l")):
        x0 = -3 if s < 0 else 1
        c.bone(f"eye_{lado}", [x0 + 1, 28.7, -4], "head")
        c.plane(f"eye_{lado}", [x0, 27.7, -4.02], 2, 2, lambda face, x, y, w, h: blanco if y == 0 else osc(blanco, 0.1))
        # la pupila: una raya del color de los ojos que se corre para mirar a los lados
        px = x0 + 0.5 + pupila * (0.5 if emocion else 0)                       # al centro del ojo; se corre medio pixel al mirar
        c.bone(f"pupil_{lado}", [px + 0.5, 28.7, -4], f"eye_{lado}")
        c.plane(f"pupil_{lado}", [px, 27.7, -4.04], 1, 2, lambda face, x, y, w, h: osc(iris, 0.45) if y == 0 else iris)
        # párpado: una tapa de piel que baja desde arriba (en el juego se estira; en las hojas de prueba ya viene a su altura)
        c.bone(f"lid_{lado}", [x0 + 1, 29.7, -4], "head")
        alto = 2 if not emocion else max(0, round(parpado * 2))
        if alto:
            c.plane(f"lid_{lado}", [x0, 29.7 - alto, -4.06], 2, alto, lambda face, x, y, w, h: osc(p["piel"], 0.12 if y == h - 1 else 0.05))
        # mejilla: el párpado de abajo, que sube al sonreír de verdad (en el juego se estira desde abajo)
        c.bone(f"cheek_{lado}", [x0 + 1, 27.7, -4], "head")
        if not emocion:
            c.plane(f"cheek_{lado}", [x0, 27.7, -4.07], 2, 1, lambda face, x, y, w, h: osc(p["piel"], 0.1))
        elif mejilla > 0.05:
            caja(f"cheek_{lado}", x0, 27.7, -4.1, 2, mejilla, 0.05, liso(osc(p["piel"], 0.1)))
        # ceja: gira sobre su punta de adentro
        c.bone(f"brow_{lado}", [x0 + (2 if s < 0 else 0), 30.2, -4.2], "head")
        caja(f"brow_{lado}", x0 - 0.2, 29.9 + (sube * 0.5 if emocion else 0), -4.45, 2.4, 0.7, 0.5,
             liso(osc(p["pelo"], 0.15)), [0, 0, -giro * s] if emocion else None, [x0 + (2 if s < 0 else 0), 30.2, -4.2])

    # la boca viva: una línea FINA de labios rosados, bien separada de la nariz y casi al ras de la cara (gruesa, oscura y pegada a
    # la nariz parece bigote), con dos comisuras que giran (sonrisa o tristeza, tan poco o tanto como se quiera); debajo, el hueco de
    # la boca abierta (se estira al hablar o asombrarse) y los dientes apretados del enojo
    oscuro, diente = (92, 40, 46), (244, 240, 232)
    labio = liso(mix(p["piel"], p.get("labios", (198, 86, 94)), 0.5))
    zb = -4.38 if p.get("barba") else -4.0                                       # la cara (o la barba) a esa altura
    c.bone("mouth_c", [0, 25.62, zb], "head")
    caja("mouth_c", -0.7, 25.45, zb - 0.1, 1.4, 0.35, 0.1, labio)
    for sg, lado in ((-1, "r"), (1, "l")):
        c.bone(f"mouth_{lado}", [sg * 0.7, 25.62, zb], "head")
        # (al abrir mucho la boca las comisuras se acortan: boca de "o")
        largo = 0.8 * (1 - 0.7 * abierta) if emocion else 0.8
        caja(f"mouth_{lado}", -0.7 - largo if sg < 0 else 0.7, 25.45, zb - 0.09, largo, 0.35, 0.09, labio,
             [0, 0, -sonrisa * 40 * sg] if emocion else None, [sg * 0.7, 25.62, zb])
    c.bone("mouth_open", [0, 25.5, zb], "head")
    if not emocion:
        c.plane("mouth_open", [-1, 24.5, zb - 0.035], 2, 1, lambda face, x, y, w, h: oscuro)
    elif abierta > 0.05:
        caja("mouth_open", -1, 25.5 - abierta, zb - 0.06, 2, abierta, 0.05, liso(oscuro))
    if not emocion or dientes:
        c.bone("mouth_teeth", [0, 25.2, zb], "head")
        c.plane("mouth_teeth", [-1.5, 24.5, zb - 0.04], 3, 1, lambda face, x, y, w, h: diente if x != 1 else osc(diente, 0.1))
    if not emocion or rubor:
        c.bone("blush", [0, 27, -4], "head")
        rosa = mix(p["piel"], (236, 110, 110), 0.5)
        c.plane("blush", [-4, 26.8, -4.025], 8, 1, lambda face, x, y, w, h: rosa if x in (0, 1, 6, 7) else None)

    geo_p = salida or os.path.join(A, "geo", f"personaje_{n}.geo.json")
    png_p = salida.replace(".geo.json", ".png") if salida else os.path.join(A, "textures", "entity", "personaje", f"{n}.png")
    os.makedirs(os.path.dirname(png_p), exist_ok=True)
    c.build(geo_p, png_p)
    return geo_p, png_p


def retrato(p):
    """El retrato para las ventanas (diálogos, tienda, diario): 16x16, dos cuadros (boca cerrada arriba, abierta abajo)."""
    from PIL import Image
    img = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    sk, hair, iris = p["piel"], p["pelo"], p["ojos"]
    ropa = p.get("chaqueta") or p["camisa"]
    for cuadro in (0, 1):
        oy = cuadro * 16

        def px(x, y, c):
            img.putpixel((x, oy + y), tuple(c) + (255,))
        for y in range(4, 14):                                                   # cara
            for x in range(3, 13):
                px(x, y, osc(sk, 0.08) if x in (3, 12) or y == 13 else sk)
        for y in range(1, 5):                                                    # pelo arriba, con mechones
            for x in range(2, 14):
                if y == 1 and x in (2, 13):
                    continue
                px(x, y, cla(hair, 0.12) if (x + y) % 3 == 0 else osc(hair, 0.1) if (x + y) % 3 == 1 else hair)
        largo = 13 if p["peinado"] in ("coleta", "largo") else 9
        for y in range(5, largo):                                                # pelo a los lados
            px(2, y, osc(hair, 0.1))
            px(13, y, osc(hair, 0.1))
        for x in (4, 5, 6, 9, 10, 11):                                           # cejas
            px(x, 6, osc(hair, 0.2))
        for y in (7, 8):                                                         # ojos
            px(4, y, (246, 244, 238)); px(5, y, osc(iris, 0.45) if y == 7 else iris); px(6, y, (246, 244, 238))
            px(9, y, (246, 244, 238)); px(10, y, osc(iris, 0.45) if y == 7 else iris); px(11, y, (246, 244, 238))
        px(7, 9, osc(sk, 0.1)); px(8, 9, osc(sk, 0.1)); px(7, 10, osc(sk, 0.16)); px(8, 10, osc(sk, 0.16))   # nariz
        if p.get("barba"):
            for y in range(10, 14):
                for x in range(3, 13):
                    if y >= 11 or x in (3, 4, 11, 12):
                        px(x, y, osc(hair, 0.05) if (x + y) % 2 else hair)
            for x in range(6, 10):
                px(x, 10, hair)
        if cuadro == 0:
            for x in range(6, 10):
                px(x, 12, osc(sk, 0.4))                                          # boca cerrada
        else:
            for x in range(6, 10):
                px(x, 11, (74, 34, 34)); px(x, 12, (206, 96, 96))                # boca abierta
        for y in (14, 15):                                                       # hombros
            for x in range(1 if y == 15 else 2, 15 if y == 15 else 14):
                px(x, y, cla(ropa, 0.05) if y == 14 else ropa)
        for x in (7, 8):
            px(x, 14, osc(sk, 0.12))                                             # cuello
        if p.get("panuelo") or p.get("bufanda"):
            for x in range(5, 11):
                px(x, 14, p.get("panuelo") or p.get("bufanda"))
        if p.get("lentes"):
            for x in (3, 4, 5, 6, 7, 8, 9, 10, 11, 12):
                if x in (3, 7, 8, 12):
                    px(x, 7, p["lentes"])
            for x in (4, 5, 6, 9, 10, 11):
                px(x, 9, p["lentes"])
        if p.get("sombrero"):
            for x in range(0, 16):
                px(x, 3, osc(p["sombrero"], 0.1))                                # ala
            for y in (0, 1, 2):
                for x in range(3, 13):
                    px(x, y, osc(p["sombrero"], 0.45) if y == 2 else p["sombrero"])
    out = os.path.join(A, "textures", "entity", "personaje", p["nombre"] + "_cara.png")
    img.save(out)
    return out


def animaciones():
    """Las animaciones de la Persona de siempre (mismo esqueleto) más lo nuevo: respirar, peso del cuerpo, pelo y bufanda que cuelgan."""
    src = json.load(open(os.path.join(A, "animations", "persona.animation.json"), encoding="utf-8"))
    out = {"format_version": "1.8.0", "animations": {}}
    for k, v in src["animations"].items():
        nombre = k.split(".")[-1]
        b = v.setdefault("bones", {})
        # lo que cuelga se mueve solo, un poco después que el cuerpo
        camina = nombre in ("walk", "run")
        b["hair_tail"] = {"rotation": [f"math.sin(q.anim_time*{720 if camina else 90})*{9 if camina else 2.5}{'+10' if camina else ''}", 0,
                                       f"math.sin(q.anim_time*{360 if camina else 60})*{6 if camina else 1.5}"]}
        b["scarf"] = {"rotation": [f"math.sin(q.anim_time*{720 if camina else 80}+40)*{10 if camina else 2}{'-8' if camina else ''}", 0,
                                   f"math.sin(q.anim_time*{360 if camina else 50})*{5 if camina else 1.5}"]}
        if nombre == "idle":
            # respira (el pecho se hincha), reparte el peso de una pierna a otra y los brazos no cuelgan tiesos
            b["chest"] = {"scale": ["1+math.sin(q.anim_time*90)*0.012", "1+math.sin(q.anim_time*90)*0.02", "1+math.sin(q.anim_time*90)*0.035"],
                          "rotation": ["math.sin(q.anim_time*90)*1.2", 0, "math.sin(q.anim_time*45)*1.0"]}
            b["body"] = {"rotation": [0, 0, "math.sin(q.anim_time*45)*1.6"], "position": ["math.sin(q.anim_time*45)*0.25", 0, 0]}
            b["head"] = {"rotation": ["math.sin(q.anim_time*90+60)*1.5", "math.sin(q.anim_time*30)*2.5", "-math.sin(q.anim_time*45)*1.4"]}
            b["right_arm"] = {"rotation": ["math.sin(q.anim_time*90+30)*2", 0, "4+math.sin(q.anim_time*45)*1.2"]}
            b["left_arm"] = {"rotation": ["math.sin(q.anim_time*90+90)*2", 0, "-4+math.sin(q.anim_time*45)*1.2"]}
            b["right_forearm"] = {"rotation": [-7, 0, 0]}
            b["left_forearm"] = {"rotation": [-9, 0, 0]}
        if camina:
            # al caminar: la cadera se mece, el pecho gira al revés y la cabeza se queda mirando al frente
            f = 360 if nombre == "walk" else 580
            b["body"] = {"rotation": [3 if nombre == "walk" else 9, f"math.sin(q.anim_time*{f})*5", f"math.sin(q.anim_time*{f})*2"],
                         "position": [0, f"-math.abs(math.sin(q.anim_time*{f}))*0.6", 0]}
            b["chest"] = {"rotation": [1, f"-math.sin(q.anim_time*{f})*8", 0]}
            b["head"] = {"rotation": [-2, f"math.sin(q.anim_time*{f})*3", f"-math.sin(q.anim_time*{f})*1.5"]}
        out["animations"]["animation.personaje." + nombre] = v
    # los gestos hechos para este modelo (solo de la cintura para arriba: se pueden hacer caminando)
    for a in gestos():
        j = a.json()
        j["bones"]["hair_tail"] = {"rotation": ["math.sin(q.anim_time*200)*4", 0, "math.sin(q.anim_time*140)*2.5"]}
        j["bones"]["scarf"] = {"rotation": ["math.sin(q.anim_time*200+40)*4", 0, "math.sin(q.anim_time*120)*2.5"]}
        out["animations"]["animation.personaje." + a.name] = j
    with open(os.path.join(A, "animations", "personaje.animation.json"), "w", encoding="utf-8") as fh:
        json.dump(out, fh, indent=1)


def k(*pares):
    """Claves: k(0, [0,0,0], 0.5, ([10,0,0], "easeOutBack"), ...)"""
    return {pares[i]: pares[i + 1] for i in range(0, len(pares), 2)}


def gestos():
    """Gestos con intención: se preparan, llegan un poco de más y se acomodan; la cabeza y el pecho acompañan a las manos."""
    S, OUT, BACK = "easeInOutSine", "easeOutQuad", "easeOutBack"
    Z = [0, 0, 0]
    g = []
    # hablar: la mano derecha marca lo que dice, la izquierda entra a media frase, la cabeza asiente
    a = Anim("talk", 3.2, True)
    a.rot("right_arm", k(0, [-14, 0, 8], 0.5, ([-44, 0, 18], S), 1.0, ([-26, 0, 8], S), 1.6, ([-40, -10, 22], S), 2.2, ([-20, 0, 8], S),
                         2.7, ([-34, 0, 14], S), 3.2, ([-14, 0, 8], S)))
    a.rot("right_forearm", k(0, [-30, 0, 0], 0.5, ([-70, 0, -12], S), 1.0, ([-44, 0, 0], S), 1.6, ([-64, 0, 10], S), 2.2, ([-36, 0, 0], S),
                             2.7, ([-58, 0, -6], S), 3.2, ([-30, 0, 0], S)))
    a.rot("left_arm", k(0, [-6, 0, -5], 1.0, ([-10, 0, -6], S), 1.6, ([-38, 10, -20], S), 2.2, ([-16, 0, -8], S), 3.2, ([-6, 0, -5], S)))
    a.rot("left_forearm", k(0, [-14, 0, 0], 1.0, ([-18, 0, 0], S), 1.6, ([-60, 0, -10], S), 2.2, ([-24, 0, 0], S), 3.2, ([-14, 0, 0], S)))
    a.rot("head", k(0, Z, 0.5, ([5, -4, 2], S), 1.0, ([-2, 2, -1], S), 1.6, ([4, 5, 2], S), 2.2, ([-1, -2, 0], S), 2.7, ([4, 0, -2], S), 3.2, (Z, S)))
    a.rot("chest", k(0, Z, 0.5, ([2, -6, 0], S), 1.6, ([2, 6, 0], S), 2.7, ([1, -3, 0], S), 3.2, (Z, S)))
    g.append(a)
    # saludar: el brazo sube de golpe, el cuerpo se inclina y la cabeza se ladea
    a = Anim("wave", 1.9, False)
    a.rot("right_arm", k(0, Z, 0.3, ([-14, 0, 154], BACK), 1.5, ([-14, 0, 150], S), 1.9, (Z, S)))
    a.rot("right_forearm", k(0, Z, 0.3, ([-18, 0, 0], S), 0.5, ([-18, 0, 30], S), 0.7, ([-18, 0, -18], S), 0.9, ([-18, 0, 30], S),
                             1.1, ([-18, 0, -18], S), 1.3, ([-18, 0, 24], S), 1.5, ([-18, 0, 0], S), 1.9, (Z, S)))
    a.rot("left_arm", k(0, Z, 0.3, ([8, 0, -9], S), 1.5, ([8, 0, -9], S), 1.9, (Z, S)))
    a.rot("chest", k(0, Z, 0.3, ([-3, 0, 6], BACK), 1.5, ([-2, 0, 5], S), 1.9, (Z, S)))
    a.rot("head", k(0, Z, 0.35, ([-5, 0, 9], BACK), 1.5, ([-4, 0, 8], S), 1.9, (Z, S)))
    g.append(a)
    # pensar: mano a la barbilla, el otro brazo sostiene el codo, la cabeza se ladea
    a = Anim("think", 0.8, "hold")
    a.rot("right_arm", k(0, Z, 0.8, ([-58, 0, -20], OUT)))
    a.rot("right_forearm", k(0, Z, 0.8, ([-112, 0, 0], OUT)))
    a.rot("left_arm", k(0, Z, 0.8, ([-28, 0, 24], OUT)))
    a.rot("left_forearm", k(0, Z, 0.8, ([-82, 0, 0], OUT)))
    a.rot("head", k(0, Z, 0.8, ([9, -6, 8], S)))
    a.rot("chest", k(0, Z, 0.8, ([-3, 0, -3], S)))
    g.append(a)
    # reír: cabeza atrás, los hombros brincan, una mano a la panza
    a = Anim("laugh", 2.0, False)
    brinco = {round(0.25 + i * 0.2, 2): ([-7 if i % 2 == 0 else -2, 0, 0], S) for i in range(8)}
    a.rot("chest", {0: Z, **brinco, 2.0: (Z, S)})
    a.rot("head", k(0, Z, 0.25, ([-16, 0, 4], OUT), 1.0, ([-12, 0, -4], S), 1.7, ([-14, 0, 3], S), 2.0, (Z, S)))
    a.rot("right_arm", k(0, Z, 0.3, ([-30, 0, -12], OUT), 1.7, ([-28, 0, -12], S), 2.0, (Z, S)))
    a.rot("right_forearm", k(0, Z, 0.3, ([-84, 0, -34], OUT), 1.7, ([-80, 0, -34], S), 2.0, (Z, S)))
    a.rot("left_arm", k(0, Z, 0.3, ([-6, 0, -14], OUT), 1.7, ([-6, 0, -12], S), 2.0, (Z, S)))
    g.append(a)
    # triste: se encorva, la cabeza cae, los brazos cuelgan al frente
    a = Anim("sad", 1.0, "hold")
    a.rot("chest", k(0, Z, 1.0, ([11, 0, 0], S)))
    a.rot("head", k(0, Z, 1.0, ([22, 0, 4], S)))
    a.rot("right_arm", k(0, Z, 1.0, ([8, 0, 2], S)))
    a.rot("left_arm", k(0, Z, 1.0, ([8, 0, -2], S)))
    a.rot("right_forearm", k(0, Z, 1.0, ([-6, 0, 0], S)))
    a.rot("left_forearm", k(0, Z, 1.0, ([-6, 0, 0], S)))
    g.append(a)
    # encogerse de hombros: hombros arriba, palmas afuera, cabeza de lado
    a = Anim("shrug", 1.3, False)
    for lado, sg in (("right", 1), ("left", -1)):
        a.rot(f"{lado}_arm", k(0, Z, 0.35, ([-12, 0, 24 * sg], BACK), 0.9, ([-10, 0, 22 * sg], S), 1.3, (Z, S)))
        a.rot(f"{lado}_forearm", k(0, Z, 0.35, ([-82, 0, 38 * sg], BACK), 0.9, ([-78, 0, 36 * sg], S), 1.3, (Z, S)))
        a.pos(f"{lado}_arm", k(0, Z, 0.35, ([0, 1.2, 0], BACK), 0.9, ([0, 1, 0], S), 1.3, (Z, S)))
    a.rot("head", k(0, Z, 0.35, ([-2, 0, 9], BACK), 0.9, ([-2, 0, 8], S), 1.3, (Z, S)))
    a.rot("chest", k(0, Z, 0.35, ([-3, 0, 0], S), 0.9, ([-3, 0, 0], S), 1.3, (Z, S)))
    g.append(a)
    # enojo: puños abajo, se echa al frente y tiembla de coraje
    a = Anim("angry", 1.4, False)
    tiembla = "math.sin(q.anim_time*1900)*1.3"
    for lado, sg in (("right", 1), ("left", -1)):
        a.rot(f"{lado}_arm", k(0, Z, 0.25, ([16, 0, 12 * sg], BACK), 1.1, ([14, 0, 10 * sg], S), 1.4, (Z, S)))
        a.rot(f"{lado}_forearm", k(0, Z, 0.25, ([-40, 0, 0], BACK), 1.1, ([-36, 0, 0], S), 1.4, (Z, S)))
    a.rot("chest", k(0, Z, 0.25, [11, 0, tiembla], 1.1, [10, 0, tiembla], 1.4, Z))
    a.rot("head", k(0, Z, 0.25, ([-7, 0, 0], BACK), 1.1, ([-6, 0, 0], S), 1.4, (Z, S)))
    g.append(a)
    # sorpresa: se echa atrás de golpe con las manos abiertas
    a = Anim("surprised", 0.9, False)
    for lado, sg in (("right", 1), ("left", -1)):
        a.rot(f"{lado}_arm", k(0, Z, 0.14, ([-44, 0, 40 * sg], BACK), 0.55, ([-38, 0, 34 * sg], S), 0.9, (Z, S)))
        a.rot(f"{lado}_forearm", k(0, Z, 0.14, ([-56, 0, 0], BACK), 0.55, ([-50, 0, 0], S), 0.9, (Z, S)))
    a.rot("chest", k(0, Z, 0.14, ([-11, 0, 0], BACK), 0.55, ([-8, 0, 0], S), 0.9, (Z, S)))
    a.rot("head", k(0, Z, 0.14, ([-12, 0, 0], BACK), 0.55, ([-9, 0, 0], S), 0.9, (Z, S)))
    g.append(a)
    # miedo: las manos a la cara, encogido y temblando (se repite)
    a = Anim("scared", 1.0, True)
    tm = "math.sin(q.anim_time*2200)*1.5"
    for lado, sg in (("right", 1), ("left", -1)):
        a.rot(f"{lado}_arm", [-72, 0, -18 * sg])
        a.rot(f"{lado}_forearm", [-112, 0, 0])
    a.rot("chest", [9, 0, tm])
    a.rot("head", [10, tm, 0])
    g.append(a)
    return g


def todo():
    for p in PERSONAJES:
        personaje(p)
        retrato(p)
    animaciones()


if __name__ == "__main__":
    todo()
    print("personajes listos")
