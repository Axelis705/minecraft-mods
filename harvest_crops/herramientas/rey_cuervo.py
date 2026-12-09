#!/usr/bin/env python3
"""El Rey Cuervo (jefe de la oleada 5): un cuervo enorme y viejo, negro con brillo morado, corona de oro con piedras que brillan,
capa morada con cuello de armiño que ondea, ojos rojos que brillan, cicatriz en el pico, anillos de oro en las patas y tres plumas
largas en la cola. Modelo, textura (rey_cuervo.png y rey_cuervo_furia.png para la última fase) y animaciones.

Huesos: root, body, head, pico, pico_bajo, corona, ojos, collar, capa, capa_bajo, wing_r(_tip), wing_l(_tip), tail, leg_r, leg_l.
Animaciones: fly, glide, idle, caw, entrada, picada, invocar, plumas, tormenta, robo, hurt, death.

Uso: python3 harvest_crops/herramientas/rey_cuervo.py"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
from geo import Anim, Creature, save_anims  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
S = 'easeInOutSine'
C = 'catmullrom'
OUT = 'easeOutQuad'
IN = 'easeInQuad'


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


def paleta(furia):
    """furia: 0 normal, 1 furioso (brillo rojo), 2 último vuelo (brillo de brasa y capa negra con oro)."""
    brillo = [(70, 44, 110), (120, 30, 40), (200, 110, 30)][furia]
    brillo2 = [(46, 60, 120), (160, 60, 30), (255, 180, 60)][furia]
    capa = [(96, 30, 120), (130, 20, 30), (30, 20, 24)][furia]
    capa_osc = [(64, 18, 84), (90, 12, 20), (16, 10, 12)][furia]
    return dict(
        cuerpo=(22, 20, 30), brillo=brillo, brillo2=brillo2, pecho=(16, 14, 22), ala=(20, 18, 28), punta=(12, 10, 16), pico=(52, 50, 54),
        pico2=(90, 86, 90), ojo=[(255, 40, 30), (255, 150, 40), (255, 240, 120)][furia],
        oro=(230, 180, 60), oro_osc=(170, 118, 30), oro_claro=(255, 230, 140), capa=capa, capa_osc=capa_osc,
        armino=(244, 240, 232), gema_r=(230, 30, 50), gema_a=(60, 120, 255),
    )


def pinturas(furia):
    P = paleta(furia)

    def plumas(face, x, y, w, h, base):
        if face == 'bottom':
            return mix(base, (0, 0, 0), 0.25)
        c = base
        if face == 'top':
            c = P['brillo'] if (x + y) % 4 else P['brillo2']
        elif (y + x // 2) % 3 == 0:
            c = mix(base, P['brillo'], 0.5)
        elif (x * 7 + y * 3) % 11 == 0:
            c = P['brillo2']
        if (x * 13 + y * 7) % 29 == 0:
            c = (90, 88, 96)       # plumas grises de viejo
        return c

    def cuerpo(face, x, y, w, h):
        if face in ('front', 'bottom'):
            return P['pecho'] if (x + y) % 3 else mix(P['pecho'], P['brillo'], 0.5)
        return plumas(face, x, y, w, h, P['cuerpo'])

    def cabeza(face, x, y, w, h):
        if face in ('right', 'left'):
            ex = 1 if face == 'right' else w - 2
            if y == 2 and abs(x - ex) <= 0:
                return (10, 6, 8)
            return plumas(face, x, y, w, h, P['cuerpo'])
        return plumas(face, x, y, w, h, P['cuerpo'])

    def ojo(face, x, y, w, h):
        return P['ojo'] if face in ('right', 'left') else None

    def pico(face, x, y, w, h):
        if face == 'top':
            if x == w // 2 and 1 <= y <= 3:
                return (150, 140, 140)     # la cicatriz
            return P['pico2']
        if face == 'bottom':
            return mix(P['pico'], (0, 0, 0), 0.3)
        return P['pico'] if (x + y) % 3 else P['pico2']

    def oro(face, x, y, w, h):
        if face == 'top':
            return P['oro_claro'] if (x + y) % 3 else P['oro']
        if face == 'bottom':
            return P['oro_osc']
        return P['oro'] if y else P['oro_claro']

    def corona(face, x, y, w, h):
        if face in ('front', 'back', 'right', 'left'):
            # puntas: dientes arriba (transparente entre picos)
            if y == 0 and x % 2 == 1:
                return None
            if y == h - 1:
                return P['oro_osc']
        return oro(face, x, y, w, h)

    def gema(c):
        def f(face, x, y, w, h):
            return (255, 255, 255) if (x == 0 and y == 0 and face == 'front') else c
        return f

    def ala(tip):
        def f(face, x, y, w, h):
            if face in ('top', 'bottom'):
                if tip and y >= h - 2 and x % 2 == 1:
                    return None
                if tip and x <= 2 and y >= h - 4 and (y + x) % 2 == 0:
                    return None
                c = P['ala'] if (x // 2) % 2 == 0 else mix(P['ala'], P['brillo'], 0.5)
                if tip:
                    c = mix(c, P['punta'], 0.4)
                if face == 'bottom':
                    c = mix(c, (80, 76, 90), 0.2)
                return c
            return P['punta']
        return f

    def cola(face, x, y, w, h):
        if face in ('top', 'bottom'):
            if y >= h - 1 and x % 2 == 0:
                return None
            c = P['ala'] if x % 2 else mix(P['ala'], P['brillo'], 0.6)
            if y >= h - 3:
                c = mix(c, P['brillo2'], 0.4)
            return c
        return P['punta']

    def pata(face, x, y, w, h):
        return (44, 40, 44) if y % 2 else (70, 64, 70)

    def capa(face, x, y, w, h):
        if face in ('front', 'back', 'right', 'left', 'top', 'bottom'):
            c = P['capa'] if (x + y) % 5 else P['capa_osc']
            if (x + y * 2) % 9 == 0:
                c = mix(P['capa'], P['oro'], 0.35)        # bordado
            if face in ('back',) and y >= h - 1:
                return P['oro']                            # orilla dorada
            return c
        return P['capa']

    def armino(face, x, y, w, h):
        if (x * 3 + y * 5) % 7 == 0:
            return (20, 20, 24)    # las colitas negras del armiño
        return P['armino']

    return dict(cuerpo=cuerpo, cabeza=cabeza, ojo=ojo, pico=pico, oro=oro, corona=corona, gema=gema, ala=ala, cola=cola, pata=pata,
                capa=capa, armino=armino, P=P)


def modelo(furia):
    p = pinturas(furia)
    P = p['P']
    c = Creature('geometry.harvest_crops.rey_cuervo', 128, 128, seed=55)
    c.bone('root', [0, 0, 0])
    c.bone('body', [0, 7, 0], 'root')
    c.part('body', [-3.2, 4.2, -5], [6.4, 6.4, 11], p['cuerpo'])
    c.part('body', [-2.6, 3.6, -5.8], [5.2, 5, 3.6], p['cuerpo'])               # pecho
    c.part('body', [-2.6, 10.6, -3.6], [5.2, 0.8, 8], p['cuerpo'])              # lomo
    c.bone('collar', [0, 9.6, -4.2], 'body')
    c.part('collar', [-3.6, 8.4, -6.0], [7.2, 2.4, 3.2], p['armino'])           # cuello de armiño
    c.bone('capa', [0, 10.4, -3.0], 'body')
    c.part('capa', [-3.9, 5.2, -2.6], [7.8, 5.6, 7.2], p['capa'])               # sobre la espalda
    c.bone('capa_bajo', [0, 5.6, 4.6], 'capa')
    c.part('capa_bajo', [-4.0, 1.2, 4.0], [8.0, 4.8, 0.8], p['capa'])           # cae por detrás
    # cabeza
    c.bone('head', [0, 10, -5], 'body')
    c.part('head', [-2.6, 8.8, -10.6], [5.2, 5, 5.8], p['cabeza'])
    c.part('head', [-2.0, 7.6, -9.4], [4.0, 1.6, 3.6], p['cuerpo'])             # barba de plumas
    c.bone('ojos', [0, 11, -8], 'head')
    c.part('ojos', [-2.7, 10.6, -9.6], [5.4, 0.8, 0.8], p['ojo'])
    c.glow('ojos')
    c.bone('pico', [0, 10.6, -10.6], 'head')
    c.part('pico', [-1.0, 10.0, -14.6], [2.0, 1.8, 4.2], p['pico'])
    c.part('pico', [-0.7, 9.4, -15.6], [1.4, 1.4, 1.2], p['pico'])
    c.bone('pico_bajo', [0, 9.9, -10.6], 'head')
    c.part('pico_bajo', [-0.85, 9.1, -14.0], [1.7, 0.9, 3.4], p['pico'])
    c.bone('corona', [0, 13.8, -7.7], 'head')
    c.part('corona', [-2.2, 13.8, -9.9], [4.4, 2.2, 4.4], p['corona'])
    c.part('corona', [-0.4, 14.4, -10.0], [0.8, 0.8, 0.2], p['gema'](P['gema_r']))
    c.part('corona', [-2.3, 14.4, -8.1], [0.2, 0.8, 0.8], p['gema'](P['gema_a']))
    c.part('corona', [2.1, 14.4, -8.1], [0.2, 0.8, 0.8], p['gema'](P['gema_a']))
    c.part('corona', [-0.3, 16.0, -8.0], [0.6, 0.9, 0.6], p['oro'])             # la cruz de arriba
    # alas
    for lado, s in (('r', -1), ('l', 1)):
        c.bone(f'wing_{lado}', [3.1 * s, 10.2, -3.0], 'body')
        x0 = -13.1 if s < 0 else 3.1
        c.part(f'wing_{lado}', [x0, 9.7, -5.0], [10, 1.2, 9], p['ala'](False))
        c.bone(f'wing_{lado}_tip', [13.1 * s, 10.2, -3.0], f'wing_{lado}')
        x1 = -24.1 if s < 0 else 13.1
        c.part(f'wing_{lado}_tip', [x1, 9.9, -4.6], [11, 0.8, 8.4], p['ala'](True))
        c.bone(f'leg_{lado}', [1.6 * s, 4.6, 0.4], 'body')
        c.part(f'leg_{lado}', [1.6 * s - 0.6, 0.8, -0.2], [1.2, 4.0, 1.2], p['pata'])
        c.part(f'leg_{lado}', [1.6 * s - 0.75, 2.6, -0.35], [1.5, 0.7, 1.5], p['oro'])     # anillo de oro
        c.part(f'leg_{lado}', [1.6 * s - 1.2, 0, -2.8], [2.4, 0.8, 3.4], p['pata'])          # garras
        c.part(f'leg_{lado}', [1.6 * s - 0.4, 0, 0.8], [0.8, 0.8, 1.4], p['pata'])
    c.bone('tail', [0, 7.6, 5.8], 'body')
    c.part('tail', [-3.0, 7.0, 5.8], [6.0, 1.0, 8.0], p['cola'])
    for k, (dx, largo) in enumerate(((-1.6, 13), (0, 15), (1.6, 13))):
        c.part('tail', [dx - 0.6, 7.3, 12.0], [1.2, 0.4, largo], p['cola'])          # plumas largas
    return c


def pluma():
    """La pluma filosa que lanza el rey (proyectil): cañón claro y barbas negras con brillo morado, punta de acero."""
    c = Creature('geometry.harvest_crops.pluma', 32, 32, seed=9)
    c.bone('pluma', [0, 0, 0])

    def barbas(face, x, y, w, h):
        if face in ('top', 'bottom'):
            if (x == 0 or x == w - 1) and (y + x) % 2 == 0:
                return None
            if y <= 1 and (x == 0 or x == w - 1):
                return None
            return (26, 22, 36) if (x + y) % 3 else (80, 50, 120)
        return (20, 18, 26)
    c.part('pluma', [-1.5, 0.45, -3.5], [3, 0.1, 8], barbas)
    c.part('pluma', [-0.25, 0.3, -4.5], [0.5, 0.4, 10], lambda f, x, y, w, h: (200, 196, 190))
    c.part('pluma', [-0.4, 0.25, -5.4], [0.8, 0.5, 1.2], lambda f, x, y, w, h: (170, 176, 186))
    c.build(os.path.join(A, 'geo', 'pluma.geo.json'), os.path.join(A, 'textures', 'entity', 'pluma.png'))


def construir():
    pluma()
    for furia, nombre in ((0, 'rey_cuervo'), (1, 'rey_cuervo_f2'), (2, 'rey_cuervo_f3')):
        c = modelo(furia)
        c.build(os.path.join(A, 'geo', 'rey_cuervo.geo.json'), os.path.join(A, 'textures', 'entity', nombre + '.png'))
    an = []
    L = 0.7
    a = Anim('fly', L, True)
    a.rot('wing_r', cyc([[0, 0, 44], [0, 0, 6], [0, 0, -40], [0, 0, -6]], L)).rot('wing_l', cyc([[0, 0, -44], [0, 0, -6], [0, 0, 40], [0, 0, 6]], L))
    a.rot('wing_r_tip', cyc([[0, 0, -14], [0, 0, 20], [0, 0, 18], [0, 0, -16]], L)).rot('wing_l_tip', cyc([[0, 0, 14], [0, 0, -20], [0, 0, -18], [0, 0, 16]], L))
    a.pos('body', cyc([[0, -1.4, 0], [0, 1.4, 0]], L, 0.25))
    a.rot('capa', cyc([[8, 0, 0], [18, 0, 0]], L, 0.4)).rot('capa_bajo', cyc([[10, 0, 0], [26, 0, 0]], L, 0.55))
    a.rot('tail', cyc([[-6, 0, 0], [6, 0, 0]], L))
    a.rot('leg_r', [70, 0, 0]).rot('leg_l', [70, 0, 0])
    an.append(a)
    a = Anim('glide', 3.0, True)
    a.rot('wing_r', cyc([[0, 0, 5], [0, 0, -3]], 3.0)).rot('wing_l', cyc([[0, 0, -5], [0, 0, 3]], 3.0))
    a.rot('wing_r_tip', cyc([[0, 0, 8], [0, 0, 2]], 3.0)).rot('wing_l_tip', cyc([[0, 0, -8], [0, 0, -2]], 3.0))
    a.rot('body', cyc([[4, 0, -6], [4, 0, 6]], 3.0))
    a.rot('capa', cyc([[24, 0, 0], [30, 0, 0]], 1.5)).rot('capa_bajo', cyc([[34, 0, 0], [44, 0, 0]], 1.5, 0.3))
    a.rot('leg_r', [76, 0, 0]).rot('leg_l', [76, 0, 0])
    an.append(a)
    a = Anim('idle', 4.0, True)
    a.rot('body', [-14, 0, 0])
    a.rot('head', {0: ([14, 0, 0], C), 1.2: ([10, 30, 0], C), 2.4: ([12, -26, 0], C), 4.0: ([14, 0, 0], C)})
    a.rot('wing_r', [0, 80, -8]).rot('wing_l', [0, -80, 8])
    a.rot('wing_r_tip', [0, 12, -4]).rot('wing_l_tip', [0, -12, 4])
    a.rot('capa', cyc([[-6, 0, 0], [-2, 0, 0]], 4.0)).rot('capa_bajo', cyc([[0, 0, 2], [0, 0, -2]], 2.0))
    a.rot('leg_r', [14, 0, 0]).rot('leg_l', [14, 0, 0])
    a.rot('tail', [18, 0, 0])
    an.append(a)
    a = Anim('caw', 1.2, False)
    a.rot('head', {0: [0, 0, 0], 0.2: ([-34, 0, 0], OUT), 0.9: ([-28, 0, 0], S), 1.2: [0, 0, 0]})
    a.rot('pico_bajo', {0: [0, 0, 0], 0.18: ([38, 0, 0], OUT), 0.9: ([30, 0, 0], S), 1.2: [0, 0, 0]})
    a.scale('collar', {0: [1, 1, 1], 0.25: ([1.15, 1.2, 1.1], S), 1.0: ([1.1, 1.15, 1.05], S), 1.2: [1, 1, 1]})
    a.rot('wing_r', {0: [0, 0, 0], 0.3: ([0, 0, 25], S), 1.2: [0, 0, 0]}).rot('wing_l', {0: [0, 0, 0], 0.3: ([0, 0, -25], S), 1.2: [0, 0, 0]})
    a.sound(0.15, 'harvest_crops:rey.graznido')
    an.append(a)
    # llega: baja, abre las alas enormes, levanta la cabeza y grazna (la corona destella)
    a = Anim('entrada', 3.0, False)
    a.pos('root', {0: [0, 30, 0], 1.0: ([0, 0, 0], OUT), 3.0: [0, 0, 0]})
    a.rot('body', {0: [30, 0, 0], 1.0: ([-20, 0, 0], OUT), 2.2: ([-24, 0, 0], S), 3.0: [0, 0, 0]})
    a.rot('wing_r', {0: [0, 60, -10], 1.0: ([0, 0, 10], OUT), 1.4: ([0, -10, 70], OUT), 2.4: ([0, -10, 64], S), 3.0: [0, 0, 0]})
    a.rot('wing_l', {0: [0, -60, 10], 1.0: ([0, 0, -10], OUT), 1.4: ([0, 10, -70], OUT), 2.4: ([0, 10, -64], S), 3.0: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 1.4: ([-10, 0, 0], S), 1.6: ([-40, 0, 0], OUT), 2.6: ([-36, 0, 0], S), 3.0: [0, 0, 0]})
    a.rot('pico_bajo', {0: [0, 0, 0], 1.55: [0, 0, 0], 1.7: ([40, 0, 0], OUT), 2.5: ([34, 0, 0], S), 2.8: [0, 0, 0]})
    a.rot('capa', {0: [60, 0, 0], 1.0: ([20, 0, 0], OUT), 3.0: [0, 0, 0]})
    a.scale('corona', {0: [1, 1, 1], 1.5: [1, 1, 1], 1.65: ([1.3, 1.3, 1.3], OUT), 2.0: [1, 1, 1]})
    a.sound(1.6, 'harvest_crops:rey.graznido')
    an.append(a)
    # picada: alas pegadas al cuerpo, en flecha hacia abajo
    a = Anim('picada', 1.6, False)
    a.rot('body', {0: [0, 0, 0], 0.4: ([-30, 0, 0], S), 0.7: ([55, 0, 0], 'easeInQuad'), 1.3: ([50, 0, 0], S), 1.6: [0, 0, 0]})
    a.rot('wing_r', {0: [0, 0, 0], 0.4: ([0, 0, 60], S), 0.7: ([0, 70, -10], 'easeInQuad'), 1.3: ([0, 70, -10], S), 1.6: [0, 0, 0]})
    a.rot('wing_l', {0: [0, 0, 0], 0.4: ([0, 0, -60], S), 0.7: ([0, -70, 10], 'easeInQuad'), 1.3: ([0, -70, 10], S), 1.6: [0, 0, 0]})
    a.rot('leg_r', {0: [70, 0, 0], 0.9: ([-60, 0, 0], OUT), 1.3: ([-50, 0, 0], S), 1.6: [70, 0, 0]})
    a.rot('leg_l', {0: [70, 0, 0], 0.9: ([-60, 0, 0], OUT), 1.3: ([-50, 0, 0], S), 1.6: [70, 0, 0]})
    a.rot('capa', {0: [10, 0, 0], 0.8: ([70, 0, 0], S), 1.6: [10, 0, 0]})
    a.sound(0.6, 'harvest_crops:rey.picada')
    an.append(a)
    # invocar: alas arriba, grazna al cielo
    a = Anim('invocar', 2.0, False)
    a.rot('wing_r', {0: [0, 0, 0], 0.5: ([0, 0, 80], OUT), 1.6: ([0, 0, 74], S), 2.0: [0, 0, 0]})
    a.rot('wing_l', {0: [0, 0, 0], 0.5: ([0, 0, -80], OUT), 1.6: ([0, 0, -74], S), 2.0: [0, 0, 0]})
    a.rot('wing_r_tip', {0: [0, 0, 0], 0.5: ([0, 0, 30], OUT), 2.0: [0, 0, 0]}).rot('wing_l_tip', {0: [0, 0, 0], 0.5: ([0, 0, -30], OUT), 2.0: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: ([-55, 0, 0], OUT), 1.6: ([-50, 0, 0], S), 2.0: [0, 0, 0]})
    a.rot('pico_bajo', {0: [0, 0, 0], 0.55: ([40, 0, 0], OUT), 1.5: ([35, 0, 0], S), 1.8: [0, 0, 0]})
    a.scale('corona', {0: [1, 1, 1], 0.5: ([1.2, 1.2, 1.2], OUT), 1.6: ([1.15, 1.15, 1.15], S), 2.0: [1, 1, 1]})
    a.event(0.6, 'invocar')
    a.sound(0.5, 'harvest_crops:rey.graznido')
    an.append(a)
    # plumas: barre con las alas hacia adelante (lanza plumas filosas)
    a = Anim('plumas', 1.2, False)
    a.rot('wing_r', {0: [0, 0, 0], 0.35: ([0, 50, 40], S), 0.55: ([0, -60, -10], 'easeInQuad'), 0.8: ([0, -50, -5], S), 1.2: [0, 0, 0]})
    a.rot('wing_l', {0: [0, 0, 0], 0.35: ([0, -50, -40], S), 0.55: ([0, 60, 10], 'easeInQuad'), 0.8: ([0, 50, 5], S), 1.2: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.35: ([-15, 0, 0], S), 0.55: ([15, 0, 0], OUT), 1.2: [0, 0, 0]})
    a.event(0.55, 'plumas')
    an.append(a)
    # tormenta: gira con las alas abiertas (plumas a todos lados)
    a = Anim('tormenta', 2.4, False)
    a.rot('root', {0: [0, 0, 0], 0.4: ([0, 90, 0], 'easeInQuad'), 2.0: [0, 990, 0], 2.4: ([0, 1080, 0], OUT)})
    a.rot('wing_r', {0: [0, 0, 0], 0.4: ([0, 0, 10], S), 2.0: [0, 0, 10], 2.4: [0, 0, 0]})
    a.rot('wing_l', {0: [0, 0, 0], 0.4: ([0, 0, -10], S), 2.0: [0, 0, -10], 2.4: [0, 0, 0]})
    a.rot('capa', {0: [0, 0, 0], 0.6: ([80, 0, 0], S), 2.0: [80, 0, 0], 2.4: [0, 0, 0]})
    a.event(0.6, 'tormenta')
    an.append(a)
    # robo: baja con las garras por delante y se lleva cultivos
    a = Anim('robo', 1.4, False)
    a.rot('body', {0: [0, 0, 0], 0.4: ([-35, 0, 0], S), 1.0: ([-25, 0, 0], S), 1.4: [0, 0, 0]})
    a.rot('leg_r', {0: [70, 0, 0], 0.4: ([-80, 0, 0], OUT), 0.7: ([-20, 0, 0], 'easeInQuad'), 1.4: [70, 0, 0]})
    a.rot('leg_l', {0: [70, 0, 0], 0.45: ([-80, 0, 0], OUT), 0.75: ([-20, 0, 0], 'easeInQuad'), 1.4: [70, 0, 0]})
    a.rot('wing_r', {0: [0, 0, 0], 0.4: ([0, 0, 55], S), 1.0: ([0, 0, -30], S), 1.4: [0, 0, 0]})
    a.rot('wing_l', {0: [0, 0, 0], 0.4: ([0, 0, -55], S), 1.0: ([0, 0, 30], S), 1.4: [0, 0, 0]})
    a.event(0.7, 'robo')
    an.append(a)
    # atorado: clavó el pico en la tierra después de la picada; patalea y aletea sin poder salir
    a = Anim('atorado', 3.0, False)
    a.pos('root', {0: [0, 0, 0], 0.15: ([0, -2, -3], OUT), 2.7: [0, -2, -3], 3.0: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.15: ([62, 0, 0], OUT), 0.6: [58, 0, 6], 1.0: [62, 0, -6], 1.4: [58, 0, 6], 1.8: [62, 0, -6],
                   2.2: [58, 0, 6], 2.6: ([60, 0, 0], S), 3.0: [0, 0, 0]})
    aleteo_r = {0: [0, 0, 0]}
    aleteo_l = {0: [0, 0, 0]}
    for i in range(1, 14):
        t = round(0.15 + i * 0.2, 3)
        aleteo_r[t] = [0, 20, 55 if i % 2 else 10]
        aleteo_l[t] = [0, -20, -55 if i % 2 else -10]
    aleteo_r[3.0] = [0, 0, 0]
    aleteo_l[3.0] = [0, 0, 0]
    a.rot('wing_r', aleteo_r).rot('wing_l', aleteo_l)
    a.rot('leg_r', cyc([[-40, 0, 0], [20, 0, 0]], 0.5)).rot('leg_l', cyc([[20, 0, 0], [-40, 0, 0]], 0.5))
    a.rot('tail', {0: [0, 0, 0], 0.3: ([-35, 0, 0], OUT), 2.7: [-30, 0, 0], 3.0: [0, 0, 0]})
    a.rot('corona', {0: [0, 0, 0], 0.2: ([0, 0, 25], OUT), 2.7: [0, 0, 20], 3.0: [0, 0, 0]})
    a.rot('capa', {0: [0, 0, 0], 0.3: ([-40, 0, 0], OUT), 2.7: [-35, 0, 0], 3.0: [0, 0, 0]})
    an.append(a)
    # ventarrón: se echa para atrás y da tres aletazos enormes hacia adelante
    a = Anim('ventarron', 1.8, False)
    a.rot('body', {0: [0, 0, 0], 0.3: ([-30, 0, 0], S), 1.5: ([-26, 0, 0], S), 1.8: [0, 0, 0]})
    for lado, s in (('r', 1), ('l', -1)):
        k = {0: [0, 0, 0]}
        for i, t0 in enumerate((0.3, 0.75, 1.2)):
            k[round(t0, 3)] = ([0, -50 * s, 70 * s], S)
            k[round(t0 + 0.22, 3)] = ([0, 60 * s, -25 * s], IN)
        k[1.8] = [0, 0, 0]
        a.rot(f'wing_{lado}', k)
    a.rot('capa', {0: [0, 0, 0], 0.4: ([60, 0, 0], S), 1.5: [55, 0, 0], 1.8: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: ([20, 0, 0], S), 1.5: [18, 0, 0], 1.8: [0, 0, 0]})
    a.sound(0.5, 'harvest_crops:rey.ventarron')
    an.append(a)
    a = Anim('hurt', 0.4, False)
    a.rot('body', {0: [0, 0, 0], 0.08: ([-10, 0, 10], OUT), 0.4: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.08: ([-18, 12, 0], OUT), 0.4: [0, 0, 0]})
    an.append(a)
    a = Anim('death', 2.4, 'hold')
    a.rot('head', {0: [0, 0, 0], 0.3: ([-50, 0, 0], OUT), 0.9: ([-45, 0, 0], S), 2.0: ([40, 0, 30], S), 2.4: [40, 0, 30]})
    a.rot('pico_bajo', {0: [0, 0, 0], 0.3: ([40, 0, 0], OUT), 1.0: ([30, 0, 0], S), 1.6: [10, 0, 0]})
    a.rot('wing_r', {0: [0, 0, 0], 0.3: ([0, 0, 70], OUT), 1.2: ([0, 0, 40], S), 2.4: [0, 0, 20]})
    a.rot('wing_l', {0: [0, 0, 0], 0.3: ([0, 0, -70], OUT), 1.2: ([0, 0, -40], S), 2.4: [0, 0, -20]})
    a.rot('root', {0: [0, 0, 0], 1.0: [0, 0, 0], 2.0: ([0, 30, 90], 'easeInQuad'), 2.4: [0, 30, 90]})
    a.pos('root', {0: [0, 0, 0], 1.0: [0, 0, 0], 2.0: ([0, 5, 0], 'easeInQuad'), 2.4: [0, 5, 0]})
    a.pos('corona', {0: [0, 0, 0], 1.8: [0, 0, 0], 2.2: ([3, -6, -2], 'easeInQuad'), 2.4: [3, -6, -2]})
    a.rot('corona', {0: [0, 0, 0], 1.8: [0, 0, 0], 2.2: ([0, 0, 70], 'easeInQuad'), 2.4: [0, 0, 70]})
    a.sound(0.2, 'harvest_crops:rey.muere')
    an.append(a)
    save_anims('rey_cuervo', an, os.path.join(A, 'animations', 'rey_cuervo.animation.json'))
    print('rey cuervo listo')


if __name__ == '__main__':
    construir()
