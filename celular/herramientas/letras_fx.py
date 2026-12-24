"""Texturas de los efectos de las letras (grieta del suelo, hueco del árbol, lava y agua que escurren, gota, aro y hoja).
Uso: python3 letras_fx.py"""
import math, random
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = Path(__file__).parent / "../src/main/resources/assets/celular/textures/misc/letras"
OUT.mkdir(parents=True, exist_ok=True)


def guarda(im, n):
    im.save(OUT / n, optimize=True)


def grieta():
    r = random.Random(7)
    W, H, S = 256, 64, 4
    im = Image.new("L", (W * S, H * S), 0)
    d = ImageDraw.Draw(im)
    arriba, abajo, y = [], [], H / 2
    for x in range(0, W + 1, 8):
        t = x / W
        g = math.sin(math.pi * t) ** .6 * H * .30
        y += r.uniform(-3.5, 3.5)
        y = y * .8 + H / 2 * .2
        arriba.append((x * S, (y - g * r.uniform(.55, 1)) * S))
        abajo.append((x * S, (y + g * r.uniform(.55, 1)) * S))
        if 0 < x < W and r.random() < .55:          # rajaditas hacia los lados
            s = r.choice((-1, 1)); px, py, w = x * S, (y + s * g * .7) * S, 9
            for _ in range(3):
                nx, ny = px + r.uniform(-14, 14) * S / 2, py + s * r.uniform(4, 9) * S / 2
                d.line((px, py, nx, ny), fill=255, width=w); px, py, w = nx, ny, max(2, w - 3)
    d.polygon(arriba + abajo[::-1], fill=255)
    a = im.resize((W, H), Image.LANCZOS)
    guarda(Image.merge("RGBA", (Image.new("L", a.size, 255),) * 3 + (a,)), "grieta.png")
    # la luz de adentro: el mismo dibujo, más angosto y difuminado
    n = np.asarray(a.filter(ImageFilter.GaussianBlur(5)), float) / 255
    g = np.clip((n - .45) * 2.2, 0, 1) ** 1.2
    guarda(Image.fromarray(np.dstack([np.full((H, W, 3), 255), g * 255]).astype("uint8"), "RGBA"), "grieta_luz.png")


def hueco():
    W, H = 32, 64
    r = random.Random(3)
    a = np.zeros((H, W, 4))
    for y in range(H):
        for x in range(W):
            dx, dy = (x - 15.5) / 15.5, (y - 34) / 32
            k = max(0, 1 - math.hypot(dx * .95, dy * .8))
            veta = .5 + .5 * math.sin(x * 1.4 + math.sin(y * .22) * 2.2)
            c = np.array([38, 20, 10]) * (.8 + .35 * veta) + np.array([255, 176, 74]) * k ** 1.5 * (.85 + .15 * r.random())
            borde = min(x, W - 1 - x, y, H - 1 - y)
            a[y, x] = (*np.clip(c * (.35 if borde == 0 else .7 if borde == 1 else 1), 0, 255), 255)
    guarda(Image.fromarray(a.astype("uint8"), "RGBA"), "hueco.png")


def colada(n, oscuro, medio, claro, alfa):
    """Un chorro de 16 x 64 cuadritos que se repite cada 32: así se puede deslizar sin que se note el corte."""
    W, H = 16, 32
    r = random.Random(n)
    v = np.zeros((H, W))
    for f, p in ((1, .5), (2, .3), (4, .2)):
        ph, fx = r.uniform(0, 6), r.uniform(.4, 1.1)
        for y in range(H):
            for x in range(W):
                v[y, x] += p * math.sin(2 * math.pi * y / H * f + x * fx + ph) * math.cos(x * .5 * f + ph)
    v += np.array([[r.uniform(-.22, .22) for _ in range(W)] for _ in range(H)])
    v = (v - v.min()) / (v.max() - v.min())
    o, m, c = (np.array(q, float) for q in (oscuro, medio, claro))
    im = np.zeros((H, W, 4))
    for y in range(H):
        for x in range(W):
            t = round(v[y, x] * 5) / 5
            col = o + (m - o) * t * 2 if t < .5 else m + (c - m) * (t - .5) * 2
            b = abs(x - 7.5) / 7.5
            im[y, x] = (*(col * (1 - .28 * b ** 3)), alfa if b < .9 else alfa * .6)
    im = np.vstack([im, im]).astype("uint8")
    guarda(Image.fromarray(im, "RGBA").resize((64, 256), Image.NEAREST), f"colada_{n}.png")


def gota():
    S = 8
    im = Image.new("L", (32 * S, 32 * S), 0)
    d = ImageDraw.Draw(im)
    d.ellipse((8 * S, 12 * S, 24 * S, 28 * S), fill=255)
    d.polygon([(16 * S, 2 * S), (9.2 * S, 16 * S), (22.8 * S, 16 * S)], fill=255)
    a = im.resize((32, 32), Image.LANCZOS)
    c = np.full((32, 32, 3), 215.)
    yy, xx = np.mgrid[0:32, 0:32]
    c += np.clip(1 - np.hypot(xx - 13, yy - 17) / 6, 0, 1)[..., None] * 90
    guarda(Image.fromarray(np.dstack([np.clip(c, 0, 255), np.asarray(a, float)]).astype("uint8"), "RGBA"), "gota.png")


def aro():
    yy, xx = np.mgrid[0:64, 0:64]
    r = np.hypot(xx - 31.5, yy - 31.5) / 31.5
    a = np.clip(1 - np.abs(r - .84) / .11, 0, 1) + .45 * np.clip(1 - np.abs(r - .55) / .08, 0, 1)
    v = np.clip(a, 0, 1)[..., None] * 255
    guarda(Image.fromarray(np.dstack([v, v, v, np.full((64, 64), 255)]).astype("uint8"), "RGBA"), "aro.png")


def hoja():
    p = ["......##", "...#####", "..######", ".#######", ".######.", "######..", "####....", "#......."]
    im = np.zeros((8, 8, 4), "uint8")
    r = random.Random(5)
    for y in range(8):
        for x in range(8):
            if p[y][x] == "#":
                g = 255 - (70 if x + y == 7 else r.randrange(0, 50))
                im[y, x] = (g, g, g, 255)
    guarda(Image.fromarray(im, "RGBA").resize((32, 32), Image.NEAREST), "hoja.png")


grieta(); hueco(); gota(); aro(); hoja()
colada("lava", (198, 52, 6), (255, 122, 18), (255, 226, 96), 255)
colada("agua", (38, 98, 210), (74, 150, 240), (206, 238, 255), 205)
print(*(f"{p.name} {p.stat().st_size}" for p in sorted(OUT.iterdir())), sep="\n")
