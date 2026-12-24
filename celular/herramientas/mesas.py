"""Los fondos de los juegos del celular: el cuarto y la mesa de Boom!, y el escenario de la subasta (Draft!). Se pintan al doble y se achican."""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1000, 480
S = 2


def _capa():
    return Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))


def _grad(c0, c1):
    t = np.linspace(0, 1, H * S)[:, None, None]
    a = np.array(c0, float)[None, None, :] * (1 - t) + np.array(c1, float)[None, None, :] * t
    return Image.fromarray(np.broadcast_to(a, (H * S, W * S, 3)).astype(np.uint8)).convert("RGBA")


def _luz(im, x, y, rx, ry, col, a):
    """Una luz suave en forma de óvalo."""
    yy, xx = np.mgrid[0:H * S, 0:W * S]
    d = np.sqrt(((xx - x * S) / (rx * S)) ** 2 + ((yy - y * S) / (ry * S)) ** 2)
    k = np.clip(1 - d, 0, 1) ** 1.6 * a
    m = Image.fromarray((k * 255).astype(np.uint8))
    im.paste(Image.new("RGBA", im.size, col + (255,)), (0, 0), m)


def _el(d, x, y, rx, ry, col):
    d.ellipse([(x - rx) * S, (y - ry) * S, (x + rx) * S, (y + ry) * S], fill=col)


def cuarto():
    """Un cuarto acogedor de noche: pared de madera, ventana con nieve, foquitos y una lámpara sobre la mesa."""
    r = random.Random(7)
    im = _grad((74, 44, 34), (38, 22, 22))
    d = ImageDraw.Draw(im)
    for i in range(0, W + 60, 62):                          # tablas de la pared
        s = r.randint(-7, 7)
        d.rectangle([i * S, 0, (i + 60) * S, 250 * S], fill=(80 + s, 48 + s, 37 + s, 255))
        d.rectangle([(i + 60) * S, 0, (i + 62) * S, 250 * S], fill=(48, 28, 24, 255))
    d.rectangle([0, 244 * S, W * S, 262 * S], fill=(58, 34, 27, 255))
    d.rectangle([0, 262 * S, W * S, H * S], fill=(50, 30, 27, 255))
    for i in range(262, H, 36):
        d.rectangle([0, i * S, W * S, (i + 1.5) * S], fill=(41, 24, 22, 255))
    for x in (88, 762):                                      # ventanas
        d.rounded_rectangle([x * S, 34 * S, (x + 150) * S, 168 * S], 10 * S, fill=(112, 70, 48, 255))
        v = Image.new("RGBA", (134 * S, 118 * S), (28, 40, 84, 255))
        dv = ImageDraw.Draw(v)
        for q in range(118 * S):
            k = q / (118 * S)
            dv.line([0, q, 134 * S, q], fill=(int(24 + 34 * k), int(34 + 42 * k), int(80 + 50 * k), 255))
        dv.polygon([(0, 118 * S), (0, 92 * S), (40 * S, 74 * S), (90 * S, 94 * S), (134 * S, 82 * S), (134 * S, 118 * S)], fill=(214, 226, 244, 255))
        for _ in range(46):
            a, b, c = r.random() * 134, r.random() * 100, 0.6 + r.random() * 1.3
            dv.ellipse([(a - c) * S, (b - c) * S, (a + c) * S, (b + c) * S], fill=(240, 246, 255, 220))
        im.alpha_composite(v, ((x + 8) * S, 42 * S))
        d.rectangle([(x + 73) * S, 42 * S, (x + 77) * S, 160 * S], fill=(112, 70, 48, 255))
        d.rectangle([(x + 8) * S, 99 * S, (x + 142) * S, 103 * S], fill=(112, 70, 48, 255))
    cols = [(255, 92, 84), (255, 206, 92), (96, 214, 130), (98, 176, 255), (255, 140, 196)]
    hilo, luces = [], _capa()
    dl = ImageDraw.Draw(luces)
    for i in range(0, W + 1, 4):
        hilo.append((i * S, (12 + 13 * abs(math.sin(i / 1000 * math.pi * 5))) * S))
    d.line(hilo, fill=(24, 40, 28, 255), width=2 * S)
    for i in range(0, 41):
        x, y = hilo[min(len(hilo) - 1, int(i / 40 * (len(hilo) - 1)))]
        c = cols[i % 5]
        dl.ellipse([x - 13 * S, y - 7 * S, x + 13 * S, y + 19 * S], fill=c + (70,))
    im.alpha_composite(luces.filter(ImageFilter.GaussianBlur(7 * S)))
    for i in range(0, 41):
        x, y = hilo[min(len(hilo) - 1, int(i / 40 * (len(hilo) - 1)))]
        c = cols[i % 5]
        d.ellipse([x - 3.4 * S, y + 1 * S, x + 3.4 * S, y + 10 * S], fill=c + (255,))
        d.ellipse([x - 1.6 * S, y + 2.4 * S, x + .4 * S, y + 5 * S], fill=(255, 255, 255, 190))
    _luz(im, 500, 250, 560, 300, (255, 196, 120), .30)
    a = np.asarray(im).astype(float)
    yy, xx = np.mgrid[0:H * S, 0:W * S]
    v = 1 - .42 * np.clip(np.hypot((xx / (W * S) - .5) * 1.5, (yy / (H * S) - .5) * 1.4) - .35, 0, 1)
    a[..., :3] *= v[..., None]
    return Image.fromarray(a.astype(np.uint8)).resize((W, H), Image.LANCZOS)


def mesa():
    """La mesa (el centro y los radios son los de BoomScreen: 0.5, 0.585, 0.385 y 0.315)."""
    x, y, rx, ry = 500, .585 * H, .385 * W, .315 * H
    im = _capa()
    som = _capa()
    _el(ImageDraw.Draw(som), x, y + 22, rx + 16, ry + 16, (0, 0, 0, 150))
    im.alpha_composite(som.filter(ImageFilter.GaussianBlur(10 * S)))
    d = ImageDraw.Draw(im)
    _el(d, x, y + 13, rx + 12, ry + 11, (70, 38, 23, 255))                 # el canto
    _el(d, x, y, rx + 12, ry + 11, (156, 94, 54, 255))
    _el(d, x, y - 1, rx + 9, ry + 8, (184, 116, 68, 255))
    _el(d, x, y + 1, rx - 8, ry - 7, (120, 70, 41, 255))
    _el(d, x, y + 2, rx - 11, ry - 10, (17, 74, 50, 255))
    f = _capa()
    df = ImageDraw.Draw(f)
    _el(df, x, y + 4, rx - 13, ry - 12, (31, 112, 76, 255))
    m = f.split()[3]
    _luz(f, x, y - 18, rx * .95, ry * 1.0, (92, 186, 132), .55)
    ruido = np.random.RandomState(3).normal(0, 3.2, (H * S, W * S, 1))      # el pelito del fieltro
    a = np.clip(np.asarray(f).astype(float)[..., :3] + ruido, 0, 255).astype(np.uint8)
    f = Image.fromarray(a).convert("RGBA")
    f.putalpha(m)
    im.alpha_composite(f)
    d = ImageDraw.Draw(im)
    for q, c in ((.80, (255, 236, 170, 70)), (.785, (255, 236, 170, 38))):
        d.ellipse([(x - rx * q) * S, (y + 3 - ry * q) * S, (x + rx * q) * S, (y + 3 + ry * q) * S], outline=c, width=2 * S)
    # brillo en la madera
    b = _capa()
    db = ImageDraw.Draw(b)
    db.arc([(x - rx - 3) * S, (y - ry - 2) * S, (x + rx + 3) * S, (y + ry + 2) * S], 200, 340, fill=(255, 226, 176, 120), width=4 * S)
    im.alpha_composite(b.filter(ImageFilter.GaussianBlur(2 * S)))
    return im.resize((W, H), Image.LANCZOS)


def escenario():
    """El escenario de la subasta: telón, reflectores, público y la tarima donde sale cada carta."""
    im = _grad((64, 22, 92), (24, 12, 48))
    d = ImageDraw.Draw(im)
    for i in range(-1, 26):                                  # el telón, en pliegues
        x = i * 42
        for k in range(42):
            q = .5 + .5 * math.sin(k / 42 * 2 * math.pi)
            d.rectangle([(x + k) * S, 0, (x + k + 1) * S, 330 * S], fill=(int(94 + 70 * q), int(18 + 18 * q), int(66 + 40 * q), 255))
    for i in range(0, 9):                                    # el cenefón de arriba
        d.pieslice([(i * 125 - 8) * S, -52 * S, (i * 125 + 133) * S, 46 * S], 0, 180, fill=(196, 44, 92, 255))
        d.arc([(i * 125 - 8) * S, -52 * S, (i * 125 + 133) * S, 46 * S], 0, 180, fill=(255, 206, 110, 255), width=4 * S)
    luz = _capa()
    dl = ImageDraw.Draw(luz)
    for x0, x1 in ((150, 420), (850, 580)):
        dl.polygon([((x0 - 12) * S, 0), ((x0 + 12) * S, 0), ((x1 + 110) * S, 350 * S), ((x1 - 110) * S, 350 * S)], fill=(255, 240, 200, 70))
    im.alpha_composite(luz.filter(ImageFilter.GaussianBlur(9 * S)))
    _luz(im, 500, 190, 330, 240, (255, 206, 150), .5)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 330 * S, W * S, H * S], fill=(74, 40, 58, 255))
    for i in range(330, H, 26):
        d.rectangle([0, i * S, W * S, (i + 1.4) * S], fill=(58, 30, 48, 255))
    _luz(im, 500, 372, 420, 80, (255, 190, 140), .55)
    d = ImageDraw.Draw(im)
    for q, c in ((0, (104, 52, 34)), (-9, (206, 134, 66)), (-11, (236, 170, 92))):
        _el(d, 500, 384 + q, 190, 27, c + (255,))
    _el(d, 500, 371, 168, 21, (150, 82, 48, 255))
    r = random.Random(4)
    p = _capa()                                              # el público, de espaldas
    dp = ImageDraw.Draw(p)
    for i in range(26):
        x, y, q = i * 40 + r.randint(-8, 8), 470 + r.randint(-8, 8), r.randint(17, 23)
        dp.rounded_rectangle([(x - q) * S, (y - q) * S, (x + q) * S, (y + q) * S], 7 * S, fill=(20, 10, 34, 255))
        dp.rounded_rectangle([(x - q * 1.7) * S, (y + q * .8) * S, (x + q * 1.7) * S, (y + 80) * S], 12 * S, fill=(20, 10, 34, 255))
    im.alpha_composite(p)
    return im.resize((W, H), Image.LANCZOS)


def generar(tex):
    for n, f in (("cuarto_boom", cuarto), ("mesa_boom", mesa), ("escenario_draft", escenario)):
        im = f()
        if n == "mesa_boom":
            im.save(os.path.join(tex, "gui", n + ".png"))
        else:
            im.convert("RGB").save(os.path.join(tex, "gui", n + ".jpg"), quality=92, subsampling=0)


if __name__ == "__main__":
    generar(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "celular", "textures"))
