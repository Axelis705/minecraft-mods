"""Imágenes de las cartas de Minecraft de Draft! (criaturas y objetos).
Las criaturas y los objetos son retratos del propio juego (prueba en el CI con solo=laminas, ver Laminas.java): cada criatura en fondo
negro y en fondo blanco (de la diferencia sale la transparencia) y cada objeto en fondo magenta. Los fondos se pintan aquí, en cuadritos.
Uso: python3 cartas_draft.py <carpeta con las fotos>"""
import sys, random
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter, ImageDraw

AQUI = Path(__file__).parent
OUT = AQUI / "../src/main/resources/assets/celular/textures/gui/draft"
W, H, K = 512, 640, 8            # K: tamaño de cada cuadrito del fondo
GW, GH = W // K, H // K


def hexa(c):
    return np.array([int(c[i:i + 2], 16) for i in (0, 2, 4)], float)


class Lienzo:
    def __init__(self, seed, arriba, abajo, medio=None):
        self.r = random.Random(seed)
        g = np.zeros((GH, GW, 3))
        a, b = hexa(arriba), hexa(abajo)
        m = hexa(medio) if medio else (a + b) / 2
        for y in range(GH):
            t = y / (GH - 1)
            for x in range(GW):
                q = t + (0.018 if (x + y) % 2 else -0.018)      # tramado
                q = min(1, max(0, round(q * 14) / 14))
                g[y, x] = a + (m - a) * q * 2 if q < .5 else m + (b - m) * (q - .5) * 2
        self.g = g

    def caja(self, x, y, w, h, c, ruido=6):
        c = hexa(c) if isinstance(c, str) else c
        for j in range(max(0, int(y)), min(GH, int(y + h))):
            for i in range(max(0, int(x)), min(GW, int(x + w))):
                self.g[j, i] = np.clip(c + self.r.uniform(-ruido, ruido), 0, 255)

    def cerros(self, y, alto, c, paso=4, borde=None, bh=1):
        h = y
        for x in range(0, GW, paso):
            h = max(y - alto, min(y + alto, h + self.r.choice([-2, -1, 0, 0, 1, 2])))
            self.caja(x, h, paso, GH - h, c)
            if borde:
                self.caja(x, h, paso, bh, borde)

    def puntos(self, n, c, y0=0, y1=GH, s=1):
        for _ in range(n):
            self.caja(self.r.randrange(GW), self.r.uniform(y0, y1), s, s, c, 0)

    def arbol(self, x, y, h, tronco, hoja, ancho=9):
        self.caja(x, y - h, 2, h, tronco)
        self.caja(x - ancho // 2 + 1, y - h - 4, ancho, 5, hoja, 9)
        self.caja(x - ancho // 2 + 3, y - h - 7, ancho - 4, 3, hoja, 9)

    def pilar(self, x, w, y, c, luz=None):
        self.caja(x, y, w, GH - y, c)
        if luz:
            self.caja(x, y, 1, GH - y, luz)

    def techo(self, alto, c, paso=3):
        for x in range(0, GW, paso):
            self.caja(x, 0, paso, alto + self.r.randrange(0, 9), c)


def dia(s):
    l = Lienzo(s, "5AA9F0", "D6F0FF")
    for x, y, w in ((6, 9, 14), (38, 15, 18), (24, 5, 10)):
        l.caja(x, y, w, 3, "FFFFFF", 0); l.caja(x + 2, y - 2, w - 5, 2, "FFFFFF", 0)
    l.cerros(48, 5, "6FAE62", 5); l.arbol(8, 58, 9, "6B4A2B", "3F8A3A"); l.arbol(54, 57, 10, "6B4A2B", "4A9A42")
    l.cerros(60, 2, "7A5535", 4, "62B34A", 3)
    return l


def flores(s):
    l = dia(s)
    for c in ("F2D13B", "E8564B", "F3F3F3", "B06BE0"):
        l.puntos(7, c, 61, 78)
    return l


def bosque(s):
    l = Lienzo(s, "9CD3F5", "DDF3D8")
    for x in range(1, GW, 9):
        l.arbol(x, 56, 16 + l.r.randrange(8), "5A3E26", l.r.choice(["2F6E34", "3A7F3C", "27602E"]), 12)
    l.cerros(60, 2, "6E4B2F", 4, "4F9A41", 3)
    return l


def noche(s):
    l = Lienzo(s, "0B1030", "35406F")
    l.puntos(46, "DCE6FF", 0, 40); l.caja(45, 8, 8, 8, "EDF1FF", 3); l.caja(47, 10, 2, 2, "C6CDE6", 0); l.caja(50, 13, 2, 1, "C6CDE6", 0)
    l.cerros(50, 5, "1D2A3F", 5); l.arbol(7, 58, 11, "251C18", "16301F"); l.arbol(56, 58, 9, "251C18", "16301F")
    l.cerros(60, 2, "2E2620", 4, "26462B", 3)
    return l


def pantano(s):
    l = Lienzo(s, "26402F", "7B9A5A")
    l.arbol(6, 60, 26, "3B3020", "35552A", 16); l.arbol(54, 60, 30, "3B3020", "2E4B26", 18)
    for x in (2, 9, 13, 50, 58, 62):
        l.caja(x, 26, 1, 14 + l.r.randrange(10), "4A7033")
    l.caja(0, 60, GW, 20, "3E5F4C"); l.puntos(10, "6FA04A", 62, 78, 3)
    return l


def nieve(s):
    l = Lienzo(s, "8FC4EE", "F2F9FF")
    l.cerros(38, 12, "9FB6CC", 5, "F4FAFF", 5); l.arbol(8, 60, 9, "4B3826", "3C6B57"); l.arbol(55, 60, 11, "4B3826", "3C6B57")
    l.cerros(60, 2, "E3EEF8", 4, "FFFFFF", 3); l.puntos(50, "FFFFFF")
    return l


def montana(s):
    l = Lienzo(s, "6FB3EA", "DCEFFA")
    l.cerros(30, 14, "8B9199", 4, "F5FAFF", 4); l.cerros(48, 7, "777D86", 5); l.cerros(61, 2, "6B7078", 4, "8D949C", 2)
    return l


def nether(s):
    l = Lienzo(s, "2A0508", "8C2414")
    l.techo(10, "4A1214"); l.cerros(48, 8, "5A1618", 5)
    for x in (9, 50):
        l.caja(x, 12, 3, 48, "FF8A1E", 14); l.caja(x + 1, 12, 1, 48, "FFD24A", 6)
    l.cerros(62, 2, "6B1F1E", 4, "7F2A26", 2); l.caja(0, 74, GW, 6, "FF7A14", 18); l.puntos(24, "FFB04A", 20, 72)
    return l


def alma(s):
    l = Lienzo(s, "06161C", "1E4B52")
    l.techo(9, "1B2326"); l.cerros(48, 7, "2A2320", 5); l.cerros(62, 2, "4A382E", 4, "5A4638", 2)
    for x in (6, 15, 48, 57):
        l.caja(x, 55, 3, 7, "35E0E6", 14); l.caja(x + 1, 52, 1, 5, "B6FBFF", 4)
    l.puntos(20, "49E8EE", 20, 60)
    return l


def fin(s):
    l = Lienzo(s, "08040F", "2B1740")
    l.puntos(60, "8D6BB8", 0, 60); l.puntos(16, "D9B8FF", 0, 55)
    for x, w, y in ((3, 6, 26), (13, 5, 38), (49, 6, 20), (57, 6, 34)):
        l.pilar(x, w, y, "17101F", "2C2038"); l.caja(x + w // 2 - 1, y - 4, 3, 3, "F08CFF", 12)
    l.cerros(62, 2, "CFCB95", 4, "E6E2AC", 2)
    return l


def oceano(s):
    l = Lienzo(s, "2C8AD0", "08264F")
    for x in (10, 28, 45):
        for j in range(44):
            a = x + j // 4
            l.g[j, a:min(GW, a + 4)] += 20 * (1 - j / 44)
    l.cerros(66, 3, "3A5A78", 5)
    for x in (4, 9, 52, 58):
        l.caja(x, 40 + l.r.randrange(10), 2, 40, "2C7A48", 10)
    l.puntos(20, "BFE8FF", 5, 60)
    return l


def templo(s):
    l = Lienzo(s, "1C6A74", "06262F")
    for x in (2, 14, 45, 57):
        l.pilar(x, 6, 8, "3E8C80", "58B0A0")
    l.caja(0, 0, GW, 8, "357A70", 10)
    for x in range(4, GW, 12):
        l.caja(x, 9, 4, 4, "E9FFF4", 4)
    l.caja(0, 66, GW, 14, "2F6E66", 10); l.puntos(18, "BFF5EC", 12, 64)
    return l


def exuberante(s):
    l = Lienzo(s, "1F5F5E", "3FA7B0")
    l.techo(8, "3C6E2C")
    for x in range(3, GW, 7):
        q = 6 + l.r.randrange(14)
        l.caja(x, 10, 1, q, "5E9A36"); l.caja(x - 1, 10 + q, 3, 2, "FFB43C", 8)
    l.caja(0, 64, GW, 16, "6F8C9A", 8); l.puntos(9, "E47BC8", 60, 66, 3); l.puntos(22, "D8F8FF", 24, 62)
    return l


def cueva(s):
    l = Lienzo(s, "1A1B21", "3B3D46")
    l.techo(12, "2A2C33"); l.cerros(54, 5, "33353E", 4); l.cerros(64, 2, "4B4E58", 4, "5B5F6A", 2)
    for c in ("4FE3E0", "E9B44C", "D8685A"):
        for _ in range(3):
            x, y = l.r.randrange(2, GW - 4), l.r.choice([l.r.randrange(3, 12), l.r.randrange(68, 77)])
            l.puntos(0, c); l.caja(x, y, 2, 2, c, 6); l.caja(x + 2, y + 1, 1, 1, c, 6)
    l.caja(57, 34, 1, 4, "7A5230", 2); l.caja(57, 32, 1, 2, "FFD35A", 0)
    return l


def abismo(s):
    l = Lienzo(s, "020A0F", "0D2B35")
    l.techo(12, "0A161C"); l.cerros(58, 4, "0C1C24", 4, "123440", 2); l.cerros(65, 2, "0B1920", 4)
    l.puntos(40, "1FA9B8", 58, 79); l.puntos(16, "6BF3F0", 60, 79); l.puntos(12, "1C7F8C", 0, 20)
    return l


def mansion(s):
    l = Lienzo(s, "2A1D16", "54382A")
    for x in range(0, GW, 12):
        l.pilar(x, 3, 0, "3A2518", "4E3323")
    l.caja(16, 14, 9, 13, "9FB4D8", 6); l.caja(40, 14, 9, 13, "9FB4D8", 6)
    for a in (20, 44):
        l.caja(a, 14, 1, 13, "2A1A10", 2)
    l.caja(0, 64, GW, 16, "6A4630", 8); l.caja(14, 66, 36, 14, "8E2B2B", 8)
    return l


def asalto(s):
    l = Lienzo(s, "3A2A55", "F08A4B", "C9546A")
    l.caja(27, 34, 10, 10, "FFE08A", 4); l.cerros(48, 4, "4A2F4C", 5)
    for x in (4, 48):
        l.caja(x, 46, 12, 14, "5C4033", 6); l.caja(x - 1, 42, 14, 4, "3E2A24", 6); l.caja(x + 4, 50, 3, 4, "FFD35A", 4)
    l.cerros(60, 2, "5B4630", 4, "5E7A3E", 3)
    return l


# criatura: (fondo, parte del ancho, parte del alto, ¿vuela?)
MOBS = {
    "ender_dragon": (fin, 1.12, .8, 1), "wither": (alma, .9, .74, 1), "warden": (abismo, .92, .8, 0), "iron_golem": (dia, .86, .8, 0),
    "elder_guardian": (templo, .92, .7, 1), "ravager": (asalto, .96, .72, 0), "evoker": (mansion, .72, .82, 0), "enderman": (fin, .6, .88, 0),
    "creeper": (noche, .62, .78, 0), "ghast": (nether, .86, .76, 1), "blaze": (nether, .74, .72, 1), "wither_skeleton": (nether, .7, .84, 0),
    "piglin_brute": (nether, .72, .8, 0), "hoglin": (nether, .94, .7, 0), "zoglin": (nether, .94, .7, 0), "witch": (pantano, .62, .84, 0),
    "vindicator": (mansion, .74, .82, 0), "guardian": (oceano, .86, .66, 1), "shulker": (fin, .66, .58, 0), "skeleton": (noche, .66, .82, 0),
    "zombie": (noche, .68, .82, 0), "spider": (cueva, 1.0, .56, 0), "slime": (pantano, .7, .54, 0), "magma_cube": (nether, .7, .54, 0),
    "phantom": (noche, 1.0, .5, 1), "drowned": (oceano, .7, .82, 0), "wolf": (bosque, .84, .62, 0), "polar_bear": (nieve, .96, .62, 0),
    "snow_golem": (nieve, .6, .78, 0), "bee": (flores, .82, .56, 1), "axolotl": (exuberante, .94, .5, 1), "goat": (montana, .84, .68, 0),
    "llama": (montana, .74, .78, 0), "chicken": (dia, .66, .58, 0), "silverfish": (cueva, .8, .4, 0), "bat": (cueva, .9, .5, 1),
}


def lee(p):
    return np.asarray(Image.open(p).convert("RGB"), float)


def mata(n, b):
    """De la foto en negro y la foto en blanco: color y transparencia exactos."""
    a = np.clip(1 - (b - n).mean(2) / 255, 0, 1)
    a[a < .02] = 0
    c = np.where(a[..., None] > 0, n / np.maximum(a[..., None], .02), 0)
    return Image.fromarray(np.dstack([np.clip(c, 0, 255), a * 255]).astype("uint8"), "RGBA")


def recorta(im, quien):
    x0, y0, x1, y1 = im.getchannel("A").point(lambda v: 255 if v > 8 else 0).getbbox()
    if x0 <= 0 or y0 <= 0 or x1 >= im.width or y1 >= im.height:
        print("OJO, se sale de la foto:", quien, (x0, y0, x1, y1))
    return im.crop((x0, y0, x1, y1))


def achica(im, w, h, nitido=False):
    k = min(w / im.width, h / im.height)
    s = (max(1, round(im.width * k)), max(1, round(im.height * k)))
    p = np.asarray(im, float)
    p[..., :3] *= p[..., 3:] / 255
    q = np.asarray(Image.fromarray(p.astype("uint8"), "RGBA").resize(s, Image.NEAREST if nitido and k > 1 else Image.LANCZOS), float).copy()
    q[..., :3] = np.where(q[..., 3:] > 0, q[..., :3] * 255 / np.maximum(q[..., 3:], 1), 0)
    return Image.fromarray(np.clip(q, 0, 255).astype("uint8"), "RGBA")


def monta(fondo, im, x, y, sombra, brillo=(255, 255, 255), fuerza=.55):
    f = fondo.convert("RGB")
    # luz suave detrás para que se despegue del fondo
    m = Image.new("L", (W, H), 0)
    m.paste(im.getchannel("A"), (x, y))
    halo = m.filter(ImageFilter.GaussianBlur(26)).point(lambda v: int(min(255, v * 1.2) * fuerza))
    f = Image.composite(Image.new("RGB", (W, H), brillo), f, halo)
    if sombra:
        s = Image.new("L", (W, H), 0)
        ImageDraw.Draw(s).ellipse((x + im.width * .08, y + im.height - 22, x + im.width * .92, y + im.height + 20), fill=150)
        f = Image.composite(Image.new("RGB", (W, H), (6, 6, 16)), f, s.filter(ImageFilter.GaussianBlur(9)))
    f.paste(im, (x, y), im)
    # orillas un poquito más oscuras
    yy, xx = np.mgrid[0:H, 0:W]
    v = np.clip(1.08 - .34 * (((xx - W / 2) / (W * .62)) ** 2 + ((yy - H / 2) / (H * .62)) ** 2), .6, 1)
    return Image.fromarray(np.clip(np.asarray(f, float) * v[..., None], 0, 255).astype("uint8"))


def guarda(im, tema, k):
    d = OUT / tema
    d.mkdir(parents=True, exist_ok=True)
    im.resize((256, 320), Image.LANCZOS).save(d / f"{k}.jpg", quality=88, optimize=True)


def objetos(dir):
    for i, p in enumerate(sorted(dir.glob("celular_l_item_*.png"))):
        k = p.stem.replace("celular_l_item_", "")
        a = lee(p)
        fondo = (np.abs(a - np.array([255, 0, 255])).sum(2) < 24)
        im = recorta(Image.fromarray(np.dstack([a, np.where(fondo, 0, 255)]).astype("uint8"), "RGBA"), k)
        # el color del fondo sale del objeto: su tono, más apagado y oscuro
        q = np.asarray(im, float)
        c = q[q[..., 3] > 0][:, :3]
        sat = c.max(1) - c.min(1)
        base = (c * (sat[:, None] + 8)).sum(0) / (sat + 8).sum()
        base = base / max(base.max(), 1)
        yy, xx = np.mgrid[0:GH, 0:GW]
        dx, dy = xx - GW / 2 + .5, yy - GH / 2 + .5
        r, ang = np.hypot(dx, dy), np.arctan2(dy, dx)
        rayos = ((ang / (2 * np.pi) * 16 + i * .3) % 1 < .5).astype(float)
        luz = np.clip(1 - r / 52, 0, 1)
        g = (np.round((.20 + .62 * luz + .07 * rayos) * 18) / 18)[..., None] * (base * 210 + 40)
        rr = random.Random(k)
        for _ in range(26):
            g[rr.randrange(GH), rr.randrange(GW)] = np.minimum(255, base * 160 + 110)
        f = Image.fromarray(np.clip(g, 0, 255).astype("uint8")).resize((W, H), Image.NEAREST)
        im = achica(im, W * .74, H * .6)
        guarda(monta(f, im, (W - im.width) // 2, (H - im.height) // 2, False, tuple(int(v) for v in np.minimum(255, base * 120 + 135)), .5), "items", k)


def main():
    dir = Path(sys.argv[1])
    for k, (fondo, an, al, vuela) in MOBS.items():
        im = achica(recorta(mata(lee(dir / f"celular_l_mob_{k}_n.png"), lee(dir / f"celular_l_mob_{k}_b.png")), k), W * an, H * al)
        if k == "slime":                     # la cara se ve a través de la gelatina: un poco más de contraste
            q = np.asarray(im, float).copy()
            q[..., :3] = np.clip((q[..., :3] - q[..., :3].mean()) * 1.75 + q[..., :3].mean() * 1.12, 0, 255)
            im = Image.fromarray(q.astype("uint8"), "RGBA")
        l = fondo(k)
        f = Image.fromarray(np.clip(l.g, 0, 255).astype("uint8")).resize((W, H), Image.NEAREST)
        y = (H - im.height) // 2 if vuela else int(H * .935) - im.height
        guarda(monta(f, im, (W - im.width) // 2, y, not vuela, fuerza=.38), "mobs", k)
    objetos(dir)
    t = [q for q in OUT.rglob("*.jpg")]
    print("listo", len(t), "imágenes,", sum(q.stat().st_size for q in t) // 1024, "KB")


main()
