#!/usr/bin/env python3
"""La linterna del cuarto de las muñecas (9-dic-2026: Axelis no quería un farol, "ponle una linterna, no seas tan básico").

Una linterna de metal de las de antes: tubo de aluminio oscuro (octagonal), tres anillos de hule en el mango, tapa atrás, botón rojo arriba
y la cabeza ancha con su aro cromado; el vidrio brilla (hueso que brilla). Apunta hacia -Z (hacia adelante, como las armas del Core).

Sale:
- src/main/resources/assets/coleccionista/geo/linterna.geo.json
- src/main/resources/assets/coleccionista/textures/item/linterna.png
- src/main/resources/assets/coleccionista/models/item/linterna.json (padre axelis_core:item/modelo_3d con cómo se ve en cada lugar)

Uso: python3 herramientas/linterna.py
"""
import json
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
from geo import Creature  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'coleccionista')


def h(x, y, s=0):
    v = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((v ^ (v >> 16)) & 0xFFFF) / 65535.0


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def metal(face, x, y, w, hh):
    base = (62, 64, 72)
    if face == 'top':
        c = mix(base, (150, 154, 166), 0.55 if x == w // 2 else 0.25)
    elif face == 'bottom':
        c = mix(base, (0, 0, 0), 0.35)
    else:
        # brillo de tubo: más claro arriba
        c = mix(base, (140, 144, 156), max(0.0, 0.45 - y / max(1, hh) * 0.6))
    if h(x, y, 3) < 0.06:
        c = mix(c, (170, 172, 180), 0.5)   # rayones
    return c


def hule(face, x, y, w, hh):
    c = (26, 26, 30)
    if (x + y) % 2 == 0:
        c = (38, 38, 44)
    return c


def tapa(face, x, y, w, hh):
    return (44, 44, 50) if (x + y) % 3 else (60, 60, 68)


def boton(face, x, y, w, hh):
    return (168, 44, 34) if face != 'bottom' else (90, 20, 16)


def cabeza(face, x, y, w, hh):
    c = (118, 122, 132)
    if face in ('top',):
        c = (160, 164, 174)
    elif face == 'bottom':
        c = (80, 82, 90)
    elif y == 0:
        c = mix(c, (200, 204, 212), 0.5)
    return c


def aro(face, x, y, w, hh):
    return (196, 200, 208) if (x + y) % 2 else (172, 176, 186)


def vidrio(face, x, y, w, hh):
    cx, cy = (w - 1) / 2, (hh - 1) / 2
    d = math.hypot(x - cx, y - cy) / max(cx, 1)
    if d < 0.45:
        return (255, 252, 230)
    if d < 0.85:
        return (255, 238, 180)
    return (236, 214, 150)


def modelo():
    c = Creature('geometry.coleccionista.linterna', 64, 64, seed=9)
    c.bone('linterna', [0, 1.5, 0])
    # el tubo (octagonal: dos cajas, una girada 45°)
    c.part('linterna', [-1.5, 0, -3], [3, 3, 9], metal)
    c.part('linterna', [-1.3, 0.2, -3], [2.6, 2.6, 9], metal, rotation=[0, 0, 45], pivot=[0, 1.5, 0])
    # el mango: tres anillos de hule
    for z in (0.6, 2.2, 3.8):
        c.part('linterna', [-1.65, -0.15, z], [3.3, 3.3, 0.8], hule)
    # la tapa de atrás y el botón de arriba
    c.part('linterna', [-1.7, -0.2, 6], [3.4, 3.4, 1], tapa)
    c.part('linterna', [-0.5, 3, -1.6], [1, 0.5, 1.4], boton)
    # la cabeza (ancha, también octagonal) y su aro cromado
    c.part('linterna', [-2.2, -0.7, -7], [4.4, 4.4, 4], cabeza)
    c.part('linterna', [-2.0, -0.5, -7], [4, 4, 4], cabeza, rotation=[0, 0, 45], pivot=[0, 1.5, 0])
    c.part('linterna', [-2.4, -0.9, -7.5], [4.8, 4.8, 0.6], aro)
    # el vidrio (brilla)
    c.bone('vidrio', [0, 1.5, -7.6], 'linterna')
    c.plane('vidrio', [-1.8, -0.3, -7.55], 3.6, 3.6, vidrio)
    c.glow('vidrio')
    c.build(os.path.join(A, 'geo', 'linterna.geo.json'), os.path.join(A, 'textures', 'item', 'linterna.png'))


def rot(v, rx, ry, rz):
    x, y, z = v
    a = math.radians(rz)
    x, y = x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)
    a = math.radians(ry)
    x, z = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
    a = math.radians(rx)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    return x, y, z


def objeto():
    """Cómo se ve en cada lugar (las mismas cuentas que las armas de Harvest Crops: el mango queda dentro del puño)."""
    lo, hi = (-2.4, -0.9, -7.6), (2.4, 3.5, 7.0)
    centro = [(lo[i] + hi[i]) / 2 for i in range(3)]
    off = (centro[0], centro[1] - 8, centro[2])

    def centrar(r, esc, extra=(0, 0, 0)):
        v = rot(off, *r)
        return [round(-v[i] * esc + extra[i], 2) for i in range(3)]

    # Las cuentas van en el espacio del objeto (0..16, el centro en 8): el agarre y el vidrio están en x = 0, así que el espejo en x que
    # hace el dibujante (ObjetoModelo) no les cambia nada. La mano izquierda usa los mismos números: Minecraft los voltea solo
    # (ItemTransform.apply niega el giro en y y z y la x del movimiento).
    #
    # En tercera persona: el brazo que la lleva está a (-75, -20) (pose "linterna"/"esposado_linterna" de jugador_roles); con este
    # giro la linterna apunta derecho al frente (las cuentas: la mano de Minecraft gira -90 en x y 180 en y antes del "display").
    tp = 0.6
    ag = (0.0, 1.5, 2.6)
    r_tp = (15, -20, 0)
    v = rot((ag[0], ag[1] - 8, ag[2]), *r_tp)
    tp_t = [round(-v[0] * tp, 2), round(-v[1] * tp - 2.0, 2), round(-v[2] * tp - 0.5, 2)]
    # En primera persona: el vidrio abajo a la derecha de la vista (a 0.26 a la derecha, 0.25 abajo y 0.66 al frente de los ojos) y la
    # linterna apuntando casi al centro; Minecraft pone la mano derecha en (0.56, -0.52, -0.72) antes del "display".
    fp = 0.7
    r_fp = (2, 2, 0)
    lente = (0.0, 1.5, -7.6)
    mano, ojo = (0.56, -0.52, -0.72), (0.26, -0.25, -0.66)
    v = rot((lente[0], lente[1] - 8, lente[2]), *r_fp)
    fp_t = [round((ojo[i] - mano[i] - v[i] * fp / 16) * 16, 2) for i in range(3)]
    r_gui = (25, -135, 0)
    gui = 1.0
    display = {
        'thirdperson_righthand': {'rotation': list(r_tp), 'translation': tp_t, 'scale': [tp] * 3},
        'thirdperson_lefthand': {'rotation': list(r_tp), 'translation': tp_t, 'scale': [tp] * 3},
        'firstperson_righthand': {'rotation': list(r_fp), 'translation': fp_t, 'scale': [fp] * 3},
        'firstperson_lefthand': {'rotation': list(r_fp), 'translation': fp_t, 'scale': [fp] * 3},
        'gui': {'rotation': list(r_gui), 'translation': centrar(r_gui, gui), 'scale': [gui] * 3},
        'ground': {'rotation': [0, 0, 0], 'translation': centrar((0, 0, 0), 0.6, (0, 2, 0)), 'scale': [0.6] * 3},
        'fixed': {'rotation': [0, -90, 0], 'translation': centrar((0, -90, 0), 0.9), 'scale': [0.9] * 3},
        'head': {'rotation': [0, 0, 0], 'translation': [0, 10, 0], 'scale': [0.6] * 3},
    }
    os.makedirs(os.path.join(A, 'models', 'item'), exist_ok=True)
    with open(os.path.join(A, 'models', 'item', 'linterna.json'), 'w', encoding='utf-8') as fh:
        json.dump({'parent': 'axelis_core:item/modelo_3d', 'textures': {'particle': 'minecraft:item/iron_ingot'}, 'display': display}, fh,
                  indent=1)


if __name__ == '__main__':
    os.makedirs(os.path.join(A, 'textures', 'item'), exist_ok=True)
    modelo()
    objeto()
    print('linterna lista')
