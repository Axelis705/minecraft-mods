#!/usr/bin/env python3
"""La piel de Odelín (64x64, formato de jugador, con las casillas de expresiones del Core): granjero viejito y miedoso, piel quemada por
el sol, bigote canoso y cejas pobladas, gorra de paja con visera, paliacate rojo, camisa de cuadros verde y overol de mezclilla con
tirantes, bolsa con un lápiz y botas de trabajo.

Uso: python3 harvest_crops/herramientas/odelin.py"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
from pieles import persona, sh  # noqa: E402

SALIDA = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops', 'textures', 'entity', 'odelin.png')

PIEL = (206, 148, 104)
CANAS = (214, 210, 202)
CUADRO_A, CUADRO_B, CUADRO_C = (62, 120, 70), (34, 74, 44), (200, 196, 160)
MEZCLILLA, MEZCLILLA_OSC = (66, 98, 150), (44, 66, 106)
PAJA, PAJA_OSC = (222, 190, 112), (176, 140, 70)
ROJO = (190, 40, 36)


def cuadros(x, y):
    if x % 4 == 0 or y % 4 == 0:
        return CUADRO_C if (x % 4 == 0 and y % 4 == 0) else CUADRO_B
    return CUADRO_A


def main():
    s = persona(1701, dict(piel=2, pelo=CANAS, ojos=(70, 50, 34), ropa=CUADRO_A, ropa2=MEZCLILLA, pantalon=MEZCLILLA, zapatos=(92, 62, 38),
                           gorro=PAJA, visera=True, manga=8, cinturon=MEZCLILLA_OSC))
    im = s.im
    px = s.px
    # ---- la cara: piel quemada, cejotas, nariz roja de sol y bigote canoso
    for y in range(8):
        for x in range(8):
            c = im.getpixel((8 + x, 8 + y))
            if c[:3] == sh(c, 1)[:3] and abs(c[0] - 200) < 30 and abs(c[1] - 150) < 30:
                px(8 + x, 8 + y, PIEL, 4)
    for x in (1, 2, 5, 6):
        px(8 + x, 8 + 3, sh(CANAS, 0.95), 3)
    px(8 + 0, 8 + 3, sh(CANAS, 0.9), 3)
    px(8 + 7, 8 + 3, sh(CANAS, 0.9), 3)
    for x in (3, 4):
        px(8 + x, 8 + 5, (214, 120, 96), 3)          # nariz roja de sol
    for x in range(1, 7):
        px(8 + x, 8 + 6, sh(CANAS, 0.92 if x in (1, 6) else 1.0), 3)   # bigote
    px(8 + 3, 8 + 7, (120, 70, 56), 0)
    px(8 + 4, 8 + 7, (120, 70, 56), 0)
    # expresiones con bigote: la boca abierta y la sonrisa van debajo del bigote
    for (u, cols) in ((24, [(60, 24, 28)] * 2), (56, [(240, 240, 236)] * 2)):
        for x in range(1, 7):
            px(u + x, 6, sh(CANAS, 1.0), 0)
        px(u + 3, 7, cols[0], 0)
        px(u + 4, 7, cols[1], 0)
    # ---- la gorra de paja (capa de sombrero): tejido y una cinta roja
    for y in range(8):
        for x in range(8):
            for (ox, oy) in ((40, 8), (32, 8), (48, 8), (56, 8)):
                c = im.getpixel((ox + x, oy + y))
                if c[3] and y <= 1:
                    px(ox + x, oy + y, PAJA if (x + y) % 2 else PAJA_OSC, 6)
                    if y == 1:
                        px(ox + x, oy + y, ROJO, 4)
    for y in range(8):
        for x in range(8):
            px(40 + x, 0 + y, PAJA if (x * 3 + y) % 3 else PAJA_OSC, 6)   # arriba de la gorra
    for x in range(8):
        px(40 + x, 8 + 2, sh(PAJA_OSC, 0.85), 3)                        # visera
    # ---- el cuerpo: camisa de cuadros, paliacate rojo, overol con tirantes y bolsa
    for (u, v, w, h) in ((20, 20, 8, 12), (16, 20, 4, 12), (28, 20, 4, 12), (32, 20, 8, 12)):
        for y in range(h):
            for x in range(w):
                px(u + x, v + y, cuadros(x + u, y), 4)
    for x in range(1, 7):
        px(20 + x, 20, ROJO, 6)                                          # paliacate
    px(23, 21, ROJO, 6)
    px(24, 21, ROJO, 6)
    for y in range(3, 12):
        for x in range(1, 7):
            px(20 + x, 20 + y, MEZCLILLA if (x + y) % 5 else MEZCLILLA_OSC, 5)   # el peto del overol
    for y in range(0, 4):
        px(21, 20 + y, MEZCLILLA_OSC, 3)
        px(26, 20 + y, MEZCLILLA_OSC, 3)
    px(21, 23, (210, 190, 120), 0)                                       # botones de los tirantes
    px(26, 23, (210, 190, 120), 0)
    for x in range(3, 6):
        px(20 + x, 25, MEZCLILLA_OSC, 2)                                 # la bolsa
    px(24, 24, (230, 200, 60), 0)                                        # el lápiz
    for y in range(8, 12):                                               # el overol por detrás
        for x in range(8):
            px(32 + x, 20 + y, MEZCLILLA, 5)
    for y in range(0, 8):
        px(33, 20 + y, MEZCLILLA_OSC, 3)
        px(38, 20 + y, MEZCLILLA_OSC, 3)
    # ---- brazos: mangas de cuadros arremangadas, manos curtidas
    for (u, v) in ((40, 16), (32, 48)):
        for y in range(4, 16):
            for x in range(16):
                c = im.getpixel((u + x, v + y))
                if c[3] and y - 4 < 7:
                    px(u + x, v + y, cuadros(x, y), 4)
                elif c[3]:
                    px(u + x, v + y, PIEL, 4)
    s.save(SALIDA)
    print('listo:', SALIDA)


if __name__ == '__main__':
    main()
