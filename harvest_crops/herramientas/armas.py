#!/usr/bin/env python3
"""Las 15 armas de Harvest Crops Axelis: modelo 3D (geo/arma/N.geo.json), el mismo con guantes de trabajo y manga de franela para la
primera persona (geo/arma/N_mano.geo.json), su textura (textures/arma/N.png) y los modelos del objeto para 1.20.1 (models/item/N.json)
y 26.x (items/N.json con su base models/item/N_base.json).

Todas miran a -z (la boca), centradas en x = 0, con la empuñadura cerca de y = 0. Huesos que mueve el Core (ArmaRenderer):
corredera, martillo, tambor, bomba, cerrojo, palanca, cargador, canones, cuerda, municion, mano_izq, mano_der y fogonazo.

Uso: python3 harvest_crops/herramientas/armas.py [nombre]"""
import copy
import json
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
sys.path.insert(0, AQUI)
from geo import Creature  # noqa: E402
import materiales as m  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
MANOS = ('mano_der', 'mano_izq', 'fogonazo')


class Arma:
    def __init__(self, nombre, tw=128, th=128):
        self.nombre = nombre
        self.c = Creature(f'geometry.harvest_crops.{nombre}', tw, th, seed=sum(map(ord, nombre)))
        self.c.bone('arma', [0, 0, 0])
        self.agarre = (0, 2, 0)     # dónde la agarra la mano derecha (para el display de tercera persona)

    def hueso(self, nombre, pivote, padre='arma', rot=None):
        self.c.bone(nombre, pivote, padre, rot)

    def caja(self, hueso, o, s, pintar, rot=None, piv=None):
        return self.c.part(hueso, o, s, pintar, rotation=rot, pivot=piv)

    def tubo(self, hueso, cx, cy, z0, largo, d, pintar, hueca=False):
        """Un tubo "redondo" (sección octagonal: dos cajas cruzadas). z0 = la punta de adelante."""
        p = m.boca(pintar) if hueca else pintar
        k = 0.7
        self.caja(hueso, [cx - d / 2, cy - d * k / 2, z0], [d, d * k, largo], p)
        self.caja(hueso, [cx - d * k / 2, cy - d / 2, z0 + 0.02], [d * k, d, largo - 0.04], p)

    def anillo(self, hueso, cx, cy, z, d, ancho, pintar):
        self.tubo(hueso, cx, cy, z, ancho, d, pintar)

    def mano(self, nombre, padre, p, rot=(-30, 0, 0), der=True, abierta=False):
        """Guante de trabajo (con el pulgar del lado de adentro), puño tejido y manga de franela hacia atrás."""
        x, y, z = p
        self.c.bone(nombre, [x, y, z], padre)
        s = 1 if der else -1
        self.caja(nombre, [x - 1.5, y - 1.4, z - 1.5], [3.0, 2.8, 3.0], m.guante)
        if not abierta:
            self.caja(nombre, [x - 1.6, y - 1.2, z - 2.3], [3.2, 2.4, 1.0], m.dedos)                 # dedos que rodean
            self.caja(nombre, [x - 1.9 * s - 0.4, y + 0.5, z - 2.0], [0.8, 0.8, 2.2], m.guante)     # pulgar
        else:
            self.caja(nombre, [x - 1.4, y + 0.6, z - 3.4], [2.8, 0.8, 2.2], m.dedos)                 # dedos extendidos
        # la manga corta y bajando (si llega hasta la cámara tapa la vista al apuntar)
        rot = list(rot)
        rot[0] -= 12
        self.caja(nombre, [x - 1.6, y - 1.6, z + 1.3], [3.2, 3.2, 1.4], m.puno, rot=rot, piv=[x, y, z])
        self.caja(nombre, [x - 1.8, y - 1.8, z + 2.6], [3.6, 3.6, 5], m.franela, rot=rot, piv=[x, y, z])

    def fogonazo(self, p, tam=1.0):
        x, y, z = p
        self.c.bone('fogonazo', [x, y, z], 'arma')
        L = 4.5 * tam
        self.caja('fogonazo', [x - 0.05, y - 2.4 * tam, z - L], [0.1, 4.8 * tam, L], m.fogonazo)
        self.caja('fogonazo', [x - 2.4 * tam, y - 0.05, z - L], [4.8 * tam, 0.1, L], m.fogonazo)
        self.caja('fogonazo', [x - 1.6 * tam, y - 1.6 * tam, z - 0.6], [3.2 * tam, 3.2 * tam, 0.4], m.fogonazo)
        self.c.glow('fogonazo')

    # ------------------------------------------------------------------ guardar
    def guardar(self):
        c = self.c
        geo_mano = os.path.join(A, 'geo', 'arma', self.nombre + '_mano.geo.json')
        geo = os.path.join(A, 'geo', 'arma', self.nombre + '.geo.json')
        png = os.path.join(A, 'textures', 'arma', self.nombre + '.png')
        try:
            c.build(geo_mano, png)
        except ValueError:
            # no cabe la textura: más grande
            c.tw, c.th = c.tw * 2, c.th
            c.m.tw, c.m.th = c.tw, c.th
            try:
                c.build(geo_mano, png)
            except ValueError:
                c.th = c.th * 2
                c.m.th = c.th
                c.build(geo_mano, png)
        # el 3D sin manos ni fogonazo
        j = copy.deepcopy(c.m.json())
        g = j['minecraft:geometry'][0]
        quitar = set(MANOS)
        cambio = True
        while cambio:
            cambio = False
            for b in g['bones']:
                if b.get('parent') in quitar and b['name'] not in quitar:
                    quitar.add(b['name'])
                    cambio = True
        g['bones'] = [b for b in g['bones'] if b['name'] not in quitar]
        if 'axelis_glow' in g:
            g['axelis_glow'] = [n for n in g['axelis_glow'] if n not in quitar]
            if not g['axelis_glow']:
                del g['axelis_glow']
        with open(geo, 'w', encoding='utf-8') as fh:
            json.dump(j, fh, indent=1)
        self.modelos(g)

    def caja_total(self, g):
        lo = [1e9] * 3
        hi = [-1e9] * 3
        for b in g['bones']:
            for cu in b.get('cubes', []):
                o, s = cu['origin'], cu['size']
                for i in range(3):
                    lo[i] = min(lo[i], o[i])
                    hi[i] = max(hi[i], o[i] + s[i])
        return lo, hi

    def modelos(self, g):
        """Los "display" del objeto: en el inventario de lado (la boca a la izquierda... a la derecha), en la mano hacia adelante."""
        lo, hi = self.caja_total(g)
        largo = hi[2] - lo[2]
        alto = hi[1] - lo[1]
        ancho = hi[0] - lo[0]
        centro = [(lo[i] + hi[i]) / 2 for i in range(3)]
        # en el espacio del objeto (0..16): x = 8 + x, y = y, z = 8 + z. El centro del objeto es (8, 8, 8)
        off = (centro[0], centro[1] - 8, centro[2])

        def rot(v, rx, ry, rz):
            x, y, z = v
            # Minecraft: rotationXYZ -> primero z, luego y, luego x
            a = math.radians(rz)
            x, y = x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)
            a = math.radians(ry)
            x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
            a = math.radians(rx)
            y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
            return x, y, z

        def centrar(r, esc, extra=(0, 0, 0)):
            v = rot(off, *r)
            return [round(-v[i] * esc + extra[i], 2) for i in range(3)]

        tam = max(largo, alto * 1.25, ancho)
        gui = min(1.25, 15.0 / tam)
        r_gui = (12, -100, -8)
        suelo = min(0.6, 9.0 / tam)
        marco = min(1.0, 13.0 / tam)
        r_marco = (0, -90, 0)
        # tercera persona: la empuñadura en la mano, hacia adelante
        tp = 0.62
        ag = self.agarre
        # (calculado con la cadena de transformaciones del jugador: así la empuñadura queda dentro del puño, no encima del brazo)
        tp_t = [round(-ag[0] * tp, 2), round(-(ag[1] - 8) * tp - 2.0, 2), round(-ag[2] * tp - 0.5, 2)]
        display = {
            'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': tp_t, 'scale': [tp] * 3},
            'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': tp_t, 'scale': [tp] * 3},
            'firstperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
            'firstperson_lefthand': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
            'gui': {'rotation': list(r_gui), 'translation': centrar(r_gui, gui), 'scale': [round(gui, 3)] * 3},
            'ground': {'rotation': [0, 0, 0], 'translation': centrar((0, 0, 0), suelo, (0, 2, 0)), 'scale': [round(suelo, 3)] * 3},
            'fixed': {'rotation': list(r_marco), 'translation': centrar(r_marco, marco), 'scale': [round(marco, 3)] * 3},
            'head': {'rotation': [0, 0, 0], 'translation': [0, 10, 0], 'scale': [0.6] * 3},
        }
        mi = os.path.join(A, 'models', 'item')
        os.makedirs(mi, exist_ok=True)
        with open(os.path.join(mi, self.nombre + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'parent': 'axelis_core:item/modelo_3d', 'textures': {'particle': 'minecraft:item/iron_ingot'}, 'display': display}, fh,
                      indent=1)
        with open(os.path.join(mi, self.nombre + '_base.json'), 'w', encoding='utf-8') as fh:
            json.dump({'gui_light': 'front', 'textures': {'particle': 'minecraft:item/iron_ingot'}, 'display': display}, fh, indent=1)
        it = os.path.join(A, 'items')
        os.makedirs(it, exist_ok=True)
        with open(os.path.join(it, self.nombre + '.json'), 'w', encoding='utf-8') as fh:
            json.dump({'model': {'type': 'minecraft:special', 'base': f'harvest_crops:item/{self.nombre}_base',
                                 'model': {'type': 'axelis_core:geo', 'geo': f'harvest_crops:geo/arma/{self.nombre}.geo.json',
                                           'textura': f'harvest_crops:textures/arma/{self.nombre}.png'}}}, fh, indent=1)
        # 26.x crea solo items/N_base.json para cada modelo; no hace falta, pero que no estorbe: se pone igual
        with open(os.path.join(it, self.nombre + '_base.json'), 'w', encoding='utf-8') as fh:
            json.dump({'model': {'type': 'minecraft:model', 'model': f'harvest_crops:item/{self.nombre}_base'}}, fh, indent=1)


# ====================================================================================== las armas
def tirachinas():
    a = Arma('tirachinas', 64, 64)
    # el mango con cuero y la horqueta
    a.caja('arma', [-0.8, 0, -2.8], [1.6, 6, 1.6], m.roble)
    a.caja('arma', [-0.95, 0.8, -2.95], [1.9, 3.2, 1.9], m.estriado(m.metal(m.CUERO, m.CUERO_OSC, m.CUERO_CLARO)))
    a.caja('arma', [-0.6, 5.6, -2.7], [1.2, 4.8, 1.4], m.roble, rot=[0, 0, 28], piv=[0, 5.8, -2])
    a.caja('arma', [-0.6, 5.6, -2.7], [1.2, 4.8, 1.4], m.roble, rot=[0, 0, -28], piv=[0, 5.8, -2])
    for s in (-1, 1):
        a.caja('arma', [s * 2.25 - 0.75, 9.4, -3.6], [1.5, 1.2, 4.4], m.roble)          # puntas (amarran la liga)
        a.caja('arma', [s * 2.25 - 0.8, 9.2, -2.6], [1.6, 0.5, 1.8], m.liso(m.GOMA))     # amarre
    # liga y bolsita (se estira al tensar)
    a.hueso('cuerda', [0, 9.8, -2])
    for s in (-1, 1):
        a.caja('cuerda', [s * 2.0 - 0.3, 9.7, -5.4], [0.6, 0.5, 7.0], m.liso(m.GOMA, top=m.lum(m.GOMA, 1.2)))
    a.caja('cuerda', [-2.4, 9.3, 1.4], [4.8, 1.4, 1.4], m.metal(m.CUERO, m.CUERO_OSC, m.CUERO_CLARO))
    a.hueso('municion', [0, 9.8, 2], 'cuerda')
    a.caja('municion', [-0.7, 9.6, 1.3], [1.4, 1.4, 1.4], m.metal((128, 126, 120), (90, 88, 84), (170, 168, 160)))
    a.mano('mano_der', 'arma', (0, 2.6, -2.0), rot=(-38, 12, 0))
    # la mano que estira la liga: la manga baja hacia la izquierda (si no, al apuntar tapa la vista)
    a.mano('mano_izq', 'cuerda', (0, 10.0, 2.8), rot=(-48, 34, 0), der=False)
    a.agarre = (0, 2.5, -2)
    return a


def arco():
    a = Arma('arco', 64, 64)
    a.caja('arma', [-0.7, 4.5, -4.7], [1.4, 7, 1.4], m.nogal)                              # cuerpo
    a.caja('arma', [-0.9, 6.2, -4.9], [1.8, 3.6, 1.8], m.estriado(m.metal(m.CUERO, m.CUERO_OSC, m.CUERO_CLARO)))   # empuñadura
    a.caja('arma', [-1.4, 8.6, -4.6], [0.6, 0.6, 1.0], m.liso((220, 220, 210)))           # apoyo de la flecha
    # palas: se van hacia atrás y la punta se curva adelante (recurvo)
    a.caja('arma', [-0.6, 10.8, -4.6], [1.2, 5.0, 1.1], m.nogal, rot=[-14, 0, 0], piv=[0, 10.8, -4.0])
    a.caja('arma', [-0.6, 15.4, -3.6], [1.2, 3.6, 1.0], m.nogal, rot=[12, 0, 0], piv=[0, 15.6, -3.0])
    a.caja('arma', [-0.6, 0.2, -4.6], [1.2, 5.0, 1.1], m.nogal, rot=[14, 0, 0], piv=[0, 5.2, -4.0])
    a.caja('arma', [-0.6, -3.0, -3.6], [1.2, 3.6, 1.0], m.nogal, rot=[-12, 0, 0], piv=[0, 0.6, -3.0])
    a.caja('arma', [-0.5, 18.6, -4.4], [1.0, 1.0, 5.6], m.liso(m.lum(m.NOGAL, 0.8)))      # puntas largas (la cuerda se mete)
    a.caja('arma', [-0.5, -4.2, -4.4], [1.0, 1.0, 5.6], m.liso(m.lum(m.NOGAL, 0.8)))
    a.hueso('cuerda', [0, 8, -2.5])
    a.caja('cuerda', [-0.15, -3.8, -2.6], [0.3, 22.8, 0.3], m.liso(m.CUERDA))
    a.hueso('municion', [0, 8, -2.5], 'cuerda')
    a.caja('municion', [-1.35, 8.95, -16.5], [0.5, 0.5, 14.2], m.roble)                    # astil
    a.caja('municion', [-1.75, 8.55, -18.2], [1.3, 1.3, 1.8], m.acero)                     # punta
    a.caja('municion', [-1.15, 8.0, -3.0], [0.1, 1.5, 2.6], m.liso(m.ROJO))                # plumas
    a.caja('municion', [-2.0, 9.15, -3.0], [1.5, 0.1, 2.6], m.liso((240, 240, 236)))
    a.mano('mano_izq', 'arma', (0, 8.0, -4.0), rot=(-20, -28, 0), der=False)
    a.mano('mano_der', 'cuerda', (-0.6, 8.6, -1.6), rot=(-20, 20, 0))
    a.agarre = (0, 8, -4)
    return a


def ballesta():
    a = Arma('ballesta', 128, 64)
    a.caja('arma', [-1, 3, -10], [2, 2.2, 20], m.nogal)                                   # cureña
    a.caja('arma', [-1.2, 1.0, 4], [2.4, 4.0, 7], m.nogal, rot=[-6, 0, 0], piv=[0, 4, 4])    # culata
    a.caja('arma', [-0.9, -0.2, 0.6], [1.8, 3.4, 2.2], m.nogal, rot=[15, 0, 0], piv=[0, 3, 1.6])   # empuñadura
    a.caja('arma', [-0.5, 5.15, -10], [1.0, 0.2, 12], m.liso(m.NOGAL_OSC))                # canal del virote
    a.caja('arma', [-1.1, 2.9, -10.4], [2.2, 2.4, 1.6], m.acero)                          # cabeza de metal
    # el arco (palas de acero) y el estribo
    a.caja('arma', [-3, 3.8, -9.8], [6, 1.0, 1.2], m.acero)
    a.caja('arma', [-8.5, 3.8, -9.6], [5.6, 0.9, 1.0], m.acero, rot=[0, -12, 0], piv=[-3, 4.2, -9.2])
    a.caja('arma', [2.9, 3.8, -9.6], [5.6, 0.9, 1.0], m.acero, rot=[0, 12, 0], piv=[3, 4.2, -9.2])
    a.caja('arma', [-8.8, 3.6, -8.6], [1.0, 1.3, 4.4], m.liso(m.ACERO_OSC))               # puntas (la cuerda se mete)
    a.caja('arma', [7.8, 3.6, -8.6], [1.0, 1.3, 4.4], m.liso(m.ACERO_OSC))
    a.caja('arma', [-1.6, 1.2, -12.4], [3.2, 0.6, 0.6], m.acero)                          # estribo
    a.caja('arma', [-1.6, 1.2, -12.4], [0.6, 2.4, 0.6], m.acero)
    a.caja('arma', [1.0, 1.2, -12.4], [0.6, 2.4, 0.6], m.acero)
    a.caja('arma', [-0.3, 1.6, 2.4], [0.6, 1.4, 3.2], m.acero, rot=[10, 0, 0], piv=[0, 3, 2.4])   # palanca del disparador
    a.caja('arma', [-0.7, 5.2, -3.6], [1.4, 0.7, 1.4], m.laton)                           # nuez
    a.hueso('cuerda', [0, 4.3, -8.5])
    a.caja('cuerda', [-8.4, 4.15, -8.6], [16.8, 0.3, 0.3], m.liso(m.CUERDA))
    a.hueso('municion', [0, 5.6, -8], 'cuerda')
    a.caja('municion', [-0.3, 5.3, -18.6], [0.6, 0.6, 10.2], m.roble)
    a.caja('municion', [-0.6, 5.0, -20.0], [1.2, 1.2, 1.6], m.acero)
    a.caja('municion', [-0.05, 5.0, -9.6], [0.1, 1.4, 1.6], m.liso(m.ROJO))
    a.mano('mano_der', 'arma', (0, 1.6, 2.0), rot=(-32, 8, 0))
    a.mano('mano_izq', 'arma', (0, 2.6, -5.0), rot=(-28, -20, 0), der=False)
    a.agarre = (0, 1.6, 2.0)
    return a


def pistola():
    a = Arma('pistola', 64, 64)
    a.caja('arma', [-0.9, 3.6, -5.2], [1.8, 1.5, 9.4], m.acero)                           # armazón
    a.hueso('corredera', [0, 6, 0])
    a.caja('corredera', [-1.0, 5.0, -6.0], [2.0, 2.1, 11], m.boca(m.estriado(m.pavon, 7)))
    a.caja('corredera', [-0.2, 7.1, -5.6], [0.4, 0.5, 0.6], m.negro)                        # mira de adelante
    a.caja('corredera', [-0.6, 7.1, 3.8], [1.2, 0.5, 0.7], m.negro)                         # mira de atrás
    a.caja('corredera', [1.02, 5.6, -2.2], [0.05, 0.9, 2.6], m.liso((18, 18, 20)))          # ventana de expulsión
    a.caja('arma', [-0.4, 2.2, -2.4], [0.8, 0.5, 3.2], m.acero)                             # guardamonte
    a.caja('arma', [-0.4, 2.2, -2.6], [0.8, 1.6, 0.5], m.acero)
    a.caja('arma', [-0.2, 2.8, -1.3], [0.4, 1.1, 0.5], m.negro)                             # gatillo
    a.caja('arma', [-1.0, -0.4, 0.4], [2.0, 4.4, 3.0], m.acero, rot=[12, 0, 0], piv=[0, 4, 1.8])     # empuñadura
    a.caja('arma', [-1.15, 0.2, 0.7], [2.3, 3.4, 2.4], m.estriado(m.nogal), rot=[12, 0, 0], piv=[0, 4, 1.8])
    a.hueso('martillo', [0, 5.6, 4.6])
    a.caja('martillo', [-0.4, 5.4, 4.4], [0.8, 1.6, 0.8], m.negro)
    a.hueso('cargador', [0, 0, 1.6])
    a.caja('cargador', [-1.0, -0.9, 0.0], [2.0, 0.6, 2.8], m.negro, rot=[12, 0, 0], piv=[0, 4, 1.8])
    a.caja('cargador', [-0.75, -0.6, 0.3], [1.5, 4.0, 2.2], m.acero, rot=[12, 0, 0], piv=[0, 4, 1.8])
    a.mano('mano_der', 'arma', (0, 2.2, 2.1), rot=(-36, 10, 0))
    a.mano('mano_izq', 'arma', (-1.4, 1.2, 1.4), rot=(-30, -26, 0), der=False)
    a.fogonazo((0, 6.0, -6.2), 0.8)
    a.agarre = (0, 2.2, 2.1)
    return a


def revolver():
    a = Arma('revolver', 64, 64)
    a.tubo('arma', 0, 5.7, -11.5, 8.4, 1.4, m.pavon, hueca=True)                           # cañón
    a.caja('arma', [-0.4, 6.35, -11.5], [0.8, 0.5, 8.4], m.pavon)                           # costilla
    a.caja('arma', [-0.2, 6.85, -11.2], [0.4, 0.6, 0.8], m.negro)                           # mira
    a.caja('arma', [-0.4, 4.5, -8.6], [0.8, 0.6, 5.4], m.pavon)                             # varilla
    a.caja('arma', [-1.0, 3.4, -3.4], [2.0, 3.4, 5.4], m.pavon)                             # armazón
    a.caja('arma', [-0.8, 6.5, -3.6], [1.6, 0.6, 6.2], m.pavon)
    a.hueso('tambor', [0, 5.0, -1.0])

    def cilindro(face, x, y, w, h):
        if face in ('front', 'back'):
            # seis recámaras
            cx, cy = (w - 1) / 2, (h - 1) / 2
            for k in range(6):
                ang = k * math.pi / 3
                px, py = cx + math.cos(ang) * w * 0.3, cy + math.sin(ang) * h * 0.3
                if abs(x - px) < 0.6 and abs(y - py) < 0.6:
                    return (10, 10, 12) if face == 'front' else m.LATON
            return m.ACERO_CLARO
        return m.estriado(m.pavon, 2)(face, x, y, w, h)
    a.tubo('tambor', 0, 5.0, -2.9, 3.8, 3.2, cilindro)
    a.hueso('martillo', [0, 6.2, 2.4])
    a.caja('martillo', [-0.35, 6.0, 2.2], [0.7, 1.6, 1.0], m.pavon)
    a.caja('arma', [-0.4, 2.2, -2.0], [0.8, 0.5, 2.8], m.laton)                             # guardamonte de latón
    a.caja('arma', [-0.4, 2.2, -2.3], [0.8, 1.4, 0.5], m.laton)
    a.caja('arma', [-0.4, 2.2, 0.6], [0.8, 1.4, 0.5], m.laton)
    a.caja('arma', [-0.2, 2.8, -1.2], [0.4, 1.0, 0.5], m.pavon)
    a.caja('arma', [-1.1, -0.4, 1.8], [2.2, 4.2, 2.6], m.nogal, rot=[22, 0, 0], piv=[0, 3.8, 2.2])    # cacha curva
    a.caja('arma', [-1.15, -0.8, 2.6], [2.3, 0.6, 2.4], m.pavon, rot=[22, 0, 0], piv=[0, 3.8, 2.2])
    a.mano('mano_der', 'arma', (0, 2.0, 3.0), rot=(-36, 10, 0))
    a.mano('mano_izq', 'arma', (-1.4, 1.2, 2.4), rot=(-30, -26, 0), der=False)
    a.fogonazo((0, 5.7, -11.6), 0.85)
    a.agarre = (0, 2.0, 3.0)
    return a


def escopeta_doble():
    a = Arma('escopeta_doble', 128, 64)
    a.hueso('canones', [0, 4.0, -6])
    for s in (-1, 1):
        a.tubo('canones', s * 0.85, 5.3, -27, 21, 1.6, m.pavon, hueca=True)
    a.caja('canones', [-0.3, 6.1, -27], [0.6, 0.3, 21], m.pavon)                           # costilla
    a.caja('canones', [-0.2, 6.4, -26.6], [0.4, 0.4, 0.4], m.laton)                         # punto de mira
    a.caja('canones', [-1.5, 3.4, -15], [3.0, 1.6, 8.6], m.nogal)                           # guardamanos
    a.caja('arma', [-1.7, 3.3, -6.4], [3.4, 3.2, 4.6], m.metal(m.ACERO_GASTADO, m.ACERO, (206, 210, 218)))  # báscula grabada
    a.caja('arma', [-0.3, 6.5, -3.0], [0.6, 0.4, 2.0], m.acero)                             # llave de apertura
    a.hueso('martillo', [0, 6.0, -2.4])
    for s in (-1, 1):
        a.caja('martillo', [s * 0.9 - 0.3, 6.0, -2.6], [0.6, 1.3, 0.8], m.acero)
    a.caja('arma', [-0.4, 1.9, -5.2], [0.8, 0.4, 3.4], m.acero)                             # guardamonte
    a.caja('arma', [-0.2, 2.3, -4.6], [0.4, 1.2, 0.5], m.laton)                             # dos gatillos
    a.caja('arma', [-0.2, 2.3, -3.6], [0.4, 1.2, 0.5], m.laton)
    a.caja('arma', [-1.0, 2.4, -2.0], [2.0, 2.8, 5.4], m.nogal)                             # garganta
    a.caja('arma', [-1.4, 0.4, 2.6], [2.8, 4.4, 9.4], m.nogal, rot=[-8, 0, 0], piv=[0, 4, 2.6])   # culata
    a.caja('arma', [-1.45, 0.2, 11.8], [2.9, 4.8, 0.5], m.negro, rot=[-8, 0, 0], piv=[0, 4, 2.6])  # cantonera
    a.mano('mano_der', 'arma', (0, 2.6, -0.2), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 3.6, -11.5), rot=(-24, -24, 0), der=False)
    a.fogonazo((0, 5.3, -27.2), 1.2)
    a.agarre = (0, 2.6, -0.2)
    return a


def subfusil():
    a = Arma('subfusil', 128, 64)
    a.caja('arma', [-1.2, 4.0, -4.4], [2.4, 2.6, 9.2], m.pavon)                             # cajón
    a.tubo('arma', 0, 5.2, -14.4, 10.2, 1.4, m.pavon, hueca=True)
    for k in range(6):
        a.caja('arma', [-1.0, 4.4, -13.6 + k * 1.1], [2.0, 1.6, 0.5], m.acero)              # aletas
    a.caja('arma', [-0.9, 4.5, -15.6], [1.8, 1.4, 1.4], m.boca(m.acero))                   # compensador
    a.caja('arma', [-0.2, 6.6, -14.8], [0.4, 0.6, 0.6], m.negro)                            # mira
    a.caja('arma', [-0.6, 6.6, 3.4], [1.2, 0.8, 0.8], m.negro)
    a.hueso('corredera', [0, 6.8, -1])
    a.caja('corredera', [-0.4, 6.6, -1.6], [0.8, 0.7, 1.2], m.acero)                        # palanca de carga
    a.caja('arma', [-0.8, 1.0, -10.0], [1.6, 3.4, 1.8], m.estriado(m.nogal), rot=[8, 0, 0], piv=[0, 4, -9])   # empuñadura de adelante
    a.caja('arma', [-0.9, 0.4, 1.4], [1.8, 3.8, 2.2], m.nogal, rot=[15, 0, 0], piv=[0, 4, 2])
    a.caja('arma', [-0.4, 2.4, -1.2], [0.8, 0.5, 2.8], m.acero)
    a.caja('arma', [-0.2, 2.9, -0.5], [0.4, 1.1, 0.5], m.negro)
    a.caja('arma', [-1.0, 2.6, 4.6], [2.0, 3.2, 9.6], m.nogal, rot=[-6, 0, 0], piv=[0, 5, 4.6])   # culata
    a.caja('arma', [-1.05, 2.0, 13.8], [2.1, 4.0, 0.5], m.negro, rot=[-6, 0, 0], piv=[0, 5, 4.6])
    a.hueso('cargador', [0, 2, -2])
    a.caja('cargador', [-0.7, -0.6, -3.2], [1.4, 4.8, 2.2], m.acero, rot=[6, 0, 0], piv=[0, 4, -2])
    a.mano('mano_der', 'arma', (0, 2.4, 2.4), rot=(-32, 8, 0))
    a.mano('mano_izq', 'arma', (0, 2.4, -9.4), rot=(-26, -22, 0), der=False)
    a.fogonazo((0, 5.2, -15.7), 1.0)
    a.agarre = (0, 2.4, 2.4)
    return a


def escopeta_bomba():
    a = Arma('escopeta_bomba', 128, 64)
    a.tubo('arma', 0, 5.5, -27, 21.8, 1.6, m.negro, hueca=True)
    a.tubo('arma', 0, 3.9, -23, 18, 1.4, m.negro)                                           # tubo de cartuchos
    a.caja('arma', [-0.2, 6.3, -26.6], [0.4, 0.4, 0.4], m.laton)
    a.hueso('bomba', [0, 3.9, -13])
    a.caja('bomba', [-1.45, 2.7, -17], [2.9, 2.4, 7.4], m.estriado(m.nogal, 2))
    a.caja('arma', [-1.5, 3.2, -5.4], [3.0, 3.4, 6.4], m.negro)                             # cajón
    a.caja('arma', [1.51, 4.4, -4.4], [0.05, 1.2, 2.8], m.liso((14, 14, 16)))              # ventana
    a.caja('arma', [-0.4, 2.2, -2.8], [0.8, 0.5, 3.2], m.negro)
    a.caja('arma', [-0.2, 2.7, -2.0], [0.4, 1.1, 0.5], m.negro)
    a.caja('arma', [-1.2, 2.2, 0.8], [2.4, 3.2, 4.2], m.nogal)
    a.caja('arma', [-1.4, 0.4, 4.6], [2.8, 4.6, 8.4], m.nogal, rot=[-7, 0, 0], piv=[0, 4.6, 4.6])
    a.caja('arma', [-1.5, 0.2, 12.8], [3.0, 5.0, 0.8], m.liso((40, 38, 40)), rot=[-7, 0, 0], piv=[0, 4.6, 4.6])
    a.mano('mano_der', 'arma', (0, 2.6, 1.6), rot=(-30, 8, 0))
    a.mano('mano_izq', 'bomba', (0, 3.6, -13.2), rot=(-24, -24, 0), der=False)
    a.fogonazo((0, 5.5, -27.2), 1.25)
    a.agarre = (0, 2.6, 1.6)
    return a


def rifle_palanca():
    a = Arma('rifle_palanca', 128, 64)
    a.tubo('arma', 0, 5.7, -29, 22.8, 1.3, m.pavon, hueca=True)                            # cañón octagonal
    a.tubo('arma', 0, 4.55, -25, 18.8, 1.1, m.pavon)                                        # tubo de cartuchos
    a.caja('arma', [-0.15, 6.35, -28.4], [0.3, 0.7, 0.8], m.laton)                         # mira
    a.caja('arma', [-0.7, 4.0, -26.0], [1.4, 2.3, 0.7], m.laton)                           # abrazadera
    a.caja('arma', [-1.0, 3.9, -12.4], [2.0, 1.5, 6.4], m.nogal)                           # guardamanos
    a.caja('arma', [-0.7, 4.0, -12.6], [1.4, 2.4, 0.6], m.laton)
    a.caja('arma', [-1.2, 3.6, -6.2], [2.4, 3.4, 6.2], m.laton)                            # cajón de latón
    a.caja('arma', [1.21, 4.0, -5.4], [0.05, 1.0, 1.6], m.liso(m.LATON_OSC))              # portezuela de carga
    a.caja('arma', [-0.6, 7.0, -9.6], [1.2, 0.8, 0.6], m.pavon)                            # alza
    a.hueso('martillo', [0, 6.7, -0.4])
    a.caja('martillo', [-0.35, 6.6, -0.6], [0.7, 1.5, 0.9], m.pavon)
    a.hueso('palanca', [0, 3.4, -4.8])
    a.caja('palanca', [-0.35, 2.9, -4.8], [0.7, 0.6, 4.8], m.pavon)
    a.caja('palanca', [-0.35, 0.4, -1.2], [0.7, 2.6, 0.6], m.pavon)
    a.caja('palanca', [-0.35, 0.2, -4.2], [0.7, 0.5, 3.6], m.pavon)
    a.caja('palanca', [-0.35, 0.4, -4.6], [0.7, 2.6, 0.6], m.pavon)
    a.caja('arma', [-0.2, 2.6, -3.2], [0.4, 1.1, 0.5], m.pavon)                            # gatillo
    a.caja('arma', [-0.9, 3.0, 0], [1.8, 2.6, 4.2], m.nogal)                               # garganta
    a.caja('arma', [-1.3, 0.6, 3.6], [2.6, 4.4, 9.2], m.nogal, rot=[-9, 0, 0], piv=[0, 4.2, 3.6])
    a.caja('arma', [-1.35, 0.2, 12.6], [2.7, 4.8, 0.6], m.laton, rot=[-9, 0, 0], piv=[0, 4.2, 3.6])
    a.mano('mano_der', 'palanca', (0, 1.8, -2.2), rot=(-26, 8, 0))
    a.mano('mano_izq', 'arma', (0, 4.6, -9.4), rot=(-24, -24, 0), der=False)
    a.fogonazo((0, 5.7, -29.2), 1.1)
    a.agarre = (0, 1.8, -2.2)
    return a


def fusil():
    a = Arma('fusil', 128, 64)
    a.tubo('arma', 0, 5.0, -24.5, 13, 1.1, m.negro, hueca=True)
    a.caja('arma', [-0.8, 4.3, -26.2], [1.6, 1.4, 1.8], m.boca(m.negro))                   # freno de boca
    a.caja('arma', [-0.45, 4.8, -22.4], [0.9, 2.6, 0.8], m.negro)                          # poste de mira
    a.caja('arma', [-0.5, 5.8, -16.4], [1.0, 1.0, 6.4], m.negro)                           # tubo de gases
    a.caja('arma', [-1.0, 5.6, -16.0], [2.0, 1.2, 6.0], m.nogal)                           # guardamanos de arriba
    a.caja('arma', [-1.3, 3.5, -16.4], [2.6, 2.1, 6.6], m.nogal)                           # y de abajo
    a.caja('arma', [-1.3, 3.4, -10.0], [2.6, 3.0, 10.2], m.metal((48, 50, 56), (26, 26, 30), (86, 90, 100)))  # cajón
    a.caja('arma', [-1.2, 6.4, -9.8], [2.4, 0.6, 9.6], m.estriado(m.negro, 3))            # tapa
    a.caja('arma', [-0.5, 6.4, -10.6], [1.0, 0.7, 1.4], m.negro)                           # alza
    a.hueso('corredera', [1.4, 5.2, -6])
    a.caja('corredera', [1.3, 4.9, -6.4], [1.0, 0.6, 1.0], m.acero)
    a.hueso('cargador', [0, 2, -7.6])
    a.caja('cargador', [-0.8, 0.4, -8.8], [1.6, 3.2, 2.6], m.estriado(m.metal((70, 52, 36), (46, 32, 22), (100, 76, 52)), 3))
    a.caja('cargador', [-0.8, -2.4, -8.6], [1.6, 3.0, 2.4], m.estriado(m.metal((70, 52, 36), (46, 32, 22), (100, 76, 52)), 3),
           rot=[-20, 0, 0], piv=[0, 0.6, -7.4])
    a.caja('arma', [-0.8, 0.2, -1.6], [1.6, 3.4, 2.0], m.nogal, rot=[18, 0, 0], piv=[0, 3.4, -0.6])
    a.caja('arma', [-0.4, 2.2, -4.2], [0.8, 0.5, 3.0], m.negro)
    a.caja('arma', [-0.2, 2.7, -3.4], [0.4, 1.1, 0.5], m.negro)
    a.caja('arma', [-1.1, 1.4, 0.2], [2.2, 3.8, 11.2], m.nogal, rot=[-5, 0, 0], piv=[0, 5, 0.2])
    a.caja('arma', [-1.15, 0.8, 11.2], [2.3, 4.6, 0.6], m.negro, rot=[-5, 0, 0], piv=[0, 5, 0.2])
    a.mano('mano_der', 'arma', (0, 2.0, -0.8), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 4.0, -13.4), rot=(-24, -24, 0), der=False)
    a.fogonazo((0, 5.0, -26.3), 1.1)
    a.agarre = (0, 2.0, -0.8)
    return a


def francotirador():
    a = Arma('francotirador', 128, 128)
    a.tubo('arma', 0, 5.6, -33, 25, 1.5, m.pavon, hueca=True)
    a.caja('arma', [-1.0, 4.7, -35.2], [2.0, 1.8, 2.4], m.boca(m.estriado(m.negro, 2)))   # freno con ranuras
    a.caja('arma', [-1.4, 3.4, -18.4], [2.8, 2.4, 10.4], m.oliva)                          # guardamanos
    a.caja('arma', [-1.5, 2.6, -8.0], [3.0, 3.6, 8.4], m.oliva)
    a.caja('arma', [-0.9, -0.2, -1.4], [1.8, 3.6, 2.2], m.estriado(m.oliva, 2), rot=[20, 0, 0], piv=[0, 3, -0.6])
    a.caja('arma', [-1.5, 0.8, 0.8], [3.0, 4.8, 10.4], m.oliva)                            # culata
    a.caja('arma', [-1.25, 5.6, 3.0], [2.5, 1.0, 5.2], m.oliva)                            # carrillera
    a.caja('arma', [-1.55, 0.6, 11.0], [3.1, 5.2, 0.8], m.liso((30, 30, 32)))
    a.caja('arma', [-1.1, 5.0, -8.0], [2.2, 1.8, 7.0], m.acero)                            # cajón
    a.caja('arma', [-0.4, 2.2, -3.4], [0.8, 0.5, 2.6], m.negro)
    a.caja('arma', [-0.2, 2.6, -2.8], [0.4, 1.0, 0.5], m.negro)
    a.hueso('cerrojo', [0, 6.0, -2.6])
    a.caja('cerrojo', [-0.6, 5.4, -4.0], [1.2, 1.2, 3.2], m.acero)
    a.caja('cerrojo', [0.6, 5.7, -2.2], [2.2, 0.6, 0.6], m.acero)
    a.caja('cerrojo', [2.6, 5.4, -2.5], [1.1, 1.1, 1.1], m.negro)
    # la mira telescópica
    a.caja('arma', [-0.9, 6.6, -7.4], [1.8, 2.6, 1.0], m.negro)
    a.caja('arma', [-0.9, 6.6, -2.2], [1.8, 2.6, 1.0], m.negro)
    a.tubo('arma', 0, 9.0, -10, 12, 1.6, m.negro)
    a.tubo('arma', 0, 9.0, -13.4, 3.4, 2.8, m.negro)
    a.tubo('arma', 0, 9.0, 2.0, 2.4, 2.4, m.negro)
    a.caja('arma', [-0.5, 9.8, -5.2], [1.0, 1.0, 1.2], m.negro)
    a.caja('arma', [0.8, 8.5, -5.2], [1.0, 1.0, 1.2], m.negro)
    a.hueso('lente', [0, 9, -13.4])
    a.caja('lente', [-1.1, 7.9, -13.5], [2.2, 2.2, 0.1], m.vidrio)
    a.caja('lente', [-0.9, 8.1, 4.4], [1.8, 1.8, 0.1], m.vidrio)
    a.c.glow('lente')
    a.hueso('cargador', [0, 2, -5])
    a.caja('cargador', [-0.8, 1.2, -6.6], [1.6, 2.6, 3.0], m.negro)
    for s in (-1, 1):
        a.caja('arma', [s * 0.9 - 0.25, 3.0, -27.0], [0.5, 0.5, 8.0], m.negro)              # bípode plegado
    a.mano('mano_der', 'arma', (0, 1.4, -0.6), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 3.2, -14.0), rot=(-24, -24, 0), der=False)
    a.fogonazo((0, 5.6, -35.4), 1.3)
    a.agarre = (0, 1.4, -0.6)
    return a


def lanzapapas():
    a = Arma('lanzapapas', 128, 128)
    a.tubo('arma', 0, 6.0, -30.5, 20.5, 2.2, m.pvc, hueca=True)                            # cañón de PVC
    a.caja('arma', [-1.8, 4.2, -10.6], [3.6, 3.6, 1.6], m.liso(m.PVC_OSC))                 # reducción
    a.tubo('arma', 0, 6.0, -9.0, 13, 3.6, m.pvc)                                            # cámara
    a.caja('arma', [-1.95, 4.05, 4.0], [3.9, 3.9, 1.4], m.liso((120, 124, 128)))           # tapa (rosca)
    for z in (-6.4, -0.4):
        a.caja('arma', [-1.9, 4.1, z], [3.8, 3.8, 0.8], m.cinta)                           # cinta plateada
    a.caja('arma', [-1.5, 7.8, -18.0], [3.0, 0.4, 1.0], m.cinta)
    a.caja('arma', [0.8, 7.7, -3.0], [1.2, 0.8, 1.6], m.liso((30, 30, 34)))                # encendedor de asador
    a.caja('arma', [1.0, 8.5, -2.7], [0.8, 0.5, 1.0], m.liso(m.ROJO))
    a.caja('arma', [1.85, 6.0, -2.4], [0.3, 0.3, 4.8], m.liso((200, 40, 40)))              # cablecito
    a.caja('arma', [-0.8, -0.2, 0.0], [1.6, 4.6, 1.6], m.pvc)                              # mango
    a.caja('arma', [-0.95, 2.4, -0.15], [1.9, 1.0, 1.9], m.cinta)
    a.caja('arma', [-0.7, 1.4, -14.6], [1.4, 3.4, 1.4], m.pvc)                             # mango de adelante
    a.caja('arma', [-0.85, 2.8, -14.75], [1.7, 1.0, 1.7], m.cinta)
    a.hueso('municion', [0, 6, -31])

    def papa(face, x, y, w, h):
        c = m.PAPA if (x * 3 + y * 5) % 7 else m.PAPA_OSC
        if (x + y * 2) % 9 == 0:
            c = (120, 90, 50)    # ojitos de la papa
        return c
    a.caja('municion', [-1.05, 5.0, -32.0], [2.1, 2.0, 2.3], papa)
    a.mano('mano_der', 'arma', (0, 1.8, 0.8), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 3.0, -13.9), rot=(-24, -24, 0), der=False)
    a.fogonazo((0, 6.0, -30.6), 1.4)
    a.agarre = (0, 1.8, 0.8)
    return a


def lanzagranadas():
    a = Arma('lanzagranadas', 128, 64)
    a.tubo('arma', 0, 6.0, -16.5, 9.4, 3.0, m.oliva, hueca=True)
    a.hueso('tambor', [0, 5.4, -4])

    def cilindro(face, x, y, w, h):
        if face == 'front':
            cx, cy = (w - 1) / 2, (h - 1) / 2
            for k in range(6):
                ang = k * math.pi / 3
                px, py = cx + math.cos(ang) * w * 0.3, cy + math.sin(ang) * h * 0.3
                if abs(x - px) < 0.8 and abs(y - py) < 0.8:
                    return (46, 70, 30)     # la granada verde que asoma
            return m.OLIVA_CLARO
        return m.estriado(m.oliva, 2)(face, x, y, w, h)
    a.tubo('tambor', 0, 5.4, -6.8, 5.6, 5.4, cilindro)
    a.caja('arma', [-0.6, 8.1, -7.4], [1.2, 0.8, 7.4], m.negro)                            # puente de arriba
    a.caja('arma', [-0.8, 2.4, -7.4], [1.6, 0.8, 7.4], m.negro)                            # y de abajo
    a.caja('arma', [-1.8, 2.4, -1.4], [3.6, 5.8, 1.2], m.negro)                            # placa de atrás
    a.caja('arma', [-0.8, 9.0, -9.0], [1.6, 1.8, 0.6], m.negro)                            # mira de escalera
    a.caja('arma', [-0.8, -0.2, -12.4], [1.6, 3.8, 1.8], m.estriado(m.negro, 2))          # empuñadura de adelante
    a.caja('arma', [-0.6, 3.4, -12.2], [1.2, 1.2, 1.4], m.negro)
    a.caja('arma', [-0.9, -0.2, -0.2], [1.8, 3.6, 2.2], m.negro, rot=[15, 0, 0], piv=[0, 3, 0.8])
    a.caja('arma', [-0.4, 1.8, -2.8], [0.8, 0.5, 2.6], m.negro)
    a.caja('arma', [-0.2, 2.3, -2.1], [0.4, 1.0, 0.5], m.acero)
    for y in (2.8, 5.6):
        a.caja('arma', [-0.6, y, 2.0], [1.2, 0.8, 9.0], m.acero)                           # culata plegable
    a.caja('arma', [-1.3, 2.2, 10.8], [2.6, 4.6, 1.2], m.liso((40, 40, 44)))
    a.mano('mano_der', 'arma', (0, 1.6, 1.0), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 1.6, -11.5), rot=(-26, -22, 0), der=False)
    a.fogonazo((0, 6.0, -16.6), 1.3)
    a.agarre = (0, 1.6, 1.0)
    return a


def ametralladora():
    a = Arma('ametralladora', 128, 128)
    a.tubo('arma', 0, 5.6, -26.5, 20.5, 3.4, m.estriado(m.negro, 2))                       # camisa con aletas
    a.tubo('arma', 0, 5.6, -28.6, 2.2, 2.0, m.negro, hueca=True)                            # boca
    a.caja('arma', [-1.7, 3.8, -6.2], [3.4, 3.4, 9.2], m.metal((54, 58, 50), (30, 32, 28), (90, 96, 84)))   # cajón
    a.caja('arma', [-0.4, 8.8, -15.0], [0.8, 0.6, 6.0], m.negro)                           # asa
    a.caja('arma', [-0.4, 7.2, -15.0], [0.8, 1.8, 0.6], m.negro)
    a.caja('arma', [-0.4, 7.2, -9.6], [0.8, 1.8, 0.6], m.negro)
    a.caja('arma', [-0.2, 7.2, -26.0], [0.4, 1.0, 0.6], m.negro)                           # mira
    a.caja('arma', [-0.6, 7.2, 1.8], [1.2, 1.0, 0.8], m.negro)
    a.hueso('corredera', [1.8, 5, -2])
    a.caja('corredera', [1.7, 4.7, -2.4], [1.2, 0.7, 1.0], m.acero)
    a.hueso('cargador', [-2.4, 2, -4])
    a.caja('cargador', [-4.0, 0.0, -6.6], [2.6, 3.8, 5.0], m.oliva)                        # caja de la cinta
    a.caja('cargador', [-3.8, 3.8, -6.0], [2.2, 0.4, 3.8], m.liso(m.OLIVA_OSC))
    a.caja('cargador', [-2.4, 3.6, -5.0], [1.0, 0.8, 2.2], m.estriado(m.laton, 1))       # la cinta de balas
    for s in (-1, 1):
        a.caja('arma', [s * 1.1 - 0.3, 3.2, -24.0], [0.6, 0.6, 9.0], m.negro)              # bípode plegado
    a.caja('arma', [-0.9, 0.4, 1.2], [1.8, 3.6, 2.2], m.nogal, rot=[15, 0, 0], piv=[0, 3.8, 2])
    a.caja('arma', [-0.4, 2.4, -1.0], [0.8, 0.5, 2.8], m.negro)
    a.caja('arma', [-0.2, 2.9, -0.4], [0.4, 1.1, 0.5], m.negro)
    a.caja('arma', [-1.2, 2.2, 3.0], [2.4, 3.8, 9.4], m.nogal, rot=[-4, 0, 0], piv=[0, 5, 3])
    a.caja('arma', [-1.25, 1.8, 12.2], [2.5, 4.4, 0.6], m.negro, rot=[-4, 0, 0], piv=[0, 5, 3])
    a.mano('mano_der', 'arma', (0, 2.2, 2.0), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 3.4, -12.0), rot=(-24, -26, 0), der=False)
    a.fogonazo((0, 5.6, -28.7), 1.5)
    a.agarre = (0, 2.2, 2.0)
    return a


def lanzacohetes():
    a = Arma('lanzacohetes', 128, 128)
    a.tubo('arma', 0, 6.4, -18, 31, 2.4, m.oliva)
    a.caja('arma', [-1.6, 4.8, -19.0], [3.2, 3.2, 1.2], m.boca(m.oliva))                   # boca
    a.caja('arma', [-1.9, 4.5, 13.0], [3.8, 3.8, 3.0], m.liso(m.OLIVA_OSC))               # tobera de atrás
    a.caja('arma', [-1.75, 4.65, -6.0], [3.5, 3.5, 9.0], m.nogal)                          # escudo de calor de madera
    a.caja('arma', [-0.8, 0.6, -3.2], [1.6, 3.8, 2.0], m.estriado(m.negro, 2), rot=[10, 0, 0], piv=[0, 4, -2.2])
    a.caja('arma', [-0.7, 1.4, -10.4], [1.4, 3.6, 1.6], m.estriado(m.negro, 2))
    a.caja('arma', [-0.5, 3.8, -5.6], [1.0, 1.2, 3.6], m.negro)                            # caja del disparador
    a.caja('arma', [-0.2, 2.6, -4.6], [0.4, 1.0, 0.5], m.acero)
    a.caja('arma', [-3.0, 7.0, -4.6], [1.4, 1.8, 4.4], m.negro)                            # mira óptica
    a.caja('arma', [-3.05, 7.3, -4.7], [1.5, 1.2, 0.1], m.vidrio)
    a.caja('arma', [-0.3, 7.6, -14.0], [0.6, 1.2, 0.4], m.negro)
    a.caja('arma', [-0.4, 7.6, -1.0], [0.8, 1.0, 0.4], m.negro)
    a.hueso('municion', [0, 6.4, -18])
    a.tubo('municion', 0, 6.4, -22.0, 4.2, 1.3, m.acero)                                    # cuello
    a.caja('municion', [-1.8, 4.6, -27.2], [3.6, 3.6, 5.2], m.oliva)                       # cabeza
    a.caja('municion', [-1.2, 5.2, -29.8], [2.4, 2.4, 2.6], m.oliva)
    a.caja('municion', [-0.4, 6.0, -31.2], [0.8, 0.8, 1.4], m.acero)                       # espoleta
    a.caja('municion', [-1.85, 4.55, -23.0], [3.7, 3.7, 0.6], m.liso(m.ROJO))             # franja
    for s in (-1, 1):
        a.caja('municion', [s * 1.0 - 0.05, 5.0, -21.6], [0.1, 2.8, 2.2], m.liso(m.ACERO_CLARO))   # aletas
    a.mano('mano_der', 'arma', (0, 2.0, -2.2), rot=(-30, 8, 0))
    a.mano('mano_izq', 'arma', (0, 2.6, -9.6), rot=(-26, -24, 0), der=False)
    a.fogonazo((0, 6.4, -19.2), 1.3)
    a.agarre = (0, 2.0, -2.2)
    return a


TODAS = [tirachinas, arco, ballesta, pistola, revolver, escopeta_doble, subfusil, escopeta_bomba, rifle_palanca, fusil, francotirador,
         lanzapapas, lanzagranadas, ametralladora, lanzacohetes]

if __name__ == '__main__':
    pedidas = sys.argv[1:]
    for f in TODAS:
        if pedidas and f.__name__ not in pedidas:
            continue
        f().guardar()
        print('ok', f.__name__)
