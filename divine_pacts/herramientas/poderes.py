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
        self.otras = []

    def clip(self, nombre, segundos, loop='hold'):
        """Otra animación del mismo modelo ("ciclo", "irse": ver Aparicion.axAnimate)."""
        a = Anim(nombre, segundos, loop=loop)
        self.otras.append(a)
        return a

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
        save_anims('poder_' + self.nombre, [self.a] + self.otras, os.path.join(A, 'animations', 'poder', self.nombre + '.animation.json'))


def pico(p, hueso, x, y, z, ancho, alto, base, medio, fin, rot=None):
    """Una púa de tres tramos que se afina (cristal, colmillo, llama), con la base en (x, y, z)."""
    piv = [x, y, z]
    for k, (a, h, col) in enumerate(((1.0, 0.5, base), (0.66, 0.3, medio), (0.34, 0.2, fin))):
        w = ancho * a
        y0 = y + alto * (0, 0.5, 0.8)[k]
        p.caja(hueso, [x - w / 2, y0, z - w / 2], [w, alto * h, w], bisel(col, 0.25), rot, piv)


# Los cinco primeros, rehechos tras la prueba de Axelis (10-dic): cada uno es una obra con entrada, momento fuerte y salida, y sus
# tiempos (en segundos) son los de poder/Actos.java (en ticks = segundos x 20). Lo que lastima se ve del tamaño de lo que lastima.
LINEAL = 'linear'


def aro(p, hueso, r, n, ancho, alto, grueso, pintar, y=0.0, giro0=0.0):
    """Un aro acostado de n piezas a radio r (cada pieza de 'ancho' a lo largo del aro, 'grueso' hacia fuera)."""
    for k in range(n):
        ang = 360.0 / n * k + giro0
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        x, z = ca * r, sa * r
        p.caja(hueso, [x - grueso / 2, y, z - ancho / 2], [grueso, alto, ancho], pintar, [0, -ang, 0], [x, y, z])


# ============================================================================================== 1. Poseidón: la ola
def poseidon():
    """El agua se junta a sus pies (0-0.6 s), se levanta una ola de 10 bloques de ancho que avanza 15 bloques con la cresta
    enroscada dejando espuma (0.6-2.2 s) y rompe en una explosión de espuma (2.2-3.1 s)."""
    p = Poder('poseidon', 3.1, 1024)
    K = 1.4                    # tamaño: todo lo de abajo está en píxeles del modelo (x K = píxeles del mundo)
    Z0, Z1 = -40 / K, -280 / K  # el frente sale a 2.5 bloques y rompe a 17.5
    hondo, medio, claro, espuma = (12, 52, 132), (28, 118, 200), (104, 208, 242), (238, 252, 255)

    def agua(face, x, y, w, h):
        c = mix(claro, hondo, (y / max(1, h - 1)) ** 0.7)
        return mix(c, espuma, 0.35) if (x * 3 + y) % 7 == 2 else c

    def lomo(face, x, y, w, h):
        return mix(medio, claro, 0.5) if (x + y) % 4 == 0 else mix(claro, medio, y / max(1, h - 1))

    def blanca(face, x, y, w, h):
        return espuma if (x * 3 + y) % 5 else claro
    p.hueso('raiz')
    # el agua que se junta: hilos de agua que corren de sus pies hacia donde se levanta la ola
    import random
    rr = random.Random(2)
    p.hueso('charco', (0, 0, Z0), 'raiz')
    for k in range(22):
        x = -54 + k * 5 + rr.uniform(-1.5, 1.5)
        largo, g = rr.uniform(14, 30), rr.uniform(0.9, 1.8)
        p.caja('charco', [x, 0.15 + (k % 3) * 0.12, Z0 + rr.uniform(2, 10)], [g, 0.5, largo], liso((espuma, claro, medio)[k % 3]))
    p.hueso('ola', (0, 0, 0), 'raiz')
    p.hueso('c1', (0, 32, 0), 'ola', [24, 0, 0])
    p.hueso('c2', (0, 44, 0), 'c1', [34, 0, 0])
    p.hueso('c3', (0, 54, 0), 'c2', [38, 0, 0])
    p.hueso('gotas', (0, 54, -16), 'ola')
    for i in range(-4, 5):
        d = abs(i)
        x0, zo, alto = i * 13 - 6.5, d * d * 0.8, 34 - d * 2.2
        p.caja('ola', [x0, 0, -7 + zo], [13, alto, 13], agua)
        p.caja('ola', [x0 + 1, 0, 6 + zo], [11, alto * 0.6, 9], agua)
        p.caja('ola', [x0 + 2, 0, 15 + zo], [9, alto * 0.28, 9], agua)
        p.caja('ola', [x0 - 0.5, 0, -13 + zo], [14, 5, 7], blanca)
        p.caja('c1', [x0, alto - 3, -6 + zo], [13, 15, 11], agua)
        p.caja('c2', [x0 + 0.5, alto + 10, -5 + zo], [12, 12, 9], lomo)
        p.caja('c3', [x0 + 1, alto + 20, -4 + zo], [11, 9, 7], blanca)
        p.caja('c3', [x0 + 2, alto + 28, -3 + zo], [9, 5, 5], blanca)
    for k, (x, y, z, t) in enumerate(((-44, 58, -22, 4), (-24, 66, -30, 3), (-4, 72, -26, 5), (16, 64, -32, 3), (38, 60, -22, 4), (52, 50, -16, 3),
                                      (-56, 48, -14, 3), (6, 80, -18, 3), (-32, 76, -16, 2), (28, 76, -28, 2), (-14, 84, -24, 2), (46, 70, -20, 2))):
        p.caja('gotas', [x, y, z], [t, t, t], liso(espuma if k % 2 else claro))
    # la estela: líneas finas de espuma (como las que deja una ola en la arena) que aparecen cuando la ola pasa y se deshacen
    N = 9
    for k in range(N):
        z = Z0 + (Z1 - Z0) * (k + 0.5) / N
        h = 'estela%d' % k
        p.hueso(h, (0, 0, z), 'raiz')
        for j in range(11):
            w = rr.uniform(8, 26)
            x = rr.uniform(-58, 58 - w)
            p.caja(h, [x, 0.12 + (j % 3) * 0.1, z + rr.uniform(-9, 9)], [w, 0.45, rr.uniform(0.9, 1.7)], liso(espuma if j % 3 else claro))
    # la rompiente: un montón de espuma que revienta donde la ola cae
    p.hueso('rompe', (0, 0, Z1 - 6), 'raiz')
    r = random.Random(4)
    for k in range(26):
        x, z, t = r.uniform(-60, 60), Z1 - 6 + r.uniform(-12, 12), r.uniform(5, 11)
        h = 'bola%d' % (k % 6)
        if k < 6:
            p.hueso(h, (0, 0, Z1 - 6), 'rompe')
        p.caja(h, [x - t / 2, r.uniform(0, 10), z - t / 2], [t, t, t], blanca if k % 3 else liso(claro))
    a = p.a
    a.scale('raiz', [K, K, K])
    # 0-0.6: se junta y se levanta
    a.scale('charco', {0: [1, 1, 0], 0.08: [1, 1, 0.1], 0.4: ([1, 1, 1], SALE), 0.55: [1, 1, 1], 0.72: ([0.9, 1, 0.1], CAE), 0.74: ([0, 0, 0], 'step')})
    a.pos('charco', {0: [0, 0, 30], 0.4: ([0, 0, 6], SALE), 0.72: ([0, 0, -8], CAE)})
    # se levanta saliendo del suelo, entera (si creciera desde aplastada se vería como un piso de losas)
    a.scale('ola', {0: ([0, 0, 0], 'step'), 0.24: ([1, 1, 1], 'step'), 0.6: [1, 1.06, 1], 0.8: [1, 1, 1], 2.2: [1, 1, 1], 2.45: ([1.15, 0.5, 1.5], CAE),
                    2.75: ([1.25, 0.12, 1.9], SALE), 3.05: ([1.3, 0.02, 2], LINEAL), 3.07: ([0, 0, 0], 'step')})
    # 0.6-2.2: avanza a paso parejo (el mismo de Actos.olaPaso) y rompe un poco más allá
    a.pos('ola', {0: [0, -74, Z0], 0.24: [0, -74, Z0], 0.6: ([0, 0, Z0], SALE), 2.2: ([0, 0, Z1], LINEAL), 2.5: ([0, 0, Z1 - 10], SALE), 3.1: [0, 0, Z1 - 12]})
    a.rot('c1', {0: [-34, 0, 0], 0.6: ([-14, 0, 0], SALE), 1.0: ([4, 0, 0], SUAVE), 1.4: ([-6, 0, 0], SUAVE), 1.8: ([8, 0, 0], SUAVE), 2.2: ([14, 0, 0], SUAVE),
                 2.45: ([52, 0, 0], CAE)})
    a.rot('c2', {0: [-44, 0, 0], 0.6: ([-16, 0, 0], SALE), 1.0: ([6, 0, 0], SUAVE), 1.4: ([-4, 0, 0], SUAVE), 1.8: ([10, 0, 0], SUAVE), 2.2: ([16, 0, 0], SUAVE),
                 2.45: ([46, 0, 0], CAE)})
    a.rot('c3', {0: [-44, 0, 0], 0.6: ([-18, 0, 0], SALE), 1.0: ([10, 0, 0], SUAVE), 1.4: ([-2, 0, 0], SUAVE), 1.8: ([14, 0, 0], SUAVE), 2.2: ([20, 0, 0], SUAVE),
                 2.45: ([40, 0, 0], CAE)})
    a.pos('gotas', {0: [0, -40, 0], 0.5: [0, -10, 0], 0.9: ([0, 8, -6], SALE), 1.5: ([0, 2, -4], SUAVE), 2.1: ([0, 10, -8], SUAVE), 2.5: ([0, -34, -30], CAE)})
    a.scale('gotas', {0: [0, 0, 0], 0.5: [0, 0, 0], 0.65: [1, 1, 1], 2.3: [1, 1, 1], 2.55: [0, 0, 0]})
    for k in range(N):
        t = 0.6 + 1.6 * (k + 0.5) / N + 0.1
        a.scale('estela%d' % k, {0: [0, 0, 0], t: ([0, 0, 0], 'step'), t + 0.12: ([1, 1, 1], SALE), t + 0.5: [1, 1, 1], t + 0.95: ([0.2, 0, 0.6], CAE)})
    a.scale('rompe', {0: [0, 0, 0], 2.28: ([0, 0, 0], 'step'), 2.3: ([0.6, 0.3, 0.6], 'step'), 2.5: ([1, 1, 1], SALE), 2.8: [1.1, 0.8, 1.2],
                      3.06: ([1.25, 0.05, 1.4], CAE), 3.08: ([0, 0, 0], 'step')})
    for k in range(6):
        ang = math.radians(k * 60 + 20)
        a.pos('bola%d' % k, {2.3: [0, 0, 0], 2.6: ([math.cos(ang) * 16, 26 + k % 3 * 10, math.sin(ang) * 10 - 10], SALE),
                             3.05: ([math.cos(ang) * 26, 0, math.sin(ang) * 14 - 18], CAE)})
    return p


# ============================================================================================== 2. Thor: el martillo
def thor():
    """Un círculo de runas marca dónde va a caer (0-1.15 s: es justo lo que va a reventar); el martillo cae girando por un hilo de
    luz (0.7-1.15), toca el suelo y EN ESE INSTANTE el rayo, la onda, las grietas y las piedras; se queda clavado chisporroteando
    (hasta 2.55) y vuelve al cielo (2.55-3.3)."""
    p = Poder('thor', 3.3, 1024)
    K = 2.6
    R = 80 / K   # el radio que revienta: 5 bloques (Actos.THOR_RADIO)
    T = 1.15     # el golpe (Actos.THOR_GOLPE)
    acero, acero2, cuero, oro, luz, blanco = (150, 158, 170), (84, 90, 104), (112, 70, 40), (226, 184, 82), (255, 244, 170), (255, 255, 255)

    def runas(face, x, y, w, h):
        if face in ('front', 'back') and 3 <= y <= h - 4 and (x % 6 in (1, 2)) and (y + x // 6) % 3:
            return luz
        if x in (0, w - 1) or y in (0, h - 1):
            return acero2
        return mix(acero, acero2, 0.25 * ((x + y) % 2))
    p.hueso('raiz')
    # el aviso: dos aros de luz y ocho runas entre ellos
    p.hueso('aviso', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aviso', R, 40, 2 * math.pi * R / 40 + 0.4, 0.5, 1.6, liso(luz), 0.1)
    aro(p, 'aviso', R * 0.72, 30, 2 * math.pi * R * 0.72 / 30 + 0.4, 0.5, 1.0, liso(oro), 0.1)
    for k in range(8):
        ang = math.radians(k * 45 + 22.5)
        x, z = math.cos(ang) * R * 0.86, math.sin(ang) * R * 0.86
        forma = (((0, 0, 0.8, 3.4), (0.8, 1.2, 1.4, 0.8)), ((0, 0, 0.8, 3.4), (-1.2, 2.6, 3.2, 0.8)), ((-1, 0, 0.8, 3.4), (1, 0, 0.8, 3.4), (-1, 1.3, 2.8, 0.8)))[k % 3]
        for (dx, dz, w, l) in forma:
            p.caja('aviso', [x + dx - 0.4, 0.1, z + dz - 1.7], [w, 0.5, l], liso(blanco), [0, -math.degrees(ang) + 90, 0], [x, 0.1, z])
    # el hilo de luz por donde baja
    p.hueso('hilo', (0, 0, 0), 'raiz', brilla=True)
    p.caja('hilo', [-0.6, 0, -0.6], [1.2, 60, 1.2], liso(luz))
    p.hueso('martillo', (0, 0, 0), 'raiz')
    p.hueso('runas', (0, 12, 0), 'martillo', brilla=True)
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
    # el rayo que baja por el mango y los que saltan del martillo al suelo (todos dentro del círculo)
    p.hueso('rayo', (0, 0, 0), 'raiz', brilla=True)
    y, x = 72, 0
    for k in range(9):
        dx = (6, -8, 5, -6, 8, -5, 7, -8, 4)[k]
        p.caja('rayo', [min(x, x + dx) - 1.5, y, -1.5], [abs(dx) + 3, 3, 3], liso(blanco))
        p.caja('rayo', [x + dx - 1.5, y, -1.5], [3, 22, 3], liso(luz))
        x, y = x + dx, y + 22
    for n, angs in enumerate(((20, 140, 260), (80, 200, 320))):
        h = 'arcos%d' % n
        p.hueso(h, (0, 0, 0), 'raiz', brilla=True)
        for ang in angs:
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            for k in range(4):
                r = 20 + k * (R - 22) / 3
                d = (3, -4, 3, -2)[k]
                p.caja(h, [ca * r - sa * d - 1.5, 0.5 + (3 - k) * 2.2, sa * r + ca * d - 1.5], [3, 2.2, 3], liso(luz if k % 2 else blanco))
                p.caja(h, [ca * (r + 3) - 1.2, 0.5 + (3 - k) * 1.2, sa * (r + 3) - 1.2], [2.4, 2, 2.4], liso(luz))
    # las chispas: rayos que trepan por las caras del martillo mientras está clavado
    for n, (x, z) in enumerate(((-21.5, 0), (21.5, 0), (0, -12.5), (0, 12.5))):
        h = 'chispa%d' % n
        p.hueso(h, (x, 0, z), 'raiz', brilla=True)
        zigzag(p, h, x, z, 0, 30 + n % 2 * 34, 1.6, blanco if n % 2 else luz, 5 + n % 2 * 3, 5, semilla=40 + n)
    # la onda: un aro de luz que se abre hasta el borde del círculo
    p.hueso('onda', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'onda', R, 36, 2 * math.pi * R / 36 + 0.5, 2.6, 2.2, liso(blanco), 0.2)
    # las grietas y las lajas que levanta
    p.hueso('grietas', (0, 0, 0), 'raiz')
    for ang in range(0, 360, 45):
        ca, sa = math.cos(math.radians(ang + 10)), math.sin(math.radians(ang + 10))
        for k in range(4):
            r = 19 + k * 3.4
            g = 4.4 - k * 0.8
            p.caja('grietas', [ca * r - g / 2, 0.05, sa * r - g / 2], [g, 0.6, g], liso((24, 22, 26)))
        p.caja('grietas', [ca * 23 - 3, 0, sa * 23 - 3], [6, 3 + (ang // 45) % 3 * 2, 6], bisel((92, 86, 80), 0.3), [12 * sa, 0, -12 * ca], [ca * 23, 0, sa * 23])
    for k in range(6):
        ang = math.radians(k * 60 + 35)
        h = 'piedra%d' % k
        p.hueso(h, (math.cos(ang) * 20, 0, math.sin(ang) * 20), 'raiz')
        t = 3 + k % 3
        p.caja(h, [math.cos(ang) * 20 - t / 2, 0, math.sin(ang) * 20 - t / 2], [t, t, t], bisel((104, 98, 92), 0.3))
    a = p.a
    a.scale('raiz', [K, K, K])
    a.scale('aviso', {0: [0.2, 1, 0.2], 0.3: ([1, 1, 1], SALE), 0.6: ([0.96, 1, 0.96], SUAVE), 0.9: ([1, 1, 1], SUAVE), T - 0.02: [0.98, 1, 0.98],
                      T + 0.06: ([1.12, 1, 1.12], SALE), T + 0.4: ([1.02, 1, 1.02], SUAVE), T + 0.7: ([0, 0, 0], CAE)})
    a.rot('aviso', {0: [0, 0, 0], T: ([0, 80, 0], LINEAL), T + 0.7: [0, 100, 0]})
    a.scale('hilo', {0: [0, 1, 0], 0.3: [0, 1, 0], 0.5: ([1, 8, 1], SALE), T - 0.05: [1.6, 8, 1.6], T: ([0, 8, 0], 'step')})
    a.scale('martillo', {0: ([0, 0, 0], 'step'), 0.6: ([1, 1, 1], 'step'), T: [1, 1, 1], T + 0.05: [1.3, 0.62, 1.3], T + 0.24: ([1, 1, 1], REBOTE)})
    a.pos('martillo', {0: [0, 300, 0], 0.6: [0, 300, 0], T: ([0, 0, 0], CAE), 2.55: [0, 0, 0], 2.72: ([0, 16, 0], SALE), 2.8: [0, 14, 0], 3.25: ([0, 600, 0], CAE)})
    a.rot('martillo', {0: [-540, 0, 0], 0.6: [-540, 0, 0], T: ([0, 0, 0], LINEAL), 1.5: [0, 0, 0], 1.54: [0, 0, 1.6], 1.58: [0, 0, -1.6], 1.62: [0, 0, 0], 2.0: [0, 0, 0],
                       2.04: [0, 0, -1.6], 2.08: [0, 0, 1.6], 2.12: [0, 0, 0], 2.4: [0, 0, 0], 2.47: [0, 0, 5], 2.54: [0, 0, -5], 2.6: [0, 0, 3], 2.66: [0, 0, 0],
                       2.8: [0, 0, 0], 3.25: ([720, 0, 0], CAE)})
    a.scale('rayo', {0: ([0, 0, 0], 'step'), T: ([1.3, 1, 1.3], 'step'), T + 0.1: ([0, 0, 0], 'step'), T + 0.16: ([1, 1, 1], 'step'), T + 0.26: ([0, 0, 0], 'step'),
                     T + 0.42: ([0.7, 1, 0.7], 'step'), T + 0.5: ([0, 0, 0], 'step'), 2.8: ([1.2, 1, 1.2], 'step'), 2.9: ([0, 0, 0], 'step')})
    for n, cuando in enumerate(((T + 0.3, T + 0.72, T + 1.1), (T + 0.45, T + 0.9, T + 1.28), (T + 0.2, T + 0.6, T + 1.0, T + 1.36), (T + 0.52, T + 0.82, T + 1.2))):
        parpadeo(a, 'chispa%d' % n, cuando, 0.09)
    parpadeo(a, 'arcos0', (T, T + 0.22, T + 0.55, T + 0.95), 0.1)
    parpadeo(a, 'arcos1', (T + 0.1, T + 0.38, T + 0.75, T + 1.15), 0.1)
    a.scale('onda', {0: ([0, 0, 0], 'step'), T: ([0.2, 1, 0.2], 'step'), T + 0.2: ([1, 0.8, 1], SALE), T + 0.34: ([1.06, 0.1, 1.06], LINEAL), T + 0.36: ([0, 0, 0], 'step')})
    a.scale('grietas', {0: ([0, 0, 0], 'step'), T: ([0.5, 1, 0.5], 'step'), T + 0.12: ([1, 1, 1], SALE), 2.9: [1, 1, 1], 3.25: ([0.2, 0, 0.2], CAE)})
    a.scale('runas', {0: [1, 1, 1], T: [1, 1, 1], T + 0.08: [1.02, 1.2, 1.02], T + 0.4: [1, 1, 1], 1.9: ([1.02, 1.15, 1.02], SUAVE), 2.3: ([1, 1, 1], SUAVE)})
    for k in range(6):
        ang = math.radians(k * 60 + 35)
        alto, lejos = 30 + (k % 3) * 12, 5 + (k % 2) * 4
        a.scale('piedra%d' % k, {0: ([0, 0, 0], 'step'), T: ([1, 1, 1], 'step'), T + 0.75: [1, 1, 1], T + 0.9: [0, 0, 0]})
        a.pos('piedra%d' % k, {T: [0, 0, 0], T + 0.35: ([math.cos(ang) * lejos * 0.6, alto, math.sin(ang) * lejos * 0.6], SALE),
                               T + 0.8: ([math.cos(ang) * lejos, 0, math.sin(ang) * lejos], CAE)})
        a.rot('piedra%d' % k, {T: [0, 0, 0], T + 0.8: ([200 + k * 40, 90, 120], LINEAL)})
    return p


# ============================================================================================== 3. Anubis: el juicio
def anubis():
    """Bajo el juzgado se abre el círculo del juicio (es lo que alcanza la sentencia); el chacal negro y oro se alza DESPACIO de
    la arena detrás de él (0.3-1.3 s), aparece la balanza y pesa el corazón contra la pluma (1.3-2.3), el corazón cae: sentencia
    (2.3 s: un pilar de luz en el círculo y el chacal baja la cabeza), y todo vuelve a hundirse (3.0-3.9)."""
    p = Poder('anubis', 3.9, 1024)
    K = 1.5
    R = 48 / K   # el círculo: 3 bloques (Actos.JUICIO_RADIO)
    V = 2.3      # el veredicto (Actos.JUICIO_VEREDICTO)
    negro, negro2, oro, oro2, azul, luz, rojo, pluma_c, arena = (22, 20, 24), (44, 40, 46), (226, 178, 70), (150, 108, 34), (40, 96, 170), (255, 222, 120), \
        (200, 40, 50), (250, 250, 240), (196, 168, 110)

    def nemes(face, x, y, w, h):
        return oro if (y // 3) % 2 == 0 else azul

    def piel(face, x, y, w, h):
        return negro2 if (x * 5 + y * 3) % 11 == 0 else negro
    p.hueso('raiz')
    # el círculo del juicio: dos aros y doce marcas
    p.hueso('circulo', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'circulo', R, 36, 2 * math.pi * R / 36 + 0.4, 0.5, 1.5, liso(luz), 0.1)
    aro(p, 'circulo', R * 0.8, 28, 2 * math.pi * R * 0.8 / 28 + 0.4, 0.5, 0.8, liso(oro), 0.1)
    for k in range(12):
        ang = math.radians(k * 30 + 15)
        x, z = math.cos(ang) * R * 0.9, math.sin(ang) * R * 0.9
        w, l = ((0.8, 2.6), (2.2, 0.8), (1.4, 1.4))[k % 3]
        p.caja('circulo', [x - w / 2, 0.1, z - l / 2], [w, 0.5, l], liso(pluma_c), [0, -math.degrees(ang) + 90, 0], [x, 0.1, z])
    # el pilar de la sentencia
    p.hueso('pilar', (0, 0, 0), 'raiz', brilla=True)
    for k in range(16):
        ang = math.radians(k * 22.5)
        g = 1.6 if k % 2 else 1.0
        p.caja('pilar', [math.cos(ang) * R - g / 2, 0, math.sin(ang) * R - g / 2], [g, 10, g], liso(luz if k % 2 else pluma_c))
    # la arena que se abre donde sale el chacal
    p.hueso('arena', (0, 0, -40), 'raiz')
    import random
    r = random.Random(9)
    for k in range(18):
        ang, rad = r.uniform(0, 6.283), r.uniform(8, 26)
        t = r.uniform(4, 9)
        p.caja('arena', [math.cos(ang) * rad - t / 2, 0, -40 + math.sin(ang) * rad * 0.8 - t / 2], [t, r.uniform(1.5, 5), t], bisel(mix(arena, negro2, r.uniform(0, 0.5)), 0.2))
    # el chacal: detrás del juzgado (más lejos del jugador: -z) y de cara al jugador (+z)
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
    # la balanza: flota sobre el juzgado
    p.hueso('balanza', (0, 52, 0), 'raiz')
    p.hueso('brazo', (0, 64, 0), 'balanza')
    p.hueso('plato_corazon', (-26, 64, 0), 'brazo')
    p.hueso('plato_pluma', (26, 64, 0), 'brazo')
    p.caja('balanza', [-2, 40, -2], [4, 28, 4], metal(oro, 0.3))
    p.caja('balanza', [-5, 66, -3], [10, 7, 6], metal(oro, 0.3))
    p.caja('balanza', [-2.5, 73, -1], [5, 8, 2], metal(oro, 0.3))
    p.caja('balanza', [-6, 38, -6], [12, 3, 12], metal(oro2, 0.3))
    p.caja('brazo', [-30, 63, -1.5], [60, 3, 3], metal(oro, 0.3))
    for nombre, x in (('plato_corazon', -26), ('plato_pluma', 26)):
        for dx, dz in ((-6, -6), (6, -6), (-6, 6), (6, 6)):
            p.caja(nombre, [x + dx - 0.4, 48, dz - 0.4], [0.8, 16, 0.8], liso(oro2))
        p.caja(nombre, [x - 9, 46, -9], [18, 2, 18], metal(oro, 0.3))
        p.caja(nombre, [x - 7, 44.5, -7], [14, 1.5, 14], metal(oro2, 0.3))
    p.hueso('corazon', (-26, 51, 0), 'plato_corazon', brilla=True)
    p.hueso('pluma', (26, 48, 0), 'plato_pluma', brilla=True)
    p.caja('corazon', [-32, 48, -4], [12, 9, 8], bisel((214, 24, 40), 0.3))
    p.caja('corazon', [-33.5, 55, -3.5], [7, 4.5, 7], liso((214, 24, 40)))
    p.caja('corazon', [-25.5, 55, -3.5], [7, 4.5, 7], liso((170, 14, 30)))
    p.caja('pluma', [25.4, 48, -0.5], [1.2, 13, 1], liso((200, 200, 190)))
    p.caja('pluma', [22.5, 51, -0.4], [7, 9, 0.8], liso(pluma_c))
    p.caja('pluma', [23.5, 60, -0.4], [5, 3, 0.8], liso(pluma_c))
    a = p.a
    a.scale('raiz', [K, K, K])
    a.scale('circulo', {0: [0.1, 1, 0.1], 0.35: ([1, 1, 1], SALE), V - 0.02: [1, 1, 1], V + 0.08: ([1.14, 1, 1.14], SALE), V + 0.4: ([1, 1, 1], SUAVE), 3.4: [1, 1, 1],
                        3.8: ([0, 0, 0], CAE)})
    a.rot('circulo', {0: [0, 0, 0], 3.9: ([0, -140, 0], LINEAL)})
    a.scale('pilar', {0: ([0, 0, 0], 'step'), V: ([1, 0.2, 1], 'step'), V + 0.12: ([1, 9, 1], SALE), V + 0.35: ([1.04, 6, 1.04], SUAVE), V + 0.6: ([1.1, 0, 1.1], CAE),
                      V + 0.62: ([0, 0, 0], 'step')})
    a.rot('pilar', {V: [0, 0, 0], V + 0.6: ([0, 40, 0], LINEAL)})
    a.scale('arena', {0: [0, 0, 0], 0.2: [0, 0, 0], 0.5: ([1, 1, 1], REBOTE), 3.3: [1, 1, 1], 3.85: ([0.3, 0, 0.3], CAE)})
    # sube despacio, temblando; baja despacio
    a.pos('chacal', {0: [0, -118, 0], 0.3: [0, -118, 0], 0.55: [1, -92, 0], 0.8: [-1, -52, 0], 1.05: [0.6, -16, 0], 1.3: ([0, 0, 0], SALE), 3.0: [0, 0, 0],
                     3.85: ([0, -118, 0], CAE)})
    a.rot('cabeza', {0: [0, 0, 0], 1.3: [0, 0, 0], 1.6: ([-6, 0, 0], SUAVE), V - 0.1: ([4, 0, 0], SUAVE), V + 0.12: ([-28, 0, 0], REBOTE), 2.95: [-28, 0, 0],
                     3.3: ([0, 0, 0], SUAVE)})
    a.scale('ojos', {0: [1, 1, 1], V - 0.05: [1, 1, 1], V + 0.1: [1.5, 1.9, 1], 2.9: [1.5, 1.9, 1], 3.1: [1, 1, 1]})
    p.brota('balanza', 1.15, 1.4, 3.55)
    # se mece cada vez menos... y el corazón cae
    mece = {0: 0, 1.4: 0, 1.6: -9, 1.82: 7, 2.02: -5, 2.18: 3, V - 0.04: 1, V + 0.08: 25, V + 0.16: 20, V + 0.24: 24, 3.5: 24}
    a.rot('brazo', {t: ([0, 0, v], CAE if t == V + 0.08 else SUAVE) for t, v in mece.items()})
    for nombre in ('plato_corazon', 'plato_pluma'):
        a.rot(nombre, {t: ([0, 0, -v], CAE if t == V + 0.08 else SUAVE) for t, v in mece.items()})
    # late con los golpes de tambor de Actos (ticks 27, 34, 40, 44)
    late = {0: [1, 1, 1]}
    for t in (1.35, 1.7, 2.0, 2.2):
        late[t - 0.04] = [1, 1, 1]
        late[t + 0.04] = [1.45, 1.45, 1.45]
        late[t + 0.2] = [1, 1, 1]
    a.scale('corazon', late)
    return p


# ============================================================================================== 4. Quetzalcóatl: las alas
def quetzalcoatl():
    """Dos alas enormes de plumas verdes, rojas y azules: se despliegan y se alzan ("aparecer"), baten todo el vuelo ("ciclo": al
    bajar barren hacia delante, para que quien vuela las vea a los lados) y se pliegan al acabar ("irse"). Sin plumas de cola."""
    p = Poder('quetzalcoatl', 0.4)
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
    for sx, ala, punta_h in ((-1, 'ala_d', 'punta_d'), (1, 'ala_i', 'punta_i')):
        def cx(x, w):
            return x if sx < 0 else -x - w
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
    G = 2.0  # tamaño de las alas
    ciclo, irse = p.clip('ciclo', 0.8, loop=True), p.clip('irse', 0.6)
    for sx, ala, punta_h in ((1, 'ala_d', 'punta_d'), (-1, 'ala_i', 'punta_i')):
        # (giro en Y: positivo x sx = hacia ATRÁS; negativo = hacia el frente. Comprobado con un marcador en el visor)
        plegada, alzada, abajo = [10, 74 * sx, 16 * sx], [34, 10 * sx, 42 * sx], [58, -52 * sx, -4 * sx]
        # aparecer: brotan plegadas a la espalda, se abren y se alzan (listas para el primer aletazo, que es el despegue)
        p.a.rot(ala, {0: plegada, 0.12: plegada, 0.32: (alzada, REBOTE), 0.4: alzada})
        p.a.rot(punta_h, {0: [0, 0, -40 * sx], 0.14: [0, 0, -40 * sx], 0.36: ([0, 0, 34 * sx], SALE), 0.4: [0, 0, 30 * sx]})
        p.a.scale(ala, {0: [0, 0, 0], 0.14: ([G, G, G], REBOTE), 0.4: [G, G, G]})
        # ciclo: baja fuerte (barriendo al frente) y sube más lento; la punta va un poco después
        ciclo.rot(ala, {0: alzada, 0.26: (abajo, CAE), 0.34: abajo, 0.8: (alzada, SUAVE)})
        ciclo.rot(punta_h, {0: [0, 0, 26 * sx], 0.3: ([0, 0, -14 * sx], CAE), 0.42: [0, 0, -18 * sx], 0.8: ([0, 0, 26 * sx], SUAVE)})
        ciclo.scale(ala, [G, G, G])
        irse.rot(ala, {0: alzada, 0.3: (plegada, SUAVE), 0.6: plegada})
        irse.rot(punta_h, {0: [0, 0, 30 * sx], 0.3: ([0, 0, -40 * sx], SUAVE)})
        irse.scale(ala, {0: [G, G, G], 0.3: [G, G, G], 0.58: ([0, 0, 0], CAE), 0.6: [0, 0, 0]})
    return p


def quetzal_rafaga():
    """La ráfaga del despegue: tres aros de viento se abren desde donde estaba hasta 5 bloques (lo que avienta) levantando polvo
    y plumas."""
    p = Poder('quetzal_rafaga', 1.5)
    R = 80.0   # 5 bloques (Actos.VUELO_RAFAGA)
    viento, viento2, verde, rojo, polvo = (236, 250, 240), (170, 226, 200), (40, 190, 120), (226, 60, 50), (196, 186, 160)
    p.hueso('raiz')
    for n, (r, c, alto) in enumerate(((R, viento, 3.0), (R * 0.78, viento2, 2.2), (R * 0.55, viento, 1.6))):
        h = 'aro%d' % n
        p.hueso(h, (0, 0, 0), 'raiz')
        # rachas: tramos de aro con huecos entre ellos
        for k in range(30):
            if k % 5 == 4:
                continue
            ang = 360.0 / 30 * k + n * 23
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            ancho = 2 * math.pi * r / 30 + 0.5
            p.caja(h, [ca * r - 1.2, 1 + (k % 3) * 1.5, sa * r - ancho / 2], [2.4, alto, ancho], liso(c), [0, -ang, 0], [ca * r, 0, sa * r])
    import random
    rr = random.Random(5)
    for k in range(12):
        ang = math.radians(k * 30 + rr.uniform(-10, 10))
        h = 'pluma%d' % k
        p.hueso(h, (math.cos(ang) * 14, 6, math.sin(ang) * 14), 'raiz')
        c = (verde, rojo, verde, viento2)[k % 4]
        x, z = math.cos(ang) * 14, math.sin(ang) * 14
        p.caja(h, [x - 1.4, 6, z - 0.3], [2.8, 8, 0.6], lambda f, xx, yy, ww, hh, c=c: mix(c, (255, 255, 255), 0.5) if xx == ww // 2 else c)
        lejos, alto = rr.uniform(46, 78), rr.uniform(20, 52)
        p.a.pos(h, {0: [0, 0, 0], 0.5: ([math.cos(ang) * lejos * 0.75, alto, math.sin(ang) * lejos * 0.75], SALE),
                    1.45: ([math.cos(ang) * lejos, alto * 0.3, math.sin(ang) * lejos], SUAVE)})
        p.a.rot(h, {0: [0, 0, 0], 1.45: ([rr.uniform(200, 500), rr.uniform(-200, 200), rr.uniform(100, 300)], LINEAL)})
        p.a.scale(h, {0: [0, 0, 0], 0.08: [1.6, 1.6, 1.6], 1.1: [1.6, 1.6, 1.6], 1.45: [0, 0, 0]})
    a = p.a
    for n in range(3):
        d = n * 0.07
        a.scale('aro%d' % n, {0: ([0, 0, 0], 'step'), d + 0.01: ([0.12, 1, 0.12], 'step'), d + 0.36: ([1, 1, 1], SALE), d + 0.6: ([1.08, 0.1, 1.08], LINEAL), d + 0.62: ([0, 0, 0], 'step')})
        a.rot('aro%d' % n, {0: [0, 0, 0], 0.8: ([0, 70 + n * 30, 0], SALE)})
        a.pos('aro%d' % n, {0: [0, 0, 0], 0.6: ([0, 4 + n * 5, 0], SALE)})
    return p


# ============================================================================================== 5. Lithara: las púas
MORADO, MORADO2, MORADO3, MORADO_LUZ = (104, 64, 196), (168, 126, 246), (226, 204, 255), (250, 242, 255)


def lithara():
    """El puñetazo al suelo: ocho grietas de luz corren desde su puño hasta donde brota el anillo de púas (2.7 bloques)."""
    p = Poder('lithara', 2.0)
    R = 43.0   # 2.7 bloques: donde brota el anillo (Actos.puas)
    p.hueso('raiz')
    p.hueso('golpe', (0, 0, 0), 'raiz', brilla=True)
    for k in range(8):
        t = 3 + k % 2
        ang = math.radians(k * 45)
        p.caja('golpe', [math.cos(ang) * 5 - t / 2, 0, math.sin(ang) * 5 - t / 2], [t, 1.2, t], liso(MORADO3 if k % 2 else MORADO2))
    import random
    r = random.Random(3)
    for k in range(8):
        h = 'grieta%d' % k
        p.hueso(h, (0, 0, 0), 'raiz', [0, k * 45 + 11, 0], brilla=True)
        # una línea quebrada hacia -z, más delgada hacia la punta
        x, z = 0.0, -4.0
        for j in range(7):
            largo = (R - 4) / 7
            nx = 0.0 if j == 6 else r.uniform(-3.2, 3.2)
            g = 3.6 - j * 0.3
            p.caja(h, [min(x, nx) - g / 2, 0.08, z - largo], [abs(nx - x) + g, 0.6, g], liso((150, 96, 240)))
            p.caja(h, [nx - g / 2, 0.08, z - largo], [g, 0.6, largo], liso(MORADO2 if j % 2 else (150, 96, 240)))
            p.caja(h, [nx - g * 0.2, 0.5, z - largo], [g * 0.4, 0.4, largo], liso(MORADO3))
            x, z = nx, z - largo
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 0.27: ([1, 1, 0.05], 'step'), 0.45: ([1, 1, 1], LINEAL), 0.7: ([1.15, 1.6, 1], SUAVE), 1.0: ([1, 1, 1], SUAVE),
                      1.5: [1, 1, 1], 1.95: ([0, 0, 1], CAE)})
    p.a.scale('golpe', {0: ([0, 0, 0], 'step'), 0.27: ([0.4, 1, 0.4], 'step'), 0.4: ([1.8, 1.5, 1.8], SALE), 0.8: ([1.2, 1, 1.2], SUAVE), 1.5: [1, 1, 1],
                        1.9: ([0, 0, 0], CAE)})
    return p


def cristal(p, hueso, x, z, ancho, alto, giro):
    """Un cristal: un prisma de cuatro tramos que se afila hacia la punta, girado sobre sí mismo (se ven sus caras en rombo)."""
    y = 0.0
    for k, (a, h) in enumerate(((1.0, 0.46), (0.74, 0.26), (0.48, 0.17), (0.22, 0.11))):
        w, t = ancho * a, alto * h
        c1, c2 = (MORADO, MORADO2, MORADO3, MORADO_LUZ)[k], (MORADO2, MORADO3, MORADO_LUZ, MORADO_LUZ)[k]
        p.caja(hueso, [x - w / 2, y, z - w / 2], [w, t + 0.3, w], lambda f, xx, yy, ww, hh, c1=c1, c2=c2: mix(c2, c1, yy / max(1, hh - 1)) if xx not in (0, ww - 1)
               else mix(c1, (40, 20, 90), 0.35), [0, giro, 0], [x, y, z])
        y += t


def lithara_pua():
    """Un racimo de púas de cristal (lastima a quien tenga encima: 1.35 bloques a su tamaño 1): revienta del suelo en un
    parpadeo levantando cascajo, late con luz por dentro y a los 1.85 s se hace añicos."""
    p = Poder('lithara_pua', 2.4)
    p.hueso('raiz')
    import random
    r = random.Random(8)
    puas = [(0, 0, 9.5, 54, 0, 0)]
    for k in range(6):
        ang = math.radians(k * 60 + r.uniform(-14, 14))
        rad = r.uniform(7.5, 12.5)
        puas.append((math.cos(ang) * rad, math.sin(ang) * rad, r.uniform(5, 7.5), (38, 22, 30, 18, 34, 24)[k], ang, (20, 40, 28, 48, 24, 36)[k]))
    for n, (x, z, ancho, alto, ang, inclina) in enumerate(puas):
        h = 'pua%d' % n
        # las de alrededor se inclinan hacia fuera
        p.hueso(h, (x, 0, z), 'raiz', [inclina * math.sin(ang), 0, -inclina * math.cos(ang)] if n else None)
        cristal(p, h, x, z, ancho, alto, 45 if n == 0 else 20 + n * 25)
        p.hueso(h + '_luz', (x, alto * 0.5, z), h, brilla=True)
        w = ancho * 0.3
        p.caja(h + '_luz', [x - w / 2, alto * 0.06, z - w / 2], [w, alto * 0.5, w], liso(MORADO_LUZ), [0, 45 if n == 0 else 20 + n * 25, 0], [x, 0, z])
        t0 = 0.0 if n == 0 else 0.03 + n * 0.02
        p.a.scale(h, {0: [0.5, 0, 0.5], t0: [0.5, 0, 0.5], t0 + 0.14: ([1, 1.12, 1], SALE), t0 + 0.26: ([1, 1, 1], SUAVE), 1.85: [1, 1, 1],
                      1.9: ([1.25, 0.7, 1.25], LINEAL), 1.94: ([0, 0, 0], 'step')})
        p.a.scale(h + '_luz', {0: [1, 1, 1], 0.5: [1, 1, 1], 0.75: ([1.7, 1.02, 1.7], SUAVE), 1.0: ([1, 1, 1], SUAVE), 1.3: ([1.7, 1.02, 1.7], SUAVE),
                               1.55: ([1, 1, 1], SUAVE), 1.82: ([2.2, 1.3, 2.2], SALE)})
    # el cascajo que levanta al brotar
    for k in range(8):
        ang = math.radians(k * 45 + 10)
        h = 'cascajo%d' % k
        x, z = math.cos(ang) * 15, math.sin(ang) * 15
        t = 2.5 + k % 3
        p.hueso(h, (x, 0, z), 'raiz')
        p.caja(h, [x - t / 2, 0, z - t / 2], [t, t, t], bisel((96, 90, 100) if k % 2 else MORADO, 0.3))
        alto = 12 + (k % 3) * 7
        p.a.pos(h, {0: [-x * 0.6, 0, -z * 0.6], 0.18: ([x * 0.2, alto, z * 0.2], SALE), 0.45: ([x * 0.5, 0, z * 0.5], CAE)})
        p.a.rot(h, {0: [0, 0, 0], 0.45: ([160 + k * 30, 60, 90], LINEAL)})
        p.a.scale(h, {0: [1, 1, 1], 1.85: [1, 1, 1], 2.0: [0, 0, 0]})
    # los añicos
    for k in range(14):
        ang = math.radians(k * (360 / 14.0) + r.uniform(-10, 10))
        h = 'anico%d' % k
        y0 = r.uniform(4, 40) if k < 7 else r.uniform(3, 20)
        rad0 = r.uniform(0, 4) if k < 7 else r.uniform(7, 12)
        x, z = math.cos(ang) * rad0, math.sin(ang) * rad0
        t = r.uniform(2.5, 5)
        p.hueso(h, (x, y0, z), 'raiz', brilla=(k % 4 == 0))
        p.caja(h, [x - t / 2, y0 - t / 2, z - t / 2], [t, t * 1.5, t * 0.7], bisel((MORADO, MORADO2, MORADO3)[k % 3], 0.3))
        lejos, sube = r.uniform(14, 30), r.uniform(6, 20)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 1.88: ([1, 1, 1], 'step'), 2.2: [1, 1, 1], 2.38: [0, 0, 0]})
        p.a.pos(h, {1.88: [0, 0, 0], 2.08: ([math.cos(ang) * lejos * 0.6, sube, math.sin(ang) * lejos * 0.6], SALE),
                    2.36: ([math.cos(ang) * lejos, -y0, math.sin(ang) * lejos], CAE)})
        p.a.rot(h, {1.88: [0, 0, 0], 2.36: ([r.uniform(150, 400), r.uniform(-200, 200), r.uniform(100, 300)], LINEAL)})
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


# ============================================================================================== 16. Morvek: las esporas
def morvek():
    """Seis hongos colosales revientan el suelo en anillo a su alrededor, hinchan el sombrero, sueltan las esporas y se marchitan."""
    import random
    p = Poder('morvek', 2.0, 1024)
    r = random.Random(3)
    rojo, crema, tallo, luz = (176, 46, 62), (238, 228, 204), (214, 200, 172), (255, 150, 220)

    def sombrero(face, x, y, w, h):
        return crema if (x * 3 + y * 5) % 11 == 0 and face != 'bottom' else (mix(crema, tallo, 0.5) if face == 'bottom' and x % 2 else rojo)
    p.hueso('raiz')
    for k in range(6):
        ang = math.radians(60 * k + 20)
        rad = 50 + (k % 2) * 16
        x, z, alto, ancho = math.cos(ang) * rad, math.sin(ang) * rad, r.uniform(48, 84), r.uniform(30, 44)
        h = 'hongo%d' % k
        p.hueso(h, (x, 0, z), 'raiz', [r.uniform(-8, 8), 0, r.uniform(-8, 8)])
        p.hueso(h + '_s', (x, alto, z), h)
        p.hueso(h + '_luz', (x, alto, z), h + '_s', brilla=True)
        p.caja(h, [x - 5, 0, z - 5], [10, alto, 10], punta(tallo, crema))
        p.caja(h, [x - 7, 0, z - 7], [14, 6, 14], bisel(tallo, 0.3))
        p.caja(h + '_s', [x - ancho / 2, alto, z - ancho / 2], [ancho, 8, ancho], sombrero)
        p.caja(h + '_s', [x - ancho * 0.36, alto + 8, z - ancho * 0.36], [ancho * 0.72, 7, ancho * 0.72], sombrero)
        p.caja(h + '_s', [x - ancho * 0.2, alto + 15, z - ancho * 0.2], [ancho * 0.4, 4, ancho * 0.4], sombrero)
        for j in range(5):
            a2 = math.radians(72 * j + k * 20)
            p.caja(h + '_luz', [x + math.cos(a2) * ancho * 0.34 - 1.5, alto + 8.2, z + math.sin(a2) * ancho * 0.34 - 1.5], [3, 0.8, 3], liso(luz))
        t0 = 0.05 + 0.08 * k
        p.a.scale(h, {0: [0.3, 0, 0.3], t0: [0.3, 0, 0.3], t0 + 0.3: ([1, 1, 1], REBOTE), 1.5: [1, 1, 1], 1.8: ([0.8, 0.5, 0.8], CAE), 2.0: ([0.2, 0, 0.2], CAE)})
        p.a.scale(h + '_s', {0: [1, 1, 1], 0.7: [1, 1, 1], 0.95: ([1.5, 1.3, 1.5], SALE), 1.05: ([0.85, 0.7, 0.85], CAE), 1.25: ([1.1, 1, 1.1], REBOTE), 1.5: [1, 1, 1]})
        p.a.rot(h, {1.5: [0, 0, 0], 1.9: ([26 * math.sin(ang), 0, -26 * math.cos(ang)], CAE)})
    p.a.scale('raiz', [2.2, 2.2, 2.2])
    return p


# ============================================================================================== 17. Zumbra: el enjambre
def zumbra():
    """Un torbellino de avispas gigantes de ocho bloques de alto se enrosca sobre la víctima, con tres reinas enormes dando vueltas."""
    p = Poder('zumbra', 1.9, 1024)
    ambar, negro, ala_c, luz = (236, 172, 40), (26, 22, 20), (220, 236, 240), (255, 230, 120)

    def rayada(face, x, y, w, h):
        return ambar if ((y if face in ('north', 'south', 'front', 'back') else x) // 2) % 2 else negro
    p.hueso('raiz')
    p.hueso('torbellino', (0, 0, 0), 'raiz')
    for k in range(44):
        ang = math.radians(k * 47)
        y = 4 + k * 2.6
        rad = 14 + k * 0.7
        x, z = math.cos(ang) * rad, math.sin(ang) * rad
        t = 3 + (k % 3)
        p.caja('torbellino', [x - t / 2, y, z - t], [t, t, t * 2], liso(ambar if k % 2 else negro), [0, -math.degrees(ang), 0], [x, y, z])
        p.caja('torbellino', [x - t * 1.4, y + t, z - t / 2], [t * 2.8, 0.5, t], liso(ala_c), [0, -math.degrees(ang), 0], [x, y, z])
    p.hueso('reinas', (0, 0, 0), 'raiz')
    for k in range(3):
        ang = 120 * k
        x, z, y = math.cos(math.radians(ang)) * 52, math.sin(math.radians(ang)) * 52, 30 + k * 22
        q = 'reina%d' % k
        p.hueso(q, (x, y, z), 'reinas', [0, -ang, 0])
        p.caja(q, [x - 5, y - 4, z - 16], [10, 9, 12], bisel(negro, 0.3))
        p.caja(q, [x - 6, y - 5, z - 4], [12, 11, 22], rayada)
        p.caja(q, [x - 3, y - 2, z + 18], [6, 5, 8], rayada)
        p.caja(q, [x - 0.8, y - 0.5, z + 26], [1.6, 1.6, 7], liso(negro))
        p.hueso(q + '_ojos', (x, y, z - 16), q, brilla=True)
        for sx in (-1, 1):
            p.caja(q + '_ojos', [x + sx * 3.4 - 1.8, y, z - 17], [3.6, 3.6, 1.4], liso(luz))
            al = q + '_ala' + ('d' if sx < 0 else 'i')
            p.hueso(al, (x + sx * 5, y + 5, z - 2), q)
            p.caja(al, [x + sx * 5 if sx > 0 else x - 5 - 26, y + 5, z - 8], [26, 0.8, 14], lambda f, xx, yy, ww, hh: (150, 176, 186) if xx % 5 == 0 else ala_c)
            p.a.rot(al, {round(t * 0.06, 3): [0, 0, sx * (40 if t % 2 else -30)] for t in range(33)})
    a = p.a
    a.scale('raiz', [2.2, 2.2, 2.2])
    a.rot('torbellino', {0: [0, 0, 0], 1.9: [0, -1300, 0]})
    a.scale('torbellino', {0: [2.2, 0, 2.2], 0.35: ([1.2, 1, 1.2], SALE), 1.1: ([0.8, 1.1, 0.8], SUAVE), 1.5: ([1, 1, 1], SUAVE), 1.9: ([0, 1.4, 0], CAE)})
    a.rot('reinas', {0: [0, 0, 0], 1.9: [0, 520, 0]})
    a.scale('reinas', {0: [0, 0, 0], 0.25: ([1, 1, 1], REBOTE), 1.6: [1, 1, 1], 1.9: ([0, 0, 0], CAE)})
    return p


# ============================================================================================== 18. Oor: los tentáculos
def oor():
    """Cinco tentáculos colosales revientan el suelo alrededor de la víctima, se enroscan hacia dentro para atraparla y, en el
    centro, se abre el ojo del abismo."""
    p = Poder('oor', 2.1, 1024)
    piel, piel2, ventosa, cian, violeta = (24, 26, 52), (44, 42, 96), (150, 140, 210), (96, 240, 255), (178, 128, 255)

    def lomo(face, x, y, w, h):
        return piel2 if (x * 7 + y * 3) % 9 == 0 else piel
    p.hueso('raiz')
    tramos = ((16, 34), (13, 30), (10, 26), (7.5, 22), (5, 18))
    for k in range(5):
        ang = math.radians(72 * k + 10)
        ca, sa = math.cos(ang), math.sin(ang)
        x, z = ca * 54, sa * 54
        padre, y = 'raiz', 0.0
        for j, (g, largo) in enumerate(tramos):
            h = 't%d_%d' % (k, j)
            p.hueso(h, (x, y, z), padre)
            p.caja(h, [x - g / 2, y, z - g / 2], [g, largo, g], lomo)
            # ventosas en la cara que mira al centro
            for v in range(3):
                p.caja(h, [x - ca * g / 2 - 1.2, y + largo * (0.2 + v * 0.3), z - sa * g / 2 - 1.2], [2.4, 2.4, 2.4], liso(ventosa))
            if j == len(tramos) - 1:
                p.hueso(h + '_luz', (x, y + largo, z), h, brilla=True)
                p.caja(h + '_luz', [x - g / 2 - 0.4, y + largo * 0.6, z - g / 2 - 0.4], [g + 0.8, largo * 0.42, g + 0.8], liso(cian if k % 2 else violeta))
            # se enrosca hacia el centro: gira alrededor del eje horizontal perpendicular a su radio
            curva = (10, 24, 34, 40, 46)[j]
            t0 = 0.12 + 0.05 * k
            p.a.rot(h, {0: [0, 0, 0], t0 + 0.35: [0, 0, 0], t0 + 0.55: ([-curva * 0.3 * sa, 0, curva * 0.3 * ca], SUAVE),
                        t0 + 0.95: ([curva * sa, 0, -curva * ca], 'easeInOutQuad'), 1.6: ([curva * 0.9 * sa, 0, -curva * 0.9 * ca], SUAVE), 2.0: [0, 0, 0]})
            padre, y = h, y + largo
        t0 = 0.12 + 0.05 * k
        p.a.pos('t%d_0' % k, {0: [0, -140, 0], t0: [0, -140, 0], t0 + 0.32: ([0, 0, 0], REBOTE), 1.7: [0, 0, 0], 2.1: ([0, -140, 0], CAE)})
    p.hueso('ojo', (0, 1, 0), 'raiz', brilla=True)
    p.hueso('fosa', (0, 0, 0), 'raiz')
    for w, d, zz in ((20, 6, -15), (32, 8, -9), (38, 10, -5), (32, 8, 5), (20, 6, 13)):
        p.caja('fosa', [-w / 2 - 3, 0.1, zz - 3], [w + 6, 0.8, d + 6], liso((8, 8, 20)))
        p.caja('ojo', [-w / 2, 0.6, zz], [w, 1, d], liso(cian if abs(zz) > 7 else violeta))
    p.caja('ojo', [-5, 1.4, -8], [10, 0.8, 16], liso((8, 8, 20)))
    a = p.a
    a.scale('raiz', [2.2, 2.2, 2.2])
    a.scale('fosa', {0: [0, 1, 0], 0.3: ([1.2, 1, 1.2], SALE), 1.7: [1.2, 1, 1.2], 2.1: [0, 1, 0]})
    a.scale('ojo', {0: [1, 1, 0], 0.45: [1, 1, 0], 0.65: ([1, 1, 1], REBOTE), 1.1: [1, 1, 1], 1.16: [1, 1, 0.1], 1.24: [1, 1, 1], 1.7: [1, 1, 1], 1.9: [1, 1, 0]})
    return p


# ============================================================================================== 19. Resonna: el alarido
def resonna():
    """Una campana de cristal colosal aparece sobre ella, da tres campanadas, y cada una lanza hacia delante un frente de sonido que
    crece al alejarse."""
    p = Poder('resonna', 2.0, 1024)
    plata, pizarra, verde, luz = (224, 230, 240), (72, 82, 108), (36, 176, 190), (176, 250, 255)

    def cristal(face, x, y, w, h):
        return luz if (x + y) % 6 == 0 else mix(plata, verde, 0.25 + 0.5 * y / max(1, h - 1))
    p.hueso('raiz')
    p.hueso('yugo', (0, 118, 0), 'raiz')
    p.hueso('campana', (0, 112, 0), 'yugo')
    p.hueso('badajo', (0, 96, 0), 'campana')
    p.hueso('runas', (0, 70, 0), 'campana', brilla=True)
    p.caja('yugo', [-26, 112, -4], [52, 8, 8], metal(pizarra, 0.3))
    p.caja('yugo', [-4, 104, -4], [8, 10, 8], metal(plata, 0.3))
    for w, h, y in ((20, 8, 96), (30, 10, 86), (38, 12, 74), (44, 12, 62), (52, 8, 54), (58, 5, 49)):
        p.caja('campana', [-w / 2, y, -w / 2], [w, h, w], cristal)
    p.caja('badajo', [-2, 56, -2], [4, 40, 4], metal(pizarra, 0.3))
    p.caja('badajo', [-5, 46, -5], [10, 10, 10], metal(plata, 0.3))
    for k in range(8):
        ang = math.radians(45 * k)
        p.caja('runas', [math.cos(ang) * 22.4 - 2, 64, math.sin(ang) * 22.4 - 0.6], [4, 8, 1.2], liso(luz), [0, -math.degrees(ang) + 90, 0],
               [math.cos(ang) * 22.4, 68, math.sin(ang) * 22.4])
    for k in range(3):
        f = 'frente%d' % k
        p.hueso(f, (0, 30, 0), 'raiz', brilla=True)
        for j in range(-4, 5):
            ang = math.radians(j * 13)
            x, z = math.sin(ang) * 30, -math.cos(ang) * 30
            p.caja(f, [x - 2.6, 6 + abs(j) * 3, z - 1], [5.2, 48 - abs(j) * 6, 2], liso(luz if (j + k) % 2 else verde), [0, -math.degrees(ang), 0], [x, 30, z])
        t0 = 0.36 + 0.4 * k
        p.a.scale(f, {0: [0, 0, 0], t0: ([0, 0, 0], 'step'), t0 + 0.02: [0.5, 0.5, 0.5], t0 + 0.5: ([4.6, 2.2, 4.6], SALE), t0 + 0.58: [5, 0, 5]})
    a = p.a
    a.scale('raiz', [2.2, 2.2, 2.2])
    a.scale('yugo', {0: [0, 0, 0], 0.22: ([1, 1, 1], REBOTE), 1.7: [1, 1, 1], 2.0: ([0, 0, 0], CAE)})
    a.rot('campana', {0: [0, 0, 0], 0.22: [0, 0, 0], 0.36: ([30, 0, 0], SALE), 0.56: ([-22, 0, 0], SUAVE), 0.76: ([30, 0, 0], SUAVE), 0.96: ([-22, 0, 0], SUAVE),
                      1.16: ([30, 0, 0], SUAVE), 1.4: ([-12, 0, 0], SUAVE), 1.65: [0, 0, 0]})
    a.rot('badajo', {0: [0, 0, 0], 0.36: [-34, 0, 0], 0.56: [28, 0, 0], 0.76: [-34, 0, 0], 0.96: [28, 0, 0], 1.16: [-34, 0, 0], 1.4: [14, 0, 0], 1.65: [0, 0, 0]})
    a.scale('runas', {0: [1, 1, 1], 0.36: ([1.25, 1.4, 1.25], 'step'), 0.5: [1, 1, 1], 0.76: ([1.25, 1.4, 1.25], 'step'), 0.9: [1, 1, 1],
                      1.16: ([1.25, 1.4, 1.25], 'step'), 1.3: [1, 1, 1]})
    return p


# ============================================================================================== 20. Aevum: el retorno
def aevum():
    """Una esfera de reloj gigante se abre en el suelo con las manecillas corriendo hacia atrás, y sobre ella un reloj de arena
    colosal se da la vuelta."""
    p = Poder('aevum', 1.9, 1024)
    bronce, bronce2, arena, vidrio, crema, luz = (198, 142, 72), (118, 78, 40), (236, 208, 150), (190, 226, 236), (240, 232, 210), (255, 196, 96)
    p.hueso('raiz')
    p.hueso('esfera', (0, 1, 0), 'raiz')
    for k in range(24):
        ang = math.radians(15 * k)
        x, z = math.cos(ang) * 64, math.sin(ang) * 64
        p.caja('esfera', [x - 9, 0.4, z - 3], [18, 2, 6], metal(bronce if k % 2 else bronce2, 0.3), [0, -math.degrees(ang) + 90, 0], [x, 1, z])
    p.hueso('horas', (0, 1, 0), 'esfera', brilla=True)
    for k in range(12):
        ang = math.radians(30 * k)
        x, z = math.cos(ang) * 50, math.sin(ang) * 50
        largo = 12 if k % 3 == 0 else 7
        p.caja('horas', [x - 1.5, 0.8, z - largo / 2], [3, 1.4, largo], liso(luz if k % 3 == 0 else crema), [0, -math.degrees(ang) + 90, 0], [x, 1, z])
    p.hueso('minutero', (0, 2, 0), 'raiz', brilla=True)
    p.hueso('horario', (0, 2, 0), 'raiz', brilla=True)
    p.caja('minutero', [-1.5, 1.6, -48], [3, 1.6, 52], liso(luz))
    p.caja('minutero', [-3.5, 1.6, -56], [7, 1.6, 9], liso(luz))
    p.caja('horario', [-2.5, 2.4, -30], [5, 1.6, 34], liso(crema))
    p.caja('esfera', [-5, 0.6, -5], [10, 4, 10], metal(bronce, 0.3))
    p.hueso('arena', (0, 74, 0), 'raiz')
    for y in (44, 100):
        p.caja('arena', [-17, y, -17], [34, 4, 34], metal(bronce, 0.3))
    for x, z in ((-15, -15), (13, -15), (-15, 13), (13, 13)):
        p.caja('arena', [x, 48, z], [2, 52, 2], metal(bronce2, 0.3))
    for w, h, y, lleno in ((26, 10, 48, 1.0), (18, 8, 58, 1.0), (10, 6, 66, 0.6), (10, 6, 76, 0.0), (18, 8, 82, 0.3), (26, 10, 90, 0.5)):
        p.caja('arena', [-w / 2, y, -w / 2], [w, h, w], lambda f, xx, yy, ww, hh, lleno=lleno: arena if yy >= hh * (1 - lleno) else vidrio)
    p.hueso('hilo', (0, 74, 0), 'arena', brilla=True)
    p.caja('hilo', [-1.2, 60, -1.2], [2.4, 26, 2.4], liso(luz))
    a = p.a
    a.scale('raiz', [2.2, 2.2, 2.2])
    a.scale('esfera', {0: [0, 1, 0], 0.3: ([1, 1, 1], REBOTE), 1.55: [1, 1, 1], 1.9: ([1.5, 0, 1.5], CAE)})
    a.rot('esfera', {0: [0, 0, 0], 1.9: [0, 90, 0]})
    a.rot('minutero', {0: [0, 0, 0], 0.3: [0, 0, 0], 1.5: ([0, 1440, 0], 'easeInOutQuad'), 1.9: [0, 1470, 0]})
    a.rot('horario', {0: [0, 60, 0], 0.3: [0, 60, 0], 1.5: ([0, 300, 0], 'easeInOutQuad'), 1.9: [0, 310, 0]})
    for h in ('minutero', 'horario'):
        a.scale(h, {0: [0, 1, 0], 0.3: ([1, 1, 1], REBOTE), 1.55: [1, 1, 1], 1.8: [0, 1, 0]})
    a.scale('arena', {0: [0, 0, 0], 0.35: ([1, 1, 1], REBOTE), 1.5: [1, 1, 1], 1.85: ([0, 0, 0], CAE)})
    a.rot('arena', {0: [0, 0, 0], 0.55: [0, 0, 0], 1.05: ([180, 0, 0], REBOTE), 1.9: [180, 120, 0]})
    a.pos('arena', {0: [0, 30, 0], 0.35: [0, 0, 0], 0.55: [0, 0, 0], 0.8: ([0, 16, 0], SALE), 1.05: ([0, 0, 0], CAE)})
    return p


PODERES = [poseidon, thor, anubis, quetzalcoatl, quetzal_rafaga, lithara, lithara_pua, zeus, hades, odin, ra, nivara, atenea, ares, hermes, hermes_aros, loki, loki_aro, hela,
           morvek, zumbra, oor, resonna, aevum]


# ============================================================================================== los gestos del jugador
# Huesos: right_arm, left_arm, head, body, right_leg, left_leg. Grados como en Blockbench: un brazo a -90 en x apunta al frente y a
# -180 hacia arriba; en z, el derecho se abre hacia fuera con valores positivos y el izquierdo con negativos.
def gesto_poseidon(a):
    """Se agacha recogiendo los brazos atrás (junta el agua), los lanza al frente cuando la ola sale (0.6 s) y la sostiene empujándola."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.3: ([46, 0, 16 * s], SUAVE), 0.5: [50, 0, 18 * s], 0.64: ([-100, 0, -10 * s], REBOTE), 1.3: ([-92, 0, -6 * s], SUAVE),
                      2.0: ([-98, 0, -12 * s], SUAVE), 2.4: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: ([-10, 0, 0], SUAVE), 0.5: [-12, 0, 0], 0.64: ([16, 0, 0], SALE), 2.0: [12, 0, 0], 2.4: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.5: [6, 0, 0], 0.64: [-10, 0, 0], 2.0: [-8, 0, 0], 2.4: [0, 0, 0]})


def gesto_thor(a):
    """Alza el puño al cielo llamando al martillo, lo sostiene mientras cae y lo descarga justo cuando toca el suelo (1.15 s)."""
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-178, 0, 8], SALE), 0.7: ([-184, 0, 4], SUAVE), 1.05: [-180, 0, 8], 1.16: ([-30, 0, 0], CAE), 1.9: [-26, 0, 0],
                        2.4: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.3: ([22, 0, -16], SALE), 1.05: [24, 0, -18], 1.16: ([-22, 0, -10], CAE), 1.9: [-18, 0, -10], 2.4: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: ([-10, 0, 0], SALE), 1.05: [-12, 0, 0], 1.16: ([22, 0, 0], CAE), 1.9: [18, 0, 0], 2.4: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.3: ([-24, 0, 0], SALE), 1.05: [-26, 0, 0], 1.16: ([14, 0, 0], CAE), 1.9: [10, 0, 0], 2.4: [0, 0, 0]})


def gesto_anubis(a):
    """Señala al juzgado con la izquierda; la derecha sube como si sostuviera la balanza, se mece mientras pesa y cae de golpe al
    dictar sentencia (2.3 s)."""
    a.rot('left_arm', {0: [0, 0, 0], 0.3: ([-92, 0, 0], SALE), 2.9: [-92, 0, 0], 3.4: ([0, 0, 0], SUAVE)})
    a.rot('right_arm', {0: [0, 0, 0], 0.5: [0, 0, 0], 1.2: ([-150, 0, 22], SUAVE), 1.6: ([-156, 0, 14], SUAVE), 1.9: ([-146, 0, 26], SUAVE), 2.2: ([-158, 0, 18], SUAVE),
                        2.32: ([-56, 0, 0], CAE), 2.9: [-60, 0, 0], 3.4: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.5: [-6, 0, 0], 2.2: [-10, 0, 0], 2.32: ([14, 0, 0], CAE), 2.9: [12, 0, 0], 3.4: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 2.2: [-4, 0, 0], 2.32: ([10, 0, 0], CAE), 2.9: [8, 0, 0], 3.4: [0, 0, 0]})


def gesto_quetzalcoatl(a):
    """Se agacha recogiéndose (las alas se están abriendo) y a los 0.4 s se impulsa abriendo los brazos: el despegue."""
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([30, 0, 10], SUAVE), 0.42: ([-20, 0, 118], REBOTE), 0.9: ([-14, 0, 100], SUAVE), 1.3: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.3: ([30, 0, -10], SUAVE), 0.42: ([-20, 0, -118], REBOTE), 0.9: ([-14, 0, -100], SUAVE), 1.3: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: ([22, 0, 0], SUAVE), 0.42: ([-14, 0, 0], SALE), 0.9: [-8, 0, 0], 1.3: ([0, 0, 0], SUAVE)})
    a.rot('right_leg', {0: [0, 0, 0], 0.3: ([-24, 0, 0], SUAVE), 0.42: ([20, 0, 4], SALE), 1.0: [14, 0, 4], 1.3: [0, 0, 0]})
    a.rot('left_leg', {0: [0, 0, 0], 0.3: ([-24, 0, 0], SUAVE), 0.42: ([-8, 0, -4], SALE), 1.0: [-6, 0, -4], 1.3: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: [16, 0, 0], 0.42: ([-24, 0, 0], SALE), 0.9: [-14, 0, 0], 1.3: [0, 0, 0]})


def gesto_lithara(a):
    """Levanta los dos puños y los clava en el suelo agachándose (0.28 s: de ahí corren las grietas); se queda así mientras brotan."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.14: ([-172, 0, 10 * s], SALE), 0.2: [-172, 0, 10 * s], 0.28: ([-50, 0, -10 * s], CAE), 1.2: [-46, 0, -10 * s],
                      1.6: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.14: [-8, 0, 0], 0.28: ([34, 0, 0], CAE), 1.2: [30, 0, 0], 1.6: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.28: [-22, 0, 0], 1.2: [-20, 0, 0], 1.6: [0, 0, 0]})
    a.rot('right_leg', {0: [0, 0, 0], 0.28: ([-30, 0, 0], CAE), 1.2: [-28, 0, 0], 1.6: [0, 0, 0]})
    a.rot('left_leg', {0: [0, 0, 0], 0.28: ([24, 0, 0], CAE), 1.2: [22, 0, 0], 1.6: [0, 0, 0]})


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


def gesto_morvek(a):
    """Se agacha con las manos hacia el suelo y las levanta despacio, haciendo brotar los hongos."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.2: ([-30, 0, 30 * s], SALE), 0.9: ([-150, 0, 40 * s], SUAVE), 1.5: [-146, 0, 44 * s], 1.85: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.2: ([26, 0, 0], SALE), 0.9: ([-8, 0, 0], SUAVE), 1.5: [-6, 0, 0], 1.85: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.2: [16, 0, 0], 0.9: [-20, 0, 0], 1.85: [0, 0, 0]})


def gesto_zumbra(a):
    """Señala a la víctima con un brazo y con el otro azuza al enjambre en círculos."""
    a.rot('right_arm', {0: [0, 0, 0], 0.2: ([-92, 0, 0], REBOTE), 1.5: [-92, 0, 0], 1.8: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.3: [-160, 0, -30], 0.55: [-170, 0, -70], 0.8: [-160, 0, -30], 1.05: [-170, 0, -70], 1.3: [-160, 0, -30], 1.8: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.2: [8, 0, 0], 1.5: [8, 0, 0], 1.8: [0, 0, 0]})


def gesto_oor(a):
    """Lanza los dos brazos al frente con las manos abiertas y tira de ellos hacia sí, arrastrando a la víctima."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.25: ([-100, 0, 26 * s], REBOTE), 0.85: [-96, 0, 30 * s], 1.1: ([-50, 0, -16 * s], CAE), 1.6: [-46, 0, -16 * s],
                      1.9: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.25: [14, 0, 0], 0.85: [12, 0, 0], 1.1: ([-14, 0, 0], CAE), 1.6: [-10, 0, 0], 1.9: [0, 0, 0]})


def gesto_resonna(a):
    """Se lleva las manos a la boca, toma aire echándose atrás y grita hacia delante con todo el cuerpo."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.25: ([-128, 0, -26 * s], SALE), 1.5: [-128, 0, -26 * s], 1.85: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.25: ([-16, 0, 0], SALE), 0.36: ([18, 0, 0], CAE), 0.7: [-8, 0, 0], 0.76: ([18, 0, 0], CAE), 1.1: [-8, 0, 0], 1.16: ([20, 0, 0], CAE),
                   1.5: [14, 0, 0], 1.85: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.25: [-26, 0, 0], 0.36: [0, 0, 0], 1.85: [0, 0, 0]})


def gesto_aevum(a):
    """Dibuja con el brazo derecho un círculo completo hacia atrás, como dándole cuerda al tiempo al revés."""
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-90, 0, 0], SALE), 0.6: [-180, 0, 0], 0.9: [-270, 0, 0], 1.2: [-360, 0, 0], 1.25: [0, 0, 0]})
    a.rot('left_arm', {0: [0, 0, 0], 0.3: ([-30, 0, -40], SALE), 1.2: [-30, 0, -40], 1.5: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: [-12, 0, 0], 1.2: [-12, 0, 0], 1.5: [0, 0, 0]})


GESTOS = {'poseidon': (gesto_poseidon, 2.4), 'thor': (gesto_thor, 2.4), 'anubis': (gesto_anubis, 3.4), 'quetzalcoatl': (gesto_quetzalcoatl, 1.3),
          'lithara': (gesto_lithara, 1.6), 'zeus': (gesto_zeus, 2.0), 'hades': (gesto_hades, 1.8), 'odin': (gesto_odin, 2.1), 'ra': (gesto_ra, 1.95),
          'nivara': (gesto_nivara, 1.95), 'atenea': (gesto_atenea, 1.85), 'ares': (gesto_ares, 1.8), 'hermes': (gesto_hermes, 1.15),
          'loki': (gesto_loki, 1.6), 'hela': (gesto_hela, 1.7), 'morvek': (gesto_morvek, 1.85), 'zumbra': (gesto_zumbra, 1.8), 'oor': (gesto_oor, 1.9),
          'resonna': (gesto_resonna, 1.85), 'aevum': (gesto_aevum, 1.5)}


def vista(nombre, cuadros=int(os.environ.get('CUADROS', '8'))):
    clip = os.environ.get('CLIP', 'aparecer')
    """Una tira con la animación del poder (visor del Core, fuera del juego)."""
    from PIL import Image
    os.makedirs('/tmp/poder', exist_ok=True)
    p = [f for f in PODERES if f.__name__ == nombre][0]()
    dura = ([p.a] + p.otras)[[x.name for x in [p.a] + p.otras].index(clip)].length
    fotos = []
    for k in range(cuadros):
        t = dura * (k + 0.5) / cuadros
        out = '/tmp/poder/%s_%d.png' % (nombre, k)
        env = dict(os.environ, R=A, W='330', H='300', ESC=os.environ.get('ESC', '26'))
        subprocess.run(['/home/claude/visor.sh', 'poder/' + nombre, os.path.join(A, 'textures', 'poder', nombre + '.png'), out,
                        '%s@%.3f@%s' % (clip, t, os.environ.get('GIRO', '150'))], env=env, capture_output=True)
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
