#!/usr/bin/env python3
"""Los modelos animados de los poderes de Divine Pacts (lo que aparece en el mundo al usar el poder) y el gesto que hace el jugador.

Cada poder tiene:
  geo/poder/<dios>.geo.json + textures/poder/<dios>.png   el modelo (16 píxeles = 1 bloque; el frente mira a -z, hacia donde mira
                                                           el jugador; y = 0 es el suelo)
  animations/poder/<dios>.animation.json                   su animación "aparecer" (sale, hace lo suyo y se va)
  animations/jugador.animation.json                        el gesto del jugador (una animación con el nombre del dios)
El modelo se arma en su postura "completa"; la animación lo hace brotar (escala 0 -> 1), moverse y desaparecer.

Uso: python3 herramientas/poderes.py            (escribe todo)
     python3 herramientas/poderes.py vista thor  (además deja en /tmp/poder/thor.png una tira con la animación)
Para un dios nuevo: una función con su nombre que devuelva (Poder, duración en segundos) y otra gesto_<dios>(a) para el jugador;
luego decirle a Poderes.java dónde aparece.
"""
import math
import os
import subprocess
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
sys.path.insert(0, AQUI)
from geo import Anim, Creature, save_anims  # noqa: E402
from marcas import bisel, liso, metal, mix, punta  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'divine_pacts')
SUAVE, REBOTE, CAE, SALE = 'easeInOutSine', 'easeOutBack', 'easeInQuad', 'easeOutQuad'


class Poder:
    """Un modelo con su animación "aparecer"."""

    def __init__(self, nombre, segundos, textura=512):
        self.nombre = nombre
        self.c = Creature('geometry.divine_pacts.poder.' + nombre, textura, textura, seed=7)
        self.a = Anim('aparecer', segundos, loop='hold')
        self.segundos = segundos
        self.brillan = []

    def hueso(self, nombre, pivote=(0, 0, 0), padre=None, giro=None, brilla=False):
        self.c.bone(nombre, list(pivote), padre, giro)
        if brilla:
            self.brillan.append(nombre)
        return nombre

    def caja(self, hueso, o, s, pintar, rot=None, piv=None):
        self.c.part(hueso, list(o), list(s), pintar, rotation=rot, pivot=piv)

    def brota(self, hueso, desde, hasta, fin=None, curva=REBOTE, eje=(1, 1, 1)):
        """El hueso no se ve hasta 'desde', crece hasta 'hasta' y (si hay 'fin') se encoge y desaparece en los 0.25 s antes de 'fin'."""
        nada = [1 - eje[0], 1 - eje[1], 1 - eje[2]]
        k = {0: nada, desde: nada, hasta: ([1, 1, 1], curva)}
        if fin is not None:
            k[fin - 0.25] = [1, 1, 1]
            k[fin] = ([0, 0, 0], CAE)
        self.a.scale(hueso, k)

    def guardar(self):
        self.c.glow(*self.brillan)
        self.c.build(os.path.join(A, 'geo', 'poder', self.nombre + '.geo.json'), os.path.join(A, 'textures', 'poder', self.nombre + '.png'))
        save_anims('poder_' + self.nombre, [self.a], os.path.join(A, 'animations', 'poder', self.nombre + '.animation.json'))


def pico(p, hueso, x, y, z, ancho, alto, base, medio, fin, rot=None):
    """Una púa de tres tramos que se afina (cristal, colmillo, llama), con la base en (x, y, z)."""
    piv = [x, y, z]
    for k, (a, h, col) in enumerate(((1.0, 0.5, base), (0.66, 0.3, medio), (0.34, 0.2, fin))):
        w = ancho * a
        y0 = y + alto * (0, 0.5, 0.8)[k]
        p.caja(hueso, [x - w / 2, y0, z - w / 2], [w, alto * h, w], bisel(col, 0.25), rot, piv)


# ============================================================================================== 1. Poseidón: la ola
def poseidon():
    """Una ola de ocho bloques de ancho se levanta delante de él, avanza con la cresta enroscada y rompe en espuma."""
    p = Poder('poseidon', 1.6)
    hondo, medio, claro, espuma = (14, 58, 138), (30, 124, 204), (110, 214, 244), (238, 252, 255)

    def agua(face, x, y, w, h):
        c = mix(claro, hondo, (y / max(1, h - 1)) ** 0.7)
        return mix(c, espuma, 0.3) if x % 5 == 2 else c

    def lomo(face, x, y, w, h):
        return mix(medio, claro, 0.5) if (x + y) % 4 == 0 else mix(claro, medio, y / max(1, h - 1))

    def blanca(face, x, y, w, h):
        return espuma if (x * 3 + y) % 5 else claro
    p.hueso('raiz')
    p.hueso('ola', (0, 0, 0), 'raiz')
    # la cresta: tres tramos encadenados que se doblan hacia delante (la ola "enrosca")
    p.hueso('c1', (0, 36, 0), 'ola', [24, 0, 0])
    p.hueso('c2', (0, 50, 0), 'c1', [34, 0, 0])
    p.hueso('c3', (0, 62, 0), 'c2', [38, 0, 0])
    p.hueso('gotas', (0, 60, -20), 'ola')
    for i in range(-4, 5):
        d = abs(i)
        x0, zo, alto = i * 14 - 7, d * d * 0.9, 38 - d * 2.5
        p.caja('ola', [x0, 0, -7 + zo], [14, alto, 14], agua)
        p.caja('ola', [x0 + 1, 0, 7 + zo], [12, alto * 0.6, 9], agua)
        p.caja('ola', [x0 + 2, 0, 16 + zo], [10, alto * 0.28, 9], agua)
        p.caja('ola', [x0 - 0.5, 0, -13 + zo], [15, 5, 7], blanca)
        p.caja('c1', [x0, alto - 3, -6 + zo], [14, 17, 12], agua)
        p.caja('c2', [x0 + 0.5, alto + 12, -5 + zo], [13, 14, 10], lomo)
        p.caja('c3', [x0 + 1, alto + 24, -4 + zo], [12, 10, 8], blanca)
        p.caja('c3', [x0 + 2, alto + 33, -3 + zo], [10, 5, 6], blanca)
    for k, (x, y, z, t) in enumerate(((-44, 66, -22, 4), (-24, 74, -30, 3), (-4, 80, -26, 5), (16, 72, -32, 3), (38, 68, -22, 4), (54, 56, -16, 3),
                                      (-58, 54, -14, 3), (6, 88, -18, 3), (-32, 84, -16, 2), (28, 84, -28, 2), (-14, 92, -24, 2), (46, 78, -20, 2))):
        p.caja('gotas', [x, y, z], [t, t, t], liso(espuma if k % 2 else claro))
    a = p.a
    a.scale('raiz', [2.3, 2.3, 2.3])
    a.scale('ola', {0: [1, 0, 1], 0.3: ([1, 1.08, 1], REBOTE), 1.1: [1, 1, 1], 1.38: ([1.2, 0.4, 1.1], CAE), 1.6: ([1.35, 0, 1.2], CAE)})
    a.pos('ola', {0: [0, 0, -16], 0.2: [0, 0, -20], 1.25: ([0, 0, -150], SALE), 1.6: [0, 0, -166]})
    a.rot('c1', {0: [-30, 0, 0], 0.35: ([-10, 0, 0], SALE), 1.05: ([8, 0, 0], SUAVE), 1.4: ([40, 0, 0], CAE)})
    a.rot('c2', {0: [-40, 0, 0], 0.35: ([-12, 0, 0], SALE), 1.05: ([10, 0, 0], SUAVE), 1.4: ([36, 0, 0], CAE)})
    a.rot('c3', {0: [-40, 0, 0], 0.35: ([-14, 0, 0], SALE), 1.05: ([14, 0, 0], SUAVE), 1.4: ([30, 0, 0], CAE)})
    a.pos('gotas', {0: [0, -40, 0], 0.35: [0, -6, 0], 0.9: ([0, 12, -8], SALE), 1.4: ([0, -30, -26], CAE)})
    a.scale('gotas', {0: [0, 0, 0], 0.3: [0, 0, 0], 0.45: [1, 1, 1], 1.15: [1, 1, 1], 1.4: [0, 0, 0]})
    return p


# ============================================================================================== 2. Thor: el martillo
def thor():
    """Un martillo de guerra enorme cae girando del cielo, se clava, revienta el suelo en grietas y rayos, y vuelve a subir."""
    p = Poder('thor', 1.6)
    acero, acero2, cuero, oro, luz = (150, 158, 170), (84, 90, 104), (112, 70, 40), (226, 184, 82), (255, 244, 170)

    def runas(face, x, y, w, h):
        if face in ('front', 'back') and 3 <= y <= h - 4 and (x % 6 in (1, 2)) and (y + x // 6) % 3:
            return luz
        if x in (0, w - 1) or y in (0, h - 1):
            return acero2
        return mix(acero, acero2, 0.25 * ((x + y) % 2))
    p.hueso('raiz')
    p.hueso('martillo', (0, 0, 0), 'raiz')
    p.hueso('runas', (0, 12, 0), 'martillo', brilla=True)
    p.hueso('rayos', (0, 0, 0), 'raiz', brilla=True)
    p.hueso('grietas', (0, 0, 0), 'raiz')
    # la cabeza (abajo, clavada) con dos caras y aros de oro; el mango de cuero hacia arriba con su aro
    p.caja('martillo', [-17, 0, -11], [34, 24, 22], runas)
    p.caja('martillo', [-20, 2, -9], [3, 20, 18], metal(acero2, 0.3))
    p.caja('martillo', [17, 2, -9], [3, 20, 18], metal(acero2, 0.3))
    p.caja('martillo', [-13, 24, -8], [26, 3, 16], metal(oro, 0.3))
    p.caja('martillo', [-13, -1, -8], [26, 2, 16], metal(oro, 0.3))
    p.caja('martillo', [-3, 27, -3], [6, 34, 6], lambda f, x, y, w, h: cuero if (y // 3) % 2 else mix(cuero, (0, 0, 0), 0.3))
    p.caja('martillo', [-4.5, 61, -4.5], [9, 4, 9], metal(oro, 0.3))
    p.caja('martillo', [-2, 65, -2], [4, 7, 4], metal(acero, 0.3))
    for x in (-10, -1, 8):
        p.caja('runas', [x, 7, -11.3], [3, 10, 0.4], liso(luz))
        p.caja('runas', [x, 7, 10.9], [3, 10, 0.4], liso(luz))
    # rayos: uno que baja del cielo por el mango y cuatro que corren por el suelo
    y, x = 72, 0
    for k in range(9):
        dx = (6, -8, 5, -6, 8, -5, 7, -8, 4)[k]
        p.caja('rayos', [min(x, x + dx) - 1.5, y, -1.5], [abs(dx) + 3, 3, 3], liso(luz))
        p.caja('rayos', [x + dx - 1.5, y, -1.5], [3, 22, 3], liso(luz))
        x, y = x + dx, y + 22
    for ang in (20, 110, 200, 290):
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        for k in range(5):
            r = 22 + k * 13
            d = (5, -6, 4, -5, 6)[k]
            p.caja('rayos', [ca * r - sa * d - 2, 0.5 + (k % 2) * 2, sa * r + ca * d - 2], [4, 2.5, 4], liso(luz if k % 2 else (255, 255, 255)))
            p.caja('rayos', [ca * (r + 6) - 2, 0.5, sa * (r + 6) - 2], [4, 2, 4], liso(luz))
    for ang in range(0, 360, 45):
        ca, sa = math.cos(math.radians(ang + 10)), math.sin(math.radians(ang + 10))
        for k in range(4):
            r = 20 + k * 11
            g = 5 - k
            p.caja('grietas', [ca * r - g / 2, 0.05, sa * r - g / 2], [g, 0.6, g], liso((24, 22, 26)))
        p.caja('grietas', [ca * 30 - 4, 0, sa * 30 - 4], [8, 3 + (ang // 45) % 3 * 2, 8], bisel((92, 86, 80), 0.3), [12 * sa, 0, -12 * ca],
               [ca * 30, 0, sa * 30])
    a = p.a
    a.scale('raiz', [3.2, 3.2, 3.2])
    a.pos('martillo', {0: [0, 520, 0], 0.24: ([0, 0, 0], CAE), 1.2: [0, 0, 0], 1.6: ([0, 480, 0], CAE)})
    a.rot('martillo', {0: [-720, 0, 0], 0.24: [0, 0, 0], 1.2: [0, 0, 0], 1.6: ([540, 0, 0], CAE)})
    a.scale('martillo', {0: [1, 1, 1], 0.24: [1, 1, 1], 0.28: [1.3, 0.62, 1.3], 0.46: ([1, 1, 1], REBOTE)})
    a.scale('rayos', {0: [0, 0, 0], 0.23: ([0, 0, 0], 'step'), 0.24: ([1, 1, 1], 'step'), 0.32: ([0, 0, 0], 'step'), 0.38: ([1, 1, 1], 'step'),
                      0.5: ([0.7, 1, 0.7], 'step'), 0.56: ([0, 0, 0], 'step'), 0.64: ([1.1, 1, 1.1], 'step'), 0.78: ([0, 0, 0], 'step'),
                      0.86: ([0.8, 1, 0.8], 'step'), 0.95: ([0, 0, 0], 'step')})
    a.scale('grietas', {0: [0, 0, 0], 0.24: [0, 0, 0], 0.4: ([1, 1, 1], SALE), 1.25: [1, 1, 1], 1.55: ([1, 0, 1], CAE)})
    a.scale('runas', {0: [1, 1, 1], 0.24: [1, 1, 1], 0.3: [1.02, 1.1, 1.02], 1.2: [1, 1, 1]})
    return p


# ============================================================================================== 3. Anubis: el juicio
def anubis():
    """El chacal negro y oro se alza del suelo detrás del juzgado, mirando a quien lo invocó; sobre el juzgado aparece la balanza, el
    corazón pesa más que la pluma y el chacal baja la cabeza a dictar sentencia."""
    p = Poder('anubis', 2.0)
    negro, negro2, oro, oro2, azul, luz, rojo, pluma = (22, 20, 24), (44, 40, 46), (226, 178, 70), (150, 108, 34), (40, 96, 170), (255, 222, 120), \
        (200, 40, 50), (250, 250, 240)

    def nemes(face, x, y, w, h):
        return oro if (y // 3) % 2 == 0 else azul

    def piel(face, x, y, w, h):
        return negro2 if (x * 5 + y * 3) % 11 == 0 else negro
    p.hueso('raiz')
    # el chacal: detrás del blanco (más lejos del jugador: -z) y de cara al jugador (+z)
    p.hueso('chacal', (0, 0, -40), 'raiz')
    p.hueso('cabeza', (0, 56, -40), 'chacal')
    p.hueso('ojos', (0, 70, -26), 'cabeza', brilla=True)
    p.caja('chacal', [-14, 0, -52], [28, 44, 24], piel)
    p.caja('chacal', [-22, 0, -50], [8, 34, 20], nemes)
    p.caja('chacal', [14, 0, -50], [8, 34, 20], nemes)
    p.caja('chacal', [-16, 40, -54], [32, 8, 28], metal(oro, 0.3))
    p.caja('chacal', [-15, 34, -53], [30, 6, 26], lambda f, x, y, w, h: (rojo, azul, oro)[(x // 3) % 3])
    p.caja('cabeza', [-15, 52, -54], [30, 26, 28], piel)
    p.caja('cabeza', [-7, 54, -26], [14, 12, 24], piel)
    p.caja('cabeza', [-5, 58, -4], [10, 6, 3], liso(negro2))
    p.caja('cabeza', [-6, 53, -24], [12, 2, 20], liso((70, 30, 30)))
    for sx in (-1, 1):
        p.caja('cabeza', [sx * 11 - 4, 76, -48], [8, 30, 7], piel, [0, 0, -sx * 8], [sx * 11, 76, -44])
        p.caja('cabeza', [sx * 11 - 2, 80, -44.5], [4, 20, 1], liso(oro2), [0, 0, -sx * 8], [sx * 11, 76, -44])
        p.caja('cabeza', [sx * 16 - 3, 52, -55], [6, 28, 30], nemes)
        p.caja('ojos', [sx * 8 - 3, 67, -26.4], [6, 4, 0.8], liso(luz))
    p.caja('cabeza', [-16, 76, -55], [32, 4, 30], metal(oro, 0.3))
    # la balanza: flota sobre el blanco
    p.hueso('balanza', (0, 62, 0), 'raiz')
    p.hueso('brazo', (0, 74, 0), 'balanza')
    p.hueso('plato_corazon', (-30, 74, 0), 'brazo')
    p.hueso('plato_pluma', (30, 74, 0), 'brazo')
    p.hueso('pesos', (0, 60, 0), 'balanza', brilla=True)
    p.caja('balanza', [-2, 48, -2], [4, 30, 4], metal(oro, 0.3))
    p.caja('balanza', [-6, 78, -3], [12, 8, 6], metal(oro, 0.3))
    p.caja('balanza', [-3, 86, -1], [6, 9, 2], metal(oro, 0.3))
    p.caja('balanza', [-7, 46, -7], [14, 3, 14], metal(oro2, 0.3))
    p.caja('brazo', [-34, 73, -1.5], [68, 3, 3], metal(oro, 0.3))
    for nombre, x in (('plato_corazon', -30), ('plato_pluma', 30)):
        for dx, dz in ((-6, -6), (6, -6), (-6, 6), (6, 6)):
            p.caja(nombre, [x + dx - 0.4, 56, dz - 0.4], [0.8, 18, 0.8], liso(oro2))
        p.caja(nombre, [x - 9, 54, -9], [18, 2, 18], metal(oro, 0.3))
        p.caja(nombre, [x - 7, 52.5, -7], [14, 1.5, 14], metal(oro2, 0.3))
    p.hueso('corazon', (-30, 56, 0), 'plato_corazon', brilla=True)
    p.hueso('pluma', (30, 56, 0), 'plato_pluma', brilla=True)
    p.caja('corazon', [-34, 56, -3], [8, 7, 6], bisel(rojo, 0.3))
    p.caja('corazon', [-35, 61, -2.5], [4.5, 3, 5], liso(rojo))
    p.caja('corazon', [-29.5, 61, -2.5], [4.5, 3, 5], liso(rojo))
    p.caja('pluma', [29.4, 56, -0.5], [1.2, 13, 1], liso((200, 200, 190)))
    p.caja('pluma', [26.5, 59, -0.4], [7, 9, 0.8], liso(pluma))
    p.caja('pluma', [27.5, 68, -0.4], [5, 3, 0.8], liso(pluma))
    a = p.a
    a.scale('raiz', [2.2, 2.2, 2.2])
    a.pos('chacal', {0: [0, -110, 0], 0.5: ([0, 0, 0], REBOTE), 1.6: [0, 0, 0], 2.0: ([0, -110, 0], CAE)})
    a.rot('cabeza', {0: [0, 0, 0], 0.9: [0, 0, 0], 1.15: ([-26, 0, 0], REBOTE), 1.55: [-26, 0, 0], 1.8: [0, 0, 0]})
    a.scale('ojos', {0: [1, 1, 1], 0.9: [1, 1, 1], 1.1: [1.4, 1.6, 1], 1.5: [1.4, 1.6, 1], 1.7: [1, 1, 1]})
    p.brota('balanza', 0.25, 0.5, 1.9)
    a.rot('brazo', {0: [0, 0, 0], 0.55: [0, 0, 0], 0.75: ([0, 0, -9], SUAVE), 0.9: ([0, 0, 6], SUAVE), 1.12: ([0, 0, 24], CAE), 1.22: [0, 0, 20],
                    1.32: [0, 0, 24], 1.9: [0, 0, 24]})
    for nombre, s in (('plato_corazon', 1), ('plato_pluma', 1)):
        a.rot(nombre, {0: [0, 0, 0], 0.55: [0, 0, 0], 0.75: [0, 0, 9], 0.9: [0, 0, -6], 1.12: ([0, 0, -24], CAE), 1.22: [0, 0, -20], 1.32: [0, 0, -24],
                       1.9: [0, 0, -24]})
    return p


# ============================================================================================== 4. Quetzalcóatl: las alas
def quetzalcoatl():
    """Dos alas enormes de plumas verdes, rojas y azules se abren en su espalda y aletean (van con él mientras vuela), con las largas
    plumas de la cola ondeando detrás."""
    p = Poder('quetzalcoatl', 1.6)
    verde, verde2, rojo, azul, oro, blanco = (40, 190, 120), (18, 120, 84), (226, 60, 50), (40, 140, 220), (240, 200, 80), (240, 250, 235)

    def pluma_p(c1, c2):
        def f(face, x, y, w, h):
            if x == w // 2:
                return mix(c1, blanco, 0.5)
            return mix(c1, c2, (y / max(1, h - 1)) ** 1.5)
        return f
    p.hueso('raiz')
    p.hueso('ala_d', (-3, 21, 3), 'raiz')
    p.hueso('ala_i', (3, 21, 3), 'raiz')
    p.hueso('punta_d', (-30, 21, 3), 'ala_d')
    p.hueso('punta_i', (30, 21, 3), 'ala_i')
    p.hueso('cola', (0, 12, 3), 'raiz')
    for sx, ala, punta_h in ((-1, 'ala_d', 'punta_d'), (1, 'ala_i', 'punta_i')):
        def cx(x, w):
            return x if sx < 0 else -x - w
        # el brazo del ala (dos tramos) y tres hileras de plumas: cobertoras cortas, secundarias y las largas de la punta
        p.caja(ala, [cx(-30, 27), 20, 2.5], [27, 3, 2], bisel(verde2, 0.3))
        p.caja(punta_h, [cx(-58, 28), 20, 2.5], [28, 2.5, 2], bisel(verde2, 0.3))
        for k in range(7):
            x = -6 - k * 3.6
            p.caja(ala, [cx(x - 3.4, 3.4), 21 - (10 + k * 1.2), 3.6], [3.4, 10 + k * 1.2, 0.8], pluma_p(verde, oro))
            p.caja(ala, [cx(x - 3.4, 3.4), 21 - (22 + k * 2.2), 4.2], [3.4, 22 + k * 2.2, 0.8], pluma_p(verde, azul))
        for k in range(8):
            x = -30 - k * 3.6
            largo = 38 + k * 2.0 - max(0, k - 5) * 7
            p.caja(punta_h, [cx(x - 3.4, 3.4), 21 - 12, 3.6], [3.4, 12, 0.8], pluma_p(verde, oro))
            p.caja(punta_h, [cx(x - 3.4, 3.4), 21 - largo, 4.2], [3.4, largo, 0.8], pluma_p(verde, rojo))
    for k, (x, largo, c2) in enumerate(((-3.2, 44, rojo), (-1.0, 58, azul), (1.2, 50, rojo), (-5.0, 30, oro), (3.4, 32, oro))):
        p.caja('cola', [x, 12 - largo, 3 + k * 0.5], [2.2, largo, 0.8], pluma_p(verde, c2))
    a = p.a
    aleteo = {0: 62, 0.16: 62, 0.36: -34, 0.6: 54, 0.8: -30, 1.04: 44, 1.24: -18, 1.44: 30}
    punta_k = {0: 30, 0.16: 30, 0.36: -26, 0.6: 34, 0.8: -24, 1.04: 28, 1.24: -14, 1.44: 16}
    for sx, ala, punta_h in ((1, 'ala_d', 'punta_d'), (-1, 'ala_i', 'punta_i')):
        a.rot(ala, {t: ([8, -14 * sx, v * sx], SUAVE) for t, v in aleteo.items()})
        a.rot(punta_h, {t: ([0, 0, v * sx], SUAVE) for t, v in punta_k.items()})
        a.scale(ala, {0: [0, 0, 0], 0.14: ([2.1, 2.1, 2.1], REBOTE), 1.35: [2.1, 2.1, 2.1], 1.6: ([0, 0, 0], CAE)})
    a.rot('cola', {0: [-20, 0, 0], 0.3: ([-70, 0, 6], SUAVE), 0.7: ([-58, 0, -6], SUAVE), 1.1: ([-66, 0, 5], SUAVE), 1.6: [-30, 0, 0]})
    a.scale('cola', {0: [0, 0, 0], 0.18: ([1.8, 1.8, 1.8], REBOTE), 1.35: [1.8, 1.8, 1.8], 1.6: ([0, 0, 0], CAE)})
    return p


# ============================================================================================== 5. Lithara: las púas
def lithara():
    """Tres anillos de púas de cristal brotan del suelo de adentro hacia afuera, inclinadas hacia fuera, laten un momento y se rompen."""
    p = Poder('lithara', 1.7)
    oscuro, medio, claro, luz = (104, 64, 196), (168, 126, 246), (226, 204, 255), (250, 242, 255)
    p.hueso('raiz')
    n = 0
    pulsos = []
    for anillo, (r, cuantas, alto, ancho, sale) in enumerate(((26, 6, 30, 9, 0.04), (46, 9, 46, 12, 0.14), (70, 12, 34, 10, 0.26))):
        for k in range(cuantas):
            ang = 360.0 / cuantas * k + anillo * 17
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            x, z = ca * r, sa * r
            h = alto * (0.8 + 0.4 * ((k * 7 + anillo * 3) % 5) / 4)
            nombre = 'pua%d' % n
            # inclinada hacia fuera: gira alrededor del eje horizontal perpendicular a su radio
            p.hueso(nombre, (x, 0, z), 'raiz', [16 * sa + 4, 0, -16 * ca])
            pico(p, nombre, x, 0, z, ancho, h, oscuro, medio, claro)
            p.hueso(nombre + '_luz', (x, h * 0.8, z), nombre, brilla=True)
            w = ancho * 0.36
            p.caja(nombre + '_luz', [x - w / 2, h * 0.86, z - w / 2], [w, h * 0.16, w], liso(luz))
            t0 = sale + 0.012 * k
            p.a.scale(nombre, {0: [0.4, 0, 0.4], t0: [0.4, 0, 0.4], t0 + 0.16: ([1, 1, 1], REBOTE), 1.28 + anillo * 0.05: [1, 1, 1],
                               1.4 + anillo * 0.05: ([1.15, 0.5, 1.15], CAE), 1.52 + anillo * 0.05: ([0, 0, 0], CAE)})
            pulsos.append(nombre + '_luz')
            n += 1
    p.a.scale('raiz', [2.3, 2.3, 2.3])
    for nombre in pulsos:
        p.a.scale(nombre, {0: [1, 1, 1], 0.5: [1, 1, 1], 0.7: ([1.5, 1.2, 1.5], SUAVE), 0.9: ([1, 1, 1], SUAVE), 1.1: ([1.5, 1.2, 1.5], SUAVE),
                           1.28: [1, 1, 1]})
    return p


def zigzag(p, hueso, x, z, y0, y1, grueso, color, tramos=8, ancho=9, semilla=1):
    """Un rayo en zigzag de arriba (y1) a abajo (y0), hecho de tramos verticales unidos por codos."""
    import random
    r = random.Random(semilla)
    paso = (y1 - y0) / tramos
    cx = x
    for k in range(tramos):
        nx = x if k == tramos - 1 else x + r.uniform(-ancho, ancho)
        ya = y1 - paso * (k + 1)
        p.caja(hueso, [cx - grueso / 2, ya, z - grueso / 2], [grueso, paso + 0.5, grueso], liso(color))
        p.caja(hueso, [min(cx, nx) - grueso / 2, ya, z - grueso / 2], [abs(nx - cx) + grueso, grueso, grueso], liso(color))
        cx = nx


def parpadeo(a, hueso, momentos, dura=0.1):
    """El hueso solo se ve (a su tamaño) en esos momentos: sirve para rayos y destellos."""
    k = {0: ([0, 0, 0], 'step')}
    for t in momentos:
        k[t] = ([1, 1, 1], 'step')
        k[t + dura] = ([0, 0, 0], 'step')
    a.scale(hueso, k)


# ============================================================================================== 6. Zeus: la tormenta
def zeus():
    """Un nubarrón enorme se cierra girando sobre él y descarga siete rayos gigantes que caen uno tras otro alrededor."""
    import random
    p = Poder('zeus', 2.3, 1024)
    r = random.Random(11)
    gris, gris2, claro, luz, blanco = (54, 58, 76), (84, 90, 112), (140, 148, 172), (255, 240, 150), (255, 255, 255)
    p.hueso('raiz')
    p.hueso('nube', (0, 66, 0), 'raiz')
    for k in range(34):
        ang, rad = r.uniform(0, 6.283), 100 * math.sqrt(r.uniform(0.02, 1))
        w, h = r.uniform(26, 44), r.uniform(12, 20)
        x, z, y = math.cos(ang) * rad, math.sin(ang) * rad, 62 + r.uniform(-6, 10)
        c = (gris, gris2, claro)[k % 3]
        p.caja('nube', [x - w / 2, y, z - w / 2], [w, h, w], lambda f, xx, yy, ww, hh, c=c: mix(claro, c, min(1, yy / max(1, hh - 1) + 0.25))
               if f != 'bottom' else mix(c, (20, 20, 30), 0.5))
    centro = [(0, 0, 7)] + [(math.cos(math.radians(a)) * 74, math.sin(math.radians(a)) * 74, 4.5) for a in range(20, 380, 60)]
    for k, (x, z, g) in enumerate(centro):
        h = 'rayo%d' % k
        p.hueso(h, (x, 66, z), 'raiz', brilla=True)
        zigzag(p, h, x, z, 0, 66, g, luz if k else blanco, 6, 10 if k else 13, semilla=20 + k)
        p.caja(h, [x - g * 2, 0, z - g * 2], [g * 4, 1.2, g * 4], liso(luz))
        p.hueso('quema%d' % k, (x, 0, z), 'raiz')
        p.caja('quema%d' % k, [x - g * 2.6, 0.05, z - g * 2.6], [g * 5.2, 0.5, g * 5.2], liso((26, 24, 28)))
    a = p.a
    a.scale('raiz', [2.4, 2.4, 2.4])
    a.scale('nube', {0: [0.1, 0.3, 0.1], 0.4: ([1, 1, 1], REBOTE), 1.9: [1, 1, 1], 2.3: ([1.6, 0, 1.6], CAE)})
    a.rot('nube', {0: [0, 0, 0], 2.3: [0, 150, 0]})
    a.pos('nube', {0: [0, 60, 0], 0.4: ([0, 0, 0], SALE)})
    cuando = [0.42, 0.62, 0.78, 0.94, 1.1, 1.26, 1.42]
    for k, t in enumerate(cuando):
        parpadeo(a, 'rayo%d' % k, (t, t + 0.16) if k else (t, t + 0.2, t + 0.9, t + 1.2), 0.1 if k else 0.14)
        a.scale('quema%d' % k, {0: [0, 0, 0], t: ([0, 0, 0], 'step'), t + 0.01: ([1, 1, 1], 'step'), 2.0: [1, 1, 1], 2.3: [0, 0, 0]})
    return p


# ============================================================================================== 7. Hades: el yelmo
def hades():
    """El yelmo de la invisibilidad, negro y enorme, cae del cielo y se cierra sobre él entre llamas azules, mientras brazos de
    hueso salen del suelo a su alrededor queriendo agarrar a los vivos."""
    p = Poder('hades', 2.0, 1024)
    negro, negro2, azul, luz, hueso_c, hueso2 = (22, 24, 34), (46, 50, 66), (60, 140, 226), (150, 220, 255), (224, 218, 198), (150, 142, 120)

    def hierro(face, x, y, w, h):
        if x in (0, w - 1) or y in (0, h - 1):
            return azul
        return negro2 if (x * 3 + y * 7) % 11 == 0 else negro
    p.hueso('raiz')
    p.hueso('yelmo', (0, 0, 0), 'raiz')
    p.hueso('ojos', (0, 24, -15), 'yelmo', brilla=True)
    p.hueso('cresta', (0, 42, 0), 'yelmo', brilla=True)
    for o, t in (([-15, 4, 11], [30, 34, 4]), ([-15, 4, -15], [4, 34, 26]), ([11, 4, -15], [4, 34, 26]), ([-15, 38, -15], [30, 4, 30]),
                 ([-11, 4, -15], [7, 26, 4]), ([4, 4, -15], [7, 26, 4]), ([-11, 30, -15], [22, 8, 4]), ([-1.5, 12, -16], [3, 18, 3]),
                 ([-17, 2, -17], [34, 3, 34])):
        p.caja('yelmo', o, t, hierro)
    for sx in (-1, 1):
        p.caja('yelmo', [sx * 15 - 2, 2, -19], [4, 18, 6], hierro, [0, 0, sx * 10], [sx * 15, 20, -16])
        p.caja('ojos', [sx * 5.5 - 3.5, 21, -14.4], [7, 5, 0.6], liso(luz))
    for k in range(7):
        z = -13 + k * 4.2
        alto = 10 + (3 - abs(k - 3)) * 4
        p.caja('cresta', [-2, 42, z], [4, alto, 3.6], punta(azul, luz))
    for k in range(6):
        ang = 60 * k + 30
        x, z = math.cos(math.radians(ang)) * 46, math.sin(math.radians(ang)) * 46
        b = 'brazo%d' % k
        # inclinado hacia el centro: quiere agarrar
        p.hueso(b, (x, 0, z), 'raiz', [-14 * math.sin(math.radians(ang)), 0, 14 * math.cos(math.radians(ang))])
        p.caja(b, [x - 2, 0, z - 2], [4, 16, 4], bisel(hueso_c, 0.3))
        p.caja(b, [x - 1.5, 16, z - 1.5], [3, 14, 3], bisel(hueso2, 0.3))
        p.caja(b, [x - 4, 30, z - 2], [8, 6, 4], bisel(hueso_c, 0.3))
        for d in (-3.2, -1.1, 1.0, 3.1):
            p.caja(b, [x + d - 0.7, 36, z - 1.5], [1.4, 7 + abs(d), 1.6], liso(hueso_c))
        t0 = 0.25 + 0.07 * k
        p.a.pos(b, {0: [0, -60, 0], t0: [0, -60, 0], t0 + 0.3: ([0, 0, 0], REBOTE), 1.5: [0, 0, 0], 1.9: ([0, -60, 0], CAE)})
        p.a.rot(b, {t0 + 0.3: [0, 0, 0], t0 + 0.6: ([10 * math.sin(math.radians(ang)), 0, -10 * math.cos(math.radians(ang))], SUAVE),
                    t0 + 0.9: ([-12 * math.sin(math.radians(ang)), 0, 12 * math.cos(math.radians(ang))], SUAVE), 1.5: [0, 0, 0]})
    p.hueso('llamas', (0, 0, 0), 'raiz', brilla=True)
    for k in range(12):
        ang = 30 * k
        pico(p, 'llamas', math.cos(math.radians(ang)) * 30, 0, math.sin(math.radians(ang)) * 30, 6, 16 + (k % 3) * 6, (40, 90, 200), azul, luz)
    a = p.a
    a.scale('raiz', [2.4, 2.4, 2.4])
    a.pos('yelmo', {0: [0, 300, 0], 0.42: ([0, 17, 0], CAE), 1.5: [0, 17, 0], 2.0: [0, 30, 0]})
    a.rot('yelmo', {0: [0, -200, 0], 0.42: [0, 0, 0], 1.5: [0, 0, 0], 2.0: ([0, 260, 0], CAE)})
    a.scale('yelmo', {0: [1, 1, 1], 0.42: [1, 1, 1], 0.47: [1.25, 0.7, 1.25], 0.66: ([1, 1, 1], REBOTE), 1.5: [1, 1, 1], 2.0: ([0, 0, 0], CAE)})
    a.scale('llamas', {0: [0, 0, 0], 0.42: [0, 0, 0], 0.55: ([1, 1.6, 1], REBOTE), 0.8: [1, 0.9, 1], 1.0: [1, 1.4, 1], 1.2: [1, 0.8, 1], 1.4: [1, 1.3, 1],
                       1.8: ([1.3, 0, 1.3], CAE)})
    a.rot('llamas', {0: [0, 0, 0], 2.0: [0, -120, 0]})
    return p


# ============================================================================================== 8. Odín: el ojo
def odin():
    """Un ojo gigante se abre en el cielo frente a él, mira a un lado y a otro mientras un aro de runas gira a su alrededor y dos
    cuervos enormes vuelan en círculo."""
    p = Poder('odin', 2.3, 1024)
    blanco, azul, azul2, negro, noche, luz, pluma = (236, 240, 250), (90, 150, 240), (30, 60, 150), (10, 12, 24), (30, 36, 70), (190, 225, 255), (18, 18, 26)
    p.hueso('raiz')
    p.hueso('ojo', (0, 104, -34), 'raiz')
    p.hueso('iris', (0, 104, -34), 'ojo', brilla=True)
    p.hueso('parpado_a', (0, 124, -34), 'ojo')
    p.hueso('parpado_b', (0, 84, -34), 'ojo')
    p.hueso('runas', (0, 104, -34), 'raiz', brilla=True)
    p.hueso('haces', (0, 104, -34), 'raiz', brilla=True)
    for w, h, y in ((52, 8, 120), (72, 12, 108), (84, 8, 100), (72, 12, 88), (52, 8, 80)):
        p.caja('ojo', [-w / 2, y, -38], [w, h, 8], bisel(blanco, 0.1))
    for cara in (-39.2, -29.4):
        for w, h, y in ((14, 6, 117), (24, 8, 109), (28, 10, 99), (24, 8, 91), (14, 6, 85)):
            p.caja('iris', [-w / 2, y, cara], [w, h, 0.6], lambda f, x, yy, ww, hh: mix(azul, azul2, abs(x - ww / 2) / max(1, ww / 2)))
        for w, h, y in ((6, 4, 108), (10, 8, 100), (6, 4, 96)):
            p.caja('iris', [-w / 2, y, cara - 0.3 if cara < -34 else cara + 0.3], [w, h, 0.6], liso(negro))
    p.caja('parpado_a', [-46, 104, -41], [92, 26, 14], bisel(noche, 0.3))
    p.caja('parpado_b', [-46, 78, -41], [92, 26, 14], bisel(noche, 0.3))
    for k in range(14):
        ang = math.radians(k * 360 / 14)
        x, y = math.cos(ang) * 62, 104 + math.sin(ang) * 62
        p.caja('runas', [x - 3, y - 5, -36], [6, 10, 3], liso(luz), [0, 0, math.degrees(ang) - 90], [x, y, -34.5])
        p.caja('runas', [x - 1, y - 2, -37], [2, 4, 5], liso(azul))
    for k, x in enumerate((-40, -20, 0, 20, 40)):
        p.caja('haces', [x - 2.5, 0, -36], [5, 84, 3], liso(luz), [0, 0, -x * 0.5], [x * 0.3, 104, -34.5])
    p.hueso('orbita', (0, 0, 0), 'raiz')
    for n, sx in (('a', 1), ('b', -1)):
        c = 'cuervo_' + n
        p.hueso(c, (sx * 52, 50, 0), 'orbita', [0, 0 if sx > 0 else 180, 0])
        x = sx * 52
        p.caja(c, [x - 3, 48, -8], [6, 5, 16], bisel(pluma, 0.3))
        p.caja(c, [x - 2.5, 50, -13], [5, 5, 6], bisel(pluma, 0.3))
        p.caja(c, [x - 1, 51, -17], [2, 2, 4], liso((60, 60, 70)))
        p.caja(c, [x - 2.5, 49, 8], [5, 2, 8], liso(pluma))
        for lado, sl in (('d', -1), ('i', 1)):
            al = c + '_ala_' + lado
            p.hueso(al, (x + sl * 3, 51, 0), c)
            p.caja(al, [x + sl * 3 if sl > 0 else x - 3 - 18, 50.5, -6], [18, 1.2, 12], liso(pluma))
            p.caja(al, [x + sl * 21 if sl > 0 else x - 21 - 10, 50.5, -3], [10, 1, 8], liso((36, 36, 48)))
            p.a.rot(al, {round(t * 0.14, 3): [0, 0, sl * (48 if t % 2 else -34)] for t in range(17)})
    a = p.a
    a.scale('raiz', [2.5, 2.5, 2.5])
    for h in ('ojo', 'runas', 'haces'):
        a.pos(h, [0, -50, -50])
    a.scale('ojo', {0: [0, 0, 0], 0.3: ([1, 1, 1], REBOTE), 1.95: [1, 1, 1], 2.3: ([0, 0, 0], CAE)})
    a.pos('parpado_a', {0: [0, 0, 0], 0.4: [0, 0, 0], 0.62: ([0, 24, 0], REBOTE), 1.2: [0, 24, 0], 1.27: [0, 0, 0], 1.36: ([0, 24, 0], SALE), 1.85: [0, 24, 0],
                        2.0: [0, 0, 0]})
    a.pos('parpado_b', {0: [0, 0, 0], 0.4: [0, 0, 0], 0.62: ([0, -24, 0], REBOTE), 1.2: [0, -24, 0], 1.27: [0, 0, 0], 1.36: ([0, -24, 0], SALE),
                        1.85: [0, -24, 0], 2.0: [0, 0, 0]})
    a.pos('iris', {0: [0, 0, 0], 0.7: [0, 0, 0], 0.9: ([-16, 2, 0], SUAVE), 1.15: ([16, -2, 0], SUAVE), 1.5: ([0, 0, 0], SUAVE)})
    a.scale('iris', {0: [1, 1, 1], 1.4: [1, 1, 1], 1.55: ([1.3, 1.3, 1], REBOTE), 1.85: [1, 1, 1]})
    a.rot('runas', {0: [0, 0, 0], 2.3: [0, 0, 300]})
    a.scale('runas', {0: [0, 0, 0], 0.5: [0, 0, 0], 0.75: ([1, 1, 1], REBOTE), 1.9: [1, 1, 1], 2.2: ([1.5, 1.5, 1], CAE), 2.3: [0, 0, 0]})
    a.scale('haces', {0: [1, 0, 1], 0.62: [1, 0, 1], 0.8: ([1, 1, 1], SALE), 1.2: [1, 1, 1], 1.27: [1, 0, 1], 1.36: [1, 1, 1], 1.85: [1, 1, 1], 2.0: [1, 0, 1]})
    a.rot('orbita', {0: [0, 0, 0], 2.3: [0, -620, 0]})
    a.scale('orbita', {0: [0, 0, 0], 0.25: ([1, 1, 1], REBOTE), 2.0: [1, 1, 1], 2.3: ([0, 0, 0], CAE)})
    return p


# ============================================================================================== 9. Ra: el disco solar
def ra():
    """El disco del sol se alza a su espalda con las alas de halcón abiertas y la corona de rayos girando, se carga y dispara un
    rayo colosal hacia donde mira."""
    p = Poder('ra', 2.3, 1024)
    oro, oro2, luz, blanco, azul, rojo = (255, 196, 60), (190, 120, 20), (255, 236, 150), (255, 255, 240), (40, 110, 200), (210, 60, 40)
    p.hueso('raiz')
    p.hueso('disco', (0, 70, 20), 'raiz')
    p.hueso('nucleo', (0, 70, 17), 'disco', brilla=True)
    p.hueso('corona', (0, 70, 20), 'disco', brilla=True)
    for w, h, y in ((24, 6, 93), (40, 8, 85), (52, 12, 73), (56, 10, 63), (52, 12, 51), (40, 8, 43), (24, 6, 37)):
        p.caja('disco', [-w / 2, y, 18], [w, h, 5], metal(oro, 0.25))
    for w, h, y in ((16, 6, 83), (28, 10, 73), (32, 8, 65), (28, 10, 55), (16, 6, 49)):
        p.caja('nucleo', [-w / 2, y, 17], [w, h, 1.2], liso(luz))
    for k in range(12):
        ang = math.radians(k * 30)
        x, y = math.cos(ang) * 34, 70 + math.sin(ang) * 34
        largo = 22 if k % 2 == 0 else 13
        p.caja('corona', [x - 2.5, y, 19], [5, largo * 0.6, 3], liso(luz), [0, 0, math.degrees(ang) - 90], [x, y, 20.5])
        p.caja('corona', [x - 1.2, y + largo * 0.6, 19.6], [2.4, largo * 0.4, 1.8], liso(blanco), [0, 0, math.degrees(ang) - 90], [x, y, 20.5])
    for sx, ala in ((-1, 'ala_d'), (1, 'ala_i')):
        p.hueso(ala, (sx * 26, 70, 21), 'disco')
        for fila, (largo0, c) in enumerate(((30, oro), (40, azul), (48, rojo))):
            for k in range(9):
                x = sx * (30 + k * 8)
                largo = largo0 - k * 2.2 + fila * 2
                x0 = x - 3.6 if sx > 0 else x - 3.6
                p.caja(ala, [x0, 74 - largo - fila * 3, 21 + fila * 0.9], [7.2, largo, 0.8], lambda f, xx, yy, ww, hh, c=c: mix(c, oro2, yy / max(1, hh - 1))
                       if xx not in (0, ww - 1) else oro2)
        p.caja(ala, [sx * 26 if sx > 0 else -26 - 76, 72, 20.5], [76, 4, 2.4], metal(oro, 0.3))
    p.hueso('haz', (0, 70, 14), 'raiz', brilla=True)
    # el haz se hace corto y la animación lo estira cuatro veces a lo largo (así su textura cabe)
    p.caja('haz', [-9, 61, -94], [18, 18, 108], lambda f, x, y, w, h: luz if (x + y) % 3 else blanco)
    p.hueso('haz_centro', (0, 70, 14), 'haz', brilla=True)
    p.caja('haz_centro', [-4, 66, -95], [8, 8, 109], liso(blanco))
    for k in range(5):
        z = -6 - k * 19
        p.hueso('aro%d' % k, (0, 70, z), 'haz', brilla=True)
        for o, t in (([-16, 84, z - 0.5], [32, 3, 1]), ([-16, 53, z - 0.5], [32, 3, 1]), ([-16, 56, z - 0.5], [3, 28, 1]), ([13, 56, z - 0.5], [3, 28, 1])):
            p.caja('aro%d' % k, o, t, liso(oro))
        p.a.scale('aro%d' % k, {0: [0, 0, 1], 0.72 + k * 0.05: [0, 0, 1], 0.9 + k * 0.05: ([1.8, 1.8, 1], SALE), 1.3 + k * 0.05: ([0.6, 0.6, 1], CAE),
                                1.7: [0, 0, 1]})
        p.a.rot('aro%d' % k, {0: [0, 0, 0], 2.3: [0, 0, 200 * (1 if k % 2 else -1)]})
    a = p.a
    a.scale('raiz', [1.8, 1.8, 1.8])
    a.pos('disco', {0: [0, -120, 0], 0.45: ([0, 0, 0], REBOTE), 1.9: [0, 0, 0], 2.3: ([0, -120, 0], CAE)})
    a.scale('disco', {0: [1, 1, 1], 0.5: [1, 1, 1], 0.66: ([1.25, 1.25, 1], SALE), 0.74: ([0.9, 0.9, 1], CAE), 0.9: ([1, 1, 1], REBOTE)})
    a.rot('corona', {0: [0, 0, 0], 0.7: ([0, 0, 200], CAE), 2.3: [0, 0, 420]})
    for sx, ala in ((1, 'ala_d'), (-1, 'ala_i')):
        a.rot(ala, {0: [0, 0, 84 * sx], 0.4: [0, 0, 84 * sx], 0.62: ([0, 0, -12 * sx], REBOTE), 1.0: ([0, 0, 6 * sx], SUAVE), 1.4: ([0, 0, -8 * sx], SUAVE),
                    1.9: [0, 0, 0], 2.2: [0, 0, 84 * sx]})
    a.scale('haz', {0: [0, 0, 0], 0.7: [0, 0, 0], 0.76: ([1.5, 1.5, 4], SALE), 0.95: [1, 1, 4], 1.1: [1.3, 1.3, 4], 1.25: [1, 1, 4], 1.4: [1.2, 1.2, 4],
                    1.55: [0.8, 0.8, 4], 1.75: ([0, 0, 4], CAE)})
    return p


# ============================================================================================== 10. Nivara: la ventisca
def nivara():
    """Un copo de nieve gigante se abre girando en el suelo y del cielo caen carámbanos enormes que se clavan en anillo."""
    import random
    p = Poder('nivara', 2.0, 1024)
    r = random.Random(5)
    hielo, hielo2, claro, luz = (150, 214, 246), (86, 160, 220), (226, 246, 255), (255, 255, 255)
    p.hueso('raiz')
    p.hueso('copo', (0, 2, 0), 'raiz')
    p.hueso('copo_luz', (0, 2, 0), 'copo', brilla=True)
    for k in range(6):
        g = [0, 60 * k, 0]
        p.caja('copo', [-3, 1, -84], [6, 3, 84], bisel(hielo, 0.3), g, [0, 2, 0])
        p.caja('copo_luz', [-1, 3.6, -84], [2, 0.8, 84], liso(luz), g, [0, 2, 0])
        for z, largo in ((-34, 22), (-56, 16), (-74, 10)):
            for sx in (-1, 1):
                p.caja('copo', [0 if sx > 0 else -largo, 1.2, z - 2.5], [largo, 2.6, 5], bisel(claro, 0.3), [0, 60 * k + sx * 0, 0], [0, 2, 0])
        p.caja('copo', [-6, 0.8, -90], [12, 3.4, 8], bisel(claro, 0.3), g, [0, 2, 0])
    p.caja('copo', [-9, 0.5, -9], [18, 4.5, 18], bisel(hielo2, 0.3), [0, 30, 0], [0, 2, 0])
    p.caja('copo_luz', [-4, 5, -4], [8, 1.2, 8], liso(luz))
    for k in range(16):
        ang = math.radians(k * 360 / 16 + r.uniform(-8, 8))
        rad = r.uniform(34, 88)
        x, z, h, w = math.cos(ang) * rad, math.sin(ang) * rad, r.uniform(54, 100), r.uniform(9, 15)
        b = 'c%d' % k
        p.hueso(b, (x, 0, z), 'raiz', [r.uniform(-8, 8), 0, r.uniform(-8, 8)])
        for a0, h0, h1, col in ((1.0, 0.5, 1.0, hielo2), (0.66, 0.2, 0.5, hielo), (0.34, 0.0, 0.2, claro)):
            ww = w * a0
            p.caja(b, [x - ww / 2, h * h0, z - ww / 2], [ww, h * (h1 - h0), ww], bisel(col, 0.25))
        t0 = 0.3 + 0.045 * k
        p.a.pos(b, {0: [0, 520, 0], t0: [0, 520, 0], t0 + 0.2: ([0, -4, 0], CAE), t0 + 0.3: ([0, 0, 0], REBOTE), 1.6: [0, 0, 0]})
        p.a.scale(b, {0: [1, 1, 1], t0 + 0.2: [1, 1, 1], t0 + 0.24: [1.3, 0.8, 1.3], t0 + 0.4: ([1, 1, 1], REBOTE), 1.62: [1, 1, 1], 1.8: ([1.2, 0.3, 1.2], CAE),
                      1.95: ([0, 0, 0], CAE)})
    a = p.a
    a.scale('raiz', [2.3, 2.3, 2.3])
    a.scale('copo', {0: [0, 1, 0], 0.4: ([1, 1, 1], REBOTE), 1.55: [1, 1, 1], 1.75: ([1.35, 1, 1.35], SALE), 1.95: ([0, 1, 0], CAE)})
    a.rot('copo', {0: [0, 0, 0], 2.0: [0, 260, 0]})
    return p


def disco(p, hueso, cx, cy, z, r, grueso, pintar, filas=9):
    """Un disco de pie (mira al frente y atrás) hecho de filas: se ve redondo."""
    alto = 2.0 * r / filas
    for k in range(filas):
        y = cy - r + k * alto
        ym = (y + alto / 2 - cy) / r
        w = 2 * r * math.sqrt(max(0.05, 1 - ym * ym))
        p.caja(hueso, [cx - w / 2, y, z], [w, alto + 0.05, grueso], pintar)


def lanza(p, hueso, x, z, alto, asta, metal_c, punta_c):
    """Una lanza clavada en (x, 0, z), con la punta hacia arriba."""
    p.caja(hueso, [x - 0.9, 0, z - 0.9], [1.8, alto * 0.78, 1.8], bisel(asta, 0.3))
    p.caja(hueso, [x - 2.2, alto * 0.74, z - 2.2], [4.4, 2, 4.4], metal(metal_c, 0.3))
    pico(p, hueso, x, alto * 0.78, z, 4.6, alto * 0.22, punta_c, punta_c, (255, 255, 255))


# ============================================================================================== 11. Atenea: la égida
def atenea():
    """La égida, un escudo redondo colosal con el búho en el centro, cae del cielo y se clava delante de ella de cara al enemigo,
    mientras una falange de lanzas llueve en anillo a su alrededor."""
    p = Poder('atenea', 2.0, 1024)
    bronce, bronce2, oro, luz, azul, asta = (196, 138, 70), (120, 78, 36), (246, 206, 96), (255, 244, 190), (40, 80, 160), (110, 78, 46)

    def cara(face, x, y, w, h):
        return bronce2 if (x + y) % 7 == 0 else mix(bronce, oro, 0.25 if (x // 4 + y // 4) % 2 else 0)
    p.hueso('raiz')
    p.hueso('escudo', (0, 0, -46), 'raiz')
    p.hueso('emblema', (0, 40, -51), 'escudo', brilla=True)
    disco(p, 'escudo', 0, 40, -48, 40, 5, cara, 11)
    disco(p, 'escudo', 0, 40, -50, 33, 3, metal(oro, 0.3), 9)
    disco(p, 'escudo', 0, 40, -51.2, 28, 2, cara, 9)
    # el búho: cara redonda, dos ojos grandes y el pico
    disco(p, 'emblema', 0, 42, -52, 15, 1, liso(azul), 7)
    for sx in (-1, 1):
        disco(p, 'emblema', sx * 6.5, 46, -52.8, 5, 1, liso(luz), 5)
        p.caja('emblema', [sx * 6.5 - 1.5, 44.5, -53.2], [3, 3, 0.6], liso((20, 20, 40)))
        p.caja('emblema', [sx * 11 - 2, 54, -52.6], [4, 6, 0.8], liso(oro), [0, 0, -sx * 20], [sx * 11, 54, -52])
    p.caja('emblema', [-1.5, 36, -53], [3, 5, 1], liso(oro))
    for k in range(12):
        ang = 30 * k + 15
        x, z = math.cos(math.radians(ang)) * 62, math.sin(math.radians(ang)) * 62
        b = 'lanza%d' % k
        p.hueso(b, (x, 0, z), 'raiz', [18 * math.sin(math.radians(ang)), 0, -18 * math.cos(math.radians(ang))])
        lanza(p, b, x, z, 64, asta, oro, (230, 236, 246))
        t0 = 0.5 + 0.05 * k
        p.a.pos(b, {0: [0, 560, 0], t0: [0, 560, 0], t0 + 0.16: ([0, -6, 0], CAE), t0 + 0.26: ([0, 0, 0], REBOTE), 1.6: [0, 0, 0], 2.0: ([0, -90, 0], CAE)})
    a = p.a
    a.scale('raiz', [2.3, 2.3, 2.3])
    a.pos('escudo', {0: [0, 520, 0], 0.3: ([0, -5, 0], CAE), 0.42: ([0, 0, 0], REBOTE), 1.65: [0, 0, 0], 2.0: ([0, -110, 0], CAE)})
    a.rot('escudo', {0: [0, 540, 0], 0.3: [0, 0, 0]})
    a.scale('escudo', {0: [1, 1, 1], 0.3: [1, 1, 1], 0.34: [1.2, 0.8, 1], 0.5: ([1, 1, 1], REBOTE)})
    a.scale('emblema', {0: [1, 1, 1], 0.45: [1, 1, 1], 0.6: ([1.25, 1.25, 1], SALE), 0.8: [1, 1, 1], 1.0: ([1.2, 1.2, 1], SALE), 1.2: [1, 1, 1], 1.4: [1.15, 1.15, 1]})
    return p


# ============================================================================================== 12. Ares: el grito de guerra
def ares():
    """Siete espadas colosales revientan el suelo en abanico delante de él, de izquierda a derecha, y dos estandartes de guerra rojos
    se alzan y ondean a sus lados."""
    p = Poder('ares', 2.0, 1024)
    hierro, hierro2, rojo, rojo2, oro, luz, cuero = (150, 152, 162), (76, 78, 90), (200, 40, 36), (110, 14, 18), (226, 178, 70), (255, 120, 80), (70, 46, 34)

    def hoja(face, x, y, w, h):
        if x == w // 2:
            return hierro2
        return mix(hierro, (255, 255, 255), 0.3) if x in (0, w - 1) else hierro

    def tela(face, x, y, w, h):
        if y < 3 or x in (0, w - 1):
            return oro
        return rojo if (x // 6 + y // 6) % 2 else rojo2
    p.hueso('raiz')
    for k in range(7):
        ang = -60 + k * 20
        x, z = math.sin(math.radians(ang)) * 58, -math.cos(math.radians(ang)) * 58
        alto = 70 + (3 - abs(k - 3)) * 12
        b = 'espada%d' % k
        # inclinadas hacia fuera, como un abanico de hojas
        p.hueso(b, (x, 0, z), 'raiz', [-14 * math.cos(math.radians(ang)), 0, -16 * math.sin(math.radians(ang))])
        p.caja(b, [x - 5, 0, z - 1.2], [10, alto * 0.8, 2.4], hoja)
        p.caja(b, [x - 3.4, alto * 0.8, z - 1], [6.8, alto * 0.12, 2], hoja)
        p.caja(b, [x - 1.8, alto * 0.92, z - 0.8], [3.6, alto * 0.08, 1.6], hoja)
        p.hueso(b + '_filo', (x, 0, z), b, brilla=True)
        p.caja(b + '_filo', [x - 0.6, 2, z - 1.5], [1.2, alto * 0.9, 3], liso(luz))
        t0 = 0.16 + 0.07 * k
        p.a.pos(b, {0: [0, -130, 0], t0: [0, -130, 0], t0 + 0.14: ([0, 6, 0], SALE), t0 + 0.24: ([0, 0, 0], REBOTE), 1.55: [0, 0, 0], 1.95: ([0, -130, 0], CAE)})
        p.a.scale(b + '_filo', {0: [0, 1, 0], t0 + 0.14: [0, 1, 0], t0 + 0.2: ([2.4, 1, 1.4], SALE), t0 + 0.5: [1, 1, 1], 1.2: [1.6, 1, 1.2], 1.5: [0, 1, 0]})
    for sx, e in ((-1, 'estandarte_d'), (1, 'estandarte_i')):
        x = sx * 40
        p.hueso(e, (x, 0, 16), 'raiz')
        p.hueso(e + '_tela', (x, 100, 16), e)
        p.caja(e, [x - 1.5, 0, 14.5], [3, 108, 3], bisel(cuero, 0.3))
        p.caja(e, [x - 14, 100, 14], [28, 3, 4], metal(oro, 0.3))
        pico(p, e, x, 108, 16, 6, 14, oro, oro, (255, 240, 180))
        p.caja(e + '_tela', [x - 13, 52, 15.4], [26, 48, 1.2], tela)
        p.caja(e + '_tela', [x - 13, 44, 15.4], [8, 8, 1.2], tela)
        p.caja(e + '_tela', [x + 5, 44, 15.4], [8, 8, 1.2], tela)
        p.a.pos(e, {0: [0, -130, 0], 0.5: ([0, 0, 0], REBOTE), 1.6: [0, 0, 0], 2.0: ([0, -130, 0], CAE)})
        p.a.scale(e + '_tela', {0: [1, 0, 1], 0.45: [1, 0, 1], 0.7: ([1, 1, 1], REBOTE)})
        p.a.rot(e + '_tela', {0.7: [0, 0, 0], 0.95: ([14, 0, 5 * sx], SUAVE), 1.2: ([-10, 0, -4 * sx], SUAVE), 1.45: ([12, 0, 4 * sx], SUAVE), 1.7: [0, 0, 0]})
    p.a.scale('raiz', [2.3, 2.3, 2.3])
    return p


# ============================================================================================== 13. Hermes: el impulso
def hermes():
    """Dos alas doradas enormes le brotan de los tobillos y baten a toda velocidad mientras sale disparado (van con él)."""
    p = Poder('hermes', 1.3)
    oro, blanco, crema = (246, 206, 96), (255, 255, 250), (255, 240, 190)

    def pluma_p(face, x, y, w, h):
        return oro if x in (0, w - 1) else mix(blanco, crema, y / max(1, h - 1))
    p.hueso('raiz')
    for sx, ala in ((-1, 'ala_d'), (1, 'ala_i')):
        p.hueso(ala, (sx * 3, 3, 1), 'raiz')
        for k in range(8):
            largo = 30 - abs(k - 2) * 3.4
            x = sx * (3 + k * 3.2)
            p.caja(ala, [x - 1.6, 3, 0.6], [3.2, largo, 0.8], pluma_p, [0, 0, -sx * (14 + k * 9)], [sx * 3, 3, 1])
        p.caja(ala, [sx * 3 - 3, 1, 0], [6, 5, 2], metal(oro, 0.3))
        p.a.rot(ala, {round(t * 0.08, 3): [-20, 0, sx * (26 if t % 2 else -30)] for t in range(17)})
        p.a.scale(ala, {0: [0, 0, 0], 0.1: ([2.4, 2.4, 2.4], REBOTE), 1.1: [2.4, 2.4, 2.4], 1.3: ([0, 0, 0], CAE)})
    return p


def hermes_aros():
    """Cinco aros de oro se encienden en fila delante de él, cada uno más grande: la pista por la que sale disparado."""
    p = Poder('hermes_aros', 1.3)
    oro, luz = (246, 206, 96), (255, 250, 200)
    p.hueso('raiz')
    for k in range(5):
        z, r = -26 - k * 34, 16 + k * 3
        h = 'aro%d' % k
        p.hueso(h, (0, 16, z), 'raiz', brilla=True)
        for o, t in (([-r, 16 + r - 2, z - 1], [2 * r, 2, 2]), ([-r, 16 - r, z - 1], [2 * r, 2, 2]), ([-r, 16 - r + 2, z - 1], [2, 2 * r - 4, 2]),
                     ([r - 2, 16 - r + 2, z - 1], [2, 2 * r - 4, 2])):
            p.caja(h, o, t, liso(oro if k % 2 else luz), [0, 0, 45], [0, 16, z])
            p.caja(h, o, t, liso(luz if k % 2 else oro))
        t0 = 0.04 + k * 0.07
        p.a.scale(h, {0: [0, 0, 1], t0: [0, 0, 1], t0 + 0.14: ([1.3, 1.3, 1], REBOTE), t0 + 0.5: ([1, 1, 1], SUAVE), t0 + 0.8: ([1.8, 1.8, 1], CAE), t0 + 0.9: [0, 0, 1]})
        p.a.rot(h, {0: [0, 0, 0], 1.3: [0, 0, 260 * (1 if k % 2 else -1)]})
    p.a.scale('raiz', [2.2, 2.2, 2.2])
    return p


# ============================================================================================== 14. Loki: el trueque
def loki():
    """Sobre la víctima aparece una máscara gigante de teatro, verde y oro, que se ríe a carcajadas mientras tres dagas giran a su
    alrededor."""
    p = Poder('loki', 1.9, 1024)
    verde, verde2, oro, negro, luz = (60, 170, 90), (22, 90, 50), (240, 200, 90), (12, 16, 14), (170, 255, 150)

    def cara(face, x, y, w, h):
        if x in (0, w - 1) or y in (0, h - 1):
            return oro
        return verde2 if (x * 3 + y * 5) % 13 == 0 else verde
    p.hueso('raiz')
    p.hueso('mascara', (0, 78, 0), 'raiz')
    p.hueso('quijada', (0, 62, 0), 'mascara')
    p.hueso('ojos', (0, 88, 0), 'mascara', brilla=True)
    for w, h, y in ((44, 8, 104), (60, 12, 92), (64, 14, 78), (60, 12, 66)):
        p.caja('mascara', [-w / 2, y, -4], [w, h, 8], cara)
    for w, h, y in ((52, 8, 54), (36, 8, 46)):
        p.caja('quijada', [-w / 2, y, -4], [w, h, 8], cara)
    for cara_z in (-4.8, 4.2):
        for sx in (-1, 1):
            # ojos rasgados y cejas pícaras
            p.caja('ojos', [sx * 14 - 8, 86, cara_z], [16, 6, 0.6], liso(luz), [0, 0, sx * 16], [sx * 14, 89, cara_z])
            p.caja('mascara', [sx * 14 - 9, 95, cara_z], [18, 3, 0.6], liso(oro), [0, 0, sx * 24], [sx * 14, 96, cara_z])
        # la sonrisa: negra, de oreja a oreja, con dientes
        p.caja('mascara', [-22, 62, cara_z], [44, 6, 0.6], liso(negro))
        p.caja('quijada', [-20, 56, cara_z], [40, 6, 0.6], liso(negro))
        for k in range(6):
            p.caja('mascara', [-19 + k * 6.6, 62, cara_z - 0.1 if cara_z < 0 else cara_z + 0.1], [4.6, 3.4, 0.6], liso((240, 240, 220)))
    p.hueso('dagas', (0, 78, 0), 'raiz')
    for k in range(3):
        ang = 120 * k
        x, z = math.cos(math.radians(ang)) * 56, math.sin(math.radians(ang)) * 56
        d = 'daga%d' % k
        p.hueso(d, (x, 78, z), 'dagas')
        p.caja(d, [x - 2, 62, z - 0.8], [4, 22, 1.6], lambda f, xx, yy, ww, hh: (236, 240, 246) if xx != ww // 2 else (130, 136, 150))
        p.caja(d, [x - 5, 84, z - 1.2], [10, 2.4, 2.4], metal(oro, 0.3))
        p.caja(d, [x - 1.4, 86, z - 1.4], [2.8, 9, 2.8], bisel(verde2, 0.3))
        p.a.rot(d, {0: [0, 0, 0], 1.9: [0, 0, 720]})
    a = p.a
    a.scale('raiz', [2.2, 2.2, 2.2])
    a.scale('mascara', {0: [0, 0, 0], 0.3: ([1.15, 1.15, 1.15], REBOTE), 0.45: [1, 1, 1], 1.55: [1, 1, 1], 1.9: ([0, 0, 0], CAE)})
    a.rot('mascara', {0: [0, 180, -20], 0.3: ([0, 0, 0], SALE), 0.6: ([0, 0, 8], SUAVE), 0.8: ([0, 0, -8], SUAVE), 1.0: ([0, 0, 8], SUAVE), 1.2: ([0, 0, -8], SUAVE),
                      1.4: ([0, 0, 0], SUAVE), 1.9: [0, -180, 20]})
    a.pos('quijada', {round(0.4 + t * 0.1, 2): [0, -9 if t % 2 else 0, 0] for t in range(12)})
    a.rot('dagas', {0: [0, 0, 0], 1.9: [0, -500, 0]})
    a.scale('dagas', {0: [0, 0, 0], 0.3: [0, 0, 0], 0.5: ([1, 1, 1], REBOTE), 1.5: [1, 1, 1], 1.8: ([0.2, 1, 0.2], CAE), 1.9: [0, 0, 0]})
    return p


def loki_aro():
    """Donde él estaba queda un círculo de runas verdes girando en el suelo, con humo de espejo."""
    p = Poder('loki_aro', 1.9)
    verde, luz, oro = (60, 170, 90), (170, 255, 150), (240, 200, 90)
    p.hueso('raiz')
    p.hueso('circulo', (0, 1, 0), 'raiz', brilla=True)
    for k in range(16):
        ang = math.radians(k * 22.5)
        x, z = math.cos(ang) * 34, math.sin(ang) * 34
        p.caja('circulo', [x - 4, 0.6, z - 1.5], [8, 1.2, 3], liso(luz if k % 2 else verde), [0, -math.degrees(ang) + 90, 0], [x, 1, z])
    for k in range(8):
        ang = math.radians(k * 45 + 10)
        x, z = math.cos(ang) * 22, math.sin(ang) * 22
        r = 'runa%d' % k
        p.hueso(r, (x, 0, z), 'raiz', brilla=True)
        p.caja(r, [x - 2.5, 2, z - 0.8], [5, 9, 1.6], liso(oro if k % 2 else luz), [0, -math.degrees(ang) + 90, 0], [x, 2, z])
        p.a.pos(r, {0: [0, -14, 0], 0.2 + k * 0.04: [0, -14, 0], 0.5 + k * 0.04: ([0, 10, 0], REBOTE), 1.3: ([0, 26, 0], SUAVE), 1.7: ([0, 60, 0], CAE)})
        p.a.scale(r, {0: [1, 1, 1], 1.3: [1, 1, 1], 1.7: [0, 0, 0]})
    a = p.a
    a.scale('raiz', [2.0, 2.0, 2.0])
    a.rot('circulo', {0: [0, 0, 0], 1.9: [0, 420, 0]})
    a.scale('circulo', {0: [0, 1, 0], 0.25: ([1, 1, 1], REBOTE), 1.5: [1, 1, 1], 1.9: ([1.6, 0, 1.6], CAE)})
    return p


# ============================================================================================== 15. Hela: la cosecha
def hela():
    """Una guadaña de hueso colosal siega un círculo completo a su alrededor, y las calaveras de los segados suben del suelo y son
    arrastradas hacia ella."""
    p = Poder('hela', 1.9, 1024)
    hueso_c, hueso2, filo, luz, negro = (226, 220, 200), (150, 142, 122), (200, 236, 226), (150, 255, 226), (20, 26, 26)
    p.hueso('raiz')
    p.hueso('giro', (0, 0, 0), 'raiz')
    p.hueso('guadana', (0, 22, 0), 'giro')
    p.hueso('filo', (0, 22, -84), 'guadana', brilla=True)
    # el mango: una columna de vértebras tendida hacia delante; la hoja curva al final, hacia la izquierda
    for k in range(10):
        z = -8 - k * 8
        p.caja('guadana', [-2.5, 19.5, z - 6], [5, 5, 6], bisel(hueso_c if k % 2 else hueso2, 0.3))
        p.caja('guadana', [-4, 20.5, z - 4.5], [8, 3, 3], liso(hueso2))
    for k, (x, z, w, d) in enumerate(((0, -92, 16, 9), (-14, -96, 16, 8), (-28, -95, 15, 7), (-41, -90, 14, 6), (-52, -82, 12, 5), (-60, -72, 9, 4))):
        p.caja('guadana', [x - w, 20, z], [w, 4, d], bisel(filo, 0.3), [0, k * 9, 0], [x, 22, z + d / 2])
        p.caja('filo', [x - w, 21.4, z - 1.2], [w, 1.2, 1.6], liso(luz), [0, k * 9, 0], [x, 22, z + d / 2])
    p.caja('guadana', [-5, 17, -96], [10, 10, 10], bisel(hueso2, 0.3))
    for k in range(8):
        ang = math.radians(k * 45 + 20)
        x, z = math.cos(ang) * 66, math.sin(ang) * 66
        c = 'calavera%d' % k
        p.hueso(c, (x, 10, z), 'raiz', [0, -math.degrees(ang) - 90, 0])
        p.caja(c, [x - 6, 6, z - 6], [12, 10, 12], bisel(hueso_c, 0.2))
        p.caja(c, [x - 4, 2, z - 5], [8, 4, 9], bisel(hueso2, 0.2))
        p.hueso(c + '_ojos', (x, 10, z), c, brilla=True)
        for sx in (-1, 1):
            p.caja(c + '_ojos', [x + sx * 2.8 - 1.6, 9, z - 6.4], [3.2, 3.2, 0.8], liso(luz))
        p.caja(c, [x - 1, 6.5, z - 6.3], [2, 2.4, 0.6], liso(negro))
        t0 = 0.25 + k * 0.1
        p.a.pos(c, {0: [0, -30, 0], t0: [0, -30, 0], t0 + 0.25: ([0, 18, 0], REBOTE), 1.3: ([0, 26, 0], SUAVE),
                    1.75: ([-x * 0.9, 8, z * 0.9], CAE)})
        p.a.scale(c, {0: [1, 1, 1], 1.3: [1, 1, 1], 1.75: ([0.2, 0.2, 0.2], CAE), 1.85: [0, 0, 0]})
    a = p.a
    a.scale('raiz', [2.3, 2.3, 2.3])
    a.rot('giro', {0: [0, 60, 0], 0.2: ([0, 80, 0], SALE), 0.75: ([0, -330, 0], 'easeInOutQuad'), 1.3: ([0, -420, 0], SALE), 1.9: [0, -440, 0]})
    a.scale('guadana', {0: [0, 0, 0], 0.18: ([1, 1, 1], REBOTE), 1.4: [1, 1, 1], 1.8: ([0, 0, 0], CAE)})
    a.rot('guadana', {0: [0, 0, -20], 0.2: [0, 0, 0], 1.3: [0, 0, 0], 1.8: [0, 0, 60]})
    a.scale('filo', {0: [1, 1, 1], 0.2: [1, 1, 1], 0.5: ([1.05, 2.4, 1.05], SALE), 1.2: [1, 1, 1]})
    return p


PODERES = [poseidon, thor, anubis, quetzalcoatl, lithara, zeus, hades, odin, ra, nivara, atenea, ares, hermes, hermes_aros, loki, loki_aro, hela]


# ============================================================================================== los gestos del jugador
# Huesos: right_arm, left_arm, head, body, right_leg, left_leg. Grados como en Blockbench: un brazo a -90 en x apunta al frente y a
# -180 hacia arriba; en z, el derecho se abre hacia fuera con valores positivos y el izquierdo con negativos.
def gesto_poseidon(a):
    """Lleva los dos brazos atrás y empuja la ola hacia delante."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.14: ([42, 0, 14 * s], SUAVE), 0.3: ([-96, 0, -8 * s], REBOTE), 0.75: [-92, 0, -8 * s], 1.0: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.14: [-8, 0, 0], 0.3: ([14, 0, 0], SALE), 0.75: [12, 0, 0], 1.0: [0, 0, 0]})


def gesto_thor(a):
    """Alza el puño al cielo y lo descarga."""
    a.rot('right_arm', {0: [0, 0, 0], 0.16: ([-178, 0, 8], SALE), 0.22: [-178, 0, 8], 0.32: ([-36, 0, 0], CAE), 0.8: [-30, 0, 0], 1.05: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.16: ([20, 0, -16], SALE), 0.32: ([-20, 0, -10], CAE), 0.8: [-16, 0, -10], 1.05: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.16: [-10, 0, 0], 0.32: ([20, 0, 0], CAE), 0.8: [16, 0, 0], 1.05: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.16: [-20, 0, 0], 0.32: [14, 0, 0], 1.05: [0, 0, 0]})


def gesto_anubis(a):
    """Señala al juzgado con la izquierda y levanta la derecha, que luego baja a dictar sentencia."""
    a.rot('left_arm', {0: [0, 0, 0], 0.2: ([-92, 0, 0], SALE), 1.5: [-92, 0, 0], 1.8: ([0, 0, 0], SUAVE)})
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-160, 0, 18], SALE), 1.05: [-160, 0, 18], 1.2: ([-70, 0, 0], CAE), 1.5: [-70, 0, 0], 1.8: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.3: [-8, 0, 0], 1.2: ([12, 0, 0], CAE), 1.8: [0, 0, 0]})


def gesto_quetzalcoatl(a):
    """Abre los brazos como alas y aletea con ellas; recoge las piernas."""
    aleteo = {0: 0, 0.16: 112, 0.36: 30, 0.6: 104, 0.8: 34, 1.04: 96, 1.24: 40, 1.5: 0}
    a.rot('right_arm', {t: ([-10, 0, v], SUAVE) for t, v in aleteo.items()})
    a.rot('left_arm', {t: ([-10, 0, -v], SUAVE) for t, v in aleteo.items()})
    a.rot('right_leg', {0: [0, 0, 0], 0.3: ([24, 0, 4], SALE), 1.2: [18, 0, 4], 1.5: [0, 0, 0]})
    a.rot('left_leg', {0: [0, 0, 0], 0.3: ([-12, 0, -4], SALE), 1.2: [-8, 0, -4], 1.5: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.2: [-18, 0, 0], 1.2: [-12, 0, 0], 1.5: [0, 0, 0]})


def gesto_lithara(a):
    """Levanta los dos puños y los clava en el suelo, agachándose."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.14: ([-172, 0, 10 * s], SALE), 0.2: [-172, 0, 10 * s], 0.3: ([-52, 0, -10 * s], CAE), 0.9: [-48, 0, -10 * s],
                      1.15: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.14: [-8, 0, 0], 0.3: ([30, 0, 0], CAE), 0.9: [26, 0, 0], 1.15: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: [-20, 0, 0], 0.9: [-18, 0, 0], 1.15: [0, 0, 0]})


def gesto_zeus(a):
    """Alza los dos brazos al cielo, los sostiene mientras cae la tormenta y los baja de golpe."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.3: ([-176, 0, 22 * s], REBOTE), 1.5: [-170, 0, 26 * s], 1.7: ([-40, 0, 6 * s], CAE), 2.0: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.3: [-34, 0, 0], 1.5: [-30, 0, 0], 1.7: [10, 0, 0], 2.0: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.3: [-10, 0, 0], 1.5: [-8, 0, 0], 1.7: ([18, 0, 0], CAE), 2.0: [0, 0, 0]})


def gesto_hades(a):
    """Cruza los brazos sobre la cara y se encoge bajo el yelmo."""
    a.rot('right_arm', {0: [0, 0, 0], 0.35: ([-118, 0, -34], SALE), 1.4: [-118, 0, -34], 1.8: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.35: ([-118, 0, 34], SALE), 1.4: [-118, 0, 34], 1.8: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.42: ([22, 0, 0], CAE), 1.4: [18, 0, 0], 1.8: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.42: [20, 0, 0], 1.4: [16, 0, 0], 1.8: [0, 0, 0]})


def gesto_odin(a):
    """Se tapa un ojo con la mano derecha y extiende la izquierda hacia delante."""
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-132, 0, -28], SALE), 1.8: [-132, 0, -28], 2.1: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.4: ([-86, 0, -12], REBOTE), 1.8: [-86, 0, -12], 2.1: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.9: ([0, -24, 0], SUAVE), 1.15: ([0, 24, 0], SUAVE), 1.5: [0, 0, 0]})


def gesto_ra(a):
    """Junta fuerzas con los brazos abiertos en alto y los lanza hacia delante con el rayo."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.45: ([-150, 0, 60 * s], SALE), 0.66: [-160, 0, 66 * s], 0.76: ([-92, 0, -10 * s], CAE), 1.6: [-90, 0, -10 * s],
                      1.95: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.66: [-14, 0, 0], 0.76: ([16, 0, 0], CAE), 1.6: [12, 0, 0], 1.95: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.66: [-24, 0, 0], 0.76: [0, 0, 0]})


def gesto_nivara(a):
    """Abre los brazos del todo, echa la cabeza atrás y los cierra cuando el hielo se rompe."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.35: ([-20, 0, 108 * s], REBOTE), 1.5: [-24, 0, 100 * s], 1.7: ([-60, 0, -20 * s], CAE), 1.95: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.35: [-30, 0, 0], 1.5: [-26, 0, 0], 1.7: [12, 0, 0], 1.95: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.35: [-12, 0, 0], 1.5: [-10, 0, 0], 1.7: ([14, 0, 0], CAE), 1.95: [0, 0, 0]})


def gesto_atenea(a):
    """Planta el brazo del escudo al frente y alza la lanza con el otro."""
    a.rot('left_arm', {0: [0, 0, 0], 0.28: ([-96, 0, 24], SALE), 1.5: [-96, 0, 24], 1.85: ([0, 0, 0], SUAVE)})
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-170, 0, 20], REBOTE), 0.5: [-170, 0, 20], 0.62: ([-110, 0, 0], CAE), 1.5: [-110, 0, 0], 1.85: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: [-6, 0, 0], 0.62: ([10, 0, 0], CAE), 1.5: [8, 0, 0], 1.85: [0, 0, 0]})


def gesto_ares(a):
    """Saca el pecho con los puños en alto y ruge; luego los descarga hacia delante."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.2: ([-150, 0, 46 * s], REBOTE), 0.9: [-146, 0, 50 * s], 1.05: ([-60, 0, 20 * s], CAE), 1.5: [-56, 0, 20 * s],
                      1.8: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.2: ([-18, 0, 0], SALE), 0.9: [-16, 0, 0], 1.05: ([20, 0, 0], CAE), 1.5: [16, 0, 0], 1.8: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.2: [-30, 0, 0], 0.9: [-26, 0, 0], 1.05: [8, 0, 0], 1.8: [0, 0, 0]})


def gesto_hermes(a):
    """Se lanza de cabeza: el cuerpo tendido hacia delante y los brazos atrás."""
    a.rot('body', {0: [0, 0, 0], 0.12: ([46, 0, 0], SALE), 0.9: [42, 0, 0], 1.15: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.12: [-40, 0, 0], 0.9: [-36, 0, 0], 1.15: [0, 0, 0]})
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.12: ([70, 0, 20 * s], SALE), 0.9: [66, 0, 20 * s], 1.15: ([0, 0, 0], SUAVE)})
    a.rot('right_leg', {0: [0, 0, 0], 0.12: [40, 0, 0], 0.9: [36, 0, 0], 1.15: [0, 0, 0]})
    a.rot('left_leg', {0: [0, 0, 0], 0.12: [10, 0, 0], 0.9: [14, 0, 0], 1.15: [0, 0, 0]})


def gesto_loki(a):
    """Una reverencia burlona con un brazo abierto y un chasquido de dedos en alto."""
    a.rot('right_arm', {0: [0, 0, 0], 0.25: ([-160, 0, 30], REBOTE), 0.4: [-150, 0, 20], 0.48: ([-164, 0, 34], SALE), 1.2: [-160, 0, 30], 1.6: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.3: ([-30, 0, -70], SALE), 1.2: [-30, 0, -70], 1.6: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.6: ([0, 0, 0], SUAVE), 0.85: ([28, 0, 0], SUAVE), 1.2: [26, 0, 0], 1.6: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: [0, 0, 14], 0.85: [-20, 0, 14], 1.6: [0, 0, 0]})


def gesto_hela(a):
    """Lleva los dos brazos a un lado y siega con todo el cuerpo hacia el otro."""
    a.rot('right_arm', {0: [0, 0, 0], 0.2: ([-80, 50, 30], SALE), 0.75: ([-90, -70, -20], 'easeInOutQuad'), 1.3: [-84, -60, -16], 1.7: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.2: ([-70, 60, 0], SALE), 0.75: ([-80, -50, -30], 'easeInOutQuad'), 1.3: [-76, -44, -26], 1.7: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.2: ([0, 30, 0], SALE), 0.75: ([8, -40, 0], 'easeInOutQuad'), 1.3: [6, -34, 0], 1.7: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.75: [10, 0, 0], 1.7: [0, 0, 0]})


GESTOS = {'poseidon': (gesto_poseidon, 1.0), 'thor': (gesto_thor, 1.05), 'anubis': (gesto_anubis, 1.8), 'quetzalcoatl': (gesto_quetzalcoatl, 1.5),
          'lithara': (gesto_lithara, 1.15), 'zeus': (gesto_zeus, 2.0), 'hades': (gesto_hades, 1.8), 'odin': (gesto_odin, 2.1), 'ra': (gesto_ra, 1.95),
          'nivara': (gesto_nivara, 1.95), 'atenea': (gesto_atenea, 1.85), 'ares': (gesto_ares, 1.8), 'hermes': (gesto_hermes, 1.15),
          'loki': (gesto_loki, 1.6), 'hela': (gesto_hela, 1.7)}


def vista(nombre, cuadros=8):
    """Una tira con la animación del poder (visor del Core, fuera del juego)."""
    from PIL import Image
    os.makedirs('/tmp/poder', exist_ok=True)
    p = [f for f in PODERES if f.__name__ == nombre][0]()
    fotos = []
    for k in range(cuadros):
        t = p.segundos * (k + 0.5) / cuadros
        out = '/tmp/poder/%s_%d.png' % (nombre, k)
        env = dict(os.environ, R=A, W='330', H='300', ESC=os.environ.get('ESC', '26'))
        subprocess.run(['/home/claude/visor.sh', 'poder/' + nombre, os.path.join(A, 'textures', 'poder', nombre + '.png'), out,
                        'aparecer@%.3f@%s' % (t, os.environ.get('GIRO', '150'))], env=env, capture_output=True)
        fotos.append(Image.open(out).convert('RGB'))
    hoja = Image.new('RGB', (330 * 4, 300 * ((cuadros + 3) // 4)))
    for k, f in enumerate(fotos):
        hoja.paste(f, ((k % 4) * 330, (k // 4) * 300))
    hoja.save('/tmp/poder/%s.png' % nombre)


if __name__ == '__main__':
    for f in PODERES:
        f().guardar()
    gestos = []
    for nombre, (g, dur) in GESTOS.items():
        a = Anim(nombre, dur)
        g(a)
        gestos.append(a)
    save_anims('jugador', gestos, os.path.join(A, 'animations', 'jugador.animation.json'))
    print('poderes listos:', len(PODERES), 'modelos y', len(gestos), 'gestos')
    if len(sys.argv) > 2 and sys.argv[1] == 'vista':
        for n in sys.argv[2:]:
            vista(n)
