"""El taller de los modelos grandes de End Update: cajas puestas una por una y pintadas píxel por píxel.

Lo que tiene de distinto (contra spiritlings/herramientas/modelado.py):
  * **Paletas cortas** (rampas de 7-9 tonos, de la sombra fría a la luz cálida). Nadie pinta con un color suelto: se pinta con un *tono*
    entre 0 y 1 y la rampa lo vuelve color, así todo el modelo comparte los mismos colores y se ve pintado a mano, sin granito.
  * **Sombra de rincón de verdad**: antes de pintar se calcula cuánto cielo ve cada píxel (sombra.c), y eso oscurece bajo las placas,
    entre los dedos, detrás de los cuernos... Los pintores también la pueden leer (el óxido sale donde se junta el agua).
  * Las caras que quedan metidas dentro de otra pieza se quitan solas.
  * Dos texturas: la normal y la de **lo que brilla** (grietas, ojos, cristales), que el juego dibuja encima a plena luz.

Medidas en unidades de Blockbench; el frente mira a -z, y hacia arriba. Giros [x, y, z] en grados como en Blockbench; con y hacia arriba:
x positivo levanta lo que está atrás; y positivo lleva lo de atrás hacia +x; z positivo inclina lo de arriba hacia +x.
"""
import ctypes
import json
import math
import os
import subprocess

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
CARAS = ("up", "down", "north", "south", "east", "west")
TAMANOS = ((128, 128), (256, 128), (256, 256), (512, 256), (512, 512), (1024, 512), (1024, 1024), (2048, 1024))
# (eje a lo ancho, ¿al revés?, eje a lo alto, ¿al revés?), igual que en modelado.py (calibrado con el visor del Core)
MAPA = {"north": (0, False, 1, True), "south": (0, True, 1, True), "east": (2, False, 1, True), "west": (2, True, 1, True), "up": (0, False, 2, True), "down": (0, False, 2, True)}
CLAVE = {"north": "north", "south": "south", "up": "up", "down": "down", "east": "west", "west": "east"}
NORMAL = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}


def giro(r):
    """Matriz (y hacia arriba) de un giro de Blockbench."""
    if not r:
        return np.eye(3)
    x, y, z = -math.radians(r[0]), math.radians(r[1]), -math.radians(r[2])
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Z @ Y @ X


def grados(M):
    """Al revés: los grados [x, y, z] de Blockbench de una matriz."""
    y = math.asin(max(-1, min(1, -M[2, 0])))
    x = math.atan2(M[2, 1], M[2, 2])
    z = math.atan2(M[1, 0], M[0, 0])
    return [-math.degrees(x), math.degrees(y), -math.degrees(z)]


# ------------------------------------------------------------------------------------------------ azar que siempre sale igual
def azar(*k):
    """0..1 a partir de enteros (números o arreglos)."""
    h = np.uint32(2166136261)
    with np.errstate(over="ignore"):
        for v in k:
            h = (h ^ np.asarray(v).astype(np.int64).astype(np.uint32)) * np.uint32(16777619)
            h = h ^ (h >> np.uint32(13))
        h = h * np.uint32(1274126177)
        h = h ^ (h >> np.uint32(16))
        h = h * np.uint32(2246822519)
        h = h ^ (h >> np.uint32(15))
    return h.astype(np.float64) / 4294967295.0


def nube(x, y, z, tam, s=0):
    """Ruido suave en el espacio."""
    x, y, z = np.asarray(x) / tam, np.asarray(y) / tam, np.asarray(z) / tam
    i, j, k = np.floor(x), np.floor(y), np.floor(z)
    a, b, c = x - i, y - j, z - k
    a, b, c = a * a * (3 - 2 * a), b * b * (3 - 2 * b), c * c * (3 - 2 * c)
    r = 0
    for di in (0, 1):
        for dj in (0, 1):
            for dk in (0, 1):
                r = r + azar(i + di, j + dj, k + dk, s) * (a if di else 1 - a) * (b if dj else 1 - b) * (c if dk else 1 - c)
    return r


def celdas(x, y, z, tam, s=0, revuelto=0.8):
    """Escamas irregulares: para cada punto, (distancia a la orilla, número de escama, dirección desde su centro)."""
    x, y, z = np.asarray(x) / tam[0], np.asarray(y) / tam[1], np.asarray(z) / tam[2]
    # hileras alternadas, para que se encimen como tejas
    x = x + 0.5 * (np.floor(y) % 2)
    i, j, k = np.floor(x), np.floor(y), np.floor(z)
    f1 = np.full(x.shape, 9.0)
    f2 = np.full(x.shape, 9.0)
    n = np.zeros(x.shape)
    d = [np.zeros(x.shape) for _ in range(3)]
    for a in (-1, 0, 1):
        for b in (-1, 0, 1):
            for c in (-1, 0, 1):
                p, q, r = i + a, j + b, k + c
                e = [p + 0.5 + (azar(p, q, r, s, 1) - 0.5) * revuelto - x, q + 0.5 + (azar(p, q, r, s, 2) - 0.5) * revuelto - y, r + 0.5 + (azar(p, q, r, s, 3) - 0.5) * revuelto - z]
                g = np.sqrt(e[0] ** 2 + e[1] ** 2 + e[2] ** 2)
                m = g < f1
                f2 = np.where(m, f1, np.minimum(f2, g))
                f1 = np.where(m, g, f1)
                n = np.where(m, azar(p, q, r, s, 4), n)
                for t in range(3):
                    d[t] = np.where(m, -e[t], d[t])
    return f2 - f1, n, d


def rayon(P, sem, n, largo=(4, 11)):
    """Rayones de batalla en una cara: (marca, orilla de luz), dibujados como líneas quebradas de un píxel."""
    a = np.zeros((P.nv, P.nu), bool)
    r = np.random.RandomState(sem)
    for _ in range(n):
        u, v = r.uniform(0, P.nu), r.uniform(0, P.nv)
        g = r.uniform(0, math.pi)
        for _ in range(int(r.uniform(*largo))):
            if 0 <= u < P.nu and 0 <= v < P.nv:
                a[int(v), int(u)] = True
            u += math.cos(g)
            v += math.sin(g)
            if r.rand() < 0.2:
                g += r.uniform(-0.9, 0.9)
    b = np.zeros_like(a)
    b[1:, :] |= a[:-1, :]
    return a, b & ~a


class P:
    """Lo que un pintor sabe de la cara que le toca (todo en arreglos de alto x ancho; la fila 0 es la de arriba en la textura)."""


class Pintura:
    """rampa (nombre), tono 0..1, brilla 0..1, hueco (sin píxel) y liso (sin sombras encima)."""

    def __init__(self, p, rampa, tono):
        self.rampa = np.full((p.nv, p.nu), rampa, dtype=object)
        self.tono = np.broadcast_to(np.asarray(tono, float), (p.nv, p.nu)).copy()
        self.brilla = np.zeros((p.nv, p.nu))
        self.hueco = np.zeros((p.nv, p.nu), bool)
        self.liso = np.zeros((p.nv, p.nu))

    def pon(self, donde, rampa=None, tono=None, brilla=None, liso=None):
        donde = np.broadcast_to(donde, self.tono.shape)
        if rampa is not None:
            self.rampa[donde] = rampa
        for n, v in (("tono", tono), ("brilla", brilla), ("liso", liso)):
            if v is not None:
                getattr(self, n)[donde] = np.broadcast_to(np.asarray(v, float), self.tono.shape)[donde]
        return self


class Escultor:
    def __init__(self, ident, rampas, D=2):
        self.ident, self.D = ident, D
        self.rampas = {k: np.array(v, float) for k, v in rampas.items()}
        self.bones, self.mapa, self.items = [], {}, []
        self.luz = 0.20          # cuánto aclara mirar al cielo
        self.rincon = 0.62       # cuánto oscurece un rincón
        self.retoque = None      # retoque(p, q, nivel): lo que se pinta encima de todo (heridas); p.m son las medidas del modelo sin girar
        self.niveles = 1

    # ---------------------------------------------------------------- piezas
    def bone(self, name, pivot, parent=None, rot=None):
        b = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
        if parent:
            b["parent"] = parent
        if rot and any(rot):
            b["rotation"] = [round(float(v), 3) for v in rot]
        b["cubes"] = []
        self.bones.append(b)
        self.mapa[name] = b
        return name

    def caja(self, h, o, t, pintor, rot=None, piv=None, caras=None, sombra=True):
        """Caja por esquina y tamaño."""
        # cada pieza crece una nada distinta: así dos caras al ras no parpadean
        k = 0.010 * (len(self.items) % 7)
        o, t = [float(v) - k for v in o], [float(v) + 2 * k for v in t]
        self.items.append({"h": h, "o": o, "t": t, "p": pintor, "rot": list(rot) if rot and any(rot) else None,
                           "piv": [float(v) for v in piv] if piv is not None else [o[i] + t[i] / 2 for i in range(3)], "caras": tuple(caras or CARAS), "lam": False, "sombra": sombra})
        return self.items[-1]

    def cen(self, h, c, t, pintor, rot=None, caras=None, piv=None):
        """Caja por centro y tamaño (gira sobre su centro)."""
        return self.caja(h, [c[i] - t[i] / 2 for i in range(3)], t, pintor, rot, piv if piv is not None else c, caras)

    def lamina(self, h, o, t, pintor, rot=None, piv=None, grosor=0.2):
        eje = [i for i in range(3) if t[i] == 0][0]
        o, t = list(o), list(t)
        o[eje] -= grosor / 2
        t[eje] = grosor
        c = self.caja(h, o, t, pintor, rot, piv, [("east", "west"), ("up", "down"), ("north", "south")][eje], sombra=False)
        c["lam"] = True
        return c

    def tramo(self, h, a, b, ancho, alto, pintor, gira=0, mas=0.4, caras=None):
        """Una caja de `a` a `b` (a lo largo de su z local). ancho/alto: su sección. gira: alrededor de su eje."""
        a, b = np.array(a, float), np.array(b, float)
        d = b - a
        l = float(np.linalg.norm(d))
        d /= l
        # z local -> d: primero sube (x), luego abre (y)
        y = math.degrees(math.atan2(d[0], d[2]))
        x = math.degrees(math.asin(max(-1, min(1, d[1]))))
        M = giro([x, y, 0]) @ giro([0, 0, gira]) if gira else giro([x, y, 0])
        c = (a + b) / 2
        return self.caja(h, [c[0] - ancho / 2, c[1] - alto / 2, c[2] - l / 2 - mas / 2], [ancho, alto, l + mas], pintor, grados(M), c, caras)

    def curva(self, h, a, tramos, pintor, s=1, gira=0, mas=0.6, punta=True):
        """Cuerno o garra: tramos en cadena (largo, grueso, cuánto sube, cuánto se abre). pintor(t0, t1) -> pintor. Devuelve la punta."""
        if punta and len(tramos) > 1:
            # el último se parte en dos para que acabe en punta
            l, g, x, y = tramos[-1][:4]
            dx, dy = (x - tramos[-2][2]) * 0.5, (y - tramos[-2][3]) * 0.5
            tramos = list(tramos[:-1]) + [(l * 0.58, g, x, y), (l * 0.52, g * 0.52, x + dx, y + dy)]
        a = np.array(a, float)
        total, va = sum(t[0] for t in tramos), 0.0
        for t in tramos:
            l, g, sube, abre = t[:4]
            alto = t[4] if len(t) > 4 else g
            x, y = math.radians(sube), math.radians(abre)
            d = np.array([s * math.sin(y) * math.cos(x), math.sin(x), math.cos(y) * math.cos(x)])
            b = a + d * l
            self.tramo(h, a, b, g, alto, pintor(va / total, (va + l) / total), gira, mas)
            a, va = b, va + l
        return a

    # ---------------------------------------------------------------- sombra
    def _mundo(self):
        """Matriz de cada hueso en reposo (y hacia arriba)."""
        r = {}

        def de(n):
            if n in r:
                return r[n]
            b = self.mapa[n]
            R, T = de(b["parent"]) if b.get("parent") else (np.eye(3), np.zeros(3))
            M, p = giro(b.get("rotation")), np.array(b["pivot"])
            r[n] = (R @ M, T + R @ (p - M @ p))
            return r[n]

        for b in self.bones:
            de(b["name"])
        return r

    def _so(self):
        so = "/tmp/sombra_%d.so" % int(os.path.getmtime(os.path.join(AQUI, "sombra.c")))
        if not os.path.exists(so):
            subprocess.run(["gcc", "-O3", "-march=native", "-ffast-math", "-fopenmp", "-shared", "-fPIC", os.path.join(AQUI, "sombra.c"), "-o", so, "-lm"], check=True)
        return ctypes.CDLL(so)

    def px(self, v):
        return max(1, int(math.ceil(v * self.D - 0.15)))

    def build(self, geo_path, png_path, brillo_path=None, rayos=48, lejos=9.0, extra=None):
        """Con `niveles` > 1 salen además _1, _2... de las dos texturas (el mismo modelo, cada vez más lastimado)."""
        mundo = self._mundo()
        huesos = {b["name"]: i for i, b in enumerate(self.bones)}
        cajas, hu, idx = [], [], {}
        for i, it in enumerate(self.items):
            R, T = mundo[it["h"]]
            M = giro(it["rot"])
            c = np.array([it["o"][k] + it["t"][k] / 2 for k in range(3)])
            piv = np.array(it["piv"])
            it["M"], it["c"] = R @ M, T + R @ (piv + M @ (c - piv))
            if it["sombra"]:
                idx[i] = len(cajas)
                cajas.append(np.concatenate([it["c"], it["M"].ravel(), np.array(it["t"]) / 2]))
                hu.append(huesos[it["h"]])
        # los píxeles de todas las caras
        caras = []
        for i, it in enumerate(self.items):
            n = [self.px(v) for v in it["t"]]
            for cara in (it["caras"][:1] if it["lam"] else it["caras"]):
                ax, rx, ay, ry = MAPA[cara]
                w, h = n[ax], n[ay]
                u, v = np.meshgrid(np.arange(w), np.arange(h))
                p = P()
                p.cara, p.nu, p.nv, p.it, p.i = cara, w, h, it, i
                p.u, p.v = (w - 1 - u if rx else u), (h - 1 - v if ry else v)          # contados hacia donde crecen los ejes
                L = np.zeros((h, w, 3))
                L[..., ax] = (p.u + 0.5) / w - 0.5
                L[..., ay] = (p.v + 0.5) / h - 0.5
                q = 3 - ax - ay
                L[..., q] = 0.5 * NORMAL[cara][q]
                L = L * np.array(it["t"])
                p.lx, p.ly, p.lz = L[..., 0], L[..., 1], L[..., 2]
                p.sx, p.sy, p.sz = it["t"]
                p.x, p.y, p.z = p.lx + it["o"][0] + p.sx / 2, p.ly + it["o"][1] + p.sy / 2, p.lz + it["o"][2] + p.sz / 2
                p.N = it["M"] @ np.array(NORMAL[cara], float)
                W = L @ it["M"].T + it["c"]
                p.wx, p.wy, p.wz = W[..., 0], W[..., 1], W[..., 2]
                p.W = W
                caras.append(p)
        pos = np.concatenate([p.W.reshape(-1, 3) for p in caras]).astype(np.float32).copy()
        nor = np.concatenate([np.repeat(p.N[None], p.nu * p.nv, 0) for p in caras]).astype(np.float32).copy()
        de = np.concatenate([np.full(p.nu * p.nv, idx.get(p.i, -1), np.int32) for p in caras])
        C = np.array(cajas, np.float32)
        # sombra.c lee: centro(3), matriz(9, por renglones), medias medidas(3)
        ao, tap = np.zeros(len(pos), np.float32), np.zeros(len(pos), np.uint8)
        f = lambda a: a.ctypes.data_as(ctypes.c_void_p)  # noqa: E731
        hu = np.array(hu, np.int32)
        self._so().sombra(len(C), f(C), f(hu), len(pos), f(pos), f(nor), f(de), rayos, ctypes.c_float(lejos), f(ao), f(tap))
        k, vivas = 0, []
        for p in caras:
            n = p.nu * p.nv
            p.ao, p.tap = ao[k:k + n].reshape(p.nv, p.nu).astype(float), tap[k:k + n].reshape(p.nv, p.nu)
            k += n
            if p.it["lam"]:
                p.ao[:] = 1
            elif ((p.tap & 1) > 0).all():
                continue
            # los píxeles metidos en otra pieza toman la sombra de su vecino (para que no quede una raya negra en la junta)
            vivas.append(p)
        rects = [(p.nu, p.nv) for p in vivas]
        for tw, th in TAMANOS:
            lugar = self._acomodar(rects, tw, th)
            if lugar:
                break
        else:
            raise ValueError("no cabe la textura")
        con_brillo, uvs = set(), {}
        for p, (u, v) in zip(vivas, lugar):
            uvs.setdefault(p.i, {})[CLAVE[p.cara]] = {"uv": [u, v], "uv_size": [p.nu, p.nv]}
            if p.it["lam"]:
                otra = p.it["caras"][1]
                du, dv = MAPA[otra][1] != MAPA[p.cara][1], MAPA[otra][3] != MAPA[p.cara][3]
                uvs[p.i][CLAVE[otra]] = {"uv": [u + (p.nu if du else 0), v + (p.nv if dv else 0)], "uv_size": [-p.nu if du else p.nu, -p.nv if dv else p.nv]}
        os.makedirs(os.path.dirname(png_path), exist_ok=True)
        for nivel in range(self.niveles):
            self._pintar(vivas, lugar, mundo, tw, th, con_brillo, nivel, png_path, brillo_path)
        self._guardar(geo_path, uvs, None, tw, th, extra)
        if brillo_path:
            self._guardar(geo_path.replace(".geo.json", "_brillo.geo.json"), uvs, con_brillo, tw, th, None)
        return {"piezas": len(self.items), "caras": len(vivas), "quitadas": len(caras) - len(vivas), "textura": (tw, th), "brillan": len(con_brillo), "uso": round(sum(a * b for a, b in rects) / tw / th, 2)}

    def _pintar(self, vivas, lugar, mundo, tw, th, con_brillo, nivel, png_path, brillo_path):
        from PIL import Image
        self.nivel = nivel
        img = np.zeros((th, tw, 4), np.uint8)
        bri = np.zeros((th, tw, 4), np.uint8)
        for p, (u, v) in zip(vivas, lugar):
            q = p.it["p"](p)
            if self.retoque and nivel:
                R, T = mundo[p.it["h"]]
                p.m = (p.W - T) @ R
                self.retoque(p, q, nivel)
            sombra = (np.clip(p.ao, 0, 1) - 0.80) * self.rincon + p.N[1] * self.luz * 0.5
            tono = np.clip(q.tono + sombra * (1 - q.liso), 0, 0.999)
            col = np.zeros((p.nv, p.nu, 3))
            for r in set(q.rampa.ravel()):
                m = q.rampa == r
                R = self.rampas[r]
                col[m] = R[(tono[m] * len(R)).astype(int)]
            img[v:v + p.nv, u:u + p.nu, :3] = np.clip(col, 0, 255)
            img[v:v + p.nv, u:u + p.nu, 3] = np.where(q.hueco, 0, 255)
            if (q.brilla > 0).any():
                con_brillo.add(p.i)
                bri[v:v + p.nv, u:u + p.nu, :3] = 255 * np.clip(col / 255, 0, 1) ** 1.8 * (np.clip(q.brilla, 0, 1) * ~q.hueco)[..., None]   # más saturado: se suma a lo de abajo
                bri[v:v + p.nv, u:u + p.nu, 3] = np.where((q.brilla > 0) & ~q.hueco, 255, 0)
        fin = "_%d.png" % nivel if nivel else ".png"
        Image.fromarray(img).save(png_path.replace(".png", fin), optimize=True)
        if brillo_path:
            Image.fromarray(bri).save(brillo_path.replace(".png", fin), optimize=True)

    def _guardar(self, ruta, uvs, solo, tw, th, extra):
        for b in self.bones:
            b["cubes"] = []
        for i, it in enumerate(self.items):
            if i not in uvs or solo is not None and i not in solo:
                continue
            c = {"origin": [round(v, 3) for v in it["o"]], "size": [round(v, 3) for v in it["t"]], "uv": uvs[i]}
            if it["rot"]:
                c["rotation"] = [round(v, 2) for v in it["rot"]]
                c["pivot"] = [round(v, 3) for v in it["piv"]]
            self.mapa[it["h"]]["cubes"].append(c)
        g = {"description": {"identifier": self.ident, "texture_width": tw, "texture_height": th}, "bones": [{k: v for k, v in b.items() if k != "cubes" or v} for b in self.bones]}
        g.update(extra or {})
        os.makedirs(os.path.dirname(ruta), exist_ok=True)
        with open(ruta, "w", encoding="utf-8") as fh:
            json.dump({"format_version": "1.12.0", "minecraft:geometry": [g]}, fh, separators=(",", ":"))

    @staticmethod
    def _acomodar(rects, tw, th):
        orden = sorted(range(len(rects)), key=lambda k: (-rects[k][1], -rects[k][0]))
        pos, x, y, alto = [None] * len(rects), 0, 0, 0
        for k in orden:
            w, h = rects[k]
            if w > tw:
                return None
            if x + w > tw:
                x, y, alto = 0, y + alto, 0
            if y + h > th:
                return None
            pos[k] = (x, y)
            x, alto = x + w, max(alto, h)
        return pos
