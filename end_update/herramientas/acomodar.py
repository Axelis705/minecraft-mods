#!/usr/bin/env python3
"""Cómo se ve cada objeto en la mano, en el inventario y en el suelo: calcula el "display" de su json a partir de hacia dónde debe apuntar.

Se dice hacia dónde va la hoja y hacia dónde va el filo; los ángulos y el centrado salen solos. Para verlo sin abrir el juego:
axelis_core/herramientas/visor/VisorObjeto.java.

    python3 end_update/herramientas/acomodar.py
"""
import json
import os

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
R = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "end_update")


def puntos(geo):
    """Las esquinas del modelo, en el espacio del objeto alrededor de su centro (en dieciseisavos)."""
    g = json.load(open(os.path.join(R, "geo", geo + ".geo.json")))["minecraft:geometry"][0]
    s = []
    for b in g["bones"]:
        for c in b.get("cubes", []):
            o, t = np.array(c["origin"], float), np.array(c["size"], float)
            piv, rot = np.array(c.get("pivot", [0, 0, 0]), float), np.radians(c.get("rotation", [0, 0, 0]))
            x, y, z = rot * (-1, -1, 1)
            m = rz(z) @ ry(y) @ rx(x)
            for k in range(8):
                p = o + t * ((k & 1), (k >> 1) & 1, (k >> 2) & 1)
                p = piv + m @ (p - piv)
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
        d = json.load(open(f))
        d["display"] = display
        json.dump(d, open(f, "w"), indent=1)


def colmillo():
    p = puntos("colmillo")
    grados = np.radians
    puno = (0, 9.5, 0)
    tercera = pose(rx(grados(24)), 0.62, puno, (0, 2.2, 0.6))
    # en primera persona: x a la derecha, y arriba, z hacia el jugador
    primera = pose(hacia((-0.20, 0.95, -0.22), (-0.62, 0.0, -0.78)), 0.35, puno, (2.6, -0.5, -2.2))
    casilla = rz(grados(-45)) @ ry(grados(-68))
    guardar("colmillo", {
        "thirdperson_righthand": tercera, "thirdperson_lefthand": espejo(tercera),
        "firstperson_righthand": primera, "firstperson_lefthand": espejo(primera),
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
        "gui": plano(p, casilla, 16.4),
        "fixed": plano(p, ry(np.pi) @ casilla, 16.4),
    })


if __name__ == "__main__":
    colmillo()
