#!/usr/bin/env python3
"""
Estilo "Axelis" (la interfaz propia de los mods nuevos): genera las dos letras de mapa de bits y el atlas de iconos.

    python3 axelis_core/herramientas/estilo_axelis.py

Escribe en assets/axelis_core:
  font/fina.json  + textures/font/fina.png    Axelis Fina: trazo de 1 px, para casi todo el texto
  font/negra.json + textures/font/negra.png   Axelis Negra: solo mayúsculas y números, trazo de 2 px, para nombres y títulos
  textures/gui/axelis_iconos.png              iconos de 9x9 en casillas de 16 (el orden es el de Axelis.Icono en Java)
Lo que la letra no tiene (otros alfabetos, símbolos raros) lo pone la letra de Minecraft (proveedor "reference").
Las letras se dibujan aquí a mano: cada glifo son sus filas separadas por "|" ("fila*3" repite la fila).
"""
import json
import os
import numpy as np
from PIL import Image

# ---------------------------------------------------------------- colores
def C(hx, a=1.0):
    hx = hx.lstrip('#')
    return (int(hx[0:2], 16), int(hx[2:4], 16), int(hx[4:6], 16), a)

TINTA = '#0B0C12'      # cristal ahumado
BLANCO = '#F4F0E8'
GRIS = '#B4AFC0'
TENUE = '#7C778C'
ORO = '#F2C14E'
ORO_L = '#FFE596'
ORO_S = '#B8822E'
ORO_SS = '#6E4A22'
ROJO = '#E0524A'
ROJO_L = '#FF8B6B'
ROJO_S = '#9A2C3C'
VERDE = '#7BD66A'
VERDE_S = '#3E8F4F'
ROSA = '#F08CAE'
AZUL = '#6FC3E8'
MORADO = '#B58CF0'
NEGRO = '#07070B'

# ---------------------------------------------------------------- lienzo
class Lienzo:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.a = np.zeros((h, w, 4), np.float32)

    def _mez(self, x0, y0, x1, y1, c, mask=None):
        x0c, y0c, x1c, y1c = max(x0, 0), max(y0, 0), min(x1, self.w), min(y1, self.h)
        if x1c <= x0c or y1c <= y0c:
            return
        d = self.a[y0c:y1c, x0c:x1c]
        sa = np.full(d.shape[:2] + (1,), c[3], np.float32)
        if mask is not None:
            sa = sa * mask[y0c - y0:y1c - y0, x0c - x0:x1c - x0, None]
        rgb = np.array(c[:3], np.float32) / 255.0
        da = d[..., 3:4]
        oa = sa + da * (1 - sa)
        out = (rgb * sa + d[..., :3] * da * (1 - sa)) / np.maximum(oa, 1e-6)
        d[..., :3] = out
        d[..., 3:4] = oa

    def rect(self, x, y, w, h, c):
        self._mez(x, y, x + w, y + h, c)

    def px(self, x, y, c):
        self._mez(x, y, x + 1, y + 1, c)

    def borrar(self, x, y, w, h):
        self.a[max(y, 0):y + h, max(x, 0):x + w] = 0

    def mask(self, x, y, m, c):
        m = np.asarray(m, np.float32)
        self._mez(x, y, x + m.shape[1], y + m.shape[0], c, m)

    def hpunt(self, x0, x1, y, c, fase=0):
        for x in range(x0, x1):
            if (x + fase) % 2 == 0:
                self.px(x, y, c)

    def vpunt(self, x, y0, y1, c, fase=0):
        for y in range(y0, y1):
            if (y + fase) % 2 == 0:
                self.px(x, y, c)

    def imagen(self, x, y, im, alpha=1.0):
        """pega una imagen RGBA de PIL, pixel a pixel"""
        arr = np.asarray(im.convert('RGBA'), np.float32) / 255.0
        for j in range(arr.shape[0]):
            for i in range(arr.shape[1]):
                r, g, b, a = arr[j, i]
                if a > 0:
                    self.px(x + i, y + j, (r * 255, g * 255, b * 255, a * alpha))

    def a_imagen(self, escala=1):
        im = Image.fromarray((np.clip(self.a, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA')
        if escala != 1:
            im = im.resize((self.w * escala, self.h * escala), Image.NEAREST)
        return im

# ---------------------------------------------------------------- letras
def _filas(s):
    out = []
    for p in s.split('|'):
        if '*' in p:
            r, n = p.split('*')
            out += [r] * int(n)
        else:
            out.append(p)
    w = max(len(r) for r in out)
    return [r.ljust(w, '.') for r in out]

class Letra:
    def __init__(self, alto, sep, espacio, glifos, marcas, sube):
        self.alto, self.sep, self.espacio = alto, sep, espacio
        self.g = {k: _filas(v) for k, v in glifos.items()}
        self.m = {k: _filas(v) for k, v in marcas.items()}
        self.sube = sube          # filas que sube la marca sobre una mayúscula
        self.tab = None           # ancho fijo para los números

    BASES = {'á': ('a', "'"), 'é': ('e', "'"), 'í': ('ı', "'"), 'ó': ('o', "'"), 'ú': ('u', "'"), 'ñ': ('n', '~'), 'ü': ('u', ':'),
             'Á': ('A', "'"), 'É': ('E', "'"), 'Í': ('I', "'"), 'Ó': ('O', "'"), 'Ú': ('U', "'"), 'Ñ': ('N', '~'), 'Ü': ('U', ':')}

    def glifo(self, ch):
        """devuelve (filas, fila_de_arriba)"""
        if ch in self.g:
            return self.g[ch], 0
        if ch in self.BASES:
            b, mk = self.BASES[ch]
            base, marca = self.g.get(b), self.m[mk]
            if base is None:
                return None, 0
            w = max(len(base[0]), len(marca[0]))
            def centra(rows):
                pad = (w - len(rows[0])) // 2
                return ['.' * pad + r + '.' * (w - len(r) - pad) for r in rows]
            base, marca = centra(base), centra(marca)
            if ch.isupper():
                arriba = -(len(marca) + 1)
                return marca + ['.' * w] + base, arriba
            # minúscula: la marca va en las filas de las letras altas
            return marca + ['.' * w] + base[2:], 1 - len(marca)
        return None, 0

    def ancho_de(self, ch):
        if ch == ' ':
            return self.espacio
        if self.tab and ch.isdigit():
            return self.tab
        f, _ = self.glifo(ch)
        return len(f[0]) if f else 4

    def ancho(self, s, track=0):
        if not s:
            return 0
        return sum(self.ancho_de(c) + self.sep + track for c in s) - self.sep - track

    def pinta(self, lz, x, y, s, c, track=0, borde=None, sombra=None):
        pts = []
        cx = x
        for ch in s:
            aw = self.ancho_de(ch)
            if ch != ' ':
                f, top = self.glifo(ch)
                if f:
                    off = (aw - len(f[0])) // 2 if (self.tab and ch.isdigit()) else 0
                    for j, r in enumerate(f):
                        for i, p in enumerate(r):
                            if p == '#':
                                pts.append((cx + off + i, y + top + j))
            cx += aw + self.sep + track
        ps = set(pts)
        if borde:
            vec = set()
            for (px, py) in ps:
                for dx in (-1, 0, 1):
                    for dy in (-1, 0, 1):
                        if (px + dx, py + dy) not in ps:
                            vec.add((px + dx, py + dy))
            for (px, py) in vec:
                lz.px(px, py, borde)
        if sombra:
            for (px, py) in ps:
                if (px, py + 1) not in ps:
                    lz.px(px, py + 1, sombra)
        for (px, py) in ps:
            lz.px(px, py, c)
        return cx - self.sep - track

    def der(self, lz, xr, y, s, c, **k):
        return self.pinta(lz, xr - self.ancho(s, k.get('track', 0)), y, s, c, **k)

    def centro(self, lz, xc, y, s, c, **k):
        return self.pinta(lz, xc - self.ancho(s, k.get('track', 0)) // 2, y, s, c, **k)

# Axelis Fina: trazo de 1 px, mayúsculas de 7, minúsculas de 5 (filas 2 a 6), colas en 7 y 8
FINA = Letra(7, 1, 3, {
    'A': "..#..|.#.#.|#...#|#...#|#####|#...#|#...#", 'B': "####.|#...#|#...#|####.|#...#|#...#|####.",
    'C': ".###.|#...#|#....|#....|#....|#...#|.###.", 'D': "####.|#...#|#...#|#...#|#...#|#...#|####.",
    'E': "#####|#....|#....|####.|#....|#....|#####", 'F': "#####|#....|#....|####.|#....|#....|#....",
    'G': ".###.|#...#|#....|#.###|#...#|#...#|.###.", 'H': "#...#|#...#|#...#|#####|#...#|#...#|#...#",
    'I': "#*7", 'J': "...#*5|#..#|.##.", 'K': "#...#|#..#.|#.#..|##...|#.#..|#..#.|#...#", 'L': "#...*6|####",
    'M': "#...#|##.##|#.#.#|#.#.#|#...#*3", 'N': "#...#|##..#*2|#.#.#|#..##*2|#...#", 'O': ".###.|#...#*5|.###.",
    'P': "####.|#...#|#...#|####.|#....*3", 'Q': ".###.|#...#*3|#.#.#|#..#.|.##.#", 'R': "####.|#...#|#...#|####.|#.#..|#..#.|#...#",
    'S': ".###.|#...#|#....|.###.|....#|#...#|.###.", 'T': "#####|..#..*6", 'U': "#...#*6|.###.", 'V': "#...#*4|.#.#.*2|..#..",
    'W': "#...#*3|#.#.#*2|##.##|#...#", 'X': "#...#*2|.#.#.|..#..|.#.#.|#...#*2", 'Y': "#...#*2|.#.#.|..#..*4",
    'Z': "#####|....#|...#.|..#..|.#...|#....|#####",
    'a': ".....*2|.###.|....#|.####|#...#|.####", 'b': "#....*2|####.|#...#*3|####.", 'c': "....*2|.###|#...*3|.###",
    'd': "....#*2|.####|#...#*3|.####", 'e': ".....*2|.###.|#...#|#####|#....|.###.", 'f': "..##|.#..|####|.#..*4",
    'g': ".....*2|.####|#...#*3|.####|....#|.###.", 'h': "#....*2|####.|#...#*4", 'i': "#|.|#*5", 'ı': ".|.|#*5",
    'j': "..#|...|..#*6|##.", 'k': "#...*2|#..#|#.#.|##..|#.#.|#..#", 'l': "#.*6|.#", 'm': ".....*2|##.#.|#.#.#*4",
    'n': ".....*2|####.|#...#*4", 'o': ".....*2|.###.|#...#*3|.###.", 'p': ".....*2|####.|#...#*3|####.|#....*2",
    'q': ".....*2|.####|#...#*3|.####|....#*2", 'r': "....*2|#.##|##..|#...*3", 's': "....*2|.###|#...|.##.|...#|###.",
    't': ".#..*2|####|.#..*3|..##", 'u': ".....*2|#...#*4|.####", 'v': ".....*2|#...#*2|.#.#.*2|..#..",
    'w': ".....*2|#...#|#.#.#*3|.#.#.", 'x': ".....*2|#...#|.#.#.|..#..|.#.#.|#...#", 'y': ".....*2|#...#*4|.####|....#|.###.",
    'z': ".....*2|#####|...#.|..#..|.#...|#####",
    '0': ".###.|#...#*2|#.#.#|#...#*2|.###.", '1': "..#..|.##..|..#..*4|.###.", '2': ".###.|#...#|....#|...#.|..#..|.#...|#####",
    '3': ".###.|#...#|....#|..##.|....#|#...#|.###.", '4': "...#.|..##.|.#.#.|#..#.|#####|...#.*2",
    '5': "#####|#....|####.|....#*2|#...#|.###.", '6': ".###.|#....*2|####.|#...#*2|.###.", '7': "#####|....#|...#.|..#..*4",
    '8': ".###.|#...#*2|.###.|#...#*2|.###.", '9': ".###.|#...#*2|.####|....#*2|.###.",
    '.': ".*6|#", ',': "..*5|.#*2|#.", ':': ".*3|#|.*2|#", '!': "#*5|.|#", '¡': ".*2|#|.|#*5", '-': "...*3|###|...*3",
    '?': ".###.|#...#|....#|...#.|..#..|.....|..#..", '¿': ".....*2|..#..|.....|..#..|.#...|#....|#...#|.###.",
    '+': ".....|..#..*2|#####|..#..*2|.....", '/': "....#*2|...#.|..#..|.#...|#....*2", '(': ".#|#.*5|.#", ')': "#.|.#*5|#.",
    '%': "##..#|##.#.|...#.|..#..|.#...|.#.##|#..##", "'": "#*2|.*5", '·': ".*3|#|.*3", '×': "...*2|#.#|.#.|#.#|...*2",
    '=': "....*2|####|....|####|....*2", '>': "...|#..|.#.|..#|.#.|#..|...", '<': "...|..#|.#.|#..|.#.|..#|...",
    '"': "#.#*2|...*5", '#': ".#.#.*2|#####|.#.#.|#####|.#.#.*2", '$': "..#..|.####|#.#..|.###.|..#.#|####.|..#..",
    '&': ".##..|#..#.*2|.##..|#.#.#|#..#.|.##.#", '*': "..#..|#.#.#|.###.|#.#.#|..#..|.....*2", ';': "..*3|.#|..|.#*2|#.",
    '@': ".###.|#...#|#.###|#.#.#|#.###|#....|.###.", '[': "##|#.*5|##", ']': "##|.#*5|##", '_': ".....*7|#####",
    '{': "..#|.#.*2|#..|.#.*2|..#", '}': "#..|.#.*2|..#|.#.*2|#..", '|': "#*8", '~': ".....*2|.#..#|#.#.#|#..#.|.....*2",
    '\\': "#....*2|.#...|..#..|...#.|....#*2", '^': "..#..|.#.#.|#...#|.....*4", '`': "#.|.#|..*5", '…': ".....*6|#.#.#",
    '°': ".#.|#.#|.#.|...*4",
}, {"'": "..#|.#.", '~': ".#..#|#.##.", ':': "#.#"}, 3)

# Axelis Negra: solo mayúsculas y números, trazo de 2 px, 10 de alto (para nombres y títulos)
NEGRA = Letra(10, 2, 5, {
    'A': "...##...|..####..*2|.##..##.*3|########*2|##....##*2", 'B': "######.|#######|##...##*2|######.|#######|##...##*2|#######|######.",
    'C': ".#####.|#######|##...##|##.....*4|##...##|#######|.#####.", 'D': "#####..|######.|##..###|##...##*4|##..###|######.|#####..",
    'E': "######*2|##....*2|#####.*2|##....*2|######*2", 'F': "######*2|##....*2|#####.*2|##....*4",
    'G': ".#####.|#######|##...##|##.....|##.####*2|##...##*2|#######|.#####.", 'H': "##...##*4|#######*2|##...##*4",
    'I': "##*10", 'J': "....##*7|##..##|######|.####.", 'K': "##...##|##..##.|##.##..|####...|###....*2|####...|##.##..|##..##.|##...##",
    'L': "##....*8|######*2", 'M': "##.....##|###...###|####.####|#########|##.###.##|##..#..##|##.....##*4",
    'N': "##...##|###..##*2|####.##|##.#.##*2|##.####|##..###*2|##...##", 'O': ".#####.|#######|##...##*6|#######|.#####.",
    'P': "######.|#######|##...##*2|#######|######.|##.....*4", 'Q': ".#####.|#######|##...##*4|##.#.##|##..##.|######.|.###.##",
    'R': "######.|#######|##...##*2|#######|######.|##.##..|##..##.|##...##*2",
    'S': ".#####.|#######|##...##|##.....|######.|.######|.....##|##...##|#######|.#####.", 'T': "########*2|...##...*8",
    'U': "##...##*8|#######|.#####.", 'V': "##....##*3|.##..##.*3|..####..*2|...##...*2",
    'W': "##......##*3|##..##..##*2|##.####.##*2|####..####|###....###|##......##",
    'X': "##...##*2|.##.##.|.#####.|..###..*2|.#####.|.##.##.|##...##*2", 'Y': "##....##*2|.##..##.*2|..####..*2|...##...*4",
    'Z': "#######*2|.....##|....##.|...##..|..##...|.##....|##.....|#######*2",
    '0': ".#####.|#######|##...##*2|##.#.##*2|##...##*2|#######|.#####.", '1': "..##..|.###..|####..|..##..*5|######*2",
    '2': ".#####.|#######|##...##|.....##|....##.|...##..|..##...|.##....|#######*2",
    '3': ".#####.|#######|##...##|.....##|...###.*2|.....##|##...##|#######|.#####.",
    '4': "....###|...####|..##.##|.##..##|##...##|#######*2|.....##*3", '5': "#######*2|##.....|######.|#######|.....##*2|##...##|#######|.#####.",
    '6': ".#####.|#######|##.....|######.|#######|##...##*3|#######|.#####.", '7': "#######*2|.....##|....##.*2|...##..*2|..##...*3",
    '8': ".#####.|#######|##...##*2|.#####.|#######|##...##*2|#######|.#####.", '9': ".#####.|#######|##...##*2|#######|.######|.....##*2|#######|.#####.",
    ':': "..*2|##*2|..*2|##*2|..*2", '.': "..*8|##*2", '!': "##*6|..*2|##*2", '¡': "##*2|..*2|##*6", '-': "....*4|####*2|....*4",
    '?': ".#####.|#######|##...##|.....##|....##.|...##..*2|.......|...##..*2", '+': "......*2|..##..*2|######*2|..##..*2|......*2",
    '/': "...##*3|..##.*2|.##..*2|##...*3", '·': "..*4|##*2|..*4", '×': "......*2|##..##|.####.|..##..|.####.|##..##|......*3",
    ',': "..*7|##*2|.#", "'": "##*3|..*7", '(': "..##|.##.|##..*6|.##.|..##", ')': "##..|.##.|..##*6|.##.|##..",
    '¿': "...##..*2|.......|...##..*2|..##...|.##....|##...##|#######|.#####.",
}, {"'": "..##|.##.", '~': ".###..#|#..###.", ':': "##.##*2"}, 3)

# ---------------------------------------------------------------- iconos (pixel art con contorno)
PAL = {'k': '#15111C', 'w': '#F4F0E8', 'S': '#C9C4D4', 's': '#8F8AA0', 'Y': '#FFE596', 'y': '#F2C14E', 'o': '#B8822E', 'O': '#6E4A22',
       'R': '#FF8B6B', 'r': '#E0524A', 'd': '#9A2C3C', 'P': '#FFC2D6', 'p': '#F08CAE', 'q': '#B8507A', 'G': '#B6F09A', 'g': '#7BD66A',
       'h': '#3E8F4F', 'B': '#B5E6FA', 'b': '#6FC3E8', 'e': '#3B6FA8', 'V': '#D9C2FF', 'v': '#B58CF0', 'u': '#6B4BA8', 'N': '#C98A5A',
       'n': '#8A5A3A'}
ICONOS = {   # el orden importa: es el de Axelis.Icono
    'moneda': ["..kkkkk..", ".kYYYyyk.", "kYyyoyyok", "kYyoYoyok", "kYyoYoyok", "kYyoYoyok", "kyyyoyyok", ".kyooook.", "..kkkkk.."],
    'corazon': [".kk...kk.", "kPPk.kppk", "kPppkpppk", "kpppppppk", "kppppppqk", ".kppppqk.", "..kppqk..", "...kqk...", "....k...."],
    'escudo': ["kkkkkkkkk", "kBBbkbbbk", "kBbbkbbek", "kBbbkbbek", "kbbbkbbek", "kbbbkbeek", ".kbbkbek.", "..kbkek..", "...kkk..."],
    'brote': [".kk...kk.", "kGGk.kGgk", "kGggkgghk", ".kgggghk.", "..kkgkk..", "...kgk...", "...kgk...", "...khk...", "...kkk..."],
    'candado': ["..kkkkk..", ".kSSSSSk.", "kSSkkkSsk", "kSk...ksk", "kkkkkkkkk", "kYyyyyyok", "kyyykyyok", "kyyykyook", "kkkkkkkkk"],
    'espada': ["......kkk", ".....kwSk", "....kwSk.", "...kwSk..", "kk.kwSk..", "kokwSk...", ".kook....", "knkook...", "kk..kk..."],
    'estrella': ["....k....", "...kYk...", "...kYk...", "kkkYYykkk", "kYYYyyyok", ".kYyyyok.", ".kyyyyok.", "kyok.kook", "kkk...kkk"],
    'calavera': [".kkkkkkk.", "kwwwwwwSk", "kwwwwwwSk", "kwkkwkkSk", "kwkkwkkSk", "kwwwkwwSk", ".kwwwwSk.", ".kwkwkSk.", ".kkkkkkk."],
    'pluma': ["......kk.", "....kkuuk", "...kuvvuk", "..kuvVuk.", "..kvVuk..", ".kvVuk...", ".kuuk....", "kuk......", "kk......."],
    'reloj': ["..kkkkk..", ".kwwkwwk.", "kwwwkwwSk", "kwwwkwwSk", "kwwwkkkSk", "kwwwwwwSk", "kSwwwwSSk", ".kSSSSSk.", "..kkkkk.."],
    'palomita': [".........", ".......kk", "......kgk", "kk...kgk.", "kgk.kgk..", ".kgkgk...", "..kgk....", "...k.....", "........."],
}

def icono(lz, x, y, nombre, alpha=1.0):
    for j, r in enumerate(ICONOS[nombre]):
        for i, ch in enumerate(r):
            if ch != '.':
                lz.px(x + i, y + j, C(PAL[ch], alpha))

# el diamante del logo de Axelis, en varios tamaños (gema de 3 tonos)
def diamante(lz, cx, cy, r, c=ORO, cl=ORO_L, cs=ORO_S, borde=NEGRO, hueco=False, a=1.0):
    for dy in range(-r - 1, r + 2):
        for dx in range(-r - 1, r + 2):
            d = abs(dx) + abs(dy)
            if d == r + 1 and borde:
                lz.px(cx + dx, cy + dy, C(borde, 0.85 * a))
            elif d <= r:
                if hueco and d < r:
                    continue
                col = cl if (dx + dy < 0 and d >= r - 1) or (dx <= 0 and dy < 0 and r <= 2) else (cs if dx + dy > 0 and d >= r - 1 and r > 1 else c)
                if hueco:
                    col = c
                lz.px(cx + dx, cy + dy, C(col, a))

# la A con diamante (el logo), 11x10
LOGO = ["....###....", "....###....", "...##.##...", "...##.##...", "..##...##..", "..##.#.##..", ".##.###.##.", ".##..#..##.", "##.......##", "##.......##"]

def logo(lz, x, y, c):
    for j, r in enumerate(LOGO):
        for i, ch in enumerate(r):
            if ch == '#':
                lz.px(x + i, y + j, c)


# ---------------------------------------------------------------- generar los recursos del mod
RAIZ = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'axelis_core')
ACENTOS = 'áéíóúñüÁÉÍÓÚÑÜ'


def hoja_letra(letra, nombre, celda_w, celda_h, sube, ascent, espacio, doble_sep=False, minusculas_como_mayusculas=False, por_fila=16):
    """Dibuja todos los glifos en una hoja y escribe el JSON de la letra."""
    chars = [c for c in letra.g if c != 'ı'] + [c for c in ACENTOS if letra.glifo(c)[0]]
    if minusculas_como_mayusculas:
        chars = [c for c in chars if not c.islower()]
        dobles = [(c.lower(), c) for c in chars if c.lower() != c]
    else:
        dobles = []
    todos = [(c, c) for c in chars] + dobles
    filas = (len(todos) + por_fila - 1) // por_fila
    im = Image.new('RGBA', (celda_w * por_fila, celda_h * filas), (255, 255, 255, 0))
    px = im.load()
    rejilla = []
    for n, (ch, de) in enumerate(todos):
        cx, cy = (n % por_fila) * celda_w, (n // por_fila) * celda_h
        f, top = letra.glifo(de)
        w = len(f[0])
        dx = 0
        if letra.tab and de.isdigit():
            dx = (letra.tab - w) // 2
            w = letra.tab
        for j, r in enumerate(f):
            y = cy + sube + top + j
            assert cy <= y < cy + celda_h, (nombre, ch, 'no cabe a lo alto')
            for i, p in enumerate(r):
                if p == '#':
                    px[cx + dx + i, y] = (255, 255, 255, 255)
        assert w + (1 if doble_sep else 0) <= celda_w, (nombre, ch, 'no cabe a lo ancho')
        if doble_sep or dx or (letra.tab and de.isdigit()):
            # un pixel casi invisible (alfa 1) hace que Minecraft cuente una columna más: así la separación es de 2 px
            # (y los números miden todos lo mismo)
            px[cx + w - (0 if doble_sep else 1), cy + sube + letra.alto - 1] = (255, 255, 255, 1) if px[cx + w - (0 if doble_sep else 1), cy + sube + letra.alto - 1][3] == 0 else px[cx + w - (0 if doble_sep else 1), cy + sube + letra.alto - 1]
        if n % por_fila == 0:
            rejilla.append('')
        rejilla[-1] += ch
    rejilla[-1] += '\u0000' * (por_fila - len(rejilla[-1]))
    os.makedirs(os.path.join(RAIZ, 'textures', 'font'), exist_ok=True)
    os.makedirs(os.path.join(RAIZ, 'font'), exist_ok=True)
    im.save(os.path.join(RAIZ, 'textures', 'font', nombre + '.png'))
    datos = {'providers': [
        {'type': 'space', 'advances': {' ': espacio}},
        {'type': 'bitmap', 'file': 'axelis_core:font/' + nombre + '.png', 'height': celda_h, 'ascent': ascent, 'chars': rejilla},
        {'type': 'reference', 'id': 'minecraft:default'}]}
    with open(os.path.join(RAIZ, 'font', nombre + '.json'), 'w', encoding='utf-8') as fh:
        json.dump(datos, fh, ensure_ascii=True, indent=1)
    return len(todos)


def hoja_iconos():
    nombres = list(ICONOS) + ['logo']
    im = Image.new('RGBA', (128, 64), (0, 0, 0, 0))
    px = im.load()
    for n, nom in enumerate(nombres):
        cx, cy = (n % 8) * 16, (n // 8) * 16
        if nom == 'logo':
            for j, r in enumerate(LOGO):
                for i, ch in enumerate(r):
                    if ch == '#':
                        px[cx + i, cy + j] = (255, 255, 255, 255)
            continue
        for j, r in enumerate(ICONOS[nom]):
            for i, ch in enumerate(r):
                if ch != '.':
                    c = C(PAL[ch])
                    px[cx + i, cy + j] = (c[0], c[1], c[2], 255)
    os.makedirs(os.path.join(RAIZ, 'textures', 'gui'), exist_ok=True)
    im.save(os.path.join(RAIZ, 'textures', 'gui', 'axelis_iconos.png'))
    return nombres


if __name__ == '__main__':
    # Fina: 3 filas para acentos de mayúsculas + 7 de alto + 2 de colas; la parte de arriba de las mayúsculas queda donde la de Minecraft
    n1 = hoja_letra(FINA, 'fina', 8, 12, 3, 10, 4)
    NEGRA.tab = 7
    n2 = hoja_letra(NEGRA, 'negra', 12, 14, 3, 10, 6, doble_sep=True, minusculas_como_mayusculas=True)
    print('fina:', n1, 'glifos · negra:', n2, 'glifos · iconos:', ', '.join(hoja_iconos()))
