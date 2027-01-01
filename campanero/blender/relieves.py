"""Dibujos que se vuelven relieve o bordado (matrices de 0 a 1, fila 0 abajo)."""
import math
import os

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

AQUI = os.path.dirname(os.path.abspath(__file__))
ROM = ["XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"]
LEMA = "OMNES VVLNERANT + VLTIMA NECAT + "          # «todas hieren, la última mata»: el lema de los relojes de sol antiguos


def letra(t, f="Cinzel-Black.ttf"):
    return ImageFont.truetype(os.path.join(AQUI, f), t)


def arr(im, borroso=0):
    if borroso:
        im = im.filter(ImageFilter.GaussianBlur(borroso))
    return np.asarray(im, "f4")[::-1] / 255


def texto_en(im, t, x0, x1, y, alto, tono=255):
    """Un texto estirado de x0 a x1."""
    f = letra(alto)
    w = int(f.getlength(t))
    q = Image.new("L", (w + 4, int(alto * 1.5)), 0)
    ImageDraw.Draw(q).text((2, 0), t, font=f, fill=tono)
    bb = q.getbbox()
    q = q.crop((0, bb[1], w, bb[3])).resize((x1 - x0, bb[3] - bb[1]), Image.LANCZOS)
    im.paste(ImageChops.lighter(im.crop((x0, y, x0 + q.width, y + q.height)), q), (x0, y))


def campana(W=3072, H=768):
    im = Image.new("L", (W, H), 90)
    d = ImageDraw.Draw(im)
    Y = lambda v: int(H * (1 - v))                                       # noqa: E731

    def franja(v, g, c=255):
        d.rectangle([0, Y(v) - g, W, Y(v) + g], fill=c)
    for v, g in ((.03, 9), (.085, 5), (.235, 5), (.265, 9), (.30, 4), (.70, 4), (.735, 9), (.765, 4), (.90, 5), (.94, 10)):
        franja(v, g)
        d.rectangle([0, Y(v) + g, W, Y(v) + g + 4], fill=25)
    texto_en(im, LEMA * 2, 0, W, Y(.215), 92)
    n = 12
    for k in range(n):                                                    # una arcada gótica con las horas
        x, w = (k + .5) * W / n, W / n
        y0, y1, r = Y(.315), Y(.685), w * .40
        for g, c in ((0, 255), (9, 40), (16, 235), (22, 60)):
            a = r - g
            yc = y1 + r * 1.15
            p = [(x - a, y0 - g // 3)] + [(x - a + 2 * a * (1 - math.cos(t)) * .5, yc - math.sin(t) * r * 1.25 * (a / r) * (.55 + .45 * math.sin(t))) for t in np.linspace(0, math.pi, 24)] + [(x + a, y0 - g // 3)]
            d.polygon(p, fill=c)
        f = letra(62)
        t = ROM[k]
        d.text((x, (y0 + y1) / 2 + 38), t, font=f, fill=250, anchor="mm")
        for q in range(9):                                                # rayitos de sol sobre el número
            g = math.radians(-90 + (q - 4) * 20)
            d.line([(x + math.cos(g) * 20, y1 + 88 + math.sin(g) * 20), (x + math.cos(g) * (46 if q % 2 == 0 else 34), y1 + 88 + math.sin(g) * (46 if q % 2 == 0 else 34))], fill=230, width=5)
        d.ellipse([x - 13, y1 + 75, x + 13, y1 + 101], fill=255)
        xx = k * W / n
        d.rectangle([xx - 7, y1 - 4, xx + 7, y0], fill=225)               # columnitas
        d.ellipse([xx - 14, y1 - 22, xx + 14, y1 + 6], fill=255)
    for k in range(48):                                                   # llamas
        x = (k + .5) * W / 48
        h = 78 if k % 2 == 0 else 52
        s = 1 if k % 4 < 2 else -1
        p = [(x + s * 9 * math.sin(t * 5) * t + o * 15 * (1 - t) ** .7, Y(.782) - t * h) for o, ts in ((-1, np.linspace(0, 1, 10)), (1, np.linspace(1, 0, 10))) for t in ts]
        d.polygon(p, fill=235)
    for k in range(96):
        x = (k + .5) * W / 96
        d.ellipse([x - 8, Y(.06) - 8, x + 8, Y(.06) + 8], fill=245)
    return arr(im, 1.6)


def voluta(W=1024, H=256, n=4, grueso=10):
    """Una greca de roleos (para bandas de metal y orlas)."""
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    for k in range(-1, n + 1):
        cx, s = (k + .5) * W / n, 1 if k % 2 == 0 else -1
        for giro in (1, -1):
            pts = []
            for t in np.linspace(0, 1, 70):
                a, r = t * 4.1 * math.pi * .5, (1 - t) ** .8 * H * .36
                pts.append((cx + giro * (W / n * .22 + math.cos(a + math.pi) * r * .9 * -1), H / 2 + s * giro * math.sin(a) * r))
            d.line(pts, fill=255, width=grueso, joint="curve")
            d.ellipse([pts[-1][0] - grueso, pts[-1][1] - grueso, pts[-1][0] + grueso, pts[-1][1] + grueso], fill=255)
        d.polygon([(cx, H * .5 - H * .2), (cx + H * .09, H * .5), (cx, H * .5 + H * .2), (cx - H * .09, H * .5)], fill=255)
    d.rectangle([0, 6, W, 6 + grueso], fill=255)
    d.rectangle([0, H - 6 - grueso, W, H - 6], fill=255)
    return im


def orla(W=4096, H=1024, alto=.12, veces=14, marg=.012, lados=False):
    """Bordado de la orilla de una tela: v = 0 arriba, 1 en el borde de abajo (se voltea al usarlo)."""
    im = Image.new("L", (W, H), 0)
    b = voluta(W, int(H * alto), veces, 9)
    im.paste(b, (0, int(H * (marg))))
    d = ImageDraw.Draw(im)
    for k in range(veces * 2):
        x = (k + .5) * W / veces / 2
        y = H * (marg + alto + .028)
        d.polygon([(x, y + 20), (x + 11, y), (x, y - 20), (x - 11, y)], fill=230)
        d.line([(x, y + 26), (x, y + 60 + 26 * (k % 2))], fill=200, width=4)
    return im


def tabardo(W=512, H=1536):
    """El paño de enfrente: un reloj de sol con rayos, las horas y una enredadera."""
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    for m, g in ((12, 10), (30, 4)):
        d.rectangle([m, 0, m + g, H], fill=255)
        d.rectangle([W - m - g, 0, W - m, H], fill=255)
    cx, cy, R = W / 2, H * .36, 168
    for r, g in ((R, 9), (R - 22, 4), (70, 6)):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=255, width=g)
    for k in range(24):
        a = math.radians(k * 15)
        r0, r1 = R + 8, R + (44 if k % 2 == 0 else 24)
        p = math.radians(3.2)
        d.polygon([(cx + math.cos(a - p) * r0, cy + math.sin(a - p) * r0), (cx + math.cos(a) * r1, cy + math.sin(a) * r1), (cx + math.cos(a + p) * r0, cy + math.sin(a + p) * r0)], fill=245)
    for k in range(12):
        a = math.radians(k * 30 - 90)
        q = Image.new("L", (110, 70), 0)
        ImageDraw.Draw(q).text((55, 35), ROM[k], font=letra(38), fill=255, anchor="mm")
        q = q.rotate(-k * 30, expand=True, resample=Image.BICUBIC)
        im.paste(255, (int(cx + math.cos(a) * 110 - q.width / 2), int(cy + math.sin(a) * 110 - q.height / 2)), q)
    for a, l, g in ((-90, 92, 13), (-60, 62, 17)):
        a = math.radians(a)
        d.line([(cx, cy), (cx + math.cos(a) * l, cy + math.sin(a) * l)], fill=255, width=g)
    d.ellipse([cx - 16, cy - 16, cx + 16, cy + 16], fill=255)
    pts = [(cx + math.sin(t * 9) * 70 * (1 - t * .5), H * .57 + t * H * .33) for t in np.linspace(0, 1, 120)]
    d.line(pts, fill=230, width=8, joint="curve")
    for k in range(8, 120, 9):
        x, y = pts[k]
        s = 1 if (k // 9) % 2 else -1
        d.polygon([(x, y), (x + s * 22, y - 26), (x + s * 54, y - 20), (x + s * 30, y + 8)], fill=240)
    d.line([(cx, 40), (cx, cy - R - 50)], fill=230, width=8)
    for k in range(4):
        y = 60 + k * 62
        d.polygon([(cx, y - 24), (cx + 18, y), (cx, y + 24), (cx - 18, y)], fill=250)
    b = voluta(W - 80, 120, 2, 8)
    im.paste(b, (40, H - 150))
    return im


def capa(W=1536, H=2048):
    """La capa: una gran rueda de horas deshilachándose en manecillas que caen."""
    im = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(im)
    cx, cy, R = W / 2, H * .36, 430
    for r, g in ((R, 16), (R - 40, 6), (R - 150, 8), (120, 8)):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=255, width=g)
    for k in range(60):
        a = math.radians(k * 6)
        d.line([(cx + math.cos(a) * (R - 36), cy + math.sin(a) * (R - 36)), (cx + math.cos(a) * (R - 10), cy + math.sin(a) * (R - 10))], fill=255, width=10 if k % 5 == 0 else 4)
    for k in range(12):
        a = math.radians(k * 30 - 90)
        q = Image.new("L", (240, 130), 0)
        ImageDraw.Draw(q).text((120, 65), ROM[k], font=letra(84), fill=255, anchor="mm")
        q = q.rotate(-k * 30, expand=True, resample=Image.BICUBIC)
        im.paste(255, (int(cx + math.cos(a) * 335 - q.width / 2), int(cy + math.sin(a) * 335 - q.height / 2)), q)
        b = math.radians(k * 30 - 75)
        d.line([(cx + math.cos(a) * 120, cy + math.sin(a) * 120), (cx + math.cos(b) * 275, cy + math.sin(b) * 275), (cx + math.cos(a + math.radians(30)) * 120, cy + math.sin(a + math.radians(30)) * 120)], fill=220, width=7)
    for a, l, w in ((-90, 255, 20), (-60, 170, 28)):
        a = math.radians(a)
        n = (-math.sin(a), math.cos(a))
        d.polygon([(cx + n[0] * w * .4, cy + n[1] * w * .4), (cx + math.cos(a) * l * .7 + n[0] * w, cy + math.sin(a) * l * .7 + n[1] * w), (cx + math.cos(a) * l, cy + math.sin(a) * l), (cx + math.cos(a) * l * .7 - n[0] * w, cy + math.sin(a) * l * .7 - n[1] * w), (cx - n[0] * w * .4, cy - n[1] * w * .4)], fill=255)
    R_ = np.random.default_rng(5)
    for k in range(34):                                                   # manecillas que caen
        x, y = R_.uniform(90, W - 90), R_.uniform(H * .62, H * .86)
        l = R_.uniform(50, 130)
        d.polygon([(x, y + l), (x + 12, y + l * .35), (x + 4, y + l * .28), (x + 3, y), (x - 3, y), (x - 4, y + l * .28), (x - 12, y + l * .35)], fill=int(R_.uniform(130, 240)))
        d.ellipse([x - 9, y - 18, x + 9, y], outline=230, width=4)
    for m, g in ((16, 14), (42, 5)):
        d.rectangle([m, 0, m + g, H], fill=255)
        d.rectangle([W - m - g, 0, W - m, H], fill=255)
    return im
