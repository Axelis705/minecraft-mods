#!/usr/bin/env python3
"""El Espantapájaros Maldito (jefe de la oleada 10): un espantapájaros viejo que se levanta de la tierra de tu granja. Cabeza de
calabaza tallada con luz adentro, sombrero de paja roto y chueco, abrigo de costal con remiendos, cuerda de cinturón, manos y pies de
paja, una guadaña oxidada en la mano y un solo "pie": el palo donde lo clavaron, con una bota vieja en la punta (por eso anda a
brincos). Un cuervo vive en su hombro.

Tres texturas (una por fase): espantajo.png (vela amarilla), espantajo_f2.png (más roto, luz naranja) y espantajo_f3.png
("cosecha maldita": la calabaza podrida y la luz verde). También las calabazas que avienta (proyectiles): calabaza (fases 1 y 2),
calabaza_podrida (fase 3) y calabaza_gigante (fase 3, también podrida).

Huesos: root, poste, body, faldon_r, faldon_l, arm_r, guadana, arm_l, head, cara (brilla), sombrero, cuervo, cuervo_cabeza,
calabaza_gigante, cg_cara (brilla).
Animaciones: idle, brinco, aire, guadanazo, lanzar, salto, raices, hundirse, emerger, brotar (sale de golpe), absorber, aturdido,
gigante, risa, hurt, death, plantado (los señuelos), escupir (un señuelo suelta un cuervito) y enterrado (dormido bajo la tierra antes
de salir).

Cuarta textura: senuelo.png (los señuelos: paja deslavada y una brasa roja en la cara).

Uso: python3 harvest_crops/herramientas/espantajo.py"""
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


def h(x, y, s=0):
    """Ruido fijo por pixel (0..1)."""
    v = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((v ^ (v >> 16)) & 0xFFFF) / 65535.0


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


# la cara tallada (10 x 9, vista de frente)
CARA = [
    "..........",
    ".###..###.",
    "..##..##..",
    "...#..#...",
    "....##....",
    "..........",
    ".#.#..#.#.",
    ".########.",
    "..#.##.#..",
]
# la de la calabaza gigante (14 x 12)
CARA_G = [
    "..............",
    "..............",
    ".####....####.",
    "..###....###..",
    "...##....##...",
    "......##......",
    ".....####.....",
    "..............",
    ".#.#.#..#.#.#.",
    ".############.",
    "..#.#.##.#.#..",
    "..............",
]


def paleta(f):
    """f: 0 normal, 1 furioso (más roto, luz naranja), 2 cosecha maldita (podrido, luz verde), 3 señuelo (paja deslavada y una brasa
    roja en la cara: así se distingue del de verdad)."""
    if f == 3:
        P = paleta(0)
        P.update(luz=(176, 40, 30), luz2=(236, 104, 76), hueco=(30, 10, 8), costal=(104, 92, 76), costal2=(88, 78, 64),
                 paja=(192, 178, 128), paja2=(160, 146, 104), sombrero=(178, 164, 120), sombrero2=(150, 138, 98),
                 calabaza=(190, 112, 46), costilla=(156, 86, 32), calabaza_top=(172, 98, 38), cinta=(96, 84, 70))
        return P
    return dict(
        calabaza=[(228, 118, 28), (214, 98, 22), (92, 96, 48)][f],
        costilla=[(186, 86, 18), (168, 68, 14), (62, 68, 34)][f],
        calabaza_top=[(200, 100, 24), (184, 82, 18), (70, 74, 38)][f],
        hueco=[(38, 14, 6), (40, 10, 4), (10, 22, 10)][f],
        luz=[(255, 214, 90), (255, 120, 40), (130, 255, 110)][f],
        luz2=[(255, 246, 170), (255, 190, 90), (210, 255, 190)][f],
        costal=[(118, 86, 54), (96, 68, 42), (78, 62, 44)][f],
        costal2=[(100, 72, 44), (80, 56, 34), (64, 50, 36)][f],
        remiendo1=(136, 56, 44), remiendo2=(70, 92, 118), hilo=(206, 194, 150),
        cuerda=(176, 146, 84), cuerda2=(140, 112, 60),
        paja=[(226, 192, 98), (212, 172, 82), (156, 138, 70)][f],
        paja2=[(194, 156, 70), (176, 136, 58), (118, 104, 52)][f],
        sombrero=[(206, 174, 96), (186, 150, 78), (120, 104, 64)][f],
        sombrero2=[(184, 150, 76), (162, 126, 60), (96, 84, 50)][f],
        cinta=[(150, 40, 34), (120, 26, 22), (40, 70, 36)][f],
        madera=(108, 76, 46), madera2=(84, 58, 34), bota=(78, 50, 32), suela=(36, 26, 20), agujeta=(200, 186, 150),
        acero=(166, 170, 180), filo=(236, 238, 246), oxido=(132, 80, 48), mango=(122, 90, 54),
        cuervo=(22, 20, 28), cuervo2=(60, 46, 92), pico=(56, 54, 58),
        quemado=(26, 20, 16), brasa=(255, 140, 40),
    )


def pinturas(f):
    P = paleta(f)
    rotos = [0.0, 0.05, 0.08, 0.03][f]       # agujeros en el abrigo y el sombrero

    def calabaza(face, x, y, w, hh):
        if face == 'top':
            cx, cy = (w - 1) / 2, (hh - 1) / 2
            d = abs(x - cx) + abs(y - cy)
            c = P['calabaza_top'] if d > 1.5 else mix(P['calabaza_top'], (90, 70, 30), 0.5)
            return mix(c, P['costilla'], 0.5) if (x + y) % 4 == 0 else c
        if face == 'bottom':
            return P['costilla']
        if face == 'front' and w == 10 and hh == 9 and CARA[y][x] == '#':
            return P['hueco']
        c = P['costilla'] if x % 3 == 0 else P['calabaza']
        if y == 0 or y == hh - 1:
            c = mix(c, P['costilla'], 0.5)
        if f == 2 and h(x, y, 3) < 0.25:
            c = mix(c, (40, 44, 22), 0.6)        # manchas de podrido
        if f >= 1 and face in ('right', 'left') and (x + 2 * y) % 11 == 0:
            c = mix(c, (30, 14, 6), 0.7)         # grietas
        return c

    def cara(tabla):
        def p(face, x, y, w, hh):
            if tabla[y][x] == '#':
                return P['luz2'] if (y in (1, 2) and x in (2, 7)) or (len(tabla) > 9 and y in (2, 3)) else P['luz']
            return None
        return p

    def costal(face, x, y, w, hh):
        c = P['costal'] if (x + y) % 2 else P['costal2']
        if h(x, y, 7) < rotos:
            return None
        if face == 'front' and w == 12:
            if 1 <= x <= 4 and 3 <= y <= 6:
                c = P['remiendo1'] if (x + y) % 2 else mix(P['remiendo1'], (0, 0, 0), 0.15)
                if x in (1, 4) and y % 2 == 0 or y in (3, 6) and x % 2 == 1:
                    c = P['hilo']
            if x == 6 and y in (2, 6, 10):
                c = (40, 30, 22)                 # botones
        if face == 'back' and w == 12 and 6 <= x <= 9 and 2 <= y <= 5:
            c = P['remiendo2'] if (x + y) % 2 else mix(P['remiendo2'], (0, 0, 0), 0.2)
            if x in (6, 9) and y % 2 == 1:
                c = P['hilo']
        if f == 2 and y >= hh - (2 if hh >= 8 else 1) and face not in ('top', 'bottom'):
            c = P['quemado'] if h(x, y, 11) < 0.85 else P['brasa']
        return c

    def faldon(face, x, y, w, hh):
        if face not in ('top',) and y == hh - 1 and x % 2 == 1:
            return None                          # orilla deshilachada
        if h(x, y, 13) < rotos * 1.5:
            return None
        c = P['costal'] if (x + y) % 2 else P['costal2']
        if f == 2 and y >= hh - 2:
            c = P['quemado'] if h(x, y, 17) < 0.85 else P['brasa']
        return c

    def cuerda(face, x, y, w, hh):
        return P['cuerda'] if (x + y) % 3 else P['cuerda2']

    def paja(face, x, y, w, hh):
        if face in ('top', 'bottom') and h(x, y, 19) < 0.3:
            return None
        if face not in ('top', 'bottom') and (y == 0 or y == hh - 1) and h(x, y, 23) < 0.45:
            return None
        c = P['paja'] if x % 2 else P['paja2']
        if h(x, y, 29) < 0.12:
            c = mix(c, (120, 96, 40), 0.5)
        return c

    def sombrero(face, x, y, w, hh):
        if face in ('top', 'bottom') and w == 16:
            # el ala: un par de agujeros y la orilla mordida
            if (x in (0, w - 1) or y in (0, hh - 1)) and h(x, y, 31) < 0.4:
                return None
            if h(x, y, 37) < 0.02 + rotos:
                return None
        return P['sombrero'] if ((x // 2) + (y // 2)) % 2 else P['sombrero2']

    def cinta(face, x, y, w, hh):
        if face in ('top', 'bottom'):
            return None
        return P['cinta'] if y == 0 or x % 5 else mix(P['cinta'], (0, 0, 0), 0.3)

    def madera(face, x, y, w, hh):
        c = P['madera2'] if x % 3 == 1 else P['madera']
        if h(x, y, 41) < 0.05:
            c = (60, 40, 24)                     # nudos
        if face in ('top', 'bottom'):
            return mix(P['madera'], (150, 116, 76), 0.3) if (x + y) % 2 else P['madera']
        return c

    def bota(face, x, y, w, hh):
        if face == 'bottom':
            return P['suela']
        if face not in ('top', 'bottom') and y == hh - 1:
            return P['suela']
        if face == 'front' and w == 5 and y == 1 and x == 1:
            return (20, 14, 10)                  # el agujero de la punta
        if face == 'top' and w == 5 and 1 <= x <= 3 and y in (1, 3):
            return P['agujeta']
        return P['bota'] if (x + y) % 4 else mix(P['bota'], (0, 0, 0), 0.2)

    def mango(face, x, y, w, hh):
        return P['mango'] if y % 5 else mix(P['mango'], (0, 0, 0), 0.25)

    def hoja(face, x, y, w, hh):
        if face in ('right', 'left') and w > 1:
            if y == hh - 1:
                return P['filo']
            if h(x, y, 43) < 0.18:
                return P['oxido']
            return P['acero']
        if face == 'bottom':
            return P['filo']
        return P['acero']

    def cuervo(face, x, y, w, hh):
        if face == 'top':
            return P['cuervo2'] if (x + y) % 3 == 0 else P['cuervo']
        return P['cuervo'] if (x + y) % 4 else P['cuervo2']

    def pico(face, x, y, w, hh):
        return P['pico']

    def ojo_cuervo(face, x, y, w, hh):
        return (255, 60, 40)

    return dict(calabaza=calabaza, cara=cara, costal=costal, faldon=faldon, cuerda=cuerda, paja=paja, sombrero=sombrero, cinta=cinta,
                madera=madera, bota=bota, mango=mango, hoja=hoja, cuervo=cuervo, pico=pico, ojo_cuervo=ojo_cuervo, P=P)


def modelo(f):
    p = pinturas(f)
    c = Creature('geometry.harvest_crops.espantajo', 128, 192, seed=77)
    c.bone('root', [0, 0, 0])
    # el palo con la bota (su único pie)
    c.bone('poste', [0, 0, 0], 'root')
    c.part('poste', [-2.5, 0, -4.5], [5, 4, 7], p['bota'])
    c.part('poste', [-2, 4, -1.5], [4, 3, 4], p['bota'])
    c.part('poste', [-1.5, 7, -1.5], [3, 25, 3], p['madera'])
    # el cuerpo: abrigo de costal, cuerda, cuello de paja
    c.bone('body', [0, 30, 0], 'poste')
    c.part('body', [-6, 29, -3.5], [12, 13, 7], p['costal'])
    c.part('body', [-6.3, 31, -3.8], [12.6, 1, 7.6], p['cuerda'])
    c.part('body', [-2.5, 42, -2.5], [5, 2, 5], p['paja'])
    c.bone('faldon_r', [-3, 29, 0], 'body')
    c.part('faldon_r', [-6, 21, -3.6], [6, 8, 7.2], p['faldon'])
    c.part('faldon_r', [-5, 17, -2], [1, 4, 1], p['paja'])
    c.part('faldon_r', [-3, 18, 1.5], [1, 3, 1], p['paja'])
    c.bone('faldon_l', [3, 29, 0], 'body')
    c.part('faldon_l', [0, 21, -3.6], [6, 8, 7.2], p['faldon'])
    c.part('faldon_l', [4, 17, -1], [1, 4, 1], p['paja'])
    c.part('faldon_l', [1.5, 18, 2], [1, 3, 1], p['paja'])
    # los brazos (en cruz, como en el palo donde estaba) y la guadaña
    c.bone('arm_r', [-6, 40, 0], 'body')
    c.part('arm_r', [-17, 38, -2], [11, 4, 4], p['costal'])
    c.part('arm_r', [-19, 37.5, -2.5], [2, 5, 5], p['paja'])
    c.part('arm_r', [-22, 37, -2], [3, 6, 4], p['paja'])
    c.bone('guadana', [-20.5, 40, 0], 'arm_r')
    c.part('guadana', [-21, 26, -0.5], [1, 26, 1], p['mango'])
    c.part('guadana', [-21.3, 49.5, -13], [1.6, 2, 12.5], p['hoja'])
    c.part('guadana', [-21.3, 47.5, -15], [1.6, 3, 2.5], p['hoja'])
    c.bone('arm_l', [6, 40, 0], 'body')
    c.part('arm_l', [6, 38, -2], [11, 4, 4], p['costal'])
    c.part('arm_l', [17, 37.5, -2.5], [2, 5, 5], p['paja'])
    c.part('arm_l', [19, 37, -2], [3, 6, 4], p['paja'])
    # la cabeza de calabaza (con su luz) y el sombrero chueco
    c.bone('head', [0, 42, 0], 'body')
    c.part('head', [-5, 44, -5], [10, 9, 10], p['calabaza'])
    c.bone('cara', [0, 48, -5], 'head')
    c.plane('cara', [-5, 44, -5.05], 10, 9, p['cara'](CARA))
    c.glow('cara')
    c.bone('sombrero', [0, 52.5, 0], 'head', rotation=[0, 0, -9])
    c.part('sombrero', [-8, 52.5, -8], [16, 1, 16], p['sombrero'])
    c.part('sombrero', [-4, 53.5, -4], [8, 5, 8], p['sombrero'])
    c.part('sombrero', [-4.2, 53.5, -4.2], [8.4, 1.2, 8.4], p['cinta'])
    # el cuervo del hombro
    c.bone('cuervo', [4.8, 42, 0], 'body')
    c.part('cuervo', [3.4, 42, -1.4], [3, 2.6, 4.4], p['cuervo'])
    c.part('cuervo', [4, 42.8, 3], [1.8, 0.6, 3], p['cuervo'])
    c.bone('cuervo_cabeza', [4.9, 44.4, -1.2], 'cuervo')
    c.part('cuervo_cabeza', [3.9, 44, -2.8], [2, 2, 2.2], p['cuervo'])
    c.part('cuervo_cabeza', [4.5, 44.5, -4.2], [0.8, 0.7, 1.5], p['pico'])
    c.part('cuervo_cabeza', [3.8, 45.1, -2.4], [2.2, 0.5, 0.5], p['ojo_cuervo'])
    # la calabaza gigante (solo se ve en su ataque)
    c.bone('calabaza_gigante', [0, 58, 0], 'body')
    c.part('calabaza_gigante', [-7, 58, -7], [14, 12, 14], p['calabaza'])
    c.bone('cg_cara', [0, 64, -7], 'calabaza_gigante')
    c.plane('cg_cara', [-7, 58, -7.05], 14, 12, p['cara'](CARA_G))
    c.glow('cg_cara')
    return c


def calabaza(nombre, tam, tabla, f=0):
    """El proyectil: una calabaza tallada (con su luz) y un pedazo de tallo, centrada en 0. {@code f}: los colores de qué fase
    (2 = podrida, con la luz verde, como la que carga en la fase 3)."""
    p = pinturas(f)
    w = len(tabla[0])
    hh = len(tabla)
    c = Creature('geometry.harvest_crops.' + nombre, 64, 64, seed=5)
    c.bone('cal', [0, 0, 0])
    c.part('cal', [-w / 2, -hh / 2, -w / 2], [w, hh, w], p['calabaza'])
    c.part('cal', [-0.75, hh / 2, -0.75], [1.5, 2, 1.5], lambda fa, x, y, ww, h2: (80, 110, 40))
    c.bone('cal_cara', [0, 0, 0], 'cal')
    c.plane('cal_cara', [-w / 2, -hh / 2, -w / 2 - 0.05], w, hh, p['cara'](tabla))
    c.glow('cal_cara')
    c.build(os.path.join(A, 'geo', nombre + '.geo.json'), os.path.join(A, 'textures', 'entity', nombre + '.png'))


def anims():
    an = []
    # quieto: se mece en su palo, la cabeza ladeada, el cuervo mira a todos lados
    L = 3.2
    a = Anim('idle', L, True)
    a.rot('body', cyc([[0, 0, -3], [0, 0, 3]], L))
    a.rot('head', cyc([[6, 8, 10], [4, -6, 14], [8, 4, 8]], L))
    a.rot('arm_r', cyc([[0, 0, -8], [0, 0, -4]], L, 0.2)).rot('arm_l', cyc([[0, 0, 8], [0, 0, 4]], L, 0.3))
    a.rot('faldon_r', cyc([[3, 0, 0], [-2, 0, 0]], L)).rot('faldon_l', cyc([[-2, 0, 0], [3, 0, 0]], L))
    a.rot('cuervo_cabeza', {0: [0, 0, 0], 0.9: ([0, 50, 0], S), 1.5: ([0, 50, 0], S), 2.2: ([0, -40, 0], S), 2.8: ([0, -40, 0], S), L: [0, 0, 0]})
    a.rot('guadana', cyc([[0, 0, 4], [0, 0, -2]], L))
    an.append(a)
    # brinco: se aplasta, salta (el palo se estira), cae y rebota; el abrigo y los brazos aletean
    a = Anim('brinco', 0.7, False)
    a.scale('root', {0: [1, 1, 1], 0.1: ([1.12, 0.84, 1.12], OUT), 0.22: ([0.92, 1.14, 0.92], OUT), 0.45: ([1, 1, 1], S),
                     0.58: ([1.08, 0.9, 1.08], OUT), 0.7: [1, 1, 1]})
    a.rot('arm_r', {0: [0, 0, 0], 0.15: ([0, 0, 30], OUT), 0.45: ([0, 0, -15], S), 0.7: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.15: ([0, 0, -30], OUT), 0.45: ([0, 0, 15], S), 0.7: [0, 0, 0]})
    a.rot('faldon_r', {0: [0, 0, 0], 0.2: ([-25, 0, 10], OUT), 0.5: ([10, 0, 0], S), 0.7: [0, 0, 0]})
    a.rot('faldon_l', {0: [0, 0, 0], 0.2: ([-25, 0, -10], OUT), 0.5: ([10, 0, 0], S), 0.7: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.12: ([12, 0, 6], OUT), 0.3: ([-8, 0, -4], S), 0.6: ([6, 0, 4], S), 0.7: [0, 0, 0]})
    a.sound(0.05, 'harvest_crops:espantajo.brinco')
    an.append(a)
    # en el aire (entre brincos grandes): los brazos arriba, el abrigo flotando
    a = Anim('aire', 1.0, True)
    a.rot('arm_r', cyc([[0, 0, 40], [0, 0, 30]], 1.0)).rot('arm_l', cyc([[0, 0, -40], [0, 0, -30]], 1.0))
    a.rot('faldon_r', cyc([[-30, 0, 10], [-20, 0, 6]], 0.5)).rot('faldon_l', cyc([[-30, 0, -10], [-20, 0, -6]], 0.5))
    an.append(a)
    # guadañazo: la echa para atrás, se tuerce y barre todo lo de enfrente
    a = Anim('guadanazo', 1.5, False)
    a.rot('body', {0: [0, 0, 0], 0.6: ([0, 50, 0], S), 0.78: ([0, -60, 0], IN), 1.1: ([0, -50, 0], S), 1.5: [0, 0, 0]})
    a.rot('arm_r', {0: [0, 0, 0], 0.6: ([0, 40, 40], S), 0.78: ([0, -20, -10], IN), 1.1: ([0, -15, -6], S), 1.5: [0, 0, 0]})
    a.rot('guadana', {0: [0, 0, 0], 0.6: ([-30, 0, -50], S), 0.78: ([-80, 0, -70], IN), 1.1: ([-70, 0, -60], S), 1.5: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.6: ([0, 30, -20], S), 0.78: ([0, -30, 10], IN), 1.5: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.6: ([10, -40, 0], S), 0.8: ([0, 30, 0], IN), 1.5: [0, 0, 0]})
    a.rot('faldon_r', {0: [0, 0, 0], 0.8: ([-20, 0, 20], OUT), 1.5: [0, 0, 0]}).rot('faldon_l', {0: [0, 0, 0], 0.8: ([-20, 0, -20], OUT), 1.5: [0, 0, 0]})
    a.sound(0.7, 'harvest_crops:espantajo.guadana')
    an.append(a)
    # lanzar: mete la mano al abrigo, saca una calabaza y la avienta con todo
    a = Anim('lanzar', 1.1, False)
    a.rot('arm_l', {0: [0, 0, 0], 0.25: ([30, 60, 30], S), 0.5: ([-60, 0, -60], S), 0.62: ([-30, -40, 10], IN), 1.1: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.5: ([-10, -25, 0], S), 0.65: ([12, 25, 0], IN), 1.1: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: ([-15, 0, 10], S), 0.7: ([10, 0, -5], OUT), 1.1: [0, 0, 0]})
    a.sound(0.55, 'harvest_crops:espantajo.lanzar')
    an.append(a)
    # salto grande: se agacha mucho, sale disparado, se encoge en el aire y cae con todo
    a = Anim('salto', 1.6, False)
    a.scale('root', {0: [1, 1, 1], 0.45: ([1.2, 0.7, 1.2], S), 0.55: ([0.85, 1.3, 0.85], OUT), 0.8: ([1, 1, 1], S), 1.2: [1, 1, 1],
                     1.28: ([1.25, 0.72, 1.25], OUT), 1.6: [1, 1, 1]})
    a.rot('arm_r', {0: [0, 0, 0], 0.45: ([0, 0, -20], S), 0.6: ([0, 0, 70], OUT), 1.15: ([0, 0, 60], S), 1.28: ([0, 0, -30], OUT), 1.6: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.45: ([0, 0, 20], S), 0.6: ([0, 0, -70], OUT), 1.15: ([0, 0, -60], S), 1.28: ([0, 0, 30], OUT), 1.6: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.45: ([20, 0, 0], S), 0.65: ([-25, 0, 0], OUT), 1.28: ([25, 0, 8], OUT), 1.6: [0, 0, 0]})
    a.rot('faldon_r', {0: [0, 0, 0], 0.6: ([-40, 0, 15], OUT), 1.2: ([-30, 0, 10], S), 1.35: ([15, 0, 0], OUT), 1.6: [0, 0, 0]})
    a.rot('faldon_l', {0: [0, 0, 0], 0.6: ([-40, 0, -15], OUT), 1.2: ([-30, 0, -10], S), 1.35: ([15, 0, 0], OUT), 1.6: [0, 0, 0]})
    a.sound(0.5, 'harvest_crops:espantajo.brinco')
    an.append(a)
    # raíces: sube los brazos y los clava en la tierra (de ahí salen las raíces)
    a = Anim('raices', 1.6, False)
    a.rot('arm_r', {0: [0, 0, 0], 0.5: ([0, 0, 80], S), 0.75: ([0, 0, -55], IN), 1.2: ([0, 0, -50], S), 1.6: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.5: ([0, 0, -80], S), 0.75: ([0, 0, 55], IN), 1.2: ([0, 0, 50], S), 1.6: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.5: ([-15, 0, 0], S), 0.75: ([30, 0, 0], IN), 1.2: ([28, 0, 0], S), 1.6: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: ([-25, 0, 0], S), 0.8: ([20, 0, 0], OUT), 1.6: [0, 0, 0]})
    a.scale('root', {0: [1, 1, 1], 0.75: [1, 1, 1], 0.82: ([1.1, 0.9, 1.1], OUT), 1.0: [1, 1, 1]})
    a.sound(0.75, 'harvest_crops:espantajo.raices')
    an.append(a)
    # hundirse: gira y se mete en la tierra (se queda abajo)
    a = Anim('hundirse', 1.1, 'hold')
    a.pos('root', {0: [0, 0, 0], 0.2: ([0, 4, 0], OUT), 1.0: ([0, -64, 0], IN), 1.1: [0, -64, 0]})
    a.rot('root', {0: [0, 0, 0], 1.0: ([0, 540, 0], IN), 1.1: [0, 540, 0]})
    a.rot('arm_r', {0: [0, 0, 0], 0.3: ([0, 0, 70], OUT), 1.1: [0, 0, 70]}).rot('arm_l', {0: [0, 0, 0], 0.3: ([0, 0, -70], OUT), 1.1: [0, 0, -70]})
    a.sound(0.1, 'harvest_crops:espantajo.hundirse')
    an.append(a)
    # emerger: sale de la tierra temblando, levanta la cabeza (se prende la luz), abre los brazos y se ríe
    a = Anim('emerger', 3.0, False)
    a.pos('root', {0: [0, -64, 0], 1.6: ([0, 0, 0], OUT), 3.0: [0, 0, 0]})
    a.rot('root', {0: [0, 0, 0], 0.3: [0, 0, 4], 0.5: [0, 0, -4], 0.7: [0, 0, 4], 0.9: [0, 0, -4], 1.1: [0, 0, 3], 1.3: [0, 0, -2], 1.6: [0, 0, 0]})
    a.rot('head', {0: [60, 0, 0], 1.6: ([55, 0, 10], S), 1.9: ([-20, 0, 0], OUT), 2.5: ([-12, 0, 6], S), 3.0: [0, 0, 0]})
    a.rot('arm_r', {0: [0, 0, -60], 1.6: ([0, 0, -55], S), 2.2: ([0, 0, 45], OUT), 2.7: ([0, 0, 40], S), 3.0: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 60], 1.6: ([0, 0, 55], S), 2.2: ([0, 0, -45], OUT), 2.7: ([0, 0, -40], S), 3.0: [0, 0, 0]})
    a.scale('cara', {0: [0, 0, 0], 1.75: [0, 0, 0], 1.85: ([1.2, 1.2, 1.2], OUT), 2.0: [1, 1, 1]})
    a.pos('cuervo', {0: [0, 0, 0], 2.0: [0, 0, 0], 2.3: ([6, 10, -4], OUT), 2.7: ([2, 4, 0], S), 3.0: [0, 0, 0]})
    a.sound(0.0, 'harvest_crops:espantajo.emerger')
    a.sound(1.9, 'harvest_crops:espantajo.risa')
    an.append(a)
    # brotar: sale de golpe de la tierra (al volver de "bajo tierra" y al aparecer un señuelo): salta afuera, cae y se sacude
    a = Anim('brotar', 1.2, False)
    a.pos('root', {0: [0, -64, 0], 0.32: ([0, 7, 0], OUT), 0.55: ([0, 0, 0], IN), 0.66: ([0, -1.5, 0], OUT), 0.8: ([0, 0, 0], S)})
    a.rot('root', {0: [0, -180, 0], 0.4: ([0, 0, 0], OUT), 1.2: [0, 0, 0]})
    a.scale('root', {0: [0.8, 1.25, 0.8], 0.32: ([0.9, 1.15, 0.9], OUT), 0.55: ([1.16, 0.82, 1.16], IN), 0.75: ([0.96, 1.05, 0.96], S),
                     0.95: [1, 1, 1]})
    a.rot('arm_r', {0: [0, 0, 75], 0.32: ([0, 0, 80], OUT), 0.6: ([0, 0, -20], IN), 0.9: ([0, 0, 10], S), 1.2: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, -75], 0.32: ([0, 0, -80], OUT), 0.6: ([0, 0, 20], IN), 0.9: ([0, 0, -10], S), 1.2: [0, 0, 0]})
    a.rot('head', {0: [-30, 0, 0], 0.32: ([-25, 0, 0], OUT), 0.6: ([18, 0, 8], IN), 0.9: ([-6, 0, -4], S), 1.2: [0, 0, 0]})
    a.rot('faldon_r', {0: [-50, 0, 20], 0.55: ([-40, 0, 15], S), 0.7: ([10, 0, 0], OUT), 1.0: [0, 0, 0]})
    a.rot('faldon_l', {0: [-50, 0, -20], 0.55: ([-40, 0, -15], S), 0.7: ([10, 0, 0], OUT), 1.0: [0, 0, 0]})
    a.pos('sombrero', {0: [0, 0, 0], 0.4: ([0, 4, 0], OUT), 0.62: ([0, 0, 0], IN), 1.2: [0, 0, 0]})
    a.sound(0.0, 'harvest_crops:espantajo.raices')
    a.sound(0.55, 'harvest_crops:espantajo.aterriza')
    an.append(a)
    # enterrado: dormido bajo la tierra, en la misma postura con la que empieza "emerger" (Despertar del Core)
    a = Anim('enterrado', 1.0, True)
    a.pos('root', [0, -64, 0])
    a.rot('head', [60, 0, 0]).rot('arm_r', [0, 0, -60]).rot('arm_l', [0, 0, 60])
    a.scale('cara', [0, 0, 0])
    an.append(a)
    # absorber la cosecha: brazos al cielo, la cabeza para atrás y temblando (dura lo que dura el ataque)
    a = Anim('absorber', 5.0, False)
    a.rot('arm_r', {0: [0, 0, 0], 0.5: ([0, 0, 75], OUT), 4.6: ([0, 0, 70], S), 5.0: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.5: ([0, 0, -75], OUT), 4.6: ([0, 0, -70], S), 5.0: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: ([-35, 0, 0], OUT), 4.6: ([-30, 0, 0], S), 5.0: [0, 0, 0]})
    vib = {0: [0, 0, 0]}
    for i in range(1, 46):
        vib[round(0.5 + i * 0.09, 3)] = [((-1) ** i) * 0.5, 0, ((-1) ** (i // 2)) * 0.4]
    vib[5.0] = [0, 0, 0]
    a.pos('body', vib)
    a.scale('cara', {0: [1, 1, 1], 0.6: ([1.25, 1.25, 1.25], S), 4.6: ([1.25, 1.25, 1.25], S), 5.0: [1, 1, 1]})
    a.pos('sombrero', {0: [0, 0, 0], 0.6: ([0, 2, 0], S), 4.6: ([0, 2.5, 0], S), 5.0: [0, 0, 0]})
    a.sound(0.2, 'harvest_crops:espantajo.absorber')
    an.append(a)
    # aturdido: la cabeza le da vueltas, se dobla y los brazos cuelgan
    a = Anim('aturdido', 3.0, False)
    a.rot('body', {0: [0, 0, 0], 0.3: ([25, 0, 10], OUT), 2.6: ([22, 0, -8], S), 3.0: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: ([20, 0, 30], OUT), 0.9: ([15, 0, -30], S), 1.5: ([20, 0, 30], S), 2.1: ([15, 0, -30], S),
                   2.6: ([20, 0, 25], S), 3.0: [0, 0, 0]})
    a.rot('arm_r', {0: [0, 0, 0], 0.3: ([0, 0, -50], OUT), 2.6: ([0, 0, -46], S), 3.0: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.3: ([0, 0, 50], OUT), 2.6: ([0, 0, 46], S), 3.0: [0, 0, 0]})
    a.rot('sombrero', {0: [0, 0, 0], 0.3: ([0, 0, -25], OUT), 2.6: ([0, 0, -22], S), 3.0: [0, 0, 0]})
    a.pos('sombrero', {0: [0, 0, 0], 0.3: ([-3, -1, 0], OUT), 2.6: ([-3, -1, 0], S), 3.0: [0, 0, 0]})
    a.pos('cuervo', {0: [0, 0, 0], 0.4: ([0, 6, 0], OUT), 1.4: ([-4, 7, -2], S), 2.4: ([3, 6, 2], S), 3.0: [0, 0, 0]})
    an.append(a)
    # calabaza gigante: la levanta con los dos brazos (va creciendo) y la avienta
    a = Anim('gigante', 2.4, False)
    # crece hasta el doble (1.75 bloques, como la que sale volando: ProyectilTipo con tamaño 2)
    a.scale('calabaza_gigante', {0: [0, 0, 0], 0.2: [0.2, 0.2, 0.2], 1.2: ([2, 2, 2], OUT), 1.6: [2.1, 2.1, 2.1], 1.62: [0, 0, 0],
                                 2.4: [0, 0, 0]})
    a.pos('calabaza_gigante', {0: [0, 0, 0], 1.45: [0, 0, 0], 1.6: ([0, -2, -10], IN), 1.62: [0, 0, 0]})
    a.rot('arm_r', {0: [0, 0, 0], 0.4: ([0, 0, 95], S), 1.45: ([0, 0, 100], S), 1.62: ([-50, 0, 30], IN), 2.4: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.4: ([0, 0, -95], S), 1.45: ([0, 0, -100], S), 1.62: ([-50, 0, -30], IN), 2.4: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 1.45: ([-14, 0, 0], S), 1.65: ([18, 0, 0], IN), 2.4: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: ([-30, 0, 0], S), 1.45: ([-25, 0, 0], S), 1.65: ([15, 0, 0], IN), 2.4: [0, 0, 0]})
    a.sound(0.3, 'harvest_crops:espantajo.risa')
    a.sound(1.55, 'harvest_crops:espantajo.lanzar')
    an.append(a)
    # risa (al cambiar de fase): echa la cabeza para atrás y se sacude
    a = Anim('risa', 2.0, False)
    a.rot('head', {0: [0, 0, 0], 0.2: ([-30, 0, 0], OUT), 0.4: [-20, 0, 5], 0.6: [-30, 0, -5], 0.8: [-20, 0, 5], 1.0: [-30, 0, -5],
                   1.2: [-20, 0, 5], 1.6: ([-25, 0, 0], S), 2.0: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.2: ([-10, 0, 0], OUT), 0.5: [-6, 0, 0], 0.7: [-12, 0, 0], 0.9: [-6, 0, 0], 1.1: [-12, 0, 0], 2.0: [0, 0, 0]})
    a.rot('arm_r', {0: [0, 0, 0], 0.3: ([0, 0, 25], OUT), 1.6: ([0, 0, 20], S), 2.0: [0, 0, 0]})
    a.rot('arm_l', {0: [0, 0, 0], 0.3: ([0, 0, -25], OUT), 1.6: ([0, 0, -20], S), 2.0: [0, 0, 0]})
    a.scale('cara', {0: [1, 1, 1], 0.2: ([1.3, 1.3, 1.3], OUT), 1.6: ([1.2, 1.2, 1.2], S), 2.0: [1, 1, 1]})
    a.sound(0.1, 'harvest_crops:espantajo.risa')
    an.append(a)
    a = Anim('hurt', 0.4, False)
    a.rot('body', {0: [0, 0, 0], 0.08: ([-8, 0, 8], OUT), 0.4: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.08: ([-14, 12, 0], OUT), 0.4: [0, 0, 0]})
    an.append(a)
    # muere: se dobla, la cabeza se cae y rueda, el sombrero sale volando, se desploma
    a = Anim('death', 2.6, 'hold')
    a.rot('body', {0: [0, 0, 0], 0.3: ([-15, 0, 0], OUT), 1.0: ([35, 0, 10], S), 2.0: ([70, 0, 20], IN), 2.6: [70, 0, 20]})
    a.pos('head', {0: [0, 0, 0], 0.9: [0, 0, 0], 1.6: ([2, -40, -12], IN), 2.0: ([4, -40, -18], OUT), 2.6: [5, -40, -19]})
    a.rot('head', {0: [0, 0, 0], 0.9: [0, 0, 0], 1.6: ([90, 0, 30], IN), 2.0: ([170, 0, 40], OUT), 2.6: [175, 0, 40]})
    a.pos('sombrero', {0: [0, 0, 0], 0.4: ([2, 10, 4], OUT), 1.2: ([10, -30, 12], IN), 2.6: [10, -30, 12]})
    a.rot('sombrero', {0: [0, 0, 0], 1.2: ([20, 200, 80], IN), 2.6: [20, 200, 80]})
    a.scale('cara', {0: [1, 1, 1], 1.8: ([1, 1, 1], S), 2.4: ([0, 0, 0], S), 2.6: [0, 0, 0]})
    a.rot('arm_r', {0: [0, 0, 0], 1.0: ([0, 0, -70], S), 2.6: [0, 0, -70]}).rot('arm_l', {0: [0, 0, 0], 1.0: ([0, 0, 70], S), 2.6: [0, 0, 70]})
    a.rot('poste', {0: [0, 0, 0], 1.4: [0, 0, 0], 2.2: ([0, 0, 80], IN), 2.6: [0, 0, 80]})
    a.pos('cuervo', {0: [0, 0, 0], 0.5: ([0, 14, 0], OUT), 1.5: ([20, 40, 10], IN), 2.6: [20, 40, 10]})
    a.sound(0.1, 'harvest_crops:espantajo.muere')
    an.append(a)
    # los señuelos: clavados en su palo, en cruz, con la cabeza colgando
    a = Anim('plantado', 4.0, True)
    a.rot('head', cyc([[22, 0, 10], [20, 0, 14]], 4.0))
    a.rot('arm_r', [0, 0, -6]).rot('arm_l', [0, 0, 6])
    a.rot('body', cyc([[0, 0, -1.5], [0, 0, 1.5]], 4.0))
    an.append(a)
    # un señuelo escupe un cuervito: el abrigo se abre y sale volando
    a = Anim('escupir', 1.0, False)
    a.rot('faldon_r', {0: [0, 0, 0], 0.25: ([-60, 0, 30], OUT), 0.7: ([-50, 0, 25], S), 1.0: [0, 0, 0]})
    a.rot('faldon_l', {0: [0, 0, 0], 0.25: ([-60, 0, -30], OUT), 0.7: ([-50, 0, -25], S), 1.0: [0, 0, 0]})
    a.rot('head', {0: [22, 0, 10], 0.2: ([-10, 0, 0], OUT), 0.7: ([0, 0, 4], S), 1.0: [22, 0, 10]})
    a.sound(0.2, 'harvest_crops:espantajo.paja')
    an.append(a)
    save_anims('espantajo', an, os.path.join(A, 'animations', 'espantajo.animation.json'))


def construir():
    for f, nombre in ((0, 'espantajo'), (1, 'espantajo_f2'), (2, 'espantajo_f3'), (3, 'senuelo')):
        modelo(f).build(os.path.join(A, 'geo', 'espantajo.geo.json'), os.path.join(A, 'textures', 'entity', nombre + '.png'))
    calabaza('calabaza', 8, [r[1:9] for r in CARA[0:8]])
    calabaza('calabaza_podrida', 8, [r[1:9] for r in CARA[0:8]], 2)
    calabaza('calabaza_gigante', 14, CARA_G, 2)
    anims()
    print('espantapájaros maldito listo')


if __name__ == '__main__':
    construir()
