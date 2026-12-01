"""Ayudas de pixel art para las texturas de Axelis Cocktails (16x16 al estilo de Minecraft, con contorno y luz de arriba a la izquierda)."""
import math
import os
import random
from PIL import Image

RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(RAIZ, "assets", "axelis_cocktails")
DATA = os.path.join(RAIZ, "data", "axelis_cocktails")


def c(h, a=255):
    """'#rrggbb' -> (r, g, b, a)."""
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def argb(v):
    """0xAARRGGBB -> (r, g, b, a)."""
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255, 255)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(4))


def mul(a, f):
    return (min(255, int(a[0] * f)), min(255, int(a[1] * f)), min(255, int(a[2] * f)), a[3])


def alfa(a, x):
    return (a[0], a[1], a[2], x)


def img(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def put(im, x, y, col):
    x, y = int(x), int(y)
    if 0 <= x < im.width and 0 <= y < im.height and col is not None:
        if col[3] < 255 and im.getpixel((x, y))[3] > 0:
            base = im.getpixel((x, y))
            t = col[3] / 255
            col = (int(base[0] + (col[0] - base[0]) * t), int(base[1] + (col[1] - base[1]) * t), int(base[2] + (col[2] - base[2]) * t),
                   max(base[3], col[3]))
        im.putpixel((x, y), col)


def rect(im, x0, y0, x1, y1, col):
    """Rectángulo lleno, x1 y y1 incluidos."""
    for y in range(int(y0), int(y1) + 1):
        for x in range(int(x0), int(x1) + 1):
            put(im, x, y, col)


def line(im, x0, y0, x1, y1, col):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
    for i in range(n):
        t = i / max(1, n - 1)
        put(im, round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t), col)


def bola(im, cx, cy, r, pal):
    """Esfera con luz de arriba a la izquierda. pal = [oscuro, medio, claro, brillo]."""
    for y in range(int(cy - r - 1), int(cy + r + 2)):
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            if d <= r:
                luz = -(dx + dy) / (r * 1.6) + 0.15
                k = 0 if luz < -0.35 else 1 if luz < 0.1 else 2
                col = pal[k]
                if d < r * 0.45 and dx < 0 and dy < 0 and len(pal) > 3 and luz > 0.35:
                    col = pal[3]
                put(im, x, y, col)


def ovalo(im, cx, cy, rx, ry, pal, inclinado=0.0):
    for y in range(int(cy - ry - 1), int(cy + ry + 2)):
        for x in range(int(cx - rx - 1), int(cx + rx + 2)):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            if inclinado:
                ca, sa = math.cos(inclinado), math.sin(inclinado)
                dx, dy = dx * ca + dy * sa, -dx * sa + dy * ca
            v = (dx / rx) ** 2 + (dy / ry) ** 2
            if v <= 1:
                luz = -(dx / rx + dy / ry) * 0.6 + 0.1
                k = 0 if luz < -0.3 else 1 if luz < 0.15 else 2
                col = pal[k]
                if v < 0.25 and luz > 0.4 and len(pal) > 3:
                    col = pal[3]
                put(im, x, y, col)


def contorno(im, col=(28, 18, 20, 255), solo_afuera=True):
    """Contorno de 1 px alrededor de lo opaco (como los objetos de Minecraft)."""
    w, h = im.size
    src = im.copy()
    for y in range(h):
        for x in range(w):
            if src.getpixel((x, y))[3] > 0:
                continue
            vecino = False
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src.getpixel((nx, ny))[3] > 160:
                    vecino = True
                    break
            if vecino:
                im.putpixel((x, y), col)
    return im


def oscurecer_borde(im, col_mult=0.7):
    """Oscurece un poco los píxeles opacos que tocan lo transparente (da volumen sin contorno negro)."""
    w, h = im.size
    src = im.copy()
    for y in range(h):
        for x in range(w):
            p = src.getpixel((x, y))
            if p[3] == 0:
                continue
            for dx, dy in ((1, 0), (0, 1)):
                nx, ny = x + dx, y + dy
                if not (0 <= nx < w and 0 <= ny < h) or src.getpixel((nx, ny))[3] == 0:
                    im.putpixel((x, y), mul(p, col_mult))
                    break
    return im


def ruido(im, x0, y0, x1, y1, base, var=0.08, semilla=1):
    r = random.Random(semilla)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(im, x, y, mul(base, 1 + (r.random() - 0.5) * 2 * var))


def guardar(im, rel):
    p = os.path.join(ASSETS, "textures", rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    im.save(p)
    return p


def escribir(ruta_abs, texto):
    os.makedirs(os.path.dirname(ruta_abs), exist_ok=True)
    with open(ruta_abs, "w", encoding="utf-8") as fh:
        fh.write(texto)


# letras de 3x5 para etiquetas pequeñas
LETRAS = {
    "A": ["010", "101", "111", "101", "101"], "B": ["110", "101", "110", "101", "110"], "C": ["011", "100", "100", "100", "011"],
    "D": ["110", "101", "101", "101", "110"], "E": ["111", "100", "110", "100", "111"], "F": ["111", "100", "110", "100", "100"],
    "G": ["011", "100", "101", "101", "011"], "H": ["101", "101", "111", "101", "101"], "I": ["111", "010", "010", "010", "111"],
    "J": ["001", "001", "001", "101", "010"], "K": ["101", "110", "100", "110", "101"], "L": ["100", "100", "100", "100", "111"],
    "M": ["101", "111", "111", "101", "101"], "N": ["101", "111", "111", "111", "101"], "O": ["010", "101", "101", "101", "010"],
    "P": ["110", "101", "110", "100", "100"], "Q": ["010", "101", "101", "111", "011"], "R": ["110", "101", "110", "101", "101"],
    "S": ["011", "100", "010", "001", "110"], "T": ["111", "010", "010", "010", "010"], "U": ["101", "101", "101", "101", "111"],
    "V": ["101", "101", "101", "101", "010"], "W": ["101", "101", "111", "111", "101"], "X": ["101", "101", "010", "101", "101"],
    "Y": ["101", "101", "010", "010", "010"], "Z": ["111", "001", "010", "100", "111"], "0": ["111", "101", "101", "101", "111"],
    "1": ["010", "110", "010", "010", "111"], "2": ["110", "001", "010", "100", "111"], "3": ["110", "001", "010", "001", "110"],
    "5": ["111", "100", "110", "001", "110"], "7": ["111", "001", "010", "010", "010"], " ": ["000", "000", "000", "000", "000"],
    "★": ["010", "111", "010", "101", "000"],
}


def texto(im, x, y, s, col):
    for ch in s.upper():
        g = LETRAS.get(ch, LETRAS[" "])
        for j, fila in enumerate(g):
            for i, v in enumerate(fila):
                if v == "1":
                    put(im, x + i, y + j, col)
        x += 4
    return x
