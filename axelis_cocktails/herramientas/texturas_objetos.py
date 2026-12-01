"""Texturas de los objetos sueltos (frutas, semillas, ingredientes, botellitas y el recetario): 16x16, con contorno y luz de arriba."""
import math
import random

from px import (alfa, bola, c, contorno, guardar, img, line, mix, mul, ovalo, put, rect, texto)

MORADO = [c("#2b0d33"), c("#5a1d66"), c("#8a3a94"), c("#c890d2")]
VERDE_UVA = [c("#4a6417"), c("#7d9e25"), c("#b0cf46"), c("#ecf8ac")]
TALLO = c("#5a3a1c")
HOJA = [c("#1f4a16"), c("#357a22"), c("#5aa83a"), c("#a8e07a")]


def uvas(pal, borde):
    im = img()
    line(im, 8, 1, 8, 3, TALLO)
    line(im, 7, 1, 8, 1, TALLO)
    # hojita
    for (x, y) in ((9, 1), (10, 1), (11, 2), (9, 2), (10, 2), (10, 3)):
        put(im, x, y, HOJA[2] if (x + y) % 2 else HOJA[1])
    for (x, y) in ((5, 5.4), (8, 5.0), (11, 5.4)):
        bola(im, x, y, 1.75, pal)
    for (x, y) in ((6.5, 8.1), (9.5, 8.1), (3.8, 8.3)):
        bola(im, x, y, 1.75, pal)
    for (x, y) in ((8, 10.8), (11.4, 9.0)):
        bola(im, x, y, 1.7, pal)
    bola(im, 9.4, 13.2, 1.5, pal)
    bola(im, 6.6, 13.0, 1.45, pal)
    return contorno(im, borde)


def lupulo():
    im = img()
    pal = [c("#2f5a1a"), c("#4f8a2a"), c("#7cbc45"), c("#c4ec8a")]
    ovalo(im, 8, 9.5, 3.4, 5.2, pal)
    # escamas: V oscuras en filas
    for fila, y in enumerate(range(6, 15, 2)):
        for x in range(5 + fila % 2, 12, 2):
            if im.getpixel((x, y))[3] > 0:
                put(im, x, y, pal[0])
                put(im, x + 1, y - 1, mul(pal[1], 0.85)) if im.getpixel((min(15, x + 1), max(0, y - 1)))[3] > 0 else None
    line(im, 8, 2, 8, 4, TALLO)
    for (x, y) in ((9, 2), (10, 2), (10, 3), (11, 3)):
        put(im, x, y, HOJA[2])
    return contorno(im, c("#16300c"))


def pina_agave(pal, marcas=None):
    im = img()
    ovalo(im, 8, 9.5, 5.2, 4.8, pal)
    # rombos de las hojas cortadas
    for y in range(6, 15):
        for x in range(3, 14):
            if im.getpixel((x, y))[3] > 0 and (x + y) % 4 == 0:
                put(im, x, y, pal[0])
            if im.getpixel((x, y))[3] > 0 and (x - y) % 4 == 0:
                put(im, x, y, mul(pal[1], 0.9))
    # muñones de hojas arriba
    for (x0, y0, x1, y1) in ((6, 5, 5, 2), (8, 5, 8, 1), (10, 5, 11, 2)):
        line(im, x0, y0, x1, y1, pal[2])
    if marcas:
        r = random.Random(4)
        for _ in range(9):
            x, y = r.randint(4, 12), r.randint(6, 13)
            if im.getpixel((x, y))[3] > 0:
                put(im, x, y, marcas)
    return contorno(im, mul(pal[0], 0.6))


def fruta_redonda(pal, borde, hoja=True, r=5.0):
    im = img()
    bola(im, 8, 8.7, r, pal)
    rr = random.Random(int(r * 10) + pal[1][0])
    for _ in range(10):
        x, y = rr.randint(4, 12), rr.randint(5, 13)
        if im.getpixel((x, y))[3] > 0 and im.getpixel((x, y)) not in (pal[3],):
            put(im, x, y, mix(im.getpixel((x, y)), pal[0], 0.35))
    put(im, 8, 3, TALLO)
    if hoja:
        for (x, y) in ((9, 2), (10, 2), (11, 2), (9, 3), (10, 3), (12, 1)):
            put(im, x, y, HOJA[2] if y == 2 else HOJA[1])
    return contorno(im, borde)


def pina():
    im = img()
    pal = [c("#6a4a10"), c("#b8861e"), c("#e0b83a"), c("#fff0a0")]
    ovalo(im, 8, 10.4, 4.4, 4.8, pal)
    for y in range(6, 16):
        for x in range(3, 14):
            if im.getpixel((x, y))[3] > 0 and ((x + y) % 3 == 0 or (x - y) % 3 == 0):
                put(im, x, y, mul(im.getpixel((x, y)), 0.72))
    corona = [(8, 1, 8, 5), (6, 2, 7, 5), (10, 2, 9, 5), (4, 3, 6, 5), (12, 3, 10, 5)]
    for (x0, y0, x1, y1) in corona:
        line(im, x0, y0, x1, y1, HOJA[2])
    put(im, 8, 1, HOJA[3])
    return contorno(im, c("#3a2508"))


def menta():
    im = img()
    pal = [c("#1f5a2a"), c("#2f8a3e"), c("#4fbf5e"), c("#a6f0b0")]
    for y in range(4, 15):
        put(im, 8 + (1 if y > 11 else 0), y, c("#2a5a1a"))
    for (cx, cy, inc) in ((5.2, 11.5, -0.6), (11.2, 10.5, 0.6), (5.5, 7.6, -0.5), (10.6, 6.8, 0.5), (8.2, 3.5, 0)):
        ovalo(im, cx, cy, 2.6, 1.6, pal, inclinado=inc)
    for (x, y) in ((5, 11), (6, 11), (11, 10), (10, 10), (6, 7), (10, 7)):
        put(im, x, y, pal[0])
    return contorno(im, c("#0e2a12"))


def granos_cafe(pal):
    im = img()
    for (cx, cy, inc) in ((5.5, 6.5, 0.5), (10.5, 7, -0.4), (8, 11.5, 0.2)):
        ovalo(im, cx, cy, 2.3, 3.1, pal, inclinado=inc)
        # la raya del grano
        for k in range(-2, 3):
            put(im, round(cx + k * math.sin(inc) * 0.8), round(cy + k * math.cos(inc)), pal[0])
    return contorno(im, mul(pal[0], 0.6))


def chile():
    im = img()
    pal = [c("#6a0a0a"), c("#b01818"), c("#e03a2a"), c("#ff9a8a")]
    pts = 9
    for i in range(pts):
        t = i / (pts - 1)
        x = 5 + t * 6 + math.sin(t * 3.1) * 1.2
        y = 4.2 + t * 9
        bola(im, x, y, 2.1 - t * 1.2, pal)
    for (x, y) in ((4, 3), (5, 3), (4, 2), (3, 2), (5, 2), (6, 2)):
        put(im, x, y, HOJA[1] if y == 3 else HOJA[2])
    put(im, 2, 1, HOJA[0])
    return contorno(im, c("#300606"))


def malta():
    im = img()
    pal = [c("#7a5a14"), c("#b8901e"), c("#e0c04a"), c("#fff0a0")]
    r = random.Random(7)
    for i in range(26):
        x = 8 + (r.random() - 0.5) * (11 - i * 0.22)
        y = 13 - r.random() * (6 - abs(x - 8) * 0.6)
        ovalo(im, x, y, 1.3, 0.8, pal, inclinado=r.random() - 0.5)
    return contorno(im, c("#3a2808"))


def levadura():
    im = img()
    vidrio = c("#cfe6ee")
    rect(im, 4, 5, 11, 14, alfa(vidrio, 150))
    rect(im, 5, 8, 10, 13, c("#d8c08a"))
    rect(im, 5, 8, 10, 8, c("#efe0b0"))
    for (x, y) in ((6, 10), (8, 11), (9, 9), (7, 12)):
        put(im, x, y, c("#b89a60"))
    rect(im, 4, 3, 11, 4, c("#7a4a22"))
    rect(im, 4, 3, 11, 3, c("#9a6a3a"))
    line(im, 5, 6, 5, 13, c("#ffffff", 200))
    return contorno(im, c("#2a2a30"))


def sal():
    im = img()
    madera = [c("#4a2a12"), c("#7a4a22"), c("#a06a3a")]
    for y in range(10, 14):
        w = 6 - (y - 10)
        rect(im, 8 - w, y, 7 + w, y, madera[1] if y > 10 else madera[2])
    rect(im, 3, 10, 12, 10, madera[2])
    r = random.Random(3)
    for y in range(4, 10):
        w = (y - 3) * 0.9
        for x in range(int(8 - w), int(8 + w) + 1):
            put(im, x, y, c("#f4f4f8") if r.random() > 0.3 else c("#d8dce8"))
    for (x, y) in ((7, 5), (9, 7), (6, 8)):
        put(im, x, y, c("#ffffff"))
    return contorno(im, c("#3a2a2a"))


def hielo():
    im = img()
    for (x0, y0, s) in ((2, 6, 6), (8, 3, 6)):
        rect(im, x0, y0, x0 + s, y0 + s, c("#a8d8f0", 215))
        rect(im, x0, y0, x0 + s, y0, c("#e8f8ff", 235))
        rect(im, x0, y0, x0, y0 + s, c("#d0f0ff", 230))
        rect(im, x0 + s, y0 + 1, x0 + s, y0 + s, c("#7ab0d0", 230))
        rect(im, x0 + 1, y0 + s, x0 + s, y0 + s, c("#7ab0d0", 230))
        put(im, x0 + 2, y0 + 2, c("#ffffff"))
        put(im, x0 + 3, y0 + 2, c("#ffffff"))
    return contorno(im, c("#3a5a70"))


def sarmiento(cinta):
    im = img()
    for i in range(10):
        x, y = 3 + i, 13 - i
        put(im, x, y, c("#6a4422"))
        put(im, x, y - 1, c("#8a5a2e"))
    for (x, y) in ((6, 8), (9, 5), (11, 3)):
        put(im, x, y - 1, HOJA[2])
        put(im, x + 1, y - 1, HOJA[1])
    rect(im, 3, 11, 5, 12, cinta)
    put(im, 2, 13, cinta)
    return contorno(im, c("#2a1a0c"))


def semillitas(pal, n=5, hoja=None, extra=None):
    im = img()
    r = random.Random(sum(pal[1][:3]))
    pos = [(5, 7), (9, 6), (7, 11), (11, 10), (4, 12), (10, 13)][:n]
    for (x, y) in pos:
        ovalo(im, x, y, 1.6, 1.1, pal, inclinado=r.random() - 0.5)
    if hoja:
        for (x, y) in ((11, 2), (12, 2), (12, 3), (13, 3), (11, 3)):
            put(im, x, y, hoja)
    if extra:
        bola(im, 12.5, 3.5, 2, extra)
    return contorno(im, mul(pal[0], 0.6))


def hijuelo():
    im = img()
    pal = [c("#2a4f4a"), c("#3f7a6c"), c("#62a08e"), c("#a6d6c4")]
    for (x1, y1) in ((4, 4), (8, 2), (12, 4), (3, 8), (13, 8)):
        line(im, 8, 10, x1, y1, pal[2])
        line(im, 8, 11, x1 + (1 if x1 < 8 else -1 if x1 > 8 else 0), y1 + 1, pal[1])
    for (x0, x1) in ((7, 5), (8, 8), (9, 11)):
        line(im, x0, 12, x1, 15, c("#8a6a4a"))
    return contorno(im, c("#14302a"))


def corona_pina():
    im = img()
    for (x0, y0, x1, y1) in ((8, 1, 8, 11), (5, 3, 7, 11), (11, 3, 9, 11), (3, 5, 6, 11), (13, 5, 10, 11)):
        line(im, x0, y0, x1, y1, HOJA[2])
        line(im, x0 + (1 if x0 < 8 else 0), y0 + 1, x1 + (1 if x1 < 8 else 0), y1, HOJA[1])
    rect(im, 6, 11, 10, 13, c("#c09a3a"))
    rect(im, 6, 11, 10, 11, c("#e0c060"))
    return contorno(im, c("#1a3010"))


def sobre(dibujo):
    im = img()
    rect(im, 3, 2, 12, 14, c("#e8dcc0"))
    rect(im, 3, 2, 12, 3, c("#cfc0a0"))
    rect(im, 12, 3, 12, 14, c("#c8b898"))
    line(im, 3, 4, 12, 4, c("#b8a888"))
    dibujo(im)
    return contorno(im, c("#4a3a2a"))


def frasco(liquido):
    """Botellita de mosto: frasco panzón con corcho."""
    im = img()
    vidrio = c("#d8eef4", 170)
    for y in range(6, 15):
        w = 4 if 8 <= y <= 13 else 3
        rect(im, 8 - w, y, 7 + w, y, vidrio)
        if y >= 8:
            rect(im, 8 - w + 1, y, 7 + w - 1, y, liquido)
    rect(im, 6, 3, 9, 5, vidrio)
    rect(im, 6, 2, 9, 3, c("#a0703a"))
    rect(im, 6, 2, 9, 2, c("#c08a4a"))
    rect(im, 5, 8, 10, 8, mix(liquido, c("#ffffff"), 0.35))
    line(im, 5, 9, 5, 12, c("#ffffff", 190))
    return contorno(im, c("#2a2a30"))


def rustica(liquido):
    """Botellita de fermento: botella alta con trapo atado y etiqueta."""
    im = img()
    vidrio = mix(c("#5a4020"), liquido, 0.45)
    rect(im, 5, 6, 10, 14, vidrio)
    rect(im, 6, 4, 9, 5, vidrio)
    rect(im, 7, 2, 8, 3, vidrio)
    rect(im, 6, 0, 9, 2, c("#d8c8a0"))
    put(im, 9, 3, c("#a89870"))
    rect(im, 5, 9, 10, 11, c("#efe2c0"))
    put(im, 7, 10, c("#7a4a22"))
    put(im, 8, 10, c("#7a4a22"))
    line(im, 6, 6, 6, 13, mix(vidrio, c("#ffffff"), 0.4))
    return contorno(im, c("#20160c"))


def soda(liquido, etiqueta):
    """Botellita de refresco: botella con cintura y corcholata."""
    im = img()
    vidrio = c("#e0f2f8", 175)
    perfil = {3: 1, 4: 1, 5: 2, 6: 2, 7: 3, 8: 3, 9: 2, 10: 3, 11: 3, 12: 3, 13: 3, 14: 3}
    for y, w in perfil.items():
        rect(im, 8 - w, y, 7 + w, y, vidrio)
        if y >= 6:
            rect(im, 8 - w + (1 if w > 1 else 0), y, 7 + w - (1 if w > 1 else 0), y, liquido)
    rect(im, 6, 1, 9, 2, c("#b8bcc8"))
    rect(im, 6, 1, 9, 1, c("#e0e4ee"))
    rect(im, 5, 11, 10, 12, etiqueta)
    line(im, 6, 7, 6, 13, c("#ffffff", 180))
    return contorno(im, c("#26262e"))


def recetario():
    im = img()
    rect(im, 3, 2, 13, 14, c("#6a1420"))
    rect(im, 3, 2, 4, 14, c("#4a0c14"))
    rect(im, 13, 3, 13, 14, c("#e8e0d0"))
    rect(im, 5, 3, 12, 3, c("#d4a83a"))
    rect(im, 5, 13, 12, 13, c("#d4a83a"))
    # copa de cóctel dorada
    for i, w in enumerate((3, 2, 1, 0)):
        rect(im, 9 - w, 5 + i, 9 + w, 5 + i, c("#f0c850") if i < 3 else c("#d4a83a"))
    rect(im, 9, 9, 9, 10, c("#d4a83a"))
    rect(im, 7, 11, 11, 11, c("#f0c850"))
    put(im, 11, 5, c("#7ad860"))
    return contorno(im, c("#1e0a0e"))


def generar(licores):
    guardar(uvas(MORADO, c("#1a0620")), "item/uva_roja.png")
    guardar(uvas(VERDE_UVA, c("#263308")), "item/uva_blanca.png")
    guardar(lupulo(), "item/lupulo.png")
    guardar(pina_agave([c("#2a4f4a"), c("#3f7a6c"), c("#62a08e"), c("#a6d6c4")]), "item/pina_agave.png")
    guardar(pina_agave([c("#5a2e10"), c("#8a4a1a"), c("#b8722e"), c("#e8b070")]), "item/agave_cocido.png")
    guardar(pina_agave([c("#3a1e0e"), c("#5e3214"), c("#86501f"), c("#b47a40")], marcas=c("#2a2a2a")), "item/agave_ahumado.png")
    guardar(fruta_redonda([c("#2d5a14"), c("#4a8a22"), c("#76b83a"), c("#c8f08a")], c("#14300a"), r=4.6), "item/limon.png")
    guardar(fruta_redonda([c("#8a3a08"), c("#d0661a"), c("#f29a3a"), c("#ffd8a0")], c("#3a1604"), r=5.2), "item/naranja.png")
    guardar(pina(), "item/pina.png")
    guardar(menta(), "item/menta.png")
    guardar(granos_cafe([c("#2a160c"), c("#4e2c18"), c("#7a4a2a"), c("#b07a50")]), "item/granos_cafe.png")
    guardar(chile(), "item/chile.png")
    guardar(malta(), "item/malta.png")
    guardar(levadura(), "item/levadura.png")
    guardar(sal(), "item/sal.png")
    guardar(hielo(), "item/hielo.png")
    guardar(sarmiento(c("#8a3a94")), "item/semillas_uva_roja.png")
    guardar(sarmiento(c("#c8d84a")), "item/semillas_uva_blanca.png")
    guardar(semillitas([c("#3a5a1a"), c("#5a8a2a"), c("#8ab84a"), c("#c8e890")]), "item/semillas_lupulo.png")
    guardar(hijuelo(), "item/hijuelo_agave.png")
    guardar(semillitas([c("#8a7a50"), c("#c8b88a"), c("#e8dcb8"), c("#fff8e8")], 3, hoja=HOJA[2]), "item/semilla_limonero.png")
    guardar(semillitas([c("#8a7a50"), c("#c8b88a"), c("#e8dcb8"), c("#fff8e8")], 3,
                       extra=[c("#8a3a08"), c("#d0661a"), c("#f29a3a"), c("#ffd8a0")]), "item/semilla_naranjo.png")
    guardar(granos_cafe([c("#4a5a2a"), c("#7a8a4a"), c("#a8b878"), c("#d8e0b0")]), "item/semillas_cafe.png")
    guardar(corona_pina(), "item/corona_pina.png")

    def dib_menta(im):
        for (cx, cy, inc) in ((6.5, 9, -0.5), (9.5, 8, 0.5)):
            ovalo(im, cx, cy, 2.2, 1.4, [c("#1f5a2a"), c("#2f8a3e"), c("#4fbf5e"), c("#a6f0b0")], inclinado=inc)
        line(im, 8, 12, 8, 7, c("#2a5a1a"))

    def dib_chile(im):
        for i in range(6):
            t = i / 5
            bola(im, 6 + t * 4, 6 + t * 6, 1.6 - t * 0.8, [c("#6a0a0a"), c("#b01818"), c("#e03a2a"), c("#ff9a8a")])
        put(im, 5, 5, HOJA[2])

    guardar(sobre(dib_menta), "item/semillas_menta.png")
    guardar(sobre(dib_chile), "item/semillas_chile.png")
    guardar(recetario(), "item/recetario.png")
    etiquetas = {"refresco_cola": c("#d02020"), "refresco_limon": c("#4ab83a"), "tonica": c("#e8e8f0"), "soda": c("#3a8ad0"),
                 "jarabe": c("#e0c060"), "granadina": c("#8a1020"), "crema_dulce": c("#f0e0c0")}
    for l in licores:
        col = (int(l["color"][1:3], 16), int(l["color"][3:5], 16), int(l["color"][5:7], 16), 255)
        if l["tipo"] == "MOSTO":
            guardar(frasco(col), f"item/{l['item']}.png")
        elif l["tipo"] == "FERMENTO":
            guardar(rustica(col), f"item/{l['item']}.png")
        elif l["tipo"] == "MEZCLADOR":
            guardar(soda(col, etiquetas.get(l["id"], c("#e0e0e0"))), f"item/{l['item']}.png")
