#!/usr/bin/env python3
"""Dibuja la mascota de bolsillo (Petcraft) en pixel art: cuerpos (8 colores x 4 etapas x 2 cuadros), caras, ropa, marcas de estilo y
los fondos de su cuarto. Uso: python3 celular/herramientas/mascota.py

mascota.png: celdas de 48 x 48, 16 por fila.
  fila 0-3  cuerpos: celda = color * 8 + etapa * 2 + cuadro  (etapa 0 = huevo; cuadro 1 = aplastado, la parte de arriba 2 px más abajo)
  filas 4-5 caras: celda = (etapa - 1) * 7 + ánimo   (feliz, normal, triste, parpadeo, dormido, comiendo, enamorado)
  filas 6-8 ropa: celda = prenda * 3 + (etapa - 1)  (ver PRENDAS; la capa se dibuja detrás del cuerpo)
  fila 9    marcas de estilo del adulto (ver ESTILOS) y, en la celda 15, el "Zz" de dormir
mascota_fondos.png: 7 fondos de 120 x 160 uno al lado del otro.
El orden de todo tiene que ser igual al de com.celular.mascota.Catalogo.
"""
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "celular", "textures", "gui")
C = 48

COLORS = [(110, 196, 255), (255, 168, 88), (176, 128, 255), (118, 214, 140), (255, 138, 182), (255, 214, 92), (255, 110, 96),
          (226, 230, 240)]
GEOM = {1: (22, 18), 2: (28, 24), 3: (34, 28)}           # ancho y alto del cuerpo por etapa
BOTTOM = 44
MOODS = ["feliz", "normal", "triste", "parpadeo", "dormido", "comiendo", "enamorado"]
PRENDAS = ["gorra", "corona", "mago", "flor", "gorro", "mono", "audifonos", "vaquero", "bufanda", "capa", "mochila", "corbata", "lentes",
           "lentes_sol", "bigote", "monoculo"]
ESTILOS = ["lenador", "minero", "pescador", "guerrero", "granjero", "explorador"]
INK = (34, 30, 44)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


def light(c, k=0.35):
    return tuple(int(v + (255 - v) * k) for v in c[:3])


def top_of(stage, frame=0):
    w, h = GEOM[stage]
    return BOTTOM - h + (2 if frame else 0)


# ------------------------------------------------------------------------------------------------------------------ cuerpos

def egg(d, ox, color, frame):
    rnd = random.Random(sum(color))
    tilt = 2 if frame else 0
    pts = []
    for i in range(40):
        a = i / 40 * 2 * math.pi
        x = math.sin(a) * 10
        y = -math.cos(a) * (15 if math.cos(a) > 0 else 13)
        x += tilt * (-y / 15)
        pts.append((ox + 24 + x, 26 + y))
    d.ellipse((ox + 15, 41, ox + 33, 45), fill=(0, 0, 0, 55))
    d.polygon(pts, fill=(250, 245, 230), outline=(140, 128, 110))
    for (x, y, r) in ((-3, -7, 3), (4, 0, 2.4), (-4, 6, 2), (3, 9, 1.6)):
        cx = ox + 24 + x + tilt * (-y / 15)
        d.ellipse((cx - r, 26 + y - r, cx + r, 26 + y + r), fill=color)
    d.line((ox + 19 + tilt, 17, ox + 21 + tilt, 15), fill=(255, 255, 255))


def body(d, ox, oy, color, stage, frame):
    w, h = GEOM[stage]
    if frame:
        w, h = w + 2, h - 2
    x0 = ox + (C - w) // 2
    y1 = oy + BOTTOM
    y0 = y1 - h
    dark, lit = shade(color, 0.62), light(color, 0.38)
    d.ellipse((x0 + 2, oy + 43, x0 + w - 2, oy + 46), fill=(0, 0, 0, 55))
    # patitas
    for fx in (x0 + w // 2 - 7, x0 + w // 2 + 3):
        d.rounded_rectangle((fx, y1 - 2, fx + 4, y1 + 1), radius=1, fill=dark)
    # orejitas
    if stage >= 2:
        d.polygon([(x0 + 3, y0 + 7), (x0 + 6, y0 - 4), (x0 + 12, y0 + 3)], fill=dark)
        d.polygon([(x0 + w - 3, y0 + 7), (x0 + w - 6, y0 - 4), (x0 + w - 12, y0 + 3)], fill=dark)
        d.polygon([(x0 + 6, y0 + 4), (x0 + 7, y0), (x0 + 10, y0 + 3)], fill=(255, 160, 180))
        d.polygon([(x0 + w - 6, y0 + 4), (x0 + w - 7, y0), (x0 + w - 10, y0 + 3)], fill=(255, 160, 180))
    # colita
    if stage == 3:
        d.ellipse((x0 + w - 3, y1 - 12, x0 + w + 4, y1 - 5), fill=color, outline=dark)
    d.rounded_rectangle((x0, y0, x0 + w, y1), radius=max(6, w // 2 - 3), fill=color, outline=dark)
    # brillo arriba a la izquierda
    d.ellipse((x0 + 4, y0 + 3, x0 + 9, y0 + 6), fill=lit)
    d.point((x0 + 11, y0 + 4), fill=lit)
    # pancita
    d.ellipse((ox + 24 - w // 4, y1 - h // 2, ox + 24 + w // 4, y1 - 2), fill=light(color, 0.5))


def bodies():
    img = Image.new("RGBA", (16 * C, 4 * C), (0, 0, 0, 0))
    for ci, col in enumerate(COLORS):
        for stage in range(4):
            for frame in range(2):
                cell = ci * 8 + stage * 2 + frame
                e = Image.new("RGBA", (C, C), (0, 0, 0, 0))
                d = ImageDraw.Draw(e)
                if stage == 0:
                    egg(d, 0, col, frame)
                else:
                    body(d, 0, 0, col, stage, frame)
                img.paste(e, ((cell % 16) * C, (cell // 16) * C), e)
    return img


# ------------------------------------------------------------------------------------------------------------------ caras

def face(d, ox, oy, stage, mood):
    w, h = GEOM[stage]
    y0 = oy + top_of(stage)
    ey = y0 + h // 3 + 2
    ex = w // 5 + 1
    cx = ox + 24
    my = ey + 5
    for sx in (cx - ex, cx + ex):
        if mood in ("parpadeo",):
            d.line((sx - 2, ey + 1, sx + 1, ey + 1), fill=INK)
        elif mood == "dormido":
            d.arc((sx - 2, ey - 1, sx + 2, ey + 3), 0, 180, fill=INK)
        elif mood == "feliz":
            d.arc((sx - 2, ey - 1, sx + 2, ey + 3), 180, 360, fill=INK)
            d.point((sx, ey - 1), fill=INK)
        elif mood == "enamorado":
            r = 2
            d.polygon([(sx - r - 1, ey - 1), (sx, ey + r + 1), (sx + r + 1, ey - 1), (sx + r, ey - 2), (sx, ey - 1), (sx - r, ey - 2)],
                      fill=(255, 70, 110))
        else:
            d.rectangle((sx - 2, ey - 2, sx + 1, ey + 2), fill=INK)
            d.point((sx - 1, ey - 1), fill=(255, 255, 255))
            if mood == "triste":
                d.line((sx - 3, ey - 4, sx + 1, ey - 3) if sx < cx else (sx - 2, ey - 3, sx + 2, ey - 4), fill=INK)
    # boca
    if mood in ("feliz", "enamorado"):
        d.chord((cx - 3, my - 3, cx + 3, my + 3), 0, 180, fill=INK)
        d.point((cx, my + 1), fill=(255, 120, 140))
    elif mood == "triste":
        d.arc((cx - 3, my, cx + 3, my + 5), 200, 340, fill=INK)
        d.point((cx - ex - 1, ey + 4), fill=(120, 190, 255))
        d.point((cx - ex - 1, ey + 5), fill=(120, 190, 255))
    elif mood == "comiendo":
        d.ellipse((cx - 2, my - 1, cx + 2, my + 3), fill=INK)
        d.point((cx, my + 1), fill=(255, 120, 140))
    elif mood == "dormido":
        d.line((cx - 1, my + 1, cx + 1, my + 1), fill=INK)
    else:
        d.line((cx - 2, my, cx - 1, my + 1), fill=INK)
        d.line((cx, my + 1, cx + 1, my), fill=INK)
    # cachetes
    blush = (255, 140, 160) if mood != "triste" else (255, 180, 190)
    d.rectangle((cx - ex - 5, ey + 3, cx - ex - 3, ey + 4), fill=blush)
    d.rectangle((cx + ex + 3, ey + 3, cx + ex + 5, ey + 4), fill=blush)


# ------------------------------------------------------------------------------------------------------------------ ropa

def prenda(d, ox, oy, stage, name):
    w, h = GEOM[stage]
    y0 = oy + top_of(stage)
    y1 = oy + BOTTOM
    cx = ox + 24
    k = w / 28.0
    ey = y0 + h // 3 + 2
    ex = w // 5 + 1
    if name == "gorra":
        d.chord((cx - 9 * k, y0 - 5, cx + 9 * k, y0 + 9), 180, 360, fill=(230, 60, 60), outline=(150, 30, 30))
        d.rectangle((cx - 2 * k, y0 + 1, cx + 13 * k, y0 + 2), fill=(170, 40, 40))
        d.point((cx, y0 - 5), fill=(255, 255, 255))
    elif name == "corona":
        b = y0 + 1
        pts = [(cx - 8 * k, b), (cx - 8 * k, b - 6), (cx - 4 * k, b - 3), (cx, b - 8), (cx + 4 * k, b - 3), (cx + 8 * k, b - 6), (cx + 8 * k, b)]
        d.polygon(pts, fill=(255, 205, 50), outline=(170, 120, 20))
        d.point((cx, b - 3), fill=(255, 60, 90))
        d.point((cx - 5 * k, b - 2), fill=(90, 200, 255))
        d.point((cx + 5 * k, b - 2), fill=(90, 255, 140))
    elif name == "mago":
        d.polygon([(cx - 10 * k, y0 + 2), (cx + 10 * k, y0 + 2), (cx + 2, y0 - 17), (cx - 1, y0 - 18)], fill=(90, 60, 200), outline=(50, 30, 120))
        d.rectangle((cx - 11 * k, y0 + 1, cx + 11 * k, y0 + 3), fill=(70, 45, 170))
        for (sx, sy) in ((cx - 2, y0 - 6), (cx + 3, y0 - 10), (cx - 4, y0 - 1)):
            d.point((sx, sy), fill=(255, 230, 90))
    elif name == "flor":
        fx, fy = cx + 7 * k, y0 + 1
        for a in range(5):
            ang = a / 5 * 2 * math.pi
            px, py = fx + math.cos(ang) * 3, fy + math.sin(ang) * 3
            d.ellipse((px - 2, py - 2, px + 2, py + 2), fill=(255, 120, 170))
        d.ellipse((fx - 1.5, fy - 1.5, fx + 1.5, fy + 1.5), fill=(255, 220, 80))
    elif name == "gorro":
        d.chord((cx - 10 * k, y0 - 6, cx + 10 * k, y0 + 10), 180, 360, fill=(70, 170, 120), outline=(40, 110, 70))
        d.rectangle((cx - 10 * k, y0 + 1, cx + 10 * k, y0 + 3), fill=(240, 240, 240))
        d.ellipse((cx - 3, y0 - 10, cx + 3, y0 - 4), fill=(240, 240, 240))
    elif name == "mono":
        bx, by = cx + 6 * k, y0 + 1
        d.polygon([(bx, by), (bx - 5, by - 4), (bx - 5, by + 4)], fill=(255, 90, 140))
        d.polygon([(bx, by), (bx + 5, by - 4), (bx + 5, by + 4)], fill=(255, 90, 140))
        d.ellipse((bx - 1.5, by - 1.5, bx + 1.5, by + 1.5), fill=(200, 50, 100))
    elif name == "audifonos":
        d.arc((cx - w // 2 - 1, y0 - 4, cx + w // 2 + 1, y0 + h // 2 + 6), 190, 350, fill=(40, 40, 50), width=2)
        for sx in (cx - w // 2 - 2, cx + w // 2 - 2):
            d.rounded_rectangle((sx, ey - 3, sx + 4, ey + 4), radius=1, fill=(255, 80, 110), outline=(40, 40, 50))
    elif name == "vaquero":
        d.ellipse((cx - 15 * k, y0 - 1, cx + 15 * k, y0 + 4), fill=(160, 100, 50), outline=(100, 60, 30))
        d.rounded_rectangle((cx - 7 * k, y0 - 9, cx + 7 * k, y0 + 1), radius=3, fill=(170, 110, 55), outline=(100, 60, 30))
        d.rectangle((cx - 7 * k, y0 - 2, cx + 7 * k, y0), fill=(90, 50, 25))
    elif name == "bufanda":
        sy = ey + 8
        d.rounded_rectangle((cx - w // 2 + 2, sy, cx + w // 2 - 2, sy + 4), radius=2, fill=(220, 60, 60))
        d.rectangle((cx + 3, sy + 2, cx + 7, sy + 10), fill=(220, 60, 60))
        for x in range(int(cx - w // 2 + 4), int(cx + w // 2 - 3), 4):
            d.line((x, sy, x, sy + 4), fill=(255, 255, 255))
    elif name == "capa":
        d.polygon([(cx - w // 2, ey + 6), (cx + w // 2, ey + 6), (cx + w // 2 + 4, y1 - 1), (cx - w // 2 - 4, y1 - 1)], fill=(180, 30, 60))
        d.polygon([(cx - 3, ey + 6), (cx + 3, ey + 6), (cx, ey + 9)], fill=(255, 210, 60))
    elif name == "mochila":
        d.rounded_rectangle((cx + w // 2 - 3, y1 - h // 2 - 2, cx + w // 2 + 5, y1 - 3), radius=2, fill=(240, 150, 50), outline=(150, 80, 20))
        d.line((cx + w // 2 - 6, ey + 6, cx + w // 2 - 3, y1 - h // 2), fill=(150, 80, 20))
    elif name == "corbata":
        ty = ey + 8
        d.polygon([(cx, ty), (cx - 4, ty - 2), (cx - 4, ty + 2)], fill=(60, 110, 230))
        d.polygon([(cx, ty), (cx + 4, ty - 2), (cx + 4, ty + 2)], fill=(60, 110, 230))
    elif name in ("lentes", "lentes_sol"):
        col = (30, 30, 40)
        fill = None if name == "lentes" else (20, 20, 30)
        for sx in (cx - ex, cx + ex):
            d.rectangle((sx - 3, ey - 3, sx + 2, ey + 2), outline=col, fill=fill)
        d.line((cx - ex + 2, ey - 1, cx + ex - 3, ey - 1), fill=col)
        if fill:
            d.point((cx - ex - 2, ey - 2), fill=(255, 255, 255))
            d.point((cx + ex - 2, ey - 2), fill=(255, 255, 255))
    elif name == "bigote":
        my = ey + 4
        d.polygon([(cx, my), (cx - 6, my + 1), (cx - 4, my + 3), (cx, my + 2)], fill=(80, 50, 30))
        d.polygon([(cx, my), (cx + 6, my + 1), (cx + 4, my + 3), (cx, my + 2)], fill=(80, 50, 30))
    elif name == "monoculo":
        sx = cx + ex
        d.ellipse((sx - 3, ey - 3, sx + 2, ey + 2), outline=(220, 180, 60))
        d.line((sx + 2, ey + 1, sx + 4, ey + 8), fill=(220, 180, 60))


def estilo(d, ox, oy, name):
    stage = 3
    w, h = GEOM[stage]
    y0 = oy + top_of(stage)
    y1 = oy + BOTTOM
    cx = ox + 24
    ey = y0 + h // 3 + 2
    if name == "lenador":            # hojita que le brota en la cabeza
        d.line((cx - 2, y0, cx - 2, y0 - 4), fill=(90, 60, 30))
        d.ellipse((cx - 2, y0 - 8, cx + 4, y0 - 3), fill=(80, 190, 80), outline=(40, 120, 40))
    elif name == "minero":           # lamparita en la frente
        d.rectangle((cx - w // 2 + 2, y0 + 3, cx + w // 2 - 2, y0 + 5), fill=(60, 60, 70))
        d.ellipse((cx - 3, y0 + 1, cx + 3, y0 + 7), fill=(255, 230, 120), outline=(120, 100, 40))
    elif name == "pescador":         # aleta en la espalda
        d.polygon([(cx + w // 2 - 4, y1 - h + 6), (cx + w // 2 + 5, y1 - h + 1), (cx + w // 2 + 1, y1 - h + 12)], fill=(90, 170, 230))
    elif name == "guerrero":         # cicatriz y curita
        d.line((cx - 9, ey - 6, cx - 5, ey - 2), fill=(170, 60, 60))
        d.rectangle((cx + 6, y0 + 4, cx + 11, y0 + 7), fill=(240, 200, 150))
        d.point((cx + 8, y0 + 5), fill=(200, 150, 110))
    elif name == "granjero":         # espiga en la boca
        my = ey + 5
        d.line((cx + 2, my + 1, cx + 11, my - 5), fill=(220, 180, 70))
        d.ellipse((cx + 9, my - 8, cx + 13, my - 4), fill=(240, 200, 80))
    elif name == "explorador":       # tenis
        for fx in (cx - 9, cx + 3):
            d.rounded_rectangle((fx - 1, y1 - 3, fx + 6, y1 + 1), radius=1, fill=(255, 255, 255), outline=(230, 60, 60))


def zz(d, ox, oy):
    for (x, y, s) in ((26, 14, 4), (33, 8, 5), (40, 2, 6)):
        d.line((ox + x, oy + y, ox + x + s, oy + y), fill=(255, 255, 255))
        d.line((ox + x + s, oy + y, ox + x, oy + y + s), fill=(255, 255, 255))
        d.line((ox + x, oy + y + s, ox + x + s, oy + y + s), fill=(255, 255, 255))


def atlas():
    img = Image.new("RGBA", (16 * C, 10 * C), (0, 0, 0, 0))
    b = bodies()
    img.paste(b, (0, 0), b)
    # cada dibujo en su propia celda (así nada se sale a la de al lado)
    def put(fn, cell, row0):
        e = Image.new("RGBA", (C, C), (0, 0, 0, 0))
        fn(ImageDraw.Draw(e))
        img.paste(e, ((cell % 16) * C, (row0 + cell // 16) * C), e)

    for stage in range(1, 4):
        for mi, m in enumerate(MOODS):
            put(lambda d, st=stage, mo=m: face(d, 0, 0, st, mo), (stage - 1) * 7 + mi, 4)
    for pi, p in enumerate(PRENDAS):
        for stage in range(1, 4):
            put(lambda d, st=stage, pr=p: prenda(d, 0, 0, st, pr), pi * 3 + (stage - 1), 6)
    for si, s in enumerate(ESTILOS):
        put(lambda d, es=s: estilo(d, 0, 0, es), si, 9)
    put(lambda d: zz(d, 0, 0), 15, 9)
    return img


# ------------------------------------------------------------------------------------------------------------------ fondos

FW, FH = 120, 160


def fondo(name):
    im = Image.new("RGBA", (FW, FH), (0, 0, 0, 255))
    d = ImageDraw.Draw(im)
    rnd = random.Random(name)

    def grad(c0, c1, y0=0, y1=FH):
        for y in range(y0, y1):
            t = (y - y0) / max(1, y1 - y0 - 1)
            d.line((0, y, FW, y), fill=tuple(int(c0[i] + (c1[i] - c0[i]) * t) for i in range(3)))

    if name == "cuarto":
        grad((255, 236, 214), (246, 214, 186), 0, 110)
        for x in range(0, FW, 12):
            d.line((x, 0, x, 110), fill=(250, 226, 200))
        d.rectangle((0, 110, FW, FH), fill=(176, 124, 84))
        for y in range(114, FH, 8):
            d.line((0, y, FW, y), fill=(156, 108, 72))
        d.rectangle((14, 24, 46, 54), fill=(140, 200, 255), outline=(255, 255, 255), width=2)
        d.line((30, 24, 30, 54), fill=(255, 255, 255))
        d.rectangle((80, 70, 110, 110), fill=(120, 80, 160))
        d.rectangle((84, 62, 106, 72), fill=(255, 255, 255))
        d.ellipse((40, 126, 80, 140), fill=(255, 140, 160))
    elif name == "pradera":
        grad((120, 200, 255), (210, 240, 255), 0, 110)
        d.ellipse((86, 12, 106, 32), fill=(255, 230, 120))
        for i in range(3):
            x = rnd.randint(0, 90)
            d.ellipse((x, 20 + i * 14, x + 30, 30 + i * 14), fill=(255, 255, 255))
        d.polygon([(0, 104), (40, 90), (80, 100), (120, 88), (120, 160), (0, 160)], fill=(110, 190, 90))
        d.rectangle((0, 112, FW, FH), fill=(96, 176, 74))
        for _ in range(26):
            x, y = rnd.randint(0, FW), rnd.randint(116, FH)
            d.point((x, y), fill=rnd.choice([(255, 120, 160), (255, 230, 90), (255, 255, 255)]))
    elif name == "playa":
        grad((90, 190, 255), (200, 236, 255), 0, 86)
        d.rectangle((0, 86, FW, 112), fill=(40, 150, 220))
        for y in range(90, 112, 6):
            for x in range(rnd.randint(0, 10), FW, 16):
                d.line((x, y, x + 6, y), fill=(140, 210, 255))
        d.rectangle((0, 112, FW, FH), fill=(240, 214, 150))
        d.ellipse((12, 18, 34, 40), fill=(255, 220, 90))
        d.line((96, 112, 96, 70), fill=(130, 90, 50), width=3)
        for a in (-60, -20, 20, 60):
            d.line((96, 70, 96 + 16 * math.sin(math.radians(a)), 70 + 8 * abs(math.cos(math.radians(a)))), fill=(60, 160, 70), width=3)
    elif name == "cueva":
        grad((58, 58, 66), (34, 34, 40))
        for _ in range(70):
            x, y = rnd.randint(0, FW), rnd.randint(0, FH)
            d.rectangle((x, y, x + 2, y + 2), fill=(70, 70, 80))
        for col, n in (((90, 200, 230), 5), ((230, 120, 60), 5), ((240, 230, 120), 4), ((80, 220, 120), 3)):
            for _ in range(n):
                x, y = rnd.randint(4, FW - 8), rnd.randint(4, 100)
                d.rectangle((x, y, x + 3, y + 3), fill=col)
        d.rectangle((0, 116, FW, FH), fill=(70, 66, 60))
        d.ellipse((14, 96, 24, 106), fill=(255, 190, 80))
        d.rectangle((18, 104, 20, 116), fill=(120, 80, 40))
    elif name == "nieve":
        grad((150, 180, 220), (220, 232, 250), 0, 112)
        d.polygon([(0, 112), (30, 60), (60, 112)], fill=(240, 246, 255))
        d.polygon([(40, 112), (80, 50), (120, 112)], fill=(226, 236, 252))
        d.rectangle((0, 112, FW, FH), fill=(248, 250, 255))
        for _ in range(40):
            x, y = rnd.randint(0, FW), rnd.randint(0, 110)
            d.point((x, y), fill=(255, 255, 255))
    elif name == "nether":
        grad((90, 20, 20), (40, 6, 10))
        for _ in range(60):
            x, y = rnd.randint(0, FW), rnd.randint(0, FH)
            d.rectangle((x, y, x + 2, y + 2), fill=(120, 30, 30))
        d.rectangle((0, 118, FW, FH), fill=(110, 30, 30))
        d.rectangle((0, 140, FW, FH), fill=(255, 120, 30))
        for x in range(0, FW, 10):
            d.ellipse((x, 136, x + 10, 144), fill=(255, 170, 60))
    elif name == "espacio":
        grad((12, 8, 30), (40, 20, 70))
        for _ in range(60):
            x, y = rnd.randint(0, FW), rnd.randint(0, FH)
            d.point((x, y), fill=(255, 255, 255, rnd.randint(120, 255)))
        d.ellipse((70, 14, 104, 48), fill=(200, 180, 255))
        d.ellipse((76, 22, 86, 30), fill=(170, 150, 230))
        d.rectangle((0, 120, FW, FH), fill=(220, 220, 170))
        for _ in range(12):
            x, y = rnd.randint(0, FW), 124 + rnd.randint(0, 28)
            d.ellipse((x, y, x + 6, y + 3), fill=(200, 200, 150))
    return im


FONDOS = ["cuarto", "pradera", "playa", "cueva", "nieve", "nether", "espacio"]


def main():
    os.makedirs(ROOT, exist_ok=True)
    atlas().save(os.path.join(ROOT, "mascota.png"))
    f = Image.new("RGBA", (FW * len(FONDOS), FH), (0, 0, 0, 255))
    for i, n in enumerate(FONDOS):
        f.paste(fondo(n), (i * FW, 0))
    f.save(os.path.join(ROOT, "mascota_fondos.png"))
    print("mascota lista")


if __name__ == "__main__":
    main()
