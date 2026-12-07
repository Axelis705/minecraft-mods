#!/usr/bin/env python3
"""Dibuja las texturas del mod Renacer (pixel art del altar y la reliquia, y las luces del ritual).

    python3 renacer/herramientas/texturas.py            # escribe en src/main/resources/assets/renacer/textures
    python3 renacer/herramientas/texturas.py --vista x.png   # además una hoja con todo en grande para revisar

Las luces del ritual (circulo, onda, halo, portal, rayo) se dibujan sumando luz (fondo negro = nada), en gris para teñirlas desde el código.
"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "renacer", "textures")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def guardar(img, *ruta):
    p = os.path.join(TEX, *ruta)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)
    return p


# ---------------------------------------------------------------- paletas
OBS = [hexc(c) for c in ("#120a1f", "#1a0f2c", "#22143a", "#2c1a4a", "#3a2460")]
LAGRIMA = [hexc(c) for c in ("#6b2bd9", "#8a3cff", "#b26bff", "#e0b8ff")]
ORO = [hexc(c) for c in ("#5c3d0b", "#8a5f12", "#b8860b", "#e0a92a", "#f6d365", "#fff3b0")]
PIEDRA = [hexc(c) for c in ("#17151b", "#1f1c24", "#28242e", "#322d39", "#3d3746")]
ALMA = [hexc(c) for c in ("#0c4d5c", "#138aa1", "#2fd0e8", "#8ff3ff", "#e6fdff")]


def obsidiana(rnd, tam=16):
    im = Image.new("RGBA", (tam, tam))
    px = im.load()
    for y in range(tam):
        for x in range(tam):
            v = rnd.random()
            c = OBS[1] if v < 0.45 else OBS[2] if v < 0.8 else OBS[0] if v < 0.92 else OBS[3]
            px[x, y] = c
    # vetas
    for _ in range(3):
        x, y = rnd.randrange(tam), rnd.randrange(tam)
        for _ in range(5):
            if 0 <= x < tam and 0 <= y < tam:
                px[x, y] = OBS[4]
            x += rnd.choice((-1, 0, 1))
            y += 1
    # lágrimas moradas (como la obsidiana llorona)
    for _ in range(4):
        x, y = rnd.randrange(1, tam - 1), rnd.randrange(1, tam - 3)
        px[x, y] = LAGRIMA[1]
        px[x, y + 1] = LAGRIMA[2]
        if rnd.random() < 0.6:
            px[x, y + 2] = LAGRIMA[0]
    return im


def altar_base_lado():
    rnd = random.Random(11)
    im = obsidiana(rnd)
    px = im.load()
    # franja de oro arriba y abajo, con remaches
    for x in range(16):
        px[x, 0] = ORO[4]
        px[x, 1] = ORO[3] if x % 4 else ORO[5]
        px[x, 15] = ORO[2]
        px[x, 14] = ORO[1]
    for x in (2, 7, 8, 13):
        px[x, 1] = ORO[5]
    # runa tallada al centro (se ilumina con la capa de brillo)
    for (x, y) in RUNA_BASE:
        px[x, y] = OBS[0]
    return im


# runa del frente de la base (en pixeles de 16x16)
RUNA_BASE = [(7, 5), (8, 5), (6, 6), (9, 6), (7, 7), (8, 7), (7, 8), (8, 8), (5, 9), (10, 9), (7, 9), (8, 9), (7, 10), (8, 10), (6, 11), (9, 11)]


def altar_base_arriba():
    rnd = random.Random(12)
    im = obsidiana(rnd)
    px = im.load()
    # marco de oro
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[x, y] = ORO[3]
    for (x, y) in ((0, 0), (15, 0), (0, 15), (15, 15)):
        px[x, y] = ORO[5]
    # anillo de runas talladas alrededor de la columna
    for a in range(0, 360, 15):
        r = 6.3
        x = int(round(7.5 + r * math.cos(math.radians(a))))
        y = int(round(7.5 + r * math.sin(math.radians(a))))
        if 1 <= x <= 14 and 1 <= y <= 14:
            px[x, y] = ORO[1] if a % 45 else ORO[4]
    return im


def altar_columna():
    rnd = random.Random(21)
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            v = rnd.random()
            px[x, y] = PIEDRA[2] if v < 0.5 else PIEDRA[1] if v < 0.8 else PIEDRA[3] if v < 0.95 else PIEDRA[4]
    # ladrillos pulidos
    for y in (0, 5, 10, 15):
        for x in range(16):
            px[x, y] = PIEDRA[0]
    for y in range(16):
        off = 0 if (y // 5) % 2 == 0 else 4
        for x in (off, off + 8):
            if x < 16 and y % 5:
                px[x % 16, y] = PIEDRA[0]
    # canal tallado donde va la runa que brilla
    for (x, y) in RUNA_COLUMNA:
        px[x, y] = hexc("#0b0a0e")
    return im


# runa vertical de la columna (ojo con lágrima y flecha que sube)
RUNA_COLUMNA = [(7, 1), (8, 1), (6, 2), (9, 2), (6, 3), (9, 3), (7, 4), (8, 4), (7, 3), (8, 3),
                (7, 6), (8, 6), (7, 7), (8, 7), (5, 8), (6, 8), (9, 8), (10, 8), (7, 9), (8, 9),
                (7, 10), (8, 10), (6, 11), (9, 11), (5, 12), (10, 12), (7, 13), (8, 13), (7, 14), (8, 14)]


def brillo_runas(puntos, tam=16, color=ALMA[3]):
    """Capa de brillo (se suma): negro donde no hay runa."""
    im = Image.new("RGBA", (tam, tam), (0, 0, 0, 255))
    px = im.load()
    for (x, y) in puntos:
        px[x, y] = color
    return im


def altar_tapa_lado():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            c = ORO[3]
            if y in (0,):
                c = ORO[5]
            elif y == 1:
                c = ORO[4]
            elif y >= 14:
                c = ORO[1]
            elif (x + y) % 7 == 0:
                c = ORO[2]
            px[x, y] = c
    for x in range(1, 16, 3):
        px[x, 7] = ORO[5]
        px[x, 8] = ORO[2]
    return im


def altar_tapa_arriba():
    rnd = random.Random(31)
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 6.6:
                c = ORO[3] if (x + y) % 3 else ORO[4]
            elif d > 5.6:
                c = ORO[1]
            else:
                # hueco de fuego de alma (se ilumina con la capa de brillo)
                v = rnd.random()
                c = hexc("#06141a") if v < 0.6 else hexc("#0a2530") if v < 0.9 else ALMA[0]
            px[x, y] = c
    return im


def brillo_tapa():
    rnd = random.Random(32)
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    px = im.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d <= 5.6:
                f = max(0.0, 1.0 - d / 5.8) ** 0.7
                f *= 0.65 + 0.35 * rnd.random()
                c = ALMA[3]
                px[x, y] = (int(c[0] * f), int(c[1] * f), int(c[2] * f), 255)
    return im


def altar_oro():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            c = ORO[3]
            if x in (0, 15) or y in (0, 15):
                c = ORO[2]
            if (x * 3 + y) % 9 == 0:
                c = ORO[4]
            px[x, y] = c
    px[4, 3] = ORO[5]
    px[5, 3] = ORO[5]
    px[4, 4] = ORO[5]
    return im


def llama_alma():
    """Llamita de alma para la punta de los pilares (cuadro con transparencia, 4 cuadros animados)."""
    frames = []
    for f in range(4):
        rnd = random.Random(40 + f)
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()
        for y in range(4, 16):
            ancho = (16 - y) * 0.42 + 0.8 + 0.6 * math.sin(f * 1.7 + y * 0.9)
            cx = 7.5 + 0.8 * math.sin(f * 1.3 + y * 0.6)
            for x in range(16):
                d = abs(x - cx)
                if d < ancho:
                    t = d / ancho
                    c = ALMA[4] if t < 0.3 and y > 9 else ALMA[3] if t < 0.55 else ALMA[2] if t < 0.85 else ALMA[1]
                    if rnd.random() < 0.08:
                        continue
                    px[x, y] = c
        frames.append(im)
    hoja = Image.new("RGBA", (16, 64))
    for i, f in enumerate(frames):
        hoja.paste(f, (0, i * 16))
    return hoja


# ---------------------------------------------------------------- reliquia
def reliquia():
    """Relicario de oro con un corazón de cristal de alma que late (8 cuadros)."""
    frames = []
    corazon = [
        "..##.##..",
        ".#######.",
        "#########",
        "#########",
        ".#######.",
        "..#####..",
        "...###...",
        "....#....",
    ]
    for f in range(8):
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = im.load()
        late = 0.5 + 0.5 * math.sin(f / 8 * 2 * math.pi)
        # argolla y cadenita
        for (x, y) in ((7, 0), (8, 0), (6, 1), (9, 1), (7, 2), (8, 2)):
            px[x, y] = ORO[4]
        px[7, 1] = (0, 0, 0, 0)
        px[8, 1] = (0, 0, 0, 0)
        # marco de oro: el contorno del corazón un píxel más grande
        ox, oy = 3, 4
        forma = set()
        for j, fila in enumerate(corazon):
            for i, ch in enumerate(fila):
                if ch == "#":
                    forma.add((ox + i + 0.5, oy + j))
        celdas = {(int(x), y) for (x, y) in forma}
        celdas = {(ox + i, oy + j) for j, fila in enumerate(corazon) for i, ch in enumerate(fila) if ch == "#"}
        borde = set()
        for (x, y) in celdas:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if q not in celdas:
                    borde.add(q)
        for (x, y) in borde:
            if 0 <= x < 16 and 0 <= y < 16:
                px[x, y] = ORO[2] if y > 8 else ORO[3]
        for (x, y) in celdas:
            # cristal de alma: más claro arriba a la izquierda, late de brillo
            g = (x - ox) / 9 * 0.4 + (y - oy) / 8 * 0.6
            base = ALMA[3] if g < 0.35 else ALMA[2] if g < 0.7 else ALMA[1]
            k = 0.78 + 0.22 * late
            px[x, y] = (int(base[0] * k + 30 * late), min(255, int(base[1] * k + 20 * late)), min(255, int(base[2] * k + 10 * late)), 255)
        # brillito que cruza el cristal
        sx = 3 + (f * 2) % 12
        for d in range(3):
            q = (sx + d, 5 + d)
            if q in celdas:
                px[q] = ALMA[4]
        # chispa de la orilla
        if f in (2, 3):
            px[13, 4] = ALMA[4]
            px[12, 3] = (255, 255, 255, 200)
        # remaches del marco
        px[2, 6] = ORO[5]
        px[13, 6] = ORO[5]
        frames.append(im)
    hoja = Image.new("RGBA", (16, 16 * len(frames)))
    for i, f in enumerate(frames):
        hoja.paste(f, (0, i * 16))
    return hoja


# ---------------------------------------------------------------- luces del ritual (se suman)
def circulo(tam=256):
    """Círculo de runas: dos anillos, runas entre ellos, estrella de seis puntas y marcas."""
    s = tam * 2
    im = Image.new("L", (s, s), 0)
    d = ImageDraw.Draw(im)
    c = s / 2
    R = s * 0.48

    def anillo(r, w, v):
        d.ellipse((c - r, c - r, c + r, c + r), outline=v, width=int(w))

    anillo(R, s * 0.012, 255)
    anillo(R * 0.86, s * 0.008, 220)
    anillo(R * 0.55, s * 0.008, 230)
    anillo(R * 0.18, s * 0.01, 255)
    # estrella de seis puntas (dos triángulos)
    for off in (90, 270):
        pts = [(c + R * 0.55 * math.cos(math.radians(off + k * 120)), c + R * 0.55 * math.sin(math.radians(off + k * 120))) for k in range(3)]
        d.line(pts + [pts[0]], fill=200, width=int(s * 0.007))
    # runas entre los dos anillos de afuera
    rnd = random.Random(7)
    n = 24
    for k in range(n):
        a = k / n * 2 * math.pi
        rr = R * 0.93
        cx, cy = c + rr * math.cos(a), c + rr * math.sin(a)
        h = s * 0.022
        # cada runa: 2-3 trazos cortos girados con el anillo
        for _ in range(rnd.randint(2, 3)):
            a1 = a + rnd.choice((0, math.pi / 2, math.pi / 4, -math.pi / 4))
            dx, dy = math.cos(a1) * h, math.sin(a1) * h
            ox, oy = (rnd.random() - 0.5) * h, (rnd.random() - 0.5) * h
            d.line((cx - dx + ox, cy - dy + oy, cx + dx + ox, cy + dy + oy), fill=235, width=int(s * 0.006))
        d.ellipse((cx - 2, cy - 2, cx + 2, cy + 2), fill=255)
    # rayitos hacia el centro
    for k in range(12):
        a = k / 12 * 2 * math.pi + math.pi / 12
        d.line((c + R * 0.2 * math.cos(a), c + R * 0.2 * math.sin(a), c + R * 0.5 * math.cos(a), c + R * 0.5 * math.sin(a)), fill=120,
               width=int(s * 0.004))
    # puntitos en el anillo de adentro
    for k in range(36):
        a = k / 36 * 2 * math.pi
        x, y = c + R * 0.7 * math.cos(a), c + R * 0.7 * math.sin(a)
        r = s * (0.006 if k % 3 else 0.011)
        d.ellipse((x - r, y - r, x + r, y + r), fill=255 if k % 3 == 0 else 150)
    brillo = im.filter(ImageFilter.GaussianBlur(s * 0.012))
    im = Image.eval(Image.merge("RGB", (im, im, im)).convert("L"), lambda v: v)
    mezcla = Image.blend(brillo, im, 0.65)
    mezcla = Image.eval(mezcla, lambda v: min(255, int(v * 1.25)))
    mezcla = mezcla.resize((tam, tam), Image.LANCZOS)
    return Image.merge("RGBA", (mezcla, mezcla, mezcla, Image.new("L", (tam, tam), 255)))


def onda(tam=128):
    im = Image.new("L", (tam, tam), 0)
    px = im.load()
    for y in range(tam):
        for x in range(tam):
            d = math.hypot(x - tam / 2 + 0.5, y - tam / 2 + 0.5) / (tam / 2)
            v = math.exp(-((d - 0.86) / 0.07) ** 2) + 0.35 * math.exp(-((d - 0.72) / 0.12) ** 2)
            px[x, y] = min(255, int(255 * v))
    return Image.merge("RGBA", (im, im, im, Image.new("L", (tam, tam), 255)))


def halo(tam=64):
    im = Image.new("L", (tam, tam), 0)
    px = im.load()
    for y in range(tam):
        for x in range(tam):
            d = math.hypot(x - tam / 2 + 0.5, y - tam / 2 + 0.5) / (tam / 2)
            v = max(0.0, 1 - d) ** 2.2
            px[x, y] = min(255, int(255 * v))
    return Image.merge("RGBA", (im, im, im, Image.new("L", (tam, tam), 255)))


def portal(tam=128):
    """Remolino: brazos en espiral que se aclaran al centro (se gira desde el código)."""
    im = Image.new("L", (tam, tam), 0)
    px = im.load()
    for y in range(tam):
        for x in range(tam):
            dx, dy = x - tam / 2 + 0.5, y - tam / 2 + 0.5
            r = math.hypot(dx, dy) / (tam / 2)
            if r > 1:
                continue
            a = math.atan2(dy, dx)
            brazos = 0.5 + 0.5 * math.cos(5 * a + 9 * r)
            v = brazos ** 3 * (1 - r) ** 0.8 + 0.55 * max(0, 1 - r / 0.28) ** 2
            borde = math.exp(-((r - 0.93) / 0.05) ** 2) * 0.9
            px[x, y] = min(255, int(255 * min(1, v + borde)))
    im = im.filter(ImageFilter.GaussianBlur(0.8))
    return Image.merge("RGBA", (im, im, im, Image.new("L", (tam, tam), 255)))


def rayo(w=32, h=128):
    """Columna de luz: fuerte al centro y suave a los lados, con vetas que suben (se corre desde el código)."""
    rnd = random.Random(5)
    im = Image.new("L", (w, h), 0)
    px = im.load()
    vetas = [(rnd.random() * w, rnd.random() * 2 * math.pi, 0.5 + rnd.random()) for _ in range(7)]
    for y in range(h):
        for x in range(w):
            t = abs(x - w / 2 + 0.5) / (w / 2)
            v = max(0.0, 1 - t) ** 1.6
            for (vx, fase, k) in vetas:
                v += 0.18 * math.exp(-((x - vx) / 1.3) ** 2) * (0.5 + 0.5 * math.sin(y / h * 2 * math.pi * 2 + fase)) * k
            px[x, y] = min(255, int(255 * v))
    return Image.merge("RGBA", (im, im, im, Image.new("L", (w, h), 255)))


def chispa(tam=16):
    im = Image.new("L", (tam, tam), 0)
    px = im.load()
    for y in range(tam):
        for x in range(tam):
            dx, dy = abs(x - tam / 2 + 0.5), abs(y - tam / 2 + 0.5)
            v = max(0, 1 - (dx * dy) ** 0.5 / 2.2) * max(0, 1 - math.hypot(dx, dy) / (tam / 2))
            px[x, y] = min(255, int(255 * v ** 1.2))
    return Image.merge("RGBA", (im, im, im, Image.new("L", (tam, tam), 255)))


def sombra(tam=64):
    """Negro con transparencia redonda (oscurece el espacio alrededor de la grieta)."""
    a = Image.new("L", (tam, tam), 0)
    px = a.load()
    for y in range(tam):
        for x in range(tam):
            d = math.hypot(x - tam / 2 + 0.5, y - tam / 2 + 0.5) / (tam / 2)
            px[x, y] = int(255 * max(0.0, 1 - d) ** 1.4)
    negro = Image.new("L", (tam, tam), 0)
    return Image.merge("RGBA", (negro, negro, negro, a))


def fragmento(tam=32):
    """Astilla de luz (un rombo largo y delgado que brilla)."""
    im = Image.new("L", (tam, tam), 0)
    px = im.load()
    for y in range(tam):
        for x in range(tam):
            dx = abs(x - tam / 2 + 0.5) / (tam / 2)
            dy = abs(y - tam / 2 + 0.5) / (tam / 2)
            v = max(0.0, 1 - (dx / 0.28 + dy))
            v = v ** 0.8 + 0.25 * max(0.0, 1 - math.hypot(dx, dy) * 1.6) ** 2
            px[x, y] = min(255, int(255 * v))
    return Image.merge("RGBA", (im, im, im, Image.new("L", (tam, tam), 255)))


def main():
    out = []
    out.append(guardar(altar_base_lado(), "block", "altar_base_lado.png"))
    out.append(guardar(altar_base_arriba(), "block", "altar_base_arriba.png"))
    out.append(guardar(altar_columna(), "block", "altar_columna.png"))
    out.append(guardar(altar_tapa_lado(), "block", "altar_tapa_lado.png"))
    out.append(guardar(altar_tapa_arriba(), "block", "altar_tapa_arriba.png"))
    out.append(guardar(altar_oro(), "block", "altar_oro.png"))
    out.append(guardar(llama_alma(), "block", "altar_llama.png"))
    with open(os.path.join(TEX, "block", "altar_llama.png.mcmeta"), "w") as fh:
        fh.write('{"animation": {"frametime": 3, "interpolate": true}}\n')
    out.append(guardar(brillo_runas(RUNA_BASE + RUNA_COLUMNA), "efectos", "runas_brillo.png"))
    out.append(guardar(brillo_runas(RUNA_BASE), "efectos", "runas_base.png"))
    out.append(guardar(brillo_runas(RUNA_COLUMNA), "efectos", "runas_columna.png"))
    out.append(guardar(brillo_tapa(), "efectos", "tapa_brillo.png"))
    out.append(guardar(reliquia(), "item", "reliquia.png"))
    with open(os.path.join(TEX, "item", "reliquia.png.mcmeta"), "w") as fh:
        fh.write('{"animation": {"frametime": 2, "interpolate": true}}\n')
    out.append(guardar(circulo(), "efectos", "circulo.png"))
    out.append(guardar(onda(), "efectos", "onda.png"))
    out.append(guardar(halo(), "efectos", "halo.png"))
    out.append(guardar(portal(), "efectos", "portal.png"))
    out.append(guardar(rayo(), "efectos", "rayo.png"))
    out.append(guardar(chispa(), "efectos", "chispa.png"))
    out.append(guardar(Image.new("RGBA", (64, 64), (255, 255, 255, 255)), "efectos", "blanco.png"))
    out.append(guardar(sombra(), "efectos", "sombra.png"))
    out.append(guardar(fragmento(), "efectos", "fragmento.png"))
    for p in out:
        print("  ", os.path.relpath(p, os.path.join(AQUI, "..")))
    if "--vista" in sys.argv:
        vista(sys.argv[sys.argv.index("--vista") + 1], out)


def vista(dest, rutas):
    piezas = [Image.open(p).convert("RGBA") for p in rutas]
    esc = []
    for im in piezas:
        w, h = im.size
        if h > w * 1.5 and w <= 16:  # hoja animada: solo el primer cuadro
            im = im.crop((0, 0, w, w))
            w, h = im.size
        k = max(1, 128 // max(w, h)) if max(w, h) < 128 else 1
        im = im.resize((w * k, h * k), Image.NEAREST)
        if im.size[0] > 128 or im.size[1] > 128:
            im.thumbnail((128, 128))
        esc.append(im)
    cols = 6
    filas = (len(esc) + cols - 1) // cols
    hoja = Image.new("RGBA", (cols * 140, filas * 140), (40, 40, 48, 255))
    for i, im in enumerate(esc):
        x, y = (i % cols) * 140 + 6, (i // cols) * 140 + 6
        hoja.paste(im, (x, y), im)
    hoja.save(dest)
    print("vista:", dest)


if __name__ == "__main__":
    main()
