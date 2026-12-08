#!/usr/bin/env python3
"""Los proyectiles en 3D (nada de imágenes planas): piedra de la resortera, flecha, virote de ballesta, papa, granada de 40 mm, cohete
y la bala de la torreta (con su raya de trazadora que brilla). Miran a -z (hacia donde vuelan).

Uso: python3 harvest_crops/herramientas/proyectiles.py"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
sys.path.insert(0, AQUI)
from geo import Creature  # noqa: E402
import materiales as m  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')


def guardar(c, nombre):
    c.build(os.path.join(A, 'geo', 'proyectil', nombre + '.geo.json'), os.path.join(A, 'textures', 'entity', 'proyectil', nombre + '.png'))
    print('ok', nombre)


def ruido(base, var=18, seed=0):
    def f(face, x, y, w, h):
        k = ((x * 73 + y * 37 + seed * 11) % 7) / 6.0
        return m.lum(base, 0.86 + 0.28 * k) if (x * 5 + y * 3 + seed) % 4 else m.lum(base, 0.8)
    return f


def piedra():
    c = Creature('geometry.harvest_crops.piedra', 32, 32, 7)
    c.bone('p', [0, 0, 0])
    gris, gris2 = (128, 126, 120), (100, 98, 94)
    c.part('p', [-1.2, -1.0, -1.1], [2.4, 2.0, 2.2], ruido(gris, seed=1))
    c.part('p', [-0.9, -1.3, -0.8], [1.8, 2.6, 1.6], ruido(gris2, seed=2))
    c.part('p', [-1.4, -0.7, -0.6], [2.8, 1.4, 1.4], ruido(gris, seed=3))
    guardar(c, 'piedra')


def plumas(color):
    def f(face, x, y, w, h):
        return color if (x + y) % 3 else m.lum(color, 0.8)
    return f


def flecha(nombre='flecha', largo=14.0, grosor=0.55, punta=(170, 172, 178), pluma=((236, 232, 220), (178, 38, 34)), corto=False):
    c = Creature('geometry.harvest_crops.' + nombre, 64, 32, 3)
    c.bone('f', [0, 0, 0])
    z0 = -largo / 2
    # el asta de madera
    c.part('f', [-grosor / 2, -grosor / 2, z0 + 2], [grosor, grosor, largo - 2], m.roble)
    # la punta de hierro (dos cajas: más ancha atrás)
    c.part('f', [-0.9, -0.9, z0 + 0.8], [1.8, 1.8, 1.6], m.metal(punta, m.lum(punta, 0.6), m.lum(punta, 1.25)))
    c.part('f', [-0.45, -0.45, z0], [0.9, 0.9, 1.0], m.metal(punta, m.lum(punta, 0.6), m.lum(punta, 1.3)))
    # las plumas (dos aletas cruzadas)
    lp = 2.4 if corto else 3.4
    zp = largo / 2 - lp - 0.3
    c.part('f', [-0.05, -1.4, zp], [0.1, 2.8, lp], plumas(pluma[0]))
    c.part('f', [-1.4, -0.05, zp], [2.8, 0.1, lp], plumas(pluma[1]))
    guardar(c, nombre)


def papa():
    c = Creature('geometry.harvest_crops.papa', 32, 32, 9)
    c.bone('p', [0, 0, 0])

    def piel(face, x, y, w, h):
        if (x * 7 + y * 5) % 11 == 0:
            return m.PAPA_OSC             # ojitos de la papa
        return m.PAPA if (x + y) % 3 else m.lum(m.PAPA, 0.92)
    c.part('p', [-1.6, -1.4, -2.2], [3.2, 2.8, 4.4], piel)
    c.part('p', [-1.9, -1.0, -1.6], [3.8, 2.0, 3.2], piel)
    c.part('p', [-1.2, -1.7, -1.4], [2.4, 3.4, 2.8], piel)
    guardar(c, 'papa')


def granada():
    c = Creature('geometry.harvest_crops.granada', 32, 32, 5)
    c.bone('g', [0, 0, 0])
    c.part('g', [-1.3, -1.3, -2.0], [2.6, 2.6, 3.0], m.oliva)
    c.part('g', [-0.9, -0.9, -2.6], [1.8, 1.8, 0.8], m.oliva)                              # la nariz redondeada
    c.part('g', [-1.35, -1.35, -0.3], [2.7, 2.7, 0.5], m.liso((220, 190, 60)))             # la franja amarilla
    c.part('g', [-1.4, -1.4, 1.0], [2.8, 2.8, 1.2], m.laton)                               # el casquillo de latón
    guardar(c, 'granada')


def cohete():
    c = Creature('geometry.harvest_crops.cohete', 64, 64, 4)
    c.bone('c', [0, 0, 0])
    c.part('c', [-1.3, -1.3, -4.0], [2.6, 2.6, 10.0], m.oliva)                             # el cuerpo
    c.part('c', [-1.5, -1.5, -6.5], [3.0, 3.0, 2.6], m.rojo)                               # la ojiva
    c.part('c', [-1.0, -1.0, -8.0], [2.0, 2.0, 1.6], m.rojo)
    c.part('c', [-0.5, -0.5, -8.8], [1.0, 1.0, 0.8], m.acero)                              # la espoleta
    c.part('c', [-1.35, -1.35, -2.6], [2.7, 2.7, 0.6], m.liso((220, 190, 60)))             # franja
    for (ox, oy, sx, sy) in ((-0.05, 1.3, 0.1, 1.6), (-0.05, -2.9, 0.1, 1.6), (1.3, -0.05, 1.6, 0.1), (-2.9, -0.05, 1.6, 0.1)):
        c.part('c', [ox, oy, 3.4], [sx, sy, 2.6], m.oliva)                                  # aletas
    c.bone('fuego', [0, 0, 6])
    c.part('fuego', [-0.9, -0.9, 6.0], [1.8, 1.8, 2.5], m.fogonazo)                        # la tobera que brilla
    c.glow('fuego')
    guardar(c, 'cohete')


def bala():
    c = Creature('geometry.harvest_crops.bala', 32, 32, 2)
    c.bone('b', [0, 0, 0])
    c.part('b', [-0.4, -0.4, -1.6], [0.8, 0.8, 1.6], m.laton)
    c.part('b', [-0.25, -0.25, -2.0], [0.5, 0.5, 0.4], m.cobre)
    c.bone('raya', [0, 0, 0])
    c.part('raya', [-0.3, -0.3, 0.0], [0.6, 0.6, 7.0], m.liso((255, 200, 90)))             # la trazadora
    c.glow('raya')
    guardar(c, 'bala')


if __name__ == '__main__':
    piedra()
    flecha()
    flecha('virote', 10.0, 0.8, (60, 62, 72), ((196, 164, 72), (150, 112, 40)), True)
    papa()
    granada()
    cohete()
    bala()
