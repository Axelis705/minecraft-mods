#!/usr/bin/env python3
"""Cómo se ve cada objeto en la mano, en el inventario y en el suelo: calcula el "display" de su json a partir de hacia dónde debe apuntar.

Se dice hacia dónde va la hoja y hacia dónde va el filo; los ángulos y el centrado salen solos. Para verlo sin abrir el juego:
axelis_core/herramientas/visor/VisorObjeto.java.

    python3 end_update/herramientas/acomodar.py
"""
import json
import os
import sys

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from escultor import giro  # noqa: E402

R = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "end_update")


def puntos(geo):
    """Las esquinas del modelo (con sus huesos en reposo), en el espacio del objeto alrededor de su centro (en dieciseisavos)."""
    g = json.load(open(os.path.join(R, "geo", geo + ".geo.json")))["minecraft:geometry"][0]
    huesos, s = {b["name"]: b for b in g["bones"]}, []

    def girar(p, piv, rot):
        return np.array(piv, float) + giro(rot) @ (p - np.array(piv, float))

    for b in g["bones"]:
        for c in b.get("cubes", []):
            o, t = np.array(c["origin"], float), np.array(c["size"], float)
            for k in range(8):
                p = o + t * ((k & 1), (k >> 1) & 1, (k >> 2) & 1)
                if "rotation" in c:
                    p = girar(p, c["pivot"], c["rotation"])
                h = b
                while h:
                    if "rotation" in h:
                        p = girar(p, h["pivot"], h["rotation"])
                    h = huesos.get(h.get("parent"))
                s.append((-p[0], p[1] - 8, p[2]))
    return np.array(s)


def rx(a):
    c, s = np.cos(a), np.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = np.cos(a), np.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = np.cos(a), np.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler(m):
    """Los tres ángulos (como los lee Minecraft: Rx·Ry·Rz) de una matriz de giro."""
    b = np.arcsin(np.clip(m[0, 2], -1, 1))
    if abs(m[0, 2]) < 0.99999:
        a, c = np.arctan2(-m[1, 2], m[2, 2]), np.arctan2(-m[0, 1], m[0, 0])
    else:
        a, c = np.arctan2(m[2, 1], m[1, 1]), 0.0
    return [round(float(np.degrees(q)), 2) for q in (a, b, c)]


def hacia(hoja, filo):
    """El giro que deja la hoja (+y del modelo) apuntando a {@code hoja} y el filo (-z) hacia {@code filo}."""
    u = np.array(hoja, float)
    u /= np.linalg.norm(u)
    w = -np.array(filo, float)
    w -= u * w.dot(u)
    w /= np.linalg.norm(w)
    return np.column_stack([np.cross(u, w), u, w])


def pose(m, escala, agarre, donde):
    """Gira con {@code m} y pone el punto {@code agarre} (del modelo, en dieciseisavos) en {@code donde}."""
    a = np.array([-agarre[0], agarre[1] - 8, agarre[2]], float)
    t = np.array(donde, float) - m @ a * escala
    return {"rotation": euler(m), "translation": [round(float(q), 3) for q in t], "scale": [round(escala, 4)] * 3}


def plano(pts, m, lado=15.6, corre=(0, 0)):
    """Para el inventario y los marcos: lo hace tan grande como quepa en la casilla y lo centra."""
    p = pts @ m.T
    a, b = p.min(0), p.max(0)
    e = lado / max(b[0] - a[0], b[1] - a[1])
    c = (a + b) / 2 * e
    return {"rotation": euler(m), "translation": [round(float(corre[0] - c[0]), 3), round(float(corre[1] - c[1]), 3), 0], "scale": [round(float(e), 4)] * 3}


def espejo(d):
    """La otra mano: Minecraft ya refleja lo de la izquierda, así que se escribe igual."""
    return dict(d)


def guardar(nombre, display):
    """El de 1.20.1 y 1.21.1 (_3d: lo dibuja el Core) y el de 26.x (_base: lo pide assets/end_update/items)."""
    for fin in ("_3d", "_base"):
        f = os.path.join(R, "models", "item", nombre + fin + ".json")
        d = {"gui_light": "front", "textures": {"particle": "minecraft:block/obsidian"}} if fin == "_base" else {"parent": "builtin/entity", "gui_light": "front"}
        d["display"] = display
        json.dump(d, open(f, "w"), indent=1)


def colmillo(n="colmillo", puno_=9.5, mide=0.62, cerca=0.35):
    p = puntos(n)
    grados = np.radians
    puno = (0, puno_, 0)
    tercera = pose(rx(grados(24)), mide, puno, (0, 2.2, 0.6))
    # en primera persona: x a la derecha, y arriba, z hacia el jugador
    primera = pose(hacia((-0.20, 0.95, -0.22), (-0.62, 0.0, -0.78)), cerca, puno, (2.6, -0.5, -2.2))
    casilla = rz(grados(-45)) @ ry(grados(-68))
    guardar(n, {
        "thirdperson_righthand": tercera, "thirdperson_lefthand": espejo(tercera),
        "firstperson_righthand": primera, "firstperson_lefthand": espejo(primera),
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
        "gui": plano(p, casilla, 16.4),
        "fixed": plano(p, ry(np.pi) @ casilla, 16.4),
    })


def sencillo(nombre, geo, m, lado, mano, suelo, frente=0.0, primera_=0.95, alto=2.6):
    """Lo que no es un arma: en la mano se sostiene chico, de frente."""
    p = puntos(geo)
    c = (p.min(0) + p.max(0)) / 2
    medio = (-c[0], c[1] + 8, c[2])
    g = np.radians
    tercera = pose(rx(g(20)) @ ry(np.pi + frente), mano, medio, (0, 3.0, 1.2))
    primera = pose(ry(g(-28)) @ rx(g(6)) @ ry(frente), mano * primera_, medio, (1.0, alto, -1.0))
    tierra = pose(np.eye(3), suelo, medio, (0, 4.0, 0))
    guardar(nombre, {"thirdperson_righthand": tercera, "thirdperson_lefthand": espejo(tercera), "firstperson_righthand": primera, "firstperson_lefthand": espejo(primera),
                     "ground": tierra, "gui": plano(p, m, lado), "fixed": plano(p, ry(np.pi) @ m, lado)})


if __name__ == "__main__":
    colmillo()
    colmillo("daga", 4.6, 0.72, 0.44)
    g = np.radians
    sencillo("fragmento", "fragmento", rx(g(10)) @ rz(g(-38)) @ ry(g(-68)), 15.0, 0.46, 0.5, np.pi / 2)
    sencillo("escama", "escama", rx(g(12)) @ rz(g(-16)) @ ry(g(180 + 22)), 14.6, 0.42, 0.5, np.pi)
    # las alas se ven por atrás, que es su lado bonito
    sencillo("alas", "alas_objeto", rx(g(8)) @ ry(g(-14)), 16.4, 0.42, 0.42, 0.0, 0.62, 1.6)
