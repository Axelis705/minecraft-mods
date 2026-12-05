#!/usr/bin/env python3
"""Animales nuevos de la gran actualización (4-dic-2026), hechos a mano como el pingüino (todo pintado en los cubos, medidas enteras):

- buho (búho nival): redondito, blanco con motitas negras en la espalda y las alas, disco de la cara blanco, ojos amarillos enormes y pico
  negro escondido entre las plumas; patas emplumadas con garras negras. Vuela de noche (alas que se abren de verdad: dos piezas por ala),
  de día duerme posado y gira la cabeza casi para atrás. Animaciones: idle, walk, fly, glide, sleep, sit, hoot, happy, hurt, death.
- foca (foca bebé): una bolita de pelo blanco esponjoso acostada de panza, cabeza redonda con ojazos negros brillantes y nariz negra,
  aletas de adelante y de atrás. Se arrastra dando saltitos de oruga, nada moviendo la cola, aplaude cuando le das pescado y se da
  vueltas. Animaciones: idle, walk, swim, clap, roll, sleep, hurt, death.
Sonidos: buho_ulula (hu-huuu), buho_dolor, foca_hola (gritito de cría), foca_feliz, foca_dolor.
Uso: python3 herramientas/animales_nuevos.py"""
import os
import sys

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))   # el criaturas.py del Core va primero
import criaturas as CC  # noqa: E402
from geo import Anim, Creature, save_anims  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'navidad')
S, mix, cyc = CC.S, CC.mix, CC.cyc


def h(*k):
    """Un número fijo (0..999) para cada pixel: las motitas no cambian entre corridas."""
    import hashlib
    return int(hashlib.md5(repr(k).encode()).hexdigest()[:6], 16) % 1000


# ================================================================== búho nival

BL, BL2, BL3 = (244, 246, 250), (222, 228, 238), (198, 206, 220)
NEG, NEG2 = (34, 34, 42), (70, 70, 80)
AMA, AMA2 = (252, 214, 40), (230, 170, 20)
PIC = (46, 46, 54)


def motas(face, x, y, w, hh, densidad, semilla):
    """Blanco con motitas negras (más en la espalda y las alas)."""
    k = h(semilla, face, x, y)
    if face == 'bottom':
        return BL2
    if k < densidad and (x + y * 3) % 2 == 0:
        return NEG if k < densidad * 0.6 else NEG2
    if face in ('top',):
        return BL
    return mix(BL, BL2, y / max(1, hh - 1) * 0.6) if k % 7 else BL3


def buho():
    c = Creature('geometry.navidad.buho', 64, 64, seed=71)

    def cuerpo(face, x, y, w, hh):
        if face == 'front':
            # el pecho: blanco con pocas motitas en "v"
            k = h('pecho', x, y)
            if y > 1 and k < 60 and (x + y) % 3 == 0:
                return NEG2
            return BL if y < hh - 2 else BL2
        return motas(face, x, y, w, hh, 170, 'cuerpo')

    def cabeza(face, x, y, w, hh):
        if face == 'front':
            # disco de la cara: ojos amarillos de 2x2 con pupila, entrecejo y pico
            cx = w // 2
            for ox in (cx - 3, cx + 1):
                if ox <= x <= ox + 1 and 2 <= y <= 3:
                    pupila = (x == ox + (1 if ox < cx else 0)) and y == 3
                    return NEG if pupila else (AMA if y == 2 else AMA2)
            if y == 1 and (cx - 3 <= x <= cx - 2 or cx + 1 <= x <= cx + 2):
                return BL3      # ceja
            if x in (0, w - 1) or y == hh - 1:
                return BL2
            return BL
        if face == 'top':
            k = h('coronilla', x, y)
            return NEG if k < 90 and (x + y) % 2 == 0 else BL
        return motas(face, x, y, w, hh, 110, 'cabeza')

    def pico(face, x, y, w, hh):
        return PIC if face != 'top' else (64, 64, 72)

    def ala(face, x, y, w, hh):
        if face in ('left', 'right'):
            # plumas: hileras de motas y la punta más oscura
            k = h('ala', face, x, y)
            if y >= hh - 2 and x % 2 == 0:
                return NEG2
            if k < 300 and (x + y) % 2 == 0:
                return NEG if k < 160 else NEG2
            return BL if y < 2 else BL2
        return motas(face, x, y, w, hh, 250, 'ala_canto')

    def punta(face, x, y, w, hh):
        if face in ('left', 'right'):
            return NEG2 if (x + y) % 3 == 0 else (BL3 if y >= hh - 1 else BL2)
        return BL3

    def cola(face, x, y, w, hh):
        return NEG2 if (x + y) % 3 == 0 and face != 'bottom' else BL2

    def pata(face, x, y, w, hh):
        if face == 'bottom':
            return NEG
        if y == hh - 1 and face == 'front':
            return NEG if x % 2 == 0 else BL2
        return BL2

    c.bone('root', [0, 0, 0])
    c.bone('body', [0, 2, 0], 'root')
    c.part('body', [-3.5, 2, -3], [7, 8, 6], cuerpo)
    c.bone('head', [0, 10, -0.5], 'body')
    c.part('head', [-4, 10, -4], [8, 6, 7], cabeza)
    c.bone('beak', [0, 11.5, -4], 'head')
    c.part('beak', [-0.5, 11, -5], [1, 2, 1], pico)
    for lado, s in (('r', -1), ('l', 1)):
        b = 'wing_' + lado
        c.bone(b, [3.5 * s, 9.5, 0], 'body')
        x0 = 3.5 if s > 0 else -4.5
        c.part(b, [x0, 4, -2.5], [1, 6, 5], ala)
        t = 'wing_' + lado + '_tip'
        c.bone(t, [3.5 * s + 0.5 * s, 4, 0], b)
        c.part(t, [x0, 1, -2], [1, 3, 4], punta)
        f = 'foot_' + lado
        c.bone(f, [1.5 * s, 2, -1], 'root')
        c.part(f, [1.5 * s - 1, 0, -2], [2, 2, 2], pata)
    c.bone('tail', [0, 3, 3], 'body')
    c.part('tail', [-2, 2, 3], [4, 1, 3], cola, rotation=[-30, 0, 0], pivot=[0, 3, 3])
    c.build(os.path.join(A, 'geo', 'buho.geo.json'), os.path.join(A, 'textures', 'entity', 'buho.png'))

    an = []
    # posado: respira, voltea la cabeza de golpe (casi para atrás) y regresa; parpadea con las plumas del pecho
    L = 6.0
    a = Anim('idle', L, True)
    a.scale('body', cyc([[1, 1, 1], [1.03, 1.02, 1.03]], L / 2))
    a.rot('head', {0: [0, 0, 0], 1.2: [0, 0, 0], 1.35: ([0, 95, 0], 'easeOutQuad'), 2.6: ([0, 95, 0], S), 2.8: ([0, 0, 0], S),
                   3.6: [0, 0, 0], 3.7: ([0, 0, 18], S), 4.0: ([0, 0, -12], S), 4.2: ([0, 0, 0], S), 4.8: [0, 0, 0],
                   4.95: ([0, -170, 0], 'easeOutQuad'), 5.6: ([0, -170, 0], S), 5.85: ([0, 0, 0], S), L: [0, 0, 0]})
    a.rot('tail', cyc([[-2, 0, 0], [2, 0, 0]], L / 2))
    an.append(a)
    # caminar: saltitos
    L = 0.5
    a = Anim('walk', L, True)
    a.pos('root', cyc([[0, 0, 0], [0, 1.2, 0]], L))
    a.rot('body', cyc([[6, 0, 4], [6, 0, -4]], L))
    for lado, s in (('r', 1), ('l', -1)):   # (en el motor, el ala izquierda se abre con giro z negativo)
        a.rot('wing_' + lado, cyc([[0, 0, 6 * s], [0, 0, 16 * s]], L))
    an.append(a)
    # volar: horizontal, alas abiertas que aletean (la punta va un poco atrasada), patas recogidas
    L = 0.5
    a = Anim('fly', L, True)
    a.rot('body', [74, 0, 0])
    a.rot('head', [-70, 0, 0])
    a.pos('body', cyc([[0, 0, 0], [0, 0.8, 0]], L))
    for lado, s in (('r', 1), ('l', -1)):   # (en el motor, el ala izquierda se abre con giro z negativo)
        a.rot('wing_' + lado, cyc([[0, 0, 110 * s], [0, 0, 40 * s]], L, 0.0))
        a.rot('wing_' + lado + '_tip', cyc([[0, 0, -20 * s], [0, 0, 30 * s]], L, 0.15))
        a.rot('foot_' + lado, [70, 0, 0])
        a.pos('foot_' + lado, [0, 1.5, 2])
    a.rot('tail', [20, 0, 0])
    an.append(a)
    # planear: alas abiertas casi quietas
    L = 2.0
    a = Anim('glide', L, True)
    a.rot('body', [74, 0, 0])
    a.rot('head', [-70, 0, 0])
    for lado, s in (('r', 1), ('l', -1)):   # (en el motor, el ala izquierda se abre con giro z negativo)
        a.rot('wing_' + lado, cyc([[0, 0, 86 * s], [0, 0, 92 * s]], L))
        a.rot('wing_' + lado + '_tip', cyc([[0, 0, 4 * s], [0, 0, -4 * s]], L, 0.2))
        a.rot('foot_' + lado, [70, 0, 0])
        a.pos('foot_' + lado, [0, 1.5, 2])
    a.rot('tail', [24, 0, 0])
    an.append(a)
    # dormido (de día): esponjado, cabeza hundida y de lado
    a = Anim('sleep', 1.0, 'hold')
    a.scale('body', {0: [1, 1, 1], 1.0: ([1.08, 0.97, 1.08], S)})
    a.rot('head', {0: [0, 0, 0], 1.0: ([16, 30, 12], S)})
    a.pos('head', {0: [0, 0, 0], 1.0: ([0, -1.2, 0.4], S)})
    an.append(a)
    # sentado (tuyo, cuando se lo pides): igual de esponjado pero atento
    a = Anim('sit', 0.4, 'hold')
    a.scale('body', {0: [1, 1, 1], 0.4: ([1.05, 0.98, 1.05], S)})
    a.pos('head', {0: [0, 0, 0], 0.4: ([0, -0.6, 0], S)})
    an.append(a)
    # ulular: estira la cabeza, se le infla el buche y abre el pico (hu... huuu)
    a = Anim('hoot', 1.4, False)
    a.rot('head', {0: [0, 0, 0], 0.2: ([-16, 0, 0], S), 0.45: ([-6, 0, 0], S), 0.6: ([-18, 0, 0], S), 1.1: ([-10, 0, 0], S), 1.4: [0, 0, 0]})
    a.rot('beak', {0: [0, 0, 0], 0.22: ([20, 0, 0], S), 0.35: [0, 0, 0], 0.62: ([24, 0, 0], S), 1.0: ([20, 0, 0], S), 1.2: [0, 0, 0]})
    a.scale('body', {0: [1, 1, 1], 0.22: ([1.06, 1, 1.08], S), 0.35: [1, 1, 1], 0.62: ([1.08, 1, 1.1], S), 1.1: ([1.06, 1, 1.08], S),
                     1.4: [1, 1, 1]})
    an.append(a)
    # feliz (al darle de comer o hacerse tuyo): se sacude las plumas y abre las alas
    a = Anim('happy', 1.2, False)
    a.rot('body', {0: [0, 0, 0], 0.1: ([0, 0, 10], S), 0.2: ([0, 0, -10], S), 0.3: ([0, 0, 10], S), 0.4: ([0, 0, -10], S), 0.5: [0, 0, 0]})
    for lado, s in (('r', 1), ('l', -1)):   # (en el motor, el ala izquierda se abre con giro z negativo)
        a.rot('wing_' + lado, {0: [0, 0, 0], 0.55: ([0, 0, 0], S), 0.7: ([0, 0, 95 * s], 'easeOutQuad'), 0.9: ([0, 0, 70 * s], S),
                               1.2: [0, 0, 0]})
        a.rot('wing_' + lado + '_tip', {0: [0, 0, 0], 0.7: ([0, 0, 20 * s], S), 1.2: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.6: ([-20, 0, 0], S), 1.2: [0, 0, 0]})
    a.pos('root', {0: [0, 0, 0], 0.7: ([0, 1.5, 0], 'easeOutQuad'), 1.0: ([0, 0, 0], 'easeInQuad')})
    an.append(a)
    a = Anim('hurt', 0.35, False)
    a.rot('body', {0: [0, 0, 0], 0.08: ([-12, 0, 8], 'easeOutQuad'), 0.35: [0, 0, 0]})
    for lado, s in (('r', 1), ('l', -1)):   # (en el motor, el ala izquierda se abre con giro z negativo)
        a.rot('wing_' + lado, {0: [0, 0, 0], 0.08: ([0, 0, 50 * s], S), 0.35: [0, 0, 0]})
    an.append(a)
    a = Anim('death', 0.8, 'hold')
    a.rot('root', {0: [0, 0, 0], 0.6: ([0, 0, 90], 'easeInQuad')})
    a.pos('root', {0: [0, 0, 0], 0.6: ([1.5, 1.0, 0], S)})
    an.append(a)
    save_anims('buho', an, os.path.join(A, 'animations', 'buho.animation.json'))


# ================================================================== foca bebé

FB, FB2, FB3 = (248, 248, 242), (232, 230, 220), (214, 210, 198)
OJO, BRILLO, NARIZ = (14, 14, 20), (170, 196, 236), (28, 26, 30)
ALETA, ALETA2 = (206, 204, 206), (170, 166, 170)


def pelusa(face, x, y, w, hh, semilla):
    """Pelo esponjoso: blanco con mechoncitos crema."""
    k = h(semilla, face, x, y)
    if face == 'bottom':
        return FB
    if k < 140:
        return FB2
    if k < 170:
        return FB3
    return FB


def foca():
    c = Creature('geometry.navidad.foca', 64, 64, seed=93)

    def cuerpo(face, x, y, w, hh):
        return pelusa(face, x, y, w, hh, 'cuerpo')

    def cabeza(face, x, y, w, hh):
        if face == 'front':
            # ojazos negros de 2x2 con un brillito azulado arriba por fuera (la mirada tierna de cría)
            for ox, bx in ((1, 1), (5, 6)):
                if ox <= x <= ox + 1 and 1 <= y <= 2:
                    return BRILLO if (x == bx and y == 1) else OJO
            if y == 3 and x in (3, 4):
                return NARIZ
            if y == 4 and x in (3, 4):
                return (196, 150, 156)      # boquita
            if y == 3 and x in (1, 6) or y == 4 and x in (1, 2, 5, 6) and (x + y) % 2 == 1:
                return FB3                  # bigotitos
            if y == 3 and x in (0, 7):
                return (250, 214, 214)      # cachetes rosados
            return FB if y < hh - 1 else FB2
        return pelusa(face, x, y, w, hh, 'cabeza')

    def aleta(face, x, y, w, hh):
        if face == 'top':
            return ALETA if (x + y) % 3 else ALETA2
        if face == 'front' and y == 0:
            return ALETA2
        return ALETA2 if face == 'bottom' else ALETA

    def cola(face, x, y, w, hh):
        if face in ('top', 'bottom'):
            # dos aletas con un hueco en medio
            if x in (w // 2 - 1, w // 2) and y >= 1:
                return None
            return ALETA if (x + y) % 3 else ALETA2
        return ALETA2

    c.bone('root', [0, 0, 0])
    c.bone('body', [0, 3, 0], 'root')
    c.part('body', [-4, 0, -4], [8, 6, 10], cuerpo)
    c.bone('head', [0, 4, -4], 'body')
    c.part('head', [-4, 2, -9], [8, 6, 6], cabeza)
    for lado, s in (('r', -1), ('l', 1)):
        b = 'flipper_' + lado
        c.bone(b, [4 * s, 1, -2], 'body')
        c.part(b, [4 if s > 0 else -8, 0, -3], [4, 1, 3], aleta)
    c.bone('tail', [0, 1.5, 6], 'body')
    c.part('tail', [-3, 1, 6], [6, 1, 4], cola)
    c.build(os.path.join(A, 'geo', 'foca.geo.json'), os.path.join(A, 'textures', 'entity', 'foca.png'))

    an = []
    L = 4.0
    a = Anim('idle', L, True)
    a.scale('body', cyc([[1, 1, 1], [1.03, 1.04, 1.0]], L / 2))
    a.rot('head', cyc([[-6, 0, 0], [-10, 20, 6], [-6, 0, 0], [-10, -22, -6]], L))
    a.rot('tail', cyc([[0, 0, 0], [10, 0, 0]], L / 2))
    a.rot('flipper_r', {0: [0, 0, 0], 2.8: [0, 0, 0], 3.0: ([0, 0, 35], S), 3.2: ([0, 0, 0], S), 3.4: ([0, 0, 35], S), 3.6: ([0, 0, 0], S), L: [0, 0, 0]})
    an.append(a)
    # arrastrarse: saltitos de oruga (la panza sube y baja, la cabeza adelante)
    L = 0.7
    a = Anim('walk', L, True)
    a.pos('body', cyc([[0, 0, 0], [0, 1.2, 0], [0, 0.3, 0], [0, 0, 0]], L))
    a.rot('body', cyc([[-6, 0, 0], [8, 0, 0]], L))
    a.rot('head', cyc([[0, 0, 0], [-10, 0, 0]], L, 0.25))
    a.rot('flipper_r', cyc([[0, -30, 6], [0, 25, 0]], L)).rot('flipper_l', cyc([[0, 30, -6], [0, -25, 0]], L))
    a.rot('tail', cyc([[18, 0, 0], [-8, 0, 0]], L, 0.4))
    an.append(a)
    # nadar: la cola va de lado a lado
    L = 0.8
    a = Anim('swim', L, True)
    a.rot('tail', cyc([[0, 30, 0], [0, -30, 0]], L))
    a.rot('body', cyc([[0, 6, 0], [0, -6, 0]], L, 0.25))
    a.rot('flipper_r', [0, -40, -10]).rot('flipper_l', [0, 40, 10])
    a.rot('head', [-14, 0, 0])
    an.append(a)
    # aplaude (al darle pescado): se para un poquito, cabeza arriba y aplaude 4 veces
    a = Anim('clap', 1.6, False)
    a.rot('body', {0: [0, 0, 0], 0.25: ([-28, 0, 0], S), 1.3: ([-28, 0, 0], S), 1.6: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.25: ([-12, 0, 0], S), 0.8: ([-16, 0, 8], S), 1.3: ([-12, 0, 0], S), 1.6: [0, 0, 0]})
    for lado, s in (('r', 1), ('l', -1)):
        keys = {0: [0, 0, 0], 0.25: ([0, 35 * s, 45 * s], S)}
        for i in range(4):
            t0 = 0.35 + i * 0.22
            keys[round(t0, 2)] = ([0, 122 * s, 8 * s], 'easeInQuad')           # ¡plap! se juntan enfrente de la panza
            keys[round(t0 + 0.11, 2)] = ([0, 35 * s, 45 * s], 'easeOutQuad')   # se abren
        keys[1.6] = [0, 0, 0]
        a.rot('flipper_' + lado, keys)
    a.rot('tail', {0: [0, 0, 0], 0.25: ([-20, 0, 0], S), 1.3: ([-20, 0, 0], S), 1.6: [0, 0, 0]})
    an.append(a)
    # se da una vuelta (juega)
    a = Anim('roll', 1.2, False)
    a.rot('root', {0: [0, 0, 0], 0.9: ([0, 0, 360], 'easeInOutQuad'), 1.2: ([0, 0, 360], S)})
    a.pos('root', {0: [0, 0, 0], 0.45: ([0, 3, 0], S), 0.9: [0, 0, 0]})
    an.append(a)
    a = Anim('sleep', 1.0, 'hold')
    a.rot('head', {0: [0, 0, 0], 1.0: ([18, 0, 10], S)})
    a.pos('head', {0: [0, 0, 0], 1.0: ([0, -1.6, 0], S)})
    a.rot('flipper_r', {0: [0, 0, 0], 1.0: ([0, 0, 10], S)})
    an.append(a)
    a = Anim('hurt', 0.35, False)
    a.rot('body', {0: [0, 0, 0], 0.08: ([-12, 0, 6], 'easeOutQuad'), 0.35: [0, 0, 0]})
    an.append(a)
    a = Anim('death', 0.8, 'hold')
    a.rot('root', {0: [0, 0, 0], 0.6: ([0, 0, 90], 'easeInQuad')})
    a.pos('root', {0: [0, 0, 0], 0.6: ([2, 2, 0], S)})
    an.append(a)
    save_anims('foca', an, os.path.join(A, 'animations', 'foca.animation.json'))


# ================================================================== sonidos

def sonidos():
    from sonidos_invierno import SR, bp, guardar, normal
    R = np.random.RandomState(4122)

    def tono(dur, f0, f1, armonicos=6, ruido=0.02, ataque=0.03, cuerpo=None):
        n = int(dur * SR)
        t = np.arange(n) / SR
        k = np.linspace(0, 1, n)
        f = f0 + (f1 - f0) * k
        fase = 2 * np.pi * np.cumsum(f) / SR
        x = sum(np.sin(hh * fase) / hh ** 1.6 for hh in range(1, armonicos + 1))
        x += ruido * R.randn(n)
        if cuerpo:
            x = bp(x, cuerpo[0], cuerpo[1])
        env = np.minimum(1, t / ataque) * np.minimum(1, (dur - t) / 0.08)
        return x * env

    def sil(s):
        return np.zeros(int(s * SR))

    # búho: "hu" corto y "huuuu" largo, grave y suave (con un poco de aire)
    hu = tono(0.16, 380, 360, armonicos=3, ruido=0.05)
    huu = tono(0.75, 395, 350, armonicos=3, ruido=0.05) * np.exp(-np.linspace(0, 1.2, int(0.75 * SR)))
    guardar('buho_ulula1', normal(np.concatenate([hu, sil(0.12), huu]), 0.7))
    guardar('buho_ulula2', normal(np.concatenate([hu, sil(0.1), hu * 0.8, sil(0.14), huu]), 0.7))
    guardar('buho_dolor', normal(tono(0.25, 1400, 900, armonicos=8, ruido=0.3, cuerpo=(700, 4000)), 0.8))
    # foca bebé: un gritito agudo y nasal que sube y baja ("mmaaa")
    guardar('foca_hola1', normal(tono(0.45, 520, 700, armonicos=9, ruido=0.03, cuerpo=(400, 3200)) *
                                 np.sin(np.linspace(0, np.pi, int(0.45 * SR))) ** 0.5, 0.75))
    guardar('foca_hola2', normal(np.concatenate([tono(0.22, 600, 760, armonicos=9, cuerpo=(400, 3200)), sil(0.08),
                                                 tono(0.3, 640, 560, armonicos=9, cuerpo=(400, 3200))]), 0.75))
    feliz = [tono(0.09, 700 + 60 * i, 820 + 60 * i, armonicos=7, cuerpo=(500, 3600)) for i in range(4)]
    partes = []
    for f in feliz:
        partes += [f, sil(0.04)]
    guardar('foca_feliz', normal(np.concatenate(partes), 0.8))
    guardar('foca_dolor', normal(tono(0.3, 900, 500, armonicos=9, ruido=0.1, cuerpo=(500, 3600)), 0.8))


if __name__ == '__main__':
    buho()
    foca()
    if '--sin-sonidos' not in sys.argv:
        sonidos()
    print('animales listos')
