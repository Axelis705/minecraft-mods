#!/usr/bin/env python3
"""Armas del Core 2.0: la herramienta para modelar un arma (clase Arma) y el arma de muestra del Core (la ballesta de cristal).

    python3 axelis_core/herramientas/armas.py

De un arma salen: el modelo 3D (geo/arma/N.geo.json), el mismo con manos para la primera persona (geo/arma/N_mano.geo.json), su
textura (textures/arma/N.png) y los modelos del objeto para 1.20.1 (models/item/N.json) y 26.x (items/N.json + models/item/N_base.json).

Todas miran a -z (la boca), centradas en x = 0, con la empuñadura cerca de y = 0. Huesos que mueve el Core solo (ArmaRenderer):
corredera, martillo, tambor, bomba, cerrojo, palanca, cargador, canones, cuerda, municion, mano_izq, mano_der y fogonazo.

Para las armas de OTRO mod: `import armas; armas.configurar("mimod", ruta_de_sus_assets)` y usar `armas.Arma(...)` igual que aquí
(los materiales para pintar están en materiales.py: madera, acero, latón, cuerda, vidrio...)."""
import copy
import json
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from geo import Creature  # noqa: E402
import materiales as m  # noqa: E402

MOD = 'axelis_core'
A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'axelis_core')
MANOS = ('mano_der', 'mano_izq', 'fogonazo')


def configurar(mod, assets):
    """Para usar la herramienta desde otro mod: su id y la carpeta assets/<mod>."""
    global MOD, A
    MOD, A = mod, assets


class Arma:
    def __init__(self, nombre, tw=128, th=128):
        self.nombre = nombre
        self.c = Creature(f'geometry.{MOD}.{nombre}', tw, th, seed=sum(map(ord, nombre)))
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
            json.dump({'model': {'type': 'minecraft:special', 'base': f'{MOD}:item/{self.nombre}_base',
                                 'model': {'type': 'axelis_core:geo', 'geo': f'{MOD}:geo/arma/{self.nombre}.geo.json',
                                           'textura': f'{MOD}:textures/arma/{self.nombre}.png'}}}, fh, indent=1)
        # 26.x crea solo items/N_base.json para cada modelo; no hace falta, pero que no estorbe: se pone igual
        with open(os.path.join(it, self.nombre + '_base.json'), 'w', encoding='utf-8') as fh:
            json.dump({'model': {'type': 'minecraft:model', 'model': f'{MOD}:item/{self.nombre}_base'}}, fh, indent=1)



# ====================================================================================== el arma de muestra del Core
def cristal(face, x, y, w, h):
    """Cristal como los del Coloso: claro en la punta, azul al centro, morado en la sombra."""
    col, punta, sombra = (96, 214, 255), (214, 246, 255), (104, 96, 226)
    if face == 'top':
        return punta
    if face == 'bottom':
        return sombra
    c = m.mix(punta, col, min(1.0, 0.35 + y / max(1, h - 1)))
    if x == w - 1:
        c = m.mix(c, sombra, 0.45)
    if (x + y * 2) % 5 == 0:
        c = m.mix(c, punta, 0.4)
    return c


def ballesta_cristal():
    """Ballesta de madera y acero con palas de cristal; dispara fragmentos de cristal. La receta de un arma para un mod nuevo:
    cuerpo en el hueso 'arma', lo que se mueve en su propio hueso (cuerda, municion) y las dos manos al final."""
    a = Arma('ballesta_cristal', 128, 64)
    a.caja('arma', [-1, 3, -10], [2, 2.2, 20], m.nogal)                                   # cureña
    a.caja('arma', [-1.2, 1.0, 4], [2.4, 4.0, 7], m.nogal, rot=[-6, 0, 0], piv=[0, 4, 4])    # culata
    a.caja('arma', [-0.9, -0.2, 0.6], [1.8, 3.4, 2.2], m.nogal, rot=[15, 0, 0], piv=[0, 3, 1.6])   # empuñadura
    a.caja('arma', [-0.5, 5.15, -10], [1.0, 0.2, 12], m.liso(m.NOGAL_OSC))                # canal
    a.caja('arma', [-1.1, 2.9, -10.4], [2.2, 2.4, 1.6], m.acero)                          # cabeza de metal
    a.caja('arma', [-1.25, 3.2, -4], [2.5, 0.5, 0.8], m.laton)                            # abrazaderas de latón
    a.caja('arma', [-1.25, 3.2, 1.6], [2.5, 0.5, 0.8], m.laton)
    # las palas: de cristal, con una grapa de acero donde nacen (cada pala y sus picos giran igual: mismo pivote y mismo ángulo)
    a.caja('arma', [-3, 3.8, -9.8], [6, 1.0, 1.2], m.acero)
    for s in (-1, 1):
        giro, piv = [0, 12 * s, 0], [3 * s, 4.2, -9.2]

        def pala(x, y, z, w, h, d):
            a.caja('arma', [x if s > 0 else -x - w, y, z], [w, h, d], cristal, rot=giro, piv=piv)
        pala(2.9, 3.7, -9.7, 5.6, 1.1, 1.2)                # la pala
        pala(4.2, 4.8, -9.5, 0.8, 0.9, 0.8)                # picos que le crecen encima
        pala(6.0, 4.8, -9.45, 0.7, 1.4, 0.7)
        a.caja('arma', [7.8 * s - (0 if s > 0 else 1.0), 3.5, -8.6], [1.0, 1.5, 4.4], cristal)   # puntas (la cuerda se mete)
    a.caja('arma', [-0.45, 5.3, -10.3], [0.9, 1.3, 0.9], cristal)                          # mira: un pico de cristal
    a.caja('arma', [-1.6, 1.2, -12.4], [3.2, 0.6, 0.6], m.acero)                          # estribo
    a.caja('arma', [-1.6, 1.2, -12.4], [0.6, 2.4, 0.6], m.acero)
    a.caja('arma', [1.0, 1.2, -12.4], [0.6, 2.4, 0.6], m.acero)
    a.caja('arma', [-0.3, 1.6, 2.4], [0.6, 1.4, 3.2], m.acero, rot=[10, 0, 0], piv=[0, 3, 2.4])   # disparador
    a.caja('arma', [-0.7, 5.2, -3.6], [1.4, 0.7, 1.4], m.laton)                           # nuez
    a.caja('arma', [-1.3, 2.2, 8.4], [2.6, 1.6, 1.6], cristal)                            # gema en la culata
    a.hueso('cuerda', [0, 4.3, -8.5])
    a.caja('cuerda', [-8.4, 4.15, -8.6], [16.8, 0.3, 0.3], m.liso(m.CUERDA))
    a.hueso('municion', [0, 5.6, -8], 'cuerda')                                           # el fragmento cargado
    a.caja('municion', [-0.5, 5.2, -15.6], [1.0, 1.0, 7.4], cristal)
    a.caja('municion', [-0.3, 5.4, -17.6], [0.6, 0.6, 2.0], cristal)
    a.c.glow('municion')
    a.mano('mano_der', 'arma', (0, 1.6, 2.0), rot=(-32, 8, 0))
    a.mano('mano_izq', 'arma', (0, 2.6, -5.0), rot=(-28, -20, 0), der=False)
    a.agarre = (0, 1.6, 2.0)
    return a


MUESTRAS = [ballesta_cristal]

if __name__ == '__main__':
    for f in MUESTRAS:
        f().guardar()
    print('armas listas')
