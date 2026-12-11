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


# Los dioses del 16 en adelante: en sus animaciones, una clave 'step' con un valor que se ve (no todo ceros) es un SALTO: hasta ese
# momento vale lo de antes, ahí salta a ese valor y desde ahí se mueve hacia la clave siguiente. (En el motor, 'step' a secas es
# otra cosa: la clave AGUANTA su valor hasta la siguiente y ahí salta; para crecer desde pequeño eso deja la pieza quieta y
# diminuta todo el tramo. Los 15 primeros se revisaron en video tal como están y no se tocan.)
CON_SALTOS = {'morvek', 'zumbra', 'oor', 'resonna', 'aevum', 'ferrox', 'mirelle', 'sangrel', 'nulo', 'ignar'}


def _clave(t):
    k = f"{float(t):.4f}".rstrip("0").rstrip(".") if t else "0.0"
    return k if "." in k else k + ".0"


class AnimSaltos(Anim):
    def _chan(self, bone, kind, keys):
        if not isinstance(keys, dict):
            return super()._chan(bone, kind, keys)
        saltos, limpio, antes = {}, {}, None
        for t, v in sorted(keys.items()):
            vec = v[0] if isinstance(v, tuple) else v
            if isinstance(v, tuple) and v[1] == 'step' and t > 0 and any(vec) and antes is not None:
                saltos[_clave(t)] = (list(antes), list(vec))
                limpio[t] = vec
            else:
                limpio[t] = v
            antes = vec
        super()._chan(bone, kind, limpio)
        for k, (pre, post) in saltos.items():
            self.bones[bone][kind][k] = {"pre": [round(float(x), 4) for x in pre], "post": [round(float(x), 4) for x in post]}


class Poder:
    """Un modelo con su animación "aparecer"."""

    def __init__(self, nombre, segundos, textura=512):
        self.nombre = nombre
        self.c = Creature('geometry.divine_pacts.poder.' + nombre, textura, textura, seed=7)
        self.Anim = AnimSaltos if nombre.split('_')[0] in CON_SALTOS else Anim
        self.a = self.Anim('aparecer', segundos, loop='hold')
        self.segundos = segundos
        self.brillan = []
        self.otras = []

    def clip(self, nombre, segundos, loop='hold'):
        """Otra animación del mismo modelo ("ciclo", "irse": ver Aparicion.axAnimate)."""
        a = self.Anim(nombre, segundos, loop=loop)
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


def aro(p, hueso, r, n, ancho, alto, grueso, pintar, y=0.0, giro0=0.0, cz=0.0):
    """Un aro acostado de n piezas a radio r (cada pieza de 'ancho' a lo largo del aro, 'grueso' hacia fuera)."""
    for k in range(n):
        ang = 360.0 / n * k + giro0
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        x, z = ca * r, sa * r + cz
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
    # los chorros que saltan donde rompe
    for k, x in enumerate((-50, -25, 0, 25, 50)):
        h = 'chorro%d' % k
        p.hueso(h, (x, 0, Z1 - 8), 'raiz')
        alto = 44 - abs(x) * 0.3
        p.caja(h, [x - 4.5, 0, Z1 - 12.5], [9, alto, 9], agua)
        p.caja(h, [x - 3, alto, Z1 - 11], [6, 8, 6], lomo)
        p.caja(h, [x - 6, alto + 4, Z1 - 14], [12, 5, 12], blanca)
        d = abs(x) / 50 * 0.1
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 2.3 + d: ([0.7, 0.05, 0.7], 'step'), 2.5 + d: ([1, 1.2, 1], SALE), 2.62 + d: ([1.05, 1, 1.05], SUAVE), 2.9 + d: ([1.3, 0.05, 1.3], CAE),
                      2.92 + d: ([0, 0, 0], 'step')})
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
    for n, ang in enumerate((40, 160, 280)):
        h = 'borde%d' % n
        x, z = math.cos(math.radians(ang)) * R * 0.92, math.sin(math.radians(ang)) * R * 0.92
        p.hueso(h, (x, 0, z), 'raiz', brilla=True)
        zigzag(p, h, x, z, 0, 120, 2.0, luz, 6, 6, semilla=60 + n)
    p.hueso('quemado', (0, 0, 0), 'raiz')
    for (w, l) in ((R * 0.8, R * 1.6), (R * 1.3, R * 1.3), (R * 1.6, R * 0.8)):
        p.caja('quemado', [-w / 2, 0.03, -l / 2], [w, 0.3, l], liso((30, 27, 30)))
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
    for n in range(3):
        parpadeo(a, 'borde%d' % n, (T + 0.02 + n * 0.09, T + 0.34 + n * 0.11), 0.08)
    a.scale('quemado', {0: ([0, 0, 0], 'step'), T: ([0.4, 1, 0.4], 'step'), T + 0.15: ([1, 1, 1], SALE), 2.9: [1, 1, 1], 3.25: ([0.2, 1, 0.2], CAE), 3.27: ([0, 0, 0], 'step')})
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
    # las cadenas: salen del círculo y sujetan al juzgado (por eso no puede moverse) hasta la sentencia
    for k in range(4):
        ang = math.radians(k * 90 + 45)
        x0, z0 = math.cos(ang) * R * 0.94, math.sin(ang) * R * 0.94
        h = 'cadena%d' % k
        p.hueso(h, (x0, 0, z0), 'raiz')
        for j in range(9):
            u = (j + 0.5) / 9
            x, y, z = x0 * (1 - u), 15 * u, z0 * (1 - u)
            t = 2.6 if j % 2 == 0 else 1.8
            p.caja(h, [x - t / 2, y - t / 2 + 1, z - t / 2], [t, t, t], metal(oro if j % 2 == 0 else oro2, 0.3), [0, -math.degrees(ang), 35], [x, y + 1, z])
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 0.12: ([0.1, 0.1, 0.1], 'step'), 0.42: ([1, 1, 1], SALE), V - 0.02: [1, 1, 1], V + 0.06: ([1.08, 1.3, 1.08], SALE), V + 0.2: ([0.3, 0, 0.3], CAE),
                      V + 0.22: ([0, 0, 0], 'step')})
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
    p.hueso('corazon', (-26, 51, 0), 'plato_corazon')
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
    """La ráfaga del despegue: tres aros de viento se abren desde donde estaba hasta 6 bloques (lo que avienta) levantando polvo
    y plumas."""
    p = Poder('quetzal_rafaga', 1.5)
    R = 96.0   # 6 bloques (Actos.VUELO_RAFAGA)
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


def quetzal_dardos():
    """La lluvia de plumas: siete plumas caen como dardos sobre un punto (1.4 bloques: Actos.DARDOS_RADIO), se clavan a los
    0.25 s, vibran y se deshacen."""
    import random
    p = Poder('quetzal_dardos', 1.3)
    r = random.Random(14)
    verde, rojo, azul, blanco = (40, 190, 120), (226, 60, 50), (40, 140, 220), (240, 250, 235)
    p.hueso('raiz')
    for k in range(7):
        ang = math.radians(k * 51.4 + r.uniform(-12, 12))
        rad = 0 if k == 0 else r.uniform(7, 20)
        x, z = math.cos(ang) * rad, math.sin(ang) * rad
        h = 'dardo%d' % k
        # clavada inclinada (venía de arriba y un poco de lado)
        p.hueso(h, (x, 0, z), 'raiz', [r.uniform(-22, 22), 0, r.uniform(-22, 22)])
        c = (verde, rojo, azul)[k % 3]
        p.caja(h, [x - 0.5, 0, z - 0.5], [1, 15, 1], liso(blanco))
        p.caja(h, [x - 2.4, 4, z - 0.35], [4.8, 10, 0.7], lambda f, xx, yy, ww, hh, c=c: mix(c, blanco, 0.5) if xx == ww // 2 else mix(c, verde, yy / max(1, hh - 1)))
        p.caja(h, [x - 1.5, 14, z - 0.35], [3, 3, 0.7], liso(c))
        t0 = 0.02 * k
        alto = 120 + k * 14
        p.a.pos(h, {0: [0, alto, 0], t0: [0, alto, 0], 0.22 + t0 * 0.5: ([0, 0, 0], CAE), 1.3: [0, 0, 0]})
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([1.3, 1.3, 1.3], 'step'), 0.95: [1.3, 1.3, 1.3], 1.25: ([0, 0, 0], CAE)})
        p.a.rot(h, {0.22 + t0 * 0.5: [0, 0, 0], 0.28 + t0 * 0.5: [5, 0, -5], 0.34 + t0 * 0.5: [-4, 0, 4], 0.4 + t0 * 0.5: [2, 0, -2], 0.46 + t0 * 0.5: [0, 0, 0]})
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
    """El nubarrón: se cierra girando 9 bloques arriba (0-0.9 s), hierve con relámpagos por dentro mientras caen los rayos
    (los rayos son otro modelo: zeus_rayo) y se deshace (4.4-5.6 s). Cubre 12 bloques de radio (Actos.ZEUS_RADIO)."""
    import random
    p = Poder('zeus', 5.6)
    r = random.Random(11)
    gris, gris2, claro, panza, luz = (58, 62, 82), (88, 94, 118), (146, 154, 180), (30, 32, 46), (255, 244, 170)
    G = 3.0  # la nube se modela a un tercio y el hueso la agranda (así su textura cabe)
    Y = 144  # 9 bloques
    p.hueso('raiz')
    p.hueso('nube', (0, Y, 0), 'raiz')
    for n in range(3):
        h = 'capa%d' % n
        p.hueso(h, (0, Y, 0), 'nube')
        ra, rb = ((0, 26), (22, 46), (40, 64))[n]
        for k in range((10, 16, 22)[n]):
            ang, rad = r.uniform(0, 6.283), r.uniform(ra, rb)
            w, alto = r.uniform(13, 22), r.uniform(5, 9)
            x, z, y = math.cos(ang) * rad, math.sin(ang) * rad, Y + r.uniform(-3, 3) + (2 - n) * 1.5
            c = (gris, gris2, claro)[k % 3]
            p.caja(h, [x - w / 2, y, z - w / 2], [w, alto, w], lambda f, xx, yy, ww, hh, c=c: panza if f == 'bottom' else mix(claro, c, min(1, yy / max(1, hh - 1) + 0.3)))
    # relámpagos por dentro: manchas de luz bajo la panza que parpadean
    for n in range(5):
        h = 'luz%d' % n
        ang, rad = n * 1.257 + 0.4, 18 + n * 9
        x, z = math.cos(ang) * rad, math.sin(ang) * rad
        p.hueso(h, (x, Y - 3, z), 'nube', brilla=True)
        for (dx, dz, w) in ((0, 0, 11), (6, 4, 6), (-5, 6, 5)):
            p.caja(h, [x + dx - w / 2, Y - 3.6, z + dz - w / 2], [w, 0.8, w], liso(luz if w > 5 else (255, 255, 255)))
    a = p.a
    a.scale('nube', {0: [0.3, 0.6, 0.3], 0.9: ([G, G, G], SALE), 4.4: [G, G, G], 5.45: ([G * 1.5, 0.3, G * 1.5], CAE), 5.5: ([0, 0, 0], 'step')})
    a.pos('nube', {0: [0, 50, 0], 0.9: ([0, 0, 0], SALE), 4.4: [0, 0, 0], 5.45: ([0, 26, 0], SUAVE)})
    for n in range(3):
        v = (200, -140, 90)[n]
        a.rot('capa%d' % n, {0: [0, 0, 0], 0.9: ([0, v * 0.9, 0], SALE), 5.6: ([0, v * 0.9 + v * 0.5 * 4.7 / 2, 0], LINEAL)})
    rr = random.Random(5)
    for n in range(5):
        parpadeo(a, 'luz%d' % n, sorted(rr.uniform(0.5, 4.3) for _ in range(7)), 0.08)
    return p


def zeus_rayo():
    """Un rayo de la tormenta: la marca en el suelo se cierra (0-0.3 s: ahí va a caer, 1.8 bloques), cae el rayo con sus ramas
    (0.3 s) y parpadea, y deja el suelo quemado con brasas."""
    p = Poder('zeus_rayo', 2.6)
    R = 28.8   # 1.8 bloques (Actos.RAYO_RADIO)
    luz, blanco, quemado, brasa = (255, 240, 150), (255, 255, 255), (26, 24, 28), (255, 150, 40)
    p.hueso('raiz')
    p.hueso('marca', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'marca', R, 20, 2 * math.pi * R / 20 + 0.4, 0.5, 1.8, liso(luz), 0.1)
    for k in range(4):
        ang = math.radians(k * 90 + 45)
        p.caja('marca', [math.cos(ang) * R * 0.62 - 1, 0.1, math.sin(ang) * R * 0.62 - 4], [2, 0.5, 8], liso(blanco), [0, -math.degrees(ang) + 90, 0],
               [math.cos(ang) * R * 0.62, 0.1, math.sin(ang) * R * 0.62])
    p.hueso('rayo', (0, 0, 0), 'raiz', brilla=True)
    zigzag(p, 'rayo', 0, 0, 0, 150, 5.5, blanco, 7, 11, semilla=31)
    p.hueso('ramas', (0, 0, 0), 'raiz', brilla=True)
    zigzag(p, 'ramas', -9, 3, 44, 104, 2.4, luz, 4, 9, semilla=7)
    zigzag(p, 'ramas', 10, -4, 70, 126, 2.0, luz, 3, 8, semilla=9)
    zigzag(p, 'ramas', 3, 7, 0, 40, 2.2, luz, 3, 10, semilla=12)
    p.hueso('estallido', (0, 0, 0), 'raiz', brilla=True)
    for k in range(8):
        ang = math.radians(k * 45 + 10)
        largo = R * (0.95 if k % 2 == 0 else 0.6)
        p.caja('estallido', [-1.3, 0.3, -largo], [2.6, 2.2, largo], liso(blanco if k % 2 == 0 else luz), [0, k * 45 + 10, 0], [0, 0.3, 0])
    p.hueso('quemado', (0, 0, 0), 'raiz')
    for (w, l) in ((R * 0.7, R * 1.5), (R * 1.2, R * 1.2), (R * 1.5, R * 0.7)):
        p.caja('quemado', [-w / 2, 0.04, -l / 2], [w, 0.35, l], liso(quemado))
    p.hueso('brasas', (0, 0, 0), 'raiz', brilla=True)
    import random
    r = random.Random(3)
    for k in range(10):
        ang, rad = r.uniform(0, 6.283), r.uniform(3, R * 0.62)
        p.caja('brasas', [math.cos(ang) * rad - 0.7, 0.3, math.sin(ang) * rad - 0.7], [1.4, 0.5, 1.4], liso(brasa if k % 2 else luz))
    for k in range(5):
        ang = math.radians(k * 72 + 20)
        h = 'piedra%d' % k
        x, z = math.cos(ang) * 8, math.sin(ang) * 8
        t = 2.4 + k % 2
        p.hueso(h, (x, 0, z), 'raiz')
        p.caja(h, [x - t / 2, 0, z - t / 2], [t, t, t], bisel((70, 66, 70), 0.3))
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 0.3: ([1, 1, 1], 'step'), 0.85: [1, 1, 1], 1.0: [0, 0, 0]})
        p.a.pos(h, {0.3: [0, 0, 0], 0.55: ([math.cos(ang) * 10, 16 + k * 4, math.sin(ang) * 10], SALE), 0.95: ([math.cos(ang) * 18, 0, math.sin(ang) * 18], CAE)})
        p.a.rot(h, {0.3: [0, 0, 0], 0.95: ([200, 90, 140], LINEAL)})
    a = p.a
    a.scale('marca', {0: [1.9, 1, 1.9], 0.26: ([1, 1, 1], CAE), 0.3: [1.05, 1, 1.05], 0.4: ([1.3, 1, 1.3], SALE), 0.42: ([0, 0, 0], 'step')})
    a.rot('marca', {0: [0, 0, 0], 0.3: ([0, 120, 0], CAE)})
    a.scale('rayo', {0: ([0, 0, 0], 'step'), 0.3: ([1.5, 1, 1.5], 'step'), 0.38: ([0, 0, 0], 'step'), 0.43: ([1, 1, 1], 'step'), 0.53: ([0, 0, 0], 'step'),
                     0.6: ([0.5, 1, 0.5], 'step'), 0.66: ([0, 0, 0], 'step')})
    a.scale('ramas', {0: ([0, 0, 0], 'step'), 0.3: ([1, 1, 1], 'step'), 0.36: ([0, 0, 0], 'step'), 0.43: ([1.2, 1, 1.2], 'step'), 0.5: ([0, 0, 0], 'step')})
    a.scale('estallido', {0: ([0, 0, 0], 'step'), 0.3: ([0.4, 1, 0.4], 'step'), 0.42: ([1, 1.4, 1], SALE), 0.56: ([1.15, 0.2, 1.15], LINEAL), 0.58: ([0, 0, 0], 'step')})
    a.scale('quemado', {0: ([0, 0, 0], 'step'), 0.3: ([0.5, 1, 0.5], 'step'), 0.4: ([1, 1, 1], SALE), 2.1: [1, 1, 1], 2.55: ([0.1, 1, 0.1], CAE), 2.57: ([0, 0, 0], 'step')})
    a.scale('brasas', {0: ([0, 0, 0], 'step'), 0.32: ([1, 1, 1], 'step'), 1.0: [1, 1, 1], 1.4: ([1, 2.4, 1], SUAVE), 1.9: [1, 1, 1], 2.3: ([0, 0, 0], CAE)})
    return p


# ============================================================================================== 7. Hades: el yelmo
def hades():
    """Va pegado a él. Llamas azules brotan a sus pies; el yelmo de la oscuridad se forma frente a su cara mirándolo (0-0.4 s),
    gira y se le pone (0.5-1.0); se cierra, él desaparece, y el yelmo y sus ojos encendidos se desvanecen (1.0-1.7)."""
    p = Poder('hades', 1.8)
    negro, negro2, azul, luz = (20, 22, 32), (44, 48, 66), (60, 140, 226), (150, 220, 255)

    def hierro(face, x, y, w, h):
        if x in (0, w - 1) or y in (0, h - 1):
            return azul
        return negro2 if (x * 3 + y * 7) % 11 == 0 else negro
    p.hueso('raiz')
    CY = 28.0  # el centro de la cabeza del jugador
    p.hueso('yelmo', (0, CY, 0), 'raiz')
    p.hueso('ojos', (0, CY, -7.6), 'yelmo', brilla=True)
    p.hueso('cresta', (0, CY + 10, 0), 'yelmo')

    def pieza(hueso, o, t, pintar, rot=None, piv=None):
        f = 0.5
        oo = [o[0] * f, CY + o[1] * f - 10.5, o[2] * f]
        pp = None if piv is None else [piv[0] * f, CY + piv[1] * f - 10.5, piv[2] * f]
        p.caja(hueso, oo, [t[0] * f, t[1] * f, t[2] * f], pintar, rot, pp)
    for o, t in (([-15, 4, 11], [30, 34, 4]), ([-15, 4, -15], [4, 34, 26]), ([11, 4, -15], [4, 34, 26]), ([-15, 38, -15], [30, 4, 30]),
                 ([-11, 4, -15], [7, 26, 4]), ([4, 4, -15], [7, 26, 4]), ([-11, 30, -15], [22, 8, 4]), ([-1.5, 12, -16], [3, 18, 3]),
                 ([-17, 2, -17], [34, 3, 34])):
        pieza('yelmo', o, t, hierro)
    for sx in (-1, 1):
        pieza('yelmo', [sx * 15 - 2, 2, -19], [4, 18, 6], hierro, [0, 0, sx * 10], [sx * 15, 20, -16])
        pieza('ojos', [sx * 5.5 - 3.5, 21, -14.6], [7, 5, 0.8], liso(luz))
    for k in range(7):
        z = -13 + k * 4.2
        alto = 10 + (3 - abs(k - 3)) * 4
        pieza('cresta', [-3.5, 42, z], [7, alto, 3.6], punta((30, 70, 170), azul))
    # las llamas de alma a sus pies
    for k in range(10):
        ang = math.radians(k * 36)
        h = 'llama%d' % k
        x, z = math.cos(ang) * 19, math.sin(ang) * 19
        p.hueso(h, (x, 0, z), 'raiz', brilla=True)
        pico(p, h, x, 0, z, 4.5, 12 + (k % 3) * 5, (40, 90, 200), azul, luz)
        t0 = 0.02 * k
        p.a.scale(h, {0: [0.6, 0, 0.6], t0 + 0.18: ([1, 1, 1], REBOTE), 0.45: ([0.9, 1.25, 0.9], SUAVE), 0.7: ([1.05, 0.85, 1.05], SUAVE), 0.95: ([0.9, 1.5, 0.9], SUAVE),
                      1.15: ([1, 1.1, 1], SUAVE), 1.4: ([0.4, 0, 0.4], CAE), 1.42: ([0, 0, 0], 'step')})
    a = p.a
    # frente a su cara, mirándolo (giro 180) -> gira y se le pone -> se desvanece
    a.pos('yelmo', {0: [0, -2, -42], 0.4: ([0, 1, -40], SUAVE), 0.55: ([0, 3, -38], SUAVE), 0.98: ([0, 0, 0], CAE), 1.8: [0, 0, 0]})
    a.rot('yelmo', {0: [0, 180, 0], 0.5: ([8, 180, 0], SUAVE), 0.98: ([0, 540, 0], SUAVE), 1.8: [0, 540, 0]})
    a.scale('yelmo', {0: [0, 0, 0], 0.32: ([1.5, 1.5, 1.5], REBOTE), 0.55: [1.5, 1.5, 1.5], 0.98: ([1.12, 1.12, 1.12], CAE), 1.04: [1.22, 1.0, 1.22], 1.12: ([1.12, 1.12, 1.12], REBOTE),
                      1.4: [1.12, 1.12, 1.12], 1.58: ([0, 0, 0], CAE)})
    a.scale('ojos', {0: [1, 1, 1], 0.98: [1, 1, 1], 1.06: [1.4, 1.8, 1], 1.4: [1.2, 1.4, 1]})
    a.scale('cresta', {0: [1, 0.4, 1], 0.4: ([1, 1, 1], REBOTE), 0.98: [1, 1, 1], 1.08: ([1, 1.6, 1], SALE), 1.4: [1, 1, 1]})
    return p


# ============================================================================================== 8. Odín: el ojo
def odin():
    """8 bloques delante de él y 5.5 arriba el cielo SE RASGA: una línea de luz (0-0.3 s) que se abre como un párpado (0.3-0.7);
    dentro, el ojo de Odín se abre y mira a los lados; Hugin y Munin llegan desde los costados y lo rodean; a los 2 s el ojo se
    abre del todo y lanza su mirada (un aro de runas corre por el suelo y los cuervos salen disparados); la grieta se cierra."""
    p = Poder('odin', 4.3, 1024)
    blanco, azul, azul2, negro, vacio, vacio2, luz, pluma_c = (236, 240, 250), (90, 150, 240), (30, 60, 150), (8, 8, 18), (12, 10, 34), (34, 26, 80), (170, 220, 255), \
        (18, 18, 26)
    CY, M = 88.0, 2.0   # centro del ojo (5.5 bloques); mirada a los 2.0 s (Actos.OJO_MIRA)
    p.hueso('raiz')
    # la grieta: una lente de vacío con el borde de luz quebrado
    p.hueso('grieta', (0, CY, 0), 'raiz')
    p.hueso('borde', (0, CY, 0), 'grieta', brilla=True)
    import random
    r = random.Random(6)
    filas = ((110, 5), (98, 6), (82, 6), (62, 5), (38, 4))   # ancho y alto de cada franja, del centro hacia fuera
    off = 0.0
    for k, (w, h) in enumerate(filas):
        w2 = filas[k + 1][0] if k + 1 < len(filas) else 0
        for s in (1, -1):
            y0 = CY - h / 2 if k == 0 else (CY + off if s > 0 else CY - off - h)
            if k > 0 or s > 0:
                p.caja('grieta', [-w / 2, y0, -1.5], [w, h, 3], lambda f, xx, yy, ww, hh: vacio2 if (xx * 5 + yy * 3) % 17 == 0 else vacio)
            # el filo de luz en los escalones de esta franja con la siguiente, y sus dientes (la tela del cielo rota)
            ye = y0 + h if s > 0 else y0 - 1.2
            for sx in (-1, 1):
                x0 = sx * w2 / 2 if sx > 0 else -w / 2
                p.caja('borde', [x0, ye, -2], [(w - w2) / 2, 1.2, 4], liso(luz))
                for d in range(2):
                    xd = x0 + r.uniform(0.5, max(1, (w - w2) / 2 - 2))
                    alto = r.uniform(3, 8)
                    p.caja('borde', [xd, ye if s > 0 else ye - alto + 1.2, -1.6], [1.6, alto, 3.2], liso(azul if d else luz))
        off = h / 2 if k == 0 else off + h
    # el ojo, dentro
    p.hueso('ojo', (0, CY, 2), 'raiz')
    p.hueso('iris', (0, CY, 4), 'ojo', brilla=True)
    for w, h, yy in ((30, 5, 10), (54, 6, 4), (66, 8, -4), (54, 6, -10), (30, 5, -15)):
        p.caja('ojo', [-w / 2, CY + yy, 1], [w, h, 2.4], bisel(blanco, 0.1))
    for w, h, yy in ((10, 4, 9), (18, 6, 3), (22, 6, -3), (18, 6, -9), (10, 4, -13)):
        p.caja('iris', [-w / 2, CY + yy, 3.5], [w, h, 0.8], lambda f, xx, yv, ww, hh: mix(azul, azul2, abs(xx - ww / 2) / max(1, ww / 2)))
    for w, h, yy in ((5, 3, 5), (8, 8, -3), (5, 3, -6)):
        p.caja('iris', [-w / 2, CY + yy, 4.4], [w, h, 0.6], liso(negro))
    # la mirada: haces que bajan del ojo y un aro de runas que corre por el suelo
    p.hueso('haces', (0, CY, 2), 'raiz', brilla=True)
    for k, x in enumerate((-30, -15, 0, 15, 30)):
        p.caja('haces', [x - 1.6, CY - 86, 3], [3.2, 78, 2], liso(luz), [0, 0, -x * 0.6], [x * 0.3, CY, 4])
    p.hueso('aro_runas', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aro_runas', 30, 24, 2 * math.pi * 30 / 24 * 0.55, 0.5, 1.6, liso(luz), 0.2)
    for k in range(8):
        ang = math.radians(k * 45 + 12)
        x, z = math.cos(ang) * 25, math.sin(ang) * 25
        w, l = ((0.8, 3.4), (2.4, 0.8), (1.6, 1.6))[k % 3]
        p.caja('aro_runas', [x - w / 2, 0.2, z - l / 2], [w, 0.5, l], liso(blanco), [0, -math.degrees(ang) + 90, 0], [x, 0.2, z])
    # Hugin y Munin: giran alrededor del ojo (en el plano que mira al jugador); llegan desde lejos y salen disparados
    for n, fase in (('a', 0), ('b', 180)):
        g, c = 'giro_' + n, 'cuervo_' + n
        p.hueso(g, (0, CY, 6), 'raiz')
        X = 62.0   # el radio de la vuelta
        p.hueso(c, (X, CY, 6), g)
        # el cuervo mira hacia +y en su sitio (con el giro, avanza en círculo)
        p.caja(c, [X - 3, CY - 8, 4], [6, 16, 5], bisel(pluma_c, 0.3))
        p.caja(c, [X - 2.5, CY + 8, 4.2], [5, 6, 5], bisel(pluma_c, 0.3))
        p.caja(c, [X - 1, CY + 14, 5.5], [2, 4, 2], liso((70, 70, 80)))
        p.caja(c, [X - 2.5, CY - 15, 5], [5, 7, 2], liso(pluma_c))
        p.caja(c, [X - 5, CY - 21, 5.2], [10, 6, 1.4], liso((30, 30, 42)))
        p.caja(c, [X - 6.5, CY - 25, 5.3], [13, 4, 1.2], liso(pluma_c))
        for lado, sl in (('d', -1), ('i', 1)):
            al = c + '_ala_' + lado
            p.hueso(al, (X + sl * 3, CY, 6.5), c)
            for (x0, w, y0, alto_p, col) in ((3, 12, -5, 12, pluma_c), (15, 9, -10, 10, (30, 30, 42)), (24, 7, -16, 8, pluma_c), (31, 4, -21, 6, (40, 40, 56))):
                p.caja(al, [X + sl * x0 if sl > 0 else X - x0 - w, CY + y0, 6], [w, alto_p, 1.2], liso(col))
            p.a.rot(al, {round(t * 0.13, 3): [0, sl * (50 if t % 2 else -30), 0] for t in range(34)})
        # llegan (0.4-1.0), dan vuelta y media (1.0-2.0) y salen (2.05-2.9)
        p.a.rot(g, {0: [0, 0, fase], 0.4: [0, 0, fase], 1.0: ([0, 0, fase + 150], SALE), M: ([0, 0, fase + 150 + 420], LINEAL), 2.9: ([0, 0, fase + 150 + 420 + 200], SALE)})
        p.a.pos(c, {0: [200, 0, 0], 0.4: [200, 0, 0], 1.0: ([0, 0, 0], SALE), M: [0, 0, 0], M + 0.1: [-10, 0, 0], 2.9: ([260, 0, -40], CAE)})
        p.a.scale(c, {0: ([0, 0, 0], 'step'), 0.4: ([1.7, 1.7, 1.7], 'step'), 2.7: [1.7, 1.7, 1.7], 2.9: [0, 0, 0]})
    a = p.a
    # se rasga: línea que crece -> se abre -> ... -> se cierra
    a.scale('grieta', {0: [0, 0.04, 1], 0.3: ([1, 0.04, 1], SALE), 0.7: ([1, 1, 1], REBOTE), M - 0.05: [1, 1, 1], M + 0.08: ([1.06, 1.2, 1], SALE), M + 0.5: ([1, 1, 1], SUAVE),
                       3.3: [1, 1, 1], 3.8: ([1, 0.04, 1], CAE), 4.2: ([0, 0.04, 1], CAE), 4.22: ([0, 0, 0], 'step')})
    a.rot('grieta', {0: [0, 0, -4], 4.3: [0, 0, 3]})
    a.scale('ojo', {0: ([0, 0, 0], 'step'), 0.6: ([1, 0.05, 1], 'step'), 0.95: ([1, 1, 1], REBOTE), 1.62: [1, 1, 1], 1.68: [1, 0.1, 1], 1.76: [1, 1, 1], M - 0.05: [1, 1, 1],
                    M + 0.08: ([1.12, 1.25, 1], SALE), M + 0.6: ([1, 1, 1], SUAVE), 3.0: [1, 1, 1], 3.35: ([1, 0.05, 1], CAE), 3.37: ([0, 0, 0], 'step')})
    a.pos('iris', {0: [0, 0, 0], 0.95: [0, 0, 0], 1.15: ([-14, 1, 0], SUAVE), 1.4: [-14, 1, 0], 1.6: ([14, 0, 0], SUAVE), 1.85: [14, 0, 0], M - 0.02: ([0, -3, 0], SUAVE),
                   3.0: [0, -3, 0]})
    a.scale('iris', {0: [1, 1, 1], M - 0.05: [1, 1, 1], M + 0.08: ([1.35, 1.35, 1], SALE), M + 0.7: ([1, 1, 1], SUAVE)})
    a.scale('haces', {0: ([0, 0, 0], 'step'), M: ([1, 0.1, 1], 'step'), M + 0.12: ([1, 1, 1], SALE), M + 0.3: ([1.6, 1, 1], SUAVE), M + 0.5: ([2.2, 1, 0], CAE), M + 0.52: ([0, 0, 0], 'step')})
    a.scale('aro_runas', {0: ([0, 0, 0], 'step'), M: ([0.3, 1, 0.3], 'step'), M + 0.7: ([9, 1, 9], SALE), M + 0.72: ([0, 0, 0], 'step')})
    a.rot('aro_runas', {M: [0, 0, 0], M + 0.7: ([0, 120, 0], LINEAL)})
    return p


# ============================================================================================== 9. Ra: el disco solar
def ra():
    """El disco alado del sol sube a su espalda (7 bloques arriba, 3 atrás) abriendo las alas (0-0.9 s); dispara: el rayo baja
    por encima de su hombro, toca el suelo 3 bloques delante y lo barre hasta 16 (0.9-2.5; los mismos números de Actos.disco)
    dejando un surco de brasas; el disco se apaga y se pone (2.5-3.6)."""
    p = Poder('ra', 3.6, 1024)
    oro, oro2, luz, blanco, azul, rojo, quemado, brasa = (255, 196, 60), (190, 120, 20), (255, 236, 150), (255, 255, 240), (40, 110, 200), (210, 60, 40), \
        (30, 24, 22), (255, 140, 40)
    DY, DZ = 112.0, 48.0          # el disco: 7 bloques arriba, 3 detrás (+z)
    T0, T1 = 0.9, 2.5             # el barrido
    D0, D1 = 3.0, 16.0            # de 3 a 16 bloques delante
    p.hueso('raiz')
    p.hueso('disco', (0, DY, DZ), 'raiz')
    p.hueso('nucleo', (0, DY, DZ - 3), 'disco', brilla=True)
    p.hueso('corona', (0, DY, DZ), 'disco', brilla=True)
    for w, h, y in ((20, 5, 19), (34, 7, 12), (44, 10, 2), (48, 8, -6), (44, 10, -16), (34, 7, -23), (20, 5, -28)):
        p.caja('disco', [-w / 2, DY + y, DZ - 2], [w, h, 4.5], metal(oro, 0.25))
    for w, h, y in ((14, 5, 11), (24, 8, 3), (28, 7, -4), (24, 8, -12), (14, 5, -17)):
        p.caja('nucleo', [-w / 2, DY + y, DZ - 3.2], [w, h, 1.2], liso(luz))
    for k in range(12):
        ang = math.radians(k * 30)
        x, y = math.cos(ang) * 29, DY - 2 + math.sin(ang) * 29
        largo = 19 if k % 2 == 0 else 11
        p.caja('corona', [x - 2.2, y, DZ - 1], [4.4, largo * 0.6, 2.6], liso(luz), [0, 0, math.degrees(ang) - 90], [x, y, DZ + 0.3])
        p.caja('corona', [x - 1.1, y + largo * 0.6, DZ - 0.5], [2.2, largo * 0.4, 1.6], liso(blanco), [0, 0, math.degrees(ang) - 90], [x, y, DZ + 0.3])
    for sx, ala in ((-1, 'ala_d'), (1, 'ala_i')):
        p.hueso(ala, (sx * 22, DY - 2, DZ + 1), 'disco')
        for fila, (largo0, c) in enumerate(((26, oro), (34, azul), (41, rojo))):
            for k in range(8):
                x = sx * (26 + k * 7)
                largo = largo0 - k * 2.0 + fila * 2
                p.caja(ala, [x - 3.2, DY + 2 - largo - fila * 3, DZ + 1 + fila * 0.9], [6.4, largo, 0.8], lambda f, xx, yy, ww, hh, c=c: mix(c, oro2, yy / max(1, hh - 1))
                       if xx not in (0, ww - 1) else oro2)
        p.caja(ala, [sx * 22 if sx > 0 else -22 - 62, DY, DZ + 0.5], [62, 3.6, 2.2], metal(oro, 0.3))
    # el rayo: cuelga del disco hacia abajo (100 px); la animación lo inclina hacia el frente y lo estira hasta el suelo
    L0 = 100.0
    p.hueso('rayo', (0, DY, DZ), 'raiz', brilla=True)
    p.caja('rayo', [-5, DY - L0, DZ - 5], [10, L0, 10], lambda f, x, y, w, h: luz if (x + y) % 3 else oro)
    p.hueso('rayo_centro', (0, DY, DZ), 'rayo', brilla=True)
    p.caja('rayo_centro', [-2.4, DY - L0 - 0.4, DZ - 2.4], [4.8, L0 + 0.4, 4.8], liso(blanco))
    # donde toca: un estallido que corre con él
    p.hueso('toque', (0, 0, 0), 'raiz', brilla=True)
    for k in range(8):
        ang = k * 45
        largo = 16 if k % 2 == 0 else 10
        p.caja('toque', [-1.6, 0.3, -largo], [3.2, 2.6, largo], liso(blanco if k % 2 == 0 else luz), [0, ang, 0], [0, 0.3, 0])
    for k in range(6):
        ang = math.radians(k * 60 + 30)
        pico(p, 'toque', math.cos(ang) * 8, 0, math.sin(ang) * 8, 4, 10 + (k % 3) * 5, rojo, brasa, luz)
    # el surco de brasas
    N = 9
    import random
    r = random.Random(13)
    for k in range(N):
        z = -(D0 + (D1 - D0) * (k + 0.5) / N) * 16
        h = 'surco%d' % k
        p.hueso(h, (0, 0, z), 'raiz')
        for j in range(5):
            w, l = r.uniform(5, 11), r.uniform(8, 14)
            p.caja(h, [r.uniform(-9, 9 - w), 0.05 + j * 0.05, z + r.uniform(-12, 12 - l)], [w, 0.35, l], liso(quemado if j % 2 else (46, 34, 28)))
        hb = 'brasa%d' % k
        p.hueso(hb, (0, 0, z), h, brilla=True)
        for j in range(6):
            p.caja(hb, [r.uniform(-8, 8), 0.3, z + r.uniform(-11, 11)], [1.5, 0.6, 1.5], liso(brasa if j % 2 else luz))
        t = T0 + (T1 - T0) * (k + 0.5) / N
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t: ([0.4, 1, 0.4], 'step'), t + 0.1: ([1, 1, 1], SALE), 3.1: [1, 1, 1], 3.5: ([0.2, 1, 0.2], CAE), 3.52: ([0, 0, 0], 'step')})
        p.a.scale(hb, {t: [1, 3, 1], t + 0.4: ([1, 1, 1], SUAVE), t + 0.8: ([1, 2.2, 1], SUAVE), 3.0: ([1, 0.6, 1], SUAVE)})
    a = p.a
    # sube a su espalda y abre las alas; al final se pone
    a.pos('disco', {0: [0, -96, 0], 0.6: ([0, 0, 0], SALE), 2.7: [0, 0, 0], 3.55: ([0, -110, 0], CAE)})
    a.scale('disco', {0: [0.3, 0.3, 0.3], 0.6: ([1, 1, 1], REBOTE), 0.8: ([1.12, 1.12, 1.12], SUAVE), T0: [1, 1, 1], 2.7: [1, 1, 1], 3.55: ([0.3, 0.3, 0.3], CAE), 3.57: ([0, 0, 0], 'step')})
    a.rot('corona', {0: [0, 0, 0], T0: ([0, 0, 200], CAE), T1: ([0, 0, 200 + 760], LINEAL), 3.6: ([0, 0, 200 + 760 + 180], SALE)})
    a.scale('corona', {0: [0.5, 0.5, 1], 0.6: [1, 1, 1], T0 - 0.05: ([1.25, 1.25, 1], SUAVE), T0 + 0.1: [1.1, 1.1, 1], T1: [1.1, 1.1, 1], 2.9: ([0.7, 0.7, 1], SUAVE)})
    a.scale('nucleo', {0: [1, 1, 1], T0 - 0.2: [1, 1, 1], T0: ([1.3, 1.3, 1], SALE), T1: [1.25, 1.25, 1], 2.8: ([0.8, 0.8, 1], SUAVE)})
    for sx, ala in ((1, 'ala_d'), (-1, 'ala_i')):
        a.rot(ala, {0: [0, 0, 80 * sx], 0.3: [0, 0, 80 * sx], 0.8: ([0, 0, -12 * sx], REBOTE), 1.3: ([0, 0, 4 * sx], SUAVE), 1.9: ([0, 0, -8 * sx], SUAVE), 2.6: ([0, 0, 2 * sx], SUAVE),
                    3.3: ([0, 0, 80 * sx], CAE)})
    # el barrido: en cada punto, el ángulo y el largo exactos para tocar el suelo a d bloques
    rot, esc, toque = {0: [0, 0, 0]}, {0: ([0, 0, 0], 'step')}, {0: [0, 0, -D0 * 16]}
    for i in range(9):
        u = i / 8.0
        t = T0 + (T1 - T0) * u
        d = (D0 + (D1 - D0) * u) * 16 + DZ
        ang, largo = math.degrees(math.atan2(d, DY)), math.hypot(d, DY)
        rot[t] = ([ANG_RA * ang, 0, 0], LINEAL)
        g = 0.3 if i == 0 else 1.0
        esc[t] = ([g, largo / L0, g], 'step' if i == 0 else LINEAL)
        toque[t] = ([0, 0, -(D0 + (D1 - D0) * u) * 16], LINEAL)
    esc[T1 + 0.18] = ([0.05, math.hypot(D1 * 16 + DZ, DY) / L0, 0.05], CAE)
    esc[T1 + 0.2] = ([0, 0, 0], 'step')
    rot[0.0] = [ANG_RA * math.degrees(math.atan2(D0 * 16 + DZ, DY)), 0, 0]
    a.rot('rayo', rot)
    a.scale('rayo', esc)
    a.pos('toque', toque)
    a.scale('toque', {0: ([0, 0, 0], 'step'), T0: ([0.6, 1, 0.6], 'step'), T0 + 0.1: [1.3, 1.4, 1.3], T0 + 0.3: [0.9, 0.8, 0.9], T0 + 0.5: [1.25, 1.3, 1.25], T0 + 0.7: [0.9, 0.9, 0.9],
                      T0 + 0.9: [1.3, 1.4, 1.3], T0 + 1.1: [0.95, 0.8, 0.95], T0 + 1.3: [1.25, 1.3, 1.25], T1: [1, 1, 1], T1 + 0.2: ([0, 0, 0], CAE)})
    a.rot('toque', {T0: [0, 0, 0], T1 + 0.2: ([0, 500, 0], LINEAL)})
    return p


# hacia dónde inclina el rayo un giro en X positivo (se comprueba con el marcador del visor: -1 = hacia el frente)
ANG_RA = -1.0


# ============================================================================================== 10. Nivara: la ventisca
HIELO, HIELO2, HIELO3, NIEVE = (170, 222, 255), (116, 178, 240), (226, 244, 255), (250, 252, 255)


def nivara():
    """El viento se arremolina a su alrededor levantando nieve: cuatro aros de rachas que giran, anchos abajo (6 bloques a
    tamaño 1: es lo que alcanza) y cerrándose arriba, con trozos de hielo girando dentro (0-2.7 s); a los 2.6 s la escarcha
    corre por el suelo desde ella hasta el borde y brotan carámbanos de esa escarcha; después se derrite."""
    import random
    p = Poder('nivara', 3.9, 1024)
    r = random.Random(21)
    R = 96.0   # 6 bloques (Actos.ventisca: el modelo se pone a tamaño radio/6)
    C = 2.6    # se congela (Actos.VENTISCA_CONGELA)
    p.hueso('raiz')
    p.hueso('remolino', (0, 0, 0), 'raiz')
    AROS = ((R, 3, 7, 300, 0), (R * 0.93, 18, 4, -360, 5), (R * 0.82, 34, 4, 420, -6), (R * 0.68, 50, 3.5, -500, 7), (R * 0.5, 66, 3.5, 580, -5), (R * 0.3, 80, 3, -680, 4),
            (R * 0.34, 10, 3.5, 760, 8))
    for n, (rad, y, alto, vel, inc) in enumerate(AROS):
        h = 'viento%d' % n
        p.hueso(h, (0, y, 0), 'remolino', [inc, 0, inc * 0.6])
        cuantas = max(12, int(36 * rad / R))
        for k in range(cuantas):
            if k % 6 >= 4:
                continue   # huecos: rachas sueltas, no un aro cerrado
            ang = 360.0 / cuantas * k
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            ancho = 2 * math.pi * rad / cuantas + 0.5
            g = (3.0 if n == 0 else 1.8) + (k % 3) * 0.6
            p.caja(h, [ca * rad - g / 2, y + (k % 4) * 1.4, sa * rad - ancho / 2], [g, alto, ancho], liso(NIEVE if k % 2 else HIELO3), [0, -ang, 0], [ca * rad, y, sa * rad])
        # nieve y hielo que arrastra
        for k in range(max(4, 10 - n)):
            ang = r.uniform(0, 6.283)
            rr = rad * r.uniform(0.86, 1.05)
            x, z = math.cos(ang) * rr, math.sin(ang) * rr
            if k % 3 == 0:
                cristal_hielo(p, h, x, y + r.uniform(-2, 8), z, r.uniform(2.5, 4), r.uniform(7, 12), r.uniform(0, 90))
            else:
                t = r.uniform(3, 6)
                p.caja(h, [x - t / 2, y + r.uniform(-2, 9), z - t / 2], [t, t, t], liso(NIEVE if k % 2 else HIELO))
        p.a.rot(h, {0: [inc, 0, inc * 0.6], 3.2: ([inc, vel * 2.4, inc * 0.6], LINEAL)})
    # la escarcha: vetas finas que corren por el suelo desde ella hasta el borde
    for k in range(12):
        h = 'veta%d' % k
        p.hueso(h, (0, 0, 0), 'raiz', [0, k * 30 + r.uniform(-8, 8), 0])
        x, z = 0.0, -6.0
        tramos = 8
        for j in range(tramos):
            largo = (R - 8) / tramos
            nx = r.uniform(-5, 5) if j < tramos - 1 else 0.0
            g = 2.6 - j * 0.2
            p.caja(h, [min(x, nx) - g / 2, 0.06, z - largo], [abs(nx - x) + g, 0.4, g], liso(HIELO3))
            p.caja(h, [nx - g / 2, 0.06, z - largo], [g, 0.4, largo], liso(NIEVE if j % 2 else HIELO))
            if j % 2 == 1:
                # una ramita de escarcha a un lado
                s = 1 if (j // 2 + k) % 2 else -1
                p.caja(h, [nx if s > 0 else nx - 7, 0.06, z - largo * 0.6], [7, 0.35, 1.2], liso(HIELO3))
            x, z = nx, z - largo
        p.a.scale(h, {0: ([0, 0, 0], 'step'), C - 0.4: ([1, 1, 0.04], 'step'), C + 0.05: ([1, 1, 1], SALE), 3.4: [1, 1, 1], 3.85: ([0.4, 1, 1], CAE), 3.87: ([0, 0, 0], 'step')})
    # carámbanos que brotan de la escarcha
    for k in range(18):
        ang = r.uniform(0, 6.283)
        rad = R * math.sqrt(r.uniform(0.08, 0.95))
        h = 'caramb%d' % k
        x, z = math.cos(ang) * rad, math.sin(ang) * rad
        p.hueso(h, (x, 0, z), 'raiz', [r.uniform(-14, 14), 0, r.uniform(-14, 14)])
        cristal_hielo(p, h, x, 0, z, r.uniform(3, 5.5), r.uniform(9, 20), r.uniform(0, 90))
        t0 = C - 0.3 + rad / R * 0.35
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([0.6, 0, 0.6], 'step'), t0 + 0.12: ([1, 1.15, 1], SALE), t0 + 0.22: [1, 1, 1], 3.3: [1, 1, 1], 3.8: ([0.7, 0, 0.7], CAE),
                      3.82: ([0, 0, 0], 'step')})
    a = p.a
    a.scale('remolino', {0: [0.12, 0.3, 0.12], 0.8: ([1, 1, 1], SALE), 1.5: ([1.03, 1.06, 1.03], SUAVE), 2.2: ([1, 1, 1], SUAVE), C + 0.1: [1, 1, 1], 3.15: ([1.25, 1.5, 1.25], SALE),
                         3.17: ([0, 0, 0], 'step')})
    return p


def cristal_hielo(p, hueso, x, y, z, ancho, alto, giro):
    """Un carámbano: prisma de tres tramos que se afila."""
    yy = y
    for k, (a_, h_) in enumerate(((1.0, 0.5), (0.66, 0.3), (0.32, 0.2))):
        w, t = ancho * a_, alto * h_
        c1, c2 = (HIELO2, HIELO, HIELO3)[k], (HIELO, HIELO3, NIEVE)[k]
        p.caja(hueso, [x - w / 2, yy, z - w / 2], [w, t + 0.2, w], lambda f, xx, yv, ww, hh, c1=c1, c2=c2: mix(c2, c1, yv / max(1, hh - 1)), [0, giro, 0], [x, yy, z])
        yy += t


def nivara_hielo():
    """La prisión de hielo de un congelado: carámbanos gruesos que crecen del suelo a su alrededor dejándolo a la vista entre
    ellos (0-0.25 s), destellan, y a los 2.3 s se hacen añicos."""
    import random
    p = Poder('nivara_hielo', 2.8)
    r = random.Random(17)
    p.hueso('raiz')
    n = 0
    for k in range(9):
        ang = math.radians(k * 40 + r.uniform(-8, 8))
        rad = r.uniform(8.5, 11)
        x, z = math.cos(ang) * rad, math.sin(ang) * rad
        h = 'pared%d' % k
        # se inclinan un poco hacia dentro: lo encierran
        p.hueso(h, (x, 0, z), 'raiz', [-9 * math.sin(ang), 0, 9 * math.cos(ang)])
        cristal_hielo(p, h, x, 0, z, r.uniform(5, 7.5), (34, 22, 30, 18, 36, 24, 28, 20, 32)[k], r.uniform(0, 90))
        t0 = 0.02 * k
        p.a.scale(h, {0: [0.6, 0, 0.6], t0: [0.6, 0, 0.6], t0 + 0.14: ([1, 1.12, 1], SALE), t0 + 0.24: [1, 1, 1], 2.3: [1, 1, 1], 2.34: ([1.2, 0.7, 1.2], LINEAL),
                      2.37: ([0, 0, 0], 'step')})
    p.hueso('brillos', (0, 16, 0), 'raiz', brilla=True)
    for k in range(10):
        ang, y = r.uniform(0, 6.283), r.uniform(4, 30)
        p.caja('brillos', [math.cos(ang) * 11.5 - 0.6, y, math.sin(ang) * 11.5 - 0.6], [1.2, 1.2, 1.2], liso(NIEVE))
    p.a.scale('brillos', {0: [0, 0, 0], 0.25: [1, 1, 1], 0.6: [1.04, 1, 1.04], 1.0: [0, 0, 0], 1.3: [1, 1, 1], 1.7: [0, 0, 0], 2.0: [1.06, 1, 1.06], 2.3: [0, 0, 0]})
    for k in range(14):
        ang = math.radians(k * (360 / 14.0) + r.uniform(-10, 10))
        h = 'trozo%d' % k
        y0, rad0 = r.uniform(3, 30), r.uniform(7, 11)
        x, z = math.cos(ang) * rad0, math.sin(ang) * rad0
        t = r.uniform(2.5, 5)
        p.hueso(h, (x, y0, z), 'raiz')
        p.caja(h, [x - t / 2, y0 - t / 2, z - t / 2], [t, t * 1.4, t * 0.7], bisel((HIELO, HIELO2, HIELO3)[k % 3], 0.3))
        lejos, sube = r.uniform(12, 26), r.uniform(4, 16)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 2.34: ([1, 1, 1], 'step'), 2.6: [1, 1, 1], 2.78: [0, 0, 0]})
        p.a.pos(h, {2.34: [0, 0, 0], 2.52: ([math.cos(ang) * lejos * 0.6, sube, math.sin(ang) * lejos * 0.6], SALE),
                    2.76: ([math.cos(ang) * lejos, -y0, math.sin(ang) * lejos], CAE)})
        p.a.rot(h, {2.34: [0, 0, 0], 2.76: ([r.uniform(150, 400), r.uniform(-200, 200), r.uniform(100, 300)], LINEAL)})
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
def marco(p, hueso, x, y, z, ancho, alto, g, pintar, ang):
    """Una placa hueca (solo el marco) de pie en (x, y, z), mirando hacia fuera del centro: se ve a través de ella."""
    piv = [x, y, z]
    for (dy, h, dz, w) in ((0, 1.3, -ancho / 2, ancho), (alto - 1.3, 1.3, -ancho / 2, ancho), (0, alto, -ancho / 2, 1.3), (0, alto, ancho / 2 - 1.3, 1.3)):
        p.caja(hueso, [x - g / 2, y + dy, z + dz], [g, h, w], pintar, [0, -ang, 0], piv)


def atenea():
    """La égida (el gran escudo redondo de Atenea, con la gorgona) cae girando 2.5 bloques frente a ella y se clava (0.5 s); de
    ella se abre una cúpula de placas doradas huecas (se ve a través) hasta 5 bloques (0.5-0.9 s: Actos.EGIDA_RADIO), que gira
    despacio y late mientras protege, y a los 3.4 s se deshace."""
    p = Poder('atenea', 4.0, 1024)
    oro, oro2, bronce, bronce2, luz, blanco, verde = (236, 196, 84), (170, 124, 40), (176, 118, 60), (120, 76, 36), (255, 228, 130), (255, 252, 230), (120, 220, 150)
    R, T = 80.0, 0.5
    p.hueso('raiz')
    # el escudo, de pie; por las dos caras lleva el aro, el campo y la gorgona
    EZ, EY, ER = -40.0, 27.0, 26.0
    p.hueso('escudo', (0, 0, EZ), 'raiz')
    disco(p, 'escudo', 0, EY, EZ - 2, ER, 4, metal(oro, 0.3), 13)
    disco(p, 'escudo', 0, EY, EZ - 2.8, ER * 0.82, 5.6, lambda f, x, y, w, h: bronce2 if (x + y) % 9 == 0 else bronce, 11)
    disco(p, 'escudo', 0, EY, EZ - 3.4, ER * 0.5, 6.8, metal(oro2, 0.3), 7)
    p.hueso('gorgona', (0, EY, EZ), 'escudo', brilla=True)
    for cara in (EZ - 3.9, EZ + 3.3):
        for sx in (-1, 1):
            p.caja('gorgona', [sx * 5 - 2.5, EY + 2, cara], [5, 2.4, 0.6], liso(verde), [0, 0, sx * 16], [sx * 5, EY + 3, cara + 0.3])
            p.caja('gorgona', [sx * 5 - 0.8, EY + 2.6, cara - 0.1 if cara < EZ else cara + 0.1], [1.6, 1.8, 0.6], liso((20, 40, 30)))
        # la boca abierta con dos colmillos
        p.caja('gorgona', [-3.5, EY - 8, cara], [7, 3, 0.6], liso((20, 40, 30)))
        for sx in (-1, 1):
            p.caja('gorgona', [sx * 2.4 - 0.6, EY - 8, cara - 0.1 if cara < EZ else cara + 0.1], [1.2, 2.4, 0.6], liso(blanco))
        # las serpientes del pelo
        for k in range(7):
            ang = math.radians(20 + k * 23.3)
            x, y = math.cos(ang) * 10, EY + 4 + math.sin(ang) * 9
            p.caja('gorgona', [x - 1, y, cara], [2, 6, 0.6], liso(verde if k % 2 else luz), [0, 0, math.degrees(ang) - 90], [x, y, cara + 0.3])
    # la cúpula: cuatro aros de placas huecas, cada uno más cerrado, y la clave de arriba
    p.hueso('domo', (0, 0, 0), 'raiz', brilla=True)
    for n, (y, rad, cuantas, alto) in enumerate(((2, R, 20, 26), (30, R * 0.92, 18, 24), (56, R * 0.72, 14, 20), (78, R * 0.42, 8, 14))):
        for k in range(cuantas):
            ang = 360.0 / cuantas * k + n * 9
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            marco(p, 'domo', ca * rad, y, sa * rad, 2 * math.pi * rad / cuantas - 1.5, alto, 1.2, liso(luz if (k + n) % 2 else oro), ang)
    p.caja('domo', [-9, 92, -9], [18, 1.4, 18], liso(luz))
    p.caja('domo', [-5, 93, -5], [10, 2, 10], liso(blanco))
    # el golpe del escudo en el suelo
    p.hueso('golpe', (0, 0, EZ), 'raiz', brilla=True)
    for k in range(10):
        largo = 22 if k % 2 == 0 else 14
        p.caja('golpe', [-1.4, 0.2, EZ - largo], [2.8, 1.6, largo], liso(blanco if k % 2 == 0 else luz), [0, k * 36, 0], [0, 0.2, EZ])
    a = p.a
    # tras clavarse se deshace en la cúpula: de pie le taparía la vista a quien la invocó
    a.scale('escudo', {0: [0, 0, 0], 0.12: ([1, 1, 1], REBOTE), T: [1, 1, 1], T + 0.05: [1.25, 0.8, 1.25], T + 0.25: ([1, 1, 1], REBOTE), T + 0.45: [1.05, 1.05, 1.05],
                       T + 0.75: ([2.2, 2.2, 0], CAE), T + 0.77: ([0, 0, 0], 'step')})
    a.pos('escudo', {0: [0, 230, 0], 0.12: [0, 230, 0], T: ([0, 0, 0], CAE), T + 0.45: [0, 0, 0], T + 0.75: ([0, 30, 0], SALE)})
    a.rot('escudo', {0: [0, 720, 0], 0.12: [0, 720, 0], T: ([0, 0, 0], LINEAL), T + 0.3: ([-8, 0, 0], SUAVE), T + 0.75: [-8, 0, 0]})
    a.scale('gorgona', {0: [1, 1, 1], T: [1, 1, 1], T + 0.1: [1.3, 1.3, 1], 1.2: ([1, 1, 1], SUAVE), 2.0: ([1.2, 1.2, 1], SUAVE), 2.8: ([1, 1, 1], SUAVE)})
    a.scale('golpe', {0: ([0, 0, 0], 'step'), T: ([0.4, 1, 0.4], 'step'), T + 0.14: ([1.4, 1.6, 1.4], SALE), T + 0.3: ([1.8, 0.2, 1.8], LINEAL), T + 0.32: ([0, 0, 0], 'step')})
    # se abre a paso parejo (el mismo de Actos.egida: 8 ticks), late y se deshace
    a.scale('domo', {0: ([0, 0, 0], 'step'), T: ([0.05, 0.3, 0.05], 'step'), T + 0.4: ([1, 1, 1], LINEAL), 1.4: ([1.02, 1.03, 1.02], SUAVE), 1.9: ([1, 1, 1], SUAVE),
                     2.4: ([1.02, 1.03, 1.02], SUAVE), 2.9: ([1, 1, 1], SUAVE), 3.4: [1, 1, 1], 3.9: ([1.12, 0.05, 1.12], CAE), 3.92: ([0, 0, 0], 'step')})
    a.rot('domo', {T: [0, 0, 0], 4.0: ([0, 50, 0], LINEAL)})
    return p


# ============================================================================================== 12. Ares: el grito de guerra
ROJO, ROJO2, BRASA, FUEGO = (214, 40, 36), (120, 14, 18), (255, 120, 50), (255, 220, 120)


def ares():
    """Pisa (0.3 s: el suelo se raja en rojo y saltan llamaradas) y ruge (0.4 s): tres ondas rojas con púas corren hasta 8
    bloques (la primera llega a los 1.1 s, al paso de Actos.grito) y se apagan."""
    import random
    p = Poder('ares', 2.2, 1024)
    r = random.Random(23)
    R, T = 128.0, 0.4
    p.hueso('raiz')
    for k in range(8):
        h = 'raja%d' % k
        p.hueso(h, (0, 0, 0), 'raiz', [0, k * 45 + 9, 0], brilla=True)
        x, z = 0.0, -4.0
        for j in range(6):
            largo = 30 / 6
            nx = 0.0 if j == 5 else r.uniform(-3, 3)
            g = 3.4 - j * 0.35
            p.caja(h, [min(x, nx) - g / 2, 0.08, z - largo], [abs(nx - x) + g, 0.6, g], liso(ROJO))
            p.caja(h, [nx - g / 2, 0.08, z - largo], [g, 0.6, largo], liso(BRASA if j % 2 else ROJO))
            x, z = nx, z - largo
        p.a.scale(h, {0: ([0, 0, 0], 'step'), 0.3: ([1, 1, 0.05], 'step'), 0.42: ([1, 1, 1], LINEAL), 1.5: [1, 1, 1], 2.1: ([0, 0, 1], CAE), 2.12: ([0, 0, 0], 'step')})
    for k in range(6):
        ang = math.radians(k * 60 + 30)
        h = 'llama%d' % k
        x, z = math.cos(ang) * 26, math.sin(ang) * 26
        p.hueso(h, (x, 0, z), 'raiz', brilla=True)
        pico(p, h, x, 0, z, 7, 30 + (k % 3) * 8, ROJO, BRASA, FUEGO)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), T: ([0.7, 0, 0.7], 'step'), T + 0.14: ([1, 1.25, 1], SALE), T + 0.4: ([0.9, 0.9, 0.9], SUAVE), T + 0.7: ([1, 1.1, 1], SUAVE),
                      T + 1.1: ([0.4, 0, 0.4], CAE), T + 1.12: ([0, 0, 0], 'step')})
    for n in range(3):
        h = 'onda%d' % n
        p.hueso(h, (0, 0, 0), 'raiz', brilla=True)
        aro(p, h, R, 48, 2 * math.pi * R / 48 + 0.6, 3.5 - n * 0.6, 3.2 - n * 0.6, liso((ROJO, BRASA, ROJO)[n]), 0.3)
        for k in range(16):
            ang = math.radians(k * 22.5 + n * 7)
            x, z = math.cos(ang) * (R + 2), math.sin(ang) * (R + 2)
            p.caja(h, [x - 2, 0.3, z - 2], [4, 8 - n * 2, 4], liso(FUEGO if k % 2 else BRASA), [0, -math.degrees(ang), 0], [x, 0.3, z])
        d, tope = n * 0.14, (1.0, 0.8, 0.6)[n]
        p.a.scale(h, {0: ([0, 0, 0], 'step'), T + d: ([0.04, 1, 0.04], 'step'), T + d + 0.7: ([tope, 1, tope], LINEAL), T + d + 0.95: ([tope * 1.06, 0.1, tope * 1.06], LINEAL),
                      T + d + 0.97: ([0, 0, 0], 'step')})
    return p


def arma_espada(p, h, x, y, z, largo):
    acero, filo, oro, cuero = (168, 176, 190), (255, 150, 90), (226, 184, 82), (96, 60, 38)
    p.caja(h, [x - 2, y, z - 0.7], [4, largo, 1.4], metal(acero, 0.3))
    p.caja(h, [x - 1, y + largo, z - 0.6], [2, 3, 1.2], liso(acero))
    p.caja(h, [x - 5, y - 2, z - 1.2], [10, 2, 2.4], metal(oro, 0.3))
    p.caja(h, [x - 1, y - 9, z - 1], [2, 7, 2], bisel(cuero, 0.3))
    p.caja(h, [x - 1.6, y - 11.4, z - 1.6], [3.2, 2.6, 3.2], metal(oro, 0.3))
    p.hueso(h + '_filo', (x, y, z), h, brilla=True)
    for sx in (-1, 1):
        p.caja(h + '_filo', [x + sx * 2 - 0.3, y + 1, z - 0.8], [0.6, largo - 1, 1.6], liso(filo))


def ares_armas():
    """Van pegadas a él: cuatro armas al rojo (dos espadas, un hacha y una lanza) salen de él ("aparecer"), giran a su alrededor
    a 2.2 bloques mientras dura la furia ("ciclo") y se desvanecen ("irse"). Cortan a quien esté a su alcance (Actos.ARMAS_RADIO)."""
    p = Poder('ares_armas', 0.5)
    acero, filo, madera = (168, 176, 190), (255, 150, 90), (104, 66, 40)
    X = 30.0   # x G (1.45) = 2.7 bloques: lo que cortan (Actos.ARMAS_RADIO)
    p.hueso('raiz')
    p.hueso('orbita', (0, 16, 0), 'raiz')
    nombres = []
    for k, tipo in enumerate(('espada', 'hacha', 'espada', 'lanza')):
        g, h = 'giro%d' % k, 'arma%d' % k
        p.hueso(g, (0, 16, 0), 'orbita', [0, k * 90, 0])
        p.hueso(h, (X, 16, 0), g)
        if tipo == 'espada':
            arma_espada(p, h, X, 8, 0, 26)
        elif tipo == 'hacha':
            p.caja(h, [X - 1, -4, -1], [2, 34, 2], bisel(madera, 0.3))
            p.caja(h, [X - 1.2, 20, -9], [2.4, 12, 8], metal(acero, 0.3))
            p.caja(h, [X - 1.2, 22, 1], [2.4, 8, 5], metal(acero, 0.3))
            p.hueso(h + '_filo', (X, 26, -9), h, brilla=True)
            p.caja(h + '_filo', [X - 1.4, 19, -9.8], [2.8, 14, 0.9], liso(filo))
        else:
            p.caja(h, [X - 0.9, -10, -0.9], [1.8, 40, 1.8], bisel(madera, 0.3))
            p.caja(h, [X - 2.2, 28, -2.2], [4.4, 2, 4.4], metal((226, 184, 82), 0.3))
            p.hueso(h + '_filo', (X, 30, 0), h, brilla=True)
            pico(p, h + '_filo', X, 30, 0, 4.4, 12, filo, filo, (255, 240, 200))
        nombres.append(h)
    ciclo, irse = p.clip('ciclo', 1.6, loop=True), p.clip('irse', 0.5)
    G = 1.0
    p.a.scale('orbita', {0: [0, 0, 0], 0.3: ([1.45, 1.15, 1.45], REBOTE), 0.5: [1.45, 1.15, 1.45]})
    p.a.rot('orbita', {0: [0, -200, 0], 0.5: ([0, 0, 0], SALE)})
    ciclo.rot('orbita', {0: [0, 0, 0], 1.6: ([0, 360, 0], LINEAL)})
    ciclo.pos('orbita', {0: [0, -6, 0], 0.8: ([0, -3, 0], SUAVE), 1.6: ([0, -6, 0], SUAVE)})
    ciclo.scale('orbita', [1.45, 1.15, 1.45])
    p.a.pos('orbita', {0: [0, 0, 0], 0.5: ([0, -6, 0], SALE)})
    irse.pos('orbita', [0, -6, 0])
    irse.scale('orbita', {0: [1.45, 1.15, 1.45], 0.45: ([0, 0, 0], CAE), 0.5: [0, 0, 0]})
    irse.rot('orbita', {0: [0, 0, 0], 0.5: ([0, 160, 0], CAE)})
    for k, h in enumerate(nombres):
        for an in (p.a, ciclo, irse):
            an.scale(h, [G, G, G])
        # cada arma gira sobre sí misma y se inclina hacia fuera, apuntando
        p.a.rot(h, [0, 0, -24])
        ciclo.rot(h, {0: [0, 0, -24], 0.8: ([0, 180, -30], LINEAL), 1.6: ([0, 360, -24], LINEAL)})
        irse.rot(h, [0, 0, -24])
    return p


# ============================================================================================== 13. Hermes: el impulso
def hermes():
    """Van pegadas a él: las alas de sus sandalias. Dos alitas blancas y doradas en cada tobillo brotan ("aparecer"), baten
    rapidísimo mientras dura la prisa ("ciclo") y se pliegan ("irse")."""
    p = Poder('hermes', 0.2)
    blanco, crema, oro = (250, 250, 244), (226, 220, 200), (240, 200, 90)

    def pluma_h(c2):
        return lambda f, x, y, w, h: mix(blanco, c2, (x / max(1, w - 1)) ** 1.4)
    p.hueso('raiz')
    alas = []
    for sx in (-1, 1):
        h = 'ala%s' % ('d' if sx < 0 else 'i')
        p.hueso(h, (sx * 3.2, 3.5, 1.5), 'raiz')
        for k, (largo, y, c2) in enumerate(((11, 4.6, oro), (9, 3.2, crema), (7, 1.9, oro), (5, 0.8, crema))):
            x0 = sx * 3.2 if sx > 0 else -3.2 - largo
            p.caja(h, [x0, y, 1.2 + k * 0.25], [largo, 1.5, 0.7], pluma_h(c2) if sx > 0 else (lambda f, x, yy, w, hh, c2=c2: mix(c2, blanco, (x / max(1, w - 1)) ** 0.7)))
        p.caja(h, [sx * 3.2 - 0.8, 0.6, 0.9], [1.6, 5.6, 1.4], metal(oro, 0.3))
        alas.append((h, sx))
    ciclo, irse = p.clip('ciclo', 0.3, loop=True), p.clip('irse', 0.4)
    G = 1.7
    for h, sx in alas:
        # (giro en Y: positivo x lado = hacia atrás) baten de atrás hacia delante y arriba
        p.a.scale(h, {0: [0, 0, 0], 0.16: ([G, G, G], REBOTE), 0.2: [G, G, G]})
        p.a.rot(h, {0: [0, 60 * sx, 0], 0.2: ([0, 30 * sx, 30 * sx], SALE)})
        ciclo.scale(h, [G, G, G])
        ciclo.rot(h, {0: [0, 30 * sx, 30 * sx], 0.15: ([0, 62 * sx, -8 * sx], SUAVE), 0.3: ([0, 30 * sx, 30 * sx], SUAVE)})
        irse.scale(h, {0: [G, G, G], 0.38: ([0, 0, 0], CAE), 0.4: [0, 0, 0]})
        irse.rot(h, {0: [0, 30 * sx, 30 * sx], 0.4: ([0, 70 * sx, 0], SUAVE)})
    return p


def hermes_estela():
    """Se queda donde arrancó, mirando hacia donde salió: tres aros de viento dorado a 2, 5 y 8 bloques que revientan cuando él
    los cruza, y rayas de velocidad que se estiran y se adelgazan."""
    import random
    p = Poder('hermes_estela', 1.3)
    r = random.Random(4)
    oro, luz, blanco = (240, 200, 90), (255, 236, 150), (255, 255, 240)
    p.hueso('raiz')
    for n, (z, t0) in enumerate(((-32, 0.03), (-80, 0.12), (-128, 0.22))):
        h = 'aro%d' % n
        p.hueso(h, (0, 16, z), 'raiz', brilla=True)
        for k in range(16):
            ang = math.radians(k * 22.5)
            x, y = math.cos(ang) * 13, 16 + math.sin(ang) * 13
            p.caja(h, [x - 2.4, y - 1, z - 0.7], [4.8, 2, 1.4], liso(luz if k % 2 else oro), [0, 0, math.degrees(ang) + 90], [x, y, z])
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([0.3, 0.3, 1], 'step'), t0 + 0.14: ([1.7, 1.7, 1], SALE), t0 + 0.55: ([2.6, 2.6, 1], SUAVE), t0 + 0.9: ([3.0, 3.0, 0], LINEAL),
                      t0 + 0.92: ([0, 0, 0], 'step')})
        p.a.rot(h, {t0: [0, 0, 0], t0 + 0.9: ([0, 0, 120 * (1 if n % 2 else -1)], SALE)})
    for k in range(12):
        ang = r.uniform(0, 6.283)
        rad = r.uniform(4, 14)
        h = 'raya%d' % k
        x, y = math.cos(ang) * rad, 16 + math.sin(ang) * rad
        z0 = r.uniform(-4, -40)
        p.hueso(h, (x, y, z0), 'raiz', brilla=True)
        largo = r.uniform(50, 100)
        p.caja(h, [x - 0.6, y - 0.6, z0 - largo], [1.2, 1.2, largo], liso(blanco if k % 3 == 0 else luz))
        t0 = r.uniform(0.0, 0.12)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([1, 1, 0.05], 'step'), t0 + 0.12: ([1, 1, 1], SALE), t0 + 0.5: ([0.5, 0.5, 1.1], SUAVE), t0 + 0.8: ([0, 0, 1.2], CAE)})
    return p


# ============================================================================================== 14. Loki: el trueque
VERDE, VERDE2, VERDE_LUZ, ORO_L = (60, 200, 110), (20, 110, 60), (170, 255, 190), (236, 196, 84)


def loki():
    """En cada uno de los dos sitios: un aro de runas verdes gira en el suelo y tres cintas de ilusión suben en espiral (0-0.45 s);
    al cambiar (0.45 s: Actos.TRUEQUE_CAMBIA) todo revienta en esquirlas verdes."""
    import random
    p = Poder('loki', 2.0)
    r = random.Random(31)
    T = 0.45
    p.hueso('raiz')
    p.hueso('aro', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aro', 18, 20, 2 * math.pi * 18 / 20 + 0.4, 0.5, 1.6, liso(VERDE_LUZ), 0.1)
    aro(p, 'aro', 12, 14, 2 * math.pi * 12 / 14 * 0.5, 0.5, 1.0, liso(VERDE), 0.1)
    for k in range(6):
        ang = math.radians(k * 60 + 30)
        x, z = math.cos(ang) * 15, math.sin(ang) * 15
        w, largo = ((0.8, 3), (2.2, 0.8), (1.5, 1.5))[k % 3]
        p.caja('aro', [x - w / 2, 0.1, z - largo / 2], [w, 0.5, largo], liso(ORO_L), [0, -math.degrees(ang) + 90, 0], [x, 0.1, z])
    for n in range(3):
        h = 'cinta%d' % n
        p.hueso(h, (0, 0, 0), 'raiz', [0, n * 120, 0], brilla=True)
        for j in range(14):
            ang = math.radians(j * 34)
            rad = 13 - j * 0.3
            x, z, y = math.cos(ang) * rad, math.sin(ang) * rad, 2 + j * 2.9
            p.caja(h, [x - 1.6, y, z - 0.5], [3.2, 2.4, 1.0], liso((VERDE, VERDE_LUZ, ORO_L)[(j + n) % 3]), [0, -math.degrees(ang) + 90, 0], [x, y, z])
        p.a.scale(h, {0: [1, 0, 1], 0.05: [1, 0, 1], T - 0.05: ([1, 1, 1], SALE), T + 0.12: ([2.4, 1.15, 2.4], SALE), T + 0.3: ([3.0, 0.2, 3.0], LINEAL), T + 0.32: ([0, 0, 0], 'step')})
        p.a.rot(h, {0: [0, n * 120, 0], T: ([0, n * 120 + 400, 0], CAE), T + 0.3: ([0, n * 120 + 520, 0], SALE)})
    for k in range(12):
        ang = math.radians(k * 30 + r.uniform(-10, 10))
        h = 'esquirla%d' % k
        y0 = r.uniform(6, 30)
        t = r.uniform(2, 4)
        p.hueso(h, (0, y0, 0), 'raiz', brilla=(k % 2 == 0))
        p.caja(h, [-t / 2, y0 - t, -t * 0.35], [t, t * 2, t * 0.7], bisel((VERDE, VERDE2, VERDE_LUZ)[k % 3], 0.3), [0, 0, 45], [0, y0, 0])
        lejos, sube = r.uniform(22, 44), r.uniform(4, 22)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), T: ([1, 1, 1], 'step'), T + 0.4: [1, 1, 1], T + 0.62: [0, 0, 0]})
        p.a.pos(h, {T: [0, 0, 0], T + 0.25: ([math.cos(ang) * lejos * 0.7, sube, math.sin(ang) * lejos * 0.7], SALE),
                    T + 0.6: ([math.cos(ang) * lejos, sube - 14, math.sin(ang) * lejos], CAE)})
        p.a.rot(h, {T: [0, 0, 0], T + 0.6: ([r.uniform(200, 500), r.uniform(-200, 200), 200], LINEAL)})
    a = p.a
    a.scale('aro', {0: [0, 0, 0], 0.15: ([1, 1, 1], REBOTE), T - 0.02: [1, 1, 1], T + 0.1: ([1.9, 1, 1.9], SALE), 1.0: ([1.5, 1, 1.5], SUAVE), 1.5: ([0, 0, 0], CAE)})
    a.rot('aro', {0: [0, 0, 0], T: ([0, 300, 0], CAE), 1.5: ([0, 520, 0], SALE)})
    return p


def loki_mascara():
    """La máscara de Loki (yelmo dorado de cuernos largos, cara verde con la sonrisa encendida) aparece de golpe sobre el burlado,
    se sacude de risa un segundo y medio y se deshace girando. Lleva la cara por los dos lados."""
    p = Poder('loki_mascara', 2.2)
    oro, oro2, negro = ORO_L, (160, 116, 36), (16, 30, 22)
    CY = 56.0
    p.hueso('raiz')
    p.hueso('cara', (0, CY, 0), 'raiz')
    p.caja('cara', [-9, CY - 10, -5], [18, 20, 10], lambda f, x, y, w, h: VERDE2 if (x + y * 2) % 7 == 0 else VERDE)
    p.caja('cara', [-10, CY + 6, -6], [20, 7, 12], metal(oro, 0.3))
    p.caja('cara', [-1.5, CY - 4, -6.4], [3, 12, 12.8], metal(oro, 0.3))
    p.caja('cara', [-6, CY - 13, -4], [12, 4, 8], lambda f, x, y, w, h: VERDE2)
    for sx in (-1, 1):
        # los cuernos: tres tramos que se curvan hacia arriba y hacia fuera
        p.caja('cara', [sx * 9 - 2.5, CY + 9, -2.5], [5, 10, 5], metal(oro, 0.3), [0, 0, -sx * 24], [sx * 9, CY + 9, 0])
        p.caja('cara', [sx * 15 - 2, CY + 17, -2], [4, 12, 4], metal(oro, 0.3), [0, 0, -sx * 8], [sx * 15, CY + 17, 0])
        p.caja('cara', [sx * 16.5 - 1.3, CY + 28, -1.3], [2.6, 10, 2.6], metal(oro2, 0.3), [0, 0, sx * 10], [sx * 16.5, CY + 28, 0])
    p.hueso('risa', (0, CY, 0), 'cara', brilla=True)
    for z in (-5.5, 4.9):
        for sx in (-1, 1):
            # ojos rasgados y la sonrisa que sube a los lados
            p.caja('risa', [sx * 5 - 2.5, CY + 1, z], [5, 2.2, 0.6], liso(VERDE_LUZ), [0, 0, sx * 14], [sx * 5, CY + 2, z + 0.3])
            p.caja('risa', [sx * 6 - 1.2, CY - 5, z], [2.4, 2.4, 0.6], liso(VERDE_LUZ))
        p.caja('risa', [-5, CY - 7, z], [10, 2, 0.6], liso(VERDE_LUZ))
        for k in range(4):
            p.caja('risa', [-4.4 + k * 2.5, CY - 7.2, z - 0.1 if z < 0 else z + 0.1], [0.7, 2.4, 0.6], liso(negro))
    a = p.a
    G = 1.7
    a.scale('cara', {0: [0, 0, 0], 0.16: ([G, G, G], REBOTE), 1.6: [G, G, G], 2.1: ([0, 0, 0], CAE)})
    risa = {0: [0, 0, 0]}
    t, k = 0.2, 0
    while t < 1.55:
        risa[round(t, 3)] = [(-6 if k % 2 else 5), 0, (8 if k % 2 else -8)]
        t += 0.075
        k += 1
    risa[1.6] = [0, 0, 0]
    risa[2.1] = ([0, 540, 0], CAE)
    a.rot('cara', risa)
    sube = {0: [0, -10, 0], 0.16: ([0, 0, 0], SALE)}
    t, k = 0.2, 0
    while t < 1.55:
        sube[round(t, 3)] = [0, 3 if k % 2 else -2, 0]
        t += 0.15
        k += 1
    sube[2.1] = ([0, 18, 0], SALE)
    a.pos('cara', sube)
    a.scale('risa', {0: [1, 1, 1], 0.2: [1, 1, 1], 0.5: ([1.2, 1.3, 1], SUAVE), 0.8: ([1, 1, 1], SUAVE), 1.1: ([1.2, 1.3, 1], SUAVE), 1.4: ([1, 1, 1], SUAVE)})
    return p


# ============================================================================================== 15. Hela: la cosecha
def hela():
    """Un aro pálido marca hasta dónde llega (5 bloques a tamaño 1). La guadaña de Hela sale del suelo apuntando al frente
    (0-0.4 s) y da una vuelta completa a su alrededor (0.4-1.1 s: del frente hacia su derecha; el mismo giro de Actos.cosecha)
    dejando su estela; sigue un poco más y se deshace."""
    p = Poder('hela', 2.0, 1024)
    hueso_c, hueso2, acero, acero2, luz, blanco = (214, 206, 184), (150, 142, 120), (70, 80, 92), (36, 42, 52), (140, 240, 216), (236, 255, 250)
    R, T0, T1 = 80.0, 0.4, 1.1
    p.hueso('raiz')
    p.hueso('marca', (0, 0, 0), 'raiz', brilla=True)
    for k in range(40):
        if k % 4 == 3:
            continue
        ang = 9.0 * k
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        p.caja('marca', [ca * R - 0.8, 0.1, sa * R - 5.5], [1.6, 0.5, 11], liso(luz), [0, -ang, 0], [ca * R, 0.1, sa * R])
    p.hueso('guadana', (0, 0, 0), 'raiz')
    # el mango: del centro hacia el frente (-z), a la altura del pecho
    Y = 20.0
    p.caja('guadana', [-1.5, Y - 1.5, -R + 4], [3, 3, R - 24], lambda f, x, y, w, h: hueso2 if (y // 4 if f in ('top', 'bottom') else x // 4) % 2 else hueso_c)
    p.caja('guadana', [-2.5, Y - 2.5, -R + 2], [5, 5, 5], metal(acero, 0.3))
    # la hoja: sale de la punta hacia su derecha (-x: hacia donde gira) y se curva hacia dentro
    p.hueso('filo', (0, Y, -R), 'guadana', brilla=True)
    tramos = ((0, 0, 19, 16), (-18, 4, 18, 14), (-35, 11, 16, 11), (-49, 21, 14, 8), (-59, 33, 11, 5))
    for k, (x, dz, w, alto) in enumerate(tramos):
        ang = (0, 14, 28, 44, 60)[k]
        piv = [x, Y, -R + 4 + dz]
        p.caja('guadana', [x - w, Y - alto / 2, -R + 3 + dz], [w + 1, alto, 2], metal(acero if k % 2 == 0 else acero2, 0.35), [0, ang, 0], piv)
        p.caja('filo', [x - w, Y - alto / 2 - 0.6, -R + 2.4 + dz], [w + 1, 1.4, 1.2], liso(luz if k % 2 else blanco), [0, ang, 0], piv)
    # la estela: el arco que deja la hoja detrás (del lado contrario a donde va)
    p.hueso('estela', (0, 0, 0), 'guadana', brilla=True)
    for k in range(12):
        ang = math.radians(-90 + 6 + k * 6.5)   # desde el frente (-z) hacia su izquierda (+x): por donde ya pasó
        x, z = math.cos(ang) * (R - 3), math.sin(ang) * (R - 3)
        g = 3.2 - k * 0.24
        p.caja('estela', [x - 0.6, Y - g / 2, z - 4.8], [1.2, g, 9.6], liso(blanco if k < 3 else luz), [0, -math.degrees(ang), 0], [x, Y, z])
    a = p.a
    a.scale('marca', {0: [0.3, 1, 0.3], 0.3: ([1, 1, 1], SALE), 1.2: [1, 1, 1], 1.7: ([1.08, 1, 1.08], SUAVE), 1.72: ([0, 0, 0], 'step')})
    a.rot('marca', {0: [0, 0, 0], 2.0: ([0, -60, 0], LINEAL)})
    a.pos('guadana', {0: [0, -44, 0], 0.3: ([0, 0, 0], REBOTE), 2.0: [0, 0, 0]})
    a.scale('guadana', {0: [0.4, 0.4, 0.4], 0.3: ([1, 1, 1], REBOTE), 1.35: [1, 1, 1], 1.7: ([0, 0, 0], CAE)})
    # toma vuelo hacia atrás, da la vuelta entera a paso parejo y sigue frenando
    a.rot('guadana', {0: [0, -10, 0], 0.3: ([0, -34, 0], SUAVE), T0: ([0, 0, 0], CAE), T1: ([0, 360, 0], LINEAL), 1.7: ([0, 440, 0], SALE)})
    a.scale('estela', {0: ([0, 0, 0], 'step'), T0: ([1, 0.2, 1], 'step'), T0 + 0.12: ([1, 1.6, 1], SALE), T1: [1, 1.3, 1], 1.4: ([1, 0, 1], CAE), 1.42: ([0, 0, 0], 'step')})
    a.scale('filo', {0: [1, 1, 1], T0: [1, 1.6, 1], T1: [1, 1.6, 1], 1.4: [1, 1, 1]})
    return p


# ============================================================================================== 16. Morvek: las esporas
def morvek():
    """Un hongo colosal revienta el suelo (0-0.3 s), se hincha latiendo cuatro veces (0.3, 0.55, 0.75 y 0.9 s) y REVIENTA a los
    1.05 s: el sombrero se deshace y la nube de esporas se abre hasta 5 bloques en 0.35 s (el mismo paso que Actos.esporas); un
    corro de hongos brota en el borde y la nube queda flotando hasta que todo se marchita (3.2 s)."""
    import random
    p = Poder('morvek', 3.2, 1024)
    r = random.Random(11)
    rojo, rojo2, crema, tallo, luz, luz2 = (188, 44, 70), (120, 22, 52), (240, 230, 206), (216, 202, 174), (255, 150, 220), (190, 255, 170)
    R, T = 80.0, 1.05

    def sombrero(face, x, y, w, h):
        if face == 'bottom':
            return mix(crema, tallo, 0.5) if (x + y) % 2 else rojo2
        return crema if (x * 3 + y * 5) % 11 == 0 else (rojo2 if (x + y * 2) % 7 == 0 else rojo)
    p.hueso('raiz')
    p.hueso('tallo', (0, 0, 0), 'raiz')
    p.caja('tallo', [-6, 0, -6], [12, 24, 12], punta(tallo, crema))
    p.caja('tallo', [-8, 0, -8], [16, 5, 16], bisel(tallo, 0.3))
    p.caja('tallo', [-8, 15, -8], [16, 3, 16], bisel(crema, 0.2))
    p.hueso('sombrero', (0, 24, 0), 'tallo')
    for w, h, y in ((50, 7, 24), (42, 7, 31), (30, 6, 38), (16, 4, 44)):
        p.caja('sombrero', [-w / 2, y, -w / 2], [w, h, w], sombrero)
    p.hueso('poros', (0, 24, 0), 'sombrero', brilla=True)
    for k in range(10):
        ang = math.radians(36 * k)
        p.caja('poros', [math.cos(ang) * 22 - 2, 31.2, math.sin(ang) * 22 - 2], [4, 0.8, 4], liso(luz))
    for k in range(5):
        ang = math.radians(72 * k + 20)
        p.caja('poros', [math.cos(ang) * 12 - 1.5, 44.2, math.sin(ang) * 12 - 1.5], [3, 0.8, 3], liso(luz2))
    # la onda: el borde de la nube corriendo por el suelo
    p.hueso('onda', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'onda', R, 40, 9, 1.6, 2.2, liso(luz), 0.2)
    aro(p, 'onda', R - 4, 20, 6, 3.2, 1.6, liso(luz2), 0.2, 9)
    # la nube: esporas sueltas, casi todas por debajo de los ojos
    for capa in range(3):
        h = p.hueso('nube%d' % capa, (0, 0, 0), 'raiz', brilla=True)
        for k in range(46):
            ang, rad = r.uniform(0, 6.283), R * math.sqrt(r.uniform(0.03, 0.97))
            t = r.choice((1.6, 2.0, 2.4, 3.0))
            y = r.uniform(3, 20) if r.random() < 0.8 else r.uniform(20, 44)
            p.caja(h, [math.cos(ang) * rad - t / 2, y, math.sin(ang) * rad - t / 2], [t, t, t], liso(r.choice((luz, luz, luz2, crema))))
        # bocanadas: grumos de polvo rosa y verde a ras de suelo (sin brillo: con brillo se ven blancos)
        hb = p.hueso('boca%d' % capa, (0, 0, 0), h)
        for k in range(9):
            ang, rad = math.radians(40 * k + capa * 13), R * (0.3 + 0.07 * ((k * 5 + capa * 2) % 9))
            for dx, dy, dz, t in ((0, 1, 0, 4.4), (3.4, 3, 1.6, 3.4), (-2.6, 4, 2.6, 3), (1, 6, -2.6, 2.4)):
                p.caja(hb, [math.cos(ang) * rad + dx - t / 2, dy, math.sin(ang) * rad + dz - t / 2], [t, t, t],
                       bisel(((236, 120, 196), (204, 84, 150), (150, 214, 130))[(k + capa) % 3], 0.3))
    # el corro de hongos del borde
    for k in range(12):
        ang = math.radians(30 * k + 8)
        x, z, alto, ancho = math.cos(ang) * (R - 3), math.sin(ang) * (R - 3), r.uniform(7, 13), r.uniform(8, 12)
        h = p.hueso('corro%d' % k, (x, 0, z), 'raiz', [r.uniform(-10, 10), 0, r.uniform(-10, 10)])
        p.caja(h, [x - 1.5, 0, z - 1.5], [3, alto, 3], punta(tallo, crema))
        p.caja(h, [x - ancho / 2, alto, z - ancho / 2], [ancho, 3, ancho], sombrero)
        p.caja(h, [x - ancho * 0.3, alto + 3, z - ancho * 0.3], [ancho * 0.6, 2, ancho * 0.6], sombrero)
        t0 = T + 0.3 + 0.02 * (k * 5 % 12)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([0.3, 0, 0.3], 'step'), t0 + 0.25: ([1, 1, 1], REBOTE), 2.75: [1, 1, 1], 3.1: ([0.5, 0, 0.5], CAE), 3.12: ([0, 0, 0], 'step')})
    a = p.a
    a.scale('tallo', {0: [0.4, 0, 0.4], 0.3: ([1, 1, 1], REBOTE), T: [1.05, 1.08, 1.05], T + 0.12: ([0.8, 0.62, 0.8], SALE), 2.6: [0.8, 0.6, 0.8], 3.1: ([0.3, 0, 0.3], CAE), 3.12: ([0, 0, 0], 'step')})
    a.rot('tallo', {0: [0, 0, 0], T: [0, 0, 0], T + 0.12: ([0, 0, 7], SALE), 2.6: [0, 0, 11], 3.1: [0, 0, 20]})
    # se hincha a golpes: cada latido lo deja más gordo que el anterior
    a.scale('sombrero', {0: [0.6, 0.6, 0.6], 0.3: [0.8, 0.8, 0.8], 0.36: ([1.0, 1.05, 1.0], SALE), 0.5: ([0.92, 0.9, 0.92], SUAVE),
                         0.61: ([1.18, 1.2, 1.18], SALE), 0.72: ([1.08, 1.05, 1.08], SUAVE), 0.81: ([1.36, 1.38, 1.36], SALE), 0.88: ([1.26, 1.22, 1.26], SUAVE),
                         0.96: ([1.56, 1.6, 1.56], SALE), T - 0.02: ([1.5, 1.46, 1.5], SUAVE), T + 0.06: ([2.1, 0.5, 2.1], SALE), T + 0.07: ([0, 0, 0], 'step')})
    a.pos('sombrero', {0: [0, 0, 0], 0.3: [0, 0, 0], 0.36: [0, 1, 0], 0.5: [0, 0, 0], 0.61: [0, 1.5, 0], 0.72: [0, 0, 0], 0.81: [0, 2, 0], 0.88: [0, 0, 0], 0.96: [0, 3, 0], T: [0, 0, 0]})
    a.scale('poros', {0: [1, 1, 1], 0.36: ([1.12, 1, 1.12], 'step'), 0.5: [1, 1, 1], 0.61: ([1.16, 1, 1.16], 'step'), 0.72: [1, 1, 1], 0.81: ([1.2, 1, 1.2], 'step'), 0.88: [1, 1, 1],
                      0.96: ([1.24, 1, 1.24], 'step'), T: [1.1, 1, 1.1]})
    # al reventar, ocho trozos del sombrero salen volando y caen
    for k in range(8):
        ang = math.radians(45 * k + 10)
        ca, sa = math.cos(ang), math.sin(ang)
        h = p.hueso('trozo%d' % k, (ca * 14, 36, sa * 14), 'raiz')
        g = 7 + (k % 3) * 2
        p.caja(h, [ca * 14 - g / 2, 34, sa * 14 - g / 2], [g, 4, g], sombrero)
        lejos = 38 + (k * 7 % 5) * 7
        a.scale(h, {0: ([0, 0, 0], 'step'), T + 0.04: ([1, 1, 1], 'step'), T + 0.62: [1, 1, 1], T + 0.66: ([0, 0, 0], 'step')})
        a.pos(h, {0: [0, 0, 0], T + 0.04: [0, 0, 0], T + 0.3: ([ca * lejos * 0.6, 20, sa * lejos * 0.6], SALE), T + 0.64: ([ca * lejos, -34, sa * lejos], CAE)})
        a.rot(h, {0: [0, 0, 0], T: [0, 0, 0], T + 0.64: ([200 * sa, 90, -200 * ca], LINEAL)})
    a.scale('onda', {0: ([0, 0, 0], 'step'), T: ([0.08, 1, 0.08], 'step'), T + 0.35: ([1, 1, 1], LINEAL), 2.5: [1, 0.6, 1], 2.9: ([1.03, 0, 1.03], CAE), 2.92: ([0, 0, 0], 'step')})
    a.rot('onda', {0: [0, 0, 0], 3.2: ([0, 40, 0], LINEAL)})
    for capa in range(3):
        h, s = 'nube%d' % capa, (1, -1, 1)[capa]
        a.scale(h, {0: ([0, 0, 0], 'step'), T: ([0.08, 0.3, 0.08], 'step'), T + 0.35: ([1, 1.25, 1], LINEAL), 1.9: ([1, 1, 1], SUAVE), 2.5 + capa * 0.12: [1, 1, 1],
                    2.9 + capa * 0.1: ([1.04, 0.4, 1.04], CAE), 2.92 + capa * 0.1: ([0, 0, 0], 'step')})
        a.rot(h, {0: [0, 0, 0], T: [0, 0, 0], 3.2: ([0, s * (22 + capa * 14), 0], SALE)})
        a.pos(h, {0: [0, 0, 0], T + 0.35: [0, 0, 0], 2.0: ([0, 3 + capa * 2.5, 0], SUAVE), 3.2: ([0, capa * 2.0, 0], SUAVE)})
    return p


def morvek_brote():
    """Tres hongos que le crecen a los pies al envenenado: brotan ("aparecer"), laten mientras dura el veneno ("ciclo") y se
    marchitan ("irse")."""
    p = Poder('morvek_brote', 0.35, 128)
    rojo, crema, tallo, luz = (188, 44, 70), (240, 230, 206), (216, 202, 174), (255, 150, 220)

    def sombrero(face, x, y, w, h):
        return crema if (x * 3 + y * 5) % 7 == 0 and face != 'bottom' else rojo
    ciclo, irse = p.clip('ciclo', 1.0, loop=True), p.clip('irse', 0.4)
    p.hueso('raiz')
    for k, (x, z, alto, ancho, inc) in enumerate(((-6, 2, 9, 8, -12), (5, -4, 12, 9, 9), (3, 6, 6, 6, 14))):
        h = p.hueso('h%d' % k, (x, 0, z), 'raiz', [inc * 0.5, 0, inc])
        p.caja(h, [x - 1.2, 0, z - 1.2], [2.4, alto, 2.4], punta(tallo, crema))
        p.caja(h, [x - ancho / 2, alto, z - ancho / 2], [ancho, 2.4, ancho], sombrero)
        p.caja(h, [x - ancho * 0.3, alto + 2.4, z - ancho * 0.3], [ancho * 0.6, 1.8, ancho * 0.6], sombrero)
        hl = p.hueso('l%d' % k, (x, alto, z), h, brilla=True)
        p.caja(hl, [x - 1, alto + 4.3, z - 1], [2, 0.6, 2], liso(luz))
        t0 = 0.05 * k
        p.a.scale(h, {0: [0.3, 0, 0.3], t0: [0.3, 0, 0.3], t0 + 0.22: ([1, 1, 1], REBOTE), 0.35: [1, 1, 1]})
        ciclo.scale(h, {0: [1, 1, 1], 0.3 + 0.1 * k: ([1.12, 0.9, 1.12], SUAVE), 0.6 + 0.1 * k: ([0.96, 1.08, 0.96], SUAVE), 1.0: ([1, 1, 1], SUAVE)})
        irse.scale(h, {0: [1, 1, 1], 0.35: ([0.4, 0, 0.4], CAE), 0.4: ([0, 0, 0], 'step')})
        irse.rot(h, {0: [0, 0, 0], 0.35: ([0, 0, inc * 2], CAE)})
    return p


# ============================================================================================== 17. Zumbra: el enjambre
def zumbra():
    """Una nube de avispas gigantes de 3.5 bloques de radio (lo que pica: Actos.ENJAMBRE_RADIO) con tres reinas. Sale apretada y se
    abre mientras vuela ("aparecer"), se arremolina a tres ritmos mientras pica ("ciclo") y se dispersa hacia arriba ("irse"). El
    modelo va centrado a un bloque del suelo; el aro punteado del suelo marca hasta dónde pica."""
    import random
    p = Poder('zumbra', 0.5, 512)
    r = random.Random(5)
    ambar, negro, ala_c, luz, rojo = (240, 176, 40), (26, 22, 20), (226, 240, 244), (255, 230, 120), (255, 90, 60)

    def rayada(face, x, y, w, h):
        return ambar if ((x if face in ('top', 'bottom') else x if face in ('east', 'west', 'left', 'right') else y) // 2) % 2 else negro
    ciclo, irse = p.clip('ciclo', 2.0, loop=True), p.clip('irse', 0.5)
    p.hueso('raiz')
    p.hueso('nube', (0, 16, 0), 'raiz')

    def avispa(h, x, y, z, ang, g):
        """Una avispa en (x, y, z) mirando a lo largo de su órbita."""
        rot, piv = [0, -ang, 0], [x, y, z]
        p.caja(h, [x - g * 0.5, y - g * 0.5, z - g * 1.6], [g, g, g * 0.9], liso(negro), rot, piv)
        p.caja(h, [x - g * 0.6, y - g * 0.6, z - g * 0.7], [g * 1.2, g * 1.2, g * 2.0], rayada, rot, piv)
        p.caja(h, [x - g * 0.2, y - g * 0.2, z + g * 1.3], [g * 0.4, g * 0.4, g * 0.9], liso(negro), rot, piv)
        return rot, piv
    # tres órbitas inclinadas, cada una a su ritmo y en su sentido
    orbitas = ((0, 14, 1, 10), (16, -10, -2, 9), (-12, -16, 3, 8), (10, 8, -4, 8))
    for o, (ix, iz, vueltas, n) in enumerate(orbitas):
        eje = p.hueso('eje%d' % o, (0, 16, 0), 'nube', [ix, 0, iz])
        h = p.hueso('orb%d' % o, (0, 16, 0), eje)
        al = p.hueso('alas%d' % o, (0, 16, 0), h)
        for k in range(n):
            ang = 360.0 / n * k + r.uniform(-10, 10)
            rad, y, g = (r.uniform(20, 50) if o < 3 else r.uniform(8, 20)), 16 + r.uniform(-10, 20), r.uniform(2.6, 3.6)
            x, z = math.cos(math.radians(ang)) * rad, math.sin(math.radians(ang)) * rad
            rot, piv = avispa(h, x, y, z, ang, g)
            p.caja(al, [x - g * 1.7, y + g * 0.6, z - g * 0.3], [g * 3.4, 0.4, g * 1.1], lambda f, xx, yy, ww, hh: (150, 180, 196) if xx % 3 == 0 else (206, 226, 236), rot, piv)
        s = 1 if vueltas > 0 else -1
        p.a.rot(h, {0: [0, 0, 0], 0.5: ([0, -s * 200, 0], SALE)})
        ciclo.rot(h, {0: [0, -s * 200, 0], 2.0: ([0, -s * 200 - 360 * vueltas, 0], LINEAL)})
        irse.rot(h, {0: [0, -s * 200, 0], 0.5: ([0, -s * 200 - 150 * s, 0], SALE)})
        # el zumbido: las alas tiemblan (se ven dobles)
        tiembla = {round(t * 0.05, 3): ([1, 1, 1] if t % 2 else [1.25, 1, 0.7]) for t in range(41)}
        ciclo.scale(al, tiembla)
        p.a.scale(al, {k: v for k, v in tiembla.items() if k <= 0.5})
        irse.scale(al, {k: v for k, v in tiembla.items() if k <= 0.5})
        ciclo.pos(h, {0: [0, 0, 0], 0.5: ([0, 2.5 - o * 1.2, 0], SUAVE), 1.0: ([0, 0, 0], SUAVE), 1.5: ([0, -2.5 + o * 1.2, 0], SUAVE), 2.0: ([0, 0, 0], SUAVE)})
    # las reinas: tres avispas enormes en la órbita de fuera
    p.hueso('reinas', (0, 16, 0), 'nube')
    for k in range(3):
        ang = 120 * k
        x, z, y = math.cos(math.radians(ang)) * 46, math.sin(math.radians(ang)) * 46, 20 + k * 7
        q = p.hueso('reina%d' % k, (x, y, z), 'reinas', [0, -ang, 0])
        p.caja(q, [x - 3.5, y - 3, z - 11], [7, 6.5, 7], bisel(negro, 0.3))
        p.caja(q, [x - 4.5, y - 4, z - 4], [9, 8.5, 15], rayada)
        p.caja(q, [x - 2.4, y - 2, z + 11], [4.8, 4.4, 5], rayada)
        p.caja(q, [x - 0.7, y - 0.6, z + 16], [1.4, 1.4, 6], liso(negro))
        oj = p.hueso(q + '_ojos', (x, y, z - 11), q, brilla=True)
        for sx in (-1, 1):
            p.caja(oj, [x + sx * 2.3 - 1.4, y - 0.4, z - 11.6], [2.8, 2.8, 1.2], liso(rojo))
            al = p.hueso(q + '_ala' + ('d' if sx < 0 else 'i'), (x + sx * 4, y + 4.5, z - 1), q)
            p.caja(al, [x + sx * 4 if sx > 0 else x - 4 - 16, y + 4.5, z - 5], [16, 0.6, 8], lambda f, xx, yy, ww, hh: (150, 180, 196) if xx % 4 == 0 else (206, 226, 236))
            bate = {round(t * 0.05, 3): [0, 0, sx * (34 if t % 2 else -26)] for t in range(41)}
            ciclo.rot(al, bate)
            p.a.rot(al, {k2: v for k2, v in bate.items() if k2 <= 0.5})
            irse.rot(al, {k2: v for k2, v in bate.items() if k2 <= 0.5})
    p.a.rot('reinas', {0: [0, 0, 0], 0.5: ([0, 160, 0], SALE)})
    ciclo.rot('reinas', {0: [0, 160, 0], 2.0: ([0, 160 + 720, 0], LINEAL)})
    irse.rot('reinas', {0: [0, 160, 0], 0.5: ([0, 300, 0], SALE)})
    # hasta dónde pica: un aro punteado en el suelo
    p.hueso('marca', (0, 0, 0), 'raiz', brilla=True)
    for k in range(28):
        if k % 2:
            continue
        ang = 360.0 / 28 * k
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        p.caja('marca', [ca * 56 - 0.8, 0.15, sa * 56 - 4], [1.6, 0.5, 8], liso(luz), [0, -ang, 0], [ca * 56, 0.15, sa * 56])
    p.a.scale('marca', {0: ([0, 0, 0], 'step'), 0.5: [0, 0, 0]})
    ciclo.scale('marca', {0: [0.5, 1, 0.5], 0.25: ([1, 1, 1], SALE), 2.0: [1, 1, 1]})
    ciclo.rot('marca', {0: [0, 0, 0], 2.0: ([0, 90 / 7 * 2, 0], LINEAL)})
    irse.scale('marca', {0: [1, 1, 1], 0.3: ([1.1, 0, 1.1], CAE), 0.32: ([0, 0, 0], 'step')})
    # sale apretada (cabe por delante de quien la lanza) y se abre en el vuelo
    p.a.scale('nube', {0: [0.12, 0.12, 0.12], 0.5: ([1, 1, 1], SALE)})
    ciclo.scale('nube', {0: [1, 1, 1], 0.5: ([0.9, 1.06, 0.9], SUAVE), 1.0: ([1.04, 0.96, 1.04], SUAVE), 1.5: ([0.9, 1.06, 0.9], SUAVE), 2.0: ([1, 1, 1], SUAVE)})
    irse.scale('nube', {0: [1, 1, 1], 0.2: ([1.5, 1.3, 1.5], SALE), 0.48: ([2.2, 0.2, 2.2], CAE), 0.5: ([0, 0, 0], 'step')})
    irse.pos('nube', {0: [0, 0, 0], 0.5: ([0, 60, 0], CAE)})
    return p


# ============================================================================================== 18. Oor: los tentáculos
def _tentaculo(p, nombre, padre, x, z, tramos, lomo, ventosa, cara):
    """Una cadena de tramos (grosor, largo) que sube desde (x, 0, z); 'cara' = hacia dónde miran las ventosas (dx, dz). Devuelve los huesos."""
    huesos, y = [], 0.0
    for j, (g, largo) in enumerate(tramos):
        h = p.hueso('%s_%d' % (nombre, j), (x, y, z), padre)
        p.caja(h, [x - g / 2, y, z - g / 2], [g, largo + 0.5, g], lomo)
        for v in range(3):
            t = max(1.4, g * 0.32)
            p.caja(h, [x + cara[0] * g / 2 - t / 2, y + largo * (0.15 + v * 0.3), z + cara[1] * g / 2 - t / 2], [t, t, t], liso(ventosa))
        huesos.append(h)
        padre, y = h, y + largo
    return huesos


def oor():
    """Un pozo negro se abre bajo la víctima (2.2 bloques de radio: lo que agarra) y cinco tentáculos suben a su alrededor; a los
    0.45 s se cierran sobre ella y la aprietan; a los 0.75 s dan el tirón hacia Oor (+z: el modelo mira desde él hacia la presa) y
    se hunden. El pozo se cierra al final."""
    p = Poder('oor', 2.2, 1024)
    piel, piel2, ventosa, cian, violeta, negro = (24, 26, 52), (46, 44, 100), (156, 146, 214), (96, 240, 255), (178, 128, 255), (6, 6, 16)
    AGARRA, TIRA = 0.45, 0.75

    def lomo(face, x, y, w, h):
        return piel2 if (x * 7 + y * 3) % 9 == 0 else piel
    p.hueso('raiz')
    # el pozo: un disco negro con el borde encendido
    p.hueso('pozo', (0, 0, 0), 'raiz')
    for k in range(9):
        zz = -32 + k * 7.1
        medio = math.sqrt(max(0, 35.5 ** 2 - (zz + 3.55) ** 2))
        p.caja('pozo', [-medio, 0.12, zz], [medio * 2, 0.5, 7.2], liso(negro))
    p.hueso('borde', (0, 0, 0), 'pozo', brilla=True)
    aro(p, 'borde', 35.5, 24, 7, 0.9, 1.8, liso(violeta), 0.15)
    aro(p, 'borde', 26, 12, 5, 0.8, 1.2, liso(cian), 0.2, 15)
    tramos = ((9, 16), (7.5, 15), (6, 13), (4.6, 11), (3.2, 9))
    for k in range(5):
        ang = math.radians(72 * k + 18)
        ca, sa = math.cos(ang), math.sin(ang)
        x, z = ca * 27, sa * 27
        hs = _tentaculo(p, 't%d' % k, 'raiz', x, z, tramos, lomo, ventosa, (-ca, -sa))
        hl = p.hueso('t%d_luz' % k, (x, 64, z), hs[-1], brilla=True)
        p.caja(hl, [x - 2, 58, z - 2], [4, 6.6, 4], liso(cian if k % 2 else violeta))
        t0 = 0.05 + 0.03 * k
        for j, h in enumerate(hs):
            c1 = (6, 16, 30, 44, 54)[j]     # cerrado sobre la presa
            c0 = (-8, -6, 4, 12, 16)[j]     # abierto, al subir
            tz = (18, 26, 26, 20, 14)[j]    # el tirón: todos hacia +z (X negativo inclina hacia +z lo que está de pie)
            dentro, abre = [c1 * sa, 0, -c1 * ca], [c0 * sa, 0, -c0 * ca]
            aprieta = [c1 * 1.15 * sa, 0, -c1 * 1.15 * ca]
            p.a.rot(h, {0: abre, t0 + 0.22: abre, AGARRA: (dentro, CAE), AGARRA + 0.1: (aprieta, SALE), AGARRA + 0.2: (dentro, SUAVE), TIRA - 0.04: (aprieta, SUAVE),
                        TIRA + 0.14: ([c1 * 0.4 * sa - tz, 0, -c1 * 0.4 * ca], SALE), 1.2: [c1 * 0.3 * sa - tz * 0.8, 0, -c1 * 0.3 * ca]})
        p.a.pos(hs[0], {0: [0, -70, 0], t0: [0, -70, 0], t0 + 0.24: ([0, 0, 0], REBOTE), TIRA + 0.1: [0, 0, 0], 1.25: ([0, -74, 0], CAE)})
        p.a.scale(hs[0], {0: [1, 1, 1], 1.25: [1, 1, 1], 1.27: ([0, 0, 0], 'step')})
    a = p.a
    a.scale('pozo', {0: [0, 1, 0], 0.22: ([1, 1, 1], REBOTE), 1.3: [1, 1, 1], 1.9: ([0.6, 1, 0.6], SUAVE), 2.15: ([0, 1, 0], CAE), 2.17: ([0, 0, 0], 'step')})
    a.rot('borde', {0: [0, 0, 0], 2.2: ([0, -200, 0], LINEAL)})
    a.scale('borde', {0: [1, 1, 1], AGARRA: [1, 1, 1], AGARRA + 0.05: ([1, 5, 1], 'step'), AGARRA + 0.25: [1, 1, 1], TIRA: ([1, 6, 1], 'step'), TIRA + 0.3: [1, 1, 1]})
    return p


def oor_golpe():
    """El pozo de los pies de Oor: se abre delante de él (0-0.25 s), un tentáculo grueso de 3.5 bloques sube echándose hacia atrás
    (0.1-0.5 s) y cae de golpe hacia él a los 0.6 s (el tick en que Actos aplasta), con un aro que corre hasta 2.6 bloques."""
    p = Poder('oor_golpe', 1.7, 1024)
    piel, piel2, ventosa, cian, violeta, negro = (24, 26, 52), (46, 44, 100), (156, 146, 214), (96, 240, 255), (178, 128, 255), (6, 6, 16)
    GOLPE, Z0 = 0.6, -46.0

    def lomo(face, x, y, w, h):
        return piel2 if (x * 7 + y * 3) % 9 == 0 else piel
    p.hueso('raiz')
    p.hueso('pozo', (0, 0, Z0), 'raiz')
    for k in range(7):
        zz = Z0 - 21 + k * 6
        medio = math.sqrt(max(0, 22.0 ** 2 - (zz + 3 - Z0) ** 2))
        p.caja('pozo', [-medio, 0.12, zz], [medio * 2, 0.5, 6.1], liso(negro))
    p.hueso('borde', (0, 0, Z0), 'pozo', brilla=True)
    aro(p, 'borde', 22, 18, 6, 0.9, 1.6, liso(violeta), 0.15, 0, Z0)
    tramos = ((15, 13), (13, 12), (11, 11), (9, 10), (6.5, 10))
    hs = _tentaculo(p, 'brazo', 'raiz', 0, Z0, tramos, lomo, ventosa, (0, 1))
    hl = p.hueso('brazo_luz', (0, 56, Z0), hs[-1], brilla=True)
    p.caja(hl, [-3.6, 49, Z0 - 3.6], [7.2, 7.4, 7.2], liso(cian))
    # el aro del golpe, centrado donde cae (el origen)
    p.hueso('choque', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'choque', 41.6, 30, 7, 1.4, 2.0, liso(cian), 0.2)
    aro(p, 'choque', 36, 15, 6, 2.6, 1.4, liso(violeta), 0.2, 12)
    a = p.a
    for j, h in enumerate(hs):
        atras = (10, 12, 12, 10, 8)[j]      # tomando vuelo (X positivo: hacia -z)
        cae = (-58, -18, -8, -4, -2)[j]     # caída hacia +z: casi todo en la base, para que quede tendido en el suelo
        lado = (0, 9, -12, 14, -16)[j]
        a.rot(h, {0: [0, 0, lado], 0.2: [0, 0, lado], 0.34: ([atras * 0.5, 0, -lado], SUAVE), 0.48: ([atras, 0, lado * 0.5], SALE), GOLPE: ([cae, 0, 0], CAE), GOLPE + 0.08: ([cae * 0.9, 0, 0], SALE), GOLPE + 0.18: ([cae, 0, 0], CAE),
                  1.1: [cae, 0, 0], 1.4: ([cae * 0.6, 0, 0], SUAVE)})
    a.pos(hs[0], {0: [0, -62, 0], 0.1: [0, -62, 0], 0.4: ([0, 0, 0], REBOTE), 1.1: [0, 0, 0], 1.5: ([0, -66, 14], CAE)})
    a.scale(hs[0], {0: [1, 1, 1], 1.5: [1, 1, 1], 1.52: ([0, 0, 0], 'step')})
    a.scale('pozo', {0: [0, 1, 0], 0.22: ([1, 1, 1], REBOTE), 1.4: [1, 1, 1], 1.65: ([0, 1, 0], CAE), 1.67: ([0, 0, 0], 'step')})
    a.rot('borde', {0: [0, 0, 0], 1.7: ([0, -160, 0], LINEAL)})
    a.scale('choque', {0: ([0, 0, 0], 'step'), GOLPE: ([0.15, 1, 0.15], 'step'), GOLPE + 0.25: ([1, 1, 1], SALE), GOLPE + 0.6: ([1.06, 0.3, 1.06], LINEAL), GOLPE + 0.62: ([0, 0, 0], 'step')})
    return p


# ============================================================================================== 19. Resonna: el alarido
def resonna():
    """Toma aire: ocho esquirlas de cristal se alzan a su alrededor y unos aros se recogen hacia ella (0-0.5 s). Grita tres veces
    (0.5, 0.9 y 1.3 s) y cada grito es un aro de barras de sonido que corre hasta 7 bloques en 0.4 s (lo que tarda en Actos.alarido);
    el primero revienta las esquirlas hacia fuera y agrieta el suelo."""
    import random
    p = Poder('resonna', 2.5, 1024)
    r = random.Random(4)
    plata, verde, luz, blanco = (224, 230, 240), (36, 176, 190), (176, 250, 255), (245, 255, 255)
    R, GRITOS, CORRE = 112.0, (0.5, 0.9, 1.3), 0.4

    def cristal_r(face, x, y, w, h):
        return blanco if (x + y) % 5 == 0 else mix(plata, verde, 0.2 + 0.6 * y / max(1, h - 1))
    p.hueso('raiz')
    # tomar aire: tres aros que se recogen hacia ella
    for k in range(3):
        h = p.hueso('aire%d' % k, (0, 0, 0), 'raiz', brilla=True)
        aro(p, h, 40, 16, 6, 0.7, 1.0, liso(luz if k % 2 else plata), 0.3 + k * 0.1, k * 8)
        t0 = 0.04 + 0.13 * k
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([1.3, 1, 1.3], 'step'), t0 + 0.28: ([0.12, 1, 0.12], CAE), t0 + 0.3: ([0, 0, 0], 'step')})
    # las esquirlas: se alzan temblando y el primer grito las revienta
    p.hueso('esquirlas', (0, 0, 0), 'raiz')
    for k in range(8):
        ang = 45.0 * k + 22
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        x, z, alto = ca * 26, sa * 26, r.uniform(9, 15)
        h = p.hueso('esq%d' % k, (x, 6, z), 'esquirlas', [r.uniform(-14, 14), ang, r.uniform(-14, 14)])
        p.caja(h, [x - 1.6, 6, z - 1.6], [3.2, alto * 0.6, 3.2], cristal_r)
        p.caja(h, [x - 1, 6 + alto * 0.6, z - 1], [2, alto * 0.4, 2], cristal_r)
        p.caja(h, [x - 1, 6 - alto * 0.25, z - 1], [2, alto * 0.25, 2], cristal_r)
        t0 = 0.03 * k
        p.a.pos(h, {0: [0, -22, 0], t0: [0, -22, 0], t0 + 0.2: ([0, 0, 0], REBOTE), 0.36: [0, 1, 0], 0.42: [0, -1, 0], 0.5: [0, 2, 0],
                    0.9: ([ca * 86, 4, sa * 86], SALE), 1.2: ([ca * 96, -4, sa * 96], CAE)})
        p.a.rot(h, {0: [0, 0, 0], 0.5: [0, 60, 0], 1.2: ([220 * (1 if k % 2 else -1), 300, 90], LINEAL)})
        p.a.scale(h, {0: [1, 1, 1], 0.5: [1, 1, 1], 0.9: [1, 1, 1], 1.2: ([0.2, 0.2, 0.2], CAE), 1.22: ([0, 0, 0], 'step')})
    # las grietas del suelo: del centro hacia fuera, quebradas
    p.hueso('grietas', (0, 0, 0), 'raiz', brilla=True)
    for k in range(7):
        ang = 360.0 / 7 * k + 12
        d, x, z = 6.0, 0.0, 0.0
        for j in range(5):
            largo = r.uniform(9, 14)
            a2 = ang + r.uniform(-28, 28)
            ca, sa = math.cos(math.radians(a2)), math.sin(math.radians(a2))
            g = 1.6 - j * 0.24
            x0, z0 = math.cos(math.radians(ang)) * d + x, math.sin(math.radians(ang)) * d + z
            p.caja('grietas', [x0, 0.12, z0 - g / 2], [largo, 0.45, g], liso(luz if j % 2 else blanco), [0, -a2, 0], [x0, 0.12, z0])
            x, z = x + ca * largo - math.cos(math.radians(ang)) * largo, z + sa * largo - math.sin(math.radians(ang)) * largo
            d += largo
    p.a.scale('grietas', {0: ([0, 0, 0], 'step'), GRITOS[0]: ([0.1, 1, 0.1], 'step'), GRITOS[0] + 0.14: ([1, 1, 1], SALE), 1.9: [1, 1, 1], 2.3: ([1, 0, 1], LINEAL), 2.32: ([0, 0, 0], 'step')})
    # los tres gritos: aros de barras de sonido (como la onda de una voz), cada uno más bajo que el anterior
    for n, t0 in enumerate(GRITOS):
        h = p.hueso('grito%d' % n, (0, 0, 0), 'raiz', brilla=True)
        N = 72
        for k in range(N):
            ang = 360.0 / N * k + n * 3.7
            ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
            onda = abs(math.sin(k * 0.9 + n)) * 0.6 + abs(math.sin(k * 2.3 + n * 2)) * 0.4
            alto = (3 + 11 * onda) * (1.0, 0.85, 0.7)[n]
            p.caja(h, [ca * R - 1.8, 0.2, sa * R - 3.6], [3.6, alto, 7.2], punta(verde, blanco if onda > 0.35 else luz), [0, -ang, 0], [ca * R, 0.2, sa * R])
        aro(p, h, R + 3, 36, 12, 0.6, 1.6, liso(luz), 0.15, 5)
        # nace pequeño (barras finas) y corre a paso parejo hasta el borde; ahí se apaga
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([0.06, 0.5, 0.06], 'step'), t0 + CORRE: ([1, 1.5, 1], LINEAL), t0 + CORRE + 0.22: ([1.05, 0, 1.05], SALE),
                      t0 + CORRE + 0.24: ([0, 0, 0], 'step')})
        p.a.rot(h, {0: [0, 0, 0], 2.5: ([0, (30, -40, 50)[n], 0], LINEAL)})
    return p


# ============================================================================================== 20. Aevum: el retorno
def _esfera_reloj(p, R, bronce, bronce2, crema, luz):
    """La carátula de un reloj acostada en el suelo: aro de bronce, doce horas (las cuatro grandes encendidas) y dos manecillas."""
    p.hueso('esfera', (0, 0, 0), 'raiz')
    aro(p, 'esfera', R, 36, R * 0.19, 1.2, 3.2, metal(bronce, 0.3), 0.15)
    aro(p, 'esfera', R - 4.4, 36, R * 0.17, 0.8, 1.2, metal(bronce2, 0.3), 0.15, 5)
    p.hueso('horas', (0, 0, 0), 'esfera', brilla=True)
    for k in range(12):
        ang = 30.0 * k
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        largo, g = (R * 0.2, 2.6) if k % 3 == 0 else (R * 0.11, 1.6)
        rad = R - 7 - largo / 2
        p.caja('horas', [ca * rad - largo / 2, 0.3, sa * rad - g / 2], [largo, 0.8, g], liso(luz if k % 3 == 0 else crema), [0, -ang, 0], [ca * rad, 0.3, sa * rad])
    p.hueso('minutero', (0, 0, 0), 'raiz', brilla=True)
    p.hueso('horario', (0, 0, 0), 'raiz', brilla=True)
    p.caja('minutero', [-1.6, 0.9, -R * 0.8], [3.2, 1.0, R * 0.86], liso(luz))
    p.caja('minutero', [-2.6, 0.9, -R * 0.9], [5.2, 0.9, R * 0.12], liso(luz))
    p.caja('horario', [-2.4, 1.5, -R * 0.5], [4.8, 1.0, R * 0.56], liso(crema))
    p.caja('horario', [-3.2, 1.5, -R * 0.58], [6.4, 0.9, R * 0.1], liso(crema))
    p.caja('esfera', [-3.5, 0.2, -3.5], [7, 2.6, 7], metal(bronce, 0.3))


def aevum():
    """Un reloj de 3.5 bloques de radio se abre a sus pies (0-0.2 s) y sus manecillas corren HACIA ATRÁS cada vez más rápido; a
    los 0.5 s (cuando vuelve: Actos.RETORNO_VUELVE) el reloj se cierra sobre sí mismo y queda una columna de luz que se apaga."""
    p = Poder('aevum', 1.5, 1024)
    bronce, bronce2, crema, luz = (204, 146, 72), (118, 78, 40), (244, 236, 212), (255, 196, 96)
    R, T = 56.0, 0.5
    p.hueso('raiz')
    _esfera_reloj(p, R, bronce, bronce2, crema, luz)
    p.hueso('columna', (0, 0, 0), 'raiz', brilla=True)
    for k in range(6):
        ang = 60.0 * k
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        p.caja('columna', [ca * 7 - 1.1, 0, sa * 7 - 1.1], [2.2, 46, 2.2], liso(luz if k % 2 else crema))
    a = p.a
    a.scale('esfera', {0: [0.2, 1, 0.2], 0.2: ([1, 1, 1], REBOTE), T: [1, 1, 1], T + 0.3: ([0.06, 1, 0.06], CAE), T + 0.32: ([0, 0, 0], 'step')})
    # hacia atrás: visto desde arriba, contra las agujas del reloj (Y negativo), acelerando
    a.rot('esfera', {0: [0, 0, 0], T: ([0, -50, 0], CAE), T + 0.3: ([0, -260, 0], LINEAL)})
    a.rot('minutero', {0: [0, 0, 0], 0.15: [0, 0, 0], T: ([0, -1080, 0], CAE), T + 0.3: ([0, -2000, 0], LINEAL)})
    a.rot('horario', {0: [0, 70, 0], 0.15: [0, 70, 0], T: ([0, 70 - 240, 0], CAE), T + 0.3: ([0, 70 - 420, 0], LINEAL)})
    for h in ('minutero', 'horario'):
        a.scale(h, {0: [0, 1, 0], 0.2: ([1, 1, 1], REBOTE), T: [1, 1, 1], T + 0.3: ([0, 1, 0], CAE), T + 0.32: ([0, 0, 0], 'step')})
    a.scale('columna', {0: ([0, 0, 0], 'step'), T - 0.04: ([1, 0, 1], 'step'), T + 0.1: ([1, 1.2, 1], SALE), T + 0.55: ([0.3, 2.2, 0.3], SUAVE), 1.4: ([0, 2.6, 0], CAE),
                        1.42: ([0, 0, 0], 'step')})
    a.rot('columna', {0: [0, 0, 0], 1.5: ([0, -500, 0], LINEAL)})
    return p


def aevum_eco():
    """Un eco en un sitio por donde pasó: un aro pequeño que se enciende, tres briznas de luz que suben y se apaga (1 s)."""
    p = Poder('aevum_eco', 1.0, 128)
    crema, luz = (244, 236, 212), (255, 196, 96)
    p.hueso('raiz')
    p.hueso('aro', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aro', 8, 12, 3.4, 0.6, 1.0, liso(luz), 0.15)
    p.caja('aro', [-0.6, 0.2, -5], [1.2, 0.6, 5.4], liso(crema))
    p.caja('aro', [-0.6, 0.2, -0.6], [4, 0.6, 1.2], liso(crema))
    p.hueso('briznas', (0, 0, 0), 'raiz', brilla=True)
    for k in range(3):
        ang = math.radians(120 * k + 40)
        p.caja('briznas', [math.cos(ang) * 4 - 0.5, 2 + k * 3, math.sin(ang) * 4 - 0.5], [1, 4, 1], liso(luz if k % 2 else crema))
    a = p.a
    a.scale('aro', {0: [0.2, 1, 0.2], 0.15: ([1.2, 1, 1.2], SALE), 0.6: ([1, 1, 1], SUAVE), 0.95: ([0, 1, 0], CAE), 0.97: ([0, 0, 0], 'step')})
    a.rot('aro', {0: [0, 0, 0], 1.0: ([0, -360, 0], LINEAL)})
    a.scale('briznas', {0: ([0, 0, 0], 'step'), 0.1: ([1, 0.2, 1], 'step'), 0.4: ([1, 1, 1], SALE), 0.9: ([0.2, 1.4, 0.2], CAE), 0.92: ([0, 0, 0], 'step')})
    a.pos('briznas', {0: [0, 0, 0], 0.1: [0, 0, 0], 0.9: ([0, 16, 0], SALE)})
    return p


def aevum_llegada():
    """Donde reaparece: el reloj se abre hasta 4 bloques (0-0.35 s: lo que frena, Actos.RETORNO_FRENA), sus manecillas corren hacia
    delante frenándose hasta quedar clavadas (el tiempo se detiene) y doce hitos de luz se alzan en las horas; luego todo se apaga."""
    p = Poder('aevum_llegada', 2.2, 1024)
    bronce, bronce2, crema, luz = (204, 146, 72), (118, 78, 40), (244, 236, 212), (255, 196, 96)
    R = 64.0
    p.hueso('raiz')
    _esfera_reloj(p, R, bronce, bronce2, crema, luz)
    p.hueso('hitos', (0, 0, 0), 'raiz', brilla=True)
    for k in range(12):
        ang = 30.0 * k
        ca, sa = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        alto = 12 if k % 3 == 0 else 7
        p.caja('hitos', [ca * R - 1, 1.2, sa * R - 1], [2, alto, 2], liso(luz if k % 3 == 0 else crema), [0, -ang, 0], [ca * R, 1.2, sa * R])
    a = p.a
    a.scale('esfera', {0: [0.05, 1, 0.05], 0.35: ([1, 1, 1], SALE), 1.8: [1, 1, 1], 2.15: ([1.06, 0, 1.06], CAE), 2.17: ([0, 0, 0], 'step')})
    a.rot('esfera', {0: [0, -90, 0], 0.35: ([0, 0, 0], SALE)})
    a.rot('minutero', {0: [0, 0, 0], 0.35: ([0, 540, 0], LINEAL), 1.0: ([0, 715, 0], SALE), 1.06: [0, 722, 0], 1.12: [0, 720, 0]})
    a.rot('horario', {0: [0, 200, 0], 0.35: ([0, 260, 0], LINEAL), 1.0: ([0, 300, 0], SALE)})
    for h in ('minutero', 'horario'):
        a.scale(h, {0: [0.05, 1, 0.05], 0.35: ([1, 1, 1], SALE), 1.8: [1, 1, 1], 2.1: ([0, 1, 0], CAE), 2.12: ([0, 0, 0], 'step')})
    a.scale('hitos', {0: ([0, 0, 0], 'step'), 0.33: ([1, 0, 1], 'step'), 0.5: ([1, 1.5, 1], REBOTE), 1.0: ([1, 1, 1], SUAVE), 1.7: [1, 1, 1], 2.1: ([1, 0, 1], CAE), 2.12: ([0, 0, 0], 'step')})
    return p


# ============================================================================================== 21. Ferrox: el gancho
HIERRO, HIERRO2, HIERRO3, COBRE, CHISPA = (150, 160, 172), (96, 104, 116), (58, 62, 72), (204, 122, 74), (255, 226, 150)


def ferrox_cadena():
    """Un tramo de cadena de un bloque (dos eslabones cruzados), centrado en la línea del gancho: aparece de golpe y tintinea."""
    p = Poder('ferrox_cadena', 0.1, 256)
    p.hueso('raiz')
    p.hueso('a', (0, 0, -4), 'raiz')
    p.hueso('b', (0, 0, 4), 'raiz')
    # eslabón acostado (delante) y eslabón de pie (detrás)
    for z0, z1 in ((-8.5, -7.1), (0.1, 1.5)):
        p.caja('a', [-2.6, -0.8, z0], [5.2, 1.6, 1.4], metal(HIERRO, 0.3))
    for x0 in (-2.6, 1.2):
        p.caja('a', [x0, -0.8, -8.5], [1.4, 1.6, 10], metal(HIERRO2, 0.3))
    for z0 in (-1.5, 7.1):
        p.caja('b', [-0.8, -2.6, z0], [1.6, 5.2, 1.4], metal(HIERRO, 0.3))
    for y0 in (-2.6, 1.2):
        p.caja('b', [-0.8, y0, -1.5], [1.6, 1.4, 10], metal(HIERRO2, 0.3))
    ciclo = p.clip('ciclo', 0.4, loop=True)
    p.a.scale('raiz', {0: [0.3, 0.3, 1], 0.1: ([1, 1, 1], REBOTE)})
    ciclo.scale('raiz', [1, 1, 1])
    ciclo.rot('a', {0: [0, 0, 8], 0.2: ([0, 0, -8], SUAVE), 0.4: ([0, 0, 8], SUAVE)})
    ciclo.rot('b', {0: [0, 0, -10], 0.2: ([0, 0, 10], SUAVE), 0.4: ([0, 0, -10], SUAVE)})
    ciclo.pos('raiz', {0: [0, 0.4, 0], 0.1: [0, -0.4, 0], 0.2: [0, 0.4, 0], 0.3: [0, -0.4, 0], 0.4: [0, 0.4, 0]})
    return p


def _garra(p):
    """La garra de Ferrox: palma de hierro con remaches de cobre y tres dedos de dos falanges que apuntan al frente (-z). Devuelve
    [(falange, punta)] para abrirlos y cerrarlos (X negativo = abre; X positivo = cierra)."""
    p.hueso('raiz')
    p.hueso('garra', (0, 0, 0), 'raiz')
    p.caja('garra', [-3.5, -3.5, -2], [7, 7, 6], metal(HIERRO2, 0.3))
    p.caja('garra', [-2.5, -2.5, 4], [5, 5, 5], metal(HIERRO3, 0.3))
    p.caja('garra', [-1.5, -1.5, 9], [3, 3, 7], metal(HIERRO, 0.3))
    for x, y in ((-3.9, -1), (2.9, -1), (-0.5, 2.9), (-0.5, -3.9)):
        p.caja('garra', [x, y, -0.5], [1, 1, 1] if abs(x) > 1 else [1, 1, 1], liso(COBRE))
    dedos = []
    for k, ang in enumerate((0, 120, 240)):
        d = p.hueso('dedo%d' % k, (0, 0, -2), 'garra', [0, 0, ang])
        f = p.hueso('f%d' % k, (0, 2.6, -2), d)
        p.caja(f, [-1.3, 1.5, -9.5], [2.6, 2.4, 8], metal(HIERRO, 0.3))
        p.caja(f, [-1.6, 1.2, -3], [3.2, 3, 2], liso(COBRE))
        q = p.hueso('p%d' % k, (0, 2.6, -9.5), f)
        p.caja(q, [-1, 1.7, -15.5], [2, 2, 6.4], metal(HIERRO2, 0.3))
        p.caja(q, [-0.6, 0.6, -17.5], [1.2, 2.2, 2.6], liso(CHISPA))
        dedos.append((f, q))
    return dedos


def ferrox_garra():
    """La garra en vuelo: abierta, girando sobre sí misma como un taladro."""
    p = Poder('ferrox_garra', 0.6, 256)
    for f, q in _garra(p):
        p.a.rot(f, [-34, 0, 0])
        p.a.rot(q, [16, 0, 0])
    p.a.rot('garra', {0: [0, 0, 0], 0.6: ([0, 0, 540], LINEAL)})
    p.a.scale('garra', {0: [0.5, 0.5, 0.5], 0.08: ([1.5, 1.5, 1.5], REBOTE), 0.6: [1.5, 1.5, 1.5]})
    return p


def ferrox_mordida():
    """La garra al llegar: muerde (se cierra en 0.1 s) con un estallido de chispas, aguanta el tirón temblando y al final se suelta."""
    p = Poder('ferrox_mordida', 1.2, 256)
    dedos = _garra(p)
    p.hueso('chispas', (0, 0, -8), 'raiz', brilla=True)
    for k in range(10):
        ang = math.radians(36 * k)
        ca, sa = math.cos(ang), math.sin(ang)
        p.caja('chispas', [ca * 7 - 0.5, sa * 7 - 0.5, -9 - (k % 3)], [1, 1, 4 + (k % 2) * 3], liso(CHISPA if k % 2 else (255, 255, 255)), [sa * 50, -ca * 50, 0], [ca * 7, sa * 7, -8])
    a = p.a
    for f, q in dedos:
        a.rot(f, {0: [-34, 0, 0], 0.1: ([14, 0, 0], CAE), 0.16: ([8, 0, 0], SALE), 0.95: [12, 0, 0], 1.1: ([-30, 0, 0], SALE)})
        a.rot(q, {0: [16, 0, 0], 0.1: ([34, 0, 0], CAE), 0.95: [34, 0, 0], 1.1: ([10, 0, 0], SALE)})
    a.scale('garra', {0: [1.5, 1.5, 1.5], 0.1: ([1.7, 1.7, 1.7], SALE), 0.2: [1.5, 1.5, 1.5], 1.0: [1.5, 1.5, 1.5], 1.18: ([0, 0, 0], CAE), 1.2: ([0, 0, 0], 'step')})
    a.rot('garra', {0: [0, 0, 0], 0.16: [0, 0, 0], 0.22: [0, 0, 5], 0.28: [0, 0, -5], 0.34: [0, 0, 4], 0.4: [0, 0, -4], 0.5: [0, 0, 3], 0.6: [0, 0, -3], 0.7: [0, 0, 2], 0.8: [0, 0, 0]})
    a.scale('chispas', {0: ([0, 0, 0], 'step'), 0.08: ([0.4, 0.4, 0.4], 'step'), 0.24: ([1.8, 1.8, 1], SALE), 0.34: ([2.3, 2.3, 0.1], LINEAL), 0.36: ([0, 0, 0], 'step')})
    a.rot('chispas', {0: [0, 0, 0], 0.36: ([0, 0, 60], LINEAL)})
    return p


# ============================================================================================== 22. Mirelle: el doble
ESPEJO, ESPEJO2, PLATA_M, LILA = (214, 232, 248), (150, 190, 230), (190, 196, 214), (216, 180, 255)


def _esquirla(p, hueso, x, y, z, w, h, k):
    """Una esquirla de espejo: una lámina fina con un reflejo que la cruza."""
    p.caja(hueso, [x - w / 2, y - h / 2, z - 0.25], [w, h, 0.5], lambda f, xx, yy, ww, hh: (255, 255, 255) if (xx + yy + k) % 4 == 0 else (ESPEJO if (xx + k) % 2 else ESPEJO2))


def mirelle():
    """Un espejo de cuerpo entero se alza delante de ella (0-0.2 s), un destello lo cruza y a los 0.3 s (cuando nace el doble) se
    hace añicos: dieciséis esquirlas salen girando hacia delante y a los lados y se apagan. Solo marco y destellos: se ve a través."""
    import random
    p = Poder('mirelle', 1.2, 256)
    r = random.Random(8)
    Z, ROMPE = -22.0, 0.3
    p.hueso('raiz')
    p.hueso('marco', (0, 0, Z), 'raiz')
    for x0, w, y0, h in ((-11, 22, 2, 2.2), (-11, 22, 37.8, 2.2), (-11, 2.2, 2, 38), (8.8, 2.2, 2, 38)):
        p.caja('marco', [x0, y0, Z - 1], [w, h, 2], metal(PLATA_M, 0.3))
    for x0, y0 in ((-12, 1), (9, 1), (-12, 37.6), (9, 37.6)):
        p.caja('marco', [x0, y0, Z - 1.2], [3, 3.4, 2.4], liso(LILA))
    p.hueso('destello', (0, 21, Z), 'marco', brilla=True)
    for k in range(3):
        p.caja('destello', [-9 + k * 2.2, 4, Z - 0.2], [1.2 - k * 0.3, 34, 0.4], liso((255, 255, 255)), [0, 0, -24], [0, 21, Z])
    a = p.a
    a.scale('marco', {0: [1, 0, 1], 0.2: ([1, 1, 1], REBOTE), ROMPE: [1.04, 1.04, 1], ROMPE + 0.02: ([0, 0, 0], 'step')})
    a.pos('destello', {0: [-14, 0, 0], 0.1: [-14, 0, 0], ROMPE: ([16, 0, 0], LINEAL)})
    a.scale('destello', {0: ([0, 0, 0], 'step'), 0.1: ([1, 1, 1], 'step'), ROMPE: [1, 1, 1]})
    for k in range(16):
        x, y = -8 + (k % 4) * 5.4, 6 + (k // 4) * 9.4
        h = p.hueso('e%d' % k, (x, y, Z), 'raiz', brilla=(k % 3 == 0))
        _esquirla(p, h, x, y, Z, r.uniform(4.4, 6.4), r.uniform(6, 9.6), k)
        dx, dy, dz = (x * r.uniform(2.6, 4.4), r.uniform(-4, 22), -r.uniform(18, 54))
        a.scale(h, {0: ([0, 0, 0], 'step'), ROMPE: ([1, 1, 1], 'step'), 0.85: [1, 1, 1], 1.15: ([0, 0, 0], CAE), 1.17: ([0, 0, 0], 'step')})
        a.pos(h, {0: [0, 0, 0], ROMPE: [0, 0, 0], ROMPE + 0.3: ([dx * 0.7, dy, dz * 0.7], SALE), 1.15: ([dx, dy - 16, dz], CAE)})
        a.rot(h, {0: [0, 0, 0], ROMPE: [0, 0, r.uniform(-30, 30)], 1.15: ([r.uniform(-400, 400), r.uniform(-500, 500), r.uniform(-200, 200)], LINEAL)})
    return p


def mirelle_rota():
    """El doble al romperse: catorce esquirlas saltan hacia todos lados y un aro corre por el suelo hasta 3 bloques (lo que corta)."""
    import random
    p = Poder('mirelle_rota', 0.8, 256)
    r = random.Random(9)
    p.hueso('raiz')
    p.hueso('aro', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aro', 48, 26, 8, 0.6, 1.4, liso((255, 255, 255)), 0.15)
    a = p.a
    a.scale('aro', {0: [0.1, 1, 0.1], 0.25: ([1, 1, 1], SALE), 0.6: ([1.05, 0, 1.05], LINEAL), 0.62: ([0, 0, 0], 'step')})
    for k in range(14):
        ang = math.radians(360 / 14 * k + r.uniform(-8, 8))
        ca, sa = math.cos(ang), math.sin(ang)
        y = r.uniform(6, 28)
        h = p.hueso('e%d' % k, (ca * 3, y, sa * 3), 'raiz', [0, -math.degrees(ang) + 90, 0], brilla=(k % 3 == 0))
        _esquirla(p, h, ca * 3, y, sa * 3, r.uniform(4.4, 7), r.uniform(6, 10), k)
        lejos = r.uniform(26, 46)
        a.pos(h, {0: [0, 0, 0], 0.3: ([ca * lejos * 0.75, r.uniform(4, 14), sa * lejos * 0.75], SALE), 0.75: ([ca * lejos, -y, sa * lejos], CAE)})
        a.rot(h, {0: [0, 0, 0], 0.75: ([r.uniform(-500, 500), r.uniform(-500, 500), 0], LINEAL)})
        a.scale(h, {0: [1, 1, 1], 0.55: [1, 1, 1], 0.75: ([0.2, 0.2, 0.2], CAE), 0.77: ([0, 0, 0], 'step')})
    return p


# ============================================================================================== 23. Sangrel: el sacrificio
SANGRE, SANGRE2, SANGRE3, SANGRE_LUZ = (176, 16, 44), (110, 8, 30), (58, 4, 18), (255, 70, 90)


def sangrel():
    """La sangre ofrecida sube en hilos y en remolino (0-0.7 s) y cuaja arriba en una lanza carmesí que tiembla apuntando al
    blanco; a los 0.8 s cae y a los 0.9 s (Actos.LANZA_CAE) se clava: un aro corre hasta 2.5 bloques (a quien alcanza), brotan
    púas de sangre y queda un charco. La lanza se derrite al final."""
    p = Poder('sangrel', 2.2, 512)
    CAE_T, GOLPE = 0.8, 0.9
    p.hueso('raiz')
    # los hilos que suben del suelo hacia donde cuaja la lanza
    for k in range(10):
        ang = math.radians(36 * k)
        ca, sa = math.cos(ang), math.sin(ang)
        x, z = ca * 30, sa * 30
        h = p.hueso('hilo%d' % k, (x, 0, z), 'raiz', [sa * 28, 0, -ca * 28])
        p.caja(h, [x - 0.7, 0, z - 0.7], [1.4, 60, 1.4], punta(SANGRE2, SANGRE))
        t0 = 0.03 * (k * 3 % 10)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([1, 0, 1], 'step'), t0 + 0.3: ([1, 1, 1], SALE), 0.6: [1, 1, 1], 0.74: ([0.2, 1.05, 0.2], CAE), 0.76: ([0, 0, 0], 'step')})
    p.hueso('remolino', (0, 0, 0), 'raiz', brilla=True)
    for k in range(16):
        ang = math.radians(k * 50)
        rad, y = 26 - k * 1.2, 4 + k * 3.4
        p.caja('remolino', [math.cos(ang) * rad - 1, y, math.sin(ang) * rad - 1], [2, 2, 2], liso(SANGRE_LUZ if k % 3 == 0 else SANGRE))
    p.a.rot('remolino', {0: [0, 0, 0], 0.76: ([0, -620, 0], CAE)})
    p.a.scale('remolino', {0: [1, 0, 1], 0.2: ([1, 0.7, 1], SALE), 0.6: ([0.6, 1, 0.6], SUAVE), 0.74: ([0.1, 1.1, 0.1], CAE), 0.76: ([0, 0, 0], 'step')})
    # la lanza (punta hacia abajo; clavada, la punta queda a ras de suelo)
    p.hueso('lanza', (0, 0, 0), 'raiz')
    pico(p, 'lanza', 0, 36, 0, 13, 36, SANGRE2, SANGRE, SANGRE_LUZ, [180, 0, 0])
    p.caja('lanza', [-10, 36, -2], [20, 4, 4], bisel(SANGRE3, 0.3))
    p.caja('lanza', [-1.8, 40, -1.8], [3.6, 30, 3.6], lambda f, x, y, w, h: SANGRE3 if (y // 3) % 2 else SANGRE2)
    p.caja('lanza', [-3, 70, -3], [6, 6, 6], bisel(SANGRE, 0.3))
    p.hueso('filo', (0, 36, 0), 'lanza', brilla=True)
    p.caja('filo', [-0.6, 16, -7], [1.2, 20, 1], liso(SANGRE_LUZ))
    p.caja('filo', [-0.6, 16, 6], [1.2, 20, 1], liso(SANGRE_LUZ))
    p.caja('filo', [-0.6, 2, -0.6], [1.2, 14, 1.2], liso((255, 200, 200)))
    p.caja('filo', [-11, 37.4, -0.6], [22, 1.4, 1.2], liso(SANGRE_LUZ))
    # lo que deja el golpe
    p.hueso('salpica', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'salpica', 40, 26, 7, 1.2, 1.8, liso(SANGRE_LUZ), 0.2)
    p.hueso('charco', (0, 0, 0), 'raiz')
    for k in range(7):
        zz = -21 + k * 6
        medio = math.sqrt(max(0, 23.0 ** 2 - (zz + 3) ** 2))
        p.caja('charco', [-medio, 0.1, zz], [medio * 2, 0.45, 6.1], liso(SANGRE2 if k % 2 else SANGRE3))
    for k in range(8):
        ang = math.radians(45 * k + 12)
        ca, sa = math.cos(ang), math.sin(ang)
        rad, alto = (16, 22)[k % 2], (20, 13)[k % 2]
        h = p.hueso('pua%d' % k, (ca * rad, 0, sa * rad), 'raiz', [-sa * 30, 0, ca * 30])
        pico(p, h, ca * rad, 0, sa * rad, 5, alto, SANGRE3, SANGRE, SANGRE_LUZ)
        p.a.scale(h, {0: ([0, 0, 0], 'step'), GOLPE: ([0.6, 0, 0.6], 'step'), GOLPE + 0.12: ([1, 1, 1], REBOTE), 1.5: [1, 1, 1], 1.85: ([0.5, 0, 0.5], CAE), 1.87: ([0, 0, 0], 'step')})
    a = p.a
    # cuaja de arriba abajo, tiembla, toma impulso y cae
    a.scale('lanza', {0: ([0, 0, 0], 'step'), 0.3: ([0.2, 0.1, 0.2], 'step'), 0.7: ([1, 1, 1], SALE), 1.6: [1, 1, 1], 2.1: ([0.5, 0, 0.5], CAE), 2.12: ([0, 0, 0], 'step')})
    a.pos('lanza', {0: [0, 26, 0], 0.7: [0, 26, 0], CAE_T: ([0, 33, 0], SALE), GOLPE: ([0, -4, 0], CAE), GOLPE + 0.06: [0, -2, 0], 2.2: [0, -3, 0]})
    a.rot('lanza', {0: [0, 0, 0], 0.5: [0, 60, 3], 0.56: [0, 80, -3], 0.62: [0, 100, 3], 0.68: [0, 120, -3], 0.74: [0, 140, 2], CAE_T: [0, 160, 0], GOLPE: [0, 180, 0],
                    GOLPE + 0.05: [4, 180, 0], GOLPE + 0.12: [-3, 180, 0], GOLPE + 0.2: [2, 180, 0], GOLPE + 0.3: [0, 180, 0]})
    a.scale('filo', {0: [1, 1, 1], 0.7: [1, 1, 1], GOLPE: ([1.6, 1, 1.6], 'step'), 1.3: [1, 1, 1]})
    a.scale('salpica', {0: ([0, 0, 0], 'step'), GOLPE: ([0.1, 2, 0.1], 'step'), GOLPE + 0.2: ([1, 1, 1], SALE), GOLPE + 0.55: ([1.06, 0, 1.06], LINEAL), GOLPE + 0.57: ([0, 0, 0], 'step')})
    a.scale('charco', {0: ([0, 0, 0], 'step'), GOLPE: ([0.2, 1, 0.2], 'step'), GOLPE + 0.3: ([1, 1, 1], SALE), 1.7: [1, 1, 1], 2.15: ([0, 1, 0], CAE), 2.17: ([0, 0, 0], 'step')})
    return p


# ============================================================================================== 24. Nulo: el paso del vacío
VACIO, VACIO2, VACIO_LUZ = (10, 4, 22), (44, 14, 80), (214, 96, 255)


def nulo():
    """Una grieta en el aire: una línea de luz que se abre de golpe en un tajo oscuro con estrellas dentro (0-0.2 s), aguanta mientras
    él cruza (0.25 s) y se cierra con un chasquido, soltando esquirlas. La misma sirve de entrada y de salida."""
    import random
    p = Poder('nulo', 0.8, 256)
    r = random.Random(6)
    p.hueso('raiz')
    p.hueso('grieta', (0, 22, 0), 'raiz')
    p.hueso('borde', (0, 22, 0), 'grieta', brilla=True)
    p.hueso('estrellas', (0, 22, 0), 'grieta', brilla=True)
    N, Y0, ALTO = 12, 3.0, 38.0
    paso = ALTO / N
    for k in range(N):
        t = (k + 0.5) / N
        w = 7.6 * math.sin(math.pi * t) ** 0.7 + r.uniform(-0.9, 0.9)
        y = Y0 + k * paso
        corre = r.uniform(-1.2, 1.2)
        p.caja('grieta', [-w + corre, y, -0.2], [w * 2, paso + 0.05, 0.4], liso(VACIO if k % 3 else VACIO2))
        p.caja('borde', [-w + corre - 1.2, y, -0.5], [1.3, paso + 0.05, 1], liso(VACIO_LUZ if k % 2 else (255, 255, 255)))
        p.caja('borde', [w + corre - 0.1, y, -0.5], [1.3, paso + 0.05, 1], liso((255, 255, 255) if k % 2 else VACIO_LUZ))
    for k in range(9):
        p.caja('estrellas', [r.uniform(-4, 4), r.uniform(9, 35), -0.45], [0.8, 0.8, 0.9], liso((255, 255, 255) if k % 2 else VACIO_LUZ))
    a = p.a
    a.scale('grieta', {0: [0.03, 0.2, 1], 0.06: ([0.03, 1.1, 1], SALE), 0.2: ([1.15, 1, 1], REBOTE), 0.3: [1, 1, 1], 0.42: ([0.03, 1.1, 1], CAE), 0.5: ([0.03, 0, 1], CAE), 0.52: ([0, 0, 0], 'step')})
    a.rot('grieta', {0: [0, 0, -4], 0.2: [0, 0, 3], 0.3: [0, 0, 0], 0.5: [0, 0, -3]})
    for k in range(8):
        y = 6 + k * 4.4
        s_ = 1 if k % 2 else -1
        h = p.hueso('ch%d' % k, (0, y, 0), 'raiz', brilla=True)
        p.caja(h, [-0.6, y - 1.6, -0.3], [1.2, 3.2, 0.6], liso(VACIO_LUZ))
        lejos = r.uniform(10, 22)
        a.scale(h, {0: ([0, 0, 0], 'step'), 0.4: ([1, 1, 1], 'step'), 0.62: [1, 1, 1], 0.78: ([0, 0, 0], CAE), 0.8: ([0, 0, 0], 'step')})
        a.pos(h, {0: [0, 0, 0], 0.4: [0, 0, 0], 0.78: ([s_ * lejos, r.uniform(-6, 8), r.uniform(-4, 4)], SALE)})
        a.rot(h, {0: [0, 0, 0], 0.4: [0, 0, 0], 0.78: ([0, 0, s_ * 300], LINEAL)})
    return p


def nulo_llegada():
    """Donde sale: un aro de vacío corre por el suelo hasta 3 bloques (a quien golpea: Actos.PASO_RADIO) y seis colmillos oscuros
    brotan hacia fuera y se retraen."""
    p = Poder('nulo_llegada', 0.8, 256)
    p.hueso('raiz')
    p.hueso('aro', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aro', 48, 28, 8, 1.0, 1.6, liso(VACIO_LUZ), 0.15)
    aro(p, 'aro', 43, 14, 6, 2.2, 1.2, liso((255, 255, 255)), 0.15, 9)
    a = p.a
    a.scale('aro', {0: [0.08, 2, 0.08], 0.2: ([1, 1, 1], SALE), 0.55: ([1.05, 0, 1.05], LINEAL), 0.57: ([0, 0, 0], 'step')})
    for k in range(6):
        ang = math.radians(60 * k + 30)
        ca, sa = math.cos(ang), math.sin(ang)
        rad = 22 + (k % 2) * 12
        h = p.hueso('c%d' % k, (ca * rad, 0, sa * rad), 'raiz', [-sa * 34, 0, ca * 34])
        pico(p, h, ca * rad, 0, sa * rad, 6, 18 + (k % 2) * 6, VACIO, VACIO2, VACIO_LUZ)
        t0 = 0.04 + 0.02 * k
        a.scale(h, {0: ([0, 0, 0], 'step'), t0: ([0.6, 0, 0.6], 'step'), t0 + 0.12: ([1, 1, 1], REBOTE), 0.5: [1, 1, 1], 0.75: ([0.4, 0, 0.4], CAE), 0.77: ([0, 0, 0], 'step')})
    return p


# ============================================================================================== 25. Ignar: la erupción
LAVA, LAVA2, LAVA_LUZ, BASALTO, BASALTO2 = (255, 110, 24), (214, 50, 10), (255, 224, 110), (48, 42, 46), (26, 22, 26)


def _geiser(p, nombre, padre, x, z, alto, ancho):
    """Un chorro de lava en (x, 0, z): el corazón encendido (brilla) dentro de una funda de lava espesa con costras oscuras (no
    brilla: con brillo todo el chorro se ve blanco de cerca). Devuelve el hueso que lo hace salir y bajar."""
    h = p.hueso(nombre, (x, 0, z), padre)

    def funda(face, xx, yy, ww, hh):
        if (xx * 5 + yy * 3) % 11 == 0:
            return BASALTO
        return LAVA_LUZ if (xx + yy * 2) % 7 == 0 else mix(LAVA, LAVA2, yy / max(1, hh - 1))
    p.caja(h, [x - ancho / 2, 0, z - ancho / 2], [ancho, alto * 0.62, ancho], funda)
    p.caja(h, [x - ancho * 0.58, 0, z - ancho * 0.58], [ancho * 1.16, alto * 0.34, ancho * 1.16], funda)
    p.caja(h, [x - ancho * 0.68, 0, z - ancho * 0.68], [ancho * 1.36, alto * 0.12, ancho * 1.36], funda)
    c = p.hueso(nombre + '_luz', (x, 0, z), h, brilla=True)
    # (naranja, no amarillo claro: con el brillo lo claro se ve blanco)
    p.caja(c, [x - ancho * 0.3, alto * 0.6, z - ancho * 0.3], [ancho * 0.6, alto * 0.4, ancho * 0.6], punta(LAVA2, (255, 150, 30)))
    p.caja(c, [x - ancho * 0.16, alto, z - ancho * 0.16], [ancho * 0.32, alto * 0.16, ancho * 0.32], liso((255, 170, 40)))
    return h


def _roca(p, nombre, padre, x, z, g):
    h = p.hueso(nombre, (x, g / 2, z), padre)
    p.caja(h, [x - g / 2, 0, z - g / 2], [g, g, g], lambda f, xx, yy, ww, hh: LAVA if (xx * 3 + yy * 5) % 7 == 0 else (BASALTO if (xx + yy) % 2 else BASALTO2))
    return h


def ignar():
    """Las grietas de lava corren por el suelo desde él hasta 6 bloques (0-0.55 s; el modelo se pone al tamaño del poder); a los 0.6 s
    (Actos.ERUPCION_ESTALLA) el suelo ESTALLA: las grietas echan fuego y nueve chorros de lava revientan lanzando rocas, que caen;
    los chorros bajan (1.5 s) y las grietas se enfrían y se apagan (2.4 s)."""
    import random
    p = Poder('ignar', 2.6, 1024)
    r = random.Random(12)
    R, T = 96.0, 0.6
    p.hueso('raiz')
    p.hueso('grietas', (0, 0, 0), 'raiz', brilla=True)
    for k in range(9):
        ang = 40.0 * k + 8
        d, x, z = 9.0, 0.0, 0.0
        j = 0
        while d < R - 6:
            largo = min(r.uniform(11, 17), R - d)
            a2 = ang + r.uniform(-30, 30)
            g = 3.0 - j * 0.3
            x0, z0 = math.cos(math.radians(ang)) * d + x, math.sin(math.radians(ang)) * d + z
            p.caja('grietas', [x0, 0.12, z0 - g / 2], [largo, 0.5, max(1.0, g)], liso(LAVA_LUZ if j % 2 else LAVA), [0, -a2, 0], [x0, 0.12, z0])
            x += (math.cos(math.radians(a2)) - math.cos(math.radians(ang))) * largo
            z += (math.sin(math.radians(a2)) - math.sin(math.radians(ang))) * largo
            d += largo
            j += 1
    p.hueso('aro', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aro', R, 44, 9, 0.6, 1.6, liso(LAVA), 0.15)
    a = p.a
    a.scale('grietas', {0: [0.08, 1, 0.08], 0.55: ([1, 1, 1], SALE), T: ([1, 16, 1], 'step'), T + 0.3: ([1, 6, 1], SALE), 1.5: ([1, 2, 1], SUAVE), 2.0: [1, 1, 1], 2.45: ([1, 0, 1], LINEAL),
                         2.47: ([0, 0, 0], 'step')})
    a.scale('aro', {0: ([0, 0, 0], 'step'), 0.5: ([0.9, 1, 0.9], 'step'), T: ([1, 1, 1], SALE), T + 0.02: ([1, 8, 1], 'step'), T + 0.4: ([1, 1, 1], SALE), 2.1: [1, 1, 1], 2.4: ([1, 0, 1], LINEAL),
                     2.42: ([0, 0, 0], 'step')})
    for k in range(9):
        ang = math.radians(40.0 * k + 28)
        # los de delante (el frente es -z: 270 grados), lejos: de cerca le taparían la vista a quien lo lanza
        delante = abs((40.0 * k + 28 - 270 + 180) % 360 - 180) < 75
        rad = R * (0.8 if delante or k % 2 == 0 else 0.5)
        x, z = math.cos(ang) * rad, math.sin(ang) * rad
        alto = r.uniform(44, 62)
        g = _geiser(p, 'g%d' % k, 'raiz', x, z, alto, 6.5)
        t0 = T + 0.02 * (k * 4 % 9)
        a.scale(g, {0: ([0, 0, 0], 'step'), t0: ([1.3, 0, 1.3], 'step'), t0 + 0.12: ([1, 1.15, 1], SALE), t0 + 0.25: ([1, 0.9, 1], SUAVE), t0 + 0.42: ([1.1, 1.05, 1.1], SUAVE),
                    t0 + 0.6: ([0.95, 0.85, 0.95], SUAVE), t0 + 0.78: ([1, 1, 1], SUAVE), 1.5: [1, 0.9, 1], 1.78: ([0.5, 0, 0.5], CAE), 1.8: ([0, 0, 0], 'step')})
        # una roca por chorro: sale con él, sube girando y cae más lejos
        q = _roca(p, 'r%d' % k, 'raiz', x, z, r.uniform(4.5, 7.5))
        fuera, sube = r.uniform(14, 30), r.uniform(60, 96)
        ca, sa = math.cos(ang + r.uniform(-0.8, 0.8)), math.sin(ang + r.uniform(-0.8, 0.8))
        a.scale(q, {0: ([0, 0, 0], 'step'), t0: ([1, 1, 1], 'step'), 2.2: [1, 1, 1], 2.5: ([0, 0, 0], CAE), 2.52: ([0, 0, 0], 'step')})
        a.pos(q, {0: [0, 0, 0], t0: [0, 0, 0], t0 + 0.42: ([ca * fuera * 0.55, sube, sa * fuera * 0.55], SALE), t0 + 0.85: ([ca * fuera, 0, sa * fuera], CAE),
                  t0 + 0.93: ([ca * fuera * 1.06, 3, sa * fuera * 1.06], SALE), t0 + 1.0: ([ca * fuera * 1.1, 0, sa * fuera * 1.1], CAE)})
        a.rot(q, {0: [0, 0, 0], t0: [0, 0, 0], t0 + 0.85: ([r.uniform(200, 500), r.uniform(-300, 300), 0], LINEAL)})
    return p


def ignar_geiser():
    """El chorro que le revienta debajo a cada enemigo alcanzado: el suelo se enciende (0-0.2 s: el aviso), sale el chorro (0.2 s)
    con cuatro rocas, y baja (1.0 s)."""
    import random
    p = Poder('ignar_geiser', 1.4, 256)
    r = random.Random(13)
    T = 0.2
    p.hueso('raiz')
    p.hueso('aviso', (0, 0, 0), 'raiz', brilla=True)
    aro(p, 'aviso', 9, 10, 5, 0.5, 1.4, liso(LAVA_LUZ), 0.15)
    p.caja('aviso', [-3, 0.12, -3], [6, 0.5, 6], liso(LAVA))
    g = _geiser(p, 'chorro', 'raiz', 0, 0, 62, 8)
    a = p.a
    a.scale('aviso', {0: [0.3, 1, 0.3], T: ([1.1, 1, 1.1], SALE), 0.9: [1, 1, 1], 1.3: ([0.4, 0, 0.4], CAE), 1.32: ([0, 0, 0], 'step')})
    a.scale(g, {0: ([0, 0, 0], 'step'), T: ([1.3, 0, 1.3], 'step'), T + 0.12: ([1, 1.15, 1], SALE), T + 0.3: ([1, 0.9, 1], SUAVE), T + 0.5: ([1.1, 1.05, 1.1], SUAVE), 0.95: [1, 0.9, 1],
                1.2: ([0.5, 0, 0.5], CAE), 1.22: ([0, 0, 0], 'step')})
    for k in range(4):
        ang = math.radians(90 * k + 30)
        q = _roca(p, 'r%d' % k, 'raiz', 0, 0, r.uniform(3.5, 5.5))
        fuera, sube = r.uniform(12, 22), r.uniform(50, 80)
        ca, sa = math.cos(ang), math.sin(ang)
        a.scale(q, {0: ([0, 0, 0], 'step'), T: ([1, 1, 1], 'step'), 1.15: [1, 1, 1], 1.35: ([0, 0, 0], CAE), 1.37: ([0, 0, 0], 'step')})
        a.pos(q, {0: [0, 0, 0], T: [0, 0, 0], T + 0.4: ([ca * fuera * 0.55, sube, sa * fuera * 0.55], SALE), T + 0.8: ([ca * fuera, 0, sa * fuera], CAE)})
        a.rot(q, {0: [0, 0, 0], T: [0, 0, 0], T + 0.8: ([r.uniform(200, 500), r.uniform(-300, 300), 0], LINEAL)})
    return p


PODERES = [poseidon, thor, anubis, quetzalcoatl, quetzal_rafaga, quetzal_dardos, lithara, lithara_pua, zeus, zeus_rayo, hades, odin, ra, nivara, nivara_hielo, atenea, ares, ares_armas, hermes, hermes_estela, loki,
           loki_mascara, hela,
           morvek, morvek_brote, zumbra, oor, oor_golpe, resonna, aevum, aevum_eco, aevum_llegada,
           ferrox_cadena, ferrox_garra, ferrox_mordida, mirelle, mirelle_rota, sangrel, nulo, nulo_llegada, ignar, ignar_geiser]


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
    """Alza los dos brazos llamando a la nube y los sostiene; con cada tanda de rayos señala al frente; cierra los puños para el
    rayo maestro (4.3 s)."""
    for brazo, s_ in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.5: ([-170, 0, 22 * s_], SALE), 0.9: ([-176, 0, 16 * s_], SUAVE), 1.6: ([-164, 0, 26 * s_], SUAVE), 2.4: ([-176, 0, 14 * s_], SUAVE),
                      3.2: ([-166, 0, 24 * s_], SUAVE), 4.0: ([-180, 0, 8 * s_], SUAVE), 4.32: ([-40, 0, 0], CAE), 4.7: [-36, 0, 0], 5.1: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.5: ([-8, 0, 0], SALE), 4.0: [-10, 0, 0], 4.32: ([16, 0, 0], CAE), 4.7: [14, 0, 0], 5.1: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: ([-30, 0, 0], SALE), 4.0: [-28, 0, 0], 4.32: ([8, 0, 0], CAE), 5.1: [0, 0, 0]})


def gesto_hades(a):
    """Tiende las manos al yelmo que se forma frente a él, lo toma y se lo pone (1.0 s)."""
    for brazo, s_ in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.35: ([-88, 0, -14 * s_], SALE), 0.55: [-92, 0, -16 * s_], 0.98: ([-158, 0, -22 * s_], CAE), 1.2: [-150, 0, -20 * s_], 1.6: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.35: [-6, 0, 0], 0.98: ([12, 0, 0], CAE), 1.2: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.98: ([6, 0, 0], CAE), 1.6: [0, 0, 0]})


def gesto_odin(a):
    """Se lleva la mano derecha al ojo (lo entrega) y con la izquierda señala la grieta; al lanzar la mirada (2.0 s) abre los dos brazos."""
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-128, -34, 0], SALE), 1.9: [-128, -34, 0], 2.06: ([-150, 0, 40], SALE), 2.7: [-140, 0, 34], 3.2: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.5: ([-140, 0, -10], SALE), 1.9: [-144, 0, -8], 2.06: ([-150, 0, -40], SALE), 2.7: [-140, 0, -34], 3.2: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.4: ([-26, 0, 0], SUAVE), 2.7: [-26, 0, 0], 3.2: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.4: [-6, 0, 0], 2.7: [-8, 0, 0], 3.2: [0, 0, 0]})


def gesto_ra(a):
    """Abre los brazos en cruz mientras el disco sube a su espalda; al disparar (0.9 s) los echa al frente y acompaña el barrido subiéndolos."""
    for brazo, s_ in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.5: ([-20, 0, 96 * s_], SALE), 0.8: [-24, 0, 104 * s_], 0.92: ([-70, 0, 18 * s_], CAE), 2.5: ([-112, 0, 10 * s_], LINEAL), 2.8: [-108, 0, 12 * s_],
                      3.2: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.5: [-8, 0, 0], 0.92: ([10, 0, 0], CAE), 2.5: [4, 0, 0], 3.2: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: [-16, 0, 0], 0.92: ([8, 0, 0], CAE), 2.5: [-6, 0, 0], 3.2: [0, 0, 0]})


def gesto_nivara(a):
    """Abre los brazos girándolos con el viento mientras el remolino crece y, al congelar (2.6 s), los cierra de golpe sobre el pecho."""
    for brazo, s_ in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.5: ([-30, 0, 100 * s_], SALE), 1.1: ([-60, 0, 80 * s_], SUAVE), 1.7: ([-20, 0, 108 * s_], SUAVE), 2.3: ([-70, 0, 84 * s_], SUAVE),
                      2.62: ([-76, 0, -26 * s_], CAE), 3.1: [-72, 0, -24 * s_], 3.5: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.5: [0, 20, 0], 1.1: [0, -20, 0], 1.7: [0, 20, 0], 2.3: [0, -14, 0], 2.62: ([8, 0, 0], CAE), 3.5: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.5: [-14, 0, 0], 2.3: [-16, 0, 0], 2.62: ([10, 0, 0], CAE), 3.5: [0, 0, 0]})


def gesto_atenea(a):
    """Alza el brazo del escudo llamando a la égida y lo baja de golpe cuando se clava (0.5 s); se queda plantada, firme."""
    a.rot('left_arm', {0: [0, 0, 0], 0.25: ([-170, 0, -14], SALE), 0.42: [-174, 0, -12], 0.52: ([-80, 0, -6], CAE), 1.6: [-78, 0, -6], 2.2: ([0, 0, 0], SUAVE)})
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([20, 0, 16], SUAVE), 0.52: ([-30, 0, 20], CAE), 1.6: [-26, 0, 18], 2.2: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.25: [-8, 0, 0], 0.52: ([12, 0, 0], CAE), 1.6: [8, 0, 0], 2.2: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.25: [-22, 0, 0], 0.52: ([6, 0, 0], CAE), 2.2: [0, 0, 0]})


def gesto_ares(a):
    """Levanta la pierna y pisa (0.3 s), y ruge abriendo los brazos con el pecho fuera (0.4 s)."""
    a.rot('right_leg', {0: [0, 0, 0], 0.18: ([-50, 0, 0], SALE), 0.3: ([6, 0, 0], CAE), 0.5: [0, 0, 0]})
    for brazo, s_ in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.2: ([-40, 0, 10 * s_], SUAVE), 0.4: ([30, 0, 70 * s_], REBOTE), 1.3: ([24, 0, 62 * s_], SUAVE), 2.0: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.2: ([14, 0, 0], SUAVE), 0.4: ([-16, 0, 0], REBOTE), 1.3: [-12, 0, 0], 2.0: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.2: [10, 0, 0], 0.4: ([-30, 0, 0], REBOTE), 0.6: [-26, 0, 6], 0.8: [-28, 0, -6], 1.0: [-26, 0, 5], 1.3: [-24, 0, 0], 2.0: [0, 0, 0]})


def gesto_hermes(a):
    """Se lanza: el cuerpo hacia delante, un brazo al frente y el otro atrás, las piernas en zancada."""
    a.rot('body', {0: [0, 0, 0], 0.08: ([34, 0, 0], SALE), 0.5: [28, 0, 0], 0.8: ([0, 0, 0], SUAVE)})
    a.rot('right_arm', {0: [0, 0, 0], 0.08: ([-110, 0, 0], SALE), 0.5: [-100, 0, 0], 0.8: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.08: ([70, 0, -10], SALE), 0.5: [60, 0, -10], 0.8: ([0, 0, 0], SUAVE)})
    a.rot('right_leg', {0: [0, 0, 0], 0.08: ([50, 0, 0], SALE), 0.3: ([-40, 0, 0], SUAVE), 0.55: ([36, 0, 0], SUAVE), 0.8: [0, 0, 0]})
    a.rot('left_leg', {0: [0, 0, 0], 0.08: ([-50, 0, 0], SALE), 0.3: ([40, 0, 0], SUAVE), 0.55: ([-36, 0, 0], SUAVE), 0.8: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.08: [-24, 0, 0], 0.5: [-20, 0, 0], 0.8: [0, 0, 0]})


def gesto_loki(a):
    """Señala al burlado, levanta la otra mano y chasquea los dedos (0.45 s); después hace una reverencia de burla."""
    a.rot('left_arm', {0: [0, 0, 0], 0.15: ([-90, 0, 0], SALE), 0.6: [-90, 0, 0], 0.9: ([0, 0, 0], SUAVE)})
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-150, 0, 26], SALE), 0.42: [-156, 0, 22], 0.47: ([-140, 0, 34], 'step'), 0.7: [-140, 0, 34], 0.95: ([-40, 30, 0], SUAVE), 1.2: [-40, 30, 0],
                        1.4: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.7: [0, 0, 0], 0.95: ([30, 0, 0], SUAVE), 1.2: [28, 0, 0], 1.4: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.3: [-6, 0, 8], 0.7: [-6, 0, 8], 0.95: ([-20, 0, 0], SUAVE), 1.4: [0, 0, 0]})


def gesto_hela(a):
    """Recoge los dos brazos a un lado tomando vuelo y los barre en redondo con la guadaña (0.4-1.1 s), girando el cuerpo."""
    for brazo, s_ in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.3: ([-70, 50, 10 * s_], SUAVE), 0.4: [-74, 56, 10 * s_], 0.75: ([-90, -40, 0], LINEAL), 1.1: ([-70, -80, 0], LINEAL), 1.4: [-60, -60, 0],
                      1.8: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: ([0, 36, 0], SUAVE), 0.4: [0, 40, 0], 1.1: ([0, -50, 0], LINEAL), 1.4: [0, -40, 0], 1.8: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.4: [6, 0, 0], 1.1: [-8, 0, 0], 1.8: [0, 0, 0]})


def gesto_morvek(a):
    """Se agacha y planta las manos (0-0.3 s), las sube a tirones con cada latido del hongo y, al reventar (1.05 s), abre los brazos."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.25: ([-36, 0, 20 * s], SALE), 0.36: ([-60, 0, 22 * s], SALE), 0.5: [-56, 0, 22 * s], 0.61: ([-84, 0, 24 * s], SALE), 0.72: [-80, 0, 24 * s],
                      0.81: ([-108, 0, 26 * s], SALE), 0.88: [-104, 0, 26 * s], 0.96: ([-130, 0, 28 * s], SALE), 1.05: [-126, 0, 28 * s],
                      1.13: ([-150, 0, 84 * s], SALE), 1.5: [-144, 0, 80 * s], 1.9: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.25: ([28, 0, 0], SALE), 0.96: ([6, 0, 0], SUAVE), 1.13: ([-12, 0, 0], SALE), 1.5: [-10, 0, 0], 1.9: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.25: [14, 0, 0], 0.96: [0, 0, 0], 1.13: [-18, 0, 0], 1.9: [0, 0, 0]})


def gesto_zumbra(a):
    """Señala adónde va el enjambre con el brazo derecho y con el izquierdo lo azuza en círculos mientras pica."""
    a.rot('right_arm', {0: [0, 0, 0], 0.18: ([-96, 0, 0], REBOTE), 2.0: [-92, 0, 0], 2.4: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.3: [-160, 0, -30], 0.55: [-172, 0, -72], 0.8: [-160, 0, -30], 1.05: [-172, 0, -72], 1.3: [-160, 0, -30], 1.55: [-172, 0, -72],
                       1.8: [-160, 0, -30], 2.05: [-172, 0, -72], 2.4: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.18: [8, 0, 0], 2.0: [8, 0, 0], 2.4: [0, 0, 0]})


def gesto_oor(a):
    """Lanza los brazos al frente (0.25 s), cierra las manos al agarrar (0.45), tira hacia sí (0.75), los alza y los baja de golpe
    con el tentáculo que aplasta (1.35 s)."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.25: ([-100, 0, 30 * s], REBOTE), 0.45: ([-98, 0, -10 * s], CAE), 0.7: [-100, 0, -12 * s], 0.9: ([-46, 0, -18 * s], SALE),
                      1.18: ([-172, 0, 12 * s], SUAVE), 1.35: ([-40, 0, 4 * s], CAE), 1.55: [-36, 0, 4 * s], 1.9: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.25: [14, 0, 0], 0.7: [14, 0, 0], 0.9: ([-14, 0, 0], SALE), 1.18: [-12, 0, 0], 1.35: ([24, 0, 0], CAE), 1.55: [20, 0, 0], 1.9: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 1.18: [-10, 0, 0], 1.35: [12, 0, 0], 1.9: [0, 0, 0]})


def gesto_resonna(a):
    """Toma aire echándose atrás con los brazos abiertos (0-0.45 s) y grita tres veces hacia delante (0.5, 0.9 y 1.3 s) con las
    manos junto a la boca."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.4: ([20, 0, 60 * s], SUAVE), 0.5: ([-128, 0, -26 * s], CAE), 1.6: [-128, 0, -26 * s], 2.0: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.4: ([-18, 0, 0], SUAVE), 0.5: ([20, 0, 0], CAE), 0.84: ([-6, 0, 0], SUAVE), 0.9: ([20, 0, 0], CAE), 1.24: ([-6, 0, 0], SUAVE),
                   1.3: ([22, 0, 0], CAE), 1.6: [16, 0, 0], 2.0: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.4: [-28, 0, 0], 0.5: [4, 0, 0], 0.84: [-10, 0, 0], 0.9: [4, 0, 0], 1.24: [-10, 0, 0], 1.3: [4, 0, 0], 2.0: [0, 0, 0]})


def gesto_aevum(a):
    """Le da cuerda al tiempo al revés: el brazo derecho traza un círculo hacia atrás en medio segundo, y vuelve."""
    a.rot('right_arm', {0: [0, 0, 0], 0.12: ([-90, 0, 0], SALE), 0.24: [-180, 0, 0], 0.36: [-270, 0, 0], 0.48: [-360, 0, 0], 0.5: ([0, 0, 0], 'step'), 0.7: [0, 0, 0]})
    a.rot('left_arm', {0: [0, 0, 0], 0.12: ([-30, 0, -40], SALE), 0.5: [-30, 0, -40], 0.7: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.12: [-12, 0, 0], 0.5: [-12, 0, 0], 0.7: [0, 0, 0]})


def gesto_ferrox(a):
    """Dispara el brazo derecho al frente (0.1 s), lo aguanta tenso mientras vuela el gancho y tira de él echando el cuerpo atrás."""
    a.rot('right_arm', {0: [0, 0, 0], 0.06: ([-20, 0, 0], SALE), 0.14: ([-96, 0, 0], REBOTE), 0.6: [-94, 0, 0], 0.8: ([-40, 0, -10], CAE), 1.2: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.14: ([30, 0, -14], SALE), 0.6: [30, 0, -14], 0.8: [-20, 0, -10], 1.2: [0, 0, 0]})
    a.rot('body', {0: [0, 0, 0], 0.14: ([10, -14, 0], SALE), 0.6: [10, -14, 0], 0.8: ([-12, 0, 0], CAE), 1.2: [0, 0, 0]})


def gesto_mirelle(a):
    """Alza las dos manos enmarcando el espejo (0-0.25 s) y las separa de golpe cuando se rompe (0.3 s)."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.22: ([-100, 0, -14 * s], SALE), 0.3: [-100, 0, -14 * s], 0.38: ([-70, 0, 70 * s], SALE), 0.6: [-60, 0, 64 * s], 0.9: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: [6, 0, 0], 0.38: [-10, 0, 0], 0.9: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: [4, 0, 0], 0.38: [-10, 0, 0], 0.9: [0, 0, 0]})


def gesto_sangrel(a):
    """Se lleva la mano izquierda al pecho, alza el brazo derecho temblando mientras cuaja la lanza y lo baja de golpe (0.8-0.9 s)."""
    a.rot('right_arm', {0: [0, 0, 0], 0.3: ([-150, 0, 14], SALE), 0.4: [-156, 0, 10], 0.5: [-150, 0, 16], 0.6: [-158, 0, 10], 0.7: [-152, 0, 16], 0.8: ([-170, 0, 12], SALE),
                        0.9: ([-30, 0, 0], CAE), 1.1: [-24, 0, 0], 1.5: ([0, 0, 0], SUAVE)})
    a.rot('left_arm', {0: [0, 0, 0], 0.2: ([-56, 40, 0], SALE), 0.8: [-56, 40, 0], 1.1: [-30, 20, 0], 1.5: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.3: [-8, 0, 0], 0.8: [-12, 0, 0], 0.9: ([20, 0, 0], CAE), 1.1: [16, 0, 0], 1.5: [0, 0, 0]})
    a.rot('head', {0: [0, 0, 0], 0.3: [-20, 0, 0], 0.8: [-24, 0, 0], 0.9: [10, 0, 0], 1.5: [0, 0, 0]})


def gesto_nulo(a):
    """Junta las manos al frente y rasga el aire abriéndolas (0.06-0.2 s); se inclina para cruzar."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.06: ([-92, 0, -24 * s], SALE), 0.2: ([-92, 0, 46 * s], SALE), 0.3: [-80, 0, 40 * s], 0.6: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.2: [8, 0, 0], 0.26: [22, 0, 0], 0.6: [0, 0, 0]})


def gesto_ignar(a):
    """Alza los dos puños mientras el suelo se agrieta (0-0.5 s) y los estrella contra el suelo (0.6 s): ahí estalla."""
    for brazo, s in (('right_arm', 1), ('left_arm', -1)):
        a.rot(brazo, {0: [0, 0, 0], 0.4: ([-168, 0, 16 * s], SUAVE), 0.5: [-172, 0, 12 * s], 0.6: ([-44, 0, -8 * s], CAE), 1.0: [-40, 0, -8 * s], 1.4: ([0, 0, 0], SUAVE)})
    a.rot('body', {0: [0, 0, 0], 0.4: ([-12, 0, 0], SUAVE), 0.6: ([34, 0, 0], CAE), 1.0: [30, 0, 0], 1.4: ([0, 0, 0], SUAVE)})
    a.rot('head', {0: [0, 0, 0], 0.4: [-16, 0, 0], 0.6: [18, 0, 0], 1.0: [10, 0, 0], 1.4: [0, 0, 0]})
    for pierna, s in (('right_leg', 1), ('left_leg', -1)):
        a.rot(pierna, {0: [0, 0, 0], 0.6: ([-14 * s, 0, 0], CAE), 1.0: [-14 * s, 0, 0], 1.4: [0, 0, 0]})


GESTOS = {'poseidon': (gesto_poseidon, 2.4), 'thor': (gesto_thor, 2.4), 'anubis': (gesto_anubis, 3.4), 'quetzalcoatl': (gesto_quetzalcoatl, 1.3),
          'lithara': (gesto_lithara, 1.6), 'zeus': (gesto_zeus, 5.1), 'hades': (gesto_hades, 1.6), 'odin': (gesto_odin, 3.2), 'ra': (gesto_ra, 3.2),
          'nivara': (gesto_nivara, 3.5), 'atenea': (gesto_atenea, 2.2), 'ares': (gesto_ares, 2.0), 'hermes': (gesto_hermes, 0.8),
          'loki': (gesto_loki, 1.4), 'hela': (gesto_hela, 1.8), 'morvek': (gesto_morvek, 1.9), 'zumbra': (gesto_zumbra, 2.4), 'oor': (gesto_oor, 1.9),
          'resonna': (gesto_resonna, 2.0), 'aevum': (gesto_aevum, 0.7), 'ferrox': (gesto_ferrox, 1.2), 'mirelle': (gesto_mirelle, 0.9),
          'sangrel': (gesto_sangrel, 1.5), 'nulo': (gesto_nulo, 0.6), 'ignar': (gesto_ignar, 1.4)}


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
