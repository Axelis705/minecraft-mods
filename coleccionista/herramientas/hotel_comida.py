#!/usr/bin/env python3
"""Los íconos de la comida del hotel (29-nov-2026: Axelis pidió comida, porque el hambre se gasta, y "alguna cosita de velocidad, muy
poquito"). Pixel art de 16 x 16, dibujado a mano con PIL (sin descargar nada):

  hotel_galletas   paquete de galletas saladas del minibar (celofán, etiqueta roja)
  hotel_chocolate  barra de chocolate a medio abrir (envoltura vino, papel plateado)
  hotel_sandwich   sándwich en triángulo del servicio a cuartos (pan, jamón, lechuga, jitomate)
  hotel_mentas     caramelos de menta (redondos, remolino rojo y blanco): dan un poquito de velocidad

Uso: python3 herramientas/hotel_comida.py
"""
import math
import os

from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'coleccionista', 'textures', 'item')
N = 16


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def lienzo():
    return Image.new('RGBA', (N, N), (0, 0, 0, 0))


def contorno(im, color='#1c1410'):
    """Una orilla oscura de un pixel alrededor de lo dibujado (como los objetos de Minecraft)."""
    px = im.load()
    c = hexc(color)
    marcar = []
    for y in range(N):
        for x in range(N):
            if px[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < N and 0 <= yy < N and px[xx, yy][3] > 0 and px[xx, yy][:3] != c[:3]:
                        marcar.append((x, y))
                        break
    for x, y in marcar:
        px[x, y] = c


def dibujo(filas, paleta):
    """Un dibujo a mano: cada letra de las filas es un color de la paleta ('.' transparente)."""
    im = lienzo()
    px = im.load()
    for y, fila in enumerate(filas):
        for x, ch in enumerate(fila):
            if ch != '.':
                px[x, y] = hexc(*paleta[ch]) if isinstance(paleta[ch], tuple) else hexc(paleta[ch])
    return im


def galletas():
    # tres galletas saladas cuadradas una sobre otra (con sus hoyitos), amarradas con la banda roja del hotel
    filas = [
        '................',
        '................',
        '....oooooooo....',
        '...oGgGgGgGgo...',
        '...oghgggghgo...',
        '...oGgGgGgGgo...',
        '..ooooooooooo...',
        '..oGgGRRRgGgGo..',
        '..oghgRWRgghgo..',
        '..oGgGRRRgGgGo..',
        '.oooooRRRooooo..',
        '.oGgGgRRRgGgGo..',
        '.oghggRRRghggo..',
        '.oGgGgGgGgGgGo..',
        '.oooooooooooooo.',
        '................',
    ]
    return dibujo(filas, {'o': '#5a3a1a', 'G': '#d9ac5e', 'g': '#c8964a', 'h': '#8a5e2a', 'R': '#c8242a', 'W': '#f2e6c8'})


def chocolate():
    # la barra parada, abierta arriba: los cuadritos de chocolate, el papel plateado y la envoltura vino con la franja dorada
    filas = [
        '................',
        '.....ooooooo....',
        '....oCcCoCcCo...',
        '....occcoccco...',
        '....ooooooooo...',
        '....oCcCoCcCo...',
        '....occcoccco...',
        '....ossssssso...',
        '....oSsSsSsSo...',
        '....oVVVVVVVo...',
        '....oVvVVVvVo...',
        '....oYYYYYYYo...',
        '....oVVVVVVVo...',
        '....oVvVVVvVo...',
        '....oVVVVVVVo...',
        '.....ooooooo....',
    ]
    return dibujo(filas, {'o': '#24120a', 'C': '#7a4424', 'c': '#5a3018', 's': '#c8ccd2', 'S': '#eef2f6', 'V': '#8a1e30', 'v': '#6a1424',
                          'Y': '#e2b450'})


def sandwich():
    im = lienzo()
    px = im.load()
    # un triángulo de pan visto de lado: la corteza, la miga y el relleno en capas
    for y in range(3, 14):
        ancho = int((y - 3) * 1.15) + 1
        x0 = 8 - ancho // 2
        for x in range(max(1, x0 - 1), min(15, x0 + ancho + 1)):
            px[x, y] = hexc('#efd9a8')
    for y in range(3, 14):
        ancho = int((y - 3) * 1.15) + 1
        x0 = 8 - ancho // 2
        for x in (max(1, x0 - 1), min(14, x0 + ancho)):
            px[x, y] = hexc('#b8803e')
    for x in range(1, 15):
        if px[x, 13][3]:
            px[x, 13] = hexc('#b8803e')
    # el relleno: lechuga, jamón y jitomate (rayas que asoman por los lados)
    for y, col in ((8, '#6aa83a'), (9, '#e48a8a'), (10, '#c8323a')):
        for x in range(1, 15):
            if px[x, y][3]:
                px[x, y] = hexc(col)
        for x in (0, 15):
            pass
    for x, y in ((3, 8), (12, 9), (2, 10)):
        px[x, y] = hexc('#6aa83a')
    contorno(im)
    return im


def mentas():
    # un caramelo de menta con su remolino rojo y blanco y la envoltura de celofán torcida a los dos lados
    filas = [
        '................',
        '................',
        '................',
        '.......oooo.....',
        '.....ooRWWRoo...',
        '.oo.oWRRWWRRWo.oo',
        '.oCooRWWRRWWRooCo',
        '.oCCoRWWRWWRWoCCo',
        '.oCCoWRRWRRWRoCCo',
        '.oCooWRRWWRRWooCo',
        '.oo.oRWWRRWWRo.oo',
        '.....ooWRRWoo...',
        '.......oooo.....',
        '................',
        '................',
        '................',
    ]
    filas = [f[:16] for f in filas]
    return dibujo(filas, {'o': '#3a1418', 'R': '#d8242e', 'W': '#f6f2ee', 'C': ('#dceef4', 200)})


def main():
    os.makedirs(SALIDA, exist_ok=True)
    for nombre, f in (('hotel_galletas', galletas), ('hotel_chocolate', chocolate), ('hotel_sandwich', sandwich), ('hotel_mentas', mentas)):
        f().save(os.path.join(SALIDA, nombre + '.png'))
        print(nombre)


if __name__ == '__main__':
    main()
