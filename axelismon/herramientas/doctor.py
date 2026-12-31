"""La skin de Axel con traje de doctor: bata larga con vivos morados, camisa y corbata, estetoscopio, gafete, lentes de laboratorio en la frente y la A
de Axelis en la espalda. Conserva su cara, su pelo, su pantalón y sus tenis. Uso: python3 herramientas/doctor.py"""
import os, random
from PIL import Image
L = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lideres')
im = Image.open(os.path.join(L, 'axelis.png')).convert('RGBA')
r = random.Random(7)
BATA, SOMBRA, BORDE, MORADO, OSCURO, ORO = 'F4F6FA', 'DCE2EC', 'BCC5D6', '8E54E9', '5B2FA8', 'F2C14E'
CAMISA, NEGRO, PLATA = '2F3B63', '23242F', 'C9D3E2'


def p(x, y, c, n=3):
    if c is None:
        im.putpixel((x, y), (0, 0, 0, 0)); return
    q = r.randint(-n, n)
    im.putpixel((x, y), tuple(max(0, min(255, int(c[i:i + 2], 16) + q)) for i in (0, 2, 4)) + (255,))


def rect(x, y, w, h, c, n=3):
    for j in range(h):
        for i in range(w):
            p(x + i, y + j, c, n)


def pinta(x, y, filas, pal):
    for j, f in enumerate(filas):
        for i, ch in enumerate(f):
            if ch != '.':
                p(x + i, y + j, pal[ch], 2)


P = {'b': BATA, 's': SOMBRA, 'e': BORDE, 'm': MORADO, 'o': OSCURO, 'g': ORO, 'c': CAMISA, 'd': '26304F', 'n': NEGRO, 'p': PLATA, 'w': 'FFFFFF', 'k': 'FFDDD8', 'x': None}
# ---- cuerpo: camisa con corbata
rect(16, 20, 24, 12, CAMISA)
rect(20, 16, 16, 4, CAMISA)
pinta(20, 20, ['cwwkkwwc', 'ccwommwc', 'cccmmccc', 'ccdmocdc', 'cccmmccc', 'ccdomcdc', 'cccmmccc', 'ccdmocdc', 'cccmmccc', 'ccccoccc', 'nnnggnnn', 'cccccccc'], P)
# ---- bata (capa de afuera): frente abierto, solapas, estetoscopio, gafete y bolsas
rect(16, 36, 24, 12, BATA)
rect(20, 32, 8, 4, BATA)
pinta(20, 36, ['nbb..bbn', 'nsb..bsn', 'nes..sen', 'bnb..bnb', 'bnb..eee', 'bpb..gmb', 'gpgx.eee'.replace('x', '.'), 'bgb..bbb', 'bbs..sbb', 'eee..eee', 'bbs..sbb', 'bbs..sbb'], P)
for y in range(36, 48):
    for x in (23, 24):
        p(x, y, None)
    p(16, y, SOMBRA); p(31, y, SOMBRA)
pinta(16, 45, ['ssss'], P); pinta(28, 45, ['ssss'], P)
# espalda con la A y medio cinturón
pinta(32, 36, ['bnnnnnnb', 'bbbbbbbb', 'bbbmmbbb', 'bbmoombb', 'bbmbbmbb', 'bmmmmmmb', 'bmobbomb', 'bmbbbbmb', 'bbbbbbbb', 'geeeeeeg', 'bbbssbbb', 'bbbssbbb'], P)
# ---- faldones de la bata sobre las piernas (se ve su pantalón al centro)
for ox, oy, dentro in ((0, 32, 'izq'), (0, 48, 'der')):
    rect(ox, oy, 16, 16, 'FFFFFF')
    for y in range(oy, oy + 16):
        for x in range(ox, ox + 16):
            p(x, y, None)
    for j in range(8):
        c = MORADO if j == 7 else SOMBRA if j == 6 else BATA
        for i in range(16):
            p(ox + i, oy + 4 + j, c)
        # la pierna derecha (0,32) abre hacia su izquierda; la otra, al revés. Atrás lleva un corte chico
        f = ox + 4
        abre = (3,) if dentro == 'izq' else (0,)
        for a in abre:
            p(f + a, oy + 4 + j, None)
        if j > 3:
            p(f + (2 if dentro == 'izq' else 1), oy + 4 + j, None)
        cara_interna = ox + 8 if dentro == 'izq' else ox
        for i in range(4):
            p(cara_interna + i, oy + 4 + j, None)
        if j > 4:
            p(ox + 12 + (0 if dentro == 'izq' else 3), oy + 4 + j, None)
        else:
            p(ox + 12 + (0 if dentro == 'izq' else 3), oy + 4 + j, BORDE)
# ---- mangas
for ox, oy, cx, cy in ((40, 16, 40, 32), (32, 48, 48, 48)):
    rect(ox, oy + 4, 16, 11, BATA)
    rect(ox + 4, oy, 4, 4, BATA)
    for x in range(ox, ox + 16):
        p(x, oy + 9, SOMBRA); p(x, oy + 14, BORDE)
    for y in range(cy, cy + 16):
        for x in range(cx, cx + 16):
            p(x, y, None)
    rect(cx, cy + 11, 16, 3, BATA)
    rect(cx, cy + 13, 16, 1, MORADO)
    rect(cx, cy + 4, 16, 2, BATA)
    rect(cx + 4, cy, 4, 4, BATA)
# ---- lentes de laboratorio en la frente (capa de afuera de la cabeza)
rect(32, 9, 32, 1, NEGRO)
pinta(40, 8, ['.nn..nn.', 'npmggpmn', 'nmonnmon'], P)
# el pantalón llega hasta arriba (antes lo tapaba el suéter)
for ox, oy in ((0, 16), (16, 48)):
    for x in range(ox, ox + 16):
        for y in (oy + 4, oy + 5):
            im.putpixel((x, y), im.getpixel((x, oy + 7)))
im.save(os.path.join(L, 'doctor.png'))
