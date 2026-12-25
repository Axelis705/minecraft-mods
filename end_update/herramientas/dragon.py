#!/usr/bin/env python3
"""El dragón del End, modelado «a mano» (ver spiritlings/herramientas/modelado.py).

    python3 end_update/herramientas/dragon.py [carpeta de salida]

La idea: un guardián viejo de escamas de obsidiana, con cristales del End creciéndole en el lomo (de ahí saca su escudo), membranas
moradas que dejan pasar la luz y un collar de bronce con un pedazo de cadena: lo que lo ataba a la campana que vigilaba.

El frente mira a -z. Se dibuja al doble (2 unidades = 1/8 de bloque): unos 17 bloques de la nariz a la cola.
Huesos: root > cuerpo > (pecho > cuello1..cuello5 > cabeza > mandibula; cadera > cola1..cola8; ala_r/l > ala2 > ala3;
brazo_r/l > brazo2 > mano; pierna_r/l > pierna2 > pie; cristales).
"""
import json
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, "..", "..")
sys.path.insert(0, os.path.join(RAIZ, "spiritlings", "herramientas"))
import modelado  # noqa: E402
from modelado import Escultor, fijo, luz, mix  # noqa: E402

modelado.TAMANOS = ((256, 256), (512, 256), (512, 512), (1024, 512), (1024, 1024))

ESCAMA, ORILLA, HONDO = (52, 41, 78), (128, 104, 176), (20, 15, 32)
PANZA, PANZA2 = (128, 112, 146), (74, 62, 92)
HUESO, HUESO2 = (206, 196, 214), (120, 104, 132)
TELA, TELA2 = (70, 26, 104), (164, 66, 206)
BRILLO, BRILLO2 = (236, 150, 255), (255, 226, 255)
BRONCE, BRONCE2 = (188, 128, 62), (104, 62, 34)


def clamp(t, a=0.0, b=1.0):
    return max(a, min(b, t))


def azar(u, v, s=0):
    n = (u * 73856093) ^ (v * 19349663) ^ (s * 83492791)
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def plano(p, D=2):
    if p.cara in ("north", "south"):
        return math.floor(p.x * D + 1e-6), math.floor(p.y * D + 1e-6)
    if p.cara in ("east", "west"):
        return math.floor(p.z * D + 1e-6), math.floor(p.y * D + 1e-6)
    return math.floor(p.x * D + 1e-6), math.floor(p.z * D + 1e-6)


def escamas(y0, y1, ancho=6, alto=5, panza=None, venas=0.0):
    """Escamas en hileras alternadas; más claras arriba. panza: (medio ancho, altura) de las placas de abajo."""
    def f(p):
        u, v = plano(p)
        t = clamp((p.y - y0) / max(0.1, y1 - y0))
        if panza and p.y < panza[1] and (p.cara in ("down", "north") or abs(p.x) < panza[0]) and abs(p.x) < panza[0] + 1.5:
            fila = int(math.floor(p.z * 2)) % 7 if p.cara in ("down", "east", "west") else int(math.floor(p.y * 2)) % 7
            c = mix(PANZA2, PANZA, 0.35 + 0.65 * (fila / 6))
            return luz(c, -0.45) if fila == 0 else c
        h = int(v // alto)
        a = (u + (h % 2) * (ancho // 2)) % ancho
        b = v % alto
        n = int((u + (h % 2) * (ancho // 2)) // ancho)
        if p.cara in ("up", "down"):
            b = alto - 1 - b
        # cada escama termina en punta redonda y monta sobre la de abajo
        q = abs(a - (ancho - 1) / 2)
        punta = int(q * 0.75)
        base = 0.16 + 0.20 * azar(n, h, 3)
        if b < punta:
            c = mix(ESCAMA, HONDO, 0.42)
        elif b == punta:
            c = mix(ESCAMA, ORILLA, base + 0.46)
        else:
            c = mix(ESCAMA, ORILLA, base + 0.20 * (1 - (b - punta) / alto))
            if b == alto - 1:
                c = mix(c, HONDO, 0.34)
        c = mix(HONDO, c, 0.62 + 0.38 * t)
        if venas and azar(n, h, 9) < venas and b in (0, 1):
            return fijo(mix(TELA2, BRILLO, azar(u, v, 4)))
        return c
    return f


def hueso(p):
    """Cuernos y garras: claros en la punta, con anillos."""
    u, v = plano(p)
    k = azar(u, v, 5)
    c = mix(HUESO2, HUESO, 0.35 + 0.4 * k)
    return luz(c, -0.22) if (u + v * 3) % 7 == 0 else c


def cuerno(z0, z1):
    def f(p):
        t = clamp((p.z - z0) / (z1 - z0))
        u, v = plano(p)
        c = mix((52, 42, 66), HUESO, t ** 1.4)
        return luz(c, -0.28) if int(math.floor(p.z * 2)) % 4 == 0 else mix(c, HUESO2, 0.25 * azar(u, v, 6))
    return f


def cristal(y0, y1):
    def f(p):
        t = clamp((p.y - y0) / max(0.1, y1 - y0))
        u, v = plano(p)
        c = mix((96, 26, 158), BRILLO, t ** 1.2)
        if (u + v) % 5 == 0:
            c = luz(c, 0.30)
        elif azar(u, v, 8) < 0.2:
            c = mix(c, (92, 30, 150), 0.35)
        return fijo(c)
    return f


def bronce(p):
    u, v = plano(p)
    c = mix(BRONCE2, BRONCE, 0.35 + 0.6 * azar(u // 2, v // 2, 2))
    return mix(c, (92, 150, 128), 0.55) if azar(u, v, 12) < 0.16 else c


class Dragon:
    def __init__(self):
        self.e = Escultor("geometry.dragon_end", seed=11, densidad=2, ruido=3)

    # ------------------------------------------------------------ piezas
    def tramo(self, h, z0, largo, ancho, alto, y, panza=True, venas=0.0):
        """Un tramo de cuello o de cola: caja con tapas, de z0 hacia atrás."""
        p = escamas(y - alto / 2, y + alto / 2, panza=(ancho * 0.30, y - alto * 0.18) if panza else None, venas=venas)
        r = min(ancho, alto) * 0.16
        self.e.redonda(h, [-ancho / 2, y - alto / 2, z0], [ancho, alto, largo], p, r={"*": r, "n": r, "s": r}, g={"*": max(0.5, ancho * 0.07), "n": 0, "s": 0})

    def pua(self, h, x, y, z, alto, base, atras=35, lado=0, brilla=True):
        """Un cristal del lomo: dos cajas, la de arriba más delgada, echadas hacia atrás."""
        e = self.e
        rot, piv = [-atras, 0, -lado], [x, y, z]
        c = cristal(y, y + alto)
        antes = -1.5
        for hasta, k in ((0.46, 1.0), (0.70, 0.74), (0.88, 0.46), (1.0, 0.22)):
            b = max(0.7, base * k)
            e.caja(h, [x - b / 2, y + antes, z - b / 2], [b, alto * hasta - antes, b], c, rot, piv)
            antes = alto * hasta
            if b <= 0.7 and k > 0.22:
                break

    def garra(self, h, x, y, z, largo=5.0, ancho=2.0, cae=28):
        p = cuerno(0, 1)
        self.e.caja(h, [x - ancho / 2, y - ancho / 2, z - largo], [ancho, ancho, largo], lambda q: hueso(q), [cae, 0, 0], [x, y, z])

    # ------------------------------------------------------------ partes
    def tronco(self):
        e = self.e
        e.bone("root", [0, 0, 0])
        e.bone("cuerpo", [0, 40, 12], "root")
        e.bone("pecho", [0, 40, 4], "cuerpo", [-6, 0, 0])
        p = escamas(26, 54, panza=(8, 40), venas=0.05)
        e.redonda("pecho", [-13.5, 26.5, -21], [27, 25.5, 29], p, r={"*": 3.0, "n": 4, "s": 5}, g={"*": 1.6, "n": 2.2, "s": 0, "u": 2.0, "d": 1.6})
        # hombros con volumen, y la quilla del pecho
        for s in (-1, 1):
            x = s * 14.0 - 4.5
            e.redonda("pecho", [x, 36.5, -17], [9, 15, 17], escamas(34, 54), r=2.2, g=1.0, lados="udnse" if s > 0 else "udnsw", rotation=[0, 0, -s * 10])
        e.redonda("pecho", [-6.5, 23.8, -22.5], [13, 11, 22], escamas(26, 54, panza=(6, 60)), r=2, g=1.0, lados="nd", rotation=[8, 0, 0])
        e.redonda("cuerpo", [-10.5, 29, 5], [21, 19.5, 20], escamas(28, 52, panza=(6, 38)), r=3, g={"*": 1.2, "n": 0, "s": 0})
        e.bone("cadera", [0, 40, 24], "cuerpo", [5, 0, 0])
        e.redonda("cadera", [-11.5, 28, 22], [23, 20.5, 18], escamas(28, 50, panza=(6, 36)), r=3.2, g={"*": 1.4, "n": 0, "s": 1.2})
        # el lomo: una hilera de placas y los cristales
        for i, (h, z, y, a) in enumerate([("pecho", -15, 52.4, 7), ("pecho", -6, 53, 9), ("pecho", 2, 52.4, 8), ("cuerpo", 10, 49, 7), ("cuerpo", 18, 48.6, 6), ("cadera", 27, 48.2, 7),
                                          ("cadera", 34, 47.6, 6)]):
            e.redonda(h, [-3.4, y - 1.6, z - 3.2], [6.8, 2.6, 7.4], escamas(y - 2, y + 3), r=1.2, g=0.6, lados="u", rotation=[-8, 0, 0])
        e.bone("cristales", [0, 52, 0], "pecho")
        for x, z, a, b, at, la in [(0, -7, 24, 6.0, 22, 0), (6.0, -3, 16.5, 4.8, 30, 26), (-6.2, 0, 18.5, 5.0, 34, -24), (1.6, 5.5, 19, 5.2, 44, 7), (-8.4, -10, 11, 3.8, 16, -38), (9, 4, 11, 3.6, 44, 38), (-2.6, -14, 11, 3.8, 8, -10)]:
            self.pua("cristales", x, 51.6 - abs(x) * 0.30, z, a, b, at, la)
        for h, x, z, y, a, b in [("cuerpo", 0, 13, 49, 13, 4.2), ("cuerpo", 3.2, 19, 48.4, 9, 3.4), ("cuerpo", -3.4, 21, 48.4, 7.5, 3.0), ("cadera", -0.8, 28, 48.4, 11.5, 3.8), ("cadera", 1.4, 36, 47.6, 9, 3.2)]:
            self.pua(h, x, y, z, a, b, 44, x * 4)
        # collar de bronce con su pedazo de cadena
        e.bone("collar", [0, 42, -20], "pecho", [-32, 0, 0])

    def cuello(self):
        e = self.e
        anchos = [17.0, 14.8, 13.0, 11.6, 10.8]
        rot = [-30, -20, -4, 18, 24]
        z, padre, y = -18.0, "pecho", 43.0
        for i in range(5):
            n = f"cuello{i + 1}"
            a = anchos[i]
            e.bone(n, [0, y, z], padre, [rot[i], 0, 0])
            self.tramo(n, z - 12, 14, a, a * 1.06, y, venas=0.05 if i < 3 else 0)
            self.pua(n, 0, y + a * 0.50, z - 5, [8.5, 7.5, 6.5, 5.5, 4.8][i], [3.2, 2.9, 2.6, 2.4, 2.2][i], 46)
            # placas a los lados, como un collarín de escamas
            for s in (-1, 1):
                e.caja(n, [s * a * 0.50 - 0.8, y - 1, z - 9], [1.6, 5.4, 7], escamas(y - 4, y + 6), [0, -s * 14, -s * 16], [s * a * 0.5, y, z - 9])
            if i == 0:
                self.collar(n, y, z - 4.5, a)
            padre, z = n, z - 12
        self.fin = (padre, y, z)

    def collar(self, h, y, z, a):
        e = self.e
        r = a * 0.5 + 1.5
        for k in range(8):
            g = k * 45
            e.caja(h, [-3.7, y + r - 0.4, z - 2.4], [7.4, 1.9, 4.8], bronce, [0, 0, g], [0, y, z])
            if k % 2 == 0:
                e.caja(h, [-1.3, y + r + 1.2, z - 1.3], [2.6, 1.6, 2.6], bronce, [0, 0, g], [0, y, z])
        e.bone("cadena", [0, y - r - 1, z], h, [54, 0, 0])
        yy = y - r - 1
        for k in range(5):
            t = [2.6, 4.4, 0.9] if k % 2 == 0 else [0.9, 4.4, 2.6]
            hx = [0.9, 1.4, 0.95]
            # cada eslabón: dos lados y dos puentes
            if k % 2 == 0:
                for s in (-1, 1):
                    e.caja("cadena", [s * 1.15 - 0.45, yy - 4.4, z - 0.45], [0.9, 4.4, 0.9], bronce)
                e.caja("cadena", [-1.6, yy - 4.4, z - 0.45], [3.2, 0.9, 0.9], bronce)
            else:
                for s in (-1, 1):
                    e.caja("cadena", [-0.45, yy - 4.4, z + s * 1.15 - 0.45], [0.9, 4.4, 0.9], bronce)
                e.caja("cadena", [-0.45, yy - 4.4, z - 1.6], [0.9, 0.9, 3.2], bronce)
            yy -= 3.6

    def cabeza(self):
        e = self.e
        padre, y, z = self.fin
        e.bone("cabeza", [0, y, z], padre, [22, 0, 0])
        h = "cabeza"
        p = escamas(y - 5, y + 9, ancho=5, alto=4)
        e.bone("ojos", [0, y + 3, z - 12], h)
        # cráneo, pómulos y hocico en cuña
        e.redonda(h, [-7, y - 3.4, z - 11], [14, 10, 13], p, r=2.0, g={"*": 1.0, "n": 0})
        e.redonda(h, [-5.4, y - 3.0, z - 20], [10.8, 7.2, 10], p, r=1.6, g={"*": 0.7, "s": 0})
        e.redonda(h, [-4.2, y - 2.8, z - 27], [8.4, 5.4, 8], p, r=1.3, g={"*": 0.7, "s": 0})
        e.caja(h, [-2.2, y + 3.0, z - 26], [4.4, 2.2, 15], p, [-9, 0, 0], [0, y + 3, z - 26])
        for s in (-1, 1):
            # nariz, pómulo y ceja (la ceja pesada es lo que le da la mirada)
            e.caja(h, [s * 2.4 - 1.2, y + 1.6, z - 28], [2.4, 2.0, 3.4], p, [-6, s * 8, 0])
            e.caja(h, [s * 2.6 - 0.5, y + 1.5, z - 28.15], [1.0, 1.0, 0.4], lambda q: HONDO)
            e.redonda(h, [s * 7.0 - 1.4, y - 2.6, z - 12], [2.8, 5.2, 11], p, r=1, g=0.5, lados="e" if s > 0 else "w", rotation=[0, s * 9, 0])
            e.caja(h, [s * 5.6 - 2.1, y + 4.6, z - 16.5], [4.2, 2.4, 12], escamas(y + 2, y + 8), [10, s * 13, s * -16], [s * 5.4, y + 5, z - 9])
            # ojo: una rendija que arde bajo la ceja
            e.caja("ojos", [s * 6.3 - 0.7, y + 1.4, z - 15.4], [1.4, 3.0, 5.6], self.ojo(y + 1.4, z - 15.4), [0, s * 5, 0])
            # cuernos: dos grandes que se van hacia atrás y se abren, dos medianos abajo y púas en la mejilla
            self.cuerno_largo(h, s * 4.6, y + 6.4, z - 3.5, s, [(8.5, 3.6, 24, 12), (8.5, 2.9, 38, 18), (8, 2.1, 26, 10), (6.5, 1.3, 6, 0)])
            self.cuerno_largo(h, s * 6.6, y + 2.6, z - 2.0, s, [(6.5, 2.6, 4, 26), (6, 1.9, 14, 30), (5, 1.2, 24, 20)])
            self.cuerno_largo(h, s * 6.6, y - 1.6, z - 3.5, s, [(5, 2.0, -18, 34), (4.2, 1.2, -8, 26)])
        # la corona: un cristal en la frente
        self.pua(h, 0, y + 6.4, z - 7, 6.5, 2.4, 52)
        # dientes de arriba
        for s in (-1, 1):
            for k, (dz, al) in enumerate([(-26.4, 2.8), (-23.6, 1.9), (-20.8, 2.4), (-18, 1.7), (-15.2, 1.9)]):
                x = s * (3.7 + k * 0.36)
                e.caja(h, [x - 0.55, y - 2.9 - al, z + dz], [1.1, al, 1.3], hueso)
        # mandíbula
        e.bone("mandibula", [0, y - 2.6, z - 4], h, [16, 0, 0])
        m = "mandibula"
        q = escamas(y - 7, y - 1, ancho=5, alto=4, panza=(3.2, y - 4.2))
        e.redonda(m, [-6, y - 6.0, z - 13], [12, 3.4, 11], q, r=1.4, g={"*": 0.6, "n": 0, "u": 0})
        e.redonda(m, [-4.0, y - 5.8, z - 25.6], [8, 2.8, 13.4], q, r=1.2, g={"*": 0.6, "s": 0, "u": 0})
        # la garganta arde
        e.bone("garganta", [0, y - 3, z - 6], m)
        e.caja("garganta", [-3.1, y - 3.2, z - 24], [6.2, 0.7, 18], lambda w: fijo(mix((120, 30, 170), BRILLO2, clamp((w.z - (z - 24)) / 18) ** 1.5)))
        for s in (-1, 1):
            for k, (dz, al) in enumerate([(-24.8, 2.6), (-21.8, 1.7), (-19, 2.2), (-16.2, 1.6)]):
                x = s * (3.2 + k * 0.36)
                e.caja(m, [x - 0.5, y - 3.0, z + dz], [1.0, al, 1.2], hueso)
            e.caja(m, [s * 3.6 - 0.8, y - 7.6, z - 12], [1.6, 3.4, 2.0], hueso, [34, 0, s * 12])
        e.caja(m, [-0.9, y - 8.8, z - 23], [1.8, 4.2, 2.2], hueso, [38, 0, 0], [0, y - 5, z - 22])

    def ojo(self, y0, z0):
        def f(p):
            if p.cara in ("up", "down", "north", "south"):
                return HONDO
            a, b = (p.z - z0) / 5.6, (p.y - y0) / 3.0
            if b > 0.42 + 0.60 * a or b < 0.14 or a < 0.06 or a > 0.94:
                return HONDO
            return fijo((34, 6, 48)) if abs(a - 0.52) < 0.09 else fijo(mix(BRILLO, BRILLO2, b))
        return f

    def cuerno_largo(self, h, x, y, z, s, tramos):
        """Tramos en cadena (largo, grueso, cuánto sube, cuánto se abre): cada uno sale de la punta del anterior."""
        e = self.e
        total, va = sum(t[0] for t in tramos), 0.0
        for largo, g, sube, abre in tramos:
            a, b = math.radians(sube), math.radians(abre)
            z0, z1 = z - va, z - va + total
            e.caja(h, [x - g / 2, y - g / 2, z - 0.6], [g, g, largo + 1.0], cuerno(z0, z1), [sube, s * abre, 0], [x, y, z])
            x += s * largo * math.sin(b) * math.cos(a)
            y += largo * math.sin(a)
            z += largo * math.cos(b) * math.cos(a)
            va += largo

    def cola(self):
        e = self.e
        anchos = [16.5, 14.4, 12.2, 10.2, 8.4, 6.8, 5.4, 4.0]
        rot = [-16, -10, -4, 6, 10, 10, 8, 6]
        padre, y, z = "cadera", 40.0, 37.0
        for i, a in enumerate(anchos):
            n = f"cola{i + 1}"
            e.bone(n, [0, y, z], padre, [rot[i], 0, 0])
            self.tramo(n, z - 1.5, 13.5, a, a * 0.96, y, venas=0.04 if i < 4 else 0)
            self.pua(n, 0, y + a * 0.44, z + 5.5, max(3.2, 7.4 - i * 0.62), max(1.4, 2.9 - i * 0.2), 50)
            if i in (1, 3, 5):
                for s in (-1, 1):
                    self.cuerno_largo(n, s * a * 0.46, y, z + 5, s, [(4.2, 1.7, 6, 52), (3.4, 1.0, 6, 30)])
            padre, z = n, z + 12
        # la punta: una hoja de cristal
        e.bone("hoja", [0, y, z], padre)
        padre = "hoja"
        e.caja(padre, [-0.7, y - 5.6, z - 1], [1.4, 11.2, 9], cristal(y - 9, y + 6), [0, 0, 0])
        e.caja(padre, [-0.6, y - 3.6, z + 8], [1.2, 7.2, 6], cristal(y - 9, y + 6))
        e.caja(padre, [-0.5, y - 1.6, z + 14], [1.0, 3.2, 5], cristal(y - 9, y + 6))
        e.caja(padre, [-3.6, y - 0.6, z], [7.2, 1.2, 8], cristal(y - 9, y + 6))

    # ------------------------------------------------------------ alas
    def tela(self, dentro, x0, z0, sube):
        """El dibujo de la membrana: dentro(x, z) -> (0 orilla de afuera .. 1 junto al hueso) o None."""
        def f(p):
            d = dentro(p.x, p.z)
            if d is None:
                return None
            u, v = math.floor(p.x * 2), math.floor(p.z * 2)
            c = mix(TELA2, TELA, clamp(d * 1.25))
            if d < 0.05:
                return fijo(mix(TELA2, BRILLO, 0.55))
            # venas que salen del hueso
            q = math.sin(p.x * 0.55 + math.sin(p.z * 0.22) * 2.2)
            if q > 0.93:
                c = mix(c, BRILLO, 0.42 * (1 - d * 0.5))
            elif azar(u // 2, v // 3, 7) < 0.18:
                c = luz(c, -0.16)
            return fijo(c) if d < 0.35 else c
        return f

    def ala(self, s, l):
        e = self.e
        P = lambda a: s * a  # noqa: E731

        def caja(h, x, y, z, w, hh, d, pin, rot=None, piv=None):
            """x = distancia desde el lomo hacia afuera (sirve para las dos alas)."""
            e.redonda(h, [x if s > 0 else -x - w, y, z], [w, hh, d], pin, r=min(hh, d) * 0.2, g=0.4, lados="udns", rotation=rot, pivot=piv)

        Y, Z = 49.0, -9.0
        X0, X1, X2 = 10.0, 41.0, 82.0        # hombro, codo, muñeca
        e.bone(f"ala_{l}", [P(X0), Y, Z], "pecho", [0, s * 14, -s * 34])
        e.bone(f"ala2_{l}", [P(X1), Y, Z], f"ala_{l}", [0, 0, s * 12])
        e.bone(f"ala3_{l}", [P(X2), Y, Z], f"ala2_{l}", [0, 0, s * 16])
        br = escamas(Y - 3, Y + 4)
        caja(f"ala_{l}", X0 - 3, Y - 3.2, Z - 3.4, X1 - X0 + 4, 6.4, 6.8, br)
        caja(f"ala2_{l}", X1 - 2, Y - 2.4, Z - 2.6, X2 - X1 + 3, 4.8, 5.2, br)
        # codo y muñeca, con sus espolones
        self.cuerno_largo(f"ala2_{l}", P(X1 + 1), Y + 1.5, Z - 2, s, [(6, 2.2, 30, 20), (5, 1.3, 14, 10)])
        e.caja(f"ala3_{l}", [P(X2) - 1.2, Y - 1.2, Z - 8.5], [2.4, 2.4, 7], hueso, [-24, -s * 26, 0], [P(X2), Y, Z])
        # tela 1: del cuerpo al codo; tela 2: del codo a la muñeca. Por detrás terminan en curvas entre los dedos.
        L1, L2 = 46.0, 57.0

        def borde(x, a, b, la, lb, hondo):
            t = clamp((x - a) / (b - a))
            return la + (lb - la) * t - hondo * math.sin(math.pi * t)

        def tela1(x, z):
            x, z = abs(x), z - Z
            m = borde(x, X0 - 2, X1, 32, L1, 6)
            return None if x < X0 - 2 or x > X1 + 0.3 or z < 0 or z > m else 1 - z / m

        def tela2(x, z):
            x, z = abs(x), z - Z
            m = borde(x, X1, X2, L1, L2, 8)
            return None if x < X1 - 0.3 or x > X2 + 0.3 or z < 0 or z > m else 1 - z / m

        for a, b, x in ((f"tela_{l}", f"ala_{l}", X0), (f"tela2_{l}", f"ala2_{l}", X1), (f"tela3_{l}", f"ala3_{l}", X2)):
            e.bone(a, [P(x), Y, Z], b)
        e.lamina(f"tela_{l}", [P(X0 - 2) if s > 0 else -X1 - 0.3, Y, Z], [X1 - X0 + 2.3, 0, 47], self.tela(tela1, X0, Z, 1), grosor=0.3)
        e.lamina(f"tela2_{l}", [X1 - 0.3 if s > 0 else -X2 - 0.3, Y, Z], [X2 - X1 + 0.6, 0, 58], self.tela(tela2, X1, Z, 1), grosor=0.3)
        # el dedo que separa las dos telas
        caja(f"ala2_{l}", X1 - 1.1, Y - 0.9, Z + 1, 2.2, 1.8, L1 - 2, br)
        # tela 3: el abanico de la mano
        dedos = [(4, 72), (30, 69), (59, 61), (90, L2)]

        def tela3(x, z):
            x, z = abs(x) - X2, z - Z
            r, a = math.hypot(x, z), math.degrees(math.atan2(z, x))
            if a < dedos[0][0] or a > 90.6 or r < 0.5:
                return None if r > 3 else 1.0
            for (a0, r0), (a1, r1) in zip(dedos, dedos[1:]):
                if a <= a1 + 0.6:
                    t = clamp((a - a0) / (a1 - a0))
                    m = r0 + (r1 - r0) * t - 14 * math.sin(math.pi * t) ** 0.8
                    return None if r > m else 1 - r / m
            return None

        e.lamina(f"tela3_{l}", [X2 if s > 0 else -X2 - 73, Y, Z], [73, 0, 63], self.tela(tela3, X2, Z, 1), grosor=0.3)
        for a, r in dedos:
            for k, (q0, q1, g) in enumerate([(0, 0.5, 2.4), (0.48, 1.0, 1.5)]):
                caja(f"ala3_{l}", X2 + r * q0, Y - g / 2, Z - g / 2, r * (q1 - q0), g, g, br if k == 0 else hueso, [0, -s * a, 0], [P(X2), Y, Z])

    # ------------------------------------------------------------ patas
    def patas(self):
        e = self.e
        for s, l in ((-1, "r"), (1, "l")):
            # delantera
            x = s * 14.5
            e.bone(f"brazo_{l}", [x, 40, -9], "pecho", [16, 0, -s * 5])
            e.redonda(f"brazo_{l}", [x - 4.6, 19.5, -13.6], [9.2, 23.5, 10.4], escamas(22, 44), r=1.8, g=1.0)
            e.bone(f"brazo2_{l}", [x, 20.5, -8], f"brazo_{l}", [-34, 0, 0])
            e.redonda(f"brazo2_{l}", [x - 3.5, 0.5, -11.8], [7, 22, 7.6], escamas(6, 28), r=1.4, g=0.7)
            self.cuerno_largo(f"brazo2_{l}", x, 17, -5, s, [(6, 2.4, 18, 6), (5, 1.4, 30, 4)])
            e.bone(f"mano_{l}", [x, 0.5, -8], f"brazo2_{l}", [24, 0, s * 5])
            self.pie(f"mano_{l}", x, 0.5, -8, 9.2, 9.6, 3)
            # trasera
            x = s * 11.5
            e.bone(f"pierna_{l}", [x, 40, 30], "cadera", [-20, 0, -s * 4])
            e.redonda(f"pierna_{l}", [x - 5.8, 18.5, 21.5], [11.6, 25, 17], escamas(18, 46), r=2.6, g=1.4)
            e.bone(f"pierna2_{l}", [x, 21, 26], f"pierna_{l}", [52, 0, 0])
            e.redonda(f"pierna2_{l}", [x - 4, 5, 22.0], [8, 18, 9], escamas(4, 24), r=1.6, g=0.8)
            e.bone(f"tobillo_{l}", [x, 7, 27], f"pierna2_{l}", [-62, 0, 0])
            e.redonda(f"tobillo_{l}", [x - 2.8, -5, 24], [5.6, 13, 5.8], escamas(-6, 10), r=1.2, g=0.5)
            self.cuerno_largo(f"tobillo_{l}", x, 5, 29, s, [(5, 1.9, 24, 6), (4, 1.1, 34, 2)])
            e.bone(f"pie_{l}", [x, -5, 27], f"tobillo_{l}", [25, 0, s * 4])
            self.pie(f"pie_{l}", x, -5, 27, 10.0, 10.5, 3)

    def pie(self, h, x, y, z, ancho, largo, dedos):
        """Palma con dedos abiertos y garras. (x, y, z) es el tobillo; el piso queda 4.6 más abajo."""
        e = self.e
        e.redonda(h, [x - ancho / 2, y - 4.6, z - largo * 0.55], [ancho, 4.4, largo * 0.95], escamas(y - 6, y + 1), r=1.2, g=0.6, lados="uew")
        for k in range(dedos):
            a = (k - (dedos - 1) / 2) * 20
            px, pz = x + (k - (dedos - 1) / 2) * ancho * 0.36, z - largo * 0.5
            piv = [px, y - 2.6, pz]
            e.redonda(h, [px - 1.5, y - 4.6, pz - 6], [3, 3.6, 6.6], escamas(y - 6, y), r=0.8, g=0.4, lados="u", rotation=[0, -a * 1.0, 0], pivot=piv)
            e.caja(h, [px - 0.9, y - 4.4, pz - 10.4], [1.8, 2.0, 5], hueso, [0, -a * 1.0, 0], piv)
        e.caja(h, [x - 0.9, y - 4.4, z + largo * 0.35], [1.8, 2.0, 4], hueso)

    def hacer(self):
        self.tronco()
        self.cuello()
        self.cabeza()
        self.cola()
        for s, l in ((-1, "r"), (1, "l")):
            self.ala(s, l)
        self.patas()


if __name__ == "__main__":
    sal = sys.argv[1] if len(sys.argv) > 1 else os.path.join(AQUI, "..", "recursos")
    d = Dragon()
    d.hacer()
    g, t = d.e.build(os.path.join(sal, "geo", "dragon_end.geo.json"), os.path.join(sal, "textures", "dragon_end.png"))
    # lo que brilla en la oscuridad (ver GeoLoader del Core)
    LUZ = {"cristales": 0.55, "ojos": 1.0, "garganta": 0.9, "hoja": 0.45, "tela_l": 0.16, "tela_r": 0.16, "tela2_l": 0.16, "tela2_r": 0.16, "tela3_l": 0.20, "tela3_r": 0.20}
    ruta = os.path.join(sal, "geo", "dragon_end.geo.json")
    j = json.load(open(ruta))
    j["minecraft:geometry"][0]["axelis_luz"] = [{"bone": k, "fuerza": v} for k, v in LUZ.items()]
    json.dump(j, open(ruta, "w"))
    os.makedirs(os.path.join(sal, "animations"), exist_ok=True)
    with open(os.path.join(sal, "animations", "dragon_end.animation.json"), "w") as f:
        json.dump({"format_version": "1.8.0", "animations": {"quieto": {"loop": True, "animation_length": 1, "bones": {}}}}, f)
    print("dragón:", len(d.e.items), "piezas,", len(d.e.bones), "huesos, textura", t)
