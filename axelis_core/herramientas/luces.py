"""Texturas de las luces y efectos del Core 1.8 (partículas que brillan, efectos de pantalla).

Las de luz van "premultiplicadas" (el color ya trae la fuerza): se suman sobre lo que hay (brillan en la oscuridad). El humo, la viñeta,
el destello y los rayos de pantalla van blancos con transparencia (el color se pone al dibujar).
Uso: python3 herramientas/luces.py
"""
import os

import numpy as np
from PIL import Image

A = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "axelis_core")
FX = os.path.join(A, "textures", "fx")


def smooth(a, b, v):
    k = np.clip((v - a) / (b - a), 0, 1)
    return k * k * (3 - 2 * k)


def guardar(val, nombre, premult=True, color=(255, 255, 255), blur=True, clamp=True):
    val = np.clip(val, 0, 1)
    img = np.zeros(val.shape + (4,), np.uint8)
    for i in range(3):
        img[..., i] = (val * color[i]).astype(np.uint8) if premult else color[i]
    # las de luz, opacas: la fuerza va solo en el color (así suman igual si el pincel usa la opacidad, desde 1.21.2, o no)
    img[..., 3] = 255 if premult else (val * 255).astype(np.uint8)
    p = os.path.join(FX, nombre)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    Image.fromarray(img, "RGBA").save(p, optimize=True)
    meta = []
    if blur:
        meta.append('"blur": true')
    if clamp:
        meta.append('"clamp": true')
    with open(p + ".mcmeta", "w") as fh:
        fh.write('{\n  "texture": {\n    ' + ',\n    '.join(meta) + '\n  }\n}\n')


def malla(n, m=None):
    m = m or n
    y, x = np.mgrid[0:m, 0:n]
    dx = (x - n / 2 + 0.5) / (n / 2)
    dy = (y - m / 2 + 0.5) / (m / 2)
    return dx, dy, np.sqrt(dx ** 2 + dy ** 2)


def ruido(n, semilla, octavas=4):
    """Ruido suave que se repite (para el humo)."""
    rng = np.random.default_rng(semilla)
    total = np.zeros((n, n))
    amp, peso = 1.0, 0.0
    for o in range(octavas):
        k = 4 * 2 ** o
        base = rng.random((k, k))
        img = Image.fromarray((base * 255).astype(np.uint8)).resize((n, n), Image.BICUBIC)
        total += amp * (np.asarray(img) / 255.0)
        peso += amp
        amp *= 0.5
    return total / peso


def luz():
    # brillo suave: centro casi blanco y un halo largo (como una luz de verdad, no un círculo)
    dx, dy, r = malla(64)
    v = 0.85 * np.exp(-(r / 0.16) ** 2) + 0.45 * np.exp(-(r / 0.42) ** 2) + 0.12 * np.exp(-(r / 0.8) ** 2)
    v *= 1 - smooth(0.85, 1.0, r)
    guardar(v, "luz.png")


def chispa():
    # una raya de luz con la punta más brillante (se estira con la velocidad)
    n, m = 64, 16
    dx, dy, _ = malla(n, m)
    largo = np.clip(1 - np.abs(dx), 0, 1) ** 0.6
    punta = np.exp(-((dx - 0.55) / 0.3) ** 2)
    v = np.exp(-(dy / 0.32) ** 2) * largo * (0.55 + 0.6 * punta)
    guardar(v, "chispa.png")


def destello():
    # estrellita de 4 puntas con un punto brillante
    dx, dy, r = malla(64)
    rayos = np.exp(-(np.abs(dx) / 0.05)) * np.clip(1 - np.abs(dy), 0, 1) ** 2 + np.exp(-(np.abs(dy) / 0.05)) * np.clip(1 - np.abs(dx), 0, 1) ** 2
    diag = 0.35 * (np.exp(-np.abs(dx - dy) / 0.05) + np.exp(-np.abs(dx + dy) / 0.05)) * np.clip(1 - r, 0, 1) ** 3
    v = 0.9 * np.exp(-(r / 0.12) ** 2) + 0.8 * rayos + diag
    v *= 1 - smooth(0.9, 1.0, r)
    guardar(v, "destello.png")


def humo():
    # bocanada suave con textura (blanca; el color y la luz se ponen al dibujar)
    dx, dy, r = malla(64)
    nz = ruido(64, 7)
    forma = (1 - smooth(0.25, 0.95, r + (nz - 0.5) * 0.35)) * (0.5 + 0.6 * nz) * (1 - smooth(0.7, 1.0, r))
    guardar(forma, "humo.png", premult=False)


def onda():
    # anillo de onda expansiva: borde de afuera nítido y estela suave hacia adentro
    dx, dy, r = malla(128)
    v = np.exp(-((r - 0.9) / 0.035) ** 2) + 0.45 * np.exp(-((r - 0.8) / 0.12) ** 2) * (r < 0.92)
    v *= 1 - smooth(0.96, 1.0, r)
    guardar(v, "onda.png")


def rayo():
    # columna de luz: fuerte en el centro, se apaga hacia los lados y hacia arriba
    n, m = 32, 128
    y, x = np.mgrid[0:m, 0:n]
    dx = (x - n / 2 + 0.5) / (n / 2)
    alto = y / (m - 1)                     # 0 arriba, 1 abajo
    v = (np.exp(-(dx / 0.22) ** 2) + 0.35 * np.exp(-(dx / 0.6) ** 2)) * smooth(0.0, 0.85, alto) * (1 - smooth(0.92, 1.0, alto) * 0.6)
    guardar(v, "rayo.png", clamp=False)


def vineta():
    # orillas oscuras con degradado suave (blanca: se tiñe del color de la viñeta)
    dx, dy, r = malla(128)
    rr = np.sqrt((dx * 0.92) ** 2 + (dy * 1.0) ** 2)
    v = smooth(0.45, 1.25, rr) ** 1.4
    guardar(v, "vineta.png", premult=False)


def destello_pantalla():
    # destello de pantalla: el centro más fuerte y las orillas un poco menos
    dx, dy, r = malla(128)
    v = 0.55 + 0.45 * (1 - smooth(0.0, 1.2, r))
    guardar(v, "destello_pantalla.png", premult=False)


def brillo_pantalla():
    # brillo redondo para la pantalla (centro de los rayos): blanco con transparencia
    dx, dy, r = malla(128)
    v = 0.9 * np.exp(-(r / 0.14) ** 2) + 0.4 * np.exp(-(r / 0.45) ** 2)
    v *= 1 - smooth(0.9, 1.0, r)
    guardar(v, "brillo_pantalla.png", premult=False)


def rayos_pantalla():
    # rayos de luz que salen de un punto (se giran despacio al dibujarlos)
    dx, dy, r = malla(256)
    ang = np.arctan2(dy, dx)
    rng = np.random.default_rng(3)
    v = np.zeros_like(r)
    for _ in range(26):
        a0 = rng.uniform(-np.pi, np.pi)
        ancho = rng.uniform(0.025, 0.09)
        fuerza = rng.uniform(0.35, 1.0)
        d = np.angle(np.exp(1j * (ang - a0)))
        v += fuerza * np.exp(-(d / ancho) ** 2)
    v = np.clip(v, 0, 1.2) * np.exp(-(r / 0.55) ** 1.5) * smooth(0.0, 0.08, r) + 0.6 * np.exp(-(r / 0.12) ** 2)
    v *= 1 - smooth(0.92, 1.0, r)
    guardar(v, "rayos.png", premult=False)


if __name__ == "__main__":
    luz()
    chispa()
    destello()
    humo()
    onda()
    rayo()
    vineta()
    destello_pantalla()
    brillo_pantalla()
    rayos_pantalla()
    print("luces: luz, chispa, destello, humo, onda, rayo, viñeta, destello de pantalla, rayos")
