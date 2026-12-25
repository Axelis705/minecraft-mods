#!/usr/bin/env python3
"""Los dibujos de la barra del dragón y de los efectos de sus ataques, pixel por pixel.

    python3 end_update/herramientas/interfaz.py

Los adornos simétricos se dibujan una vez (la mitad izquierda, con su columna del centro) y se reflejan.
"""
import math
import os
import sys

from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
SAL = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "end_update", "textures")

C = {
    ".": (0, 0, 0, 0),
    "k": (13, 8, 20, 255), "d": (33, 24, 50, 255), "m": (57, 43, 86, 255), "l": (101, 81, 146, 255), "h": (166, 146, 212, 255),
    "b": (84, 47, 26, 255), "B": (148, 92, 42, 255), "G": (214, 152, 70, 255), "Y": (255, 222, 142, 255),
    "p": (150, 52, 224, 255), "P": (216, 134, 255, 255), "W": (255, 240, 255, 255),
    "o": (92, 78, 96, 255), "O": (164, 148, 158, 255), "Q": (222, 210, 206, 255), "q": (250, 244, 236, 255),
    "x": (13, 8, 20, 170),
}

# La cabeza del dragón de frente: cuernos que se abren, ceja pesada, ojos encendidos y colmillos sobre el marco.
CABEZA = """
kk......................
kOk.....................
kQOk....................
.kQOk...............kkkk
.kqQOk.............kPPPW
..kQQOk...........kpPPWW
..kqQOok..........kpPPWW
...kQQOok....kk..kkpPPPW
...kqQOook..kQk.kddkpPPW
....kQQOok..kQOkdmmkkpPP
....kqQOook.kOokmllmkkpp
.....kQQOokkkookmllhmkkk
.....kOQOookddkmmllhlmmm
......kOOooodmmdmmllhllm
......kkoookdmllmmmllhhl
.....kddkkkdmllhlmmmlllh
....kdmmddddmllhhlmmmlll
...kdmlldkkkkdmlllmmmmll
...kmlhlkPPPkkdmmmmddmml
....kdllkPWWPpkkdmmdkdmm
.....kddkpPPWPpkkdmmkddm
......kkdkppPPpkdddmdkdd
.......kdmkkkkkddmddmkdd
........kdmmdddmmlmddkkd
........kkdmllmmllmmdkkk
.......kQkkdmllllmmdddkd
.......kqkOkkmmmmmddkddk
........kkQkkkddddkkmmkd
..........kkQkkkkkQkkdkk
...........kq..kQ.kqk.kk
............k...k..k....
"""

# La punta del marco: una garra de bronce que muerde la barra, con su eslabón de cadena.
GARRA = """
..........kkk.................
.........kGYBk......kkkk......
........kGYGBbk....kGYGBkk....
....kkkkGYGBbkkkkkkGYGGBBBkkkk
...kGGGBYGBbkGYGGGGYGGBBBBBBBB
..kGYBBBGBbkGYGBBBBBBBbbbbbbbb
.kGYBkkkbbkGYGBbbbbbbkkkkkkkkk
.kGBk..kkkGYGBbkkkkkkddddddddd
kGYBk.kPkkGGBbkdddddddddddddddd
kGYBk.kpkkGGBbkdddddddddddddddd
.kGBk..kkkGYGBbkkkkkkddddddddd
.kGYBkkkbbkGYGBbbbbbbkkkkkkkkk
..kGYBBBGBbkGYGBBBBBBBbbbbbbbb
...kGGGBYGBbkGYGGGGYGGBBBBBBBB
....kkkkGYGBbkkkkkkGYGGBBBkkkk
........kGYGBbk....kGYGBkk....
.........kGYBk......kkkk......
..........kkk.................
"""

# Un tramo del marco (se repite): arriba y abajo el riel de bronce, en medio el hueco de la vida.
TRAMO = """
................
................
................
kkkkkkkkkkkkkkkk
BBBGGYGGBBBBBBBB
bbbbbBbbbbbbbbbb
kkkkkkkkkkkkkkkk
dddddddddddddddd
dddddddddddddddd
dddddddddddddddd
dddddddddddddddd
kkkkkkkkkkkkkkkk
bbbbbbbbbbbbbbbb
BBBBBBBBGGYGGBBB
kkkkkkkkkkkkkkkk
................
................
................
"""

# La marca de cada fase: un clavo de bronce que cruza el marco.
CLAVO = """
...k...
..kYk..
.kGGBk.
.kGBbk.
..kBk..
..kBk..
..kbk..
..kBk..
..kGk..
..kBk..
..kBk..
..kbk..
..kBk..
.kGBbk.
.kGGBk.
..kYk..
...k...
"""

GEMA = """
....k....
...kPk...
..kPWpk..
.kPWPppk.
kPWPPpppk
.kPPpppk.
..kPppk..
...kpk...
....k....
"""


def filas(t):
    f = [r for r in t.strip("\n").split("\n")]
    a = max(len(r) for r in f)
    return [r.ljust(a, ".") for r in f]


def pinta(im, x, y, t, espejo=False, cambia=None):
    for j, r in enumerate(filas(t)):
        for i, c in enumerate(r):
            q = C[c]
            if cambia:
                q = cambia(c, q)
            if q[3]:
                im.putpixel((x + (len(r) - 1 - i if espejo else i), y + j), q)


def entera(t):
    """La mitad izquierda con su reflejo."""
    return "\n".join(r + r[::-1][1:] for r in filas(t))


def marco():
    im = Image.new("RGBA", (128, 96))
    pinta(im, 0, 0, entera(CABEZA))                    # 47 x 31
    pinta(im, 48, 0, GARRA)                            # 30 x 18 (la derecha se dibuja volteada desde el mismo lugar)
    pinta(im, 48, 20, GARRA, True)
    pinta(im, 80, 0, TRAMO)                            # 16 x 18
    pinta(im, 98, 0, CLAVO)                            # 7 x 17
    pinta(im, 0, 34, GEMA)                             # 9 x 9: encendida (se tiñe con el color de la fase)
    gris = {"P": C["o"], "W": C["O"], "p": C["d"]}
    pinta(im, 10, 34, GEMA, cambia=lambda c, q: gris.get(c, q))
    rota = {"P": C["d"], "W": C["m"], "p": C["k"]}
    pinta(im, 20, 34, GEMA, cambia=lambda c, q: rota.get(c, q))
    # los ojos de la cabeza, solos, para encenderlos aparte
    ent = filas(entera(CABEZA))
    for j, r in enumerate(ent):
        for i, c in enumerate(r):
            if c in "pPW":
                v = {"p": 120, "P": 200, "W": 255}[c]
                im.putpixel((i, 60 + j), (v, v, v, 255))
    return im


def ruido(w, h, celdas, sem):
    import random
    z = random.Random(sem)
    g = [[z.random() for _ in range(celdas[0])] for _ in range(celdas[1])]

    def f(x, y):
        x = x / w * celdas[0]
        y = y / h * celdas[1]
        i, j = int(x), int(y)
        u, v = x - i, y - j
        u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
        a = lambda p, q: g[q % celdas[1]][p % celdas[0]]  # noqa: E731
        return (a(i, j) * (1 - u) + a(i + 1, j) * u) * (1 - v) + (a(i, j + 1) * (1 - u) + a(i + 1, j + 1) * u) * v
    return f


def vida():
    """Lo que llena la barra: dos corrientes que se deslizan una sobre otra (se tiñen con el color de la fase). Gris: 255 = color pleno."""
    im = Image.new("RGBA", (64, 32))
    a, b, c = ruido(64, 8, (8, 2), 5), ruido(64, 8, (16, 4), 8), ruido(64, 8, (11, 3), 13)
    for x in range(64):
        for y in range(8):
            v = 0.50 * a(x, y) + 0.32 * b(x, y) + 0.18 * c(x, y)
            borde = (0.72, 1.0, 1.08, 1.0, 0.92, 0.84, 0.74, 0.58)[y]
            e = [96, 128, 160, 196, 232][min(4, int(max(0, (v - 0.22) * 8.5)))]
            im.putpixel((x, y), (int(min(255, e * borde)),) * 3 + (255,))
            # la de encima: hilos claros
            h = abs(a(x + 7, y) - b(x, y + 1))
            al = 235 if h < 0.045 else 120 if h < 0.10 else 0
            im.putpixel((x, y + 8), (255, 255, 255, al))
            # escarcha: cuando no se le puede hacer daño
            d = (x * 3 + y * 5) % 13
            r = 255 if d == 0 else 190 if d in (1, 12) else 130 if (x + 2 * y) % 7 == 0 else 84
            im.putpixel((x, y + 16), (int(r * 0.86), int(r * 0.95), min(255, r + 14), 255))
            im.putpixel((x, y + 24), (255, 255, 255, 60 + 60 * ((x + y) % 8 < 4)))
    return im


# ------------------------------------------------------------------------------------------------ efectos (gris: el color lo pone el juego)
LLAMAS = ["""
................
.......2........
.......3........
......23....2...
..2...342..23...
..3..2443..33...
..32.3454.243...
.2433455424432..
.3444566545543..
.34556777655442.
234567888766543.
245678999877653.
.45789aaa988764.
.356899aa99875..
..3578999876 3..
....3456654.....
""", """
................
.........2......
....2....3......
....3...243.....
...242..342..2..
...343.2453.23..
..23453344 3.33.
..345554455 442.
.2456666567553..
.34677777777643.
.4578889988865..
23579 99aa9887 3
.4689aabaa99864.
.35789aaaa9875..
...4678998764...
.....34554......
""", """
................
...2............
...3.....2......
..243....3......
..342..2243..2..
...43.234432.3..
.2.4533456433 2.
.334555676554432
.24566778776553.
..3567889987 64.
.24678 9aa998753
.3579aabba99864.
.2468 9aabaa974.
..3578999a9875..
....456788654...
......34432.....
""", """
................
......2.........
......32........
..2..243....2...
..3..3543..23...
.23.2455324433..
.343345665544 2.
.24455667665543.
..35677877 7654.
.2467889988765 3
.35789aa999876..
.4689aabbaa9853.
.3579 aabaa9864.
..467899aa9875..
...3567998754...
.....245543.....
"""]


def llama():
    tono = {"2": 40, "3": 62, "4": 88, "5": 116, "6": 146, "7": 178, "8": 206, "9": 230, "a": 246, "b": 255}
    im = Image.new("RGBA", (16, 64))
    for k, t in enumerate(LLAMAS):
        for j, r in enumerate(filas(t.replace(" ", "8"))):
            for i, c in enumerate(r[:16]):
                v = tono.get(c, 0)
                im.putpixel((i, k * 16 + j), (v, v, v, 255 if v else 0))
    return im


def cristal():
    """Dos caras de un cristal (16 de ancho cada una): filo claro, vetas y un corte."""
    im = Image.new("RGBA", (32, 32))
    for x in range(32):
        for y in range(32):
            i = x % 16
            v = 128 + 66 * (1 - y / 31)
            if i in (0, 15):
                v += 78
            elif i == 1:
                v += 34
            veta = (i * 2 + y + (9 if x > 15 else 0)) % 21
            v += 44 if veta == 0 else 18 if veta == 1 else -16 if veta in (9, 10, 11) else 0
            corte = y - (20 if x < 16 else 13) + i // 3
            v += 50 if corte == 0 else -30 if corte == 1 else 0
            q = int(max(40, min(255, round(v / 14) * 14)))
            im.putpixel((x, y), (int(q * 0.86), int(q * 0.80), q, 255))
    return im


def rayo():
    """Tira que se desliza: el centro claro con hebras que serpentean."""
    im = Image.new("RGBA", (16, 32))
    a = ruido(16, 32, (4, 8), 21)
    for y in range(32):
        s = 7.5 + 1.6 * math.sin(y / 32 * 2 * math.pi) + 0.8 * math.sin(y / 32 * 6 * math.pi)
        for x in range(16):
            lejos = abs(x - 7.5) / 8
            v = max(0, 1 - lejos ** 1.5) ** 1.6 * (150 + 70 * a(x, y))
            if abs(x - s) < 0.9:
                v = max(v, 238)
            elif abs(x - (15 - s)) < 0.7:
                v = max(v, 190)
            q = int(min(255, round(v / 18) * 18))
            im.putpixel((x, y), (q, q, q, 255))
    return im


def brillo():
    """Un halo redondo en escalones, con cuatro puntas."""
    n = 32
    im = Image.new("RGBA", (n, n))
    for x in range(n):
        for y in range(n):
            dx, dy = x - 15.5, y - 15.5
            r = math.hypot(dx, dy) / 15.5
            v = max(0, 1 - r) ** 1.7 * 235
            cruz = max(0, 1 - r) * max(0, 1 - min(abs(dx), abs(dy)) / 2.2) * 150
            q = int(min(255, round((v + cruz) / 16) * 16))
            im.putpixel((x, y), (q, q, q, 255))
    return im


def onda():
    """La pared de la onda: abajo llena y arriba en puntas."""
    im = Image.new("RGBA", (64, 32))
    a = ruido(64, 32, (16, 4), 31)
    for x in range(64):
        p = 9 + 7 * abs(((x + 3) % 16) / 8 - 1) + 5 * abs(((x + 9) % 23) / 11.5 - 1)
        for y in range(32):
            alto = 31 - y
            v = 0 if alto > 31 - p else (1 - alto / (32 - p)) ** 0.8 * 205 + 60 * a(x, y)
            if 0 <= (31 - p) - alto < 1.6:
                v = 230
            q = int(max(0, min(255, round(v / 17) * 17)))
            im.putpixel((x, y), (q, q, q, 255))
    return im


if __name__ == "__main__":
    for ruta, im in (("gui/barra_marco", marco()), ("gui/barra_vida", vida()), ("efecto/llama", llama()), ("efecto/cristal", cristal()), ("efecto/rayo", rayo()),
                     ("efecto/brillo", brillo()), ("efecto/onda", onda())):
        r = os.path.join(SAL, ruta + ".png")
        os.makedirs(os.path.dirname(r), exist_ok=True)
        im.save(r)
        print(ruta, im.size)


def variantes():
    """El marco de la barra con la cabeza y las gemas del color de cada variante (a partir del normal, tono por tono)."""
    import colorsys
    import numpy as np
    from pinceles import VARIANTES
    ruta = os.path.join(SAL, "gui", "barra_marco.png")
    base = Image.open(ruta).convert("RGBA")
    for v, r in VARIANTES.items():
        im = base.copy()
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                c = px[x, y]
                if c[3] == 0 or not (x < 48 and y < 44):
                    continue
                h, s, b = colorsys.rgb_to_hsv(*[q / 255 for q in c[:3]])
                if not 0.60 < h < 0.95 or s < 0.12:
                    continue                                # hueso, bronce y blancos se quedan
                rampa = np.array(r["cristal"] if s > 0.52 and b > 0.35 else r["obsi"], float)
                luz = (0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]) / 255
                t = min(0.999, luz * (1.35 if s > 0.52 and b > 0.35 else 1.7)) * (len(rampa) - 1)
                i = int(t)
                q = rampa[i] + (rampa[min(i + 1, len(rampa) - 1)] - rampa[i]) * (t - i)
                px[x, y] = tuple(int(round(z)) for z in q) + (c[3],)
        im.save(os.path.join(SAL, "gui", f"barra_marco_{v}.png"))


if __name__ == "__main__":
    variantes()
