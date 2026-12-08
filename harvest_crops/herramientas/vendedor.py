#!/usr/bin/env python3
"""La piel de "???", quien vende en la camioneta: nadie le ha visto la cara. Capucha morada que tapa todo, la cara en sombra con dos
ojitos amarillos que brillan, paliacate negro sobre la boca, poncho morado con un "?" amarillo en el pecho y la espalda, guantes y botas.

Uso: python3 harvest_crops/herramientas/vendedor.py"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
from pieles import persona  # noqa: E402

SALIDA = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops', 'textures', 'entity', 'vendedor.png')
MORADO, MORADO_OSC, MORADO_CLARO = (78, 40, 110), (50, 24, 74), (112, 64, 150)
SOMBRA = (18, 14, 24)
AMARILLO = (250, 214, 70)
NEGRO = (28, 26, 30)
GUANTE = (70, 52, 40)

INTERROGACION = ['.XXX.', 'X...X', '....X', '...X.', '..X..', '.....', '..X..']


def main():
    s = persona(4242, dict(piel=2, pelo=MORADO_OSC, ojos=AMARILLO, ropa=MORADO, ropa2=AMARILLO, pantalon=(44, 40, 52),
                           zapatos=(40, 30, 26), gorro=MORADO, manga=12, cinturon=MORADO_OSC))
    px = s.px
    # ---- la cabeza: toda en sombra, con los ojos amarillos y el paliacate
    for y in range(8):
        for x in range(8):
            px(8 + x, 8 + y, SOMBRA, 3)                         # cara
            for (u, v) in ((0, 8), (16, 8), (24, 8)):
                px(u + x, v + y, MORADO_OSC, 4)                 # lados y nuca (la capucha por dentro)
            px(8 + x, 0 + y, MORADO, 4)                         # arriba
    for x in (2, 5):
        px(8 + x, 8 + 4, AMARILLO, 0)                           # los ojos
    px(8 + 2, 8 + 3, (120, 100, 30), 0)
    px(8 + 5, 8 + 3, (120, 100, 30), 0)
    for y in (5, 6, 7):
        for x in range(1, 7):
            px(8 + x, 8 + y, NEGRO if (x + y) % 3 else (44, 40, 46), 3)   # el paliacate
    # las expresiones del Core (ojos cerrados, boca...) no se notan con la sombra: los ojos cerrados son una rayita
    for x in range(8):
        for y in range(8):
            for u in (0, 24, 32, 56):
                c = s.get(u + x, y)
                if c[3]:
                    px(u + x, y, SOMBRA if y < 5 else NEGRO, 0)
    for u in (24, 32, 56):
        px(u + 2, 4, AMARILLO, 0)
        px(u + 5, 4, AMARILLO, 0)
    px(0 + 2, 4, (120, 100, 30), 0)
    px(0 + 5, 4, (120, 100, 30), 0)
    # ---- la capucha (capa de sombrero): cubre todo menos la cara
    for y in range(8):
        for x in range(8):
            for (u, v) in ((32, 8), (48, 8), (56, 8)):
                px(u + x, v + y, MORADO if (x + y) % 4 else MORADO_CLARO, 4)
            px(40 + x, 0 + y, MORADO if (x + y) % 3 else MORADO_OSC, 4)
            if y <= 1 or x == 0 or x == 7:
                px(40 + x, 8 + y, MORADO if y <= 1 else MORADO_OSC, 3)   # el borde de la capucha alrededor de la cara
    # ---- el poncho con el "?" amarillo adelante y atrás
    for (u0, v0) in ((20, 20), (32, 20)):
        for y in range(12):
            for x in range(8):
                c = MORADO if (x + y) % 5 else MORADO_CLARO
                if y >= 9:
                    c = MORADO_OSC                                  # la orilla del poncho
                px(u0 + x, v0 + y, c, 4)
        for y, fila in enumerate(INTERROGACION):
            for x, ch in enumerate(fila):
                if ch == 'X':
                    px(u0 + 1 + x, v0 + 1 + y, AMARILLO, 0)
    # ---- brazos: mangas del poncho y guantes
    for (u, v) in ((40, 16), (32, 48)):
        for y in range(4, 16):
            for x in range(16):
                c = s.get(u + x, v + y)
                if c[3]:
                    px(u + x, v + y, GUANTE if y >= 13 else (MORADO if (x + y) % 4 else MORADO_OSC), 4)
    for (u, v) in ((40, 16), (32, 48)):
        for y in range(4):
            for x in range(4):
                px(u + 4 + x, v + y, MORADO, 3)               # el hombro (arriba del brazo)
                px(u + 8 + x, v + y, GUANTE, 3)               # la mano (abajo)
    s.save(SALIDA)
    print('listo:', SALIDA)


if __name__ == '__main__':
    main()
