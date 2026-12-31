#!/usr/bin/env python3
"""Pinta todas las imágenes del mod (python3 herramientas/texturas.py). Lo tallado y lo dorado salen de un relieve con luz de lado."""
import math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'cajita_musical', 'textures')
rng = np.random.default_rng(14)

def guarda(im, p):
    p = os.path.join(R, p); os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p)

def ruido(n, esc, seed=0):
    """Ruido suave que se repite en las orillas."""
    r = np.random.default_rng(seed).random((esc, esc)); im = Image.fromarray((np.tile(r, (3, 3)) * 255).astype(np.uint8)).resize((n * 3, n * 3), Image.BICUBIC)
    return np.asarray(im, float)[n:2 * n, n:2 * n] / 255

def rampa(v, cs):
    v = np.clip(v, 0, 1) * (len(cs) - 1); i = np.minimum(v.astype(int), len(cs) - 2); f = (v - i)[..., None]; c = np.array(cs, float)
    return c[i] * (1 - f) + c[i + 1] * f

def rgb(a, alfa=None):
    a = np.clip(a, 0, 255).astype(np.uint8)
    if alfa is None: alfa = np.full(a.shape[:2], 255)
    return Image.fromarray(np.dstack([a, np.clip(alfa, 0, 255).astype(np.uint8)]), 'RGBA')

def veta(n, seed, estira=10):
    y, x = np.mgrid[0:n, 0:n] / n
    w = ruido(n, 4, seed) * 0.35 + ruido(n, 8, seed + 1) * 0.1
    f = 0.5 + 0.5 * np.sin((y * estira + w * 5) * 2 * math.pi)
    fino = np.asarray(Image.fromarray((np.random.default_rng(seed + 2).random((n, 6)) * 255).astype(np.uint8)).resize((n, n), Image.BICUBIC), float) / 255
    return f * 0.45 + ruido(n, 6, seed + 3) * 0.3 + fino * 0.25

NOGAL = [(38, 20, 14), (58, 31, 20), (80, 44, 28), (104, 60, 38), (128, 78, 50)]
ORO = [(74, 40, 12), (128, 78, 22), (186, 128, 44), (226, 176, 82), (250, 222, 142), (255, 243, 196)]
CLARA = [(120, 78, 50), (150, 102, 66), (178, 126, 84), (200, 150, 104), (220, 174, 128)]

def dibujo(n, f, k=4, borra=1.0):
    """Relieve: f dibuja en blanco sobre negro, en grande; se suaviza y queda como altura 0..1."""
    im = Image.new('L', (n * k, n * k), 0); f(ImageDraw.Draw(im), n * k)
    im = im.filter(ImageFilter.GaussianBlur(k * borra)).resize((n, n), Image.LANCZOS); return np.asarray(im, float) / 255

def luz(h, fuerza=3.0):
    gy, gx = np.gradient(h); return np.clip(0.5 + (-gx * 0.55 - gy * 0.85) * -fuerza, 0, 1)

def corazon(d, cx, cy, r, fill=255, width=None):
    p = []
    for i in range(80):
        t = i / 80 * 2 * math.pi; p.append((cx + r * 16 * math.sin(t) ** 3 / 17, cy - r * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) / 17))
    if width: d.line(p + p[:2], fill=fill, width=width, joint='curve')
    else: d.polygon(p, fill=fill)

def espiral(d, x, y, r, a0, vueltas, w, dirr=1, fill=255):
    p = []
    for i in range(60):
        u = i / 59; a = a0 + dirr * u * vueltas * 2 * math.pi; q = r * (1 - u) ** 0.8; p.append((x + q * math.cos(a), y + q * math.sin(a)))
    d.line(p, fill=fill, width=w, joint='curve')

def flor(d, x, y, r, n=5, fill=255):
    for i in range(n):
        a = i / n * 2 * math.pi - math.pi / 2; d.ellipse([x + math.cos(a) * r * .62 - r * .5, y + math.sin(a) * r * .62 - r * .5, x + math.cos(a) * r * .62 + r * .5, y + math.sin(a) * r * .62 + r * .5], fill=fill)
    d.ellipse([x - r * .3, y - r * .3, x + r * .3, y + r * .3], fill=int(fill * .55))

def hoja(d, x, y, l, a, fill=230):
    c, s = math.cos(a), math.sin(a); p = []
    for i in range(21):
        u = i / 20; w = math.sin(math.pi * u) ** .8 * l * .26; p.append((u * l, w))
    for i in range(21):
        u = 1 - i / 20; w = -math.sin(math.pi * u) ** .8 * l * .26; p.append((u * l, w))
    d.polygon([(x + a_ * c - b_ * s, y + a_ * s + b_ * c) for a_, b_ in p], fill=fill)

def ramo(d, N):
    w = int(N * .026)
    corazon(d, N * .5, N * .49, N * .155)
    for s in (-1, 1):
        espiral(d, N * (.5 + s * .285), N * .40, N * .115, math.pi / 2, 1.15, w, -s); espiral(d, N * (.5 + s * .33), N * .63, N * .095, -math.pi / 2, 1.1, w, s)
        d.line([(N * (.5 + s * .13), N * .60), (N * (.5 + s * .24), N * .545), (N * (.5 + s * .36), N * .52), (N * (.5 + s * .44), N * .50)], fill=220, width=w, joint='curve')
        hoja(d, N * (.5 + s * .20), N * .57, N * .12, math.pi / 2 - s * .9); hoja(d, N * (.5 + s * .22), N * .53, N * .11, -math.pi / 2 + s * .7)
        hoja(d, N * (.5 + s * .37), N * .52, N * .10, math.pi / 2 - s * .5); flor(d, N * (.5 + s * .425), N * .27, N * .058); flor(d, N * (.5 + s * .425), N * .76, N * .05)
    hoja(d, N * .5, N * .28, N * .13, -math.pi / 2); hoja(d, N * .49, N * .29, N * .11, -math.pi / 2 - .8); hoja(d, N * .51, N * .29, N * .11, -math.pi / 2 + .8)
    hoja(d, N * .5, N * .69, N * .13, math.pi / 2); hoja(d, N * .49, N * .69, N * .11, math.pi / 2 + .8); hoja(d, N * .51, N * .69, N * .11, math.pi / 2 - .8)

M = 64
T = {}
T['madera'] = rgb(rampa(veta(M, 3) * .8 + .08, NOGAL))
h = dibujo(M, ramo, borra=.55); l = luz(h, 2.6); base = veta(M, 9)
T['tallada'] = rgb(rampa(base * .30 + .10 + h * .20 + (l - .5) * 1.0, NOGAL + [(170, 112, 74)]))
br = ruido(M, 5, 21) * .35 + ruido(M, 16, 22) * .15; y, x = np.mgrid[0:M, 0:M] / M
T['oro'] = rgb(rampa(.42 + br * .5 + .10 * np.sin((x * 2 + y) * 6.28) + (rng.random((M, M)) - .5) * .05, ORO))
def tapa(d, N):
    w = int(N * .024)
    d.rectangle([N * .05, N * .05, N * .95, N * .95], outline=255, width=w); d.rectangle([N * .10, N * .10, N * .90, N * .90], outline=150, width=int(w * .6)); ramo(d, N)
h = dibujo(M, tapa, borra=.45); l = luz(h, 2.2); m = np.clip((h - .18) * 5, 0, 1)[..., None]
T['filigrana'] = rgb(rampa(veta(M, 31) * .55 + .05, NOGAL) * (1 - m) + rampa(.40 + br * .25 + (l - .5) * 1.1 + h * .12, ORO) * m)
v = ruido(M, 7, 41) * .5 + ruido(M, 24, 42) * .5; dd = np.abs(((x + y) * 4) % 1 - .5) + np.abs(((x - y) * 4) % 1 - .5)
T['terciopelo'] = rgb(rampa(.30 + v * .32 + dd * .30, [(66, 10, 24), (104, 18, 38), (142, 30, 54), (176, 50, 74)]))
T['espejo'] = rgb(rampa(.35 + .45 * (x * .6 + (1 - y) * .4) + .12 * np.exp(-((x - y * .7 - .25) * 9) ** 2), [(58, 44, 56), (104, 76, 82), (168, 126, 116), (232, 190, 158)]))
T['crema'] = rgb(rampa(ruido(M, 6, 51) * .5 + ruido(M, 20, 52) * .3 + .1, [(214, 198, 172), (234, 220, 196), (248, 238, 220), (255, 250, 238)]))
T['hierro'] = rgb(rampa(ruido(M, 7, 61) * .5 + ruido(M, 26, 62) * .35 + .08, [(34, 32, 36), (52, 48, 52), (72, 67, 70), (96, 90, 92)]))
T['clara'] = rgb(rampa(veta(M, 71, 7) * .85 + .08, CLARA))
T['tapa'] = T['madera']; T['disco'] = T['crema']
T['papel'] = rgb(rampa(ruido(M, 5, 81) * .5 + .3, [(236, 224, 198), (250, 242, 222)]))
fl = 1 - np.abs(x - .5) * 1.1 - np.abs(y - .60) * .7
T['farolito'] = rgb(rampa(np.clip(fl, 0, 1), [(206, 120, 52), (236, 164, 78), (252, 206, 122), (255, 236, 178)]) * np.where((np.abs((x * 2) % 1 - .5) > .47) | (np.abs((y * 2) % 1 - .5) > .47), .72, 1)[..., None])
T['liston'] = rgb(rampa(.4 + v * .4, [(150, 40, 60), (206, 84, 104), (236, 134, 150)])); T['cera'] = rgb(rampa(.3 + v * .5, [(120, 18, 30), (176, 34, 48), (214, 70, 80)]))
T['blanco'] = Image.new('RGBA', (M, M), (255, 255, 255, 255))
pe = np.asarray(Image.fromarray((np.random.default_rng(91).random((22, 40)) * 255).astype(np.uint8)).resize((M, M), Image.NEAREST), float) / 255
T['tela'] = rgb(np.repeat((222 + pe * 33)[..., None], 3, 2))
A = Image.new('RGBA', (512, 512))
for i, n in enumerate(['madera', 'tallada', 'oro', 'filigrana', 'terciopelo', 'espejo', 'crema', 'hierro', 'clara', 'tapa', 'disco', 'papel', 'farolito', 'liston', 'cera', 'blanco', 'tela']):
    A.paste(T[n], (i % 8 * 64, i // 8 * 64))
guarda(A, 'entity/materiales.png')
for n in ('madera', 'tallada', 'oro', 'filigrana'): guarda(T[n].convert('RGB'), f'block/cajita_{n}.png')

# ---- luces (se suman)
def gris(a): a = np.clip(a * 255, 0, 255).astype(np.uint8); return Image.fromarray(np.dstack([a, a, a, np.full_like(a, 255)]), 'RGBA')
y, x = np.mgrid[0:128, 0:128] / 127 * 2 - 1; r = np.hypot(x, y)
guarda(gris(np.clip(np.exp(-(r * 2.1) ** 2) * .62 + np.exp(-(r * 6) ** 2) * .5 - .008, 0, 1) * np.clip((1 - r) * 5, 0, 1)), 'entity/brillo.png')
cx = np.clip((1 - np.hypot(*np.meshgrid(np.linspace(-1, 1, 32), np.linspace(-1, 1, 32)))) * 1.9, 0, 1); guarda(Image.fromarray(np.dstack([np.full((32, 32, 3), 255), cx * 255]).astype(np.uint8), 'RGBA'), 'entity/copo.png')
u, w = np.meshgrid(np.arange(128) / 128, np.arange(64) / 63)
hil = np.asarray(Image.fromarray((np.tile(np.random.default_rng(4).random((1, 32)), (1, 3)) * 255).astype(np.uint8)).resize((384, 64), Image.BICUBIC), float)[:, 128:256] / 255
guarda(gris(w ** 2.6 * (.72 + .28 * hil)), 'entity/cortina.png')
u, w = np.meshgrid(np.linspace(-1, 1, 64), np.arange(128) / 127)
guarda(gris(np.exp(-(u * 2.3) ** 2) * np.clip((1 - np.abs(u)) * 4, 0, 1) * w ** 1.5), 'entity/rayo.png')
a = np.clip(1 - r, 0, 1) ** 1.2 * 255
guarda(Image.fromarray(np.dstack([np.full(a.shape + (3,), 0, np.uint8), a.astype(np.uint8)]), 'RGBA'), 'entity/sombra.png')
# pétalos: cuatro formas de 16 x 16
P = Image.new('RGBA', (32, 32))
for k in range(4):
    im = Image.new('RGBA', (128, 128)); d = ImageDraw.Draw(im); p = []
    for i in range(60):
        t = i / 60 * 2 * math.pi; q = 54 * (1 - .18 * k / 3) * (.80 + .20 * math.cos(t)); q *= 1 - (.20 if k % 2 == 0 else .05) * math.exp(-((t if t < math.pi else t - 2 * math.pi) / .22) ** 2)
        p.append((64 + q * math.cos(t) * (1.0), 64 + q * math.sin(t) * (.66 + .08 * k)))
    d.polygon(p, fill=(255, 250, 250, 255)); g = np.asarray(im.resize((16, 16), Image.LANCZOS), float).copy(); g[..., :3] = 255 - (np.linspace(1, 0, 16)[None, :, None] * 40); g[..., 3] = np.where(g[..., 3] > 120, 255, 0)
    P.paste(Image.fromarray(g.astype(np.uint8), 'RGBA').rotate(90 * (k % 2)), (k % 2 * 16, k // 2 * 16))
guarda(P, 'entity/petalo.png')
# papel de linterna
y, x = np.mgrid[0:32, 0:32] / 31
lin = np.where((x < .07) | (x > .93) | (y < .05) | (y > .95), .74, 1) * np.where(np.abs(x - .5) < .02, .93, 1)
guarda(rgb(np.repeat((255 * (.86 + .14 * np.exp(-((x - .5) * 2) ** 2 - ((y - .62) * 1.6) ** 2)) * lin)[..., None], 3, 2)), 'entity/papel.png')

# ---- la carta
C = Image.new('RGBA', (1024, 1024)); k = 4
def papel(w, h, c, seed):
    b = np.asarray(Image.fromarray((np.random.default_rng(seed).random((h // 6, w // 6)) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC), float) / 255; f = np.asarray(Image.fromarray((np.random.default_rng(seed + 1).random((6, 6)) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC), float) / 255
    return np.array(c, float)[None, None] * (.955 + .03 * b + .03 * f)[..., None]
# atrás del sobre
s = papel(512, 358, (240, 206, 200), 1); yy, xx = np.mgrid[0:358, 0:512]; s *= (.90 + .10 * (yy / 358))[..., None]; C.paste(rgb(s), (0, 0))
# frente con la muesca en V y sus dobleces
s = papel(512, 358, (250, 222, 214), 5); al = np.where(yy > 190 - np.abs(xx - 256) * (190 / 256), 255, 0).astype(float); al = np.where(yy > 357 - 0, 255, al)
som = np.exp(-np.abs((yy - 358 + np.abs(xx - 256) * .0 + (256 - np.abs(xx - 256)) * .62)) / 5) * 26; s -= som[..., None]; bor = np.exp(-np.abs(yy - (190 - np.abs(xx - 256) * (190 / 256))) / 5); s -= (bor * 22)[..., None]
C.paste(rgb(s, al), (512, 0))
# la hoja con orilla dorada finita
s = papel(512, 390, (255, 248, 234), 9); yy, xx = np.mgrid[0:390, 0:512]; e = np.minimum(np.minimum(xx, 511 - xx), np.minimum(yy, 389 - yy))
s = np.where(((e > 18) & (e < 22) | (e > 26) & (e < 28))[..., None], np.array([206, 160, 84]), s); s *= (1 - .05 * np.exp(-e / 14))[..., None]
im = rgb(s); g = Image.new('L', (512 * 2, 390 * 2), 0); d = ImageDraw.Draw(g)
for sx in (0, 1):
    for sy in (0, 1):
        X, Y = (70 if sx == 0 else 1024 - 70), (70 if sy == 0 else 780 - 70); dx, dy = 1 - 2 * sx, 1 - 2 * sy
        flor(d, X, Y, 26); hoja(d, X + dx * 22, Y, 62, 0 if dx > 0 else math.pi); hoja(d, X, Y + dy * 22, 62, math.pi / 2 * dy); hoja(d, X + dx * 16, Y + dy * 16, 50, math.atan2(dy, dx))
corazon(d, 512, 700, 24)
g = g.resize((512, 390), Image.LANCZOS); im.paste(Image.new('RGBA', im.size, (214, 122, 128, 255)), (0, 0), g); C.paste(im, (0, 369))
# la solapa y su sello de cera con un corazón
s = papel(512, 256, (252, 226, 218), 13); yy, xx = np.mgrid[0:256, 0:512]; lim = 250 * (1 - np.abs(xx - 256) / 256); al = np.where(yy < lim, 255, 0); s -= (np.exp(-np.abs(yy - lim) / 6) * 34)[..., None]
q = np.hypot(xx - 256, (yy - 196)); se = q < 40 + 2.2 * np.sin(np.arctan2(yy - 196, xx - 256) * 7); hh = dibujo(128, lambda d, N: (d.ellipse([N * .06, N * .06, N * .94, N * .94], fill=130), corazon(d, N * .5, N * .52, N * .24)), borra=1.3)
lz = luz(np.pad(hh, ((132, 0), (192, 192)))[:256 + 4][:256], 4) if False else None
cera = np.zeros((256, 512)); Hh = np.zeros((256, 512)); sub = np.asarray(Image.fromarray((hh * 255).astype(np.uint8)).resize((84, 84), Image.LANCZOS), float) / 255; Hh[154:238, 214:298] = sub; L = luz(Hh, 5)
s = np.where(se[..., None], rampa(.42 + (L - .5) * 1.2 + Hh * .12, [(104, 14, 28), (158, 28, 46), (200, 52, 68), (238, 120, 128)]), s); al = np.where(se, 255, al)
C.paste(rgb(s, al), (512, 512)); guarda(C.resize((512, 512), Image.LANCZOS) if False else C, 'entity/carta.png')

# ---- bloques de 16 x 16
def px(filas, col, f):
    im = Image.new('RGBA', (16, 16))
    for j, fi in enumerate(filas):
        for i, c in enumerate(fi):
            if c in col: im.putpixel((i, j), col[c] + (255,))
    guarda(im, f)
TA = {'t': (84, 138, 66), 'T': (62, 110, 54), 'h': (112, 164, 80)}
px(['................', '................', '................', '......aab.......', '.....abbca......', '....abcdcba.....', '....acddcca.....', '....bcddccb.....', '.....bccbb......', '......bbb..h....', '.......t..hh....', '...h...t.hT.....', '...hh..tT.......', '....hT.t........', '.....Tht........', '.......T........'],
   {**TA, 'a': (255, 196, 208), 'b': (244, 154, 176), 'c': (228, 114, 146), 'd': (198, 82, 118)}, 'block/rosa.png')
px(['................', '................', '................', '................', '.....aa.aa......', '....aabaaba.....', '....abaoabaa....', '.....aoOoa......', '....abaoaba.....', '....aa.a.aa.....', '.......t........', '....h..t..h.....', '....hh.t.hh.....', '.....hTtT.......', '......Tt........', '.......T........'],
   {**TA, 'a': (255, 248, 230), 'b': (240, 224, 196), 'o': (240, 186, 88), 'O': (206, 142, 56)}, 'block/flor_crema.png')
px(['................', '................', '.....a..........', '....aba...a.....', '....bcb..aba....', '.....t...bcb....', '.....t.a..t.....', '..a..t.ba.t.....', '.aba.tacb.t.....', '.bcb..tt.tt.....', '..t...ht.t......', '..tt...ttt.h....', '...hT..tT.hh....', '....hT.t.hT.....', '.....Tht.T......', '.......T........'],
   {**TA, 'a': (255, 230, 160), 'b': (248, 202, 112), 'c': (222, 160, 70)}, 'block/flor_dorada.png')
# el camino: piedritas color crema
for v in range(3):
    g = np.random.default_rng(100 + v); pts = [(g.random() * 16, g.random() * 16) for _ in range(9)]; tono = [g.random() for _ in pts]; im = np.zeros((16, 16, 3))
    for j in range(16):
        for i in range(16):
            ds = sorted((math.hypot(min(abs(i + .5 - a), 16 - abs(i + .5 - a)), min(abs(j + .5 - b), 16 - abs(j + .5 - b))), n) for n, (a, b) in enumerate(pts)); gap = ds[1][0] - ds[0][0]; t = tono[ds[0][1]]
            c = np.array([234, 214, 184]) * (.90 + .13 * t) + (g.random() - .5) * 8
            if gap < .75: c = np.array([176, 148, 122]) + (g.random() - .5) * 10
            elif gap < 1.6: c = c * .94
            im[j, i] = c
    guarda(rgb(im), f'block/camino_{v}.png')
s = np.zeros((16, 16, 3)); g = np.random.default_rng(9)
for j in range(16):
    for i in range(16): s[j, i] = (np.array([222, 200, 170]) if j < 3 + (i * 7 % 3 == 0) else np.array([134, 98, 72])) * (.9 + .16 * g.random())
guarda(rgb(s), 'block/camino_lado.png')
# el tronco seco, gris y agrietado
g = np.random.default_rng(12); s = np.zeros((16, 16, 3))
for i in range(16):
    b = .80 + .22 * math.sin(i * 1.9) * math.sin(i * .7 + 1); gr = g.random() < .28
    for j in range(16): s[j, i] = np.array([158, 143, 134]) * (b * (.68 if gr and (j + i * 5) % 16 > 3 else 1) + (g.random() - .5) * .09)
guarda(rgb(s), 'block/tronco_seco.png')
for j in range(16):
    for i in range(16):
        q = max(abs(i - 7.5), abs(j - 7.5)); s[j, i] = np.array([150, 138, 128]) * ((.86 if int(q) % 2 else 1.0) + (g.random() - .5) * .07) if q < 7 else np.array([92, 84, 82])
guarda(rgb(s), 'block/tronco_seco_punta.png')
P = Image.new('RGB', (64 * 5, 128)); [P.paste(T[n].convert('RGB').resize((64, 64)), (i % 5 * 64, i // 5 * 64)) for i, n in enumerate(['madera', 'tallada', 'oro', 'filigrana', 'terciopelo', 'espejo', 'hierro', 'clara', 'farolito', 'crema'])]; P.resize((1600, 640), 0).save('/tmp/mat.png'); C.convert('RGBA').save('/tmp/car.png')

# ---- la cortina de la ola con transparencia (se ve también sobre la nieve blanca) y las ramitas de los árboles secos
def ramitas(sem, nieve, flor=False):
    S = 32; im = Image.new('RGBA', (S, S)); g = np.random.default_rng(sem); px = im.load()
    def linea(x, y, an, largo, gr, n):
        dob = 0
        for k in range(int(largo)):
            x += math.cos(an); y -= math.sin(an); an += (g.random() - .5) * .28
            i, j = int(x), int(y)
            if not (0 <= i < S and 0 <= j < S): return
            to = .82 + .3 * g.random(); px[i, j] = (int(118 * to), int(105 * to), int(97 * to), 255)
            if gr and i + 1 < S: px[i + 1, j] = (int(92 * to), int(82 * to), int(77 * to), 255)
            if nieve and abs(math.cos(an)) > .45 and j > 0 and g.random() < .6 and px[i, j - 1][3] == 0: px[i, j - 1] = (240, 246, 252, 255)
            if n and k > 3 and g.random() < .30 and dob < 4:
                dob += 1; linea(x, y, an + (1 if dob % 2 else -1) * (.55 + .4 * g.random()), largo * (.62 - .06 * dob), False, n - 1)
    for a in (.5, 1.15, 1.75, 2.6): linea(16, 20, a + (g.random() - .5) * .3, 15 + 4 * g.random(), True, 2)
    linea(16, 18, -.35, 9, False, 1); linea(16, 18, 3.5, 9, False, 1)
    return im
def florida(im):
    im = im.copy(); px = im.load(); g = np.random.default_rng(3)
    for i in range(32):
        for j in range(32):
            r, gg, b, a = px[i, j]
            if a and r > 200: px[i, j] = [(250, 176, 200, 255), (255, 206, 220, 255), (240, 150, 182, 255)][g.integers(0, 3)]
            elif a: px[i, j] = (int(r * .66), int(gg * .46), int(b * .55), 255)
    return im
for v in range(3): guarda(ramitas(31 + v, True), f'block/ramita_{v}.png'); guarda(florida(ramitas(31 + v, True)), f'block/ramita_v{v}.png')
P2 = Image.new('RGB', (900, 300), (120, 130, 150)); [P2.paste(ramitas(31 + v, True).resize((300, 300), 0), (300 * v, 0), ramitas(31 + v, True).resize((300, 300), 0)) for v in range(3)]; P2.save('/tmp/ram.png')
hz = np.asarray(Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/cajita_musical/textures/entity/cortina.png')).convert('L'))
guarda(Image.fromarray(np.dstack([np.full(hz.shape + (3,), 255, np.uint8), hz]), 'RGBA'), 'entity/cortina_a.png')
