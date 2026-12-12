#!/usr/bin/env python3
"""Recursos de "Día de playa": texturas, modelos de las piezas de castillo y de las figuras, rayas de la arena, sonidos, idiomas,
recetas, botín e ícono. Todo se dibuja aquí (nada copiado de Minecraft).
Uso: python3 dia_de_playa/herramientas/recursos.py"""
import json
import os
import random
import subprocess

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, '..')
R = os.path.join(RAIZ, 'src', 'main', 'resources')
A = os.path.join(R, 'assets', 'dia_de_playa')
D = os.path.join(R, 'data', 'dia_de_playa')
M = 'dia_de_playa'
KENNEY = os.path.join(RAIZ, '..', 'divine_pacts', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'sounds', 'k')
SR = 44100
FORMAS = ['estrella', 'concha', 'tortuga', 'pez', 'corazon']


def escribir(ruta, obj):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def png(img, *partes):
    ruta = os.path.join(A, 'textures', *partes)
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    img.save(ruta)


# ----------------------------------------------------------------------------------------------------------------- texturas
def grano(base, var, semilla, n=16, motas=None):
    """Arena: un color con granitos claros y oscuros (sin repetir patrones)."""
    rng = np.random.default_rng(semilla)
    b = np.array(base, float)
    ruido = rng.normal(0, 1, (n, n))
    suave = np.array(Image.fromarray(((ruido - ruido.min()) / np.ptp(ruido) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.8)),
                     float) / 255 - 0.5
    px = b[None, None, :] + (ruido[..., None] * 0.55 + suave[..., None] * 1.4) * np.array(var, float)[None, None, :]
    if motas:
        for col, prob in motas:
            m = rng.random((n, n)) < prob
            px[m] = np.array(col, float)
    px = np.clip(px, 0, 255).astype(np.uint8)
    a = np.full((n, n, 1), 255, np.uint8)
    return Image.fromarray(np.concatenate([px, a], axis=2), 'RGBA')


ARENA = (214, 200, 154)
MOJADA = (158, 138, 98)
ROJA = (190, 104, 48)
ROJA_MOJADA = (128, 66, 30)
CASTILLO = (196, 177, 130)


def texturas():
    # arena mojada: más oscura, con brillitos de agua
    png(grano(MOJADA, (10, 9, 7), 11, motas=[((176, 158, 118), 0.06), ((120, 104, 72), 0.07), ((190, 186, 170), 0.015)]), 'block',
        'arena_mojada.png')
    png(grano(ROJA_MOJADA, (9, 6, 4), 12, motas=[((150, 84, 44), 0.06), ((98, 48, 22), 0.07), ((186, 150, 128), 0.015)]), 'block',
        'arena_roja_mojada.png')
    # castillo: arena apretada, con las marcas de la cubeta (rayas horizontales suaves)
    lado = grano(CASTILLO, (7, 6, 5), 21, motas=[((170, 150, 106), 0.06), ((214, 198, 156), 0.05)])
    d = ImageDraw.Draw(lado)
    for y in (3, 8, 13):
        for x in range(16):
            r, g, b, _ = lado.getpixel((x, y))
            d.point((x, y), (max(0, r - 16), max(0, g - 15), max(0, b - 12), 255))
    png(lado, 'block', 'castillo_lado.png')
    ventana = lado.copy()
    d = ImageDraw.Draw(ventana)
    # ventana con arco (oscura por dentro y con borde claro)
    d.rectangle([6, 5, 9, 10], fill=(58, 46, 34, 255))
    d.rectangle([7, 4, 8, 4], fill=(58, 46, 34, 255))
    for x, y in ((5, 5), (5, 6), (5, 7), (5, 8), (5, 9), (5, 10), (10, 5), (10, 6), (10, 7), (10, 8), (10, 9), (10, 10), (6, 4), (9, 4),
                 (7, 3), (8, 3)):
        d.point((x, y), (222, 207, 166, 255))
    png(ventana, 'block', 'castillo_ventana.png')
    arriba = grano((204, 186, 140), (6, 5, 4), 22, motas=[((176, 156, 112), 0.08), ((222, 206, 164), 0.06)])
    png(arriba, 'block', 'castillo_arriba.png')
    # banderita: tela roja con franja blanca (arriba) y palito de madera (abajo)
    ban = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(ban)
    d.rectangle([0, 0, 15, 6], fill=(206, 44, 48, 255))
    d.rectangle([0, 2, 15, 3], fill=(246, 240, 230, 255))
    d.line([(0, 6), (15, 6)], fill=(160, 30, 36, 255))
    d.rectangle([0, 9, 15, 15], fill=(150, 108, 64, 255))
    for x in range(0, 16, 3):
        d.point((x, 11), (122, 86, 48, 255))
    png(ban, 'block', 'bandera.png')
    # conchitas para adornar: cuatro colores (rosa, blanco, durazno, lila), cada uno un cuadro lleno (sin partes transparentes, que se
    # veían negras) con sus rayitas; la forma de abanico la dan los cubitos del modelo
    con = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    d = ImageDraw.Draw(con)
    for (ox, oy, c1, c2, c3) in ((0, 0, (246, 190, 196), (222, 140, 152), (255, 226, 228)), (8, 0, (248, 240, 228), (214, 198, 176), (255, 252, 246)),
                                 (0, 8, (248, 210, 168), (222, 162, 112), (255, 236, 208)), (8, 8, (232, 186, 214), (198, 132, 172), (250, 222, 238))):
        d.rectangle([ox, oy, ox + 7, oy + 7], fill=c1 + (255,))
        for x in (ox + 1, ox + 3, ox + 5):
            d.line([(x, oy), (x, oy + 7)], fill=c2 + (255,))
        d.line([(ox, oy), (ox + 7, oy)], fill=c3 + (255,))
    png(con, 'block', 'conchas_deco.png')
    # rayas en la arena: el centro hundido (sombra) y los bordes un poco más claros (la arena que se hizo a un lado)
    for nombre, base in (('arena', ARENA), ('mojada', MOJADA), ('roja', ROJA), ('roja_mojada', ROJA_MOJADA)):
        b = np.array(base, float)
        rng = np.random.default_rng(len(nombre))
        perfil = [1.10, 1.08, 1.0, 0.86, 0.74, 0.66, 0.62, 0.60, 0.60, 0.62, 0.66, 0.74, 0.86, 1.0, 1.08, 1.10]
        px = np.zeros((16, 16, 4), np.uint8)
        for v in range(16):
            for u in range(16):
                f = perfil[v] * (1 + rng.normal(0, 0.025))
                c = np.clip(b * f, 0, 255)
                px[v, u, :3] = c
                px[v, u, 3] = 255
        png(Image.fromarray(px, 'RGBA'), 'block', f'surco_{nombre}.png')
    objetos()


def cubeta(d, agua=False, arena=False):
    rojo, rojo_osc, amarillo = (222, 52, 46, 255), (160, 32, 30, 255), (250, 206, 52, 255)
    # asa
    d.arc([3, 0, 12, 9], 180, 360, fill=amarillo, width=1)
    # cuerpo (se angosta abajo)
    d.polygon([(2, 5), (13, 5), (11, 14), (4, 14)], fill=rojo)
    d.line([(2, 5), (4, 14)], fill=rojo_osc)
    d.line([(13, 5), (11, 14)], fill=rojo_osc)
    d.line([(4, 14), (11, 14)], fill=rojo_osc)
    d.line([(3, 8), (12, 8)], fill=(240, 120, 100, 255))
    d.line([(2, 5), (13, 5)], fill=(255, 140, 120, 255))
    d.point([(6, 11), (9, 10)], fill=(250, 230, 120, 255))
    if agua:
        d.line([(3, 6), (12, 6)], fill=(70, 140, 230, 255))
        d.line([(4, 5), (11, 5)], fill=(150, 200, 255, 255))
    if arena:
        d.polygon([(3, 5), (5, 2), (8, 1), (11, 2), (12, 5)], fill=(176, 156, 112, 255))
        d.point([(6, 3), (9, 2), (10, 4)], fill=(140, 122, 86, 255))


def figura_mascara(forma, n=64):
    """La silueta de cada molde (vista desde arriba), con el frente hacia el norte."""
    im = Image.new('L', (n, n), 0)
    d = ImageDraw.Draw(im)
    c = n / 2
    s = n / 16
    if forma == 'estrella':
        import math
        pts = []
        for i in range(10):
            ang = -math.pi / 2 + i * math.pi / 5
            r = (7.2 if i % 2 == 0 else 3.0) * s
            pts.append((c + r * math.cos(ang), c + r * math.sin(ang) + 0.3 * s))
        d.polygon(pts, fill=255)
    elif forma == 'concha':
        d.pieslice([c - 7 * s, c - 6 * s, c + 7 * s, c + 8 * s], 180, 360, fill=255)
        d.rectangle([c - 7 * s, c + 1 * s - 1, c + 7 * s, c + 1.5 * s], fill=255)
        d.polygon([(c - 2.5 * s, c + 1 * s), (c + 2.5 * s, c + 1 * s), (c + 1.5 * s, c + 4.5 * s), (c - 1.5 * s, c + 4.5 * s)], fill=255)
        d.rectangle([c - 3.5 * s, c + 3.5 * s, c + 3.5 * s, c + 5 * s], fill=255)
    elif forma == 'tortuga':
        d.ellipse([c - 4.5 * s, c - 4.5 * s, c + 4.5 * s, c + 5.5 * s], fill=255)
        d.ellipse([c - 1.6 * s, c - 7.4 * s, c + 1.6 * s, c - 4 * s], fill=255)
        for (fx, fy) in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            x0, y0 = c + fx * 4.2 * s, c + fy * 3.4 * s
            d.ellipse([x0 - 2.2 * s, y0 - 1.3 * s, x0 + 2.2 * s, y0 + 1.3 * s], fill=255)
        d.polygon([(c - 0.8 * s, c + 5 * s), (c + 0.8 * s, c + 5 * s), (c, c + 7 * s)], fill=255)
    elif forma == 'pez':
        d.ellipse([c - 3.3 * s, c - 6.5 * s, c + 3.3 * s, c + 3.5 * s], fill=255)
        d.polygon([(c, c + 2.5 * s), (c - 3.8 * s, c + 7.2 * s), (c + 3.8 * s, c + 7.2 * s)], fill=255)
        d.polygon([(c + 2.5 * s, c - 1 * s), (c + 5 * s, c + 1 * s), (c + 2.5 * s, c + 2 * s)], fill=255)
        d.polygon([(c - 2.5 * s, c - 1 * s), (c - 5 * s, c + 1 * s), (c - 2.5 * s, c + 2 * s)], fill=255)
    elif forma == 'corazon':
        import math
        pts = []
        for i in range(120):
            t = i / 120 * 2 * math.pi
            x = 16 * math.sin(t) ** 3
            y = -(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))
            pts.append((c + x / 16 * 7 * s, c + y / 16 * 7 * s + 0.6 * s))
        d.polygon(pts, fill=255)
    return im


def mascara16(forma):
    im = figura_mascara(forma).resize((16, 16), Image.BOX)
    return np.array(im) > 110


def adentro(m):
    """La parte de arriba del relieve: la silueta un pixel más chica."""
    a = m.copy()
    a[1:, :] &= m[:-1, :]
    a[:-1, :] &= m[1:, :]
    a[:, 1:] &= m[:, :-1]
    a[:, :-1] &= m[:, 1:]
    return a


def molde(d, forma, color):
    oscuro = tuple(max(0, int(v * 0.7)) for v in color[:3]) + (255,)
    claro = tuple(min(255, int(v * 1.2 + 20)) for v in color[:3]) + (255,)
    # un borde de plástico y la forma hundida
    d.rounded_rectangle([1, 1, 14, 14], radius=3, fill=color, outline=oscuro)
    m = mascara16(forma)
    inner = adentro(m)
    for y in range(16):
        for x in range(16):
            if 2 <= x <= 13 and 2 <= y <= 13 and m[y, x]:
                d.point((x, y), oscuro if not inner[y, x] else claro)


def objetos():
    for nombre, agua, arena in (('cubeta_playa', False, False), ('cubeta_playa_agua', True, False), ('cubeta_playa_arena', False, True)):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        cubeta(ImageDraw.Draw(im), agua, arena)
        png(im, 'item', nombre + '.png')
    colores = {'estrella': (246, 196, 48, 255), 'concha': (240, 150, 178, 255), 'tortuga': (92, 178, 84, 255),
               'pez': (96, 178, 236, 255), 'corazon': (226, 66, 76, 255)}
    for f in FORMAS:
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        molde(ImageDraw.Draw(im), f, colores[f])
        png(im, 'item', 'molde_' + f + '.png')
    # la concha (objeto)
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.pieslice([1, 1, 14, 17], 180, 360, fill=(246, 206, 196, 255), outline=(196, 128, 120, 255))
    d.polygon([(5, 9), (10, 9), (9, 13), (6, 13)], fill=(236, 186, 176, 255), outline=(196, 128, 120, 255))
    for x in (2, 4, 6, 8, 10, 12):
        d.line([(7.5, 9), (x + 0.5, 3)], fill=(214, 150, 140, 255))
    d.point([(5, 4), (9, 5)], fill=(255, 245, 240, 255))
    png(im, 'item', 'concha.png')


# ----------------------------------------------------------------------------------------------------------------- modelos
def cara(tex, uv=None, cull=None):
    c = {"texture": tex}
    if uv:
        c["uv"] = uv
    if cull:
        c["cullface"] = cull
    return c


def caja(desde, hasta, tex_lado='#lado', tex_arriba='#arriba', sur=None):
    x0, y0, z0 = desde
    x1, y1, z1 = hasta
    uvl = lambda a0, a1: [a0, 16 - y1, a1, 16 - y0]
    caras = {
        "north": cara(tex_lado, uvl(16 - x1, 16 - x0)),
        "south": cara(sur or tex_lado, uvl(x0, x1)),
        "west": cara(tex_lado, uvl(z0, z1)),
        "east": cara(tex_lado, uvl(16 - z1, 16 - z0)),
        "up": cara(tex_arriba, [x0, z0, x1, z1]),
        "down": cara(tex_arriba, [x0, z0, x1, z1]),
    }
    return {"from": list(desde), "to": list(hasta), "faces": caras}


def modelos():
    B = os.path.join(A, 'models', 'block')
    tex = {"lado": f"{M}:block/castillo_lado", "arriba": f"{M}:block/castillo_arriba", "ventana": f"{M}:block/castillo_ventana",
           "particle": f"{M}:block/castillo_lado"}
    # torre de arriba: cuerpo + almenas
    el = [caja([3, 0, 3], [13, 12, 13], sur='#ventana')]
    for (x0, z0) in ((3, 3), (7, 3), (11, 3), (3, 11), (7, 11), (11, 11), (3, 7), (11, 7)):
        el.append(caja([x0, 12, z0], [x0 + 2, 15, z0 + 2]))
    escribir(os.path.join(B, 'torre_tope.json'), {"parent": "block/block", "textures": tex, "elements": el})
    escribir(os.path.join(B, 'torre_medio.json'), {"parent": "block/block", "textures": tex,
                                                    "elements": [caja([3, 0, 3], [13, 16, 13], sur='#ventana')]})
    # la banderita (palo + tela)
    escribir(os.path.join(B, 'torre_bandera.json'), {
        "textures": {"b": f"{M}:block/bandera", "particle": f"{M}:block/bandera"},
        "elements": [
            {"from": [7.5, 12, 7.5], "to": [8.5, 22, 8.5], "faces": {d: cara('#b', [0, 9, 1, 15]) for d in
                                                                      ("north", "south", "east", "west", "up", "down")}},
            {"from": [8.5, 18, 8], "to": [13.5, 21.5, 8], "shade": False,
             "faces": {"north": cara('#b', [0, 0, 5, 3.5]), "south": cara('#b', [0, 0, 5, 3.5])}},
        ]})
    # conchitas pegadas a los lados (cada una, un abanico de tres cubitos)
    escribir(os.path.join(B, 'torre_conchas.json'), {
        "textures": {"c": f"{M}:block/conchas_deco", "particle": f"{M}:block/conchas_deco"},
        "elements": concha('north', 7, 5, 3, 0) + concha('east', 7, 7, 13, 1) + concha('south', 9, 3, 13, 2) + concha('west', 10, 8, 3, 3)})
    # muralla: poste y un lado (hacia el norte; los demás se giran en el estado)
    el = [caja([5, 0, 5], [11, 11, 11])]
    for (x0, z0) in ((5, 5), (9, 5), (5, 9), (9, 9)):
        el.append(caja([x0, 11, z0], [x0 + 2, 13, z0 + 2]))
    escribir(os.path.join(B, 'muralla_poste.json'), {"parent": "block/block", "textures": tex, "elements": el})
    escribir(os.path.join(B, 'muralla_lado.json'), {"textures": tex, "elements": [
        caja([6, 0, 0], [10, 9, 5]), caja([6, 9, 0], [10, 11, 2]), caja([6, 9, 3], [10, 11, 5])]})
    escribir(os.path.join(B, 'muralla_conchas.json'), {
        "textures": {"c": f"{M}:block/conchas_deco", "particle": f"{M}:block/conchas_deco"},
        "elements": concha('north', 8, 5, 5, 0) + concha('south', 8, 3, 11, 3)})
    # el tramo de muralla que le sale a la torre hacia una muralla o un portón (hacia el norte; los demás se giran)
    escribir(os.path.join(B, 'torre_union.json'), {"textures": tex, "elements": [caja([6, 0, 0], [10, 9, 3]), caja([6, 9, 0], [10, 11, 2])]})
    # el portón: dos pilares, el arco y sus almenas (de frente al norte; de lado a lado del bloque)
    el = [caja([0, 0, 5], [5, 13, 11]), caja([11, 0, 5], [16, 13, 11]), caja([5, 8, 5], [11, 13, 11]),
          caja([5, 6.5, 5], [6, 8, 11]), caja([10, 6.5, 5], [11, 8, 11]), caja([6, 7.5, 5], [7, 8, 11]), caja([9, 7.5, 5], [10, 8, 11])]
    for x0 in (0, 4.5, 9, 13):
        el.append(caja([x0, 13, 5], [x0 + 3, 15, 11]))
    escribir(os.path.join(B, 'porton_arena.json'), {"parent": "block/block", "textures": tex, "elements": el})
    # la banderita suelta: el palito clavado y la tela
    escribir(os.path.join(B, 'banderita.json'), {
        "textures": {"b": f"{M}:block/bandera", "particle": f"{M}:block/bandera"},
        "elements": [
            {"from": [7.5, 0, 7.5], "to": [8.5, 12, 8.5], "faces": {d: cara('#b', [0, 9, 1, 15]) for d in
                                                                   ("north", "south", "east", "west", "up", "down")}},
            {"from": [8.5, 8, 8], "to": [13.5, 11.5, 8], "shade": False,
             "faces": {"north": cara('#b', [0, 0, 5, 3.5]), "south": cara('#b', [0, 0, 5, 3.5])}},
        ]})
    # la arena con dibujo: la arena de siempre sin su cara de arriba (esa la dibuja el juego, pixel por pixel)
    for n, t in (('arena_dibujada', 'sand'), ('arena_dibujada_roja', 'red_sand')):
        caras = {d: {"texture": "#t", "cullface": d} for d in ("north", "south", "east", "west", "down")}
        escribir(os.path.join(B, n + '.json'), {"parent": "block/block", "textures": {"t": f"minecraft:block/{t}", "particle": f"minecraft:block/{t}"},
                                                "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": caras}]})
    # figuras: la silueta en cubitos (2 de alto) y el centro un poco más alto (relieve)
    for f in FORMAS:
        m = mascara16(f)
        dentro = adentro(m)
        el = []
        for rect in rectangulos(m):
            el.append(caja([rect[0], 0, rect[1]], [rect[2], 2, rect[3]]))
        for rect in rectangulos(dentro):
            el.append(caja([rect[0], 2, rect[1]], [rect[2], 3, rect[3]]))
        escribir(os.path.join(B, f'figura_{f}.json'), {"parent": "block/block",
                                                         "textures": {"lado": f"{M}:block/castillo_lado", "arriba": f"{M}:block/castillo_arriba",
                                                                      "particle": f"{M}:block/castillo_arriba"},
                                                         "elements": el})
        print(f'figura {f}: {len(el)} cubitos')
    # arena mojada y las rayas
    for n in ('arena_mojada', 'arena_roja_mojada'):
        escribir(os.path.join(B, n + '.json'), {"parent": "block/cube_all", "textures": {"all": f"{M}:block/{n}"}})
        escribir(os.path.join(A, 'models', 'item', n + '.json'), {"parent": f"{M}:block/{n}"})
    for t in ('arena', 'mojada', 'roja', 'roja_mojada'):
        escribir(os.path.join(B, f'surco_{t}.json'), {"parent": "block/cube_all", "textures": {"all": f"{M}:block/surco_{t}"}})
    # objetos
    for n in ['cubeta_playa', 'cubeta_playa_agua', 'cubeta_playa_arena', 'concha'] + ['molde_' + f for f in FORMAS]:
        escribir(os.path.join(A, 'models', 'item', n + '.json'), {"parent": "item/generated", "textures": {"layer0": f"{M}:item/{n}"}})
    estados()


def concha(lado, u, v, w, k):
    """Una conchita en abanico (tres cubitos, cada vez más anchos hacia arriba) pegada a la cara {lado} de una pieza: u es la posición
    a lo largo de la cara (centro), v la altura de abajo y w dónde está la cara (z para norte/sur, x para este/oeste). k: cuál de los
    cuatro colores de la textura."""
    ox, oy = (k % 2) * 8, (k // 2) * 8
    out = []
    for (ancho, y0, y1) in ((1, 0, 0.5), (2, 0.5, 1.5), (3, 1.5, 2.5)):
        a0, a1 = u - ancho / 2, u + ancho / 2
        sale = 0.5 if lado in ('north', 'west') else -0.5
        if lado in ('north', 'south'):
            desde, hasta = [a0, v + y0, min(w, w - sale)], [a1, v + y1, max(w, w - sale)]
        else:
            desde, hasta = [min(w, w - sale), v + y0, a0], [max(w, w - sale), v + y1, a1]
        uv = [ox, oy + 2 * y0, ox + 2 * ancho, oy + 2 * y1]
        out.append({"from": desde, "to": hasta, "faces": {d: cara('#c', uv) for d in ("north", "south", "east", "west", "up", "down")}})
    return out


def rectangulos(m):
    """Junta los pixeles de una máscara en pocos rectángulos (x0, z0, x1, z1)."""
    usado = np.zeros_like(m)
    out = []
    for z in range(16):
        for x in range(16):
            if m[z, x] and not usado[z, x]:
                x1 = x
                while x1 + 1 < 16 and m[z, x1 + 1] and not usado[z, x1 + 1]:
                    x1 += 1
                z1 = z
                while z1 + 1 < 16 and all(m[z1 + 1, k] and not usado[z1 + 1, k] for k in range(x, x1 + 1)):
                    z1 += 1
                usado[z:z1 + 1, x:x1 + 1] = True
                out.append((x, z, x1 + 1, z1 + 1))
    return out


def estados():
    S = os.path.join(A, 'blockstates')
    for n in ('arena_mojada', 'arena_roja_mojada'):
        escribir(os.path.join(S, n + '.json'), {"variants": {"": [{"model": f"{M}:block/{n}"}, {"model": f"{M}:block/{n}", "y": 90},
                                                                   {"model": f"{M}:block/{n}", "y": 180},
                                                                   {"model": f"{M}:block/{n}", "y": 270}]}})
    torre = [
        {"when": {"arriba": "false"}, "apply": {"model": f"{M}:block/torre_tope"}},
        {"when": {"arriba": "true"}, "apply": {"model": f"{M}:block/torre_medio"}},
        {"when": {"bandera": "true"}, "apply": {"model": f"{M}:block/torre_bandera"}},
        {"when": {"conchas": "true"}, "apply": {"model": f"{M}:block/torre_conchas"}},
    ]
    for lado, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        ap = {"model": f"{M}:block/torre_union"}
        if rot:
            ap["y"] = rot
        torre.append({"when": {lado: "true"}, "apply": ap})
    escribir(os.path.join(S, 'torre_arena.json'), {"multipart": torre})
    giros = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
    for n in ('porton_arena', 'banderita'):
        var = {}
        for facing, rot in giros:
            v = {"model": f"{M}:block/{n}"}
            if rot:
                v["y"] = rot
            var[f"facing={facing}"] = v
        escribir(os.path.join(S, n + '.json'), {"variants": var})
    escribir(os.path.join(S, 'arena_dibujada.json'), {"variants": {"roja=false": {"model": f"{M}:block/arena_dibujada"},
                                                                    "roja=true": {"model": f"{M}:block/arena_dibujada_roja"}}})
    partes = [{"apply": {"model": f"{M}:block/muralla_poste"}}]
    for lado, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        ap = {"model": f"{M}:block/muralla_lado", "uvlock": False}
        if rot:
            ap["y"] = rot
        partes.append({"when": {lado: "true"}, "apply": ap})
    partes.append({"when": {"conchas": "true"}, "apply": {"model": f"{M}:block/muralla_conchas"}})
    escribir(os.path.join(S, 'muralla_arena.json'), {"multipart": partes})
    var = {}
    for f in FORMAS:
        for facing, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            v = {"model": f"{M}:block/figura_{f}"}
            if rot:
                v["y"] = rot
            var[f"facing={facing},forma={f}"] = v
    escribir(os.path.join(S, 'figura_arena.json'), {"variants": var})
    escribir(os.path.join(S, 'surco.json'), {"variants": {f"tipo={t}": {"model": f"{M}:block/surco_{t}"} for t in
                                                         ('arena', 'mojada', 'roja', 'roja_mojada')}})


# ----------------------------------------------------------------------------------------------------------------- sonidos
def k(nombre):
    crudo = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', os.path.join(KENNEY, nombre + '.ogg'), '-f', 'f32le', '-ac', '1',
                            '-ar', str(SR), '-'], check=True, capture_output=True).stdout
    return np.frombuffer(crudo, dtype='<f4').astype(float)


def guardar(x, nombre, vol=0.9):
    os.makedirs(os.path.join(A, 'sounds'), exist_ok=True)
    m = np.max(np.abs(x))
    x = x / m * vol if m > 0 else x
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '4', os.path.join(A, 'sounds', nombre + '.ogg')], input=pcm, check=True)


def granos(dur, densidad, semilla, env, banda=(1500, 7000)):
    """Muchos granitos de arena chocando: clics cortitos al azar, filtrados."""
    rng = np.random.default_rng(semilla)
    n = int(dur * SR)
    out = np.zeros(n)
    t = np.arange(n) / SR
    tasa = densidad * env(t / dur)
    pos = np.nonzero(rng.random(n) < tasa / SR)[0]
    largo = int(0.004 * SR)
    for p in pos:
        f = rng.uniform(*banda)
        k_ = np.arange(min(largo, n - p))
        out[p:p + len(k_)] += rng.uniform(0.3, 1.0) * np.sin(2 * np.pi * f * k_ / SR) * np.exp(-k_ / (0.0008 * SR))
    return out


def sonidos():
    # plop: la cubeta golpea la arena y el castillo sale (golpe sordo + arena que se escurre)
    golpe = k('impact_soft_heavy_1')[:int(0.35 * SR)]
    arena = granos(0.55, 2500, 1, lambda u: np.exp(-u * 4) * (u > 0.02), (1200, 5000))
    out = np.zeros(int(0.6 * SR))
    out[:len(golpe)] += golpe * 1.0
    out[:len(arena)] += arena * 0.35
    guardar(out, 'plop')
    # derrumbe: el castillo se deshace (arena cayendo un rato)
    der = granos(0.9, 4200, 2, lambda u: np.clip(u * 8, 0, 1) * np.exp(-u * 2.6), (900, 6000))
    g2 = k('impact_soft_heavy_3')[:int(0.3 * SR)] * 0.5
    der[:len(g2)] += g2
    guardar(der, 'derrumbe')
    # rascar: la punta del palo en la arena (tres variantes)
    for i in range(3):
        r = granos(0.28, 5200, 10 + i, lambda u: np.sin(np.pi * np.clip(u, 0, 1)) ** 0.7, (2200, 8000))
        guardar(r, f'rascar{i}', 0.6)
    # escarbar: llenar la cubeta de arena
    e = granos(0.45, 3800, 3, lambda u: np.sin(np.pi * np.clip(u * 1.1, 0, 1)), (1200, 6500))
    guardar(e, 'escarbar', 0.75)
    sj = {
        "plop": {"subtitle": f"subtitles.{M}.plop", "sounds": [f"{M}:plop"]},
        "derrumbe": {"subtitle": f"subtitles.{M}.derrumbe", "sounds": [f"{M}:derrumbe"]},
        "rascar": {"subtitle": f"subtitles.{M}.rascar", "sounds": [f"{M}:rascar0", f"{M}:rascar1", f"{M}:rascar2"]},
        "escarbar": {"subtitle": f"subtitles.{M}.escarbar", "sounds": [f"{M}:escarbar"]},
    }
    escribir(os.path.join(A, 'sounds.json'), sj)


# ----------------------------------------------------------------------------------------------------------------- idiomas
def idiomas():
    en = {
        f'block.{M}.arena_mojada': 'Wet Sand', f'block.{M}.arena_roja_mojada': 'Wet Red Sand',
        f'block.{M}.torre_arena': 'Sand Castle Tower', f'block.{M}.muralla_arena': 'Sand Castle Wall',
        f'block.{M}.figura_arena': 'Sand Figure', f'block.{M}.surco': 'Line in the Sand',
        f'item.{M}.cubeta_playa': 'Beach Pail', f'item.{M}.cubeta_playa_agua': 'Beach Pail of Water',
        f'item.{M}.cubeta_playa_arena': 'Beach Pail of Sand',
        f'item.{M}.molde_estrella': 'Starfish Mold', f'item.{M}.molde_concha': 'Shell Mold', f'item.{M}.molde_tortuga': 'Turtle Mold',
        f'item.{M}.molde_pez': 'Fish Mold', f'item.{M}.molde_corazon': 'Heart Mold', f'item.{M}.concha': 'Seashell',
        f'itemGroup.{M}': 'Beach Day',
        f'block.{M}.arena_dibujada': 'Sand with a Drawing', f'block.{M}.porton_arena': 'Sand Castle Gate', f'block.{M}.banderita': 'Little Flag',
        f'{M}.muy_alta': "That's tall enough! Sand towers can't hold more than 3",
        f'{M}.molde_viejo': 'Figures are now made with the pail of sand: draw them in the notebook',
        f'{M}.ayuda.cubeta_playa': 'Click sand to fill it scoop by scoop, or water to fill it with water',
        f'{M}.ayuda.cubeta_playa_agua': 'Throw it like a wave: it undoes castles and erases drawings',
        f'{M}.ayuda.cubeta_playa_arena': 'Click the ground (or a tower) and draw what you want to build in the notebook',
        f'{M}.ayuda.molde': 'Figures are now drawn in the notebook (pail of sand)',
        f'{M}.ayuda.concha': 'Decorate a sand castle with it',
        f'{M}.ayuda.palo': 'Hold right click on sand and move your view to draw (sneak to smooth it)',
        f'{M}.paladas.titulo': 'Fill the pail!', f'{M}.paladas.ayuda': 'Click when the shovel is on the green',
        f'{M}.paladas.bien': 'Good scoop!', f'{M}.paladas.casi': 'Almost!', f'{M}.paladas.llena': 'Full!',
        f'{M}.libreta.titulo': 'My drawings', f'{M}.libreta.elige': 'Pick a drawing\nand trace it with the mouse',
        f'{M}.libreta.sigue': 'Follow the lines', f'{M}.libreta.casi': 'Almost there!', f'{M}.libreta.garabato': 'Try to stay on the lines',
        f'{M}.libreta.listo': 'Done!', f'{M}.libreta.borrar': 'Erase', f'{M}.libreta.otro': 'Another',
        f'{M}.boceto.torre': 'Tower', f'{M}.boceto.muralla': 'Wall', f'{M}.boceto.porton': 'Gate', f'{M}.boceto.estrella': 'Starfish',
        f'{M}.boceto.concha': 'Shell', f'{M}.boceto.tortuga': 'Turtle', f'{M}.boceto.pez': 'Fish', f'{M}.boceto.corazon': 'Heart',
        f'{M}.boceto.banderita': 'Flag',
        f'subtitles.{M}.plop': 'Sand castle made', f'subtitles.{M}.derrumbe': 'Sand castle crumbles',
        f'subtitles.{M}.rascar': 'Drawing in the sand', f'subtitles.{M}.escarbar': 'Sand scooped',
    }
    es = {
        f'block.{M}.arena_mojada': 'Arena mojada', f'block.{M}.arena_roja_mojada': 'Arena roja mojada',
        f'block.{M}.torre_arena': 'Torre de arena', f'block.{M}.muralla_arena': 'Muralla de arena',
        f'block.{M}.figura_arena': 'Figura de arena', f'block.{M}.surco': 'Raya en la arena',
        f'item.{M}.cubeta_playa': 'Cubeta de playa', f'item.{M}.cubeta_playa_agua': 'Cubeta de playa con agua',
        f'item.{M}.cubeta_playa_arena': 'Cubeta de playa con arena',
        f'item.{M}.molde_estrella': 'Molde de estrella de mar', f'item.{M}.molde_concha': 'Molde de concha',
        f'item.{M}.molde_tortuga': 'Molde de tortuga', f'item.{M}.molde_pez': 'Molde de pez', f'item.{M}.molde_corazon': 'Molde de corazón',
        f'item.{M}.concha': 'Concha', f'itemGroup.{M}': 'Día de playa',
        f'block.{M}.arena_dibujada': 'Arena con dibujo', f'block.{M}.porton_arena': 'Portón de arena', f'block.{M}.banderita': 'Banderita',
        f'{M}.muy_alta': '¡Ya está muy alta! Las torres de arena no aguantan más de 3',
        f'{M}.molde_viejo': 'Ahora las figuras se hacen con la cubeta de arena: dibújalas en la libreta',
        f'{M}.ayuda.cubeta_playa': 'Clic en la arena para llenarla a paladas, o en el agua para llenarla de agua',
        f'{M}.ayuda.cubeta_playa_agua': 'Aviéntala como una ola: deshace castillos y borra dibujos',
        f'{M}.ayuda.cubeta_playa_arena': 'Clic en el suelo (o en una torre) y dibuja en la libreta lo que quieras hacer',
        f'{M}.ayuda.molde': 'Ahora las figuras se dibujan en la libreta (cubeta de arena)',
        f'{M}.ayuda.concha': 'Sirve para adornar un castillo de arena',
        f'{M}.ayuda.palo': 'Mantén clic derecho sobre la arena y mueve la vista para dibujar (agachado la alisas)',
        f'{M}.paladas.titulo': '¡Llena la cubeta!', f'{M}.paladas.ayuda': 'Haz clic cuando la pala pase por lo verde',
        f'{M}.paladas.bien': '¡Buena palada!', f'{M}.paladas.casi': '¡Casi!', f'{M}.paladas.llena': '¡Llena!',
        f'{M}.libreta.titulo': 'Mis dibujos', f'{M}.libreta.elige': 'Elige un dibujo\ny repásalo con el mouse',
        f'{M}.libreta.sigue': 'Sigue las líneas', f'{M}.libreta.casi': '¡Ya casi!', f'{M}.libreta.garabato': 'Trata de ir sobre las líneas',
        f'{M}.libreta.listo': '¡Listo!', f'{M}.libreta.borrar': 'Borrar', f'{M}.libreta.otro': 'Otro',
        f'{M}.boceto.torre': 'Torre', f'{M}.boceto.muralla': 'Muralla', f'{M}.boceto.porton': 'Portón', f'{M}.boceto.estrella': 'Estrella',
        f'{M}.boceto.concha': 'Concha', f'{M}.boceto.tortuga': 'Tortuga', f'{M}.boceto.pez': 'Pez', f'{M}.boceto.corazon': 'Corazón',
        f'{M}.boceto.banderita': 'Banderita',
        f'subtitles.{M}.plop': 'Sale un castillo de arena', f'subtitles.{M}.derrumbe': 'Se derrumba un castillo de arena',
        f'subtitles.{M}.rascar': 'Dibujan en la arena', f'subtitles.{M}.escarbar': 'Escarban arena',
    }
    for n, d in (('en_us', en), ('es_es', es), ('es_mx', es), ('es_ar', es), ('es_cl', es), ('es_ec', es), ('es_uy', es), ('es_ve', es)):
        escribir(os.path.join(A, 'lang', n + '.json'), d)


# ----------------------------------------------------------------------------------------------------------------- datos
def datos():
    escribir(os.path.join(D, 'recipes', 'cubeta_playa.json'), {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["CDC", " C "],
        "key": {"C": {"item": "minecraft:clay_ball"}, "D": {"item": "minecraft:red_dye"}},
        "result": {"item": f"{M}:cubeta_playa", "count": 1}})
    # (los moldes ya no se fabrican: las figuras se dibujan en la libreta)
    for f in FORMAS:
        viejo = os.path.join(D, 'recipes', f'molde_{f}.json')
        if os.path.exists(viejo):
            os.remove(viejo)
    for n, suelta in (('arena_mojada', 'minecraft:sand'), ('arena_roja_mojada', 'minecraft:red_sand')):
        escribir(os.path.join(D, 'loot_tables', 'blocks', n + '.json'), {
            "type": "minecraft:block",
            "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": suelta}]}]})


def icono():
    im = Image.new('RGBA', (32, 32))
    d = ImageDraw.Draw(im)
    for y in range(32):
        d.line([(0, y), (31, y)], fill=(int(120 + y * 3), int(190 + y), 245, 255))
    d.ellipse([23, 2, 30, 9], fill=(255, 236, 120, 255))
    d.rectangle([0, 17, 31, 21], fill=(52, 128, 200, 255))
    d.line([(0, 17), (31, 17)], fill=(200, 230, 255, 255))
    d.rectangle([0, 22, 31, 31], fill=(218, 200, 150, 255))
    # castillito
    c = (196, 172, 120, 255)
    d.rectangle([8, 14, 23, 26], fill=c)
    for x in (8, 12, 16, 20):
        d.rectangle([x, 12, x + 2, 14], fill=c)
    d.rectangle([5, 10, 10, 26], fill=c)
    d.rectangle([21, 10, 26, 26], fill=c)
    for x in (5, 8, 21, 24):
        d.rectangle([x, 8, x + 1, 10], fill=c)
    d.rectangle([14, 20, 17, 26], fill=(96, 74, 50, 255))
    d.line([(7, 3), (7, 9)], fill=(120, 86, 50, 255))
    d.polygon([(8, 3), (12, 4), (8, 6)], fill=(214, 48, 52, 255))
    im = im.resize((128, 128), Image.NEAREST)
    im.save(os.path.join(R, 'icon.png'))


if __name__ == '__main__':
    random.seed(1)
    texturas()
    modelos()
    sonidos()
    idiomas()
    datos()
    icono()
    print('listo')
