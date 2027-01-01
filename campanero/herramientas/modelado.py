"""Modelado fino: modelos de Blockbench (.geo.json) hechos «a mano» desde Python.

A diferencia de `Creature` (del Core), aquí:
  * la textura lleva **2 píxeles por cada unidad** del modelo (el doble de detalle),
  * cada cara de cada caja tiene su propio pedazo de textura y se pinta sabiendo **en qué punto del modelo** cae cada píxel
    (así una panza, una raya o una sombra siguen de una caja a la de al lado sin cortarse),
  * hay **láminas**: piezas planas con la silueta recortada (alas, aletas, hojas, llamas, orejas), que se ven por los dos lados,
  * y `redonda(...)`: una caja con «tapas» más chicas en sus caras, para que la silueta no sea un ladrillo.

El frente del modelo mira a -z, y hacia arriba; medidas en unidades de Blockbench (16 = un bloque).

Un pintor es una función `pintar(p)` que devuelve un color (r, g, b), (r, g, b, a) o None (transparente). `p` trae:
    p.cara            "up" "down" "north" (frente) "south" (atrás) "east" (+x) "west" (-x)
    p.x p.y p.z       el punto del modelo (centro del píxel), antes de girar la caja
    p.ix p.iy p.iz    el número de píxel a lo largo de cada eje, desde el lado menor (iy = 0 es abajo, iz = 0 es el frente)
    p.nx p.ny p.nz    cuántos píxeles mide la caja en cada eje
En una lámina: p.a, p.b (píxel a lo ancho y a lo alto, contados hacia donde crecen los ejes) y p.na, p.nb.
"""
import json
import math
import os
import random

# qué tanto se aclara u oscurece cada cara (sombra pintada, como en las texturas hechas a mano)
SOMBRA = {"up": 1.08, "down": 0.76, "north": 1.0, "south": 0.88, "east": 0.93, "west": 0.93}
TAMANOS = ((128, 128), (256, 256), (512, 256), (512, 512), (1024, 512))

# Para cada cara (por su lugar en el modelo: "east" es la de +x): (eje que recorre la textura a lo ancho, ¿al revés?, eje a lo alto,
# ¿al revés?). Calibrado con el visor del Core: un cubo pintado según el punto del modelo se ve continuo en sus aristas.
MAPA = {
    "north": ("x", False, "y", True),
    "south": ("x", True, "y", True),
    "east": ("z", False, "y", True),
    "west": ("z", True, "y", True),
    "up": ("x", False, "z", True),
    "down": ("x", False, "z", True),
}
# En el archivo, la cara de +x se llama "west" y la de -x "east" (Blockbench guarda estos modelos con la x al revés).
CLAVE = {"north": "north", "south": "south", "up": "up", "down": "down", "east": "west", "west": "east"}


class Punto:
    __slots__ = ("cara", "x", "y", "z", "ix", "iy", "iz", "nx", "ny", "nz", "a", "b", "na", "nb")


class Escultor:
    def __init__(self, ident, seed=1, densidad=2, ruido=4):
        self.ident = ident
        self.D = densidad
        self.bones = []
        self.items = []  # (cubo, origen, tamaño, pintar, caras, lámina?)
        self.rnd = random.Random(seed)
        self.ruido = ruido
        self.brilla = []   # huesos que siempre se ven encendidos (axelis_glow)
        self.luces = {}    # hueso -> fuerza de luz propia (axelis_luz)

    # ------------------------------------------------------------------ huesos y piezas
    def bone(self, name, pivot, parent=None, rotation=None):
        b = {"name": name, "pivot": [round(v, 4) for v in pivot]}
        if parent:
            b["parent"] = parent
        if rotation and any(rotation):
            b["rotation"] = list(rotation)
        b["cubes"] = []
        self.bones.append(b)
        return b

    def tiene(self, name):
        return any(b["name"] == name for b in self.bones)

    def _hueso(self, name):
        for b in self.bones:
            if b["name"] == name:
                return b
        raise KeyError(name)

    def _cubo(self, hueso, origen, tam, rotation, pivot):
        c = {"origin": [round(v, 4) for v in origen], "size": [round(v, 4) for v in tam], "uv": {}}
        if rotation and any(rotation):
            c["rotation"] = list(rotation)
            c["pivot"] = [round(v, 4) for v in (pivot if pivot is not None else [origen[i] + tam[i] / 2 for i in range(3)])]
        self._hueso(hueso)["cubes"].append(c)
        return c

    def caja(self, hueso, origen, tam, pintar, rotation=None, pivot=None, caras=None):
        """Una caja. `caras`: las que se dibujan (por omisión, las seis); quitar las que nunca se ven ahorra textura."""
        c = self._cubo(hueso, origen, tam, rotation, pivot)
        self.items.append((c, list(origen), list(tam), pintar, tuple(caras or SOMBRA), False))
        return c

    def lamina(self, hueso, origen, tam, pintar, rotation=None, pivot=None, grosor=0.12, caras=None):
        """Una pieza plana recortada. Una de las tres medidas de `tam` es 0: esa es la dirección en la que es delgada.
        Se ve por los dos lados. El pintor recibe p.a / p.b (y p.x, p.y, p.z) y devuelve None donde va recortada."""
        eje = [i for i in range(3) if tam[i] == 0]
        if len(eje) != 1:
            raise ValueError("una lámina tiene exactamente una medida en 0")
        eje = eje[0]
        o = list(origen)
        t = list(tam)
        o[eje] -= grosor / 2
        t[eje] = grosor
        c = self._cubo(hueso, o, t, rotation, pivot)
        par = (("east", "west"), ("up", "down"), ("north", "south"))[eje]
        self.items.append((c, o, t, pintar, tuple(caras or par), True))
        return c

    def redonda(self, hueso, origen, tam, pintar, r=1.0, g=0.5, lados="udnsew", rotation=None, pivot=None, caras=None):
        """Caja con tapas: en cada cara de `lados` (u arriba, d abajo, n frente, s atrás, e +x, w -x) se suma una tapa de grosor `g`
        metida `r` por cada orilla. `r` y `g` pueden ser un número o un diccionario por lado."""
        if rotation and pivot is None:
            pivot = [origen[i] + tam[i] / 2 for i in range(3)]
        self.caja(hueso, origen, tam, pintar, rotation, pivot, caras)
        ox, oy, oz = origen
        sx, sy, sz = tam

        def de(v, k):
            return v.get(k, v.get("*", 0)) if isinstance(v, dict) else v

        for k in lados:
            rr, gg = de(r, k), de(g, k)
            if gg <= 0:
                continue
            if k == "u":
                o, t = [ox + rr, oy + sy, oz + rr], [sx - 2 * rr, gg, sz - 2 * rr]
            elif k == "d":
                o, t = [ox + rr, oy - gg, oz + rr], [sx - 2 * rr, gg, sz - 2 * rr]
            elif k == "n":
                o, t = [ox + rr, oy + rr, oz - gg], [sx - 2 * rr, sy - 2 * rr, gg]
            elif k == "s":
                o, t = [ox + rr, oy + rr, oz + sz], [sx - 2 * rr, sy - 2 * rr, gg]
            elif k == "e":
                o, t = [ox + sx, oy + rr, oz + rr], [gg, sy - 2 * rr, sz - 2 * rr]
            else:
                o, t = [ox - gg, oy + rr, oz + rr], [gg, sy - 2 * rr, sz - 2 * rr]
            if min(t) <= 0:
                continue
            # la cara que queda pegada a la caja grande no se ve nunca
            oculta = {"u": "down", "d": "up", "n": "south", "s": "north", "e": "west", "w": "east"}[k]
            self.caja(hueso, o, t, pintar, rotation, pivot, [f for f in SOMBRA if f != oculta])

    # ------------------------------------------------------------------ textura
    def _px(self, v):
        return max(1, int(math.ceil(v * self.D - 1e-6)))

    def _medidas(self, tam, cara):
        ax, _, ay, _ = MAPA[cara]
        i = "xyz".index(ax)
        j = "xyz".index(ay)
        return self._px(tam[i]), self._px(tam[j])

    def _acomodar(self, rects, tw, th):
        """Acomoda rectángulos (w, h) en filas; devuelve posiciones o None si no caben."""
        orden = sorted(range(len(rects)), key=lambda k: (-rects[k][1], -rects[k][0]))
        pos = [None] * len(rects)
        x = y = alto = 0
        for k in orden:
            w, h = rects[k]
            if w > tw:
                return None
            if x + w > tw:
                x = 0
                y += alto
                alto = 0
            if y + h > th:
                return None
            pos[k] = (x, y)
            x += w
            alto = max(alto, h)
        return pos

    def build(self, geo_path, png_path):
        from PIL import Image
        piezas = []  # (item, cara, w, h)
        for it in self.items:
            c, o, t, pintar, caras, lam = it
            if lam:
                piezas.append((it, caras[0], *self._medidas(t, caras[0])))
            else:
                for cara in caras:
                    piezas.append((it, cara, *self._medidas(t, cara)))
        rects = [(p[2], p[3]) for p in piezas]
        for tw, th in TAMANOS:
            pos = self._acomodar(rects, tw, th)
            if pos:
                break
        else:
            raise ValueError(f"no cabe la textura de {self.ident}")
        img = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
        for (it, cara, w, h), (u, v) in zip(piezas, pos):
            c, o, t, pintar, caras, lam = it
            ax, rx, ay, ry = MAPA[cara]
            n = [self._px(t[0]), self._px(t[1]), self._px(t[2])]
            k = 1.0 if lam else SOMBRA[cara]
            for j in range(h):
                for i in range(w):
                    p = Punto()
                    p.cara = cara
                    p.nx, p.ny, p.nz = n
                    idx = [0, 0, 0]
                    fijo = {"up": (1, n[1] - 1), "down": (1, 0), "north": (2, 0), "south": (2, n[2] - 1), "east": (0, n[0] - 1), "west": (0, 0)}[cara]
                    idx[fijo[0]] = fijo[1]
                    ia, ja = "xyz".index(ax), "xyz".index(ay)
                    idx[ia] = (w - 1 - i) if rx else i
                    idx[ja] = (h - 1 - j) if ry else j
                    p.ix, p.iy, p.iz = idx
                    xyz = [o[q] + (idx[q] + 0.5) * t[q] / n[q] for q in range(3)]
                    cen = {"up": (1, o[1] + t[1]), "down": (1, o[1]), "north": (2, o[2]), "south": (2, o[2] + t[2]), "east": (0, o[0] + t[0]),
                           "west": (0, o[0])}[cara]
                    xyz[cen[0]] = cen[1]
                    p.x, p.y, p.z = xyz
                    p.a, p.b, p.na, p.nb = idx[ia], idx[ja], n[ia], n[ja]
                    col = pintar(p)
                    if col is None:
                        continue
                    a = col[3] if len(col) == 4 else 255
                    if a == 0:
                        continue
                    ru = self.rnd.randint(-self.ruido, self.ruido) if a == 255 else 0
                    img.putpixel((u + i, v + j), tuple(max(0, min(255, int(col[q] * k) + ru)) for q in range(3)) + (255,))
            c["uv"][CLAVE[cara]] = {"uv": [u, v], "uv_size": [w, h]}
            if lam:
                # la otra cara usa el mismo dibujo, volteado para que la silueta coincida vista desde atrás
                otra = caras[1] if len(caras) > 1 else None
                if otra:
                    du = MAPA[otra][1] != rx
                    dv = MAPA[otra][3] != ry
                    c["uv"][CLAVE[otra]] = {"uv": [u + (w if du else 0), v + (h if dv else 0)], "uv_size": [-w if du else w, -h if dv else h]}
        bones = []
        for b in self.bones:
            d = dict(b)
            if not d["cubes"]:
                del d["cubes"]
            bones.append(d)
        g = {"description": {"identifier": self.ident, "texture_width": tw, "texture_height": th}, "bones": bones}
        if self.brilla:
            g["axelis_glow"] = list(self.brilla)
        if self.luces:
            g["axelis_luz"] = [{"bone": b, "fuerza": f} for b, f in self.luces.items()]
        os.makedirs(os.path.dirname(geo_path), exist_ok=True)
        with open(geo_path, "w", encoding="utf-8") as fh:
            json.dump({"format_version": "1.12.0", "minecraft:geometry": [g]}, fh)
        os.makedirs(os.path.dirname(png_path), exist_ok=True)
        img.save(png_path)
        return g, (tw, th)


# ---------------------------------------------------------------------- ayudas para pintar
def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def luz(c, t):
    """Aclara (t > 0) u oscurece (t < 0) un color."""
    return mix(c, (255, 255, 255), t) if t >= 0 else mix(c, (0, 0, 0), -t)


def fijo(c):
    """Color sin granito (para lo que brilla o debe verse limpio)."""
    return tuple(c[:3]) + (254,)
