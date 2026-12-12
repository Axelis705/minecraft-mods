#!/usr/bin/env python3
"""Recursos de "Calendario": íconos y dibujos de cada mes (ventana), hojas del calendario de pared (una por mes), gorros de fiesta,
modelos, sonidos (la canción de cumpleaños es original), idiomas, recetas e ícono del mod.
Uso: python3 calendario/herramientas/recursos.py"""
import json
import math
import os
import random
import subprocess

import numpy as np
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, '..')
R = os.path.join(RAIZ, 'src', 'main', 'resources')
A = os.path.join(R, 'assets', 'calendario')
D = os.path.join(R, 'data', 'calendario')
M = 'calendario'
KENNEY = os.path.join(RAIZ, '..', 'divine_pacts', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'sounds', 'k')
SR = 44100

ICONOS = ["pastel", "fuegos", "corazon", "flor", "gota", "tierra", "libro", "ramo", "pico", "hoja", "pez", "nota",
          "manos", "paloma", "huella", "calabaza", "cempasuchil", "estrella", "arbol", "evento", "izq", "der", "aro", "gorro"]


def escribir(ruta, obj):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def guardar_png(img, *partes):
    ruta = os.path.join(A, 'textures', *partes)
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    img.save(ruta)


def c(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# ======================================================================================================== íconos 16x16
def lienzo(n=16):
    im = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def p(d, pts, col):
    for x, y in pts:
        d.point((x, y), fill=col)


def ic_pastel():
    im, d = lienzo()
    d.rectangle([2, 8, 13, 14], fill=c('f6e3c4'))
    d.rectangle([2, 13, 13, 14], fill=c('d9b98d'))
    d.rectangle([2, 7, 13, 9], fill=c('f48fb1'))
    p(d, [(3, 10), (5, 10), (8, 11), (11, 10), (12, 11)], c('f48fb1'))
    p(d, [(4, 11), (7, 12), (10, 12)], c('e57373'))
    d.line([(2, 7), (13, 7)], fill=c('ffc1d9'))
    d.rectangle([7, 3, 8, 6], fill=c('64b5f6'))
    p(d, [(7, 4), (8, 5)], c('ffffff'))
    p(d, [(7, 1), (8, 1), (7, 2), (8, 2)], c('ffb300'))
    p(d, [(7, 0)], c('fff176'))
    d.line([(1, 15), (14, 15)], fill=c('b0bec5'))
    return im


def ic_fuegos():
    im, d = lienzo()
    for cx, cy, col, r in ((6, 6, c('ff5277'), 5), (11, 10, c('ffd54f'), 4)):
        for k in range(8):
            a = k * math.pi / 4
            x1, y1 = cx + math.cos(a) * r, cy + math.sin(a) * r
            d.line([(cx + math.cos(a) * 1.5, cy + math.sin(a) * 1.5), (x1, y1)], fill=col)
            d.point((round(x1), round(y1)), fill=c('ffffff'))
        d.point((cx, cy), fill=c('ffffff'))
    p(d, [(2, 13), (14, 3), (3, 2)], c('b3e5fc'))
    return im


def ic_corazon(col='e53950', luz='ff8a9b'):
    im, d = lienzo()
    d.ellipse([1, 2, 8, 9], fill=c(col))
    d.ellipse([7, 2, 14, 9], fill=c(col))
    d.polygon([(1, 6), (14, 6), (7.5, 14)], fill=c(col))
    p(d, [(3, 4), (4, 4), (3, 5)], c(luz))
    return im


def ic_flor():
    im, d = lienzo()
    d.line([(8, 9), (8, 15)], fill=c('43a047'))
    d.polygon([(8, 12), (11, 10), (12, 12)], fill=c('66bb6a'))
    for k in range(5):
        a = -math.pi / 2 + k * 2 * math.pi / 5
        x, y = 8 + math.cos(a) * 3.3, 6 + math.sin(a) * 3.3
        d.ellipse([x - 2.3, y - 2.3, x + 2.3, y + 2.3], fill=c('ba68c8'))
    d.ellipse([6.5, 4.5, 9.5, 7.5], fill=c('ffd54f'))
    return im


def ic_gota():
    im, d = lienzo()
    d.polygon([(8, 1), (3, 9), (13, 9)], fill=c('42a5f5'))
    d.ellipse([3, 5, 13, 15], fill=c('42a5f5'))
    p(d, [(6, 8), (6, 9), (6, 10), (7, 11)], c('bbdefb'))
    d.arc([3, 5, 13, 15], 20, 160, fill=c('1e88e5'))
    return im


def ic_tierra():
    im, d = lienzo()
    d.ellipse([1, 1, 14, 14], fill=c('2196f3'))
    d.polygon([(4, 3), (8, 3), (9, 6), (6, 8), (4, 7)], fill=c('4caf50'))
    d.polygon([(9, 8), (12, 7), (13, 10), (10, 13), (9, 11)], fill=c('66bb6a'))
    p(d, [(3, 10), (4, 11)], c('81c784'))
    d.arc([1, 1, 14, 14], 200, 300, fill=c('90caf9'))
    return im


def ic_libro():
    im, d = lienzo()
    d.polygon([(1, 4), (7, 5), (7, 14), (1, 13)], fill=c('fafafa'))
    d.polygon([(14, 4), (8, 5), (8, 14), (14, 13)], fill=c('f5f5f5'))
    d.line([(1, 13), (7, 14), (8, 14), (14, 13)], fill=c('1565c0'))
    d.line([(1, 4), (1, 13)], fill=c('1565c0'))
    d.line([(14, 4), (14, 13)], fill=c('1565c0'))
    for y in (7, 9, 11):
        d.line([(2, y), (6, y + 1)], fill=c('9e9e9e'))
        d.line([(9, y + 1), (13, y)], fill=c('9e9e9e'))
    d.line([(7, 5), (7, 14)], fill=c('bdbdbd'))
    return im


def ic_ramo():
    im, d = lienzo()
    d.polygon([(5, 9), (11, 9), (9, 15), (7, 15)], fill=c('ce93d8'))
    d.line([(6, 11), (10, 11)], fill=c('f3e5f5'))
    for (x, y, col) in ((5, 5, 'e91e63'), (10, 4, 'ffeb3b'), (8, 7, 'ff7043'), (3, 8, 'f06292'), (12, 8, 'ab47bc')):
        d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=c(col))
        d.point((x, y), fill=c('fff59d'))
    p(d, [(7, 2), (13, 6), (2, 6)], c('66bb6a'))
    return im


def ic_pico():
    im, d = lienzo()
    d.line([(3, 13), (11, 5)], fill=c('8d6e63'), width=2)
    d.line([(4, 13), (11, 6)], fill=c('6d4c41'))
    d.arc([5, 0, 16, 11], 200, 340, fill=c('4dd0e1'), width=2)
    d.polygon([(6, 2), (13, 1), (14, 3), (8, 4)], fill=c('26c6da'))
    p(d, [(8, 2), (11, 1)], c('e0f7fa'))
    return im


def ic_hoja():
    im, d = lienzo()
    d.ellipse([2, 3, 14, 12], fill=c('43a047'))
    d.polygon([(2, 8), (0, 13), (5, 11)], fill=c('43a047'))
    d.line([(3, 11), (13, 5)], fill=c('a5d6a7'))
    p(d, [(6, 8), (7, 10), (9, 7), (10, 9)], c('81c784'))
    return im


def ic_pez():
    im, d = lienzo()
    d.ellipse([3, 4, 12, 11], fill=c('29b6f6'))
    d.polygon([(11, 7.5), (15, 4), (15, 11)], fill=c('0288d1'))
    d.point((5, 6), fill=c('ffffff'))
    d.point((5, 7), fill=c('263238'))
    d.arc([3, 4, 12, 11], 30, 150, fill=c('81d4fa'))
    p(d, [(1, 3), (2, 1)], c('b3e5fc'))
    return im


def ic_nota():
    im, d = lienzo()
    col = c('7e57c2')
    d.ellipse([2, 10, 7, 14], fill=col)
    d.ellipse([9, 8, 14, 12], fill=col)
    d.line([(6, 3), (6, 12)], fill=col, width=1)
    d.line([(13, 1), (13, 10)], fill=col, width=1)
    d.polygon([(6, 3), (13, 1), (13, 4), (6, 6)], fill=col)
    return im


def ic_manos():
    im, d = lienzo()
    d.ellipse([1, 4, 7, 10], fill=c('ffcc80'))
    d.ellipse([8, 4, 14, 10], fill=c('a1887f'))
    p(d, [(3, 6), (5, 6), (10, 6), (12, 6)], c('3e2723'))
    d.arc([2, 6, 6, 9], 20, 160, fill=c('3e2723'))
    d.arc([9, 6, 13, 9], 20, 160, fill=c('3e2723'))
    d.rectangle([1, 11, 7, 15], fill=c('ef5350'))
    d.rectangle([8, 11, 14, 15], fill=c('42a5f5'))
    d.ellipse([6, 0, 9, 3], fill=c('e91e63'))
    return im


def ic_paloma():
    im, d = lienzo()
    d.ellipse([3, 6, 12, 12], fill=c('ffffff'))
    d.ellipse([10, 4, 14, 8], fill=c('ffffff'))
    d.polygon([(5, 7), (8, 1), (10, 7)], fill=c('eceff1'))
    d.polygon([(3, 9), (0, 12), (4, 11)], fill=c('cfd8dc'))
    d.point((12, 5), fill=c('263238'))
    d.point((14, 6), fill=c('ffb300'))
    d.line([(9, 12), (11, 14)], fill=c('66bb6a'))
    p(d, [(11, 14), (12, 13)], c('43a047'))
    d.arc([3, 6, 12, 12], 30, 150, fill=c('b0bec5'))
    return im


def ic_huella():
    im, d = lienzo()
    col = c('8d6e63')
    d.ellipse([4, 8, 12, 14], fill=col)
    for (x, y) in ((3, 5), (6, 2), (10, 2), (13, 5)):
        d.ellipse([x - 1.6, y - 1.6, x + 1.6, y + 1.6], fill=col)
    return im


def ic_calabaza():
    im, d = lienzo()
    d.ellipse([1, 4, 15, 15], fill=c('fb8c00'))
    d.arc([4, 4, 12, 15], 90, 270, fill=c('ef6c00'))
    d.arc([4, 4, 12, 15], 270, 90, fill=c('ef6c00'))
    d.rectangle([7, 1, 8, 4], fill=c('6d4c41'))
    d.polygon([(4, 8), (6, 8), (5, 6)], fill=c('3e2723'))
    d.polygon([(10, 8), (12, 8), (11, 6)], fill=c('3e2723'))
    d.polygon([(4, 11), (12, 11), (11, 13), (5, 13)], fill=c('3e2723'))
    p(d, [(6, 11), (9, 11)], c('fb8c00'))
    return im


def ic_cempasuchil():
    im, d = lienzo()
    d.line([(8, 11), (8, 15)], fill=c('388e3c'))
    for r, col in ((6.5, 'f57c00'), (5, 'fb8c00'), (3.5, 'ffa726'), (2, 'ffcc80')):
        for k in range(10):
            a = k * math.pi / 5 + r
            x, y = 8 + math.cos(a) * (r - 1.2), 6.5 + math.sin(a) * (r - 1.2)
            d.ellipse([x - 1.6, y - 1.6, x + 1.6, y + 1.6], fill=c(col))
    d.ellipse([7, 5.5, 9, 7.5], fill=c('e65100'))
    return im


def ic_estrella(col='ffd54f'):
    im, d = lienzo()
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        r = 7 if i % 2 == 0 else 3
        pts.append((7.5 + math.cos(a) * r, 8 + math.sin(a) * r))
    d.polygon(pts, fill=c(col))
    p(d, [(7, 5), (6, 7)], c('fff9c4'))
    return im


def ic_arbol():
    im, d = lienzo()
    d.polygon([(8, 1), (2, 13), (14, 13)], fill=c('2e7d32'))
    d.polygon([(8, 3), (4, 9), (12, 9)], fill=c('388e3c'))
    d.rectangle([7, 13, 8, 15], fill=c('6d4c41'))
    p(d, [(8, 0), (7, 1), (9, 1)], c('ffd54f'))
    p(d, [(6, 7), (10, 10), (5, 11), (9, 5), (11, 12)], c('ef5350'))
    p(d, [(8, 8), (4, 12), (12, 11)], c('42a5f5'))
    return im


def ic_evento():
    im, d = lienzo()
    d.ellipse([3, 1, 12, 10], fill=c('e53935'))
    d.polygon([(4, 7), (11, 7), (7.5, 15)], fill=c('e53935'))
    d.ellipse([5.5, 3.5, 9.5, 7.5], fill=c('ffffff'))
    p(d, [(5, 3)], c('ff8a80'))
    return im


def ic_flecha(der):
    im, d = lienzo()
    pts = [(10, 2), (4, 8), (10, 14)] if not der else [(5, 2), (11, 8), (5, 14)]
    sombra = [(x + 1, y + 1) for x, y in pts]
    d.line(sombra, fill=c('000000', 110), width=3)
    d.line(pts, fill=c('ffffff'), width=3)
    return im


def ic_aro():
    im, d = lienzo()
    d.ellipse([5, 2, 10, 15], outline=c('607d8b'), width=2)
    d.arc([5, 2, 10, 15], 180, 270, fill=c('cfd8dc'))
    p(d, [(6, 4)], c('eceff1'))
    return im


def ic_gorro():
    im, d = lienzo()
    d.polygon([(8, 2), (3, 14), (13, 14)], fill=c('ec407a'))
    for (x, y) in ((7, 6), (9, 9), (6, 11), (10, 12), (8, 12)):
        d.point((x, y), fill=c('fff176'))
    d.line([(4, 10), (10, 5)], fill=c('f8bbd0'))
    d.line([(4, 14), (12, 10)], fill=c('f8bbd0'))
    d.ellipse([6, 0, 10, 4], fill=c('ffeb3b'))
    d.line([(3, 14), (13, 14)], fill=c('ad1457'))
    return im


def atlas_gui():
    f = {"pastel": ic_pastel, "fuegos": ic_fuegos, "corazon": ic_corazon, "flor": ic_flor, "gota": ic_gota, "tierra": ic_tierra,
         "libro": ic_libro, "ramo": ic_ramo, "pico": ic_pico, "hoja": ic_hoja, "pez": ic_pez, "nota": ic_nota, "manos": ic_manos,
         "paloma": ic_paloma, "huella": ic_huella, "calabaza": ic_calabaza, "cempasuchil": ic_cempasuchil, "estrella": ic_estrella,
         "arbol": ic_arbol, "evento": ic_evento, "izq": lambda: ic_flecha(False), "der": lambda: ic_flecha(True), "aro": ic_aro,
         "gorro": ic_gorro}
    at = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    iconos = {}
    for i, n in enumerate(ICONOS):
        im = f[n]()
        iconos[n] = im
        at.paste(im, ((i % 16) * 16, (i // 16) * 16), im)
    guardar_png(at, 'gui', 'calendario.png')
    return iconos


# ======================================================================================================== dibujos de los meses
def cielo(d, w, h, arriba, abajo):
    a, b = np.array(c(arriba)[:3]), np.array(c(abajo)[:3])
    for y in range(h):
        t = y / max(1, h - 1)
        col = tuple(int(v) for v in a * (1 - t) + b * t) + (255,)
        d.line([(0, y), (w - 1, y)], fill=col)


def estrellitas(d, w, h, n, rnd, col='ffffff'):
    for _ in range(n):
        d.point((rnd.randrange(w), rnd.randrange(max(1, h))), fill=c(col, rnd.randrange(120, 255)))


def banner(mes, w=164, h=19):
    """El dibujo de cada mes (para la parte de arriba del calendario abierto)."""
    im = Image.new('RGBA', (w, h))
    d = ImageDraw.Draw(im)
    rnd = random.Random(mes * 7)
    if mes == 1:  # Año Nuevo: noche con fuegos artificiales y nieve
        cielo(d, w, h, '0d1b4c', '27407a')
        estrellitas(d, w, h - 3, 40, rnd)
        for (x, y, col) in ((18, 6, 'ff5277'), (46, 9, 'ffd54f'), (124, 5, '69f0ae'), (150, 9, '40c4ff')):
            for k in range(8):
                a = k * math.pi / 4
                d.line([(x + math.cos(a) * 2, y + math.sin(a) * 2), (x + math.cos(a) * 5, y + math.sin(a) * 5)], fill=c(col))
        d.rectangle([0, h - 3, w, h], fill=c('e3f2fd'))
    elif mes == 2:  # San Valentín: corazones flotando
        cielo(d, w, h, 'f8bbd0', 'fce4ec')
        for i in range(14):
            x, y = 6 + i * 12 + rnd.randrange(-3, 3), rnd.randrange(2, h - 6)
            col = rnd.choice(['e91e63', 'f06292', 'ec407a', 'ff8a80'])
            d.ellipse([x, y, x + 3, y + 3], fill=c(col))
            d.ellipse([x + 3, y, x + 6, y + 3], fill=c(col))
            d.polygon([(x, y + 2), (x + 6, y + 2), (x + 3, y + 6)], fill=c(col))
    elif mes == 3:  # primavera: tulipanes
        cielo(d, w, h, '81d4fa', 'e1f5fe')
        d.ellipse([140, 2, 150, 12], fill=c('fff176'))
        d.rectangle([0, h - 4, w, h], fill=c('7cb342'))
        for i in range(20):
            x = 4 + i * 8
            col = ['e53935', 'fdd835', 'ab47bc', 'ff7043'][i % 4]
            d.line([(x, h - 4), (x, h - 9)], fill=c('558b2f'))
            d.polygon([(x - 2, h - 12), (x + 2, h - 12), (x + 2, h - 9), (x - 2, h - 9)], fill=c(col))
            d.point((x, h - 13), fill=c(col))
    elif mes == 4:  # lluvia y arcoíris (Día de la Tierra)
        cielo(d, w, h, '90a4ae', 'cfd8dc')
        for k, col in enumerate(['e53935', 'fb8c00', 'fdd835', '43a047', '1e88e5', '8e24aa']):
            d.arc([96 + k, 4 + k, 160 - k, 40 - k], 180, 360, fill=c(col))
        for (x, y) in ((10, 3), (40, 2), (70, 4)):
            d.ellipse([x, y, x + 18, y + 7], fill=c('eceff1'))
            d.ellipse([x + 8, y - 2, x + 24, y + 6], fill=c('f5f5f5'))
        for _ in range(40):
            x, y = rnd.randrange(0, 95), rnd.randrange(9, h - 2)
            d.line([(x, y), (x - 1, y + 2)], fill=c('64b5f6'))
        d.rectangle([0, h - 2, w, h], fill=c('689f38'))
    elif mes == 5:  # flores (Día de las Madres)
        cielo(d, w, h, 'ffe0b2', 'fff3e0')
        d.rectangle([0, h - 4, w, h], fill=c('8bc34a'))
        for i in range(26):
            x, y = 3 + i * 6 + rnd.randrange(-2, 2), h - 6 - rnd.randrange(0, 6)
            col = rnd.choice(['e91e63', 'f48fb1', 'ffeb3b', 'ff7043', 'ba68c8', 'ffffff'])
            d.line([(x, y + 2), (x, h - 4)], fill=c('689f38'))
            d.ellipse([x - 2, y - 2, x + 2, y + 2], fill=c(col))
            d.point((x, y), fill=c('ffeb3b') if col != 'ffeb3b' else c('ff7043'))
    elif mes == 6:  # mar y sol
        cielo(d, w, h, '4fc3f7', 'b3e5fc')
        d.ellipse([12, 2, 24, 14], fill=c('ffeb3b'))
        for k in range(8):
            a = k * math.pi / 4
            d.line([(18 + math.cos(a) * 8, 8 + math.sin(a) * 8), (18 + math.cos(a) * 10, 8 + math.sin(a) * 10)], fill=c('ffee58'))
        d.rectangle([0, h - 6, w, h], fill=c('0288d1'))
        for x in range(0, w, 8):
            d.arc([x, h - 8, x + 8, h - 4], 180, 360, fill=c('e1f5fe'))
        d.polygon([(120, h - 8), (126, h - 11), (128, h - 8)], fill=c('ff7043'))
    elif mes == 7:  # atardecer con palmera
        cielo(d, w, h, 'ff7043', 'ffcc80')
        d.ellipse([70, 6, 92, 28], fill=c('ffeb3b'))
        d.rectangle([0, h - 5, w, h], fill=c('5d4037'))
        d.rectangle([0, h - 5, w, h - 4], fill=c('ff8a65'))
        d.line([(30, h - 5), (33, 4)], fill=c('3e2723'), width=2)
        for a in (-0.4, 0.3, 1.0, 2.2, 2.9):
            d.line([(33, 4), (33 + math.cos(a) * 10, 4 + math.sin(a) * 4 + 2)], fill=c('2e7d32'), width=2)
        d.line([(140, h - 5), (138, 6)], fill=c('3e2723'), width=2)
        for a in (-0.3, 0.5, 2.4, 3.1):
            d.line([(138, 6), (138 + math.cos(a) * 9, 6 + math.sin(a) * 4 + 2)], fill=c('2e7d32'), width=2)
    elif mes == 8:  # girasoles
        cielo(d, w, h, '42a5f5', 'bbdefb')
        d.rectangle([0, h - 4, w, h], fill=c('558b2f'))
        for i in range(12):
            x = 7 + i * 14
            d.line([(x, h - 4), (x, 8)], fill=c('33691e'))
            for k in range(8):
                a = k * math.pi / 4
                d.ellipse([x + math.cos(a) * 3 - 1.5, 6 + math.sin(a) * 3 - 1.5, x + math.cos(a) * 3 + 1.5, 6 + math.sin(a) * 3 + 1.5],
                          fill=c('fdd835'))
            d.ellipse([x - 2, 4, x + 2, 8], fill=c('6d4c41'))
    elif mes == 9:  # paz: palomas y hojas de otoño
        cielo(d, w, h, '80cbc4', 'e0f2f1')
        for (x, y) in ((30, 6), (55, 4), (120, 7)):
            d.ellipse([x, y, x + 8, y + 4], fill=c('ffffff'))
            d.polygon([(x + 2, y + 1), (x + 5, y - 4), (x + 6, y + 1)], fill=c('eceff1'))
            d.point((x + 7, y + 1), fill=c('ffb300'))
        for _ in range(16):
            x, y = rnd.randrange(w), rnd.randrange(h)
            d.ellipse([x, y, x + 2, y + 1], fill=c(rnd.choice(['ff7043', 'ffb300', 'e64a19'])))
        d.rectangle([0, h - 2, w, h], fill=c('a1887f'))
    elif mes == 10:  # Halloween: luna y calabazas
        cielo(d, w, h, '311b92', '6a1b9a')
        estrellitas(d, w, h - 5, 25, rnd)
        d.ellipse([136, 2, 150, 16], fill=c('fff9c4'))
        d.ellipse([140, 1, 154, 15], fill=c('4a148c'))
        for (x, y) in ((20, 5), (34, 3), (100, 6)):
            d.polygon([(x, y), (x + 3, y + 2), (x + 6, y), (x + 4, y + 3), (x + 2, y + 3)], fill=c('1a1a2e'))
        d.rectangle([0, h - 3, w, h], fill=c('2e1a47'))
        for x in (12, 52, 92, 118):
            d.ellipse([x, h - 9, x + 10, h - 2], fill=c('fb8c00'))
            d.rectangle([x + 4, h - 11, x + 5, h - 9], fill=c('5d4037'))
            d.point((x + 3, h - 6), fill=c('ffeb3b'))
            d.point((x + 6, h - 6), fill=c('ffeb3b'))
    elif mes == 11:  # Día de Muertos: papel picado y cempasúchil
        cielo(d, w, h, '4a148c', 'ef6c00')
        cols = ['e91e63', 'ffeb3b', '00bcd4', '8bc34a', 'ff5722', '9c27b0']
        d.line([(0, 1), (w, 1)], fill=c('fff3e0'))
        for i in range(0, w, 11):
            col = c(cols[(i // 11) % len(cols)])
            d.polygon([(i + 1, 1), (i + 10, 1), (i + 10, 7), (i + 7, 9), (i + 4, 7), (i + 1, 9)], fill=col)
            d.point((i + 5, 4), fill=(0, 0, 0, 0))
            d.point((i + 6, 4), fill=(0, 0, 0, 0))
        for i in range(22):
            x = 4 + i * 7.5
            d.ellipse([x - 3, h - 7, x + 3, h - 1], fill=c('f57c00'))
            d.ellipse([x - 1.5, h - 5.5, x + 1.5, h - 2.5], fill=c('ffb74d'))
        for x in (40, 82, 124):
            d.rectangle([x, h - 10, x + 2, h - 6], fill=c('fff8e1'))
            d.point((x + 1, h - 11), fill=c('ffca28'))
    else:  # diciembre: árboles nevados y luces
        cielo(d, w, h, '0d1b4c', '1a3a6e')
        estrellitas(d, w, h - 4, 30, rnd)
        d.rectangle([0, h - 3, w, h], fill=c('eceff1'))
        for x in (14, 40, 96, 128, 150):
            d.polygon([(x, 3), (x - 6, h - 3), (x + 6, h - 3)], fill=c('1b5e20'))
            d.polygon([(x, 3), (x - 3, 9), (x + 3, 9)], fill=c('2e7d32'))
            d.point((x, 2), fill=c('ffd54f'))
            for k in range(3):
                d.point((x + rnd.randrange(-3, 4), rnd.randrange(8, h - 4)), fill=c(rnd.choice(['ef5350', 'ffd54f', '42a5f5'])))
        for _ in range(35):
            d.point((rnd.randrange(w), rnd.randrange(h - 3)), fill=c('ffffff', 200))
    # oscurecer un poco el centro para que el nombre del mes se lea
    capa = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    dc = ImageDraw.Draw(capa)
    for x in range(w):
        t = 1 - abs(x - w / 2) / (w / 2)
        if t > 0.25:
            dc.line([(x, 0), (x, h)], fill=(0, 0, 0, int(55 * min(1, (t - 0.25) * 2))))
    return Image.alpha_composite(im, capa)


def meses_gui():
    at = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    for m in range(1, 13):
        at.paste(banner(m), (0, (m - 1) * 20))
    guardar_png(at, 'gui', 'meses.png')


# ======================================================================================================== hojas del calendario de pared
DIGITOS = {
    '0': ["111", "101", "101", "101", "111"], '1': ["010", "110", "010", "010", "111"], '2': ["111", "001", "111", "100", "111"],
    '3': ["111", "001", "011", "001", "111"], '4': ["101", "101", "111", "001", "001"], '5': ["111", "100", "111", "001", "111"],
    '6': ["111", "100", "111", "101", "111"], '7': ["111", "001", "010", "010", "010"], '8': ["111", "101", "111", "101", "111"],
    '9': ["111", "101", "111", "001", "111"]}

COLOR_MES = {1: '1e3a8a', 2: 'e91e63', 3: '43a047', 4: '0288d1', 5: 'ec407a', 6: '0097a7', 7: 'f57c00', 8: 'fbc02d', 9: '00897b',
             10: '6a1b9a', 11: '8e24aa', 12: 'c62828'}
ICONO_MES = {1: 'fuegos', 2: 'corazon', 3: 'flor', 4: 'tierra', 5: 'ramo', 6: 'pez', 7: 'estrella', 8: 'hoja', 9: 'paloma',
             10: 'calabaza', 11: 'cempasuchil', 12: 'arbol'}


def numero(d, txt, x, y, col):
    for ch in txt:
        for fy, fila in enumerate(DIGITOS[ch]):
            for fx, v in enumerate(fila):
                if v == '1':
                    d.point((x + fx, y + fy), fill=col)
        x += 4


def hoja(mes, iconos):
    """La hoja del mes (32x32): arriba el color y dibujo del mes con su número, abajo la cuadrícula de días."""
    im = Image.new('RGBA', (32, 32), c('fbf6ea'))
    d = ImageDraw.Draw(im)
    col = c(COLOR_MES[mes])
    d.rectangle([0, 0, 31, 16], fill=col)
    d.line([(0, 16), (31, 16)], fill=(max(0, col[0] - 45), max(0, col[1] - 45), max(0, col[2] - 45), 255))
    ic = iconos[ICONO_MES[mes]]
    im.paste(ic, (1, 0), ic)
    numero(d, str(mes), 31 - (4 * len(str(mes))), 6, c('ffffff'))
    # cuadrícula: 7 columnas x 5 filas de cuadritos (el primer día cae en un lugar distinto cada mes)
    inicio = [3, 6, 6, 2, 4, 0, 2, 5, 1, 3, 6, 1][mes - 1]
    for k in range(35):
        fx, fy = k % 7, k // 7
        x, y = 2 + fx * 4, 18 + fy * 3
        dia = k - inicio + 1
        if 1 <= dia <= 31:
            tono = 'c9bda6' if fx < 5 else 'e8a6b4'
            d.rectangle([x, y, x + 2, y + 1], fill=c(tono))
    # un día marcado con círculo rojo
    k = inicio + [14, 13, 7, 21, 9, 7, 19, 11, 20, 30, 1, 24][mes - 1]
    k = min(k, 34)
    fx, fy = k % 7, k // 7
    x, y = 2 + fx * 4, 18 + fy * 3
    d.ellipse([x - 1, y - 1, x + 3, y + 2], outline=c('e53935'))
    d.rectangle([0, 0, 31, 31], outline=c('d7ccb4'))
    return im


def hojas(iconos):
    for m in range(1, 13):
        guardar_png(hoja(m, iconos), 'block', f'hoja_{m}.png')
    lado = Image.new('RGBA', (16, 16), c('e8dcc4'))
    dl = ImageDraw.Draw(lado)
    for y in range(0, 16, 2):
        dl.line([(0, y), (15, y)], fill=c('ddd0b5'))
    guardar_png(lado, 'block', 'calendario_lado.png')
    tapa = Image.new('RGBA', (16, 16), c('8d2f2f'))
    dt = ImageDraw.Draw(tapa)
    dt.line([(0, 0), (15, 0)], fill=c('b94a4a'))
    dt.line([(0, 15), (15, 15)], fill=c('5e1f1f'))
    guardar_png(tapa, 'block', 'calendario_tapa.png')
    metal = Image.new('RGBA', (16, 16), c('90a4ae'))
    dm = ImageDraw.Draw(metal)
    dm.line([(0, 0), (15, 0)], fill=c('cfd8dc'))
    dm.line([(0, 8), (15, 8)], fill=c('b0bec5'))
    guardar_png(metal, 'block', 'calendario_aro.png')
    # el objeto (16x16)
    it = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    di = ImageDraw.Draw(it)
    di.rectangle([2, 3, 13, 15], fill=c('fbf6ea'), outline=c('b8a98a'))
    di.rectangle([2, 3, 13, 7], fill=c('e53935'))
    for x in (4, 7, 10):
        di.line([(x, 1), (x, 4)], fill=c('607d8b'))
    for k in range(12):
        fx, fy = k % 4, k // 4
        di.rectangle([3 + fx * 3, 9 + fy * 2, 4 + fx * 3, 9 + fy * 2], fill=c('c9bda6'))
    di.ellipse([8, 10, 12, 13], outline=c('e53935'))
    numero(di, '1', 6, 4, c('ffffff'))
    guardar_png(it, 'item', 'calendario.png')


# ======================================================================================================== gorros de fiesta
GORROS = {'rosa': ('ec407a', 'f8bbd0', 'ffeb3b'), 'azul': ('1e88e5', 'bbdefb', 'ff7043'), 'amarillo': ('fdd835', 'fff9c4', 'e91e63')}


def textura_gorro(base, claro, pompon):
    """Arriba: franja del color con puntitos blancos; en medio: franja clara con puntitos del color; abajo a la derecha: el pompón."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 15, 7], fill=c(base))
    d.rectangle([0, 8, 15, 11], fill=c(claro))
    for (x, y) in ((1, 1), (5, 3), (9, 1), (13, 4), (3, 6), (11, 6), (7, 5)):
        d.point((x, y), fill=c('ffffff'))
    for (x, y) in ((2, 9), (6, 10), (10, 9), (14, 10)):
        d.point((x, y), fill=c(base))
    d.rectangle([0, 12, 11, 15], fill=c('ffffff'))
    d.rectangle([12, 12, 15, 15], fill=c(pompon))
    d.point((12, 12), fill=c('ffffff'))
    d.point((13, 13), fill=c('ffffff', 160))
    d.point((15, 15), fill=(int(c(pompon)[0] * 0.8), int(c(pompon)[1] * 0.8), int(c(pompon)[2] * 0.8), 255))
    return im


def modelo_gorro(nombre):
    todas = ("north", "south", "east", "west", "up", "down")
    el = []
    y = 14.0
    n = 8
    for i in range(n):
        w = 7.0 - i * 0.8
        a = 8 - w / 2
        uv = [0, 0, 8, 4] if i % 2 == 0 else [0, 8, 8, 11]
        el.append({"from": [round(a, 2), round(y, 2), round(a, 2)], "to": [round(16 - a, 2), round(y + 1.75, 2), round(16 - a, 2)],
                   "faces": {f: {"texture": "#t", "uv": uv} for f in todas}})
        y += 1.75
    el.append({"from": [6.75, y, 6.75], "to": [9.25, y + 2.5, 9.25], "faces": {f: {"texture": "#t", "uv": [12, 12, 16, 16]} for f in todas}})
    return {
        "textures": {"t": f"{M}:item/{nombre}", "particle": f"{M}:item/{nombre}"},
        "elements": el,
        "display": {
            "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "gui": {"rotation": [25, 45, 0], "translation": [0, -11, 0], "scale": [0.8, 0.8, 0.8]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, -5, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -10, 0], "scale": [0.75, 0.75, 0.75]},
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -6, 1], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, -6, 1], "scale": [0.45, 0.45, 0.45]},
            "firstperson_righthand": {"rotation": [0, -20, 0], "translation": [1, -7, 0], "scale": [0.5, 0.5, 0.5]},
            "firstperson_lefthand": {"rotation": [0, -20, 0], "translation": [1, -7, 0], "scale": [0.5, 0.5, 0.5]},
        },
    }


# ======================================================================================================== modelos y estados
def modelos():
    B = os.path.join(A, 'models', 'block')
    todas = ("north", "south", "east", "west", "up", "down")
    base = {
        "parent": "block/block",
        "textures": {"particle": f"{M}:block/calendario_lado", "lado": f"{M}:block/calendario_lado", "tapa": f"{M}:block/calendario_tapa",
                     "aro": f"{M}:block/calendario_aro"},
        "elements": [
            # la hoja (de frente al norte; el número de abajo la gira)
            {"from": [2, 1, 15], "to": [14, 13, 16], "faces": {
                "north": {"texture": "#hoja", "uv": [0, 0, 16, 16]},
                "south": {"texture": "#lado"}, "east": {"texture": "#lado"}, "west": {"texture": "#lado"},
                "up": {"texture": "#lado"}, "down": {"texture": "#lado"}}},
            # la tapa de cartón arriba
            {"from": [1.5, 13, 14.6], "to": [14.5, 15, 16], "faces": {f: {"texture": "#tapa"} for f in todas}},
            # los aros
        ] + [{"from": [x, 12.4, 14.3], "to": [x + 0.8, 15.2, 15.2], "faces": {f: {"texture": "#aro"} for f in todas}}
             for x in (3.6, 5.6, 7.6, 9.6, 11.6)] + [
            # el clavito
            {"from": [7.6, 15, 15.4], "to": [8.4, 15.8, 16], "faces": {f: {"texture": "#aro"} for f in todas}},
        ],
    }
    escribir(os.path.join(B, 'calendario_base.json'), base)
    for m in range(1, 13):
        escribir(os.path.join(B, f'calendario_{m}.json'), {"parent": f"{M}:block/calendario_base", "textures": {"hoja": f"{M}:block/hoja_{m}"}})
    escribir(os.path.join(A, 'models', 'item', 'calendario.json'), {"parent": "item/generated", "textures": {"layer0": f"{M}:item/calendario"}})
    var = {}
    for facing, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for m in range(1, 13):
            v = {"model": f"{M}:block/calendario_{m}"}
            if rot:
                v["y"] = rot
            var[f"facing={facing},mes={m}"] = v
    escribir(os.path.join(A, 'blockstates', 'calendario.json'), {"variants": var})
    for color, (base_c, claro, pompon) in GORROS.items():
        n = f'gorro_fiesta_{color}'
        guardar_png(textura_gorro(base_c, claro, pompon), 'item', n + '.png')
        escribir(os.path.join(A, 'models', 'item', n + '.json'), modelo_gorro(n))


# ======================================================================================================== sonidos
def k(nombre):
    crudo = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', os.path.join(KENNEY, nombre + '.ogg'), '-f', 'f32le', '-ac', '1',
                            '-ar', str(SR), '-'], check=True, capture_output=True).stdout
    return np.frombuffer(crudo, dtype='<f4').astype(float)


def guardar_ogg(x, nombre, vol=0.9):
    os.makedirs(os.path.join(A, 'sounds'), exist_ok=True)
    m = np.max(np.abs(x))
    x = x / m * vol if m > 0 else x
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '5', os.path.join(A, 'sounds', nombre + '.ogg')], input=pcm, check=True)


def campanita(f, dur, vol=1.0):
    """Una nota de caja de música: varios armónicos que se apagan rápido."""
    t = np.arange(int(dur * SR)) / SR
    env = np.exp(-t * 4.2) * np.clip(t / 0.004, 0, 1)
    s = (np.sin(2 * np.pi * f * t) + 0.45 * np.sin(2 * np.pi * f * 2.0 * t) * np.exp(-t * 3)
         + 0.25 * np.sin(2 * np.pi * f * 3.01 * t) * np.exp(-t * 6) + 0.12 * np.sin(2 * np.pi * f * 4.2 * t) * np.exp(-t * 9))
    return s * env * vol


def nota(n):
    return 440.0 * 2 ** ((n - 69) / 12)


def sonidos():
    # "Cumple": una melodía alegre original (caja de música) en do mayor, con acordes suaves
    bpm = 132
    b = 60 / bpm
    melodia = [(72, 0.5), (76, 0.5), (79, 0.5), (84, 1.0), (83, 0.5), (79, 0.5), (81, 1.0), (79, 0.5), (76, 0.5), (77, 0.5), (79, 0.5),
               (76, 1.0), (74, 0.5), (76, 0.5), (79, 0.5), (81, 0.5), (79, 0.5), (77, 0.5), (76, 0.5), (74, 0.5), (72, 2.0)]
    acordes = [((48, 55, 64), 0), ((53, 57, 65), 4), ((55, 59, 62), 8), ((48, 55, 64), 12)]
    total = sum(dd for _, dd in melodia) * b + 2.5
    out = np.zeros(int(total * SR))
    t0 = 0.0
    for n, dd in melodia:
        s = campanita(nota(n), dd * b + 1.2, 0.8)
        i = int(t0 * SR)
        out[i:i + len(s)] += s[:len(out) - i]
        t0 += dd * b
    for notas, beat in acordes:
        for n in notas:
            s = campanita(nota(n), 3.0, 0.22)
            i = int(beat * b * SR)
            out[i:i + len(s)] += s[:len(out) - i]
    # un poquito de eco
    eco = np.zeros_like(out)
    r = int(0.18 * SR)
    eco[r:] = out[:-r] * 0.25
    guardar_ogg(out + eco, 'cumple', 0.8)
    # página: el sonido de hojear un libro de Kenney, más agudito
    for i in range(3):
        x = k(f'book_flip_{i}')
        guardar_ogg(x, f'pagina{i}', 0.7)
    escribir(os.path.join(A, 'sounds.json'), {
        "cumple": {"subtitle": f"subtitles.{M}.cumple", "sounds": [f"{M}:cumple"]},
        "pagina": {"subtitle": f"subtitles.{M}.pagina", "sounds": [f"{M}:pagina0", f"{M}:pagina1", f"{M}:pagina2"]},
    })


# ======================================================================================================== idiomas
MESES_ES = ["Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"]
MESES_EN = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"]
FIESTAS_ES = {"ano_nuevo": "Año Nuevo", "san_valentin": "Día del Amor y la Amistad", "mujer": "Día de la Mujer", "agua": "Día del Agua",
              "tierra": "Día de la Tierra", "libro": "Día del Libro", "madres": "Día de las Madres", "minecraft": "Cumpleaños de Minecraft",
              "medio_ambiente": "Día del Medio Ambiente", "oceanos": "Día de los Océanos", "musica": "Día de la Música",
              "amistad": "Día de la Amistad", "paz": "Día de la Paz", "animales": "Día de los Animales", "halloween": "Halloween",
              "muertos": "Día de Muertos", "nochebuena": "Nochebuena", "navidad": "Navidad", "fin_de_ano": "Fin de Año"}
FIESTAS_EN = {"ano_nuevo": "New Year's Day", "san_valentin": "Valentine's Day", "mujer": "International Women's Day",
              "agua": "World Water Day", "tierra": "Earth Day", "libro": "World Book Day", "madres": "Mother's Day (Mexico)",
              "minecraft": "Minecraft's Birthday", "medio_ambiente": "World Environment Day", "oceanos": "World Oceans Day",
              "musica": "World Music Day", "amistad": "International Day of Friendship", "paz": "International Day of Peace",
              "animales": "World Animal Day", "halloween": "Halloween", "muertos": "Day of the Dead", "nochebuena": "Christmas Eve",
              "navidad": "Christmas", "fin_de_ano": "New Year's Eve"}


def idiomas():
    es = {
        f'block.{M}.calendario': 'Calendario de pared', f'item.{M}.calendario': 'Calendario de pared',
        f'item.{M}.gorro_fiesta_rosa': 'Gorro de fiesta rosa', f'item.{M}.gorro_fiesta_azul': 'Gorro de fiesta azul',
        f'item.{M}.gorro_fiesta_amarillo': 'Gorro de fiesta amarillo', f'itemGroup.{M}': 'Calendario',
        f'{M}.titulo': 'Calendario', f'{M}.proximas': 'Próximas fechas', f'{M}.boton.hoy': 'Hoy', f'{M}.boton.mi_cumple': 'Mi cumple',
        f'{M}.en_dias': 'en %s días', f'{M}.manana': 'Mañana', f'{M}.hoy_texto': '¡Hoy!', f'{M}.cumple_de': 'Cumpleaños de %s',
        f'{M}.dia_largo': '%s de %s', f'{M}.nada': 'Nada especial este día',
        f'{M}.pregunta.titulo': '¿Cuándo es tu cumpleaños?',
        f'{M}.pregunta.sub': 'Solo el día y el mes. Aparecerá en el calendario de todos.',
        f'{M}.pregunta.queda': 'Tu cumpleaños: %s', f'{M}.pregunta.elige': 'Elige el mes y el día',
        f'{M}.pregunta.no': 'Prefiero no decirlo', f'{M}.pregunta.guardar': '¡Guardar!',
        f'{M}.cumple.guardado': '¡Listo! Tu cumpleaños quedó en el calendario: %s de %s 🎂',
        f'{M}.cumple.no_dijo': 'Está bien. Si cambias de idea, usa /calendario cumple.',
        f'{M}.cumple.anuncio': '🎂 ¡Hoy es el cumpleaños de %s! ¡Felicidades! 🎉',
        f'{M}.cumple.titulo': '¡Feliz cumpleaños!', f'{M}.cumple.subtitulo': 'Que la pases increíble 🎉',
        f'{M}.cumple.regalo': '🎁 Te llegaron regalos: un pastel y un gorro de fiesta.',
        f'{M}.aviso.cumple_hoy': '🎂 Hoy es el cumpleaños de %s. ¡No olvides felicitarle!',
        f'{M}.aviso.cumple_manana': '🎈 Mañana es el cumpleaños de %s.',
        f'{M}.aviso.hoy': '📅 Hoy es: %s',
        f'{M}.evento.agregado': 'Evento agregado al calendario: %s', f'{M}.evento.quitado': 'Evento quitado del calendario.',
        f'{M}.evento.no_existe': 'Ese evento no existe (mira /calendario evento lista).',
        f'{M}.evento.ninguno': 'No hay eventos del servidor.', f'{M}.evento.fecha_mala': 'Esa fecha no existe.',
        f'subtitles.{M}.cumple': 'Canción de cumpleaños', f'subtitles.{M}.pagina': 'Hojas de calendario',
    }
    en = {
        f'block.{M}.calendario': 'Wall Calendar', f'item.{M}.calendario': 'Wall Calendar',
        f'item.{M}.gorro_fiesta_rosa': 'Pink Party Hat', f'item.{M}.gorro_fiesta_azul': 'Blue Party Hat',
        f'item.{M}.gorro_fiesta_amarillo': 'Yellow Party Hat', f'itemGroup.{M}': 'Calendar',
        f'{M}.titulo': 'Calendar', f'{M}.proximas': 'Coming up', f'{M}.boton.hoy': 'Today', f'{M}.boton.mi_cumple': 'My birthday',
        f'{M}.en_dias': 'in %s days', f'{M}.manana': 'Tomorrow', f'{M}.hoy_texto': 'Today!', f'{M}.cumple_de': "%s's birthday",
        f'{M}.dia_largo': '%2$s %1$s', f'{M}.nada': 'Nothing special this day',
        f'{M}.pregunta.titulo': 'When is your birthday?',
        f'{M}.pregunta.sub': "Just the day and month. It will show on everyone's calendar.",
        f'{M}.pregunta.queda': 'Your birthday: %s', f'{M}.pregunta.elige': 'Pick the month and day',
        f'{M}.pregunta.no': "I'd rather not say", f'{M}.pregunta.guardar': 'Save!',
        f'{M}.cumple.guardado': 'Done! Your birthday is on the calendar: %2$s %1$s 🎂',
        f'{M}.cumple.no_dijo': "That's okay. If you change your mind, use /calendario cumple.",
        f'{M}.cumple.anuncio': "🎂 Today is %s's birthday! Happy birthday! 🎉",
        f'{M}.cumple.titulo': 'Happy birthday!', f'{M}.cumple.subtitulo': 'Have an amazing day 🎉',
        f'{M}.cumple.regalo': '🎁 You got presents: a cake and a party hat.',
        f'{M}.aviso.cumple_hoy': "🎂 Today is %s's birthday. Don't forget to say happy birthday!",
        f'{M}.aviso.cumple_manana': "🎈 Tomorrow is %s's birthday.",
        f'{M}.aviso.hoy': '📅 Today is: %s',
        f'{M}.evento.agregado': 'Event added to the calendar: %s', f'{M}.evento.quitado': 'Event removed from the calendar.',
        f'{M}.evento.no_existe': "That event doesn't exist (see /calendario evento lista).",
        f'{M}.evento.ninguno': 'There are no server events.', f'{M}.evento.fecha_mala': "That date doesn't exist.",
        f'subtitles.{M}.cumple': 'Birthday song', f'subtitles.{M}.pagina': 'Calendar pages',
    }
    dias_es = ["L", "M", "X", "J", "V", "S", "D"]
    dias_en = ["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"]
    for i in range(12):
        es[f'{M}.mes.{i + 1}'] = MESES_ES[i]
        en[f'{M}.mes.{i + 1}'] = MESES_EN[i]
        # dentro de una frase ("27 de febrero") el mes va con minúscula en español
        es[f'{M}.mes_frase.{i + 1}'] = MESES_ES[i].lower()
        en[f'{M}.mes_frase.{i + 1}'] = MESES_EN[i]
    for i in range(7):
        es[f'{M}.dia.{i + 1}'] = dias_es[i]
        en[f'{M}.dia.{i + 1}'] = dias_en[i]
    for kk, v in FIESTAS_ES.items():
        es[f'{M}.fiesta.{kk}'] = v
    for kk, v in FIESTAS_EN.items():
        en[f'{M}.fiesta.{kk}'] = v
    for n, d in (('en_us', en), ('es_es', es), ('es_mx', es), ('es_ar', es), ('es_cl', es), ('es_ec', es), ('es_uy', es), ('es_ve', es)):
        escribir(os.path.join(A, 'lang', n + '.json'), d)


# ======================================================================================================== datos
def datos():
    escribir(os.path.join(D, 'recipes', 'calendario.json'), {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["PRP", "PPP", "PPP"],
        "key": {"P": {"item": "minecraft:paper"}, "R": {"item": "minecraft:red_dye"}},
        "result": {"item": f"{M}:calendario", "count": 1}})
    for color, tinte in (('rosa', 'pink_dye'), ('azul', 'light_blue_dye'), ('amarillo', 'yellow_dye')):
        escribir(os.path.join(D, 'recipes', f'gorro_fiesta_{color}.json'), {
            "type": "minecraft:crafting_shapeless", "category": "misc",
            "ingredients": [{"item": "minecraft:paper"}, {"item": "minecraft:paper"}, {"item": "minecraft:string"},
                            {"item": f"minecraft:{tinte}"}],
            "result": {"item": f"{M}:gorro_fiesta_{color}", "count": 1}})
    escribir(os.path.join(D, 'loot_tables', 'blocks', 'calendario.json'), {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{M}:calendario"}]}]})


def icono(iconos):
    im = Image.new('RGBA', (32, 32), c('fdf0d5'))
    d = ImageDraw.Draw(im)
    d.rectangle([3, 5, 28, 30], fill=c('fffaf0'), outline=c('b8a98a'))
    d.rectangle([3, 5, 28, 13], fill=c('e53935'))
    for x in (7, 12, 17, 22):
        d.line([(x, 2), (x, 7)], fill=c('607d8b'), width=2)
    for kk in range(20):
        fx, fy = kk % 5, kk // 5
        d.rectangle([5 + fx * 5, 15 + fy * 4, 7 + fx * 5, 16 + fy * 4], fill=c('d7ccb4'))
    pastel = iconos['pastel'].resize((14, 14), Image.NEAREST)
    im.paste(pastel, (15, 14), pastel)
    numero(d, '12', 9, 7, c('ffffff'))
    im = im.resize((128, 128), Image.NEAREST)
    im.save(os.path.join(R, 'icon.png'))


if __name__ == '__main__':
    iconos = atlas_gui()
    meses_gui()
    hojas(iconos)
    modelos()
    sonidos()
    idiomas()
    datos()
    icono(iconos)
    print('listo')
