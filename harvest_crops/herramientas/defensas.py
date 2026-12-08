#!/usr/bin/env python3
"""Las defensas de la granja: modelo (geo/defensa/N.geo.json, lo dibuja DefensaRenderer), textura (textures/block/N.png), el modelo
del bloque (vacío, solo partículas) y el del objeto (cajas sacadas del mismo modelo, para el inventario), y su blockstate.

- espantapajaros: poste, camisa de cuadros rellena de paja, cabeza de calabaza tallada, sombrero de paja y paja que se sale.
- torreta_resortera: trípode de madera, plataforma que gira, horqueta grande con liga y cubeta de piedras.
- torreta_ballesta: base de piedra, balista de madera con arco de acero y virote cargado.
- torreta_ametralladora: trípode de metal, cajón, camisa con aletas, caja de balas y escudo.
- mortero_papas: anillo de costales de arena, tubo gordo inclinado y canasta de papas.
Huesos: base (quieta), cabeza (gira hacia la plaga), canon (sube y baja), fogonazo (brilla al disparar). El espantapájaros: cuerpo.

Uso: python3 harvest_crops/herramientas/defensas.py"""
import copy
import json
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
sys.path.insert(0, AQUI)
from geo import Creature  # noqa: E402
import materiales as m  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
PAJA, PAJA_OSC = (226, 196, 108), (184, 150, 70)
CALABAZA, CALABAZA_OSC = (226, 128, 30), (180, 92, 18)
PIEDRA, PIEDRA_OSC = (128, 128, 128), (96, 96, 96)
COSTAL, COSTAL_OSC = (176, 150, 104), (140, 116, 76)


def paja(face, x, y, w, h):
    c = PAJA if (x * 3 + y) % 4 else PAJA_OSC
    return c if (x + y * 7) % 11 else (240, 220, 140)


def calabaza(face, x, y, w, h):
    if face == 'front':
        # ojos triangulares y boca con dientes (brillan un poco: hueso aparte)
        if y in (2, 3) and x in (1, 2, w - 3, w - 2):
            return (40, 20, 6)
        if y == 5 and 1 <= x <= w - 2 and x % 2 == 1:
            return (40, 20, 6)
        if y == 6 and 2 <= x <= w - 3:
            return (40, 20, 6)
    if face == 'top' and x == w // 2 and y == h // 2:
        return (90, 120, 40)
    return CALABAZA if (x % 3) else CALABAZA_OSC


def sombrero(face, x, y, w, h):
    c = (206, 172, 90) if (x + y) % 3 else (170, 138, 64)
    if face in ('front', 'back', 'right', 'left') and y == h - 1:
        return (150, 40, 36)     # cinta roja
    return c


def piedra(face, x, y, w, h):
    c = PIEDRA if (x * 5 + y * 3) % 7 else PIEDRA_OSC
    return c if (x + y) % 5 else (150, 150, 150)


def costal(face, x, y, w, h):
    c = COSTAL if (x + y) % 3 else COSTAL_OSC
    if face in ('front', 'back', 'right', 'left') and y == 0:
        return COSTAL_OSC
    return c


class Defensa:
    def __init__(self, nombre, tw=128, th=128):
        self.nombre = nombre
        self.c = Creature(f'geometry.harvest_crops.{nombre}', tw, th, seed=sum(map(ord, nombre)))

    def hueso(self, n, piv, padre=None):
        self.c.bone(n, piv, padre)

    def caja(self, h, o, s, p, rot=None, piv=None):
        self.c.part(h, o, s, p, rotation=rot, pivot=piv)

    def tubo(self, h, cx, cy, z0, largo, d, p, hueca=False):
        pp = m.boca(p) if hueca else p
        self.caja(h, [cx - d / 2, cy - d * 0.35, z0], [d, d * 0.7, largo], pp)
        self.caja(h, [cx - d * 0.35, cy - d / 2, z0 + 0.02], [d * 0.7, d, largo - 0.04], pp)

    def fogonazo(self, padre, p, tam=1.0):
        x, y, z = p
        self.c.bone('fogonazo', [x, y, z], padre)
        L = 4 * tam
        self.caja('fogonazo', [x - 0.05, y - 2 * tam, z - L], [0.1, 4 * tam, L], m.fogonazo)
        self.caja('fogonazo', [x - 2 * tam, y - 0.05, z - L], [4 * tam, 0.1, L], m.fogonazo)
        self.caja('fogonazo', [x - 1.4 * tam, y - 1.4 * tam, z - 0.5], [2.8 * tam, 2.8 * tam, 0.4], m.fogonazo)
        self.c.glow('fogonazo')

    def guardar(self):
        geo = os.path.join(A, 'geo', 'defensa', self.nombre + '.geo.json')
        png = os.path.join(A, 'textures', 'block', self.nombre + '.png')
        try:
            self.c.build(geo, png)
        except ValueError:
            self.c.tw = self.c.m.tw = self.c.tw * 2
            self.c.build(geo, png)
        self.modelos()

    def modelos(self):
        """Bloque: vacío (lo dibuja el renderizador). Objeto: las cajas sin girar del modelo, con su textura."""
        tex = f'harvest_crops:block/{self.nombre}'
        mb = os.path.join(A, 'models', 'block')
        os.makedirs(mb, exist_ok=True)
        with open(os.path.join(mb, self.nombre + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'textures': {'particle': tex}}, fh, indent=1)
        tw, th = self.c.tw, self.c.th
        els = []
        for b in self.c.m.bones:
            if b['name'] == 'fogonazo':
                continue
            for cu in b.get('cubes', []):
                if cu.get('rotation'):
                    continue
                o, s = cu['origin'], cu['size']
                if min(s) <= 0.05:
                    continue
                desde = [8 + o[0], o[1], 8 + o[2]]
                hasta = [8 + o[0] + s[0], o[1] + s[1], 8 + o[2] + s[2]]
                uv = cu['uv']
                caras = {}
                if isinstance(uv, list):
                    u, v = uv
                    w, h, d = [int(-(-x // 1)) for x in s]
                    reg = {'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d), 'east': (u, v + d, d, h), 'north': (u + d, v + d, w, h),
                           'west': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h)}
                else:
                    reg = {k: (vv['uv'][0], vv['uv'][1], vv['uv_size'][0], vv['uv_size'][1]) for k, vv in uv.items()}
                for k, (x0, y0, ww, hh) in reg.items():
                    caras[k] = {'texture': '#t', 'uv': [round(x0 * 16 / tw, 3), round(y0 * 16 / th, 3), round((x0 + ww) * 16 / tw, 3),
                                                       round((y0 + hh) * 16 / th, 3)]}
                # Minecraft limita los modelos a -16..32
                if min(desde + hasta) < -16 or max(desde + hasta) > 32:
                    continue
                els.append({'from': [round(x, 3) for x in desde], 'to': [round(x, 3) for x in hasta], 'faces': caras})
        mi = os.path.join(A, 'models', 'item')
        os.makedirs(mi, exist_ok=True)
        alto = max([e['to'][1] for e in els] + [16])
        esc = round(min(0.62, 0.62 * 18 / alto), 3)
        with open(os.path.join(mi, self.nombre + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'parent': 'minecraft:block/block', 'textures': {'t': tex, 'particle': tex}, 'elements': els,
                       'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -1.5 if alto > 20 else 0, 0], 'scale': [esc] * 3},
                                   'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.3] * 3},
                                   'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5] * 3},
                                   'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.3] * 3},
                                   'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.35] * 3}}},
                      fh, indent=1)
        bs = os.path.join(A, 'blockstates')
        os.makedirs(bs, exist_ok=True)
        with open(os.path.join(bs, self.nombre + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'variants': {'': {'model': f'harvest_crops:block/{self.nombre}'}}}, fh, indent=1)


def espantapajaros():
    d = Defensa('espantapajaros')
    d.hueso('base', [0, 0, 0])
    d.caja('base', [-0.8, 0, -0.8], [1.6, 14, 1.6], m.roble)                             # poste
    d.hueso('cuerpo', [0, 12, 0], 'base')
    d.caja('cuerpo', [-0.7, 12, -0.7], [1.4, 10, 1.4], m.roble)
    d.caja('cuerpo', [-9, 17.6, -0.7], [18, 1.4, 1.4], m.roble)                         # travesaño de los brazos
    d.caja('cuerpo', [-3.6, 11, -2.2], [7.2, 8.6, 4.4], m.franela)                      # camisa rellena
    d.caja('cuerpo', [-8.6, 17, -1.6], [5.2, 2.6, 3.2], m.franela)                      # mangas
    d.caja('cuerpo', [3.4, 17, -1.6], [5.2, 2.6, 3.2], m.franela)
    for s in (-1, 1):
        d.caja('cuerpo', [s * 9.6 - 0.9, 16.4, -1.0], [1.8, 3.6, 2.0], paja)            # paja de las manos
    d.caja('cuerpo', [-3.0, 9.4, -1.8], [6.0, 1.8, 3.6], paja)                          # paja de abajo
    d.caja('cuerpo', [-3.8, 10.6, -2.4], [7.6, 1.0, 4.8], m.metal(m.CUERO, m.CUERO_OSC, m.CUERO_CLARO))   # cinturón (cuerda)
    d.hueso('cabeza', [0, 20, 0], 'cuerpo')
    d.caja('cabeza', [-3.2, 19.8, -3.2], [6.4, 6.4, 6.4], calabaza)                     # cabeza de calabaza
    d.caja('cabeza', [-0.5, 26.2, -0.5], [1, 1.2, 1], m.liso((90, 120, 40)))            # tallo
    d.caja('cabeza', [-5.6, 25.4, -5.6], [11.2, 0.8, 11.2], sombrero)                   # ala del sombrero
    d.caja('cabeza', [-3.4, 26.2, -3.4], [6.8, 3.4, 6.8], sombrero)                     # copa
    d.guardar()


def resortera():
    d = Defensa('torreta_resortera')
    d.hueso('base', [0, 0, 0])
    for k, (x, z) in enumerate(((-4, 3), (4, 3), (0, -4.5))):
        d.caja('base', [x - 0.7, 0, z - 0.7], [1.4, 7.6, 1.4], m.roble, rot=[(-1 if z > 0 else 1) * 12, 0, x * 3], piv=[x, 7, z])
    d.caja('base', [-3.2, 6.6, -3.2], [6.4, 1.4, 6.4], m.roble)                         # mesa
    d.hueso('cabeza', [0, 8, 0], 'base')
    d.caja('cabeza', [-3.6, 8, -3.6], [7.2, 1.0, 7.2], m.nogal)                         # plataforma que gira
    d.caja('cabeza', [2.0, 9, 0.8], [2.4, 2.4, 2.4], m.metal((120, 120, 128), (80, 80, 88), (160, 160, 170)))   # cubeta de piedras
    d.caja('cabeza', [2.3, 11.2, 1.1], [1.8, 0.4, 1.8], piedra)
    d.hueso('canon', [0, 10, 0], 'cabeza')
    d.caja('canon', [-0.8, 9, -0.8], [1.6, 4, 1.6], m.roble)
    d.caja('canon', [-0.7, 12.6, -0.8], [1.4, 4.6, 1.6], m.roble, rot=[0, 0, 26], piv=[0, 12.8, 0])
    d.caja('canon', [-0.7, 12.6, -0.8], [1.4, 4.6, 1.6], m.roble, rot=[0, 0, -26], piv=[0, 12.8, 0])
    for s in (-1, 1):
        d.caja('canon', [s * 2.2 - 0.7, 16.6, -1.2], [1.4, 1.0, 2.4], m.liso(m.GOMA))
        d.caja('canon', [s * 1.9 - 0.25, 16.8, -0.2], [0.5, 0.5, 5.6], m.liso(m.GOMA))  # la liga estirada hacia atrás
    d.caja('canon', [-2.3, 16.4, 5.2], [4.6, 1.4, 1.2], m.metal(m.CUERO, m.CUERO_OSC, m.CUERO_CLARO))
    d.caja('canon', [-0.6, 16.6, 5.0], [1.2, 1.2, 1.2], piedra)
    d.guardar()


def ballesta():
    d = Defensa('torreta_ballesta')
    d.hueso('base', [0, 0, 0])
    d.caja('base', [-5, 0, -5], [10, 3, 10], piedra)
    d.caja('base', [-1.4, 3, -1.4], [2.8, 4.6, 2.8], m.roble)
    d.hueso('cabeza', [0, 7.6, 0], 'base')
    d.caja('cabeza', [-3, 7.6, -3], [6, 1.2, 6], m.nogal)
    d.caja('cabeza', [-2.6, 8.8, -1.0], [1.0, 3.6, 2.0], m.nogal)                       # horquillas
    d.caja('cabeza', [1.6, 8.8, -1.0], [1.0, 3.6, 2.0], m.nogal)
    d.hueso('canon', [0, 11.2, 0], 'cabeza')
    d.caja('canon', [-1.0, 10.4, -7], [2.0, 1.6, 14], m.nogal)                          # cureña
    d.caja('canon', [-7.5, 10.8, -7.2], [15, 1.0, 1.2], m.acero)                        # arco de acero
    # la cuerda: de cada punta del arco hasta la nuez de atrás (donde descansa el virote)
    d.caja('canon', [-7.55, 10.95, -6.6], [0.3, 0.3, 9.3], m.liso(m.CUERDA), rot=[0, 52.9, 0], piv=[-7.4, 11.1, -6.6])
    d.caja('canon', [7.25, 10.95, -6.6], [0.3, 0.3, 9.3], m.liso(m.CUERDA), rot=[0, -52.9, 0], piv=[7.4, 11.1, -6.6])
    d.caja('canon', [-0.3, 12.0, -12], [0.6, 0.6, 12], m.roble)                         # virote
    d.caja('canon', [-0.6, 11.7, -13.4], [1.2, 1.2, 1.6], m.acero)
    d.caja('canon', [-1.2, 9.8, 5.0], [2.4, 2.4, 1.4], m.acero)                         # manivela
    d.guardar()


def ametralladora():
    d = Defensa('torreta_ametralladora')
    d.hueso('base', [0, 0, 0])
    # el nido: una tarima de madera con costales alrededor (como el mortero) y una caja de balas
    d.caja('base', [-6.5, 0, -6.5], [13, 1.4, 13], m.roble)
    for k in range(7):
        import math
        a = math.pi * (0.15 + k * 0.7 / 6)                    # de un lado al otro por enfrente (-z)
        x, z = math.cos(a) * 6.6, -math.sin(a) * 6.6
        d.caja('base', [x - 2, 1.4, z - 1.3], [4, 2.6, 2.6], costal, rot=[0, math.degrees(a) - 90, 0], piv=[x, 1.4, z])
    d.caja('base', [3.2, 1.4, 2.6], [3.4, 2.6, 2.4], m.oliva)                             # caja de balas
    d.caja('base', [3.6, 4.0, 2.9], [2.6, 0.4, 1.8], m.estriado(m.laton, 1))
    # el tripié bien parado, con sus patas en la tarima
    for x, z in ((-3.4, 2.8), (3.4, 2.8), (0, -3.8)):
        d.caja('base', [x - 0.5, 1.4, z - 0.5], [1, 6.4, 1], m.negro, rot=[(-1 if z > 0 else 1) * 12, 0, x * 3.2], piv=[x, 7.6, z])
        d.caja('base', [x - 0.9, 1.4, z - 0.9], [1.8, 0.6, 1.8], m.negro)                # pies
    d.caja('base', [-1.3, 6.8, -1.3], [2.6, 2.6, 2.6], m.negro)
    d.hueso('cabeza', [0, 9.4, 0], 'base')
    d.caja('cabeza', [-1.6, 9.4, -1.6], [3.2, 1.2, 3.2], m.negro)
    d.hueso('canon', [0, 12.0, 0], 'cabeza')
    d.caja('canon', [-1.8, 10.6, -3.0], [3.6, 3.4, 7.0], m.metal((54, 58, 50), (30, 32, 28), (90, 96, 84)))   # cajón
    d.tubo('canon', 0, 12.3, -14, 11, 2.6, m.estriado(m.negro, 2))                     # camisa
    d.tubo('canon', 0, 12.3, -15.6, 1.8, 1.4, m.negro, hueca=True)
    d.caja('canon', [-4.6, 10.0, -2.6], [2.8, 3.0, 4.0], m.oliva)                        # caja de balas puesta
    d.caja('canon', [-1.9, 11.8, -1.8], [0.4, 1.0, 2.0], m.estriado(m.laton, 1))
    d.caja('canon', [-4.4, 9.4, -6.8], [8.8, 6.4, 0.6], m.oliva)                         # escudo
    d.caja('canon', [-0.5, 14.0, 2.0], [1.0, 0.8, 3.0], m.negro)                         # asas de atrás
    d.fogonazo('canon', (0, 12.3, -15.8), 1.1)
    d.guardar()


def mortero():
    d = Defensa('mortero_papas')
    d.hueso('base', [0, 0, 0])
    for k in range(8):
        import math
        a = k * math.pi / 4
        x, z = math.cos(a) * 5.4, math.sin(a) * 5.4
        d.caja('base', [x - 2, 0, z - 1.4], [4, 2.6, 2.8], costal, rot=[0, -math.degrees(a), 0], piv=[x, 0, z])
    d.caja('base', [-2.4, 0, -2.4], [4.8, 2, 4.8], piedra)
    d.caja('base', [4.0, 2.6, -1.6], [3.0, 2.4, 3.0], m.liso(m.ROBLE, top=m.PAPA))       # canasta de papas
    d.hueso('cabeza', [0, 2, 0], 'base')
    d.caja('cabeza', [-1.6, 2, -1.6], [3.2, 1.6, 3.2], m.acero)
    d.hueso('canon', [0, 4.6, 0], 'cabeza')
    d.tubo('canon', 0, 4.6, -6, 12, 4.0, m.oliva, hueca=True)                           # tubo gordo
    d.caja('canon', [-2.3, 2.4, 4.6], [4.6, 4.4, 1.4], m.liso(m.OLIVA_OSC))              # tapa de atrás
    d.caja('canon', [-1.0, 6.6, -1.0], [2.0, 0.8, 2.0], m.laton)                        # mira
    d.fogonazo('canon', (0, 4.6, -6.2), 1.3)
    d.guardar()


if __name__ == '__main__':
    espantapajaros()
    resortera()
    ballesta()
    ametralladora()
    mortero()
    print('defensas listas')
