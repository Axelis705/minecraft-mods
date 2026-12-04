#!/usr/bin/env python3
"""Sala recreativa (casino Divertido), máquina de garra, empuja-monedas de dos pisos, carrera de patos (mueble de feria de 3 de ancho)
canasta (dos de fondo) y golpea al topo.
Texturas (estilo neón de los 80), modelos de los muebles (dos bloques de alto), estados, objetos y recetas.
Lo que se mueve lo dibujan los renderizadores (ArcadeRenderers).

    python3 casino/herramientas/arcade_assets.py [--preview carpeta]

Coordenadas de las cajas: como en el renderizador, en bloques, con el centro de la máquina en x = z = 0: x a la derecha del jugador,
z hacia el jugador (el frente) y y de 0 a 2. Se pasan solas a los dos modelos (mitad de abajo y de arriba) con el frente al norte.
"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw

H = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, H)
import decor_models as dm  # noqa: E402

A = dm.A
D = dm.D
BT = os.path.join(A, "textures", "block", "arcade")
ET = os.path.join(A, "textures", "entity", "arcade")
T = lambda n: "casino:block/arcade/" + n  # noqa: E731
DIRS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))

PINK = (255, 79, 216)
CYAN = (63, 232, 255)
YELLOW = (255, 224, 74)
PURPLE = (40, 16, 70)
DARK = (22, 12, 40)


def save(im, folder, name):
    os.makedirs(folder, exist_ok=True)
    im.save(os.path.join(folder, name + ".png"))
    return im


def rgba(c, a=255):
    return tuple(c[:3]) + (a,)


# ================================================================== texturas de bloque

def cab():
    im = Image.new("RGBA", (16, 16), rgba(DARK))
    px = im.load()
    for y in range(16):
        for x in range(16):
            if (x + y) % 8 == 0:
                px[x, y] = rgba((34, 20, 58))
            if (x - y) % 8 == 4 and (x + y) % 2 == 0:
                px[x, y] = rgba((30, 16, 52))
    return save(im, BT, "cab")


def side_neon():
    """Costado: fondo oscuro con dos franjas diagonales de neón (rosa y azul) y triangulitos: puro 1986."""
    s = 32
    im = Image.new("RGBA", (s, s), rgba(DARK))
    d = ImageDraw.Draw(im)
    for k in range(0, s, 4):
        d.point((k, (k * 3) % s), fill=rgba((60, 36, 96)))
    for off, col in ((6, PINK), (16, CYAN)):
        for t in range(-s, s * 2):
            x, y = t, s - (t - off)
            for w in range(2):
                if 0 <= x + w < s and 0 <= y < s:
                    d.point((x + w, y), fill=rgba(col))
    # glow suave alrededor de las franjas
    px = im.load()
    out = im.copy()
    po = out.load()
    for y in range(s):
        for x in range(s):
            if px[x, y][:3] == DARK:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    q = px[(x + dx) % s, (y + dy) % s]
                    if q[:3] in (PINK, CYAN):
                        po[x, y] = rgba(tuple(int(a * 0.35 + b * 0.65) for a, b in zip(q[:3], DARK)))
    for tx, ty, col in ((4, 24, YELLOW), (24, 6, PINK), (26, 26, CYAN)):
        ImageDraw.Draw(out).polygon([(tx, ty), (tx + 3, ty), (tx + 1, ty - 3)], outline=rgba(col))
    return save(out, BT, "side_neon")


def chrome():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        v = int(150 + 90 * math.sin(y / 15 * math.pi))
        for x in range(16):
            px[x, y] = rgba((v - 10, v - 6, min(255, v + 12)))
    return save(im, BT, "chrome")


def neon(name, col):
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) / 7.5
            k = 1 - d * 0.55
            c = tuple(min(255, int(v * k + 255 * (1 - d) * 0.45)) for v in col)
            px[x, y] = rgba(c)
    return save(im, BT, name)


def glass():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    for i in range(16):
        px[0, i] = (200, 230, 255, 255)
        px[15, i] = (200, 230, 255, 255)
    # solo un brillito en una esquina (las rayas grandes estorbaban para ver adentro)
    px[13, 2] = (235, 248, 255, 255)
    px[12, 3] = (235, 248, 255, 255)
    return save(im, BT, "glass")


def marquee():
    s = 32
    im = Image.new("RGBA", (s, s), rgba((26, 6, 44)))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, s - 1, s - 1], outline=rgba(PINK))
    d.rectangle([1, 1, s - 2, s - 2], outline=rgba((120, 30, 110)))
    rnd = random.Random(3)
    for _ in range(14):
        x, y = rnd.randrange(3, s - 3), rnd.randrange(3, s - 3)
        d.point((x, y), fill=rgba(rnd.choice([YELLOW, CYAN, (255, 255, 255)])))
    return save(im, BT, "marquee")


def floor_pink():
    im = Image.new("RGBA", (16, 16), rgba((230, 110, 190)))
    px = im.load()
    for y in range(16):
        for x in range(16):
            if x % 8 == 0 or y % 8 == 0:
                px[x, y] = rgba((190, 70, 150))
            elif (x % 8 in (1, 7)) or (y % 8 in (1, 7)):
                px[x, y] = rgba((240, 140, 205))
    return save(im, BT, "claw_floor")


def panel(name, draw_fn):
    s = 32
    im = Image.new("RGBA", (s, s), rgba(DARK))
    d = ImageDraw.Draw(im)
    d.rectangle([1, 1, s - 2, s - 2], outline=rgba(CYAN))
    d.rectangle([2, 2, s - 3, s - 3], outline=rgba((30, 90, 110)))
    draw_fn(d, im)
    return save(im, BT, name)


def claw_front(d, im):
    # (la ventanita de premios la dibuja el renderizador) y ranura de la moneda
    d.rectangle([21, 8, 25, 14], fill=rgba((40, 30, 50)), outline=rgba(PINK))
    d.line([(23, 9), (23, 13)], fill=rgba((10, 6, 16)))
    # estrellita
    for (x, y) in ((22, 22), (24, 20), (26, 22), (24, 24)):
        d.point((x, y), fill=rgba(YELLOW))
    d.point((24, 22), fill=rgba((255, 255, 255)))


def pusher_front(d, im):
    d.rectangle([4, 18, 27, 25], fill=rgba((8, 4, 14)), outline=rgba(YELLOW))
    for x in range(6, 26, 4):
        d.ellipse([x, 21, x + 2, 23], fill=rgba((232, 184, 48)))
    d.rectangle([12, 6, 19, 9], fill=rgba((40, 30, 50)), outline=rgba(PINK))


def duck_front(d, im):
    cols = [(255, 216, 58), (255, 90, 90), (79, 195, 255), (91, 224, 91), (255, 139, 216), (255, 154, 46)]
    for i, c in enumerate(cols):
        x = 5 + (i % 3) * 8
        y = 7 + (i // 3) * 9
        d.ellipse([x, y, x + 5, y + 5], fill=rgba(c), outline=rgba((255, 255, 255)))
    d.rectangle([5, 25, 26, 27], fill=rgba(PINK))


def hoop_front(d, im):
    """Frente de la canasta: un balón de básquet grande abajo y franjas naranjas."""
    org = (255, 122, 30)
    d.rectangle([3, 13, 28, 14], fill=rgba(org))
    d.ellipse([10, 17, 22, 29], fill=rgba(org), outline=rgba((120, 40, 10)))
    d.line([(16, 17), (16, 29)], fill=rgba((40, 14, 6)))
    d.line([(10, 23), (22, 23)], fill=rgba((40, 14, 6)))
    d.arc([6, 17, 14, 29], -60, 60, fill=rgba((40, 14, 6)))
    d.arc([18, 17, 26, 29], 120, 240, fill=rgba((40, 14, 6)))
    for x in (5, 26):
        for y in range(18, 29, 3):
            d.point((x, y), fill=rgba(YELLOW))


def hoop_back():
    """Pared del fondo de la canasta: cancha de noche con luces."""
    s = 32
    im = Image.new("RGBA", (s, s), rgba((20, 10, 44)))
    d = ImageDraw.Draw(im)
    for y in range(s):
        k = y / s
        d.line([(0, y), (s, y)], fill=rgba((int(20 + 30 * k), int(10 + 12 * k), int(44 + 20 * k))))
    for x in range(2, s, 6):
        d.ellipse([x, 2, x + 2, 4], fill=rgba((255, 236, 170)))
    d.line([(0, 27), (s, 27)], fill=rgba((255, 122, 30)))
    d.line([(0, 29), (s, 29)], fill=rgba(CYAN))
    return save(im, BT, "hoop_back")


def mole_front(d, im):
    """Frente del topo: un topito asomando de su agujero y pasto."""
    br, dk = (122, 82, 48), (80, 50, 26)
    d.rectangle([3, 26, 28, 28], fill=rgba((80, 170, 60)))
    d.ellipse([9, 24, 22, 29], fill=rgba((20, 10, 6)))
    d.rectangle([11, 14, 20, 26], fill=rgba(br))
    d.rectangle([12, 12, 19, 14], fill=rgba(br))
    d.point((13, 17), fill=rgba((10, 10, 16)))
    d.point((18, 17), fill=rgba((10, 10, 16)))
    d.rectangle([15, 19, 16, 20], fill=rgba((255, 140, 168)))
    d.point((15, 21), fill=rgba((255, 255, 255)))
    d.point((16, 21), fill=rgba((255, 255, 255)))
    d.point((10, 13), fill=rgba(dk))
    d.point((21, 13), fill=rgba(dk))
    for (x, y) in ((5, 6), (26, 8), (6, 18), (25, 20)):
        d.point((x, y), fill=rgba(YELLOW))


def mole_table():
    """La mesa del topo: pasto de caricatura."""
    im = Image.new("RGBA", (16, 16), rgba((86, 176, 64)))
    px = im.load()
    rnd = random.Random(5)
    for y in range(16):
        for x in range(16):
            v = rnd.random()
            if v < 0.18:
                px[x, y] = rgba((70, 150, 52))
            elif v < 0.26:
                px[x, y] = rgba((110, 200, 80))
    return save(im, BT, "mole_table")


def mole_back():
    """Pared de atrás del topo: cielo de día con nubes y colinas."""
    s = 32
    im = Image.new("RGBA", (s, s), rgba((120, 200, 255)))
    d = ImageDraw.Draw(im)
    for y in range(s):
        k = y / s
        d.line([(0, y), (s, y)], fill=rgba((int(90 + 60 * k), int(180 + 40 * k), 255)))
    for (cx, cy) in ((7, 6), (22, 10)):
        d.ellipse([cx - 4, cy - 2, cx + 4, cy + 2], fill=rgba((255, 255, 255)))
    d.ellipse([-6, 22, 18, 40], fill=rgba((86, 176, 64)))
    d.ellipse([12, 24, 40, 42], fill=rgba((70, 150, 52)))
    return save(im, BT, "mole_back")


def skee_front(d, im):
    """Frente del Skee-Ball: los aros de colores (diana) y una bola."""
    for r, col in ((11, (42, 100, 200)), (8, (42, 160, 80)), (5, (232, 48, 64)), (2, (255, 200, 48))):
        d.ellipse([16 - r, 19 - r, 16 + r, 19 + r], fill=rgba(col))
    d.rectangle([3, 3, 28, 5], fill=rgba(CYAN))
    d.ellipse([23, 25, 28, 30], fill=rgba((154, 98, 52)))


def skee_back():
    """Pared del fondo del Skee-Ball: azul de noche con estrellitas y rayas de neón."""
    s = 32
    im = Image.new("RGBA", (s, s), rgba((14, 22, 60)))
    d = ImageDraw.Draw(im)
    for y in range(s):
        k = y / s
        d.line([(0, y), (s, y)], fill=rgba((int(14 + 10 * k), int(22 + 30 * k), int(60 + 50 * k))))
    rnd = random.Random(3)
    for _ in range(14):
        d.point((rnd.randrange(s), rnd.randrange(s)), fill=rgba((255, 255, 220)))
    d.line([(0, 30), (s, 30)], fill=rgba(CYAN))
    d.line([(0, 28), (s, 28)], fill=rgba(PINK))
    return save(im, BT, "skee_back")


def pusher_table():
    im = Image.new("RGBA", (16, 16), rgba((40, 46, 78)))
    px = im.load()
    for y in range(16):
        for x in range(16):
            if x % 4 == 0:
                px[x, y] = rgba((52, 60, 98))
    return save(im, BT, "pusher_table")


def pusher_back():
    s = 32
    im = Image.new("RGBA", (s, s), rgba((30, 10, 60)))
    d = ImageDraw.Draw(im)
    for r, col in ((14, PINK), (10, CYAN), (6, YELLOW)):
        d.ellipse([16 - r, 30 - r, 16 + r, 30 + r], outline=rgba(col))
    rnd = random.Random(7)
    for _ in range(18):
        d.point((rnd.randrange(s), rnd.randrange(16)), fill=rgba((255, 255, 255)))
    return save(im, BT, "pusher_back")


def frame_gold():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            v = 0.75 + 0.25 * math.sin((x + y) / 3.0)
            px[x, y] = rgba((int(224 * v), int(176 * v), int(64 * v)))
    return save(im, BT, "gold_frame")


def bezel():
    im = Image.new("RGBA", (16, 16), rgba((12, 12, 16)))
    px = im.load()
    for i in range(16):
        px[i, 0] = rgba((50, 50, 64))
    return save(im, BT, "bezel")


def speaker():
    im = Image.new("RGBA", (16, 16), rgba((20, 14, 30)))
    px = im.load()
    for y in range(1, 15, 2):
        for x in range(1, 15, 2):
            if (x - 7.5) ** 2 + (y - 7.5) ** 2 < 49:
                px[x, y] = rgba((8, 4, 12))
    return save(im, BT, "speaker")


# ================================================================== texturas de los renderizadores

def white():
    return save(Image.new("RGBA", (4, 4), (255, 255, 255, 255)), ET, "white")


def coin_face():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse([0, 0, 15, 15], fill=rgba((232, 184, 48)), outline=rgba((168, 122, 24)))
    d.ellipse([4, 4, 11, 11], outline=rgba((255, 230, 140)))
    return save(im, ET, "coin_face")


def coin():
    """Moneda arcade de metal: dorado con degradado, orilla en relieve, estrella al centro y la orilla estriada (anillo de afuera)."""
    s = 32
    im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    px = im.load()
    c = (s - 1) / 2
    for y in range(s):
        for x in range(s):
            dx, dy = x - c, y - c
            r = math.hypot(dx, dy) / c
            if r > 1.0:
                continue
            # luz de arriba a la izquierda
            lgt = 0.5 - (dx + dy) / (2 * c) * 0.35
            if r > 0.86:
                # orilla estriada
                k = 0.62 + 0.25 * (1 if (int(math.atan2(dy, dx) / math.pi * 24) % 2 == 0) else 0)
            elif r > 0.74:
                k = 1.05 + lgt * 0.35   # aro en relieve (brilla)
            elif r > 0.70:
                k = 0.62
            else:
                k = 0.78 + lgt * 0.45 + 0.08 * math.sin(r * 9)
            gold = (255 * k, 196 * k, 62 * k)
            px[x, y] = tuple(max(0, min(255, int(v))) for v in gold) + (255,)
    # estrella en relieve al centro
    d = ImageDraw.Draw(im)
    pts = []
    for i in range(10):
        a = -math.pi / 2 + i * math.pi / 5
        rr = 8 if i % 2 == 0 else 3.4
        pts.append((c + rr * math.cos(a), c + rr * math.sin(a)))
    d.polygon([(x + 0.7, y + 0.7) for x, y in pts], fill=(150, 98, 20, 255))
    d.polygon(pts, fill=(255, 236, 150, 255))
    return save(im, ET, "coin")


def tile(name, base, grout, size=4):
    im = Image.new("RGBA", (16, 16), rgba(base))
    px = im.load()
    for y in range(16):
        for x in range(16):
            if x % size == 0 or y % size == 0:
                px[x, y] = rgba(grout)
            elif (x % size == 1 or y % size == 1):
                px[x, y] = rgba(tuple(min(255, v + 10) for v in base))
    return save(im, BT, name)


def metal_plate():
    """Lámina de metal con relieve de diamantes (mesa del empuja-monedas)."""
    im = Image.new("RGBA", (16, 16), rgba((70, 78, 110)))
    px = im.load()
    for y in range(16):
        for x in range(16):
            if (x + 2 * y) % 8 == 0 or (x - 2 * y) % 8 == 4:
                px[x, y] = rgba((112, 122, 160))
            elif (x + 2 * y) % 8 == 1:
                px[x, y] = rgba((52, 58, 86))
    return save(im, BT, "pusher_plate")


def duck_back():
    """Fondo de la carrera de patos: cielo de feria con olas y estrellitas."""
    s = 32
    im = Image.new("RGBA", (s, s), rgba((14, 30, 80)))
    d = ImageDraw.Draw(im)
    for y in range(s):
        k = y / s
        d.line([(0, y), (s, y)], fill=rgba((int(14 + 20 * k), int(30 + 50 * k), int(80 + 70 * k))))
    for x in range(s):
        y = int(24 + 2 * math.sin(x / 32 * math.pi * 4))
        d.point((x, y), fill=rgba((120, 200, 255)))
        d.point((x, y + 4), fill=rgba((90, 170, 240)))
    rnd = random.Random(11)
    for _ in range(10):
        d.point((rnd.randrange(s), rnd.randrange(18)), fill=rgba((255, 255, 210)))
    return save(im, BT, "duck_back")


def duck_console():
    s = 32
    im = Image.new("RGBA", (s, s), rgba((24, 14, 50)))
    d = ImageDraw.Draw(im)
    d.line([(0, 2), (s, 2)], fill=rgba(YELLOW))
    d.line([(0, s - 3), (s, s - 3)], fill=rgba(PINK))
    for x in range(0, s, 8):
        d.rectangle([x + 2, 8, x + 5, 22], outline=rgba((60, 40, 100)))
    return save(im, BT, "duck_console")


def stripes():
    """Toldo de feria (rayas rojas y blancas)."""
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = rgba((235, 40, 50) if (x // 4) % 2 == 0 else (250, 245, 235))
    return save(im, BT, "awning")


def duck_body():
    """El pato en tonos de gris (el renderizador le pone el color): cuerpo, cabeza, ala, cola."""
    s = 32
    im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    base, light, dark = (235, 235, 235), (255, 255, 255), (170, 170, 170)
    d.ellipse([3, 14, 27, 29], fill=rgba(dark))
    d.ellipse([4, 14, 26, 27], fill=rgba(base))
    d.polygon([(2, 15), (8, 18), (5, 22)], fill=rgba(base))                     # cola
    d.ellipse([15, 3, 27, 15], fill=rgba(dark))
    d.ellipse([15, 3, 26, 14], fill=rgba(base))                                 # cabeza
    d.ellipse([9, 17, 19, 23], fill=rgba(light))                                # ala
    d.arc([9, 17, 19, 23], 20, 160, fill=rgba(dark))
    d.ellipse([17, 5, 21, 8], fill=rgba(light))
    return save(im, ET, "duck_body")


def duck_detail():
    s = 32
    im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.polygon([(25, 8), (31, 9), (31, 11), (25, 12)], fill=rgba((255, 140, 30)))   # pico
    d.line([(25, 10), (30, 10)], fill=rgba((200, 90, 10)))
    d.rectangle([21, 6, 22, 8], fill=rgba((20, 16, 24)))                          # ojo
    d.point((21, 6), fill=rgba((255, 255, 255)))
    # agua alrededor
    for x in range(0, s, 3):
        d.point((x, 29), fill=rgba((200, 235, 255)))
    return save(im, ET, "duck_detail")


# ================================================================== modelos

def split(boxes, render_cutout=True):
    """De cajas en bloques (coordenadas del renderizador) a elementos de los modelos de abajo y de arriba."""
    lower, upper = [], []
    for (x0, y0, z0, x1, y1, z1, tex, faces) in boxes:
        # coordenadas del modelo con el frente al norte: x del modelo = (0.5 - x) * 16; z del modelo = (0.5 - z) * 16
        mx0, mx1 = sorted(((0.5 - x0) * 16, (0.5 - x1) * 16))
        mz0, mz1 = sorted(((0.5 - z0) * 16, (0.5 - z1) * 16))
        fc = None
        if faces:
            # caras en el sistema del renderizador: front (+z) = north del modelo; right (+x) = west del modelo
            m = {"front": "north", "back": "south", "right": "west", "left": "east", "up": "up", "down": "down"}
            fc = [m[f] for f in faces]
        for (lo, hi, out, off) in ((0, 1, lower, 0), (1, 2, upper, 16)):
            a, b = max(y0, lo), min(y1, hi)
            if b - a <= 1e-6:
                continue
            out.append(dm.box([mx0, a * 16 - off, mz0], [mx1, b * 16 - off, mz1], tex, faces=fc))
    return lower, upper


def textured(tex_map):
    """Caja con textura distinta por cara: tex_map = {cara del renderizador: textura}; se arma con una caja por cara."""
    return tex_map


def machine(name, boxes):
    lower, upper = split(boxes)
    for part, els in (("lower", lower), ("upper", upper)):
        m = dm.emit(els, {}, T("cab"))
        m["render_type"] = "minecraft:cutout"
        dm.write(os.path.join(A, "models", "block", "arcade", f"{name}_{part}.json"), m)
    # objeto: las dos mitades juntas
    full = lower + [dict(e, **{"from": [e["from"][0], e["from"][1] + 16, e["from"][2]], "to": [e["to"][0], e["to"][1] + 16, e["to"][2]]}) for e in upper]
    m = dm.emit(full, {}, T("cab"))
    m["render_type"] = "minecraft:cutout"
    dm.write(os.path.join(A, "models", "block", "arcade", f"{name}_full.json"), m)
    v = {}
    for f, y in DIRS:
        for half in ("lower", "upper"):
            v[f"facing={f},half={half}"] = {"model": f"casino:block/arcade/{name}_{half}", "y": y}
    dm.write(os.path.join(A, "blockstates", name + ".json"), {"variants": v})
    disp = {"gui": {"rotation": [30, 225, 0], "translation": [0, -2.5, 0], "scale": [0.33, 0.33, 0.33]},
            "ground": {"translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -4, 0], "scale": [0.35, 0.35, 0.35]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.2, 0.2, 0.2]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.2, 0.2, 0.2]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.22, 0.22, 0.22]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.22, 0.22, 0.22]}}
    dm.write(os.path.join(A, "models", "item", name + ".json"), {"parent": f"casino:block/arcade/{name}_full", "display": disp})


def body(y0, y1, front, z1=0.47, x=0.47, back=-0.47):
    """El cuerpo del mueble: costados de neón, frente con su panel, atrás y arriba oscuros."""
    return [(-x, y0, back, x, y1, z1, "a_side", ["left", "right"]),
            (-x, y0, back, x, y1, z1, front, ["front"]),
            (-x, y0, back, x, y1, z1, "a_cab", ["back", "up", "down"])]


def common_top(y0):
    """Letrero de arriba (el texto y los foquitos los pone el renderizador) y tiras de neón en las esquinas del frente."""
    return (body(y0, 2.0, "a_marquee")
            + [(-0.49, 0.0, 0.44, -0.46, 2.0, 0.49, "a_neon_p", None),
               (0.46, 0.0, 0.44, 0.49, 2.0, 0.49, "a_neon_c", None),
               (-0.47, 0.0, -0.47, 0.47, 0.05, 0.49, "a_chrome", None)])


def glass_box(y0, y1, x=0.45, zb=-0.45, zf=0.455):
    t = 0.006
    return [(-x, y0, zf, x, y1, zf + t, "a_glass", ["front", "back"]),
            (-x, y0, zb - t, x, y1, zb, "a_glass", ["front", "back"]),
            (-x - t, y0, zb, -x, y1, zf, "a_glass", ["left", "right"]),
            (x, y0, zb, x + t, y1, zf, "a_glass", ["left", "right"])]


def posts(y0, y1, x=0.45, zb=-0.45, zf=0.455):
    w = 0.025
    out = []
    for px in (-x - w, x):
        for pz in (zb - w, zf):
            out.append((px, y0, pz, px + w, y1, pz + w, "a_chrome", None))
    return out


def claw_model():
    b = body(0.0, 0.92, "a_claw_front")
    b += [(-0.45, 0.86, 0.47, 0.45, 0.93, 0.585, "a_cab", None),               # repisa de controles
          (-0.45, 0.85, 0.585, 0.45, 0.93, 0.595, "a_neon_c", None),
          (-0.44, 0.92, -0.44, 0.44, 0.94, 0.44, "a_floor", ["up"])]           # piso del foso
    # paredes de la boca (vidrio con orilla cromada)
    cx, cz, r = -0.22, 0.22, 0.09
    b += [(cx - r, 0.94, cz - r - 0.006, cx + r, 1.10, cz - r, "a_glass", ["front", "back"]),
          (cx - r - 0.006, 0.94, cz - r, cx - r, 1.10, cz + r, "a_glass", ["left", "right"]),
          (cx + r, 0.94, cz - r, cx + r + 0.006, 1.10, cz + r, "a_glass", ["left", "right"]),
          (cx - r - 0.006, 1.10, cz - r - 0.006, cx + r + 0.006, 1.115, cz - r, "a_chrome", None),
          (cx - r - 0.006, 1.10, cz - r, cx - r, 1.115, cz + r, "a_chrome", None),
          (cx + r, 1.10, cz - r, cx + r + 0.006, 1.115, cz + r, "a_chrome", None)]
    b += glass_box(0.94, 1.78) + posts(0.92, 1.80)
    b += [(-0.44, 1.735, -0.44, -0.41, 1.765, 0.44, "a_chrome", None),           # rieles de la garra
          (0.41, 1.735, -0.44, 0.44, 1.765, 0.44, "a_chrome", None)]
    b += common_top(1.80)
    machine("claw_machine", b)


def pusher_model():
    """Empuja-monedas de dos pisos: la mesa de abajo (y = 0.70), el empujador que pasa por debajo de la pared del fondo (lo dibuja el
    renderizador), la boca de pago abajo al frente con su charola, la pantalla del BONUS y el eje del péndulo arriba."""
    b = body(0.0, 0.26, "a_pusher_front")
    b += [(-0.42, 0.26, 0.40, 0.42, 0.30, 0.62, "a_chrome", None),               # charola (sale de la boca)
          (-0.42, 0.30, 0.585, 0.42, 0.36, 0.62, "a_chrome", None),              # orilla de la charola
          (-0.42, 0.30, -0.47, 0.42, 0.66, 0.40, "a_cab", None),                  # adentro, debajo de la mesa
          (-0.40, 0.66, -0.47, 0.40, 0.70, 0.40, "a_plate", ["up", "front"]),     # mesa
          (-0.42, 0.66, -0.47, -0.40, 0.70, 0.14, "a_chrome", None),              # orillas (hasta los canales)
          (0.40, 0.66, -0.47, 0.42, 0.70, 0.14, "a_chrome", None),
          (-0.47, 0.26, -0.47, -0.42, 1.80, 0.47, "a_side", ["left", "right"]),   # costados
          (-0.47, 0.26, -0.47, -0.42, 1.80, 0.47, "a_cab", ["front", "back", "up"]),
          (0.42, 0.26, -0.47, 0.47, 1.80, 0.47, "a_side", ["left", "right"]),
          (0.42, 0.26, -0.47, 0.47, 1.80, 0.47, "a_cab", ["front", "back", "up"]),
          (-0.42, 0.70, -0.47, 0.42, 1.80, -0.46, "a_cab", ["front", "back"]),    # fondo
          (-0.42, 0.815, -0.46, 0.42, 1.24, -0.40, "a_pusher_back", ["front"]),   # pared que raspa el piso de arriba
          (-0.42, 0.815, -0.46, 0.42, 1.24, -0.40, "a_chrome", ["down", "up"]),
          (-0.42, 1.24, -0.46, 0.42, 1.80, -0.42, "a_cab", ["front", "down"]),    # detrás de la pantalla
          (-0.39, 1.25, -0.42, 0.39, 1.59, -0.405, "a_bezel", ["front", "down", "up", "left", "right"]),
          (-0.05, 1.58, -0.33, 0.05, 1.67, -0.42, "a_chrome", None),              # eje del péndulo
          (-0.42, 0.74, 0.455, 0.42, 1.80, 0.461, "a_glass", ["front", "back"]),  # vidrio (abajo queda la ranura de pago)
          (-0.47, 0.70, 0.455, 0.47, 0.74, 0.47, "a_neon_c", None)]               # tira de neón sobre la ranura
    b += common_top(1.80)
    machine("coin_pusher", b)


LANES = 6


def lane(i):
    """Carril i (0 = el de enfrente): centro en z, ancho y altura del agua (más altos hacia atrás, como gradas)."""
    return 0.38 - 0.13 * i, 0.13, 0.74 + 0.06 * i


def split3(boxes):
    """Como split, pero para un mueble de 3 de ancho: corta cada caja por bloque (x de -1.5 a 1.5) y por mitad (abajo/arriba)."""
    parts = {}
    for k, ox in enumerate((-1, 0, 1)):
        cut = []
        for (x0, y0, z0, x1, y1, z1, tex, faces) in boxes:
            a, b2 = max(x0, ox - 0.5), min(x1, ox + 0.5)
            if b2 - a <= 1e-6:
                continue
            cut.append((a - ox, y0, z0, b2 - ox, y1, z1, tex, faces))
        parts[k] = split(cut)
    return parts


def wide_machine(name, boxes):
    parts = split3(boxes)
    full = []
    for k, (lower, upper) in parts.items():
        for half, els in (("lower", lower), ("upper", upper)):
            m = dm.emit(els, {}, T("cab"))
            m["render_type"] = "minecraft:cutout"
            dm.write(os.path.join(A, "models", "block", "arcade", f"{name}_{half}_{k}.json"), m)
        # el modelo del objeto: las seis piezas juntas (x del modelo: la parte 0, izquierda del jugador, queda en +16)
        sx = (1 - k) * 16
        for e in lower:
            full.append(dict(e, **{"from": [e["from"][0] + sx, e["from"][1], e["from"][2]], "to": [e["to"][0] + sx, e["to"][1], e["to"][2]]}))
        for e in upper:
            full.append(dict(e, **{"from": [e["from"][0] + sx, e["from"][1] + 16, e["from"][2]], "to": [e["to"][0] + sx, e["to"][1] + 16, e["to"][2]]}))
    m = dm.emit(full, {}, T("cab"))
    m["render_type"] = "minecraft:cutout"
    dm.write(os.path.join(A, "models", "block", "arcade", f"{name}_full.json"), m)
    v = {}
    for f, y in DIRS:
        for half in ("lower", "upper"):
            for k in range(3):
                v[f"facing={f},half={half},part={k}"] = {"model": f"casino:block/arcade/{name}_{half}_{k}", "y": y}
    dm.write(os.path.join(A, "blockstates", name + ".json"), {"variants": v})
    disp = {"gui": {"rotation": [30, 225, 0], "translation": [0, -1, 0], "scale": [0.2, 0.2, 0.2]},
            "ground": {"translation": [0, 3, 0], "scale": [0.12, 0.12, 0.12]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2, 0], "scale": [0.22, 0.22, 0.22]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.12, 0.12, 0.12]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.12, 0.12, 0.12]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.14, 0.14, 0.14]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.14, 0.14, 0.14]}}
    dm.write(os.path.join(A, "models", "item", name + ".json"), {"parent": f"casino:block/arcade/{name}_full", "display": disp})


def ducks_model():
    """Carrera de patos de feria: tres de ancho. Abajo el mueble con la repisa de los seis botones; arriba la pileta con seis carriles
    en gradas (el de atrás más alto), el fondo con el tablero (lo dibuja el renderizador), el toldo a rayas y el letrero."""
    b = [(-1.47, 0.0, -0.47, 1.47, 0.62, 0.47, "a_side", ["left", "right"]),
         (-1.47, 0.0, -0.47, 1.47, 0.62, 0.47, "a_duck_console", ["front"]),
         (-1.47, 0.0, -0.47, 1.47, 0.62, 0.47, "a_cab", ["back", "down"]),
         (-1.42, 0.55, 0.47, 1.42, 0.62, 0.60, "a_cab", None),                    # repisa de los botones
         (-1.42, 0.54, 0.60, 1.42, 0.62, 0.61, "a_neon_p", None),
         (-1.47, 0.62, -0.47, 1.47, 1.86, -0.40, "a_duck_back", ["front"]),       # fondo
         (-1.47, 0.62, -0.47, 1.47, 1.86, -0.40, "a_cab", ["back", "up", "left", "right"]),
         (-1.47, 0.62, -0.40, -1.40, 1.20, 0.47, "a_tile", None),                 # paredes de la pileta
         (1.40, 0.62, -0.40, 1.47, 1.20, 0.47, "a_tile", None),
         (-1.40, 0.62, 0.455, 1.40, 0.80, 0.461, "a_glass", ["front", "back"]),   # vidrio bajito del frente
         (-1.50, 0.0, -0.47, -1.47, 2.0, 0.49, "a_neon_p", None),                 # postes de neón
         (1.47, 0.0, -0.47, 1.50, 2.0, 0.49, "a_neon_c", None),
         (-1.47, 1.86, -0.47, 1.47, 1.92, 0.30, "a_awning", ["up", "down", "left", "right"]),   # toldo
         (-1.47, 1.84, 0.30, 1.47, 2.0, 0.47, "a_marquee", ["front", "up", "down", "back"]),    # letrero
         (-1.47, 1.84, 0.30, 1.47, 2.0, 0.47, "a_side", ["left", "right"])]
    for i in range(LANES):
        zc, w, y = lane(i)
        z0, z1 = zc - w / 2, zc + w / 2
        b.append((-1.40, 0.62, z0, 1.40, y - 0.03, z1, "a_tile", ["up", "front"]))
    wide_machine("duck_race", b)


def split_deep(boxes):
    """Para un mueble de dos de fondo: corta cada caja por bloque (z de -1.5 a -0.5 es el de atrás, parte 1) y por mitad."""
    parts = {}
    for k, oz in enumerate((0, -1)):
        cut = []
        for (x0, y0, z0, x1, y1, z1, tex, faces) in boxes:
            a, b2 = max(z0, oz - 0.5), min(z1, oz + 0.5)
            if b2 - a <= 1e-6:
                continue
            cut.append((x0, y0, a - oz, x1, y1, b2 - oz, tex, faces))
        parts[k] = split(cut)
    return parts


def deep_machine(name, boxes):
    parts = split_deep(boxes)
    full = []
    for k, (lower, upper) in parts.items():
        for half, els in (("lower", lower), ("upper", upper)):
            m = dm.emit(els, {}, T("cab"))
            m["render_type"] = "minecraft:cutout"
            dm.write(os.path.join(A, "models", "block", "arcade", f"{name}_{half}_{k}.json"), m)
        # el objeto: las cuatro piezas juntas (la de atrás queda en z + 16 del modelo)
        sz = k * 16
        for e in lower:
            full.append(dict(e, **{"from": [e["from"][0], e["from"][1], e["from"][2] + sz], "to": [e["to"][0], e["to"][1], e["to"][2] + sz]}))
        for e in upper:
            full.append(dict(e, **{"from": [e["from"][0], e["from"][1] + 16, e["from"][2] + sz], "to": [e["to"][0], e["to"][1] + 16, e["to"][2] + sz]}))
    m = dm.emit(full, {}, T("cab"))
    m["render_type"] = "minecraft:cutout"
    dm.write(os.path.join(A, "models", "block", "arcade", f"{name}_full.json"), m)
    v = {}
    for f, y in DIRS:
        for half in ("lower", "upper"):
            for k in range(2):
                v[f"facing={f},half={half},part={k}"] = {"model": f"casino:block/arcade/{name}_{half}_{k}", "y": y}
    dm.write(os.path.join(A, "blockstates", name + ".json"), {"variants": v})
    disp = {"gui": {"rotation": [30, 225, 0], "translation": [1, -1.5, 0], "scale": [0.24, 0.24, 0.24]},
            "ground": {"translation": [0, 3, 0], "scale": [0.14, 0.14, 0.14]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2, 0], "scale": [0.26, 0.26, 0.26]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.14, 0.14, 0.14]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.14, 0.14, 0.14]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.16, 0.16, 0.16]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.16, 0.16, 0.16]}}
    dm.write(os.path.join(A, "models", "item", name + ".json"), {"parent": f"casino:block/arcade/{name}_full", "display": disp})


def hoop_model():
    """Canasta de feria: un bloque de ancho y dos de fondo. Al frente el mueble con la charola donde regresan los balones; atrás la base
    de la rampa y la pared del fondo. La rampa, el tablero, el aro, la red, la jaula y el marcador los dibuja el renderizador."""
    b = [(-0.47, 0.0, -0.5, 0.47, 0.90, 0.47, "a_side", ["left", "right"]),
         (-0.47, 0.0, -0.5, 0.47, 0.90, 0.47, "a_hoop_front", ["front"]),
         (-0.47, 0.0, -0.5, 0.47, 0.90, 0.47, "a_cab", ["up", "down"]),
         (-0.44, 0.90, 0.44, 0.44, 0.985, 0.48, "a_chrome", None),               # orilla de la charola
         (-0.50, 0.90, -0.5, -0.465, 1.12, 0.47, "a_neon_p", None),              # paredes bajitas del carril
         (0.465, 0.90, -0.5, 0.50, 1.12, 0.47, "a_neon_c", None),
         (-0.50, 0.0, 0.44, -0.47, 0.90, 0.49, "a_neon_p", None),                # tiras de neón del frente
         (0.47, 0.0, 0.44, 0.50, 0.90, 0.49, "a_neon_c", None),
         (-0.47, 0.0, -1.47, 0.47, 0.95, -0.5, "a_side", ["left", "right"]),     # base de atrás
         (-0.47, 0.0, -1.47, 0.47, 0.95, -0.5, "a_cab", ["up", "down", "back"]),
         (-0.50, 0.90, -1.44, -0.465, 1.12, -0.5, "a_neon_p", None),
         (0.465, 0.90, -1.44, 0.50, 1.12, -0.5, "a_neon_c", None),
         (-0.50, 0.97, -1.50, 0.50, 2.0, -1.44, "a_hoop_back", ["front"]),      # pared del fondo
         (-0.50, 0.97, -1.50, 0.50, 2.0, -1.44, "a_cab", ["back", "up", "left", "right"])]
    deep_machine("hoop_machine", b)


def mole_model():
    """Golpea al topo: mesa bajita de pasto con 9 agujeros (los agujeros, los topos, el mazo y el marcador los dibuja el renderizador),
    torre de atrás con el cielo y letrero arriba."""
    b = [(-0.47, 0.0, -0.47, 0.47, 0.78, 0.47, "a_side", ["left", "right"]),
         (-0.47, 0.0, -0.47, 0.47, 0.78, 0.47, "a_mole_front", ["front"]),
         (-0.47, 0.0, -0.47, 0.47, 0.78, 0.47, "a_cab", ["back", "down"]),
         (-0.47, 0.78, -0.27, 0.47, 0.80, 0.47, "a_mole_table", ["up"]),        # mesa de pasto
         (-0.47, 0.78, -0.27, 0.47, 0.80, 0.47, "a_chrome", ["front", "left", "right"]),
         (-0.47, 0.76, 0.47, 0.47, 0.84, 0.50, "a_neon_p", None),               # orilla acolchada
         (-0.50, 0.80, -0.27, -0.47, 0.88, 0.47, "a_neon_c", None),             # orillas de los lados
         (0.47, 0.80, -0.27, 0.50, 0.88, 0.47, "a_neon_c", None),
         (-0.50, 0.0, 0.44, -0.47, 0.76, 0.49, "a_neon_p", None),               # tiras del frente
         (0.47, 0.0, 0.44, 0.50, 0.76, 0.49, "a_neon_c", None),
         (-0.47, 0.78, -0.47, 0.47, 1.78, -0.27, "a_mole_back", ["front"]),     # torre de atrás
         (-0.47, 0.78, -0.47, 0.47, 1.78, -0.27, "a_side", ["left", "right"]),
         (-0.47, 0.78, -0.47, 0.47, 1.78, -0.27, "a_cab", ["back", "up"]),
         (-0.49, 1.78, -0.47, 0.49, 2.0, -0.18, "a_marquee", ["front", "up", "down"]),   # letrero
         (-0.49, 1.78, -0.47, 0.49, 2.0, -0.18, "a_side", ["left", "right"]),
         (-0.49, 1.78, -0.47, 0.49, 2.0, -0.18, "a_cab", ["back"])]
    machine("mole_machine", b)


def skee_model():
    """Skee-Ball: dos de fondo. Al frente el mueble con la charola de las bolas; orillas de la pista a los dos lados; atrás la base del
    tablero y la pared del fondo. La pista, la rampita, el tablero de los aros, la red y el marcador los dibuja el renderizador."""
    b = [(-0.47, 0.0, -0.5, 0.47, 0.78, 0.47, "a_side", ["left", "right"]),
         (-0.47, 0.0, -0.5, 0.47, 0.78, 0.47, "a_skee_front", ["front"]),
         (-0.47, 0.0, -0.5, 0.47, 0.78, 0.47, "a_cab", ["up", "down"]),
         (-0.40, 0.78, 0.44, 0.40, 0.88, 0.48, "a_chrome", None),               # orilla de la charola
         (-0.47, 0.78, -0.5, -0.37, 0.96, 0.47, "a_neon_p", None),              # orillas de la pista
         (0.37, 0.78, -0.5, 0.47, 0.96, 0.47, "a_neon_c", None),
         (-0.50, 0.0, 0.44, -0.47, 0.96, 0.49, "a_neon_p", None),
         (0.47, 0.0, 0.44, 0.50, 0.96, 0.49, "a_neon_c", None),
         (-0.47, 0.0, -1.47, 0.47, 0.68, -0.5, "a_side", ["left", "right"]),    # base de atrás
         (-0.47, 0.0, -1.47, 0.47, 0.68, -0.5, "a_cab", ["up", "down", "back"]),
         (-0.47, 0.68, -1.44, -0.37, 1.0, -0.5, "a_neon_p", None),
         (0.37, 0.68, -1.44, 0.47, 1.0, -0.5, "a_neon_c", None),
         (-0.50, 0.68, -1.50, 0.50, 2.0, -1.44, "a_skee_back", ["front"]),     # pared del fondo
         (-0.50, 0.68, -1.50, 0.50, 2.0, -1.44, "a_cab", ["back", "up", "left", "right"])]
    deep_machine("skee_ball", b)


def recipes():
    common = {"P": "minecraft:purple_concrete", "G": "minecraft:glass_pane", "I": "minecraft:iron_ingot", "R": "minecraft:redstone_block"}
    dm.recipe("claw_machine", ["PGP", "GTG", "IRI"], dict(common, T="minecraft:tripwire_hook"))
    dm.recipe("coin_pusher", ["PGP", "GOG", "IRI"], dict(common, O="minecraft:gold_ingot"))
    dm.recipe("duck_race", ["PGP", "GFG", "IRI"], dict(common, F="minecraft:feather"))
    dm.recipe("hoop_machine", ["PGP", "GBG", "IRI"], dict(common, B="minecraft:orange_wool"))
    dm.recipe("mole_machine", ["PGP", "GMG", "IRI"], dict(common, M="minecraft:wooden_shovel"))
    dm.recipe("skee_ball", ["PGP", "GSG", "IRI"], dict(common, S="minecraft:snowball"))


if __name__ == "__main__":
    texs = [cab(), side_neon(), chrome(), neon("neon_pink", PINK), neon("neon_cyan", CYAN), glass(), marquee(), floor_pink(),
            panel("claw_front", claw_front), panel("pusher_front", pusher_front),
            panel("duck_front", duck_front), panel("hoop_front", hoop_front), hoop_back(),
            panel("mole_front", mole_front), mole_table(), mole_back(), panel("skee_front", skee_front), skee_back(), pusher_table(), pusher_back(), frame_gold(), bezel(), speaker(),
            tile("pool_tile", (52, 128, 196), (84, 160, 222), 8), metal_plate(), duck_back(), duck_console(), stripes()]
    white()
    coin_face()
    coin()
    ents = [duck_body(), duck_detail()]
    dm.TEX.update({"a_cab": T("cab"), "a_side": T("side_neon"), "a_chrome": T("chrome"), "a_neon_p": T("neon_pink"),
                   "a_neon_c": T("neon_cyan"), "a_glass": T("glass"), "a_marquee": T("marquee"), "a_floor": T("claw_floor"),
                   "a_claw_front": T("claw_front"), "a_pusher_front": T("pusher_front"),
                   "a_duck_front": T("duck_front"), "a_table": T("pusher_table"), "a_pusher_back": T("pusher_back"),
                   "a_gold": T("gold_frame"), "a_bezel": T("bezel"), "a_speaker": T("speaker"),
                   "a_tile": T("pool_tile"), "a_plate": T("pusher_plate"), "a_duck_back": T("duck_back"),
                   "a_duck_console": T("duck_console"), "a_awning": T("awning"),
                   "a_hoop_front": T("hoop_front"), "a_hoop_back": T("hoop_back"),
                   "a_mole_front": T("mole_front"), "a_mole_table": T("mole_table"), "a_mole_back": T("mole_back"),
                   "a_skee_front": T("skee_front"), "a_skee_back": T("skee_back")})
    claw_model()
    pusher_model()
    ducks_model()
    hoop_model()
    mole_model()
    skee_model()
    recipes()
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        sheet = Image.new("RGBA", (10 * 70, 2 * 70 + 200), (40, 40, 40, 255))
        for i, im in enumerate(texs):
            big = im.resize((64, 64), Image.NEAREST)
            sheet.paste(big, ((i % 10) * 70 + 3, (i // 10) * 70 + 3), big)
        x = 3
        for im in ents:
            big = im.resize((im.width * 2 if im.width < 64 else im.width, im.height * 2 if im.width < 64 else im.height), Image.NEAREST)
            sheet.paste(big, (x, 145), big)
            x += big.width + 10
        sheet.save(out)
    print("recursos de la sala recreativa listos")
