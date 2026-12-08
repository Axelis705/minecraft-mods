#!/usr/bin/env python3
"""La camioneta de "???": una pickup vieja color turquesa (con óxido), defensa cromada, faros que brillan y en la caja su puesto: un
toldo de rayas rojas y blancas que sube con sus postes, la compuerta que se baja y queda de mostrador, cajas de verduras y de armas, un
costal y el letrero "???". Mira a -z (el frente). Huesos: camioneta, rueda_di/dd/ti/td (giran), toldo (sube), compuerta (se baja),
luces (brillan).

Uso: python3 harvest_crops/herramientas/camioneta.py"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
sys.path.insert(0, AQUI)
from geo import Anim, Creature, save_anims  # noqa: E402
import materiales as m  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
TURQ, TURQ_OSC, TURQ_CLARO = (70, 150, 146), (44, 104, 102), (112, 190, 184)
OXIDO = (150, 86, 46)
BLANCO = (232, 230, 220)
CROMO, CROMO_OSC = (196, 202, 210), (120, 126, 136)
LLANTA, LLANTA2 = (30, 30, 32), (48, 48, 52)
ROJO = (196, 46, 40)
MORADO, AMARILLO = (86, 40, 120), (246, 210, 70)


def pintura(face, x, y, w, h):
    c = TURQ
    if face == 'top':
        c = TURQ_CLARO if (x + y) % 6 else TURQ
    elif face == 'bottom':
        return TURQ_OSC
    elif y == h - 1:
        c = TURQ_OSC
    if (x * 7 + y * 13) % 41 == 0 or ((x * 3 + y * 5) % 29 == 0 and y > h // 2):
        c = m.mix(c, OXIDO, 0.7)      # óxido
    return c


def techo(face, x, y, w, h):
    if face == 'top':
        return BLANCO if (x + y) % 5 else m.lum(BLANCO, 0.94)
    return BLANCO if y < h - 1 else m.lum(BLANCO, 0.85)


def cromo(face, x, y, w, h):
    if face == 'top' or y == 0:
        return m.lum(CROMO, 1.12)
    return CROMO if (x + y) % 4 else CROMO_OSC


def parrilla(face, x, y, w, h):
    if face == 'front':
        if y % 2 == 1 and 0 < x < w - 1:
            return (26, 28, 32)
        return CROMO
    return CROMO_OSC


def llanta(face, x, y, w, h):
    if face in ('right', 'left'):
        cx, cy = (w - 1) / 2, (h - 1) / 2
        d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
        if d < 2.2:
            return CROMO if d < 1.3 else CROMO_OSC     # el rin
        if d < 3.0:
            return (70, 70, 74)
        return LLANTA if (x + y) % 3 else LLANTA2
    return LLANTA2 if (x + y) % 2 else LLANTA          # la banda (dibujito)


def vidrio(face, x, y, w, h):
    base = (70, 110, 150)
    if (x - y) % 9 == 0:
        return (190, 220, 240)
    return m.mix(base, (30, 50, 80), y / max(1, h))


def faro(face, x, y, w, h):
    return (255, 246, 200) if face == 'front' else CROMO


def madera(face, x, y, w, h):
    return m.roble(face, x, y, w, h)


def caja_verduras(face, x, y, w, h):
    if face == 'top':
        colores = [(232, 128, 40), (200, 60, 50), (90, 160, 60), (230, 200, 80)]
        return colores[(x // 2 + (y // 2) * 3) % 4] if (x + y) % 2 else m.lum(colores[(x // 2) % 4], 0.8)
    return m.roble(face, x, y, w, h) if y % 3 else m.ROBLE_OSC


def caja_armas(face, x, y, w, h):
    if face in ('front', 'back', 'right', 'left') and y in (2, 3) and 1 < x < w - 2:
        return (220, 210, 170) if x % 3 else (60, 64, 40)   # letras de plantilla
    return m.oliva(face, x, y, w, h)


def costal(face, x, y, w, h):
    return (186, 160, 112) if (x + y) % 2 else (166, 140, 96)


def toldo(face, x, y, w, h):
    franja = (x // 3) % 2 if face in ('top', 'bottom', 'front', 'back') else (y // 3) % 2
    c = ROJO if franja else BLANCO
    if face == 'bottom':
        return m.lum(c, 0.8)
    return c


def borla(face, x, y, w, h):
    if face in ('front', 'back') and y == h - 1 and x % 2:
        return None if False else m.lum(ROJO, 0.8)
    return toldo(face, x, y, w, h)


def poste(face, x, y, w, h):
    return CROMO_OSC if y % 4 else CROMO


def letrero(face, x, y, w, h):
    if face in ('front', 'back'):
        # "? ? ?" en amarillo sobre morado
        pat = ['.XX.', 'X..X', '...X', '..X.', '..X.', '....', '..X.']
        if 1 <= y <= 7 and x >= 1:
            col = (x - 1) % 6
            if col < 4:
                return AMARILLO if pat[y - 1][col] == 'X' else MORADO
        return MORADO if 0 < y < h - 1 and 0 < x < w - 1 else AMARILLO
    return MORADO


def foco(face, x, y, w, h):
    return (255, 220, 140)


def construir():
    c = Creature('geometry.harvest_crops.camioneta', 512, 256, 17)
    c.bone('camioneta', [0, 0, 0])
    # ---- el chasis y las salpicaderas
    c.part('camioneta', [-15, 5, -40], [30, 4, 76], m.negro)
    for z in (-34, 14):
        c.part('camioneta', [-18, 9, z], [36, 3, 16], pintura)           # salpicaderas
    # ---- el cofre, la parrilla, los faros y la defensa
    c.part('camioneta', [-17, 10, -41], [34, 11, 22], pintura)
    c.part('camioneta', [-16, 21, -41], [32, 1, 20], pintura)
    c.part('camioneta', [-11, 11, -41.6], [22, 8, 1], parrilla)
    c.part('camioneta', [-18, 6, -44], [36, 3.5, 3], cromo)              # defensa de enfrente
    c.part('camioneta', [-18, 6, 34.5], [36, 3.5, 3], cromo)              # defensa de atrás
    c.bone('luces', [0, 15, -41])
    c.part('luces', [-16, 14, -41.8], [4, 4, 1], faro)
    c.part('luces', [12, 14, -41.8], [4, 4, 1], faro)
    c.part('luces', [-17, 11, 35.2], [3, 3, 0.5], m.liso((230, 40, 30)))  # calaveras de atrás
    c.part('luces', [14, 11, 35.2], [3, 3, 0.5], m.liso((230, 40, 30)))
    c.glow('luces')
    # ---- la cabina con su techo blanco, ventanas y espejos
    c.part('camioneta', [-17, 10, -19], [34, 14, 19], pintura)
    c.part('camioneta', [-16, 24, -18], [32, 10, 17], pintura)
    c.part('camioneta', [-16.5, 34, -18.5], [33, 2, 18], techo)
    c.part('camioneta', [-14, 24.5, -19.2], [28, 9, 1], vidrio)           # parabrisas
    c.part('camioneta', [-16.6, 25, -16], [1, 8, 13], vidrio)            # ventanas de los lados
    c.part('camioneta', [15.6, 25, -16], [1, 8, 13], vidrio)
    c.part('camioneta', [-12, 25, -1.4], [24, 7, 1], vidrio)             # la de atrás
    c.part('camioneta', [-20, 24, -16], [3, 3, 1], cromo)                # espejos
    c.part('camioneta', [17, 24, -16], [3, 3, 1], cromo)
    c.part('camioneta', [-17.4, 17, -12], [1, 1, 3], cromo)              # manijas
    c.part('camioneta', [16.4, 17, -12], [1, 1, 3], cromo)
    # ---- la caja (piso y paredes)
    c.part('camioneta', [-17, 10, 0], [34, 2, 34], madera)
    c.part('camioneta', [-17, 12, 0], [2, 9, 34], pintura)
    c.part('camioneta', [15, 12, 0], [2, 9, 34], pintura)
    c.part('camioneta', [-15, 12, 0], [30, 9, 2], pintura)
    # ---- lo que lleva: cajas de verduras y de armas, un costal
    c.part('camioneta', [-14, 12, 3], [9, 6, 9], caja_verduras)
    c.part('camioneta', [-14, 18, 4], [8, 5, 7], caja_armas)
    c.part('camioneta', [5, 12, 3], [9, 7, 12], caja_armas)
    c.part('camioneta', [-13, 12, 14], [7, 5, 9], costal)
    # ---- la compuerta (se baja y queda de mostrador)
    c.bone('compuerta', [0, 12, 34], 'camioneta')
    c.part('compuerta', [-17, 12, 32.5], [34, 9, 1.5], pintura)
    c.part('compuerta', [-6, 15, 34.1], [12, 3, 0.5], m.liso(BLANCO))      # la placa de la marca
    # ---- el toldo con sus postes (sube al abrir) y el letrero
    c.bone('toldo', [0, 12, 17], 'camioneta')
    for (x, z) in ((-16, 1), (15, 1), (-16, 32), (15, 32)):
        c.part('toldo', [x, 12, z], [1, 24, 1], poste)
    c.part('toldo', [-19, 36, -2], [38, 1.5, 38], toldo)
    c.part('toldo', [-19, 33, 35.5], [38, 3, 0.5], borla)                 # la orilla con picos
    c.part('toldo', [-19.5, 33, -2], [0.5, 3, 38], borla)
    c.part('toldo', [19, 33, -2], [0.5, 3, 38], borla)
    c.part('toldo', [-12, 37.5, 16], [24, 9, 1], letrero)
    c.part('toldo', [-0.5, 31, 30], [1, 5, 1], poste)                     # el foquito que cuelga
    c.bone('foco', [0, 30, 30.5], 'toldo')
    c.part('foco', [-1, 29, 29.5], [2, 2, 2], foco)
    c.glow('foco')
    # ---- las ruedas
    for (nombre, x, z) in (('rueda_di', -17, -26), ('rueda_dd', 13, -26), ('rueda_ti', -17, 22), ('rueda_td', 13, 22)):
        c.bone(nombre, [x + 2, 6, z], 'camioneta')
        c.part(nombre, [x, 0, z - 6], [4, 12, 12], llanta)
    c.build(os.path.join(A, 'geo', 'camioneta.geo.json'), os.path.join(A, 'textures', 'entity', 'camioneta.png'))
    an = []
    # cerrada (manejando): el toldo abajo, metido en la caja; la compuerta arriba
    a = Anim('cerrada', 1.0, True)
    a.scale('toldo', {0.0: ([1, 0.42, 1], 'linear'), 1.0: ([1, 0.42, 1], 'linear')})
    a.pos('camioneta', {0.0: ([0, 0, 0], 'catmullrom'), 0.5: ([0, 0.15, 0], 'catmullrom'), 1.0: ([0, 0, 0], 'catmullrom')})
    an.append(a)
    # abrir: sube el toldo y se baja la compuerta (se queda así)
    a = Anim('abrir', 1.8, 'hold')
    a.scale('toldo', {0.0: ([1, 0.42, 1], 'linear'), 0.3: ([1, 0.42, 1], 'linear'), 1.3: ([1, 1.06, 1], 'easeOutQuad'),
                      1.5: ([1, 1, 1], 'easeInOutSine')})
    a.rot('compuerta', {0.0: ([0, 0, 0], 'linear'), 0.9: ([0, 0, 0], 'linear'), 1.5: ([-96, 0, 0], 'easeInQuad'), 1.8: ([-90, 0, 0], 'easeOutQuad')})
    an.append(a)
    # cerrar: baja el toldo y sube la compuerta
    a = Anim('cerrar', 1.4, 'hold')
    a.rot('compuerta', {0.0: ([-90, 0, 0], 'linear'), 0.5: ([0, 0, 0], 'easeInQuad')})
    a.scale('toldo', {0.0: ([1, 1, 1], 'linear'), 0.5: ([1, 1, 1], 'linear'), 1.4: ([1, 0.42, 1], 'easeInOutSine')})
    an.append(a)
    # abierta: el foquito se mece
    a = Anim('abierta', 3.0, True)
    a.rot('compuerta', {0.0: ([-90, 0, 0], 'linear'), 3.0: ([-90, 0, 0], 'linear')})
    a.rot('foco', {0.0: ([0, 0, -6], 'catmullrom'), 1.5: ([0, 0, 6], 'catmullrom'), 3.0: ([0, 0, -6], 'catmullrom')})
    an.append(a)
    save_anims('camioneta', an, os.path.join(A, 'animations', 'camioneta.animation.json'))
    print('camioneta lista')


if __name__ == '__main__':
    construir()
