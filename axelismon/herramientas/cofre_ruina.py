#!/usr/bin/env python3
"""El dibujo del cofre de las ruinas (64x64, el acomodo de caras de los cofres de Minecraft): piedra antigua con musgo, herrajes de oro y una gema."""
import os, random
from PIL import Image
R = random.Random(7)
im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
PI = [(96, 92, 84), (108, 103, 94), (120, 115, 104), (86, 83, 78)]
MU = [(74, 104, 52), (92, 126, 60), (62, 88, 46)]
ORO = {'l': (255, 226, 130), 'm': (226, 172, 60), 'd': (156, 106, 34), 'n': (92, 60, 22)}
OSC = (44, 40, 38)
def piedra(x, y, w, h):
    for j in range(h):
        for i in range(w):
            c = R.choice(PI)
            if j % 5 == 4 or (i + (j // 5) * 4) % 7 == 6: c = tuple(int(v * .66) for v in c)   # juntas de los ladrillos
            im.putpixel((x + i, y + j), c + (255,))
def musgo(x, y, w, h, n):
    for _ in range(n):
        a, b = R.randrange(w), R.randrange(h)
        for _ in range(R.randrange(3, 8)):
            if 0 <= a < w and 0 <= b < h: im.putpixel((x + a, y + b), R.choice(MU) + (255,))
            a += R.choice((-1, 0, 1)); b += R.choice((-1, 0, 1))
def marco(x, y, w, h):
    for i in range(w):
        im.putpixel((x + i, y), ORO['l' if i % 4 else 'm'] + (255,)); im.putpixel((x + i, y + h - 1), ORO['d'] + (255,))
    for j in range(h):
        im.putpixel((x, y + j), ORO['m'] + (255,)); im.putpixel((x + w - 1, y + j), ORO['d'] + (255,))
    for a, b in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        im.putpixel((x + a, y + b), ORO['n'] + (255,))
def tiras(x, y, w, h):
    for cx in (3, w - 5):
        for j in range(1, h - 1):
            im.putpixel((x + cx, y + j), ORO['l'] + (255,)); im.putpixel((x + cx + 1, y + j), ORO['d'] + (255,))
        im.putpixel((x + cx, y + h // 2), ORO['n'] + (255,))
def cara(x, y, w, h, m, t=True):
    piedra(x, y, w, h); musgo(x, y, w, h, m)
    if t: tiras(x, y, w, h)
    marco(x, y, w, h)
# tapa (14x5x14 en 0,0) y cuerpo (14x10x14 en 0,19)
for y0, h in ((0, 5), (19, 10)):
    for x in (14, 28): cara(x, y0, 14, 14, 7)
    for x in (0, 14, 28, 42): cara(x, y0 + 14, 14, h, 4 if h > 5 else 1)
# en la cara de arriba de la tapa, un círculo de oro con una gema
GE = {'o': (20, 66, 84), 'm': (44, 170, 186), 'l': (150, 244, 240)}
for x0 in (14, 28):
    for j in range(14):
        for i in range(14):
            d = ((i - 6.5) ** 2 + (j - 6.5) ** 2) ** .5
            if 2.9 < d < 4.3: im.putpixel((x0 + i, j), ORO['l' if i + j < 13 else 'd'] + (255,))
            elif d <= 2.9: im.putpixel((x0 + i, j), GE['l' if i + j < 11 else 'm' if d < 2.3 else 'o'] + (255,))
# la cerradura (2x4x1 en 0,0): la gema
for j in range(5):
    for i in range(6): im.putpixel((i, j), ORO['m' if (i + j) % 2 else 'l'] + (255,))
for i in (1, 2, 4, 5):
    for j in range(1, 5): im.putpixel((i, j), GE['l' if j == 2 else 'm' if j < 4 else 'o'] + (255,))
q = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/axelismon/textures/entity/chest/ruina.png')
im.save(q)
im.resize((768, 768), 0).save('/tmp/ruina.png')
