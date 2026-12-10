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
    a.scale('raiz', [1.25, 1.25, 1.25])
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
    a.scale('raiz', [1.8, 1.8, 1.8])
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
    a.scale('raiz', [1.5, 1.5, 1.5])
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
        a.scale(ala, {0: [0, 0, 0], 0.14: ([1, 1, 1], REBOTE), 1.35: [1, 1, 1], 1.6: ([0, 0, 0], CAE)})
    a.rot('cola', {0: [-20, 0, 0], 0.3: ([-70, 0, 6], SUAVE), 0.7: ([-58, 0, -6], SUAVE), 1.1: ([-66, 0, 5], SUAVE), 1.6: [-30, 0, 0]})
    a.scale('cola', {0: [0, 0, 0], 0.18: ([1, 1, 1], REBOTE), 1.35: [1, 1, 1], 1.6: ([0, 0, 0], CAE)})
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
    p.a.scale('raiz', [1.3, 1.3, 1.3])
    for nombre in pulsos:
        p.a.scale(nombre, {0: [1, 1, 1], 0.5: [1, 1, 1], 0.7: ([1.5, 1.2, 1.5], SUAVE), 0.9: ([1, 1, 1], SUAVE), 1.1: ([1.5, 1.2, 1.5], SUAVE),
                           1.28: [1, 1, 1]})
    return p


PODERES = [poseidon, thor, anubis, quetzalcoatl, lithara]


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


GESTOS = {'poseidon': (gesto_poseidon, 1.0), 'thor': (gesto_thor, 1.05), 'anubis': (gesto_anubis, 1.8), 'quetzalcoatl': (gesto_quetzalcoatl, 1.5),
          'lithara': (gesto_lithara, 1.15)}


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
