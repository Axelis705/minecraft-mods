#!/usr/bin/env python3
"""Dibuja los gestos del jugador (gestos.animation.json) sobre el modelo de jugador de Minecraft, para revisarlos sin abrir el juego.

Uso: python3 herramientas/ver_gestos.py [skin.png] [salida.png] [gesto ...]
     Sin skin usa una de muestra del Core. Cada fila es un gesto; cada columna un momento (de frente y de 3/4).
Dibuja las 6 partes con la textura de la skin (sin la segunda capa), con la misma rotación que Minecraft (Z·Y·X) y el mismo acomodo
de la textura que ModelPart.Cube. Sirve para cualquier .animation.json de jugador (otro archivo: VER_GESTOS_ARCHIVO=ruta).
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "axelis_core")
ARCHIVO = os.environ.get("VER_GESTOS_ARCHIVO", os.path.join(RES, "animations", "gestos.animation.json"))


# ------------------------------------------------------------------ animación (como Clip.java: cuadros clave, easing, catmullrom)

def ease(nombre, x):
    n = (nombre or "linear").lower()
    if n == "easeinoutsine":
        return -(math.cos(math.pi * x) - 1) / 2
    if n == "easeoutback":
        c1 = 1.70158
        c3 = c1 + 1
        return 1 + c3 * (x - 1) ** 3 + c1 * (x - 1) ** 2
    return x


def cuadros(pista):
    out = []
    for t, v in pista.items():
        if isinstance(v, list):
            out.append((float(t), v, "linear", False))
        else:
            out.append((float(t), v.get("vector", v.get("post")), v.get("easing", "linear"), v.get("lerp_mode") == "catmullrom"))
    return sorted(out)


def valor(pista, t):
    k = cuadros(pista)
    if t <= k[0][0]:
        return k[0][1]
    if t >= k[-1][0]:
        return k[-1][1]
    for i in range(len(k) - 1):
        a, b = k[i], k[i + 1]
        if a[0] <= t <= b[0]:
            f = (t - a[0]) / max(1e-6, b[0] - a[0])
            if a[3] or b[3]:
                p0 = k[i - 1][1] if i > 0 else a[1]
                p3 = k[i + 2][1] if i + 2 < len(k) else b[1]
                return [0.5 * (2 * p1 + (-q0 + p2) * f + (2 * q0 - 5 * p1 + 4 * p2 - q3) * f * f + (-q0 + 3 * p1 - 3 * p2 + q3) * f ** 3)
                        for q0, p1, p2, q3 in zip(p0, a[1], b[1], p3)]
            e = ease(b[2], f)
            return [x + (y - x) * e for x, y in zip(a[1], b[1])]
    return k[-1][1]


# ------------------------------------------------------------------ el modelo de jugador (como PlayerModel de 1.20.1)

def partes(delgada):
    w = 3 if delgada else 4
    # nombre, pivote, origen de la caja, tamaño, uv
    return [
        ("head", (0, 0, 0), (-4, -8, -4), (8, 8, 8), (0, 0)),
        ("body", (0, 0, 0), (-4, 0, -2), (8, 12, 4), (16, 16)),
        ("right_arm", (-5, 2.5 if delgada else 2, 0), (-w + 1, -2, -2), (w, 12, 4), (40, 16)),
        ("left_arm", (5, 2.5 if delgada else 2, 0), (-1, -2, -2), (w, 12, 4), (32, 48)),
        ("right_leg", (-1.9, 12, 0), (-2, 0, -2), (4, 12, 4), (0, 16)),
        ("left_leg", (1.9, 12, 0), (-2, 0, -2), (4, 12, 4), (16, 48)),
    ]


def rot(x, y, z):
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def caras(o, s, uv):
    x0, y0, z0 = o
    x1, y1, z1 = o[0] + s[0], o[1] + s[1], o[2] + s[2]
    w, h, d = s
    u, v = uv
    V = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    f4, f5, f6, f7, f8, f9 = u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w
    f10, f11, f12 = v, v + d, v + d + h
    return [
        ([V[5], V[4], V[0], V[1]], f5, f10, f6, f11),   # arriba (y menor)
        ([V[2], V[3], V[7], V[6]], f6, f11, f7, f10),   # abajo
        ([V[0], V[4], V[7], V[3]], f4, f11, f5, f12),
        ([V[1], V[0], V[3], V[2]], f5, f11, f6, f12),   # frente (z menor)
        ([V[4], V[5], V[6], V[7]], f6, f11, f8, f12),
        ([V[5], V[1], V[2], V[6]], f8, f11, f9, f12),
    ]


def dibujar(skin, delgada, pose, yaw_vista, tam=150):
    """pose: hueso -> (rx, ry, rz) en grados. Devuelve una imagen RGBA."""
    escala = tam / 40.0
    img = Image.new("RGBA", (tam, int(tam * 1.0)), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    cvy = math.radians(yaw_vista)
    vista = np.array([[math.cos(cvy), 0, math.sin(cvy)], [0, 1, 0], [-math.sin(cvy), 0, math.cos(cvy)]])
    quads = []
    sk = np.array(skin)
    for nombre, piv, o, s, uv in partes(delgada):
        r = pose.get(nombre, (0, 0, 0))
        # el reposo de Minecraft (los brazos un poquito afuera)
        if nombre not in pose and nombre == "right_arm":
            r = (0, 0, 5)
        if nombre not in pose and nombre == "left_arm":
            r = (0, 0, -5)
        R = rot(*[math.radians(a) for a in r])
        for verts, u1, v1, u2, v2 in caras(o, s, uv):
            P = [np.array(piv) + R @ np.array(p) for p in verts]
            # Minecraft dibuja con y hacia abajo y x volteada (escala -1,-1,1); aquí: x de la imagen = x del modelo vista de frente
            P = [vista @ np.array([p[0], p[1], p[2]]) for p in P]
            W, H = int(abs(u2 - u1)), int(abs(v2 - v1))
            su = 1 if u2 > u1 else -1
            sv = 1 if v2 > v1 else -1
            for i in range(W):
                for j in range(H):
                    a0, a1 = i / W, (i + 1) / W
                    b0, b1 = j / H, (j + 1) / H

                    def pt(s_, t_):
                        return (1 - t_) * ((1 - s_) * P[1] + s_ * P[0]) + t_ * ((1 - s_) * P[2] + s_ * P[3])
                    q = [pt(a0, b0), pt(a1, b0), pt(a1, b1), pt(a0, b1)]
                    tx = int(u1 + su * i + (0 if su > 0 else -1))
                    ty = int(v1 + sv * j + (0 if sv > 0 else -1))
                    c = sk[ty, tx]
                    if c[3] < 10:
                        continue
                    # normal: que la cara mire a la cámara (la cámara ve hacia +z, desde z negativa)
                    nrm = np.cross(q[1] - q[0], q[3] - q[0])
                    prof = sum(p[2] for p in q) / 4
                    quads.append((prof, q, tuple(int(x) for x in c[:3]), nrm[2]))
    quads.sort(key=lambda a: -a[0])
    cx, cy = tam / 2, tam * 0.36
    for prof, q, col, nz in quads:
        luz = 0.75 + 0.25 * min(1, abs(nz) / max(1e-6, 1))
        col = tuple(int(c * luz) for c in col)
        dr.polygon([(cx + p[0] * escala * 1.0, cy + p[1] * escala) for p in q], fill=col + (255,))
    return img


def main():
    args = sys.argv[1:]
    skin_p = args[0] if args and args[0].endswith(".png") and os.path.exists(args[0]) else os.path.join(RES, "textures/entity/persona/iker.png")
    if args and args[0].endswith(".png"):
        args = args[1:]
    salida = args[0] if args and args[0].endswith(".png") else "gestos.png"
    if args and args[0].endswith(".png"):
        args = args[1:]
    skin = Image.open(skin_p).convert("RGBA")
    a = np.array(skin)
    delgada = sum(1 for y in range(20, 32) if a[y, 54, 3] == 0) >= 10
    datos = json.load(open(ARCHIVO))["animations"]
    nombres = [n for n in datos if not args or n.split(".")[-1] in args]
    cols = 6
    tam = 150
    hoja = Image.new("RGB", (120 + cols * tam * 2, len(nombres) * tam), (70, 92, 120))
    dr = ImageDraw.Draw(hoja)
    for fi, n in enumerate(nombres):
        an = datos[n]
        largo = an["animation_length"]
        dr.text((6, fi * tam + tam // 2 - 6), n.split(".")[-1], fill=(255, 255, 255))
        for ci in range(cols):
            t = largo * (ci + 0.5) / cols
            pose = {h: tuple(valor(p["rotation"], t)) for h, p in an["bones"].items() if "rotation" in p}
            for vi, yv in enumerate((0, 35)):
                im = dibujar(skin, delgada, pose, yv, tam)
                hoja.paste(im, (120 + (ci * 2 + vi) * tam, fi * tam), im)
            dr.text((120 + ci * 2 * tam + 4, fi * tam + 4), f"{t:.2f}s", fill=(230, 230, 230))
    hoja.save(salida)
    print("hoja:", salida, len(nombres), "gestos", "(brazos delgados)" if delgada else "")


if __name__ == "__main__":
    main()
