#!/usr/bin/env python3
"""Los cuervos de la granja: un modelo (geo/cuervo.geo.json), sus animaciones y una textura por tipo.

- cuervo: negro con brillo azul y morado en las plumas (como los de verdad), ojos ámbar, pico gris oscuro.
- cuervo_ladron: corneja gris con cabeza, alas y cola negras, antifaz de bandido y pañuelo rojo al cuello.
- cuervo_blindado: casi negro, con cicatriz, ojos rojos; casco de hierro con pincho y nasal, y pechera remachada.
- cuervito: pichón pardo, plumón gris que se le sale por todos lados, ojos grandes y pico con la comisura amarilla.

Huesos: root, body, head, pico, pico_bajo, wing_r(_tip), wing_l(_tip), tail, leg_r, leg_l, y las cosas que se esconden según el tipo:
casco, pechera, botin (lo que se roba), panuelo (solo el ladrón lo pinta).
Animaciones: fly, glide, peck, caw, hurt, death, idle.

Uso: python3 harvest_crops/herramientas/cuervos.py"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
from geo import Anim, Creature, save_anims  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
S = 'easeInOutSine'
C = 'catmullrom'


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def cyc(vals, length, phase=0.0, ease=C):
    n = len(vals)
    out = {}
    for i, v in enumerate(vals):
        t = ((i / n + phase) % 1.0) * length
        out[round(t, 4)] = (v, ease)
    first = min(out)
    if first > 0:
        last = max(out)
        out[0.0] = out[last] if (length - last) < first else out[first]
    out[length] = out[0.0]
    return out


# ================================================================ paletas por tipo
TIPOS = {
    'cuervo': dict(cuerpo=(26, 26, 34), brillo=(54, 60, 104), brillo2=(78, 58, 112), pecho=(20, 20, 26), cabeza=(24, 24, 32),
                   ala=(22, 22, 30), punta=(16, 16, 22), pico=(44, 44, 50), pico2=(70, 70, 78), ojo=(236, 176, 40), pata=(36, 34, 38)),
    'cuervo_ladron': dict(cuerpo=(128, 128, 136), brillo=(150, 150, 158), brillo2=(112, 112, 122), pecho=(146, 146, 152),
                          cabeza=(30, 30, 36), ala=(24, 24, 30), punta=(18, 18, 22), pico=(40, 40, 46), pico2=(66, 66, 74),
                          ojo=(250, 230, 120), pata=(34, 32, 36), antifaz=True),
    'cuervo_blindado': dict(cuerpo=(20, 18, 24), brillo=(40, 34, 60), brillo2=(60, 30, 40), pecho=(16, 14, 18), cabeza=(18, 16, 22),
                            ala=(18, 16, 22), punta=(12, 10, 14), pico=(54, 50, 50), pico2=(84, 78, 76), ojo=(230, 40, 30),
                            pata=(40, 36, 36), cicatriz=True),
    'cuervito': dict(cuerpo=(56, 46, 42), brillo=(78, 66, 58), brillo2=(66, 60, 70), pecho=(84, 74, 68), cabeza=(50, 42, 40),
                     ala=(44, 38, 36), punta=(34, 30, 30), pico=(70, 62, 58), pico2=(110, 98, 90), ojo=(246, 214, 60),
                     pata=(70, 60, 56), plumon=True),
}

HIERRO, HIERRO_OSC, HIERRO_CLARO = (176, 180, 188), (112, 116, 126), (226, 230, 236)
OXIDO = (150, 86, 46)
ROJO, ROJO_OSC = (196, 36, 40), (130, 20, 26)
ZANAHORIA, ZANAHORIA_OSC, HOJA = (236, 130, 30), (196, 96, 18), (70, 160, 50)


def pinturas(nombre):
    P = TIPOS[nombre]

    def plumas(face, x, y, w, h, base, brillo, brillo2):
        """Plumas: hileras con borde más claro y el brillo tornasol arriba."""
        if face == 'bottom':
            return mix(base, (0, 0, 0), 0.25)
        fila = (y + (x // 2)) % 3
        c = base
        if face == 'top':
            c = brillo if (x + y) % 4 else brillo2
        elif fila == 0:
            c = mix(base, brillo, 0.55)
        elif (x * 7 + y * 3) % 11 == 0:
            c = brillo2
        if P.get('plumon') and (x * 5 + y * 9) % 13 == 0:
            c = (150, 146, 140)       # plumón gris que se sale
        return c

    def cuerpo(face, x, y, w, h):
        if face == 'bottom':
            return P['pecho']
        if face == 'front':
            # el pecho: plumas del cuello más largas (hirsutas)
            return P['pecho'] if (x + y) % 3 else mix(P['pecho'], P['brillo'], 0.5)
        return plumas(face, x, y, w, h, P['cuerpo'], P['brillo'], P['brillo2'])

    def pechito(face, x, y, w, h):
        if face in ('front', 'bottom'):
            c = P['pecho']
            if P.get('plumon') and (x + y) % 3 == 0:
                c = (156, 150, 144)
            return c if (x * 3 + y) % 5 else mix(c, P['brillo'], 0.4)
        return plumas(face, x, y, w, h, P['cuerpo'], P['brillo'], P['brillo2'])

    def cabeza(face, x, y, w, h):
        base = P['cabeza']
        if face in ('right', 'left'):
            # el ojo de lado (cerca del pico, que va hacia -z: en 'right' el frente queda a la izquierda de la cara)
            ex = 1 if face == 'right' else w - 2
            ey = 1
            if P.get('antifaz') and y <= 2:
                c = (10, 10, 12)
                if y == 0 or (face == 'right' and x == 0) or (face == 'left' and x == w - 1):
                    c = (240, 240, 236)       # orilla blanca del antifaz
            else:
                c = plumas(face, x, y, w, h, base, P['brillo'], P['brillo2'])
            if P.get('plumon'):
                # ojos grandes del pichón: 2x2 oscuros con un brillito
                x0 = ex if face == 'left' else ex
                if x0 - (1 if face == 'left' else 0) <= x <= x0 + (0 if face == 'left' else 1) and ey <= y <= ey + 1:
                    return (250, 250, 255) if (y == ey and x == (x0 + 1 if face == 'right' else x0 - 1)) else (40, 52, 70)
            elif x == ex and y == ey:
                return P['ojo']
            if P.get('cicatriz') and face == 'right' and x == ex + 1 and y in (0, 1, 2):
                return (120, 90, 96)
            return c
        if face == 'front':
            if P.get('antifaz') and y <= 2:
                return (10, 10, 12) if 0 < y else (240, 240, 236)
            return base
        if face == 'top':
            return mix(base, P['brillo'], 0.35) if (x + y) % 3 else base
        return base

    def garganta(face, x, y, w, h):
        # plumas del cuello hirsutas (con picos sueltos abajo)
        if face == 'bottom':
            return None if (x % 2) else mix(P['pecho'], (0, 0, 0), 0.2)
        if face in ('front', 'right', 'left') and y == h - 1 and x % 2:
            return None
        return P['pecho'] if (x + y) % 2 else mix(P['pecho'], P['brillo'], 0.4)

    def pico(face, x, y, w, h):
        if face == 'top':
            return P['pico2']
        if face == 'bottom':
            return mix(P['pico'], (0, 0, 0), 0.3)
        if P.get('plumon') and face in ('right', 'left') and ((face == 'right' and x >= w - 1) or (face == 'left' and x == 0)):
            return (240, 206, 80)          # comisura amarilla del pichón
        return P['pico'] if (x + y) % 3 else P['pico2']

    def ala(tip):
        def f(face, x, y, w, h):
            if face in ('top', 'bottom'):
                # rémiges: tiras a lo largo del ala (x), con muescas en la orilla de atrás (y alto) de la punta
                if tip and y >= h - 2 and x % 2 == 1:
                    return None
                if tip and x <= 1 and y >= h - 3 and y % 2 == 0:
                    return None
                c = P['ala'] if (x // 2) % 2 == 0 else mix(P['ala'], P['brillo'], 0.45)
                if tip:
                    c = mix(c, P['punta'], 0.5)
                if face == 'top' and (x + y * 3) % 7 == 0:
                    c = P['brillo2']
                if face == 'bottom':
                    c = mix(c, (90, 90, 96), 0.18)
                return c
            return P['punta']
        return f

    def cola(face, x, y, w, h):
        if face in ('top', 'bottom'):
            if y >= h - 1 and x % 2 == 0:
                return None
            if y >= h - 2 and (x == 0 or x == w - 1):
                return None
            c = P['ala'] if x % 2 else mix(P['ala'], P['brillo'], 0.4)
            return c if face == 'top' else mix(c, (0, 0, 0), 0.2)
        return P['punta']

    def pata(face, x, y, w, h):
        return P['pata'] if (y % 2) else mix(P['pata'], (90, 86, 86), 0.4)

    def hierro(face, x, y, w, h):
        if face == 'top':
            c = HIERRO_CLARO if (x + y) % 5 else HIERRO
        elif face == 'bottom':
            c = HIERRO_OSC
        else:
            c = HIERRO if (x + y) % 4 else HIERRO_CLARO
            if y == h - 1:
                c = HIERRO_OSC
        if (x * 3 + y * 7) % 17 == 0:
            c = OXIDO
        return c

    def pechera(face, x, y, w, h):
        c = hierro(face, x, y, w, h)
        if face == 'front' and (x in (1, w - 2)) and (y in (1, h - 2)):
            return HIERRO_CLARO   # remaches
        if face == 'front' and y == h // 2:
            return HIERRO_OSC
        return c

    def zanahoria(face, x, y, w, h):
        if face in ('right', 'left', 'top', 'bottom'):
            if (face == 'right' and x >= w - 1) or (face == 'left' and x == 0):
                return HOJA
            return ZANAHORIA if (x + y) % 2 else ZANAHORIA_OSC
        if face == 'back':
            return HOJA
        return ZANAHORIA_OSC

    def panuelo(face, x, y, w, h):
        if not nombre == 'cuervo_ladron':
            return None
        c = ROJO if (x + y) % 3 else ROJO_OSC
        if (x * 3 + y * 5) % 7 == 0:
            c = (240, 230, 220)    # topitos blancos
        return c

    return dict(cuerpo=cuerpo, pechito=pechito, cabeza=cabeza, garganta=garganta, pico=pico, ala=ala, cola=cola, pata=pata,
                hierro=hierro, pechera=pechera, zanahoria=zanahoria, panuelo=panuelo)


def modelo(nombre):
    p = pinturas(nombre)
    c = Creature('geometry.harvest_crops.cuervo', 128, 64, seed={'cuervo': 3, 'cuervo_ladron': 4, 'cuervo_blindado': 5, 'cuervito': 6}[nombre])
    c.bone('root', [0, 0, 0])
    c.bone('body', [0, 6, 0], 'root')
    c.part('body', [-2.5, 4, -4], [5, 5, 9], p['cuerpo'])                      # cuerpo
    c.part('body', [-2, 3.4, -4.6], [4, 4, 3], p['pechito'])                    # pecho abombado
    c.part('body', [-2, 8.6, -3], [4, 0.6, 6], p['cuerpo'])                     # lomo
    # pechera (blindado)
    c.bone('pechera', [0, 6, -4], 'body')
    c.part('pechera', [-2.8, 3.1, -5.1], [5.6, 4.6, 3.2], p['pechera'])
    # cabeza y pico
    c.bone('head', [0, 8.2, -4], 'body')
    c.part('head', [-2, 7.2, -8.6], [4, 4, 4.6], p['cabeza'])
    c.part('head', [-1.6, 6.2, -7.6], [3.2, 1.4, 3], p['garganta'])            # plumas hirsutas del cuello
    c.bone('pico', [0, 8.8, -8.6], 'head')
    c.part('pico', [-0.8, 8.3, -11.8], [1.6, 1.4, 3.3], p['pico'])
    c.part('pico', [-0.5, 8.0, -12.6], [1.0, 1.0, 1.0], p['pico'])               # la punta curvada
    c.bone('pico_bajo', [0, 8.2, -8.6], 'head')
    c.part('pico_bajo', [-0.65, 7.6, -11.2], [1.3, 0.7, 2.7], p['pico'])
    # casco (blindado)
    c.bone('casco', [0, 11.2, -6.3], 'head')
    c.part('casco', [-2.4, 10.4, -8.9], [4.8, 1.4, 5.2], p['hierro'])
    c.part('casco', [-0.5, 11.8, -7.0], [1, 1.6, 1], p['hierro'])                # pincho
    c.part('casco', [-0.4, 8.6, -9.2], [0.8, 2.2, 0.6], p['hierro'])             # nasal
    c.part('casco', [-2.5, 8.8, -6.0], [0.4, 1.8, 2.0], p['hierro'])             # orejeras
    c.part('casco', [2.1, 8.8, -6.0], [0.4, 1.8, 2.0], p['hierro'])
    # lo robado (en el pico)
    c.bone('botin', [0, 8.0, -12], 'head')
    c.part('botin', [-0.55, 7.3, -14.6], [1.1, 1.1, 4.2], p['zanahoria'], rotation=[0, 75, 0], pivot=[0, 7.8, -12.4])
    # pañuelo del ladrón
    c.bone('panuelo', [0, 7.2, -6], 'body')
    c.part('panuelo', [-2.3, 6.4, -6.4], [4.6, 1.5, 1.6], p['panuelo'])
    c.part('panuelo', [-1.2, 5.0, -6.3], [2.4, 1.4, 0.5], p['panuelo'])
    # alas
    for lado, s in (('r', -1), ('l', 1)):
        c.bone(f'wing_{lado}', [2.4 * s, 8.4, -2.6], 'body')
        x0 = -9.6 if s < 0 else 2.4
        c.part(f'wing_{lado}', [x0, 8.0, -4.2], [7.2, 1, 7.2], p['ala'](False))
        c.bone(f'wing_{lado}_tip', [9.6 * s, 8.4, -2.6], f'wing_{lado}')
        x1 = -17.6 if s < 0 else 9.6
        c.part(f'wing_{lado}_tip', [x1, 8.2, -3.8], [8, 0.6, 6.4], p['ala'](True))
        c.bone(f'leg_{lado}', [1.2 * s, 4.2, 0.2], 'body')
        c.part(f'leg_{lado}', [1.2 * s - 0.4, 0.6, -0.2], [0.8, 3.6, 0.8], p['pata'])
        c.part(f'leg_{lado}', [1.2 * s - 0.8, 0, -2.0], [1.6, 0.6, 2.6], p['pata'])          # dedos
        c.part(f'leg_{lado}', [1.2 * s - 0.3, 0, 0.5], [0.6, 0.6, 1.0], p['pata'])            # dedo de atrás
    c.bone('tail', [0, 6.6, 4.8], 'body')
    c.part('tail', [-2.2, 6.2, 4.8], [4.4, 0.8, 7], p['cola'])
    return c


def construir():
    for nombre in TIPOS:
        c = modelo(nombre)
        c.build(os.path.join(A, 'geo', 'cuervo.geo.json'), os.path.join(A, 'textures', 'entity', nombre + '.png'))

    an = []
    L = 0.42
    a = Anim('fly', L, True)
    a.rot('wing_r', cyc([[0, 0, 46], [0, 0, 8], [0, 0, -44], [0, 0, -6]], L)).rot('wing_l', cyc([[0, 0, -46], [0, 0, -8], [0, 0, 44], [0, 0, 6]], L))
    a.rot('wing_r_tip', cyc([[0, 0, -12], [0, 0, 22], [0, 0, 20], [0, 0, -18]], L)).rot('wing_l_tip', cyc([[0, 0, 12], [0, 0, -22], [0, 0, -20], [0, 0, 18]], L))
    a.pos('body', cyc([[0, -0.9, 0], [0, 0.9, 0]], L, 0.25))
    a.rot('body', cyc([[4, 0, 0], [-2, 0, 0]], L, 0.25))
    a.rot('tail', cyc([[-8, 0, 0], [5, 0, 0]], L))
    a.rot('leg_r', [70, 0, 0]).rot('leg_l', [70, 0, 0])
    a.rot('head', cyc([[-6, 0, 0], [-1, 0, 0]], L, 0.25))
    an.append(a)

    a = Anim('glide', 2.4, True)
    a.rot('wing_r', cyc([[0, 0, 6], [0, 0, -3]], 2.4)).rot('wing_l', cyc([[0, 0, -6], [0, 0, 3]], 2.4))
    a.rot('wing_r_tip', cyc([[0, 0, 10], [0, 0, 3]], 2.4)).rot('wing_l_tip', cyc([[0, 0, -10], [0, 0, -3]], 2.4))
    a.rot('leg_r', [76, 0, 0]).rot('leg_l', [76, 0, 0])
    a.rot('body', cyc([[6, 0, -7], [6, 0, 7]], 2.4))
    a.rot('tail', cyc([[-4, 0, 0], [-1, 0, 0]], 2.4))
    a.rot('head', [-8, 0, 0])
    an.append(a)

    # picotear el cultivo: inclinado, alas plegadas, la cabeza baja y sube
    a = Anim('peck', 0.6, True)
    a.rot('body', {0: ([22, 0, 0], S), 0.3: ([28, 0, 0], S), 0.6: ([22, 0, 0], S)})
    a.pos('body', [0, -1.0, 0])
    a.rot('head', {0: ([10, 0, 0], S), 0.12: ([58, 0, 0], 'easeInQuad'), 0.22: ([46, 6, 0], S), 0.36: ([62, -4, 0], 'easeInQuad'),
                   0.5: ([12, 0, 0], S), 0.6: ([10, 0, 0], S)})
    a.rot('pico_bajo', {0: [0, 0, 0], 0.14: ([12, 0, 0], S), 0.24: [0, 0, 0], 0.38: ([12, 0, 0], S), 0.5: [0, 0, 0], 0.6: [0, 0, 0]})
    a.rot('wing_r', [0, 82, -12]).rot('wing_l', [0, -82, 12])
    a.rot('wing_r_tip', [0, 10, -4]).rot('wing_l_tip', [0, -10, 4])
    a.rot('leg_r', [-18, 0, 0]).rot('leg_l', [-18, 0, 0])
    a.rot('tail', {0: ([-26, 0, 0], S), 0.3: ([-32, 0, 0], S), 0.6: ([-26, 0, 0], S)})
    an.append(a)

    # posado
    a = Anim('idle', 3.0, True)
    a.rot('body', [-16, 0, 0])
    a.rot('head', {0: ([16, 0, 0], C), 1.0: ([16, 28, 0], C), 1.8: ([12, -24, 0], C), 3.0: ([16, 0, 0], C)})
    a.rot('wing_r', [0, 82, -10]).rot('wing_l', [0, -82, 10])
    a.rot('wing_r_tip', [0, 10, -4]).rot('wing_l_tip', [0, -10, 4])
    a.rot('leg_r', [16, 0, 0]).rot('leg_l', [16, 0, 0])
    a.rot('tail', {0: ([20, 0, 0], C), 1.5: ([24, 0, 0], C), 3.0: ([20, 0, 0], C)})
    an.append(a)

    # graznar: estira el cuello, abre el pico y esponja las plumas
    a = Anim('caw', 0.9, False)
    a.rot('head', {0: [0, 0, 0], 0.15: ([-28, 0, 0], 'easeOutQuad'), 0.3: ([-10, 0, 0], S), 0.45: ([-30, 0, 0], 'easeOutQuad'),
                   0.65: ([-8, 0, 0], S), 0.9: [0, 0, 0]})
    a.rot('pico_bajo', {0: [0, 0, 0], 0.12: ([30, 0, 0], 'easeOutQuad'), 0.28: ([6, 0, 0], S), 0.42: ([32, 0, 0], 'easeOutQuad'),
                        0.62: ([4, 0, 0], S), 0.9: [0, 0, 0]})
    a.scale('body', {0: [1, 1, 1], 0.2: ([1.08, 1.1, 1.02], S), 0.6: ([1.06, 1.08, 1.0], S), 0.9: [1, 1, 1]})
    a.rot('tail', {0: [0, 0, 0], 0.2: ([-14, 0, 0], S), 0.9: [0, 0, 0]})
    an.append(a)

    a = Anim('hurt', 0.35, False)
    a.rot('body', {0: [0, 0, 0], 0.07: ([-14, 0, 18], 'easeOutQuad'), 0.35: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.07: ([-20, 10, 0], 'easeOutQuad'), 0.35: [0, 0, 0]})
    a.rot('wing_r', {0: [0, 0, 0], 0.08: ([0, 0, 40], 'easeOutQuad'), 0.35: [0, 0, 0]})
    a.rot('wing_l', {0: [0, 0, 0], 0.08: ([0, 0, -40], 'easeOutQuad'), 0.35: [0, 0, 0]})
    an.append(a)

    # derribado: da vueltas, las alas se le abren y cae panza arriba
    a = Anim('death', 1.0, 'hold')
    a.rot('root', {0: [0, 0, 0], 0.25: ([30, 0, 120], 'easeOutQuad'), 0.7: ([10, 0, 175], S), 1.0: [0, 0, 180]})
    a.pos('root', {0: [0, 0, 0], 0.7: ([0, 6, 0], S), 1.0: [0, 6, 0]})
    a.rot('wing_r', {0: [0, 0, 0], 0.2: ([0, 0, 60], 'easeOutQuad'), 0.5: ([0, 0, 20], S), 1.0: [0, 0, 35]})
    a.rot('wing_l', {0: [0, 0, 0], 0.2: ([0, 0, -60], 'easeOutQuad'), 0.5: ([0, 0, -20], S), 1.0: [0, 0, -35]})
    a.rot('head', {0: [0, 0, 0], 0.4: ([30, 0, 20], S), 1.0: [40, 0, 20]})
    a.rot('leg_r', {0: [0, 0, 0], 0.5: ([-40, 0, 0], S), 1.0: [-40, 0, 0]})
    a.rot('leg_l', {0: [0, 0, 0], 0.5: ([-30, 0, 0], S), 1.0: [-30, 0, 0]})
    an.append(a)
    save_anims('cuervo', an, os.path.join(A, 'animations', 'cuervo.animation.json'))
    print('cuervos listos')


if __name__ == '__main__':
    construir()
