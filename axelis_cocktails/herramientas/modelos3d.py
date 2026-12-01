"""Modelos 3D (JSON con cubos) de las botellas, copas, bebidas servidas y la coctelera, con sus texturas.

Las botellas son cajas apiladas (cuerpo, hombro, cuello y tapa) centradas en (8, 8); cada una tiene su textura de 32x32 con etiqueta
propia (marcas inventadas). Las copas son de vidrio translúcido; las bebidas son la copa con el líquido de su color y su adorno.
"""
import json
import os
import random

from px import ASSETS, alfa, argb, c, guardar, img, line, mix, mul, put, rect, texto, bola, ovalo

M = "axelis_cocktails"

# ---------------------------------------------------------------------------------------------------------------- utilidades


def caja(frm, to, caras, rot=None, sombra=True):
    e = {"from": [round(v, 3) for v in frm], "to": [round(v, 3) for v in to], "faces": caras}
    if rot:
        e["rotation"] = rot
    if not sombra:
        e["shade"] = False
    return e


def caras(tex, uv_lado, uv_arriba=None, uv_abajo=None, sin=()):
    d = {}
    for f in ("north", "south", "east", "west"):
        if f not in sin:
            d[f] = {"texture": tex, "uv": uv_lado}
    if uv_arriba and "up" not in sin:
        d["up"] = {"texture": tex, "uv": uv_arriba}
    if (uv_abajo or uv_arriba) and "down" not in sin:
        d["down"] = {"texture": tex, "uv": uv_abajo or uv_arriba}
    return d


def guardar_modelo(rel, m):
    p = os.path.join(ASSETS, "models", rel + ".json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as fh:
        json.dump(m, fh, indent=1)


def display(alto):
    """Cómo se ve en la mano, en el inventario, en el suelo y puesto (fixed = tamaño real, de pie)."""
    k = 12.0 / max(8.0, alto)
    return {
        "gui": {"rotation": [22, -30, 0], "translation": [0, (alto * k - 16) / 2 * 0.0 - 1.2, 0], "scale": [k * 0.86] * 3},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.45] * 3},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
        "thirdperson_righthand": {"rotation": [80, 0, 0], "translation": [0, 3.5, -1.5], "scale": [0.55] * 3},
        "thirdperson_lefthand": {"rotation": [80, 0, 0], "translation": [0, 3.5, -1.5], "scale": [0.55] * 3},
        "firstperson_righthand": {"rotation": [0, -15, 8], "translation": [1.5, 2, 0], "scale": [0.65] * 3},
        "firstperson_lefthand": {"rotation": [0, 15, -8], "translation": [1.5, 2, 0], "scale": [0.65] * 3},
        "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [0.8] * 3},
    }


# ---------------------------------------------------------------------------------------------------------------- botellas

# perfiles: (y0, y1, medio ancho, parte) — parte: cuerpo, hombro, cuello, tapa, base
FORMAS = {
    "bordelesa": [(0, 8, 2.5, "cuerpo"), (8, 9, 2.0, "hombro"), (9, 12, 1.0, "cuello"), (12, 14, 1.2, "tapa")],
    "borgona": [(0, 7, 2.75, "cuerpo"), (7, 8.5, 2.25, "hombro"), (8.5, 9.5, 1.6, "hombro"), (9.5, 12.5, 1.0, "cuello"), (12.5, 14, 1.2, "tapa")],
    "alta": [(0, 9, 2.0, "cuerpo"), (9, 10, 1.5, "hombro"), (10, 13, 0.9, "cuello"), (13, 14.5, 1.1, "tapa")],
    "champanera": [(0, 7.5, 2.75, "cuerpo"), (7.5, 9, 2.1, "hombro"), (9, 10.5, 1.25, "cuello"), (10.5, 13, 1.5, "tapa"),
                   (13, 14, 1.1, "corcho")],
    "sidrera": [(0, 7, 2.5, "cuerpo"), (7, 8.5, 1.75, "hombro"), (8.5, 11.5, 1.1, "cuello"), (11.5, 13, 1.1, "corcho")],
    "cervecera": [(0, 6, 2.0, "cuerpo"), (6, 7.5, 1.5, "hombro"), (7.5, 10, 1.0, "cuello"), (10, 10.75, 1.2, "tapa")],
    "panzona": [(0, 5.5, 3.25, "cuerpo"), (5.5, 7, 2.25, "hombro"), (7, 10, 1.0, "cuello"), (10, 11.5, 1.25, "corcho")],
    "cuadrada_alta": [(0, 9, 2.5, "cuerpo"), (9, 9.75, 2.0, "hombro"), (9.75, 11.5, 1.0, "cuello"), (11.5, 12.75, 1.25, "tapa")],
    "redonda": [(0, 7, 2.75, "cuerpo"), (7, 8.25, 2.0, "hombro"), (8.25, 10.5, 1.0, "cuello"), (10.5, 12, 1.35, "tapa")],
    "agave": [(0, 2, 3.0, "base"), (2, 7, 2.5, "cuerpo"), (7, 9, 1.75, "hombro"), (9, 11.5, 1.0, "cuello"), (11.5, 13.5, 1.5, "corcho")],
    "barro": [(0, 6.5, 3.0, "cuerpo"), (6.5, 8, 2.25, "hombro"), (8, 10, 1.25, "cuello"), (10, 11, 1.25, "corcho")],
    "esmerilada": [(0, 10, 2.0, "cuerpo"), (10, 11, 1.5, "hombro"), (11, 12.5, 1.0, "cuello"), (12.5, 13.5, 1.2, "tapa")],
    "facetada": [(0, 8, 2.5, "cuerpo"), (8, 9, 2.0, "hombro"), (9, 11, 1.0, "cuello"), (11, 12.5, 1.4, "tapa")],
    "facetada_verde": [(0, 8, 2.5, "cuerpo"), (8, 9, 2.0, "hombro"), (9, 11, 1.0, "cuello"), (11, 12.5, 1.4, "tapa")],
    "cuadrada": [(0, 7.5, 2.75, "cuerpo"), (7.5, 8.5, 2.25, "hombro"), (8.5, 10.5, 1.1, "cuello"), (10.5, 11.75, 1.3, "tapa")],
    "redonda_oscura": [(0, 7, 2.5, "cuerpo"), (7, 8, 1.75, "hombro"), (8, 10.5, 1.0, "cuello"), (10.5, 11.5, 1.2, "tapa")],
    "cuadrada_baja": [(0, 5.5, 3.0, "cuerpo"), (5.5, 6.5, 2.25, "hombro"), (6.5, 8.5, 1.1, "cuello"), (8.5, 10, 1.4, "tapa")],
    "estrecha": [(0, 10.5, 1.75, "cuerpo"), (10.5, 11.5, 1.25, "hombro"), (11.5, 13.5, 0.8, "cuello"), (13.5, 14.5, 1.0, "tapa")],
}

# cómo se ve cada botella: vidrio, etiqueta (fondo, tinta, adorno), tapa y el texto de la marca (inventada)
ESTILO = {
    "vino_tinto": dict(vidrio="#1f3a24", etiqueta="#efe4c8", tinta="#6a1428", tapa="#6a1428", marca="VA", dibujo="uva"),
    "vino_blanco": dict(vidrio="#8aa860", etiqueta="#f4ecd4", tinta="#8a6a1a", tapa="#d4a83a", marca="VA", dibujo="uva_b"),
    "vino_rosado": dict(vidrio="#e8d8d8", etiqueta="#ffffff", tinta="#c84a6a", tapa="#e8a0b0", marca="VR", dibujo="flor"),
    "espumoso": dict(vidrio="#143020", etiqueta="#141414", tinta="#e8c050", tapa="#e8c050", marca="BR", dibujo="burbujas"),
    "sidra": dict(vidrio="#3a6a2a", etiqueta="#f0e8c8", tinta="#3a7a2a", tapa="#b88a4a", marca="SI", dibujo="manzana"),
    "cerveza": dict(vidrio="#6a3a10", etiqueta="#f0c840", tinta="#3a2008", tapa="#e8c040", marca="LD", dibujo="lupulo"),
    "brandy": dict(vidrio="#e8d0b0", etiqueta="#3a0c10", tinta="#e8c050", tapa="#7a4a22", marca="SO", dibujo="escudo"),
    "ron_blanco": dict(vidrio="#e8f0f0", etiqueta="#ffffff", tinta="#2a8a3a", tapa="#c82020", marca="CA", dibujo="palma"),
    "ron_anejo": dict(vidrio="#4a2410", etiqueta="#e0cc9a", tinta="#2a1a0a", tapa="#a01818", marca="PP", dibujo="calavera"),
    "tequila_blanco": dict(vidrio="#e8f4f4", etiqueta="#1e4a8a", tinta="#f0d040", tapa="#b88a4a", marca="SA", dibujo="sol"),
    "tequila_reposado": dict(vidrio="#f0e0c0", etiqueta="#c85a18", tinta="#fff0c0", tapa="#8a5a2a", marca="SA", dibujo="sol"),
    "mezcal": dict(vidrio="#a85a30", etiqueta="#efe2c0", tinta="#3a1a10", tapa="#8a6a3a", marca="AN", dibujo="calavera", barro=True),
    "vodka": dict(vidrio="#e8eef4", etiqueta="#2a5aa8", tinta="#ffffff", tapa="#c8ccd8", marca="ES", dibujo="copo"),
    "ginebra": dict(vidrio="#5a8ac8", etiqueta="#ffffff", tinta="#1e3a7a", tapa="#c8ccd8", marca="ER", dibujo="bayas"),
    "whisky": dict(vidrio="#c88a4a", etiqueta="#141414", tinta="#f0f0f0", tapa="#141414", marca="RN", dibujo="roble"),
    "licor_cafe": dict(vidrio="#2a1a10", etiqueta="#b81a1a", tinta="#f0e0c0", tapa="#141414", marca="GN", dibujo="grano"),
    "licor_naranja": dict(vidrio="#f0a030", etiqueta="#ffffff", tinta="#d0661a", tapa="#d0661a", marca="TN", dibujo="naranja"),
    "licor_dorado": dict(vidrio="#e8b020", etiqueta="#fff0c0", tinta="#8a5a10", tapa="#d4a83a", marca="DO", dibujo="estrella"),
    "absenta": dict(vidrio="#3a8a3a", etiqueta="#e8f0d0", tinta="#1a4a1a", tapa="#c8ccd8", marca="HV", dibujo="hada"),
}


def dibujo_etiqueta(im, x, y, cual, tinta):
    """Un dibujo de 5x5 en la etiqueta."""
    pat = {
        "uva": ["01010", "10101", "01010", "00100", "00000"], "uva_b": ["01010", "10101", "01010", "00100", "00000"],
        "flor": ["01010", "11111", "01110", "11111", "01010"], "burbujas": ["10010", "00101", "01000", "00010", "10100"],
        "manzana": ["00100", "01110", "11111", "11111", "01110"], "lupulo": ["00100", "01110", "11111", "01110", "00100"],
        "escudo": ["11111", "10101", "11111", "01110", "00100"], "palma": ["10101", "01110", "00100", "00100", "01110"],
        "calavera": ["01110", "10101", "11111", "01010", "00000"], "sol": ["10101", "01110", "11111", "01110", "10101"],
        "copo": ["10101", "01110", "11011", "01110", "10101"], "bayas": ["01010", "11011", "01010", "00100", "01110"],
        "roble": ["01110", "11111", "11111", "00100", "00100"], "grano": ["01110", "11011", "10101", "11011", "01110"],
        "naranja": ["00100", "01110", "11111", "01110", "00000"], "estrella": ["00100", "11111", "01110", "01010", "10001"],
        "hada": ["10001", "11011", "00100", "01110", "00100"],
    }.get(cual, ["00000"] * 5)
    for j, f in enumerate(pat):
        for i, v in enumerate(f):
            if v == "1":
                put(im, x + i, y + j, tinta)


def textura_botella(lid, color_liquido):
    e = ESTILO[lid]
    im = img(32, 32)
    vidrio = c(e["vidrio"])
    liq = argb(int(color_liquido.lstrip("#"), 16) | 0xFF000000)
    barro = e.get("barro", False)
    cuerpo = vidrio if barro else mix(vidrio, liq, 0.55)
    # cuerpo (16x16): vidrio con líquido, brillo a la izquierda, borde oscuro a la derecha, etiqueta al centro
    for y in range(16):
        for x in range(16):
            col = cuerpo
            if not barro:
                if x in (2, 3):
                    col = mix(col, c("#ffffff"), 0.45 if x == 2 else 0.25)
                if x >= 14:
                    col = mul(col, 0.7)
                if y <= 1:
                    col = mix(vidrio, c("#ffffff"), 0.15)
            else:
                r = random.Random(x * 31 + y * 7)
                col = mul(col, 0.92 + r.random() * 0.16)
                if x >= 14:
                    col = mul(col, 0.75)
            put(im, x, y, col)
    et, tinta = c(e["etiqueta"]), c(e["tinta"])
    rect(im, 0, 5, 15, 13, et)
    rect(im, 0, 5, 15, 5, mul(et, 0.85))
    rect(im, 0, 13, 15, 13, mul(et, 0.85))
    rect(im, 0, 6, 15, 6, tinta)
    dibujo_etiqueta(im, 2, 7, e["dibujo"], tinta)
    texto(im, 8, 7, e["marca"][:2], tinta)
    # cuello (16..23, 0..7): vidrio vacío
    for y in range(0, 8):
        for x in range(16, 24):
            col = mix(vidrio, c("#ffffff"), 0.1) if not barro else vidrio
            if x == 17:
                col = mix(col, c("#ffffff"), 0.4)
            if x >= 22:
                col = mul(col, 0.75)
            put(im, x, y, col)
    # tapa / corcho / papel metálico (24..31, 0..7)
    tapa = c(e["tapa"])
    for y in range(0, 8):
        for x in range(24, 32):
            col = tapa
            if x == 25:
                col = mix(col, c("#ffffff"), 0.35)
            if x >= 30:
                col = mul(col, 0.7)
            if y in (2, 5):
                col = mul(col, 0.85)
            put(im, x, y, col)
    # arriba del cuerpo y hombros (16..31, 8..15)
    for y in range(8, 16):
        for x in range(16, 32):
            col = mix(vidrio, liq, 0.3) if not barro else mul(vidrio, 0.95)
            if x < 24 and (x + y) % 5 == 0:
                col = mix(col, c("#ffffff"), 0.2)
            put(im, x, y, col)
    # corcho (zona 0..7, 16..23)
    for y in range(16, 24):
        for x in range(0, 8):
            put(im, x, y, mix(c("#b8864a"), c("#8a5a2a"), ((x * 7 + y * 3) % 5) / 5))
    guardar(im, f"item/botella/{lid}.png")


def modelo_botella(l):
    lid, forma = l["id"], l["forma"]
    textura_botella(lid, l["color"])
    perfil = FORMAS[forma]
    tex = "#t"
    elems = []
    alto = perfil[-1][1]
    alto_cuerpo = max(p[1] for p in perfil if p[3] == "cuerpo")
    for (y0, y1, w, parte) in perfil:
        x0, x1 = 8 - w, 8 + w
        if parte in ("cuerpo", "base"):
            v0 = 8 - (y1 / max(1, alto_cuerpo)) * 8
            v1 = 8 - (y0 / max(1, alto_cuerpo)) * 8
            uv = [0, max(0, v0), 8, min(8, v1)]
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras(tex, uv, [8, 4, 12, 8], [8, 4, 12, 8])))
        elif parte == "hombro":
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras(tex, [12, 4, 16, 5], [8, 4, 12, 8], [8, 4, 12, 8])))
        elif parte == "cuello":
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras(tex, [8, 0, 12, 4], [8, 0, 9, 1])))
        elif parte == "corcho":
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras(tex, [0, 8, 4, 12], [0, 8, 4, 12])))
        else:
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras(tex, [12, 0, 16, 4], [12, 0, 16, 4])))
    # todo sube para quedar parado sobre la mesa (y = 0 es el piso del bloque) y se centra
    m = {"parent": "minecraft:block/block", "textures": {"t": f"{M}:item/botella/{lid}", "particle": f"{M}:item/botella/{lid}"},
         "elements": elems, "display": display(alto)}
    guardar_modelo(f"item/{l['item']}", m)


# ---------------------------------------------------------------------------------------------------------------- copas y bebidas

# perfiles de vidrio: (y0, y1, medio ancho, hueco) — hueco = donde va el líquido (el borde es de vidrio)
COPAS = {
    "copa_vino": [(0, 0.5, 2.5, False), (0.5, 5, 0.5, False), (5, 6, 1.5, False), (6, 10, 2.5, True)],
    "copa_flauta": [(0, 0.5, 2.0, False), (0.5, 4.5, 0.5, False), (4.5, 11, 1.4, True)],
    "copa_coctel": [(0, 0.5, 2.5, False), (0.5, 4.5, 0.5, False), (4.5, 5.5, 1.0, True), (5.5, 6.5, 2.0, True), (6.5, 7.5, 3.0, True),
                    (7.5, 8.5, 3.75, True)],
    "copa_margarita": [(0, 0.5, 2.5, False), (0.5, 4, 0.5, False), (4, 5.5, 1.5, True), (5.5, 6.5, 2.25, True), (6.5, 8.5, 3.5, True)],
    "vaso_corto": [(0, 1, 2.75, False), (1, 5.5, 2.75, True)],
    "vaso_alto": [(0, 1, 2.0, False), (1, 10, 2.0, True)],
    "caballito": [(0, 1, 1.5, False), (1, 5, 1.5, True)],
    "tarro": [(0, 1, 2.5, False), (1, 8.5, 2.5, True)],
    "copa_huracan": [(0, 0.5, 2.25, False), (0.5, 2.5, 0.75, False), (2.5, 4.5, 1.75, True), (4.5, 6.5, 1.25, True), (6.5, 9.5, 2.0, True),
                     (9.5, 11, 2.25, True)],
    "copa_balon": [(0, 0.5, 2.5, False), (0.5, 3.5, 0.5, False), (3.5, 5, 2.5, True), (5, 8, 3.25, True), (8, 9.5, 2.75, True)],
}


def textura_vidrio():
    im = img(16, 16)
    for y in range(16):
        for x in range(16):
            a = 70
            col = c("#dff2fa", a)
            if x in (1, 2):
                col = c("#ffffff", 200 if x == 1 else 140)
            if x == 15 or y == 0:
                col = c("#a8c8d8", 150)
            put(im, x, y, col)
    guardar(im, "item/vaso/vidrio.png")


def textura_liquido(id_, color):
    im = img(16, 16)
    base = argb(int(color.lstrip("#"), 16) | 0xFF000000)
    for y in range(16):
        for x in range(16):
            col = mix(base, mul(base, 0.75), y / 16)
            if x in (1, 2) and y > 1:
                col = mix(col, c("#ffffff"), 0.25)
            if y == 0:
                col = mix(base, c("#ffffff"), 0.3)
            put(im, x, y, alfa(col, 225))
    guardar(im, f"item/liquido/{id_}.png")


def textura_adornos():
    """Atlas de adornos 32x32: limón (0,0), menta (8,0), piña (16,0), cereza (24,0), sal (0,8), aceituna (8,8), naranja (16,8),
    café (24,8), chile (0,16), estrella (8,16), espuma (16,16), hielo (24,16), crema (0,24), coctelera (8,24..31)."""
    im = img(32, 32)
    # limón (rodaja): verde con gajos
    for y in range(8):
        for x in range(8):
            d = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5
            if d < 3.9:
                col = c("#3a8a1a") if d > 3.0 else c("#c8f07a") if (x + y) % 3 else c("#e8ffb0")
                put(im, x, y, col)
    # menta
    for y in range(8):
        for x in range(8, 16):
            if abs((x - 11.5)) + abs(y - 3.5) * 0.7 < 3.5:
                put(im, x, y, c("#3fa84e") if (x + y) % 2 else c("#5fd06e"))
    # piña (gajo)
    rect(im, 16, 0, 23, 7, c("#f0c83a"))
    rect(im, 16, 0, 23, 1, c("#c8a020"))
    # cereza
    rect(im, 24, 0, 31, 7, c("#c01020"))
    rect(im, 25, 1, 26, 2, c("#ff7080"))
    # sal (borde)
    rect(im, 0, 8, 7, 15, c("#f4f4f8"))
    for (x, y) in ((1, 9), (4, 11), (6, 14), (2, 13)):
        put(im, x, y, c("#d0d4e0"))
    # aceituna
    rect(im, 8, 8, 15, 15, c("#7a8a2a"))
    rect(im, 11, 11, 12, 12, c("#c82020"))
    # naranja (rodaja)
    for y in range(8, 16):
        for x in range(16, 24):
            d = ((x - 19.5) ** 2 + (y - 11.5) ** 2) ** 0.5
            if d < 3.9:
                put(im, x, y, c("#e07a10") if d > 3.0 else c("#ffb84a") if (x + y) % 3 else c("#ffd890"))
    # café
    rect(im, 24, 8, 31, 15, c("#4e2c18"))
    rect(im, 27, 8, 28, 15, c("#2a160c"))
    # chile
    rect(im, 0, 16, 7, 23, c("#c01818"))
    rect(im, 0, 16, 7, 17, c("#3a8a1a"))
    # estrella dorada (brilla)
    rect(im, 8, 16, 15, 23, c("#ffd84a"))
    rect(im, 11, 16, 12, 23, c("#fff8c0"))
    rect(im, 8, 19, 15, 20, c("#fff8c0"))
    # espuma
    for y in range(16, 24):
        for x in range(16, 24):
            put(im, x, y, c("#fffaf0") if (x * 3 + y) % 4 else c("#f0e8d8"))
    # hielo
    rect(im, 24, 16, 31, 23, c("#c8ecff", 210))
    rect(im, 24, 16, 31, 16, c("#ffffff", 230))
    rect(im, 24, 16, 24, 23, c("#ffffff", 220))
    # crema
    for y in range(24, 32):
        for x in range(0, 8):
            put(im, x, y, c("#fff4e0") if (x + y) % 3 else c("#f0e0c0"))
    # sombrilla (para la piña colada): rojo y blanco
    for y in range(24, 32):
        for x in range(16, 24):
            put(im, x, y, c("#e02a3a") if ((x - 16) // 2) % 2 == 0 else c("#ffffff"))
    guardar(im, "item/vaso/adornos.png")


UV_ADORNO = {"limon": [0, 0, 4, 4], "menta": [4, 0, 8, 4], "pina": [8, 0, 12, 4], "cereza": [12, 0, 16, 4], "sal": [0, 4, 4, 8],
             "aceituna": [4, 4, 8, 8], "naranja": [8, 4, 12, 8], "cafe": [12, 4, 16, 8], "chile": [0, 8, 4, 12], "estrella": [4, 8, 8, 12],
             "espuma": [8, 8, 12, 12], "hielo": [12, 8, 16, 12], "crema": [0, 12, 4, 16], "sombrilla": [8, 12, 12, 16]}


def elementos_copa(vaso, con_liquido, cubos_hielo=False):
    perfil = COPAS[vaso]
    elems = []
    for (y0, y1, w, hueco) in perfil:
        x0, x1 = 8 - w, 8 + w
        if not hueco:
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras("#vidrio", [0, 0, 16, 16], [0, 0, 16, 16])))
        else:
            # paredes de vidrio (4 lados, sin tapa arriba para ver adentro)
            elems.append(caja([x0, y0, x0], [x1, y1, x1], caras("#vidrio", [0, 0, 16, 16], None, [0, 0, 16, 16], sin=("up",))))
    if vaso == "tarro":
        # asa
        elems.append(caja([10.5, 3, 7.5], [12, 7.5, 8.5], caras("#vidrio", [0, 0, 4, 16], [0, 0, 4, 4])))
    return elems


def elementos_liquido(vaso, lleno=0.8):
    perfil = [p for p in COPAS[vaso] if p[3]]
    y_min = perfil[0][0]
    y_max = perfil[-1][1]
    tope = y_min + (y_max - y_min) * lleno
    elems = []
    for (y0, y1, w, _) in perfil:
        if y0 >= tope:
            break
        yt = min(y1, tope)
        x0, x1 = 8 - w + 0.25, 8 + w - 0.25
        elems.append(caja([x0, y0 + 0.01, x0], [x1, yt, x1], caras("#liquido", [0, 0, 16, 16], [0, 0, 16, 16])))
    return elems, tope, perfil


def elementos_adorno(adorno, vaso, tope, perfil):
    """Lo que adorna la bebida: rodaja en el borde, ramita, sombrilla, aceituna con palillo, escarcha de sal..."""
    borde = perfil[-1]
    y_borde, w = borde[1], borde[2]
    e = []

    def cubo(frm, to, uv, rot=None):
        e.append(caja(frm, to, caras("#adornos", uv, uv), rot=rot))

    if adorno in ("limon", "sal_limon", "limon_cereza"):
        cubo([8 + w - 0.5, y_borde - 1.5, 7.25], [8 + w + 0.5, y_borde + 1.5, 10.25], UV_ADORNO["limon"])
    if adorno in ("naranja", "naranja_cereza"):
        cubo([8 + w - 0.5, y_borde - 1.75, 6.75], [8 + w + 0.5, y_borde + 1.75, 10.25], UV_ADORNO["naranja"])
    if adorno in ("sal_limon", "sal_chile"):
        # escarcha en todo el borde
        a, b, g = 8 - w - 0.1, 8 + w + 0.1, 0.6
        cubo([a, y_borde - 0.75, a], [b, y_borde + 0.05, a + g], UV_ADORNO["sal"])
        cubo([a, y_borde - 0.75, b - g], [b, y_borde + 0.05, b], UV_ADORNO["sal"])
        cubo([a, y_borde - 0.75, a + g], [a + g, y_borde + 0.05, b - g], UV_ADORNO["sal"])
        cubo([b - g, y_borde - 0.75, a + g], [b, y_borde + 0.05, b - g], UV_ADORNO["sal"])
    if adorno == "sal_chile":
        cubo([8 + w - 0.5, y_borde - 1, 7.5], [8 + w + 1.5, y_borde + 2.5, 8.5], UV_ADORNO["chile"])
    if adorno == "menta":
        cubo([6.5, tope - 0.5, 6.5], [9.5, tope + 3.5, 9.5], UV_ADORNO["menta"], {"origin": [8, tope, 8], "axis": "y", "angle": 45})
        cubo([8 + w - 0.5, y_borde - 2, 7.2], [8 + w + 0.5, y_borde + 1.2, 10], UV_ADORNO["limon"])
    if adorno in ("pina_cereza",):
        cubo([8 + w - 0.5, y_borde - 2, 6.5], [8 + w + 1, y_borde + 2, 9.5], UV_ADORNO["pina"])
        cubo([7.2, y_borde, 7.2], [8.8, y_borde + 1.6, 8.8], UV_ADORNO["cereza"])
        # sombrilla
        cubo([7.75, y_borde, 7.75], [8.25, y_borde + 4.5, 8.25], [0, 0, 1, 4], {"origin": [8, y_borde, 8], "axis": "z", "angle": -22.5})
        cubo([5.5, y_borde + 4.0, 5.5], [10.5, y_borde + 4.6, 10.5], UV_ADORNO["sombrilla"], {"origin": [8, y_borde, 8], "axis": "z", "angle": -22.5})
    if adorno in ("naranja_cereza", "limon_cereza"):
        cubo([7.2, tope, 7.2], [8.8, tope + 1.6, 8.8], UV_ADORNO["cereza"])
    if adorno == "aceituna":
        cubo([7.85, tope - 2, 7.85], [8.15, y_borde + 2, 8.15], [0, 0, 1, 4], {"origin": [8, tope, 8], "axis": "z", "angle": 22.5})
        cubo([7.1, tope - 0.5, 7.1], [8.9, tope + 1.3, 8.9], UV_ADORNO["aceituna"], {"origin": [8, tope, 8], "axis": "z", "angle": 22.5})
    if adorno == "cafe":
        for (dx, dz) in ((-0.8, 0.4), (0.7, -0.6), (0.2, 0.9)):
            cubo([8 + dx - 0.5, tope, 8 + dz - 0.4], [8 + dx + 0.5, tope + 0.6, 8 + dz + 0.4], UV_ADORNO["cafe"])
    if adorno == "estrella":
        cubo([7, y_borde + 0.5, 7.75], [9, y_borde + 2.5, 8.25], UV_ADORNO["estrella"], {"origin": [8, y_borde + 1.5, 8], "axis": "z", "angle": 45})
        cubo([7, y_borde + 0.5, 7.75], [9, y_borde + 2.5, 8.25], UV_ADORNO["estrella"])
    if adorno == "espuma":
        cubo([8 - w + 0.25, tope, 8 - w + 0.25], [8 + w - 0.25, min(y_borde + 0.6, tope + 1.5), 8 + w - 0.25], UV_ADORNO["espuma"])
    if adorno == "crema":
        cubo([8 - w + 0.25, tope, 8 - w + 0.25], [8 + w - 0.25, tope + 1, 8 + w - 0.25], UV_ADORNO["crema"])
    if adorno == "hielo":
        cubo([6.6, tope - 1.6, 6.6], [8.2, tope + 0.2, 8.2], UV_ADORNO["hielo"], {"origin": [8, tope, 8], "axis": "y", "angle": 22.5})
        cubo([8.0, tope - 1.4, 7.8], [9.5, tope + 0.3, 9.3], UV_ADORNO["hielo"])
    return e


def modelo_vaso(vaso):
    perfil = COPAS[vaso]
    alto = perfil[-1][1]
    m = {"parent": "minecraft:block/block", "render_type": "minecraft:translucent",
         "textures": {"vidrio": f"{M}:item/vaso/vidrio", "particle": f"{M}:item/vaso/vidrio"},
         "elements": elementos_copa(vaso, False), "display": display(alto)}
    guardar_modelo(f"item/{vaso}", m)


def modelo_trago(t):
    textura_liquido(t["id"], t["color"])
    vaso = t["vaso"]
    perfil = COPAS[vaso]
    alto = perfil[-1][1]
    lleno = 0.82 if t["adorno"] not in ("espuma", "crema") else 0.7
    liq, tope, hueco = elementos_liquido(vaso, lleno)
    # orden: lo opaco (adornos) primero, luego el líquido y al final el vidrio, para que se vea bien a través del vidrio en el juego
    elems = elementos_adorno(t["adorno"], vaso, tope, hueco) + liq + elementos_copa(vaso, True)
    m = {"parent": "minecraft:block/block", "render_type": "minecraft:translucent",
         "textures": {"vidrio": f"{M}:item/vaso/vidrio", "liquido": f"{M}:item/liquido/{t['id']}", "adornos": f"{M}:item/vaso/adornos",
                      "particle": f"{M}:item/liquido/{t['id']}"},
         "elements": elems, "display": display(alto + 2)}
    guardar_modelo(f"item/{t['id']}", m)


def modelo_coctelera():
    """La coctelera de tres piezas (acero) con su tapita."""
    im = img(16, 16)
    for y in range(16):
        for x in range(16):
            col = c("#c8ccd6")
            if x in (2, 3):
                col = c("#f4f6fa")
            if x >= 13:
                col = c("#8a8e9a")
            if y in (5, 10):
                col = mul(col, 0.8)
            put(im, x, y, col)
    guardar(im, "item/coctelera.png")
    t = "#t"
    elems = [caja([5.5, 0, 5.5], [10.5, 6, 10.5], caras(t, [0, 6, 16, 16], [0, 0, 16, 16])),
             caja([6, 6, 6], [10, 7, 10], caras(t, [0, 4, 16, 6], [0, 0, 16, 16])),
             caja([6.25, 7, 6.25], [9.75, 9.5, 9.75], caras(t, [0, 0, 16, 5], [0, 0, 16, 16])),
             caja([7, 9.5, 7], [9, 11, 9], caras(t, [0, 0, 16, 4], [0, 0, 16, 16])),
             caja([7.25, 11, 7.25], [8.75, 12, 8.75], caras(t, [0, 10, 16, 14], [0, 0, 16, 16]))]
    m = {"parent": "minecraft:block/block", "textures": {"t": f"{M}:item/coctelera", "particle": f"{M}:item/coctelera"}, "elements": elems,
         "display": display(12)}
    guardar_modelo("item/coctelera", m)


def generar(licores, tragos, vasos):
    textura_vidrio()
    textura_adornos()
    for l in licores:
        if l["tipo"] == "LICOR":
            modelo_botella(l)
    for v in vasos:
        modelo_vaso(v)
    for t in tragos:
        modelo_trago(t)
    modelo_coctelera()
