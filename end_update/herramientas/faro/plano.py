"""El Faro y su Reflejo, bloque por bloque (solo bloques de Minecraft). Escribe el plano que usa el juego y una copia para la vista previa.

    python3 plano.py            -> faro.bin, faro.json (vista previa) y faro.dat.gz (el del mod)

h: altura contada desde el mar de vidrio (h > 0 la torre viva, h < 0 el reflejo). Los lados: +x este, +z sur. La puerta y la cadena, al sur.
"""
import gzip, json, struct, sys
import numpy as np

R, H, W = 100, 256, 128
N = 2 * R + 1
xx, zz = np.meshgrid(np.arange(-R, R + 1), np.arange(-R, R + 1), indexing="ij")
rr, an = np.hypot(xx, zz), np.arctan2(zz, xx)
rng = np.random.default_rng(705)
ruido = rng.random((H, N, N)).astype(np.float32)
NOMBRES = ["", "minecraft:air"]          # 0: no se toca lo que haya; 1: se vacía
v = np.zeros((H, N, N), np.uint8)


def B(n):
    n = n if ":" in n else "minecraft:" + n
    if n not in NOMBRES:
        NOMBRES.append(n)
        assert len(NOMBRES) < 250
    return NOMBRES.index(n)


AIRE = 1


def pon(y, m, c, solo_vacio=False):
    """c: un número o un arreglo del tamaño del piso."""
    if 0 < y < H:
        if solo_vacio:
            m = m & (v[y] <= 1)
        v[y][m] = c[m] if isinstance(c, np.ndarray) else c


def octo(x, z):
    a, b = np.abs(x), np.abs(z)
    return np.maximum(np.maximum(a, b), (a + b) * 0.7071)


def lado_de(x, z):
    """Hacia dónde queda afuera: 0 este, 1 sur, 2 oeste, 3 norte."""
    return np.where(np.abs(x) >= np.abs(z), np.where(x >= 0, 0, 2), np.where(z >= 0, 1, 3))


def escalon(nombre, x, z, media="bottom", sube_adentro=True):
    s = lado_de(x, z)
    dentro = ["west", "north", "east", "south"]
    fuera = ["east", "south", "west", "north"]
    r = np.zeros_like(s, dtype=np.uint8)
    for i in range(4):
        r[s == i] = B("%s[facing=%s,half=%s]" % (nombre, (dentro if sube_adentro else fuera)[i], media))
    return r


def mezcla(y, *p):
    """p: (bloque, parte), ... al azar pero siempre igual."""
    n, r, a = ruido[y], np.zeros((N, N), np.uint8), 0.0
    for b, k in p:
        r[(n >= a) & (n < a + k + 1e-6)] = B(b)
        a += k
    r[r == 0] = B(p[-1][0])
    return r


# ------------------------------------------------------------------ los materiales de cada mitad

class Viva:
    signo = 1
    def muro(s, y): return mezcla(y, ("calcite", .40), ("smooth_quartz", .30), ("quartz_bricks", .22), ("polished_diorite", .08))
    def zocalo(s, y): return mezcla(y, ("purpur_block", .6), ("quartz_bricks", .4))
    pilar, capitel, moldura = "quartz_pillar[axis=y]", "chiseled_quartz_block", "quartz_stairs"
    faja, faja2, techo, nervio = "waxed_cut_copper", "purpur_block", "waxed_oxidized_cut_copper_stairs", "waxed_oxidized_cut_copper"
    techo_b = ("waxed_oxidized_cut_copper", "waxed_weathered_cut_copper")
    vidrios = ("magenta_stained_glass", "light_blue_stained_glass", "purple_stained_glass", "yellow_stained_glass", "pink_stained_glass", "cyan_stained_glass")
    marco, barra, punta = "purpur_pillar[axis=y]", "waxed_exposed_cut_copper", "end_rod"
    roto = 0.0


class Muerta:
    signo = -1
    def muro(s, y): return mezcla(y, ("deepslate_bricks", .34), ("blackstone", .22), ("cracked_deepslate_bricks", .20), ("polished_blackstone_bricks", .16), ("obsidian", .08))
    def zocalo(s, y): return mezcla(y, ("obsidian", .6), ("crying_obsidian", .25), ("blackstone", .15))
    pilar, capitel, moldura = "polished_basalt[axis=y]", "chiseled_polished_blackstone", "polished_blackstone_brick_stairs"
    faja, faja2, techo, nervio = "waxed_weathered_cut_copper", "crying_obsidian", "deepslate_tile_stairs", "deepslate_tiles"
    techo_b = ("deepslate_tiles", "cracked_deepslate_tiles")
    vidrios = ("purple_stained_glass", "blue_stained_glass", "black_stained_glass", "purple_stained_glass", "magenta_stained_glass", "blue_stained_glass")
    marco, barra, punta = "obsidian", "polished_blackstone", "pointed_dripstone[vertical_direction=down,thickness=tip]"
    roto = 0.34


def media(viva, arriba):
    """La mitad de un escalón o losa, ya volteada si es el reflejo."""
    return "top" if (arriba == viva) else "bottom"


# ------------------------------------------------------------------ piezas

def torre(E, cx, cz, h0, h1, radio, vano, ancho, repisa=26, chica=False, gira=0.0):
    """Un cuerpo de ocho lados. radio(h); vano: cada cuántos bloques hay ventana; ancho: qué parte de la cara ocupa."""
    x, z = xx - cx, zz - cz
    if gira:
        c, s = np.cos(gira), np.sin(gira)
        X, Z = x * c - z * s, x * s + z * c
    else:
        X, Z = x, z
    o, a = octo(X, Z), np.arctan2(Z, X)
    cara = ((a + np.pi / 8) % (np.pi / 4)) - np.pi / 8          # 0 en medio de la cara
    d = np.abs(np.sin(cara)) * np.hypot(X, Z)                    # qué tan lejos de la mitad de su cara
    ncara = np.floor((a + np.pi / 8) / (np.pi / 4)).astype(int) % 8
    esq = np.abs(cara) > 0
    for h in range(h0, h1):
        r = radio(h)
        y = W + E.signo * h
        if not 0 < y < H:
            continue
        media_cara = r * 0.4142
        dentro = o <= r - 2
        pon(y, dentro, AIRE)
        muro = (o <= r) & (o > r - 2)
        v[y][muro] = E.muro(y)[muro]
        k = (h - h0) % repisa
        # pilares en las ocho esquinas: salen del muro
        vivo = media_cara - d
        if not chica:
            p = (vivo < 1.6) & (o > r - 1) & (o <= r + 1.3)
            pon(y, p, B(E.capitel) if k in (0, repisa - 1) else B(E.pilar))
            p2 = (vivo < 0.75) & (o > r + 0.9) & (o <= r + 2.4)
            pon(y, p2, B(E.faja) if k in (0, repisa - 1) else B(E.marco) if k % 13 == 6 else B(E.pilar))
        else:
            pon(y, (vivo < 0.8) & (o > r - 1) & (o <= r + 0.9), B(E.marco) if k not in (0, repisa - 1) else B(E.faja))
        # el ventanal de cada cara: una ojiva con nervios
        m = ancho * media_cara
        alto = vano - (6 if not chica else 4)
        kk = (h - h0) % vano - (3 if not chica else 2)
        if m > 1 and 0 <= kk < alto and h - (h - h0) % vano + vano <= h1 + 1:
            recto = alto - m * 1.5
            mm = m if kk <= recto else m * (1 - ((kk - recto) / (alto - recto)) ** 1.7)
            hueco = (d <= mm + 0.35) & (o <= r + 0.0) & (o > r - 2)
            marco = (d <= mm + 1.35) & (d > mm + 0.35) & (o > r - 1) & (o <= r + 0.6)
            pon(y, marco, B(E.marco))
            if kk == 0:
                pon(y - E.signo, (d <= mm + 1.35) & (o > r) & (o <= r + 1.4), escalon(E.moldura, x, z, media(E.signo > 0, True)))
            if mm > 0.4:
                pon(y, hueco, AIRE)
                vid = hueco & (o > r - 1)
                # vitral: rombos de color alrededor de un eje, con nervios de cobre
                cel = (np.floor((d + kk * 0.5) / 2.0) + np.floor((d - kk * 0.5 + 60) / 2.0)).astype(int)
                col = np.array([B(q) for q in E.vidrios], np.uint8)[(cel + ncara * 2 + kk // 5) % 6]
                nerv = (d < 0.5) & (m > 3.2) | ((kk % 7 == 0) & (kk > 0) & (m > 2.4))
                col = np.where(nerv, B(E.barra), col)
                if E.roto:
                    col = np.where(ruido[y] > 1 - E.roto, AIRE, col)
                v[y][vid] = col[vid]
                if E.signo > 0:
                    pon(y, hueco & (o <= r - 1) & (kk % 2 == 0), B("light[level=15]"))
        # cornisas
        if not chica and k == 0:
            pon(y, (o > r) & (o <= r + 1.4), escalon(E.moldura, x, z, media(E.signo > 0, True)), True)
            pon(y + E.signo, (o > r - 0.01) & (o <= r + 2.0), B(E.faja))
            pon(y + E.signo, (o > r + 2.0) & (o <= r + 2.8), escalon("waxed_cut_copper_stairs" if E.signo > 0 else E.moldura, x, z, media(E.signo > 0, True)), True)
        if chica and k == 0:
            pon(y, (o > r) & (o <= r + 1.2), escalon(E.moldura, x, z, media(E.signo > 0, True)), True)


def aguja(E, cx, cz, h0, alto, r0, punta=4, curva=1.25):
    """Un techo en punta de escalones."""
    x, z = xx - cx, zz - cz
    o = octo(x, z)
    esc = escalon(E.techo, x, z, media(E.signo > 0, False))
    for i in range(alto):
        r = r0 * (1 - i / alto) ** curva
        y = W + E.signo * (h0 + i)
        pon(y, o <= r - 1.0, AIRE if r > 3.2 else B(E.nervio))
        m = (o <= r) & (o > r - 1.6)
        if E.roto:
            m = m & (ruido[y] > 0.10)
        pon(y, m, mezcla(y, (E.techo_b[0], .7), (E.techo_b[1], .3)))
        r2 = r0 * (1 - (i + 1) / alto) ** curva
        pon(y, m & (o > r2), esc)
        if i % 7 == 3:
            pon(y, m & (np.abs(np.abs(x) - np.abs(z)) < 0.9), B(E.faja))
    # alero
    pon(W + E.signo * (h0 - 1), (o > r0 - 1.5) & (o <= r0 + 1.2), escalon(E.moldura, x, z, media(E.signo > 0, True)), True)
    for i in range(punta):
        y = W + E.signo * (h0 + alto - 1 + i)
        pon(y, (np.abs(x) < 0.5) & (np.abs(z) < 0.5), B("lightning_rod[facing=%s]" % ("up" if E.signo > 0 else "down")) if i == punta - 1 else B(E.faja))


def arco(E, a, d0, h0, d1, h1, grueso=1.8):
    """Un arbotante: sube desde la orilla y se curva hacia la torre, con su pretil y sus faroles."""
    u = (np.cos(a), np.sin(a))
    l = xx * -u[1] + zz * u[0]
    p = xx * u[0] + zz * u[1]
    lat = np.abs(l) <= grueso
    n = 420
    antes = None
    for i in range(n + 1):
        s = i / n
        d = d0 + (d1 - d0) * s
        h = h0 + (h1 - h0) * np.sin(s * np.pi / 2) ** 0.85
        if E.roto and 0.44 < s < 0.60 and int(round(a / (np.pi / 4))) % 3 == 1:
            continue
        m = lat & (np.abs(p - d) < 0.7)
        base = int(round(h))
        for q in range(-3, 1):
            pon(W + E.signo * (base + q), m & ((q > -3) | (np.abs(l) < 1)), (B(E.faja) if int(s * 100) % 12 < 1 else E.muro(W + E.signo * (base + q))), True)
        borde = m & (np.abs(l) > grueso - 1)
        pon(W + E.signo * (base + 1), borde, B(E.faja2) if int(s * 100) % 6 < 3 else B(E.faja), True)
        if E.signo > 0 and i % 60 == 30:
            pon(W + base - 4, lat & (np.abs(p - d) < 0.7) & (np.abs(l) < 0.6), B("iron_chain[axis=y]"), True)
            pon(W + base - 5, lat & (np.abs(p - d) < 0.7) & (np.abs(l) < 0.6), B("lantern[hanging=true]"), True)


def pinaculo(E, cx, cz, alto=16, r=3.0):
    x, z = xx - cx, zz - cz
    o = octo(x, z)
    for h in range(0, alto):
        y = W + E.signo * h
        pon(y, o <= r, E.muro(y) if h > 3 else E.zocalo(y))
        pon(y, (o > r - 0.6) & (np.abs(np.abs(x) - np.abs(z)) < 1.2) & (o <= r + 0.4), B(E.pilar))
        if h > 4:
            pon(y, (o <= r) & (o > r - 0.7) & (np.minimum(np.abs(x), np.abs(z)) < 1.6) & (h % 11 < 9), B(E.marco))
        if h in (4, alto - 1):
            pon(y, (o > r) & (o <= r + 1.2), escalon(E.moldura, x, z, media(E.signo > 0, h != 4)), True)
        if 7 <= h <= alto - 4:
            # un nicho con luz en cada lado
            for s in (-1, 1):
                for m in ((np.abs(x) < 0.6) & (np.abs(z - s * round(r)) < 0.6), (np.abs(z) < 0.6) & (np.abs(x - s * round(r)) < 0.6)):
                    pon(y, m, B(E.vidrios[(h + (s > 0)) % 6]))
            if E.signo > 0:
                pon(y, (np.abs(x) < 1.6) & (np.abs(z) < 1.6), B("light[level=15]") if h % 2 else AIRE)
    aguja(E, cx, cz, alto, 15, r + 1.4, 3, 1.1)


def puente(E, a, d0, d1, h0, flecha):
    u = (np.cos(a), np.sin(a))
    l, p = xx * -u[1] + zz * u[0], xx * u[0] + zz * u[1]
    for i in range(0, 201):
        s = i / 200
        d = d0 + (d1 - d0) * s
        h = h0 + int(round(flecha * np.sin(s * np.pi)))
        if E.roto and 0.35 < s < 0.62:
            continue
        m = (np.abs(p - d) < 0.7)
        pon(W + E.signo * h, m & (np.abs(l) <= 2.2), mezcla(W + E.signo * h, ("purpur_block", .5), ("quartz_bricks", .5)) if E.signo > 0 else E.muro(W - h))
        pon(W + E.signo * (h - 1), m & (np.abs(l) <= 1.4), E.muro(W + E.signo * (h - 1)), True)
        if E.signo > 0:
            for q in range(1, 5):
                pon(W + h + q, m & (np.abs(l) <= 1.4), AIRE)
        pon(W + E.signo * (h + 1), m & (np.abs(l) > 1.4) & (np.abs(l) <= 2.3), B(E.faja) if i % 25 < 12 else B(E.faja2))


# ------------------------------------------------------------------ todo junto

SAT = [(np.pi / 4 + i * np.pi / 2, [62, 48, 56, 42][i]) for i in range(4)]
RAD_MAR = 68


def radio_central(h):
    if h <= 25:
        return 27.0
    if h < 33:
        return 27.0 - (h - 25) * 1.25
    if h < 61:
        return 17.0
    if h < 85:
        return 15.0
    return 13.0


def rosa(E, r):
    """En las caras de El Corazón, un rosetón enorme (menos al sur: ahí va la puerta)."""
    o = octo(xx, zz)
    cara = ((an + np.pi / 8) % (np.pi / 4)) - np.pi / 8
    ds = np.sin(cara) * rr
    n = np.floor((an + np.pi / 8) / (np.pi / 4)).astype(int) % 8
    for h in range(3, 24):
        y = W + E.signo * h
        q = np.hypot(ds, h - 13.0)
        g = np.arctan2(h - 13.0, ds)
        zona = (o <= r) & (o > r - 2) & (n != 2 if E.signo > 0 else True)
        dentro = zona & (q <= 8.6)
        pon(y, dentro, AIRE)
        vid = dentro & (o > r - 1)
        petalo = ((g + np.pi / 12) % (np.pi / 6)) - np.pi / 12
        anillo = np.floor(q / 1.9).astype(int)
        sec = np.floor((g + np.pi) / (np.pi / 6)).astype(int)
        col = np.array([B(c) for c in E.vidrios], np.uint8)[(anillo * 2 + sec) % 6]
        col = np.where((np.abs(petalo) * q < 0.42) & (q > 2) | (np.abs(q - 5.6) < 0.5), B(E.barra), col)
        col = np.where(q < 1.6, B("sea_lantern") if E.signo > 0 else B("crying_obsidian"), col)
        if E.roto:
            col = np.where(ruido[y] > 0.72, AIRE, col)
        v[y][vid] = col[vid]
        pon(y, zona & (q > 8.6) & (q <= 9.8) & (o > r - 1), B(E.faja))
        pon(y, (o > r) & (o <= r + 0.9) & (q > 8.6) & (q <= 9.8) & (n != 2 if E.signo > 0 else True), B(E.marco))
        if E.signo > 0:
            pon(y, dentro & (o <= r - 1) & (h % 2 == 0), B("light[level=15]"))


def hombro(E):
    """El techo de cobre entre El Corazón y la torre."""
    o = octo(xx, zz)
    esc = escalon(E.techo, xx, zz, media(E.signo > 0, False))
    for h in range(25, 34):
        r = radio_central(h) + 1.2
        y = W + E.signo * h
        pon(y, (o <= r) & (o > r - 2.4), mezcla(y, (E.techo_b[0], .7), (E.techo_b[1], .3)))
        pon(y, (o <= r) & (o > r - 1.3), esc)
    pon(W + E.signo * 25, (o > 27) & (o <= 29.6), B(E.faja))
    pon(W + E.signo * 24, (o > 27) & (o <= 29.0), escalon(E.moldura, xx, zz, media(E.signo > 0, True)), True)
    # un barandal de almenas en la orilla
    pon(W + E.signo * 26, (o > 28.4) & (o <= 29.6) & (((xx + zz) % 3) != 0), B(E.faja2))


def linterna(E):
    """Arriba de todo: una jaula de cobre con la luz (o, en el reflejo, con un corazón negro)."""
    o = octo(xx, zz)
    cara = ((an + np.pi / 8) % (np.pi / 4)) - np.pi / 8
    d = np.abs(np.sin(cara)) * rr
    for i, h in enumerate(range(97, 102)):
        r = 13.5 + i * 0.75
        y = W + E.signo * h
        if i < 4:
            pon(y, (o <= r) & (o > r - 3), escalon("waxed_cut_copper_stairs" if E.signo > 0 else E.moldura, xx, zz, media(E.signo > 0, True)))
            pon(y, (o <= r - 1), mezcla(y, (E.faja, .8), (E.faja2, .2)))
        else:
            pon(y, o <= r, mezcla(y, (E.faja, .6), ("waxed_exposed_cut_copper" if E.signo > 0 else "blackstone", .4)))
    y = W + E.signo * 102
    pon(y, (o <= 16.5) & (o > 15.3), B(E.faja2))
    for h in range(102, 122):
        y = W + E.signo * h
        r = 10.4 if h < 113 else 10.4 * np.sqrt(max(0, 1 - ((h - 113) / 9.5) ** 2))
        if r < 1:
            continue
        pon(y, o <= r - 1, AIRE)
        jaula = (o <= r) & (o > r - 1.5)
        nerv = jaula & (r * 0.4142 - d < 1.2)
        if h < 113:
            pon(y, jaula & ~nerv, (B("yellow_stained_glass") if (h % 5) else B(E.barra)) if E.signo > 0 else (B("black_stained_glass") if h % 3 else AIRE))
        else:
            pon(y, jaula, mezcla(y, (E.techo_b[0], .7), (E.techo_b[1], .3)))
        pon(y, nerv | (jaula if h in (102, 113) else np.zeros_like(jaula)), B(E.faja))
        q = np.sqrt(xx ** 2 + zz ** 2 + (h - 107.5) ** 2)
        if E.signo > 0:
            pon(y, q <= 4.6, mezcla(y, ("sea_lantern", .55), ("glowstone", .15), ("ochre_froglight[axis=y]", .3)))
            pon(y, (rr <= 1.5) & (q > 4.6), B("waxed_cut_copper"))
        else:
            pon(y, q <= 4.2, mezcla(y, ("obsidian", .5), ("crying_obsidian", .5)))
    for i, h in enumerate(range(121, 128)):
        y = W + E.signo * h
        pon(y, rr <= (1.5 if i < 2 else 0.5), B(E.faja) if i < 5 else B("lightning_rod[facing=%s]" % ("up" if E.signo > 0 else "down")))


def puerta():
    """La gran puerta, al sur de El Corazón: cerrada con un espejo negro."""
    r = 27
    for h in range(0, 24):
        y = W + h
        alto = 20.0
        w = 6.0 if h < 11 else 6.0 * (1 - ((h - 11) / (alto - 11)) ** 1.6) if h < alto else -1
        for i, (prof, extra) in enumerate(((31, 4.5), (30, 3.5), (29, 2.5), (28, 1.5))):
            m = (zz == prof) & (np.abs(xx) <= w + extra) if w > -1 else (zz == prof) & (np.abs(xx) <= max(0, 23.5 - h) - i * 0.5 + 0.5)
            pon(y, m, (B("purpur_pillar[axis=y]"), B("quartz_pillar[axis=y]"), B("waxed_cut_copper"), B("chiseled_quartz_block"))[i])
            if w > 0:
                pon(y, (zz == prof) & (np.abs(xx) <= w + i * 0.0), AIRE)
        if w > 0:
            esp = (zz <= r) & (zz > r - 2) & (np.abs(xx) <= w)
            pon(y, esp, B("obsidian"))
            pon(y, esp & (zz == r) & (np.abs(xx) <= w - 1), np.where((np.abs(xx) + h) % 5 == 0, B("crying_obsidian"), B("tinted_glass")).astype(np.uint8))
    for s in (-1, 1):
        for h in range(0, 13):
            pon(W + h, (np.abs(xx - s * 12) <= 1) & (np.abs(zz - 31) <= 1), B("quartz_pillar[axis=y]") if 0 < h < 12 else B("chiseled_quartz_block"))
        pon(W + 13, (xx == s * 12) & (zz == 31), B("sea_lantern"))
        pon(W + 14, (xx == s * 12) & (zz == 31), B("end_rod[facing=up]"))


def mar():
    borde = RAD_MAR + 2.4 * np.sin(an * 5) + 1.8 * np.sin(an * 11 + 1) + 1.2 * np.sin(an * 23)
    agua = rr <= borde
    hondo = (np.sin(rr * 0.55) + 0.6 * np.sin(an * 8) + ruido[W] * 1.2)
    col = np.where(hondo > 0.9, B("light_blue_stained_glass"), np.where(hondo > -0.3, B("cyan_stained_glass"), B("blue_stained_glass"))).astype(np.uint8)
    libre = v[W] <= 1
    pon(W, agua & libre, col)
    chispa = agua & libre & (ruido[W + 1] > 0.985) & (rr > 31)
    pon(W, chispa, B('sea_lantern'))
    # la rosa de los vientos, de cobre: aros y rayos
    for r0 in (35, 52):
        pon(W, agua & (np.abs(rr - r0) < 0.75) & (v[W] != 0) & (rr > 29), B("waxed_cut_copper"))
    for k in range(16):
        g = k * np.pi / 8
        l, p = np.abs(xx * -np.sin(g) + zz * np.cos(g)), xx * np.cos(g) + zz * np.sin(g)
        w = (1.9 if k % 4 == 0 else 1.2 if k % 2 == 0 else 0.6) * (1 - (p - 35) / 17)
        pon(W, (p > 35) & (p < 52) & (l < w), B("waxed_exposed_cut_copper") if k % 2 else B("waxed_oxidized_cut_copper"))
        pon(W, (np.abs(p - 52) < 1.2) & (l < 1.2) & (k % 2 == 0), B("sea_lantern"))
    # el camino a la puerta
    cam = (np.abs(xx) <= 3) & (zz > 30) & (zz < 74)
    pon(W, cam, mezcla(W, ("smooth_quartz", .5), ("quartz_bricks", .3), ("calcite", .2)))
    pon(W, (np.abs(xx) == 4) & (zz > 30) & (zz < 72), B("purpur_block"))
    for q in range(38, 70, 8):
        for s in (-5, 5):
            for h, b in ((1, "purpur_pillar[axis=y]"), (2, "purpur_pillar[axis=y]"), (3, "waxed_cut_copper"), (4, "sea_lantern"), (5, "end_rod[facing=up]")):
                pon(W + h, (xx == s) & (zz == q), B(b))
            pon(W, (xx == s) & (zz == q), B("purpur_block"))
    # la orilla de piedra del End
    for q in range(-9, 4):
        ancho = 7.5 - abs(q) * 0.62 - (q > 0) * q * 1.0
        m = (rr > borde - 1.0 - (q < 0) * 0 + (q > 0) * q * 1.1) & (rr <= borde + ancho + ruido[W + q] * 1.6) & ((rr <= R - 14))
        m &= ~((np.abs(xx) <= 3) & (zz > 0) & (q >= 0))
        pon(W + q, m, mezcla(W + q, ("end_stone", .80), ("end_stone_bricks", .20)), True)


def rocas():
    for i in range(40):
        a, d = rng.random() * 2 * np.pi, 80 + rng.random() * 14
        y0, r = W + int(rng.integers(-52, 44)), 1.4 + rng.random() ** 2 * 5.2
        cx, cz = np.cos(a) * d, np.sin(a) * d
        if abs(((a - np.pi / 2 + np.pi) % (2 * np.pi)) - np.pi) < 0.35 and y0 < W + 6:
            continue
        roca(cx, y0, cz, r)


def roca(cx, y0, cz, r, alto=1.5):
    for h in range(-int(r * alto), int(r * 0.6) + 1):
        k = h / (r * alto) if h < 0 else h / (r * 0.6 + 0.01)
        rad = r * np.sqrt(max(0, 1 - k * k))
        y = int(y0 + h)
        if 0 < y < H:
            pon(y, np.hypot(xx - cx, zz - cz) + ruido[y] * 1.3 <= rad, B("end_stone"), True)


def cadena(p, q, cae, largo=8.4, ancho=2.6):
    """Eslabones de cobre lo bastante anchos para subir por ellos."""
    p, q = np.array(p, float), np.array(q, float)
    L = np.linalg.norm(q - p)
    n = int(round(L / (largo * 0.74)))
    for i in range(n):
        f = (i + 0.5) / n
        c = p + (q - p) * f
        c[1] -= cae * np.sin(f * np.pi)
        u = (q - p) / L + np.array([0, -cae * np.pi * np.cos(f * np.pi) / L, 0])
        u /= np.linalg.norm(u)
        lado = np.cross(u, [0, 1, 0]); lado /= np.linalg.norm(lado)
        arr = np.cross(lado, u)
        w = lado if i % 2 == 0 else arr
        for t in np.linspace(0, 2 * np.pi, 80, endpoint=False):
            z = c + u * np.cos(t) * largo / 2 + w * np.sin(t) * ancho
            X, Y, Z = (int(np.floor(z[0] + 0.5)), int(np.floor(z[1] + 0.5)), int(np.floor(z[2] + 0.5)))
            for a in (0, 1):
                for b in (0, 1):
                    for e in (0, 1):
                        if abs(X + a) <= R and abs(Z + b) <= R and 0 < Y + e < H and v[Y + e, X + a + R, Z + b + R] <= 1:
                            n0 = ruido[Y + e, X + a + R, Z + b + R]
                            v[Y + e, X + a + R, Z + b + R] = B("waxed_oxidized_cut_copper" if n0 < .22 else "waxed_weathered_cut_copper" if n0 < .5 else "waxed_exposed_cut_copper")


def alumbrar():
    """Luz invisible pegada a las paredes de afuera: en el End no hay sol y sin esto la torre casi no se vería. Suave en la viva, apenas en el reflejo."""
    solido = v > 1
    cerca = np.zeros_like(solido)
    for e, n in ((0, 2), (1, 2), (2, 2)):
        for k in range(1, n + 1):
            for s in (-k, k):
                cerca |= np.roll(solido, s, e)
    yy = np.arange(H)[:, None, None]
    malla = ((yy + (xx[None] + R) // 5 * 2) % 6 == 0) & ((xx[None] + R + yy // 6 * 2) % 5 == 0) & ((zz[None] + R + yy // 6 * 3) % 5 == 0)
    fuera = (v == 0) & cerca & malla & (rr[None] < 80)
    v[fuera & (yy > W)] = B("light[level=11]")
    v[fuera & (yy < W) & (yy > W - 20)] = B("light[level=7]")
    v[fuera & (yy <= W - 20)] = B("light[level=8]")
    # y los reflectores: abajo de cada cornisa de la torre, más fuertes
    return int(fuera.sum())


def construir():
    for E in (Viva(), Muerta()):
        # El Corazón, y los tres cuerpos de la torre encima
        torre(E, 0, 0, 0, 26, radio_central, 99, 0.0, 26)
        torre(E, 0, 0, 33, 61, radio_central, 28, 0.62, 28)
        torre(E, 0, 0, 61, 85, radio_central, 24, 0.60, 24)
        torre(E, 0, 0, 85, 98, radio_central, 13, 0.58, 13)
        rosa(E, 27)
        hombro(E)
        linterna(E)
        # zócalo
        o = octo(xx, zz)
        for h in range(1 if E.signo > 0 else 1, 3):
            pon(W + E.signo * h, (o > 27) & (o <= 28.6 - (h - 1) * 0.8), E.zocalo(W + E.signo * h), True)
        for a, alto in SAT:
            cx, cz = int(round(np.cos(a) * 45)), int(round(np.sin(a) * 45))
            torre(E, cx, cz, 0, alto, lambda h: 7.2 if h < 5 else 6.4, 14, 0.62, 14, chica=True)
            aguja(E, cx, cz, alto, 24, 8.2)
            puente(E, a, 17, 40, 36 if alto > 45 else 34, 3)
        for i in range(8):
            a = i * np.pi / 4
            if i % 2 == 0:
                if E.signo > 0 and i == 2:
                    continue        # el lado de la puerta queda libre
                arco(E, a, 63, 13, 17.5, 58)
                pinaculo(E, int(round(np.cos(a) * 64)), int(round(np.sin(a) * 64)))
        for a in (np.pi / 2 - 0.40, np.pi / 2 + 0.40):
            if E.signo > 0:
                pinaculo(E, int(round(np.cos(a) * 63)), int(round(np.sin(a) * 63)), 13, 2.6)
    mar()
    puerta()
    # la cadena por donde se sube (al sur) y las que la amarran a las rocas
    cadena((0, W - 1, 76), (0, 72, 95), -2)
    roca(0, 66, 93, 9.5, 1.2)
    for a, y, d, rr0 in ((2.75, 178, 90, 5), (0.35, 170, 90, 5.5), (3.6, 92, 90, 6), (5.9, 86, 90, 6.5)):
        cadena((np.cos(a) * 70, W + (4 if y > W else -6), np.sin(a) * 70), (np.cos(a) * d, y, np.sin(a) * d), 5)
        roca(np.cos(a) * d, y, np.sin(a) * d, rr0)
    rocas()
    print('luces', alumbrar())


def guardar():
    v.tofile("faro.bin")
    json.dump(NOMBRES, open("faro.json", "w"))
    f = bytearray()
    f += struct.pack(">4sHHHH", b"FARO", N, H, N, len(NOMBRES))
    for n in NOMBRES:
        b = n.encode(); f += struct.pack(">H", len(b)) + b
    # por columnas de pedazos de 16x16: así cada pedazo del mundo lee solo lo suyo
    for cx in range(0, N, 16):
        for cz in range(0, N, 16):
            q = v[:, cx:cx + 16, cz:cz + 16]
            z = np.zeros((H, 16, 16), np.uint8); z[:, :q.shape[1], :q.shape[2]] = q
            c = gzip.compress(z.tobytes(), 9, mtime=0)
            f += struct.pack(">I", len(c)) + c
    open("faro.dat", "wb").write(f)
    print("bloques", int((v > 1).sum()), "tipos", len(NOMBRES), "archivo", len(f) // 1024, "KB")


if __name__ == "__main__":
    construir()
    guardar()
